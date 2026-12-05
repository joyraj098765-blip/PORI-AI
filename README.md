# PORI AI 🧚‍♀️

Your Personal Universal AI Assistant.

PORI AI is an Android-first, modular AI assistant project. The goal is to start with free and open-source tools wherever practical, then add capabilities through future updates.

## Current starter version: 0.1.0

Included:
- Bengali-first chat interface
- Online / Offline mode selector (visual selection only)
- Android speech-to-text intent for voice input
- Android Text-to-Speech reply playback
- Dark theme toggle
- GitHub Actions workflow for building a debug APK

Not yet included:
- Real online AI provider/API integration
- Local/offline language model runtime
- Image, video, audio generation tools
- Phone automation or plugin execution
- Persistent chat history

The current replies are demonstration messages, not responses from an AI model.

## Build

Open this project in Android Studio or use the GitHub Actions workflow. The workflow uses JDK 17 and Gradle 8.9 to build `app:assembleDebug`.

## Security

Never commit API keys, passwords, signing keys, or private tokens. Future providers should use a secure backend or user-managed secrets rather than embedding shared secrets in the APK.

## License

No license has been selected yet. Until a license is added, do not assume the code is open for reuse by others.
