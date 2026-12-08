# PORI AI — External services and device setup

This guide records the real external prerequisites. Never commit API keys, Supabase secret/service-role keys, signing files, or device credentials.

## 1. Supabase Cloud (connected project)

- Project ref: `daoiswozzfjoglxngmpe`
- Project URL: `https://daoiswozzfjoglxngmpe.supabase.co`
- The project already has `pori_conversations`, `pori_messages`, and `pori_memories` with RLS enabled.
- Existing deployed Edge Functions: `pori-chat`, `pori-tts`, and `pori-delete-account`.
- Android/mobile clients must use the Supabase **publishable** key only. Never ship `service_role` or `sb_secret_*` keys in the APK.
- Cloud data access requires a signed-in Supabase user. Do not turn on anonymous database access.

### Required Edge Function secrets

Set these in Supabase Dashboard → Project Settings → Edge Functions → Secrets (or via the Supabase CLI secrets command):

| Secret | Required for | Status |
|---|---|---|
| `OPENAI_API_KEY` | `pori-chat` OpenAI backend | Owner must provide |
| `OPENAI_MODEL` | Optional model override | Optional; defaults to `gpt-4.1-mini` |
| `AZURE_SPEECH_KEY` | `pori-tts` neural voice | Owner must provide |
| `AZURE_SPEECH_REGION` | `pori-tts` neural voice | Owner must provide |
| `BRAVE_SEARCH_API_KEY` | `pori-search` web search | Owner must provide |

Supabase supplies `SUPABASE_URL` and the publishable/anon key to Edge Functions. Do not add a service-role key to mobile app configuration. The account-deletion function is intentionally privileged and must keep its service-role secret server-side only.

## 2. AI model provider credentials

Choose at least one:
- Gemini: create a key in [Google AI Studio](https://aistudio.google.com/app/apikey). PORI's Android provider settings accept Gemini key + model. For production distribution, prefer a server-side proxy / App Check rather than embedding a raw Gemini key in an APK.
- OpenAI: create an API key in [OpenAI API keys](https://platform.openai.com/api-keys). Add it only as the Supabase Edge Function secret `OPENAI_API_KEY`; the Android client should call the authenticated `pori-chat` function when using the cloud route.

Never paste keys into GitHub issues, chat, source files, screenshots, or app logs. Rotate any key that was exposed.

## 3. Search and source references

PORI's authenticated `pori-search` Edge Function uses Brave Search API. Set `BRAVE_SEARCH_API_KEY` as an Edge Function secret. Search results include source titles, URLs, and snippets. A search result is a lead, not proof: the app must open and assess the original publisher/source before presenting a claim as verified. Do not invent citations or claim that a URL's contents were independently checked when they were not.

## 4. Android permissions and device checks

The manifest currently declares INTERNET, ACCESS_NETWORK_STATE, RECORD_AUDIO, CAMERA, FOREGROUND_SERVICE, FOREGROUND_SERVICE_MICROPHONE, POST_NOTIFICATIONS, and RECEIVE_BOOT_COMPLETED. Camera is optional at install time. Runtime prompts must appear only when the related feature is started:
- Microphone: voice input / Live Voice; show foreground notification while the microphone service runs and stop capture immediately when the user stops or network policy disables it.
- Camera: only after the user opens the gesture/vision feature and grants permission. No hidden or always-on camera.
- Notifications: request on Android 13+ when enabling reminders/check-ins.
- Boot receiver: restore scheduled local reminders only; never start camera or microphone at boot.

Physical acceptance checklist:
1. Fresh install; deny camera/microphone/notification permissions and verify the rest of chat still works.
2. Grant camera; test gesture/selected-image analysis; revoke permission in Settings and verify graceful failure.
3. Grant microphone; start and stop Live Voice; verify persistent notification and that the mic stops after stop/network loss.
4. Disable network during Live Voice; verify capture stops; restore network and verify user-initiated restart.
5. Reboot; verify reminders restore without starting microphone/camera.
6. Verify Supabase sign-in, chat, memory, sign-out, and account deletion on a test account.
7. Build and install debug APK on the target phone; run battery/thermal and low-memory checks.

This repository connection cannot access a physical Android handset or emulator. A CI build is not a substitute for these checks.

## 5. Robotics hardware

No robotics board, robot, sensor, actuator, motor driver, or radio module is identified in the repository setup. Do not enable a robotics module or claim hardware integration until the owner supplies:
- exact controller/board model (e.g. ESP32, Raspberry Pi, Arduino model);
- robot chassis and motor-driver model;
- sensors/actuators and voltage/current ratings;
- communication link (BLE, Wi-Fi, USB/serial, MQTT);
- vendor SDK/protocol and firmware version;
- emergency-stop / fail-safe requirements.

Start with read-only telemetry and a simulated device. Require explicit user confirmation for movement, enforce speed/area limits, and provide a physical emergency stop. Never send movement commands to unknown hardware.

## 6. Current blockers

- OpenAI, Azure Speech, and Brave Search credentials are not present in this workspace; the owner must create/provide them and add them as server-side secrets.
- No target robot/hardware details are available.
- Physical Android testing must be performed on the owner's phone.
- Supabase Auth's leaked-password protection warning remains a dashboard-only setting to enable and verify.

