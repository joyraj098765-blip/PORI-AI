# PORI AI multi-engine routing

## Implemented on the Android branch

- Gemini, OpenAI-compatible endpoints (including OpenRouter), and Anthropic Claude have separate provider profiles.
- Each provider profile stores its own API key, model ID, and base URL. API keys and the Agent Worker token are encrypted with Android Keystore AES/GCM.
- Existing single-provider settings are migrated to the matching provider profile when settings are next saved.
- PORI selects one configured provider per normal chat turn: coding/debugging prefers OpenAI-compatible; deep analysis/research prefers Claude; ordinary conversation keeps the selected provider.
- Image analysis uses the currently selected configured provider. Gemini Live Voice always reads the Gemini profile, even when another provider is selected for text chat.
- Claude text and image requests use the Anthropic Messages API. Anthropic text replies are delivered to the existing chat UI; the current adapter does not yet stream Claude tokens.
- OpenRouter can be configured through the OpenAI-compatible profile by setting Base URL to `https://openrouter.ai/api/v1`, entering an OpenRouter key, and entering the exact model ID in the Model ID field.

## Routing and privacy behavior

- A provider is eligible for automatic selection only when its API key and model ID are saved.
- Only one provider receives a given normal chat request. PORI does not broadcast prompts to all configured providers.
- If the preferred provider is not configured, PORI uses the selected provider if configured, otherwise the first configured profile.
- PORI does not silently retry a failed request with a different vendor. This avoids unexpected data sharing and duplicate paid requests.
- The user can switch provider profiles in Settings. The selected provider remains the default for ordinary chat.
- Live Voice is a separate Gemini-only feature and needs a Gemini API key.

## Media Studio integrations added

- The Android Media Studio panel can submit Higgsfield image/video jobs, HeyGen prompt-to-video and avatar-script video jobs, and Descript media imports and AI edit jobs through the authenticated Cloudflare Worker.
- The Worker keeps `HIGGSFIELD_API_KEY`, `HEYGEN_API_KEY`, and `DESCRIPT_API_KEY` as server-side secrets. They are never stored in the APK or returned to Android.
- Higgsfield jobs expose request ID/status polling; HeyGen Video jobs expose video ID/status polling; Descript exposes import, agent-edit, and job-status actions.
- Media generation/edit buttons require an explicit confirmation because provider credits or balance may be consumed.
- Higgsfield model paths and per-model input schemas must be verified in the provider catalog. The supplied default is the official Seedance text-to-video example; image models can be selected by entering their catalog path.
- Descript import currently accepts a public HTTPS media URL. Direct local-file upload and advanced editing exports are not implemented in this pass.
- HeyGen supports prompt-to-video and avatar-script video creation when the user supplies an avatar ID (and optional voice ID). Custom voice cloning, avatar creation and reference-image upload are not included yet.
- OpenAI ChatGPT ImageGen itself is not a public API integration. Native image creation is routed through the available Higgsfield image models instead.

## Remaining validation and setup

- Add the optional media provider secrets to GitHub Actions and redeploy the Cloudflare Worker. Never send API keys in chat or commit them to GitHub.
- Test each provider with the user's own accounts. A successful Android build does not prove that API keys, account access, model availability, or billing are valid.

## Validation plan

1. Run Android unit tests and assemble a debug APK in GitHub Actions.
2. Review workflow logs and fix compile/test failures.
3. Test Gemini, OpenAI/OpenRouter, and Claude API calls with user-owned keys on a physical Android device.
4. Verify live voice continues to use the Gemini profile when another text provider is selected.
5. Test task routing, provider switching, missing-key behavior, and API error handling before distributing an APK.
