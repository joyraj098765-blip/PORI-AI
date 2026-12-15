# PORI Advanced Intelligence Architecture

Status: architecture baseline for incremental implementation. This document does not claim that every capability below is already implemented.

## Non-negotiable product constraints

- Preserve the six approved screens exactly: Home, Voice Assistant, Chat, Memory, Settings, and Dashboard & Companion.
- Do not change layouts, icons, colors, typography, imagery, character design, animations, transitions, or Connector Emilia UI.
- Implement intelligence behind the existing UI through Kotlin services and the existing configured model client.
- Keep memory local and explicitly user-controlled by default. Cloud backup or cross-device sync requires a separate opt-in.
- Do not claim human consciousness, feelings, independent self-awareness, or biological human-level cognition. These are engineered assistant capabilities.
- No autonomous external, financial, privacy-sensitive, destructive, or device-changing action without clear user approval.
- No silent model self-modification, background collection, or deletion of user data.

## Existing foundation verified in the repository

The current code already contains:
- `PoriIntelligenceRuntime`: bounded conversation context, keyword-based task routing, relevant local-memory retrieval, a basic plan outline, and operating/safety instructions.
- `PoriIntelligenceBrain`: a 45-capability status registry and existing Brain panel.
- `PoriMemoryStore`: explicit local memories (up to 100 entries).
- `PoriMultiAgentOrchestrator`: planner, specialist, and reviewer passes using the same configured model (not three independent models).
- `PoriGoalStore`, `PoriAiClient`, Android permission/confirmation gates, and system diagnostics.

Important gaps visible in the current implementation:
- Memory retrieval is lexical/keyword based, not semantic or embedding based.
- Emotional support is prompt-guided; there is no validated emotion-recognition model.
- Feedback-driven preference adaptation and measured learning are not implemented as a durable, tested subsystem.
- Planning is currently a lightweight outline; robust task state, retries, checkpoints, and resumability need work.
- Source verification requires a real retrieval/source pipeline; a prompt instruction alone is not verification.
- Meta-cognition currently means response checks and reviewer prompting, not access to private chain-of-thought.
- Decision Intelligence is referenced by task classification, but it must not be marked operational until a tested decision workflow is integrated.

## Target: ten coordinated intelligence systems

1. **Cognitive Engine** — intent and constraint extraction, task routing, reasoning via the configured foundation model, and concise user-facing rationale.
2. **Long-term Memory** — explicit, editable, deletable local memories; relevance ranking; provenance and timestamps; bounded retrieval; optional encrypted backup only after opt-in.
3. **Emotional Intelligence** — supportive language adaptation and context-sensitive communication. Treat emotion as uncertain inference, never diagnosis or fact.
4. **Decision Engine** — explicit options, weighted criteria, trade-offs, risks, reversibility, and a recommendation with assumptions. The user remains the decision-maker.
5. **Self-learning** — learn only from explicit feedback and user-approved preferences; version changes, evaluate against regression tests, and provide reset/export controls.
6. **Metacognition** — check task completion, contradictions, unsupported claims, uncertainty, and policy constraints; provide a short rationale, not private chain-of-thought.
7. **Knowledge Engine** — retrieval from approved sources, source timestamps, provenance, citations, and conflict handling. Never fabricate browsing or citations.
8. **Planning Engine** — goal decomposition, dependencies, milestones, progress state, bounded retries, cancellation, and recovery.
9. **Safety & Ethics Engine** — least privilege, data minimization, prompt-injection resistance, confirmation gates, and auditable action outcomes.
10. **Permissioned Agent Engine** — use allowlisted tools only; validate arguments; preview consequences; require approval; log results; never bypass Android security boundaries.

## Runtime design

Request flow:

1. Normalize the user request and preserve language.
2. Identify intent, constraints, sensitivity, and whether external/current facts are needed.
3. Retrieve only relevant, explicitly saved memories and user-approved preferences.
4. Build a bounded context and a task plan when useful.
5. Call the configured model/provider through `PoriAiClient`.
6. Run deterministic validation and, for complex/agent tasks, a reviewer pass.
7. If tools are needed, produce a preview and wait for explicit approval.
8. Execute only the existing allowlisted integration and verify its returned result.
9. Save only user-requested memory or explicitly approved feedback.
10. Report completed, failed, and unverified steps separately.

All stages must be cancellable, bounded in time/context, and resilient to provider/network failure. A capability is shown as READY only when its integration and tests pass; PARTIAL means a limited integration exists; PLANNED means no operational integration exists. Do not infer readiness from prompt text or a registry entry.

## Delivery sequence and acceptance gates

### Phase A — safe core
- Reconcile the 45-item Brain registry with actual code paths; correct misleading READY/PARTIAL/PLANNED states.
- Add deterministic intent/constraint extraction and decision rubric primitives with unit tests.
- Add output-review checks for contradictions, unsupported capability claims, and missing uncertainty.
- Preserve existing memory semantics; add no automatic memory capture.

Acceptance: unit tests cover Bengali and English requests, empty/malformed inputs, long context, irrelevant memories, uncertainty, and unsafe-action approval. Existing UI snapshots/structure remain unchanged.

### Phase B — memory and personalization
- Add explicit feedback capture, user-visible preference records, provenance, and reset/export controls behind existing controls only.
- Add semantic retrieval only if it can run within Android resource limits and can be tested; retain lexical fallback.
- Never infer or store sensitive traits.

Acceptance: tests prove opt-in-only writes, relevance filtering, deletion, bounded storage, and no cross-user leakage.

### Phase C — decisions and planning
- Implement option/criterion scoring with normalized weights, missing-data handling, sensitivity analysis, and explainable trade-offs.
- Implement resumable task state with checkpoints, cancellation, idempotency, and approval gates.
- Do not execute external actions just because a plan exists.

Acceptance: deterministic scoring tests, interrupted-task recovery tests, and confirmation-bypass tests.

### Phase D — knowledge, emotion, and agent safety
- Add source retrieval with citation provenance and freshness metadata.
- Keep emotional response as supportive communication, not clinical or definitive emotion detection.
- Harden tool routing against prompt injection and malformed arguments.

Acceptance: citation-grounding tests, stale/conflicting-source tests, privacy tests, and adversarial tool-input tests.

### Phase E — device validation
- Run Android unit tests and debug build in CI.
- Test voice, permissions, storage, lifecycle, low-memory behavior, and cancellation on a physical Android device.
- Do not deploy Worker changes or modify Supabase schema as part of this architecture baseline.

## Release rule

No phase is complete based only on documentation or a green compile. Mark each capability READY only after code review, automated tests, integration tests where applicable, and device validation for Android-dependent behavior. Keep this work on a feature branch and use a pull request for review; do not merge or deploy automatically.
