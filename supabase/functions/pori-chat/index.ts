import { createClient } from "npm:@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

Deno.serve(async (req: Request) => {
  try {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  const json = (body: unknown, status = 200) =>
    new Response(JSON.stringify(body), {
      status,
      headers: { ...corsHeaders, "Content-Type": "application/json" },
    });

  if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);

  const authHeader = req.headers.get("Authorization") ?? "";
  const jwt = authHeader.replace(/^Bearer\s+/i, "");
  if (!jwt) return json({ error: "Sign-in required" }, 401);

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  const openAiKey = Deno.env.get("OPENAI_API_KEY");
  if (!supabaseUrl || !anonKey || !openAiKey) {
    return json({ error: "Server AI is not configured yet. Add the required Supabase function secrets." }, 503);
  }

  const supabase = createClient(supabaseUrl, anonKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });
  const { data: { user }, error: authError } = await supabase.auth.getUser(jwt);
  if (authError || !user) return json({ error: "Your sign-in session is invalid. Sign in again." }, 401);

  let payload: { messages?: Array<{ role?: string; content?: string }> };
  try {
    payload = await req.json();
  } catch {
    return json({ error: "Invalid JSON request" }, 400);
  }

  const incoming = Array.isArray(payload.messages) ? payload.messages.slice(-20) : [];
  const messages = incoming
    .filter((m) => ["user", "assistant"].includes(m.role ?? "") && typeof m.content === "string")
    .map((m) => ({ role: m.role, content: (m.content ?? "").slice(0, 8000) }));
  if (!messages.length || messages[messages.length - 1].role !== "user") {
    return json({ error: "A user message is required" }, 400);
  }
  const totalChars = messages.reduce((total, message) => total + message.content.length, 0);
  if (totalChars > 24000) return json({ error: "Please shorten the conversation and try again." }, 413);

  const aiResponse = await fetch("https://api.openai.com/v1/chat/completions", {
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
          content: "You are PORI AI, a helpful, honest, safety-conscious personal AI assistant. Reply in Bengali when the user writes Bengali. Never claim to have performed an action unless a connected tool actually did it. Explain limitations clearly.",
        },
        ...messages,
      ],
      temperature: 0.6,
      max_completion_tokens: 1000,
    }),
  });

  const result = await aiResponse.json().catch(() => ({}));
  if (!aiResponse.ok) {
    return json({ error: result?.error?.message ?? "AI provider request failed" }, aiResponse.status === 429 ? 429 : 502);
  }

  const reply = result?.choices?.[0]?.message?.content;
  if (typeof reply !== "string" || !reply.trim()) return json({ error: "AI returned an empty response" }, 502);
  return json({ reply: reply.trim() });
  } catch (error) {
    console.error("pori-chat unhandled error:", error);
    return new Response(JSON.stringify({ error: "PORI AI server encountered an internal error. Please try again." }), {
      status: 500,
      headers: { ...corsHeaders, "Content-Type": "application/json" },
    });
  }
});
