# PORI AI 🧚‍♀️

Your Personal Universal AI Assistant.

## Current starter version: 0.2.0 — authentication milestone in progress

Included:
- Bengali-first chat interface
- Online / Offline mode selector (visual selection only)
- Android speech-to-text intent and Text-to-Speech
- Dark theme toggle
- GitHub Actions debug APK workflow
- Initial Gmail-only email OTP sign-in screen connected to Supabase Auth

Authentication limitations:
- This is an initial integration; a successful CI build and live OTP email test are still required.
- Authentication state is in memory only and is lost when the app process restarts.
- Encrypted refresh-token storage, token renewal, logout, and production email delivery setup are not yet implemented.
- The app checks for @gmail.com addresses in the UI; strict enforcement must also be server-side if required.
- Supabase publishable keys are public client identifiers. Never put a service-role key in the APK.

Not yet included:
- Real online AI provider integration
- Local/offline language model runtime
- Image/video/audio generation tools
- Phone automation or plugin execution
- Persistent chat history

Chat replies remain demonstration messages, not responses from an AI model.

## Build
Use Android Studio or GitHub Actions. The workflow uses JDK 17 and Gradle 8.9 to build `app:assembleDebug`.

## Security
Never commit API secrets, passwords, signing keys, or private tokens. Use a secure backend for privileged operations.

## License
No license has been selected yet. Until a license is added, do not assume the code is open for reuse by others.
