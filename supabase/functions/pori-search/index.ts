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

// Best-effort per-user throttle for each Edge Function isolate. This limits bursts
// within a warm instance; use a shared store for a strict cross-instance quota.
const RATE_LIMIT_WINDOW_MS = 60_000;
const RATE_LIMIT_MAX_REQUESTS = 10;
const requestTimestamps = new Map<string, number[]>();

function isRateLimited(userId: string, now = Date.now()): boolean {
  const recent = (requestTimestamps.get(userId) ?? [])
    .filter((timestamp) => now - timestamp < RATE_LIMIT_WINDOW_MS);
  if (recent.length >= RATE_LIMIT_MAX_REQUESTS) {
    requestTimestamps.set(userId, recent);
    return true;
  }
  recent.push(now);
  requestTimestamps.set(userId, recent);

  // Bound memory if many distinct users hit this isolate.
  if (requestTimestamps.size > 10_000) {
    for (const [id, timestamps] of requestTimestamps) {
      if (timestamps.every((timestamp) => now - timestamp >= RATE_LIMIT_WINDOW_MS)) {
        requestTimestamps.delete(id);
      }
    }
  }
  return false;
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);

  const authorization = req.headers.get("Authorization") ?? "";
  const bearer = authorization.match(/^Bearer\s+(.+)$/i);
  const jwt = bearer?.[1]?.trim() ?? "";
  if (!jwt) return json({ error: "Sign-in required" }, 401);

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const publishableKey = Deno.env.get("SUPABASE_PUBLISHABLE_KEY") ?? Deno.env.get("SUPABASE_ANON_KEY");
  const braveKey = Deno.env.get("BRAVE_SEARCH_API_KEY");
  if (!supabaseUrl || !publishableKey) return json({ error: "Cloud authentication is not configured." }, 503);
  if (!braveKey) return json({ error: "Search is not configured. Add BRAVE_SEARCH_API_KEY to Edge Function secrets." }, 503);

  const supabase = createClient(supabaseUrl, publishableKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });
  const { data, error } = await supabase.auth.getUser(jwt);
  if (error || !data.user) return json({ error: "Your sign-in session is invalid." }, 401);

  let payload: { query?: unknown; count?: unknown };
  try { payload = await req.json(); } catch { return json({ error: "Invalid JSON request." }, 400); }
  const query = typeof payload.query === "string" ? payload.query.trim() : "";
  if (query.length < 2) return json({ error: "Enter a search query." }, 400);
  if (query.length > 400) return json({ error: "Search query is too long." }, 413);
  if (isRateLimited(data.user.id)) {
    return json({ error: "Too many searches. Please wait a minute and try again." }, 429);
  }
  const count = typeof payload.count === "number" && Number.isInteger(payload.count)
    ? Math.min(10, Math.max(1, payload.count)) : 5;

  const url = new URL("https://api.search.brave.com/res/v1/web/search");
  url.searchParams.set("q", query);
  url.searchParams.set("count", String(count));
  url.searchParams.set("safesearch", "moderate");

  try {
    const response = await fetch(url, {
      headers: { "Accept": "application/json", "X-Subscription-Token": braveKey },
      signal: AbortSignal.timeout(15000),
    });
    const raw = await response.text();
    let result: any = {};
    try { result = raw ? JSON.parse(raw) : {}; } catch { /* handled below */ }
    if (!response.ok) {
      console.error("Brave Search returned", response.status);
      return json({ error: response.status === 429 ? "Search quota reached. Try again later." : "Search provider request failed." }, response.status === 429 ? 429 : 502);
    }
    const webResults = Array.isArray(result?.web?.results) ? result.web.results : [];
    const sources = webResults.slice(0, count).map((item: any) => ({
      title: typeof item.title === "string" ? item.title.slice(0, 300) : "",
      url: typeof item.url === "string" && item.url.startsWith("https://") ? item.url : "",
      snippet: typeof item.description === "string" ? item.description.slice(0, 1200) : "",
      age: typeof item.age === "string" ? item.age : null,
      published: typeof item.page_age === "string" ? item.page_age : null,
    })).filter((item: any) => item.title && item.url);
    return json({
      query,
      sources,
      source_note: "Search results are discovery leads, not independently verified evidence. Open the original publisher and check its date, author, and supporting material before treating a claim as verified.",
    });
  } catch (error) {
    console.error("Brave Search connection failed", error instanceof Error ? error.message : String(error));
    return json({ error: "Search provider is unreachable. Check network and retry." }, 502);
  }
});
