# PORI AI 🧚‍♀️

Your Personal AI Assistant.

## Current milestone: 0.2.0 — Android starter + initial authentication

Implemented in the current feature branch:
- Bengali-first Compose chat interface.
- Android speech recognition intent and Android Text-to-Speech output.
- Six pitch presets grouped as three female-labelled and three male-labelled choices. These are pitch adjustments, not six distinct natural voices; available voice quality depends on the device's installed TTS engine.
- Dark theme toggle and online/offline selector.
- Supabase email OTP sign-in flow with a Gmail-address check in the app UI.
- Encrypted refresh-token storage using Android Keystore, refresh-on-start attempt, and sign-out.
- Local chat history persistence (up to the most recent 300 messages).

## Important limitations — not production-ready

- A CI build does not prove live email delivery or successful sign-in on a physical phone. The Supabase OTP flow still needs an end-to-end test.
- Gmail-only restriction currently exists in the client UI. Client-side checks can be bypassed; enforce any email-domain policy in a trusted backend before treating it as a security boundary.
- Supabase publishable key is a public client identifier. Never put a Supabase service-role key or private AI provider key in the APK.
- Refresh-token persistence is encrypted at rest, but session revocation and a complete account lifecycle still need implementation and testing.
- Chat history is currently stored locally in app preferences and is not end-to-end encrypted or synchronized across devices. Do not use this prototype for highly sensitive conversations.
- Voice presets change pitch only. Speaker verification, owner-only voice authorization, and guest approval are not implemented.
- Online/Offline selector is currently a UI toggle. No online AI provider or local LLM runtime is connected; chat replies are demonstration text.
- Live multilingual conversation/translation, image/video/audio generation, phone automation, plugin execution, and background proactive tasks are not implemented.
- No production SMTP provider, release signing, Play Store packaging, privacy policy, or account deletion workflow has been configured.

## Build

GitHub Actions builds a debug APK with JDK 17 and Gradle. Debug builds are for testing and are not a production release.

## Security

Never commit API secrets, passwords, signing keys, OTPs, or private tokens. Privileged operations and authorization must be enforced by a trusted backend.

## License

No license has been selected yet. Until a license is added, do not assume the code is open for reuse by others.
