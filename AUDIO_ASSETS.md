# Audio Assets — TEPANTORER MATH (তেপান্তরের মাঠ) (Version 2.1.0)

## Storage Location, Master Preservation & Technical Configuration
- **Original Uncompressed Masters (`/audio_masters/`):** All 5 original `.wav` master recordings (`59 MB` total) are preserved untouched in `/audio_masters/` at the repository root — strictly outside `app/src/main/assets/` so they are **never packaged into the APK** (`0` `.wav` files verified in `apk/tepantor-signed-release.apk`).
- **Runtime Offline Assets (`app/src/main/assets/audio/`):** All 6 active audio files (`background.mp3` + 5 high-bitrate `192 kbps` stereo `44.1 kHz` Ogg Vorbis `.ogg` loops) total **`9,642,302 bytes` (`9.20 MiB`)** and play 100% offline.
- **Packaging & Streaming:** `app/build.gradle.kts` sets `noCompress += listOf("mp3", "ogg")` so `MediaPlayer` streams directly from `AssetManager.openFd(...)` on Android API 21+ with zero double-compression overhead and zero gameplay-thread blocking.
- **Optional WAV Fallback Preserved:** `AmbientAudioController.kt` automatically checks for `.ogg` assets first and falls back transparently to `.wav` (including `StreamingWavLooper` / `StreamingOneShotWavPlayer` for 24-bit PCM WAVs) if a developer replaces any asset with a `.wav` file.

---

## Bundled Runtime Audio Mapping Table (All 6 Files Active)

| Exact Filename | Bundled Path | Exact Size | Duration | Active Environments | Playback Engine | Volume Channel |
| :--- | :--- | ---: | ---: | :--- | :--- | :--- |
| `background.mp3` | `app/src/main/assets/audio/background.mp3` | 2,823,039 B | Original | All scenes (ducked in Menu, Pause, Storm) | `MusicController` (`MediaPlayer`) | `Master × Music` |
| `birds-in-the-jungle.ogg` | `app/src/main/assets/audio/birds-in-the-jungle.ogg` | 1,532,677 B | 60.83s | `FOREST_DAY` (Emerald Forest daytime) only | `AmbientAudioController` (`MediaPlayer` + WAV fallback) | `Master × Wildlife` |
| `evil-storm.ogg` | `app/src/main/assets/audio/evil-storm.ogg` | 1,913,112 B | 99.73s | `STORM` weather (scales with `stormIntensity`) | `AmbientAudioController` (`MediaPlayer` + WAV fallback) | `Master × Weather` |
| `night-forest-with--insects.ogg` | `app/src/main/assets/audio/night-forest-with--insects.ogg` | 2,200,164 B | 84.00s | `DESERT_NIGHT`, `FOREST_NIGHT`, `MYSTERIOUS_FOREST`, subtle dusk | `AmbientAudioController` (`MediaPlayer` + WAV fallback) | `Master × Ambience` |
| `wind-blowing-ambience.ogg` | `app/src/main/assets/audio/wind-blowing-ambience.ogg` | 947,605 B | 61.84s | `WINDY` (incl. Snow), `DESERT_DAY`, `DESERT_SUNSET`, `STORM`, gentle breeze | `AmbientAudioController` (`MediaPlayer` + WAV fallback) | `Master × Ambience` |
| `wolves-at-scary-forest.ogg` | `app/src/main/assets/audio/wolves-at-scary-forest.ogg` | 225,705 B | 9.74s | Strictly `MYSTERIOUS_FOREST` and `FOREST_NIGHT` (48–92s cooldown) | `OneShotLayer` (`MediaPlayer` + WAV fallback) | `Master × Wildlife` |

---

## Optional Drop-In Audio Slots (Preserved & Ready)

| Exact Filename | Expected Path | Trigger Condition | Behavior When Absent |
| :--- | :--- | :--- | :--- |
| `eagle-call.wav` | `app/src/main/assets/audio/eagle-call.wav` | Eagle Companion takeoff / soaring / return | Silently skipped; never substituted with wolf/jungle audio |
| `fox-call.wav` | `app/src/main/assets/audio/fox-call.wav` | Ambient biome fox sightings (`AudioCue.FOX_CALL`) | Subtle procedural `SoundPool` fox-yip fallback; promotes automatically if real `.wav` added |

---

## Synthesized SoundPool SFX (`SoundEffectController.kt`, cache `tepantor_sfx_v5`)
All V1 & V2 synthesized cues remain completely preserved, plus 3 new Version 2.1 Mystical Rocket cues:
- **Core Movement & Progression:** `JUMP`, `LAND_SOFT`, `LAND_PERFECT`, `TRICK_COMPLETE`, `GLIDE_DEPLOY`, `BOOST_START`, `OBSTACLE_SMASH`, `CRASH`, `MISSION_COMPLETE`, `WORLD_UNLOCKED`, `UI_CLICK`.
- **V2 Magical Powers & Transitions:** `POWER_PICKUP`, `POWER_TALISMAN_SHIELD`, `POWER_CARPET_FLY`, `POWER_WIND_SPIRIT`, `POWER_FOREST_BLESSING`, `POWER_THUNDER_ZAP`, `POWER_PHOENIX_REVIVE`, `POWER_EXPIRE`, `WORLD_TRANSITION`.
- **V2.1 Mystical Folklore Rockets (`Master × Sound Effects`):**
  - `ROCKET_WARNING` — crisp resonant folklore telegraph chime when a gameplay rocket enters `WARNING`.
  - `ROCKET_LAUNCH` — airy mystical spark-whoosh on rocket launch.
  - `ROCKET_EXPLODE` — stylized folklore firework crackle-pop on shield block, Thunder Wave intercept, or collision.
- **Wildlife & Weather Accents:** `OWL_CALL`, `BIRD_FLUTTER`, `FOX_CALL` (`Master × Wildlife`), `THUNDER_DISTANT` (`Master × Weather`).
