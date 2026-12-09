# Emilia Owner Voice Authentication

## Goal

Owner voice enrollment and verification happen inside the PORI Android app on the owner's phone. No desktop setup, Termux session, cloud voiceprint upload, or always-on microphone is required.

## Security boundary

A speaker embedding is biometric data. The app must keep it on-device and protect it with Android Keystore-backed authenticated encryption. Raw enrollment and verification recordings should be processed in memory and discarded; do not upload them or retain them as profile data.

Voice matching is not sufficient by itself for high-impact actions. Replay and generated-voice attacks remain possible. Anti-spoofing is a separate signal, and privileged commands must fail closed when verification is unavailable, uncertain, or spoof detection is suspicious. Require an independent device credential or explicit confirmation for sensitive actions.

## Current implementation

- `PoriOwnerVoiceProfileStore` stores a model-tagged speaker embedding, enrollment sample count, and timestamp in app-private preferences.
- The profile payload is encrypted with AES-GCM using a key generated and held by Android Keystore.
- The encrypted payload is authenticated with fixed additional authenticated data and validated on read.
- The store does not save raw audio recordings.

## Not implemented yet — do not treat as authentication

- In-app microphone enrollment flow and quality checks.
- A vetted speaker-embedding model packaged for Android and its preprocessing pipeline.
- Similarity scoring, calibration, and false-accept / false-reject evaluation.
- Replay / synthetic-speech anti-spoofing.
- A secure command gate wired into chat, Live Voice, and privileged actions.
- Real-device testing across supported Android devices.

Until those pieces are implemented and tested, PORI must not claim that it recognizes or verifies its owner. The profile store alone never authorizes a command.

## Required implementation order

1. Owner voice enrollment UI in PORI, with several guided samples and quality checks.
2. On-device speaker embeddings and encrypted profile enrollment.
3. Speaker verification with calibrated thresholds and an explicit uncertain result.
4. Anti-spoofing checks and replay-resistant challenge prompts.
5. Secure command gate: deny privileged actions unless all required checks pass; provide a PIN/device-credential fallback.
6. Android device tests, including replay attempts, noisy rooms, changed speaking volume, and model/profile migration.

## Acceptance criteria

- Enrollment and verification work entirely from the Android app UI.
- No raw voice recording or embedding is sent to an AI API.
- A missing, corrupt, incompatible, or uncertain profile never grants access.
- Changing model versions requires a controlled re-enrollment or migration.
- Live Voice and other privileged paths cannot bypass the command gate.
- The user can remove their voice profile from app settings.
