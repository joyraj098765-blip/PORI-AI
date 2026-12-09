# Emilia Bengali Signature Voice

## Product decision

PORI AI's assistant persona, Emilia, speaks **Bengali** in every normal conversation. Her vocal identity should be a consistent, original Bengali voice inspired by the qualities the user selected in the Hindi-dubbed Emilia from *Re:Zero*: gentle, sweet, warm, friendly, and emotionally expressive.

The Hindi dub is a **style reference only**. Do not copy, clone, or imitate the identifiable voice actor's exact voice, recordings, or performance. Select or create a separately licensed voice that can legally be used in this app.

## Existing implementation baseline

- `MainActivity` currently initializes Android `TextToSpeech` with `Locale("bn", "BD")`.
- Replies are spoken through the device's currently selected TTS engine and voice.
- There is no dedicated Emilia voice model, no voice asset bundled with the app, and no guaranteed voice consistency across Android devices.
- Pitch/rate changes alone do not create a new voice identity and must not be presented as a completed signature voice.

## Target experience

1. **Language:** Bengali (Bangladesh locale, `bn-BD`) for Emilia's spoken replies. Preserve Bengali script and natural Bengali wording; do not switch to Hindi merely because the style reference is a Hindi dub.
2. **Stable identity:** use one selected, licensed Bengali-capable voice consistently across sessions and app restarts. Avoid silently changing to a different voice on another device.
3. **Delivery:** gentle and warm timbre, friendly conversational pacing, natural pauses, clear Bengali pronunciation, and restrained emotional prosody. Emotion should follow conversation context without sounding exaggerated.
4. **Conversation:** support short time-to-first-audio, interruption/stop, and turn-taking. Text responses remain available if speech synthesis fails.
5. **User controls:** provide a voice preview, enable/disable speech, and safe fallback when the preferred voice is unavailable. Clearly disclose if a cloud voice provider is used.
6. **Privacy and security:** do not upload voice recordings or create a voice clone from the actor's dialogue. Send only the text needed for synthesis to a chosen provider, with user disclosure and appropriate data handling; prefer on-device synthesis when quality and Bengali support meet the acceptance criteria.

## Implementation plan

- Evaluate Bengali-capable TTS options by language quality, naturalness, streaming latency, Android integration, licensing, cost, privacy, and offline support.
- Choose a voice with documented commercial/app-use rights and stable voice identifier. Record the provider, voice ID, model/version, license terms, and fallback behavior in project documentation.
- Add a voice settings store and Compose controls for the selected Emilia voice, speech rate, and preview. Keep the voice configuration separate from AI chat-provider settings.
- Route all spoken chat replies through one Emilia speech service rather than calling Android TTS directly from UI code.
- Implement streaming playback and cancellation/interrupt handling where the selected engine supports it.
- Keep Android Bengali TTS as an explicit fallback, not as proof that the signature voice is installed.
- Add unit tests for settings persistence, language selection, fallback, and cancellation; then validate pronunciation and conversational quality on the target Android phone.

## Acceptance criteria

- Emilia's normal spoken replies are Bengali, with no unintended Hindi voice output.
- The same chosen licensed voice is used consistently when available.
- A preview lets the user hear the selected voice before enabling it.
- Missing network/provider/voice conditions produce a clear fallback or text-only response; they never silently claim the signature voice is active.
- Playback can be stopped or interrupted, and a newer reply does not overlap stale speech.
- Tests cover configuration persistence, fallback, and speech lifecycle; final voice quality is verified on a physical Android device.

## Implementation status

- Added `PoriEmiliaVoiceEngine`, which requests Bengali speech from Gemini 3.8 Flash TTS using the prebuilt `Kore` voice and a consistent gentle/warm/friendly delivery instruction.
- Routed normal chat replies through this engine when the saved Gemini API key is available.
- Added an explicit per-session opt-in before any reply text is sent to Google's cloud TTS; the default is off and Android Bengali TTS remains the local fallback.
- Added an in-app voice preview in Settings.
- Falls back to the phone's Bengali Android TTS if the network, API request, or audio playback fails.
- The API key is reused from the existing encrypted Gemini settings; no additional key field is introduced.
- The generated reply text is sent to Google's TTS endpoint. Network access and possible API usage charges apply. The app discloses this in Settings.
- This is an original prebuilt-voice configuration, not a clone of the Re:Zero Hindi voice actor. The selected prebuilt voice may not sound exactly like the reference.
- Build/CI and physical Android pronunciation/latency checks are still pending. Voice quality must be listened to on the target phone before calling this feature production-ready.
