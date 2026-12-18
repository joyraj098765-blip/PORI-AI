function response(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type, Authorization",
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store"
    }
  });
}

async function readProviderResponse(res) {
  const payload = await res.json().catch(() => ({}));
  if (!res.ok) {
    const message = payload?.error?.message || payload?.message || payload?.error || `Provider request failed (${res.status})`;
    return response({ error: String(message).slice(0, 500), provider_status: res.status }, 502);
  }
  return response(payload);
}

export async function handleMediaRequest(body, env) {
  const action = typeof body.media_action === "string" ? body.media_action : "";
  try {
    if (action === "higgsfield_create") {
      if (!env.HIGGSFIELD_API_KEY) return response({ error: "HIGGSFIELD_API_KEY is not configured in Worker secrets." }, 503);
      const path = String(body.model_path || "");
      if (!/^[a-z0-9._-]+(?:\/[a-z0-9._-]+)+$/i.test(path) || path.includes("..")) return response({ error: "Invalid Higgsfield model path." }, 400);
      if (!body.input || typeof body.input !== "object" || Array.isArray(body.input)) return response({ error: "A model input object is required." }, 400);
      const res = await fetch(`https://api.higgsfield.ai/${path}`, {
        method: "POST",
        headers: { Authorization: `Key ${env.HIGGSFIELD_API_KEY}`, "Content-Type": "application/json" },
        body: JSON.stringify(body.input)
      });
      return await readProviderResponse(res);
    }
    if (action === "higgsfield_status") {
      if (!env.HIGGSFIELD_API_KEY) return response({ error: "HIGGSFIELD_API_KEY is not configured in Worker secrets." }, 503);
      const id = String(body.request_id || "");
      if (!/^[a-zA-Z0-9_-]{1,160}$/.test(id)) return response({ error: "Invalid request_id." }, 400);
      const res = await fetch(`https://api.higgsfield.ai/requests/${encodeURIComponent(id)}/status`, {
        headers: { Authorization: `Key ${env.HIGGSFIELD_API_KEY}` }
      });
      return await readProviderResponse(res);
    }
    if (action === "heygen_create") {
      if (!env.HEYGEN_API_KEY) return response({ error: "HEYGEN_API_KEY is not configured in Worker secrets." }, 503);
      const prompt = String(body.prompt || "").trim();
      if (!prompt || prompt.length > 4000) return response({ error: "Prompt is required and must be under 4000 characters." }, 400);
      const payload = {
        mode: "text_to_video",
        model: "heygen-video-1",
        prompt,
        end_user_id: String(body.end_user_id || "pori-android-user").slice(0, 128),
        resolution: ["720p", "768p", "1080p"].includes(body.resolution) ? body.resolution : "768p",
        duration: Math.min(30, Math.max(5, Number(body.duration) || 5)),
        aspect_ratio: ["16:9", "9:16", "1:1"].includes(body.aspect_ratio) ? body.aspect_ratio : "16:9"
      };
      const res = await fetch("https://api.heygen.com/v3/models/videos", {
        method: "POST",
        headers: { "x-api-key": env.HEYGEN_API_KEY, "Content-Type": "application/json" },
        body: JSON.stringify(payload)
      });
      return await readProviderResponse(res);
    }
    if (action === "heygen_avatar_create") {
      if (!env.HEYGEN_API_KEY) return response({ error: "HEYGEN_API_KEY is not configured in Worker secrets." }, 503);
      const avatarId = String(body.avatar_id || "").trim();
      const script = String(body.prompt || "").trim();
      const voiceId = String(body.voice_id || "").trim();
      if (!/^[a-zA-Z0-9_-]{2,160}$/.test(avatarId) || !script || script.length > 5000) {
        return response({ error: "Valid avatar_id and script are required." }, 400);
      }
      const payload = {
        type: "avatar",
        avatar_id: avatarId,
        title: String(body.title || "PORI AI Avatar Video").slice(0, 120),
        script,
        aspect_ratio: ["16:9", "9:16", "1:1"].includes(body.aspect_ratio) ? body.aspect_ratio : "16:9",
        output_format: "mp4"
      };
      if (voiceId) payload.voice_id = voiceId;
      const res = await fetch("https://api.heygen.com/v3/videos", {
        method: "POST",
        headers: { "x-api-key": env.HEYGEN_API_KEY, "Content-Type": "application/json" },
        body: JSON.stringify(payload)
      });
      return await readProviderResponse(res);
    }
    if (action === "heygen_avatar_status") {
      if (!env.HEYGEN_API_KEY) return response({ error: "HEYGEN_API_KEY is not configured in Worker secrets." }, 503);
      const id = String(body.video_id || "");
      if (!/^[a-zA-Z0-9_-]{1,160}$/.test(id)) return response({ error: "Invalid video_id." }, 400);
      const res = await fetch(`https://api.heygen.com/v3/videos/${encodeURIComponent(id)}`, {
        headers: { "x-api-key": env.HEYGEN_API_KEY }
      });
      return await readProviderResponse(res);
    }
    if (action === "heygen_status") {
      if (!env.HEYGEN_API_KEY) return response({ error: "HEYGEN_API_KEY is not configured in Worker secrets." }, 503);
      const id = String(body.video_id || "");
      if (!/^[a-zA-Z0-9_-]{1,160}$/.test(id)) return response({ error: "Invalid video_id." }, 400);
      const res = await fetch(`https://api.heygen.com/v3/models/videos/${encodeURIComponent(id)}`, {
        headers: { "x-api-key": env.HEYGEN_API_KEY }
      });
      return await readProviderResponse(res);
    }
    if (action === "descript_import") {
      if (!env.DESCRIPT_API_KEY) return response({ error: "DESCRIPT_API_KEY is not configured in Worker secrets." }, 503);
      const mediaUrl = String(body.media_url || "").trim();
      if (!mediaUrl.startsWith("https://") || mediaUrl.length > 2048) return response({ error: "A public HTTPS media URL is required." }, 400);
      const projectName = String(body.project_name || "PORI AI Media Project").slice(0, 120);
      const fileName = String(body.file_name || "source-media.mp4").replace(/[^a-zA-Z0-9._-]/g, "_").slice(0, 100);
      const payload = {
        project_name: projectName,
        add_media: { [fileName]: { url: mediaUrl } },
        add_compositions: [{ name: "PORI AI Edit", clips: [{ media: fileName }] }]
      };
      const res = await fetch("https://descriptapi.com/v1/jobs/import/project_media", {
        method: "POST",
        headers: { Authorization: `Bearer ${env.DESCRIPT_API_KEY}`, "Content-Type": "application/json" },
        body: JSON.stringify(payload)
      });
      return await readProviderResponse(res);
    }
    if (action === "descript_edit") {
      if (!env.DESCRIPT_API_KEY) return response({ error: "DESCRIPT_API_KEY is not configured in Worker secrets." }, 503);
      const projectId = String(body.project_id || "");
      const prompt = String(body.prompt || "").trim();
      if (!/^[a-zA-Z0-9_-]{4,128}$/.test(projectId) || !prompt || prompt.length > 4000) return response({ error: "Valid project_id and edit prompt are required." }, 400);
      const res = await fetch("https://descriptapi.com/v1/jobs/agent", {
        method: "POST",
        headers: { Authorization: `Bearer ${env.DESCRIPT_API_KEY}`, "Content-Type": "application/json" },
        body: JSON.stringify({ project_id: projectId, prompt })
      });
      return await readProviderResponse(res);
    }
    if (action === "descript_status") {
      if (!env.DESCRIPT_API_KEY) return response({ error: "DESCRIPT_API_KEY is not configured in Worker secrets." }, 503);
      const id = String(body.job_id || "");
      if (!/^[a-zA-Z0-9_-]{4,180}$/.test(id)) return response({ error: "Invalid job_id." }, 400);
      const res = await fetch(`https://descriptapi.com/v1/jobs/${encodeURIComponent(id)}`, {
        headers: { Authorization: `Bearer ${env.DESCRIPT_API_KEY}` }
      });
      return await readProviderResponse(res);
    }
    return response({ error: "Unknown media_action." }, 400);
  } catch (error) {
    return response({ error: String(error?.message || "Media provider request failed").slice(0, 500) }, 502);
  }
}
