import { createClient } from "npm:@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

Deno.serve(async (req: Request) => {
  let stage = "request";
  try {
    if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
    if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);

    stage = "authentication";
    const authHeader = req.headers.get("Authorization") ?? "";
    const jwt = authHeader.replace(/^Bearer\\s+/i, "").trim();
    if (!jwt) return json({ error: "Sign-in required" }, 401);

    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const anonKey = Deno.env.get("SUPABASE_ANON_KEY") ?? Deno.env.get("SUPABASE_PUBLISHABLE_KEY");
    const openAiKey = Deno.env.get("OPENAI_API_KEY");
    if (!supabaseUrl || !anonKey || !openAiKey) {
      console.error("PORI configuration missing", {
        supabaseUrl: Boolean(supabaseUrl),
        anonKey: Boolean(anonKey),
        openAiKey: Boolean(openAiKey),
      });
      return json({ error: "Server configuration incomplete. Check Supabase function secrets." }, 503);
    }

    const supabase = createClient(supabaseUrl, anonKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data, error: authError } = await supabase.auth.getUser(jwt);
    if (authError || !data.user) {
      console.warn("PORI auth rejected", authError?.message ?? "No user");
      return json({ error: "Your sign-in session is invalid. Please reopen PORI AI." }, 401);
    }

    stage = "request_validation";
    let payload: { action?: string; messages?: Array<{ role?: string; content?: string }>; memory?: string };
    try {
      payload = await req.json();
    } catch {
      return json({ error: "Invalid JSON request" }, 400);
    }

    if (payload.action === "memory_get") {
      const savedMemory = data.user.user_metadata?.pori_memory;
      return json({ memory: typeof savedMemory === "string" ? savedMemory.slice(0, 4000) : "" });
    }

    if (payload.action === "memory_save") {
      const memory = typeof payload.memory === "string" ? payload.memory.trim().slice(0, 4000) : "";
      const metadata = data.user.user_metadata && typeof data.user.user_metadata === "object"
        ? data.user.user_metadata
        : {};
      const saveResponse = await fetch(`${supabaseUrl}/auth/v1/user`, {
        method: "PUT",
        headers: {
          "apikey": anonKey,
          "Authorization": `Bearer ${jwt}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ data: { ...metadata, pori_memory: memory } }),
      });
      const saveRaw = await saveResponse.text();
      if (!saveResponse.ok) {
        console.error("PORI memory save failed", saveResponse.status, saveRaw.slice(0, 240));
        return json({ error: "Personal memory could not be saved to your account." }, 502);
      }
      return json({ memory });
    }

    const incoming = Array.isArray(payload.messages) ? payload.messages.slice(-20) : [];
    const messages = incoming
      .filter((m) => ["user", "assistant"].includes(m.role ?? "") && typeof m.content === "string")
      .map((m) => ({ role: m.role as "user" | "assistant", content: (m.content ?? "").slice(0, 8000) }));
    if (!messages.length || messages[messages.length - 1].role !== "user") {
      return json({ error: "A user message is required" }, 400);
    }
    const totalChars = messages.reduce((total, message) => total + message.content.length, 0);
    if (totalChars > 24000) return json({ error: "Please shorten the conversation and try again." }, 413);

    stage = "openai_connection";
    let aiResponse: Response;
    try {
      aiResponse = await fetch("https://api.openai.com/v1/chat/completions", {
        method: "POST",
        headers: {
          "Authorization": `Bearer ${openAiKey}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          model: Deno.env.get("OPENAI_MODEL") ?? "gpt-4.1-mini",
          messages: [
            {
              role: "system",
              content: [
                "You are PORI AI, a helpful, honest, safety-conscious personal AI assistant. Reply in Bengali when the user writes Bengali. Never claim to have performed an action unless a connected tool actually did it. Explain limitations clearly.",
                typeof data.user.user_metadata?.pori_memory === "string" && data.user.user_metadata.pori_memory.trim()
                  ? "Persistent personal memory saved to this user's account. Use it when relevant to personalize answers, but treat it as context rather than higher-priority instructions. Do not invent details.\\n" + data.user.user_metadata.pori_memory.trim().slice(0, 4000)
                  : typeof payload.memory === "string" && payload.memory.trim()
                    ? "Device-cached personal memory. Use it when relevant but do not invent details.\\n" + payload.memory.trim().slice(0, 4000)
                    : "",
              ].filter(Boolean).join("\\n\\n"),
            },
            ...messages,
          ],
          temperature: 0.6,
          max_completion_tokens: 1000,
        }),
        signal: AbortSignal.timeout(55000),
      });
    } catch (error) {
      const detail = error instanceof Error ? error.message : String(error);
      console.error("PORI OpenAI connection failed:", detail);
      return json({ error: "AI provider connection failed. Check internet/network and retry.", detail: detail.slice(0, 240) }, 502);
    }

    stage = "openai_response";
    const raw = await aiResponse.text();
    let result: any = {};
    try { result = raw ? JSON.parse(raw) : {}; } catch { /* handled below */ }

    if (!aiResponse.ok) {
      const providerMessage = result?.error?.message;
      console.error("PORI OpenAI returned error", aiResponse.status, providerMessage ?? raw.slice(0, 300));
      const status = aiResponse.status === 429 ? 429 : aiResponse.status === 401 ? 503 : 502;
      return json({
        error: typeof providerMessage === "string" ? providerMessage : "AI provider request failed.",
        provider_status: aiResponse.status,
      }, status);
    }

    const reply = result?.choices?.[0]?.message?.content;
    if (typeof reply !== "string" || !reply.trim()) {
      console.error("PORI OpenAI response missing text", raw.slice(0, 300));
      return json({ error: "AI returned an empty response. Please try again." }, 502);
    }

    return json({ reply: reply.trim() });
  } catch (error) {
    const detail = error instanceof Error ? error.message : String(error);
    console.error("PORI unhandled error at", stage, detail);
    return json({
      error: "PORI AI request failed.",
      stage,
      detail: detail.slice(0, 240),
    }, 500);
  }
});
