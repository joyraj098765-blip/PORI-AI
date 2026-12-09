# PORI AI Live Voice Latency Validation

## Changes in this branch

- Captures 16 kHz, mono, signed 16-bit PCM in 40 ms frames (1,280 bytes).
- Uses Gemini Live's current `realtimeInput.audio` payload instead of the deprecated `mediaChunks` field.
- Keeps server-side automatic activity detection enabled, emits explicit VAD events, and configures a short 200 ms end-of-speech silence window with 120 ms prefix padding.
- Splits returned model audio into 40 ms frames, queues it in a bounded playback queue, and writes it on a dedicated worker, so a blocking AudioTrack write cannot block WebSocket message reception.
- Drops the oldest queued playback frame when the bounded queue is full, and stops rather than accumulating a large outgoing WebSocket backlog on a slow connection.
- Flushes queued audio on server-reported interruption.
- Logs timing-only diagnostics under the `PoriLiveVoice` tag. No transcript, PCM, API key, or user content is logged.

## Device test procedure

Run on each target Android device with a stable Wi-Fi connection, then repeat on mobile data and a congested network.

1. Grant microphone permission and start Live Voice from the foreground UI.
2. Confirm the persistent foreground-service notification is visible and that Stop immediately ends capture.
3. Speak short Bengali phrases, 10–20 second sentences, and 60–120 second uninterrupted passages.
4. Include natural pauses (100, 250, 400, 700, and 1,000 ms) to check for premature turn endings and excessive wait time.
5. Interrupt Emilia while she is speaking. Confirm playback is flushed promptly and the microphone remains active.
6. Repeat with English and Arabic input; verify the response remains Bengali.
7. Repeat with speaker output, wired headset, and Bluetooth headset.
8. Run a 20-minute session and check for queue growth, audio glitches, memory growth, thermal throttling, and battery use.
9. Repeat after network loss/recovery and after screen lock/unlock. Confirm capture stops when the service is stopped or the network is no longer validated.

## Timing measurements

Filter Logcat for `PoriLiveVoice`. The controller records:

- `first_mic_frame_ms`: session start to first captured microphone frame.
- `first_model_audio_session_ms`: session start to first model audio frame received.
- `speech_start_to_first_model_audio`: server VAD speech-start event to first model audio frame for that turn.
- `first_audio_write_session_ms`: session start to first PCM write submitted to AudioTrack.
- `speech_start_to_first_audio_write`: server VAD speech-start event to first AudioTrack write.
- `speech_end_to_first_model_audio`: server VAD speech-end event to first model audio frame.
- `speech_end_to_first_audio_write`: server VAD speech-end event to first AudioTrack write.
- `model_audio_to_audio_write_ms`: first model audio received to first AudioTrack write.

These are diagnostic timestamps, not acoustic measurements of when sound reaches the user's ear. The speech-end measurement depends on the server emitting its explicit VAD event. Use OboeTester or an external loopback measurement for actual device input/output and round-trip audio latency. Measure end-of-speech-to-first-audible-response separately with synchronized external audio capture.

## Acceptance criteria

- No crashes, deadlocks, or ANR during the test matrix.
- No transcript/audio/API-key data in logs.
- WebSocket receive processing remains responsive while audio is played.
- Queue stays bounded and barge-in flushes queued assistant audio.
- No premature cutoff in the pause test matrix.
- Report p50, p90, and p95 end-of-speech-to-first-audible-response for each device/network combination, along with dropped frames and audio glitches.

## Important limitations

- A 350 ms VAD silence window is an initial low-latency setting, not a universal optimum. Tune it using the pause test matrix; lower values can cut off deliberate pauses, higher values delay replies.
- The first AudioTrack write is not proof of first audible sound. Device output buffering, routing, Bluetooth, and speaker protection add latency.
- This branch does not claim a 200 ms end-to-end response. Model inference and network round-trip time are outside the app's control.
- The existing Gemini API key is still used by the Android client. Production deployment should move provider credentials behind a trusted backend or use short-lived, scoped client tokens; never expose service credentials in a public APK.
- Physical-device tests are required before calling this production-ready.
