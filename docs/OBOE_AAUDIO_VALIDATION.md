# PORI AI Oboe / AAudio integration and validation

## Native audio path

- Uses Google Oboe 1.11.0 from Google Maven Prefab.
- Oboe requests low-latency performance mode and tries exclusive sharing first, then shared mode.
- Oboe selects AAudio on Android 8.1 / API 27 and newer, with its compatibility backend on older supported Android versions.
- Device-native sample rates are selected by Oboe. Native callbacks convert capture PCM to 16 kHz mono signed 16-bit for Gemini Live and model output from 24 kHz mono signed 16-bit to the device output rate.
- Input and output callbacks only move samples through bounded single-producer/single-consumer rings. JNI, WebSocket, JSON, Base64, and Kotlin work run outside real-time callbacks.
- The Kotlin controller prefers Oboe. If the library or stream cannot start, it falls back to Android AudioRecord/AudioTrack.
- Oboe output is flushed when Gemini reports interruption.

## Build and automated tests

GitHub Actions installs NDK 27.2.12479018 and CMake 3.22.1, runs:

```bash
gradle :app:testDebugUnitTest
gradle :app:assembleDebug
```

The native C++ source is compiled for arm64-v8a, armeabi-v7a, and x86_64 during APK assembly. Unit tests check the expected 40 ms PCM frame sizes.

## Physical Android device smoke test

Install the debug build on a real Android phone, grant microphone permission, connect no headset first, then run:

```bash
gradle :app:connectedDebugAndroidTest
```

The `PoriOboeAudioEngineDeviceTest` opens both Oboe streams, waits for one 40 ms microphone frame, writes a 40 ms model-output frame, and releases both streams. This device test is intentionally separate from ordinary JVM unit tests because hosted CI does not provide the user's actual audio hardware.

Repeat on:
- Built-in speaker and microphone.
- Wired headset.
- Bluetooth headset (expect higher and more variable latency; Bluetooth routes may not expose a low-latency Oboe path).
- Screen on/off while the foreground voice service is active.
- A 15–20 minute session, plus interruptions and network loss/recovery.

## Latency benchmark

Collect Logcat entries tagged `PoriLiveVoice`. The Kotlin layer records session start, first microphone frame, first model audio, first AudioTrack/Oboe output submission, and VAD event timings where provided by the Live service. The `oboe_audio_stats` entry reports the actual input/output device sample rates, frames per burst, input ring dropped-sample count, and application output-ring empty-sample counter every five seconds. The latter also rises during normal silence between assistant turns; it is not a hardware xrun measurement.

For actual end-of-speech-to-first-audible-response, use synchronized external audio capture or a loopback fixture. Native callback submission time is not the same as sound reaching the user's ear. Record at least 30 utterances per device and route; report p50, p90, p95, maximum, dropped input frames, and output underruns. Test 100, 200, 350, 500, and 1,000 ms natural pauses to detect false VAD turn endings.

## Limits and safeguards

- Oboe reduces local capture/playback latency only; it cannot guarantee model or network response time.
- Exclusive mode is a request, not a guarantee. Android may grant shared mode or use a higher-latency path, especially on Bluetooth routes.
- The simple native rate conversion is intended for speech transport; validate audio quality and glitches on target hardware.
- The 200 ms server VAD silence setting is aggressive and can cut off deliberate pauses; tune it using the pause test matrix.
- A successful hosted build does not constitute physical-device latency validation. Do not claim benchmark results until actual device measurements are collected.
