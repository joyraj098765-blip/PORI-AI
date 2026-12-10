# PORI AI Adaptive UI validation

## Responsive behavior
The holographic dashboard reads the current Android window width in dp and adapts:
- below 360dp: 2 feature columns and compact avatar
- 360dp–599dp: 3 feature columns
- 600dp–839dp: 4 feature columns and larger avatar
- 840dp and above: 5 feature columns, larger avatar, and content capped at 1100dp

The dashboard content scrolls vertically so short displays do not clip the feature grid or navigation. The bottom navigation can scroll horizontally on narrow windows. Sizing is based on dp rather than hard-coded device pixel dimensions.

## Automated tests
Run:
```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

## Device / emulator acceptance matrix
Capture screenshots and verify navigation, text clipping, card tap targets, and scroll behavior at:
- 320dp compact phone
- 360dp and 393dp phone widths
- 600dp foldable / compact tablet
- 840dp and 1024dp tablet widths
- portrait and landscape
- foldable closed / open window sizes

A passing JVM test or successful APK build does not replace screenshot comparison or physical-device validation. The supplied design references remain the visual acceptance target; adaptive layout behavior alone does not establish pixel-perfect visual completion.
