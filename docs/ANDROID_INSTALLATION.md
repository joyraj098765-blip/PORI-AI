# Installing PORI AI on Android

## Download a build

1. Open the repository's **Actions** tab.
2. Open the latest successful **Android Debug APK** run for the PORI-AI branch you want to install.
3. Under **Artifacts**, download `PORI-AI-debug-apk`.
4. Extract the ZIP archive and locate `app-debug.apk`.

## Install

1. Transfer `app-debug.apk` to your Android phone if needed.
2. Open the APK from your phone's Downloads folder.
3. If Android asks, allow installation from that file manager/browser for this installation.
4. Confirm **Install**.

## First launch

- Grant microphone permission only if you want to use voice features.
- Add your Gemini API key in PORI AI Settings for Gemini-backed chat and Emilia's cloud TTS voice.
- Emilia's Gemini TTS sends the text she speaks to Google's API. Review the provider's current privacy and pricing terms before enabling it.
- If cloud TTS is unavailable, the app falls back to Android TextToSpeech.

## Important status

A successful CI APK build confirms compilation and unit tests, not physical-device behavior. Owner voice authentication, anti-spoofing, and secure command authorization must not be considered complete until their model, enrollment/verification flow, liveness checks, and device tests are implemented and validated.
