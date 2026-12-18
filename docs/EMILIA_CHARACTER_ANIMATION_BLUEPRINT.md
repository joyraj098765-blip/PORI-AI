# PORI / Emilia — Full Character & Animation Blueprint

Status: implementation specification; not a claim that a production 3D model is already integrated.

## 0. Canonical visual reference — do not redesign

The user's confirmed canonical reference is the seated 2D anime-style Emilia image supplied in the conversation on 2026-12-18 (the image previously surfaced as `/mnt/data/36152.png`). It is the seated silver/lavender-haired, violet-eyed Emilia in a white-and-lilac outfit, with hair ornaments/ribbon and a green jewel.

Preserve the reference identity and design:
- face silhouette, eye shape and violet color;
- long silver-white/lavender hair, fringe, side locks and hair ornaments;
- white/lilac outfit, collar, bow, sleeves, skirt trim and green jewel;
- gentle anime proportions and overall color palette.

Do not substitute a real-person photo, cosplay, generic anime girl, or unrelated Emilia outfit. Do not silently redesign the face, hair, eyes, or costume. The seated pose is a required named pose, not the only pose. Any 3D interpretation must be reviewed against the reference before being accepted.

## 1. Character model requirements

A complete, full-body, anime-styled 3D character is the target, not the current interim low-poly preview.

Required visible parts:
- head, face, neck, torso and pelvis;
- upper/lower arms, hands and articulated fingers;
- thighs, lower legs and feet;
- long layered hair with fringe, side locks and rear hair;
- complete white/lilac outfit, sleeves, skirt layers, bow, jewel, hair ornaments and footwear.

Required technical asset:
- production-ready skeletal model (GLB or glTF preferred; VRM may be supported through an explicit importer/runtime decision);
- named humanoid bones and stable pivots;
- facial blendshapes or equivalent controls for eyes, brows, cheeks, jaw and lips;
- separate hair and cloth secondary-motion controls;
- materials/textures preserving the approved palette;
- Android-compatible polygon count, texture sizes and draw calls.

The existing procedural OpenGL spheres are an interim placeholder only. They must not be represented as the final Emilia model.

## 2. Full-body rig

Minimum skeleton:
- root, hips/pelvis, spine, chest, neck, head;
- left/right clavicle, upper arm, lower arm, wrist, hand and finger chains;
- left/right upper leg, lower leg, ankle and foot;
- hair roots and secondary hair chains;
- skirt/cloth chains or equivalent spring/bone controls.

Controls:
- bounded head yaw, pitch and tilt;
- torso lean and sway;
- shoulder, upper-arm, forearm, wrist and finger articulation;
- hip, knee, ankle and foot articulation;
- gaze direction and blink;
- jaw/lip/facial expression;
- secondary hair and cloth motion with damping and collision limits.

## 3. Animation states (preserve the complete set)

1. **IDLE** — relaxed standing, subtle breathing, gentle weight shift, occasional blink, slight hair/cloth motion.
2. **WALKING** — alternating gait, opposite arm swing, hip/torso counter-rotation, foot contact, hair and skirt follow-through.
3. **RUNNING** — faster gait, forward lean, stronger arm swing and secondary motion; controlled landing.
4. **SITTING** — transition into a seated pose; include the user's canonical seated reference pose as a distinct authored pose.
5. **SEATED_IDLE** — natural breathing, small head/hand adjustments and blinking while seated.
6. **STANDING_UP** — believable reverse transition from seated to standing, with balance and cloth settling.
7. **LISTENING** — attentive gaze, subtle head tilt/nod, relaxed shoulders; no exaggerated looping.
8. **THINKING** — brief gaze shift, slight head tilt and restrained hand/arm gesture.
9. **SPEAKING** — phoneme/viseme-driven mouth shapes, jaw motion, blinks, small conversational gestures and expression timing.
10. **HAPPY** — warm smile, brighter eyes, optional small wave or cheerful gesture.
11. **SHY** — gentle gaze aversion, subtle blush, small smile and restrained posture change.
12. **SURPRISED** — brief eye widening, brow lift and mouth opening, then return to a stable state.
13. **SAD** — softened gaze, brow and mouth changes, restrained head/shoulder movement; tears only when context warrants.
14. **WAVING** — shoulder/elbow/wrist/finger-coordinated greeting, with natural return to rest.
15. **TURNING** — eyes lead, then head, shoulders and torso follow; hair/cloth lag naturally.
16. **CONCERNED** — attentive, compassionate expression and gentle posture.
17. **DETERMINED** — steady gaze, composed posture and confident but not aggressive expression.

