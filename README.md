# PORI AI 🧚‍♀️

A Bengali-first Android AI assistant built with Jetpack Compose.

## Implemented in the current branch

- Bengali-first chat with Gemini and OpenAI-compatible Chat Completions providers
- API key encrypted at rest with Android Keystore (AES-GCM)
- Scrollable provider settings, Save API Key, and Test Connection controls
- Android speech recognition input and Bengali Text-to-Speech replies
- Gemini Live bidirectional audio session using `gemini-3.8-live` (requires microphone permission and compatible API access; physical-device validation is still required)
- CameraX + MediaPipe gesture recognition with explicit camera permission
- On-device OCR using ML Kit for camera-captured images
- Gemini / OpenAI-compatible image scene analysis for camera-captured images, with explicit confirmation before sending
- Confirm-before-launch Android skill runtime for HTTPS browser, dialer, SMS composer, email composer, and Maps
- Local chat history (up to 500 messages)
- Explicit, user-controlled local memory (up to 100 entries)
- Local notes (up to 200 entries)
- Holographic Compose dashboard and animated particle-human hologram
- Memory, Skills, Character, Settings, Voice, Gesture, Notes, Agent, Awareness, and History panels
- Antigravity managed autonomous agent backend (background tasks, status polling, resumable remote sandbox sessions; Android UI integration pending)
- GitHub Actions debug and signed release APK workflows

## Configure an AI provider

1. Open PORI AI and tap the settings gear.
2. Scroll inside the settings panel if needed.
3. Select **Gemini** or **OpenAI-compatible**.
4. Enter your API key and model ID, then tap **Save API Key**.
5. Tap **Test Connection** to send a small test prompt.

Gemini defaults to `https://generativelanguage.googleapis.com/v1beta` and `gemini-3.5-flash-lite`. Settings include shortcuts for Gemini 3.5 Flash-Lite and 3.1 Flash-Lite; 2.5 Flash-Lite is retained as a legacy option and may be restricted for new users. Flash-Lite is for standard GenerateContent chat/image analysis, not Gemini Live audio. OpenAI-compatible defaults to `https://api.openai.com/v1`; use a model enabled for your account. OpenAI-compatible defaults to `https://api.openai.com/v1`; use a model enabled for your account.

The app encrypts the API key with an AES key held by Android Keystore. The key is not committed to source control or printed to app logs. Chat text is sent to the selected AI provider to generate replies. API usage may incur charges or provider quotas; PORI does not supply API credits or keys.

## Privacy and permissions

- Microphone access is requested when voice features are started.
- Camera access is requested when the Gesture panel is opened.
- Notes, explicit memories, and chat history are stored locally in app preferences.
- Removing app data or uninstalling the app may remove these local records and the encrypted API key.
- Live microphone capture is active only while the Live Voice feature is running in the app. Stop it from the Voice panel.

## Known limitations — not yet complete

This repository is an evolving Android assistant, not a fully autonomous general-purpose agent.

- The avatar is a procedural animated particle human silhouette, not a production rigged photorealistic 3D model.
- Awareness supports local OCR and provider-based analysis of camera-captured still images; in-app gallery/file selection is intentionally unavailable, and live continuous scene understanding from the camera is not implemented.
- Agent mode can route a command through the authenticated Cloudflare Worker and propose one of five allowlisted Android intents (browser, dialer, SMS draft, email draft, Maps); every action requires an in-app confirmation and the app validates its arguments. This is a limited tool-using agent, not unrestricted phone control.
- Skills runtime currently provides a small built-in set of confirmed Android intents, not a downloadable third-party plugin runtime. SMS and email open composers; PORI does not send messages itself.
- Character controls currently include voice output and theme; richer personality and voice configuration remain future work.
- No silent SMS, calls, WhatsApp/Instagram actions, arbitrary screen tapping, or remote PC control.
- Background always-on microphone is not provided. Android background microphone use requires a properly declared foreground service and visible notification.
- Gemini Live runs in an Android microphone foreground service after the user starts it while the app is visible; a persistent notification is shown and the user can stop the session from PORI. Android may still stop the service under battery, permission, or vendor-specific restrictions.
- Gemini Live uses the Google AI Studio Developer API WebSocket model `gemini-3.8-live`; Live protocol, API-key access, and camera behavior still require physical-device testing.
- No offline local language model is bundled.

Sensitive external actions must use Android-supported APIs, clear user confirmation, least-privilege permissions, and an auditable result. Do not bypass Android permission or platform security boundaries.

## Build

Open the project in Android Studio or use the GitHub Actions workflow. The workflow uses JDK 17 and Gradle 8.9 to build `app:assembleDebug`.

## Security

- Never commit API keys, passwords, signing keys, or private tokens.
- Keep Google Play Protect enabled.
- Request Android permissions only when the related feature is used.
- Sensitive actions must require clear user confirmation.

## License

No license has been selected yet. Until a license is added, do not assume the code is open for reuse by others.


## Cloudflare Worker tool router

The `worker/src/index.js` Cloudflare Worker routes Android agent commands through Gemini and returns structured JSON containing `tool_name`, `args`, and `spoken_response`. The Android app accepts only its built-in allowlist, validates arguments, and asks for confirmation before opening an external app. Requests require a `PORI_AGENT_TOKEN` bearer token; the Android app stores that token encrypted with Android Keystore.

See [Worker setup](docs/WORKER_SETUP.md) for deployment, both Cloudflare secrets, and the Android Settings fields. The Worker is not considered live until deployed and tested with both secrets.
