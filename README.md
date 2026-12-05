# PORI AI 🧚‍♀️

Your Personal AI Assistant.

## Current milestone: 0.2.0 — Android starter + initial auth + AI backend code

Implemented in the feature branch:
- Bengali-first Compose chat interface.
- Android speech recognition intent and Android Text-to-Speech output.
- Six pitch presets grouped as three female-labelled and three male-labelled choices. These are pitch adjustments, not six distinct natural voices; available voice quality depends on the device's installed TTS engine.
- Dark theme toggle and online/offline selector.
- Supabase email OTP sign-in flow with a Gmail-address check in the app UI.
- Encrypted access/refresh-token storage using Android Keystore, refresh-on-start attempt, and sign-out.
- Per-Gmail-account chat history encrypted with AES-GCM using an Android Keystore key (up to 300 recent messages).
- Android client for authenticated chat requests.
- Supabase Edge Function source at `supabase/functions/pori-chat/index.ts`, which validates the signed-in Supabase user and calls the OpenAI API from the server.

## Required setup before real AI replies work

The Edge Function source is in GitHub, but it is not automatically deployed to the Supabase project. Deploy it from a trusted computer/CI environment with the Supabase CLI:

```sh
supabase login
supabase link --project-ref daoiswozzfjoglxngmpe
supabase secrets set OPENAI_API_KEY=YOUR_OPENAI_API_KEY
supabase secrets set OPENAI_MODEL=gpt-4.1-mini
supabase functions deploy pori-chat
```

Do not put the OpenAI key in Android code, GitHub source, chat messages, or the APK. Add it only as a Supabase Function secret. The OpenAI API account must have billing/usage enabled. After deployment, test with a verified Gmail account.

## Important limitations — not production-ready

- CI build success proves compilation and artifact creation only. It does not prove live OTP delivery, Edge Function deployment, provider billing, or successful end-to-end AI replies.
- The chat Edge Function independently checks that the authenticated Supabase account has a confirmed Gmail address. The OTP sign-in UI also checks the Gmail domain.
- Supabase publishable key is a public client identifier. Never put a Supabase service-role key or private AI provider key in the APK.
- Refresh-token persistence is encrypted at rest, but session revocation and a complete account lifecycle still need implementation and testing.
- Chat history is encrypted at rest on this device and separated by Gmail account. It is not end-to-end encrypted or synchronized across devices; use caution with highly sensitive conversations.
- Voice presets change pitch only. Speaker verification, owner-only voice authorization, and guest approval are not implemented.
- Offline selector is currently a UI mode only; no local LLM runtime is included.
- Live multilingual conversation/translation, image/video/audio generation, phone automation, plugin execution, and background proactive tasks are not implemented.
- No production SMTP provider, release signing, Play Store packaging, privacy policy, or account deletion workflow has been configured.

## Build

GitHub Actions builds a debug APK with JDK 17 and Gradle. Debug builds are for testing and are not a production release.

## Security

Never commit API secrets, passwords, signing keys, OTPs, or private tokens. Privileged operations and authorization must be enforced by a trusted backend.

## License

No license has been selected yet. Until a license is added, do not assume the code is open for reuse by others.
