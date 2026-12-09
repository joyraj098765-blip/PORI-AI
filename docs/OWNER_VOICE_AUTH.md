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
- Clearing the profile removes its encrypted preference entry and deletes the corresponding Android Keystore AES key, so previously copied ciphertext cannot be decrypted with the app's former key.

## Research candidate for on-device speaker embeddings

A candidate for a later Android prototype is the Apache-2.0 ECAPA-TDNN ONNX export from
[MPAI Community's 3D-Speaker model](https://huggingface.co/mpai-community/ecapa-tdnn-3dspeaker-onnx).
Its model card describes a 192-dimensional embedding, a fixed 3.6-second input, and
SpeechBrain/3D-Speaker-style 16 kHz mono log-Mel features (80 bins, 360 frames).
The model card explicitly warns that cosine similarity thresholds must be calibrated for
the actual users/devices and that voice matching alone is not a security mechanism.

This is a research candidate, **not an approved production model**. Before packaging it:
- verify the exact model file, checksum, provenance, and Apache-2.0 license notices;
- reproduce the expected preprocessing exactly and validate tensor names/shapes with ONNX Runtime Android;
- benchmark latency and memory on the owner's Android phone;
- measure false-accept and false-reject rates with representative Bengali speech, different microphones, noise, and speaking styles;
- add a separately validated anti-spoof/liveness mechanism; do not treat ECAPA similarity as replay/deepfake detection.

Model card: https://huggingface.co/mpai-community/ecapa-tdnn-3dspeaker-onnx
Upstream project: https://github.com/alibaba-damo-academy/3D-Speaker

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
