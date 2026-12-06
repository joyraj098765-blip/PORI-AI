import { createClient } from "npm:@supabase/supabase-js@2";
import * as SpeechSDK from "npm:microsoft-cognitiveservices-speech-sdk@1.44.0";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};
const voices = {
  bnFemale: { locale: "bn-BD", name: "bn-BD-NabanitaNeural" },
  enFemale: { locale: "en-US", name: "en-US-JennyNeural" },
} as const;
function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: { ...corsHeaders, "Content-Type": "application/json" } });
}
function escapeXml(value: string): string {
  return value.replace(/[<>&'"]/g, (char) => ({ "<": "&lt;", ">": "&gt;", "&": "&amp;", "'": "&apos;", '"': "&quot;" })[char] ?? char);
}
function toBase64(bytes: ArrayBuffer): string {
  const data = new Uint8Array(bytes);
  let binary = "";
  for (let i = 0; i < data.length; i += 0x8000) binary += String.fromCharCode(...data.subarray(i, Math.min(i + 0x8000, data.length)));
  return btoa(binary);
}
Deno.serve(async (req: Request) => {
  try {
    if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
    if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);
    const jwt = (req.headers.get("Authorization") ?? "").replace(/^Bearer\s+/i, "").trim();
    if (!jwt) return json({ error: "Sign-in required" }, 401);
    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const anonKey = Deno.env.get("SUPABASE_ANON_KEY") ?? Deno.env.get("SUPABASE_PUBLISHABLE_KEY");
    const speechKey = Deno.env.get("AZURE_SPEECH_KEY");
    const speechRegion = Deno.env.get("AZURE_SPEECH_REGION");
    if (!supabaseUrl || !anonKey) return json({ error: "Server authentication is not configured." }, 503);
    if (!speechKey || !speechRegion) return json({ error: "Add AZURE_SPEECH_KEY and AZURE_SPEECH_REGION to Supabase Edge Function secrets." }, 503);
    const supabase = createClient(supabaseUrl, anonKey, { auth: { persistSession: false, autoRefreshToken: false } });
    const { data, error } = await supabase.auth.getUser(jwt);
    if (error || !data.user) return json({ error: "Your sign-in session is invalid." }, 401);
    let payload: { text?: unknown };
    try { payload = await req.json(); } catch { return json({ error: "Invalid JSON request." }, 400); }
    const text = typeof payload.text === "string" ? payload.text.trim() : "";
    if (!text) return json({ error: "Speech text is required." }, 400);
    if (text.length > 2500) return json({ error: "Speech text is too long." }, 413);

    const voice = /[\u0980-\u09FF]/.test(text) ? voices.bnFemale : voices.enFemale;
    const speechConfig = SpeechSDK.SpeechConfig.fromSubscription(speechKey, speechRegion);
    speechConfig.speechSynthesisVoiceName = voice.name;
    speechConfig.speechSynthesisOutputFormat = SpeechSDK.SpeechSynthesisOutputFormat.Audio24Khz48KBitRateMonoMp3;
    const synthesizer = new SpeechSDK.SpeechSynthesizer(speechConfig, null);
    const visemes: Array<{ offsetMs: number; visemeId: number; animation?: string }> = [];
    synthesizer.visemeReceived = (_sender, event) => {
      visemes.push({ offsetMs: Math.max(0, Math.round(event.audioOffset / 10000)), visemeId: event.visemeId,
        ...(event.animation ? { animation: event.animation } : {}) });
    };
    const ssml = `<speak version="1.0" xml:lang="${voice.locale}" xmlns="http://www.w3.org/2001/10/synthesis" xmlns:mstts="https://www.w3.org/2001/mstts"><voice name="${voice.name}"><mstts:viseme type="FacialExpression"/><prosody rate="0%" pitch="0%">${escapeXml(text)}</prosody></voice></speak>`;
    try {
      const result = await new Promise<SpeechSDK.SpeechSynthesisResult>((resolve, reject) => synthesizer.speakSsmlAsync(ssml, resolve, reject));
      if (result.reason !== SpeechSDK.ResultReason.SynthesizingAudioCompleted) {
        const details = SpeechSDK.CancellationDetails.fromResult(result);
        console.error("Azure synthesis canceled", details.errorDetails);
        return json({ error: "Neural TTS synthesis was canceled." }, 502);
      }
      if (!result.audioData?.byteLength) return json({ error: "Neural TTS returned empty audio." }, 502);
      visemes.sort((a, b) => a.offsetMs - b.offsetMs);
      return json({ audioBase64: toBase64(result.audioData), mimeType: "audio/mpeg", visemes, timingSource: "azure-speech-sdk" });
    } finally { synthesizer.close(); }
  } catch (error) {
    console.error("PORI Neural TTS error", error instanceof Error ? error.message : String(error));
    return json({ error: "Neural TTS request failed." }, 500);
  }
});