States must blend smoothly. Avoid snapping, joint pops, foot sliding, clipping, over-rotation or continuous repetitive gestures.

## 4. Facial expression and eye system

Required facial controls:
- neutral, gentle smile, broad smile, shy/blush, surprised, concerned, determined, sad/crying;
- upper/lower eyelids, blink timing, eye direction and pupil tracking;
- eyebrow raise/furrow;
- cheek/blush intensity;
- jaw open/close and lip shapes.

Expression selection should follow interaction context and speech prosody, but remain subtle and respectful. Never force a smile during serious or sad content.

## 5. Speech and listening behavior

- Use Android TTS utterance/range callbacks or a phoneme/viseme-capable speech layer to animate mouth shapes.
- Support silence/rest mouth pose and natural transitions between syllables.
- During listening, keep the mouth closed and use subtle attentive motions.
- During speaking, combine lip-sync with occasional blinks, eye contact and small gestures.
- Do not let arm/head animation obscure lip-sync or destabilize the face.

## 6. Secondary motion

- Hair: layered movement with spring/damping, delayed follow-through and bounded amplitude.
- Cloth: skirt, sleeves, ribbon and loose fabric respond to walking, turning, sitting and stopping.
- Avoid mesh/body intersections and excessive oscillation.
- Secondary motion must pause or settle naturally when the character is still.

## 7. Interaction-to-animation mapping

- App open / waiting -> IDLE or SEATED_IDLE (based on selected presentation).
- Microphone activated / user speaking -> LISTENING.
- Assistant composing a reply -> THINKING.
- TTS playback -> SPEAKING, with lip-sync.
- Positive greeting -> HAPPY, optionally WAVING.
- User asks a question -> LISTENING then THINKING then SPEAKING.
- Serious/emotional reply -> CONCERNED or SAD only when context supports it.
- User selects avatar pose -> SITTING / STANDING / TURNING with explicit transitions.

## 8. Runtime and app integration

- Keep the current Android renderer as a fallback while the production asset pipeline is built.
- Choose and document a real Android GLB/glTF or VRM-capable runtime before integrating the production model; do not fake skeletal support with sphere transforms.
- Keep animation updates frame-rate independent and bounded for mobile devices.
- Pause rendering when the character panel is not visible; release GPU resources safely.
- Expose a small animation controller API to Compose/MainActivity instead of scattering animation logic through UI code.
- Preserve accessibility, battery use and user control.

## 9. Acceptance tests

Visual:
- canonical seated pose remains recognizably matched to the supplied reference;
- face, eyes, hair, ornaments, jewel and costume colors remain consistent across views;
- full body is present and proportionally coherent.

Motion:
- all listed states can be entered and exited;
- transitions are smooth and deterministic;
- no severe clipping, foot sliding, limb twisting or visible joint pops;
- hair/cloth settle without runaway oscillation.

Face/voice:
- blink works without eye mesh distortion;
- expression changes do not alter character identity;
- mouth animation follows TTS and returns to rest after speech;
- listening state does not animate speech mouth.

Performance:
- stable rendering on representative Android devices;
- no leaks after repeated panel open/close;
- animation remains bounded under low frame rate.

## 10. Delivery gates

A phase is complete only when its evidence exists:
1. Blueprint/spec committed (this document).
2. Canonical reference asset stored in the project with user-approved provenance.
3. Production 3D model and rig imported and visually reviewed against the reference.
4. Animation states and transitions implemented.
5. Face, voice lip-sync, hair and cloth systems implemented.
6. Automated tests and Android debug build pass.
7. Physical-device visual and interaction validation completed.

Do not claim phase 3–7 complete based only on the current procedural low-poly preview or a successful compile.
