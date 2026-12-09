# PORI AI — 45-module completion readiness

This document is the implementation gate for moving modules from PARTIAL/PLANNED to READY.
A registry label is not evidence of completion. A module is READY only when its real integration,
permission model, failure handling, tests, and user-facing behavior are verified.

## Current baseline (2026-12-08)

- READY: 4 (1, 2, 3, 32)
- PARTIAL: 24 (includes newly routed modules 10, 18, 40, 41, 42)
- PLANNED: 17
- Total: 45

## Latest CI evidence (2026-12-09)

- PR #13, commit `b5be4d567981a7c4173484b105d030833ca1d132`, workflow run #216: SUCCESS.
- Verified steps: Android unit tests, debug APK build, and APK artifact upload all completed successfully.
- This confirms the tested source revision passed the repository's CI checks; it does not prove physical-device behavior or make any PARTIAL module READY.
- Run: https://github.com/joyraj098765-blip/PORI-AI/actions/runs/48130497421

## Completion gates

Every module must have:
1. A defined input/output contract and explicit scope.
2. A real implementation or documented external integration (no placeholder claims).
3. Permission and privacy checks appropriate to its data/actions.
4. Bounded execution, cancellation, and recoverable error handling where applicable.
5. Unit tests; integration/device tests for Android APIs and hardware.
6. UI status that distinguishes READY, PARTIAL, unavailable, and permission-required.
7. Evidence in CI or a reproducible device-test checklist before READY.

## External prerequisites — do not fabricate

| Capability | Required dependency / user action | Safe fallback |
|---|---|---|
| Foundation-model reasoning | Valid provider endpoint and user-owned API credentials or configured backend | Explain unavailable; preserve local features |
| Cloud memory/conversations | Supabase project, reviewed migrations/RLS, authenticated account, configured public client key and server-side secrets kept off-device | Local-only memory |
| Source grounding/research | Search/retrieval provider and source URL/metadata pipeline | Do not invent citations |
| Voice | Android microphone permission, supported speech/TTS services; offline policy must stop capture | Text chat |
| Vision | Explicit image/camera input and runtime permission; visible capture controls | No camera access |
| Notifications/reminders | Notification permission where required, exact-alarm policy where applicable, boot rescheduling | In-app reminder list |
| Robotics/spatial control | Named robot/device, documented protocol, authenticated connection, physical emergency stop and test hardware | Keep unavailable |
| Cybersecurity analysis | Explicitly authorized target and safe, bounded passive analysis scope | Defensive education only |
| Autonomous workflows | Per-action permissions, confirmation for external/destructive steps, audit log, cancellation | Plan-only mode |

Never commit API tokens, service-role keys, passwords, private signing keys, or user data to the repository.

## Module workstreams

- Core/context/memory/planning/orchestration: 1–9, 19–21, 26, 39, 45.
- Trust, safety, recovery, verification, explainability: 10, 13–16, 22, 27, 37, 40–44.
- Multimodal and interaction: 11, 23–25, 30, 33–35.
- Android device/time/resource integration: 28, 29, 43.
- External/hardware-dependent: 36 and any module requiring a provider or device not present in the repository.

## Release rule

Do not mark all modules complete as a single batch. Promote each module only after its acceptance tests pass.
A successful Android build alone does not prove camera, microphone, alarms, network transitions, cloud RLS,
or physical hardware behavior. Those require integration or device validation.
