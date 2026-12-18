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

## Still not connected

- HeyGen avatar-video generation, Higgsfield video generation, and Descript audio/video editing are not Android API clients in this change. They require their own authenticated workflows, user-facing consent, cost controls, and result handling.
- ImageGen is available in the ChatGPT environment but is not yet a native Android app integration.
- Real API smoke tests require the user's own provider credentials entered locally in app Settings. Never send API keys in chat or commit them to GitHub.

## Validation plan

1. Run Android unit tests and assemble a debug APK in GitHub Actions.
2. Review workflow logs and fix compile/test failures.
3. Test Gemini, OpenAI/OpenRouter, and Claude API calls with user-owned keys on a physical Android device.
4. Verify live voice continues to use the Gemini profile when another text provider is selected.
5. Test task routing, provider switching, missing-key behavior, and API error handling before distributing an APK.
