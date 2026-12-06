import { createClient } from "npm:@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

const voices = {
  bnFemale: { locale: "bn-BD", name: "bn-BD-NabanitaNeural" },
  bnMale: { locale: "bn-BD", name: "bn-BD-PradeepNeural" },
  enFemale: { locale: "en-US", name: "en-US-JennyNeural" },
  enMale: { locale: "en-US", name: "en-US-GuyNeural" },
} as const;

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

function escapeXml(value: string): string {
  return value.replace(/[<>&'"]/g, (char) => ({
    "<": "&lt;", ">": "&gt;", "&": "&amp;", "'": "&apos;", '"': "&quot;",
  })[char] ?? char);
}

Deno.serve(async (req: Request) => {
  try {
    if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
    if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);

    const authHeader = req.headers.get("Authorization") ?? "";
    const jwt = authHeader.replace(/^Bearer\s+/i, "").trim();
    if (!jwt) return json({ error: "Sign-in required" }, 401);

    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const anonKey = Deno.env.get("SUPABASE_ANON_KEY") ?? Deno.env.get("SUPABASE_PUBLISHABLE_KEY");
    const speechKey = Deno.env.get("AZURE_SPEECH_KEY");
    const speechRegion = Deno.env.get("AZURE_SPEECH_REGION");
    if (!supabaseUrl || !anonKey) return json({ error: "Server authentication is not configured." }, 503);
    if (!speechKey || !speechRegion) {
      return json({ error: "Neural TTS is not configured yet. Add Azure Speech secrets in Supabase." }, 503);
    }
    if (!/^[a-z0-9]+$/i.test(speechRegion)) return json({ error: "Invalid Speech region configuration." }, 503);

    const supabase = createClient(supabaseUrl, anonKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data, error } = await supabase.auth.getUser(jwt);
    if (error || !data.user) return json({ error: "Your sign-in session is invalid." }, 401);

    let payload: { text?: unknown; gender?: unknown; age?: unknown };
    try { payload = await req.json(); }
    catch { return json({ error: "Invalid JSON request." }, 400); }

    const text = typeof payload.text === "string" ? payload.text.trim() : "";
    if (!text) return json({ error: "Speech text is required." }, 400);
    if (text.length > 2500) return json({ error: "Speech text is too long." }, 413);

    const gender = payload.gender === "male" ? "male" : "female";
    const age = typeof payload.age === "string" ? payload.age : "young";
    const ageSettings: Record<string, { rate: string; pitch: string }> = {
      child: { rate: "+8%", pitch: "+8%" },
      teen: { rate: "+4%", pitch: "+4%" },
      young: { rate: "0%", pitch: "0%" },
      adult: { rate: "-2%", pitch: "-2%" },
      senior: { rate: "-8%", pitch: "-4%" },
    };
    const prosody = ageSettings[age] ?? ageSettings.young;
    const isBangla = /[\u0980-\u09FF]/.test(text);
    const voice = isBangla
      ? (gender === "male" ? voices.bnMale : voices.bnFemale)
      : (gender === "male" ? voices.enMale : voices.enFemale);

    const ssml = `<speak version="1.0" xml:lang="${voice.locale}" xmlns="http://www.w3.org/2001/10/synthesis"><voice name="${voice.name}"><prosody rate="${prosody.rate}" pitch="${prosody.pitch}">${escapeXml(text)}</prosody></voice></speak>`;
    const response = await fetch(`https://${speechRegion}.tts.speech.microsoft.com/cognitiveservices/v1`, {
      method: "POST",
      headers: {
        "Ocp-Apim-Subscription-Key": speechKey,
        "Content-Type": "application/ssml+xml",
        "X-Microsoft-OutputFormat": "audio-24khz-48kbitrate-mono-mp3",
        "User-Agent": "PORI-AI",
      },
      body: ssml,
      signal: AbortSignal.timeout(30000),
    });

    if (!response.ok) {
      const detail = await response.text();
      console.error("Azure Speech TTS failed", response.status, detail.slice(0, 300));
      return json({
        error: response.status === 429
          ? "Neural TTS usage limit reached. Please try later."
          : "Neural TTS provider request failed.",
      }, response.status === 429 ? 429 : 502);
    }

    const audio = await response.arrayBuffer();
    if (!audio.byteLength) return json({ error: "Neural TTS returned empty audio." }, 502);
    return new Response(audio, {
      status: 200,
      headers: {
        ...corsHeaders,
        "Content-Type": "audio/mpeg",
        "Cache-Control": "no-store",
        "X-Content-Type-Options": "nosniff",
      },
    });
  } catch (error) {
    const detail = error instanceof Error ? error.message : String(error);
    console.error("PORI Neural TTS error", detail);
    return json({ error: "Neural TTS request failed." }, 500);
  }
});
