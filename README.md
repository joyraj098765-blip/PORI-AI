# PORI AI 🧚‍♀️

A Bengali-first Android AI assistant, built with Jetpack Compose.

## Current implementation

- Bengali-first chat interface
- Android speech-to-text input and Bengali Text-to-Speech replies
- Gemini API integration
- OpenAI-compatible Chat Completions API integration (custom base URL and model ID)
- API key encrypted locally with Android Keystore (AES-GCM)
- Bounded network retry for transient failures (up to 3 attempts)
- Dark / light theme toggle
- GitHub Actions debug APK build

## Configure an AI provider

1. Open PORI AI and tap the settings gear.
2. Select **Gemini** or **OpenAI-compatible**.
3. Enter your own API key and model ID.
4. Check the Base URL, then tap **Save Settings**.

Gemini defaults to `https://generativelanguage.googleapis.com/v1beta` and `gemini-2.5-flash`.
OpenAI-compatible defaults to `https://api.openai.com/v1` and `gpt-4o-mini`; change the model to one enabled for your account.

The app stores the API key encrypted using an AES key held by Android Keystore. The key is not committed to source control or printed to app logs. Chat messages are sent to the provider selected in settings so it can generate replies. Do not submit passwords or other sensitive information.

API usage may incur charges or be subject to provider quotas. PORI does not supply API credits or keys.

## Current limitations

This is the first real-AI integration milestone, not a complete agentic assistant yet.

Not implemented yet:
- Tool planning and Android action execution
- Instagram / WhatsApp automation
- Camera vision and OCR
- Termux / coding agent integration
- Persistent chat history and user-controlled memory
- 3D animated Fairy avatar
- Remote PC control, Smart Home, SOS, and advanced security features
- Offline local language model

The retry loop currently retries transient network/server errors only. It does not repeat device actions or bypass provider errors such as invalid keys or unsupported models. Future tool execution must use an allowlist, explicit user approval for sensitive actions, bounded retries, and an audit trail.

## Build

Open the project in Android Studio or use the GitHub Actions workflow. The workflow uses JDK 17 and Gradle 8.9 to build `app:assembleDebug`.

## Security

- Never commit API keys, passwords, signing keys, or private tokens.
- Keep Google Play Protect enabled.
- Request Android permissions only when the related feature is used.
- Sensitive actions must require clear user confirmation.

## License

No license has been selected yet. Until a license is added, do not assume the code is open for reuse by others.
