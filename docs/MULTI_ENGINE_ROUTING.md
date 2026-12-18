# PORI AI multi-engine routing foundation

## Purpose

PORI should choose engines by task rather than sending every request to every vendor. This reduces latency, API cost, rate-limit pressure, and unnecessary data sharing.

## Current verified integration boundary

The Android app currently has one active credential/model configuration at a time: Gemini or an OpenAI-compatible endpoint. Gemini image analysis and Gemini Live have dedicated code paths. The Cloudflare Worker has a separate Gemini-based tool router. The repository does not yet contain direct Anthropic, HeyGen, Higgsfield, or Descript API clients.

The new `PoriEngineRouter` is a task classifier and routing-readiness layer. It recommends an engine family, but always reports the currently configured provider as the only executable provider. It explicitly marks vendor integrations that are not configured; it does not silently call a vendor or claim that a recommended tool ran.

## Initial routing policy

| Task | Preferred engine family | Current status |
|---|---|---|
| General chat, reasoning, coding, writing | OpenAI-compatible | Uses configured provider; direct vendor-specific routing not yet available |
| Image understanding and live audio | Gemini | Supported when Gemini is configured; live audio still requires device/API validation |
| Video generation | Higgsfield | Integration required |
| Talking avatar video | HeyGen | Integration required |
| Audio/video editing | Descript | Integration required |
| Long-form analysis / alternative reviewer | Anthropic | Integration required |

## Next implementation stages

1. Add secure per-provider credential storage and provider health checks.
2. Add direct clients one at a time, beginning with a text provider and explicit opt-in routing.
3. Add user-visible controls for preferred provider, data sharing, and spending limits.
4. Add bounded fallback only for retryable failures; never silently send private content to another vendor.
5. Add integration tests and run the Android unit-test/build workflow.
6. Add image/video/avatar tools only after the text routing layer is stable.

## Safety and privacy requirements

- Never store API keys in source control, logs, or prompts.
- Use HTTPS and encrypted local storage or server-side secrets.
- Do not fan out every prompt to every engine.
- Ask before sending sensitive content to a new provider or incurring a new paid API cost.
- Do not retry non-idempotent external actions automatically.
- Report which provider actually handled a request; distinguish recommendations from executed integrations.
