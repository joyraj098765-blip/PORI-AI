# PORI AI — Full Feature Roadmap (PC Control excluded)

This roadmap tracks the requested Maya-inspired PORI feature set. A feature is complete only when its implementation, permission flow, failure handling, documentation, and relevant tests are present. UI placeholders do not count as completion.

## Delivery principles
- Bengali-first UX; accessible controls and clear status.
- Android platform APIs and supported provider APIs only.
- Least-privilege permissions requested at point of use.
- Sensitive actions require an explicit, contextual confirmation.
- Agent actions use an allowlist, bounded retries/timeouts, verification, and an audit trail.
- API keys stay user-managed and encrypted at rest; never hardcode credentials.
- Keep Play Protect enabled. Never bypass app/provider security, rate limits, or account controls.
- Do not claim device, account, or hardware access that the app has not been granted.

## Milestones

### M0 — Core reliability
- [x] Gemini and OpenAI-compatible chat foundation
- [x] Encrypted API-key storage using Android Keystore
- [x] Bounded transient network retry
- [ ] Persistent conversations, rename/delete/export, and clear-history controls
- [ ] User-controlled memory: inspect, edit, pause, clear; memory must be opt-in
- [ ] Provider/model validation, connection test, request cancellation, and error states
- [ ] Automated unit/UI tests and release build validation

### M1 — Agentic Brain and skills
- [ ] Planner that turns a request into an inspectable step plan
- [ ] Tool registry with typed inputs/outputs and strict allowlist
- [ ] Permission/confirmation gate for messages, posts, calls, purchases, device settings, and other sensitive actions
- [ ] Bounded retry with alternate approved methods, verification, timeout and cost limits
- [ ] Execution history, stop/cancel control, and audit log
- [ ] Skills and isolated sub-agent interfaces; no unrestricted self-modification

### M2 — Voice and Fairy experience
- [ ] Bengali/English speech recognition and language selection
- [ ] TTS engine selection, voice settings, optional emotion/expressiveness
- [ ] Push-to-talk first; optional wake-word/background listening only with visible foreground-service indicator and user controls
- [ ] 3D Fairy avatar with idle, blink, smile, head movement and lip-sync states
- [ ] Avatar appearance, accessibility and battery-saving options

### M3 — Vision and study
- [ ] Camera capture initiated by user, preview and clear permission state
- [ ] Image understanding and OCR with user confirmation before acting on extracted text
- [ ] Document/image import and summarization
- [ ] Study mode, notes and whiteboard
- [ ] No covert camera or microphone capture

### M4 — Communication and social integrations
- [ ] Email connection through supported OAuth/provider APIs; draft-first sending
- [ ] WhatsApp share intents and supported Business/API integration where eligible
- [ ] User-reviewed message drafts and explicit send confirmation
- [ ] Notifications/reports only with granted notification access and visible settings
- [ ] Instagram insights/actions only through supported/authorized APIs or user-driven intents
- [ ] No silent bulk messaging, credential scraping, hidden reading, or platform-rule evasion

### M5 — Android tools and coding
- [ ] Safe Android intents for opening apps, navigation and share flows
- [ ] Termux integration only through explicit user-configured, allowlisted commands
- [ ] Coding workspace: editor, syntax-aware preview and project/file handling
- [ ] File access via Android Storage Access Framework and user-selected files
- [ ] No unrestricted shell or hidden control of other apps

### M6 — Personalization and resilience
- [ ] Persona/modes, language, theme and behavior preferences
- [ ] Backup/restore with encryption and user-selected destination
- [ ] Battery saver and background-work controls
- [ ] Voice Guardian settings with visible microphone status
- [ ] App-private Face/Biometric Lock using Android BiometricPrompt
- [ ] Emergency SOS with user setup, explicit trigger, cancel window and false-trigger safeguards
- [ ] Touch Guard with visible state and reliable disarm; never block emergency access

### M7 — Search and creation
- [ ] Web search with source links and citations
- [ ] Maps/place lookup through a configured provider
- [ ] Image generation through a configured image provider
- [ ] Usage/cost controls and clear provider error handling

### M8 — Smart Home and market/marketing tools
- [ ] Smart Home connector architecture for authenticated, supported IoT services
- [ ] Device discovery, status and user-confirmed controls
- [ ] Safety interlocks/manual cut-off for pumps, motors, heaters and other hazardous loads
- [ ] Market analysis as informational research with timestamps and source attribution
- [ ] No automatic trading or financial transactions without a separate explicit confirmation flow
- [ ] Marketing workspace: business profile, content drafts, calendar, lead tracking and authorized integrations

## Explicitly excluded
- Remote PC control / remote desktop operation.

## External dependencies and limits
Some features require a provider account/API, OAuth setup, a compatible Android device, or external sensors/relays/IoT hardware. These are integration prerequisites, not features that can be simulated honestly in the app. Availability varies by provider, region, Android version, and account eligibility.
