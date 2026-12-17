# Dice Vision 3D

Android prototype that uses the rear camera to detect up to three red dice, estimate white pip counts, and show their sum.

## Build on GitHub Actions

1. Upload the **contents** of this folder to the root of your GitHub repository, preserving folders (especially `.github/workflows`, `app/src/main/java`, and `app/src/main/res`).
2. Open the **Actions** tab and run **Build Dice Vision APK** (or push to `main`).
3. Open the successful workflow run and download the `DiceVision-APK` artifact.

The detector is a heuristic prototype, not a trained AI model. Lighting, glare, camera angle, background colors, and occluded pips can affect recognition. Test with real dice before relying on its results.
