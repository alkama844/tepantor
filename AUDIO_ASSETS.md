# Audio Assets — TEPANTORER MATH (তেপান্তরের মাঠ)

## Storage Location & Technical Configuration
All bundled audio assets live in **`app/src/main/assets/audio/`** and are loaded offline via Android `AssetManager.openFd(...)`.

- **`assets/audio/` vs `res/raw/`**: Android's `res/raw/` compiler forbids hyphens (`-`) and double hyphens (`--`). Keeping files in `app/src/main/assets/audio/` preserves exact filenames cleanly.
- **Uncompressed Packaging**: `app/build.gradle.kts` sets `androidResources { noCompress += listOf("wav", "mp3") }` so `AssetManager.openFd(...)` works reliably across Android 5.0 (API 21) through Android 16 (API 36).

## Bundled Asset Mapping Table

| Exact Filename | Bundled Path | Active Environments | Playback Type | Loop Behavior | Volume Channel | Status |
|---|---|---|---|---|---|---|
| `background.mp3` | `app/src/main/assets/audio/background.mp3` | All scenes (smoothly ducked in Menu, Pause, and Storm) | `MediaPlayer` | Seamless continuous loop | `Master × Music` | **Bundled & Verified** |
| `evil-storm.wav` | `app/src/main/assets/audio/evil-storm.wav` | `STORM` weather only (ramps smoothly with `stormIntensity`) | `MediaPlayer` | Looping during storm, faded out otherwise | `Master × Weather` | **Bundled & Verified** |
| `birds-in-the-jungle.wav` | `app/src/main/assets/audio/birds-in-the-jungle.wav` | `FOREST_DAY` only (never played in empty desert, night, or storm) | `MediaPlayer` | Looping with smooth crossfade | `Master × Wildlife` | **Bundled & Verified** |
| `night-forest-with--insects.wav` | `app/src/main/assets/audio/night-forest-with--insects.wav` | `DESERT_NIGHT`, `FOREST_NIGHT`, `MYSTERIOUS_FOREST`, subtle dusk fade in `DESERT_SUNSET` | `MediaPlayer` | Looping with smooth crossfade | `Master × Ambience` | **Bundled & Verified** |
| `wind-blowing-ambience.wav` | `app/src/main/assets/audio/wind-blowing-ambience.wav` | Primary in `WINDY`, `DESERT_DAY`, `DESERT_SUNSET`, `STORM`; gentle breeze in open scenes | `MediaPlayer` | Looping with smooth crossfade | `Master × Ambience` | **Bundled & Verified** |
| `wolves-at-scary-forest.wav` | `app/src/main/assets/audio/wolves-at-scary-forest.wav` | Strictly restricted to `MYSTERIOUS_FOREST` and `FOREST_NIGHT` (never daytime desert or storms) | `MediaPlayer` (one-shot) | Occasional non-overlapping cue (48–92s randomized cooldown) | `Master × Wildlife` (attenuated ceiling) | **Bundled & Verified** |

## Optional / Missing Asset Slot (Asset-Ready)

| Exact Filename | Expected Path | Active Environments | Playback Type | Volume Channel | Status |
|---|---|---|---|---|---|
| `eagle-call.wav` | `app/src/main/assets/audio/eagle-call.wav` | Eagle Companion takeoff / soaring / return moments (rare cooldown-gated) | `MediaPlayer` (one-shot) | `Master × Wildlife` | **Not Bundled (Optional)** |

- **Behavior when absent**: `AmbientAudioController` checks for `audio/eagle-call.wav` safely at startup and silently skips playback when absent. The app **never** substitutes wolf, jungle bird, or synthetic audio for eagle calls. Dropping a real `eagle-call.wav` file into `app/src/main/assets/audio/` automatically activates eagle calls with no code changes.

## Gameplay SoundPool SFX
Handled offline by `SoundEffectController.kt` (cached locally on first launch):
- Movement, tricks & unlocks: `JUMP`, `LAND_SOFT`, `LAND_PERFECT`, `TRICK_COMPLETE`, `GLIDE_DEPLOY`, `BOOST_START`, `OBSTACLE_SMASH`, `CRASH`, `MISSION_COMPLETE`, `WORLD_UNLOCKED`, `UI_CLICK` (`Master × Sound Effects`).
- Subtle ambient wildlife accents: `OWL_CALL`, `BIRD_FLUTTER` (`Master × Wildlife`).
- Distant thunder synchronized with storm sheet lightning: `THUNDER_DISTANT` (`Master × Weather`).
