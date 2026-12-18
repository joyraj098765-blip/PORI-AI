# Emilia free asset audit and integration gate

Audit date: 2026-12-18

## Locked visual target

Use only the user-approved seated 2D anime Emilia artwork as the identity reference: silver/lavender hair, violet eyes, white/lilac outfit, soft face and blue/purple background. A third-party 3D asset is a candidate source mesh only; it must not silently replace or redefine this reference.

## Candidate review

| Candidate | Public listing facts | Decision |
|---|---|---|
| [CGTrader — Re0 Emilia Blender VRM-ready](https://www.cgtrader.com/free-3d-models/character/fantasy-character/re0-emilia-blender-vrm-ready) | Free .blend, 34 MB, rigged, textures/materials listed; creator says only the .blend is textured. Listing labels it Royalty Free License (No AI). | Best technical candidate to inspect first. Downloaded bytes, exact mesh/face match, plugin dependencies, and asset-level rights have not yet been verified. |
| [BOOTH — free Emilia MMD model by きりは屋](https://booth.pm/en/items/6306825) | Free PMX, 68,001 polygons, 7 textures, 55 expression shape keys, semi-standard bones. Listing explicitly says it is for MMD and not intended for VRChat. | Do not integrate as-is. Download requires BOOTH sign-in; the listing does not establish permission for embedding/redistributing it in this Android app. |
| [Sketchfab — Emilia from ReZero by ArgenAru](https://sketchfab.com/3d-models/emilia-from-rezero-248fe525f56447f1a4b8b7884925694d) | Search listing describes a rigged game-ready model with Idle/Running/Jump and FBX/Blend/Unity package, but indicates “Get it on Fab”. | Not treated as a confirmed free downloadable candidate. |
| [Sketchfab — Emilia by 雨宮レン](https://sketchfab.com/3d-models/emilia-8e840080ffc24d5f87e90aadb776ef2e) | Search listing reports free download and CC Attribution. | Needs direct page/download and attribution metadata verification before use. |

## Licensing and distribution gate

- “Free download” is not equivalent to permission to redistribute the source asset inside an APK.
- CGTrader's Royalty Free terms require the model to be incorporated into a product so that users cannot extract/retrieve it as a standalone asset; the terms recommend discussing the intended use with the seller. The listing's No AI condition is respected: this project will not use the model as AI training/generation input.
- Platform-level permission for a 3D file does not automatically grant rights to the underlying Re:Zero/Emilia character. Public app distribution therefore remains a separate rights question.
- No paid asset, paid AI generation, or credit-consuming workflow is approved for this task.

## Android runtime compatibility finding

The current app toolchain is AGP 8.7.3, Kotlin 2.0.21, compileSdk 35, Java/Kotlin target 17, and CI Gradle 8.9 / JDK 17. The current OpenGL ES 2.0 avatar renderer draws procedural geometry; it does not load GLB/GLTF.

SceneView's current 4.x release supports GLB/GLTF in Compose, but its documented current toolchain requires compileSdk 37, AGP 9.4.1, Kotlin 2.3.20 and JDK 21 (or an older pinned SceneView release with a matching toolchain). It is not safe to add the latest SceneView dependency to this project without a coordinated toolchain migration and a clean CI build. Do not add a dependency merely to make the PR look complete.

## Next implementation gates

1. Obtain the exact candidate file through its official download flow (a BOOTH sign-in page was returned for its free download link; CGTrader's public page exposes model metadata but not the file bytes in this session).
2. Inspect the actual model in Blender: identity match against the locked artwork, materials/textures, skeleton, facial shape keys, animation actions, plugin dependencies, and mobile polygon/texture budget.
3. Record the model's readme/license and get creator confirmation where the app embedding/distribution scope is unclear.
4. Convert to GLB with Blender (including baked/portable materials and animation clips); validate the GLB with Khronos glTF Validator.
5. Upgrade the Android renderer/toolchain as a separate tested change, then load the verified GLB from app assets using the modular Character screen. Keep the procedural renderer as an offline fallback until parity is verified.
6. Verify on a physical Android device: seated idle, listen, think, speak/lip-sync, blink, hair motion, memory/performance, and cold start.

## Honest current status

The modular Character screen and state controls are implemented in the current PR branch. The procedural avatar is still a placeholder. No downloaded third-party Emilia mesh, converted GLB/VRM, production humanoid rig, or physical-device validation is claimed by this audit.
