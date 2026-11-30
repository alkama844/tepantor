# TEPANTORER MATH (তেপান্তরের মাঠ) — Asset Inventory (Version 2.1.0)

## 1. APK Size Audit Summary (v1.x → v2.0.0 → v2.1.0)
Measured directly from the built signed release artifacts (`apk/tepantor-signed-release.apk`):

| Metric | v1.x Baseline | v2.0.0 Release | Final v2.1.0 Release | Delta (v2.0.0 → v2.1.0) |
| :--- | ---: | ---: | ---: | ---: |
| **Total Signed Release APK** | **82,572,370 B** (78.75 MiB) | **66,671,683 B** (63.58 MiB) | **12,381,610 B** (11.81 MiB) | **-54,290,073 B (-51.78 MiB / -81.43%)** |
| **`assets/audio/` inside APK** | 63,956,867 B (61.00 MiB) | 63,956,867 B (61.00 MiB) | **9,642,302 B (9.20 MiB)** | **-54,314,565 B (-51.80 MiB / -84.92%)** |
| **`.wav` files inside APK** | 5 files (61.1 MB) | 5 files (61.1 MB) | **0 files (0 B)** | **All 5 masters archived in `/audio_masters/`** |
| **DEX (`classes.dex` uncompressed)** | 41.5 MB (2 DEX) | 1.96 MB (1 DEX) | **2.00 MB (1,997,928 B, 1 DEX)** | +38 KB (V2.1 systems) |
| **DEX (`classes.dex` compressed)** | ~13.0 MB | 993,017 B (0.95 MiB) | **1,016,853 B (0.97 MiB)** | +23.8 KB |
| **`app/src/main/res/drawable/` (on disk)** | 6.7 MB | 1.2 MB | **1.2 MB** | 0 B (4 WebP q86 vistas + emblem preserved) |

> **Cumulative Size Reduction (v1.x → v2.1.0):** **-70,190,760 bytes (-66.94 MiB / -85.01%)** while adding living settlements, windmills, wind-swaying flora, expanded wildlife, hazard snakes, and mystical folklore rockets — all with zero additional image/binary bloat.

---

## 2. Archived Original WAV Masters (Repository-Only, Excluded from APK)
All 5 original uncompressed WAV masters are preserved bit-for-bit untouched in `/audio_masters/` outside `app/src/main/assets/` and verified absent from `apk/tepantor-signed-release.apk`:

| Master File (`/audio_masters/`) | Format | Duration | Size |
| :--- | :--- | ---: | ---: |
| `audio_masters/birds-in-the-jungle.wav` | 24-bit `WAVE_FORMAT_EXTENSIBLE` 44.1 kHz Stereo | 60.83s | 16 MB |
| `audio_masters/evil-storm.wav` | 16-bit PCM 44.1 kHz Stereo | 99.73s | 17 MB |
| `audio_masters/night-forest-with--insects.wav` | 16-bit PCM 44.1 kHz Stereo | 84.00s | 15 MB |
| `audio_masters/wind-blowing-ambience.wav` | 16-bit PCM 44.1 kHz Stereo | 61.84s | 11 MB |
| `audio_masters/wolves-at-scary-forest.wav` | 16-bit PCM 44.1 kHz Stereo | 9.74s | 1.7 MB |

---

## 3. Runtime Bundled Audio Assets (`app/src/main/assets/audio/`)
Packaged uncompressed (`noCompress += listOf("mp3", "ogg")`) for direct API 21+ `MediaPlayer` `AssetFileDescriptor` streaming:

| File | Format | Exact APK Size | Duration | Playback Engine | Status |
| :--- | :--- | ---: | ---: | :--- | :--- |
| `assets/audio/background.mp3` | MP3 (untouched original) | 2,823,039 B | Original | `MusicController` (`MediaPlayer`) | Bundled & Active |
| `assets/audio/birds-in-the-jungle.ogg` | Ogg Vorbis 192 kbps 44.1 kHz Stereo | 1,532,677 B | 60.83s | `AmbientAudioController` (`MediaPlayer` + `.wav` fallback) | Bundled & Active |
| `assets/audio/evil-storm.ogg` | Ogg Vorbis 192 kbps 44.1 kHz Stereo | 1,913,112 B | 99.73s | `AmbientAudioController` (`MediaPlayer` + `.wav` fallback) | Bundled & Active |
| `assets/audio/night-forest-with--insects.ogg` | Ogg Vorbis 192 kbps 44.1 kHz Stereo | 2,200,164 B | 84.00s | `AmbientAudioController` (`MediaPlayer` + `.wav` fallback) | Bundled & Active |
| `assets/audio/wind-blowing-ambience.ogg` | Ogg Vorbis 192 kbps 44.1 kHz Stereo | 947,605 B | 61.84s | `AmbientAudioController` (`MediaPlayer` + `.wav` fallback) | Bundled & Active |
| `assets/audio/wolves-at-scary-forest.ogg` | Ogg Vorbis 192 kbps 44.1 kHz Stereo | 225,705 B | 9.74s | `OneShotLayer` (`MediaPlayer` + `.wav` fallback) | Bundled & Active |
| `assets/audio/eagle-call.wav` *(optional)* | WAV | — | — | Optional drop-in hook | Not Bundled (skips cleanly) |
| `assets/audio/fox-call.wav` *(optional)* | WAV | — | — | Optional drop-in hook | Not Bundled (procedural fallback) |

---

## 4. App Icon, Vistas & Fonts (Unchanged from v2.0.0)
- **App Icon & Crest:** `ic_tepantor_logo.png` (429 KB) + adaptive launcher icon set (`mipmap-anydpi-v26` + `mdpi`–`xxxhdpi`).
- **4 Hand-Painted World Vistas (WebP q86):**
  - `img_vista_golden_dunes_1796033585682.webp` (145 KB)
  - `img_vista_emerald_forest_1796033588243.webp` (191 KB)
  - `img_vista_frozen_peaks_1796033589965.webp` (185 KB)
  - `img_vista_forgotten_kingdom_1796033589962.webp` (179 KB)
- **Bundled Fonts:** `cinzel_{regular,bold}.ttf`, `noto_sans_bengali_{regular,medium,semibold,bold}.ttf`, `jetbrains_mono_{regular,bold}.ttf`.

---

## 5. Procedural OpenGL ES 2.0 Visual Systems (Zero Extra Binary Assets)
- **`LivingSceneryRenderer.kt` (New in v2.1.0):** Distant & midground settlements (houses, desert huts, cabins, barns, watchtowers, villages, bridges, fences), wind-rotating windmills, warm nighttime illuminated windows (with dark houses for variety), drifting chimney smoke, lightning rim illumination, decorative wind-swaying flora (trees, shrubs, grass, wildflowers, branches, roots), expanded wildlife (deer, rabbits, butterflies, fireflies, distant wolves, decorative snakes), shaded chasm cliff faces, decorative background folklore rockets, and quality-invariant gameplay rockets with dashed trajectory warnings.
- **`EntityRenderer.kt`, `CharacterAndEagleRenderer.kt`, `WorldBackdropRenderer.kt`, `ParticlePool.kt`:** All V2 systems plus upright coiled `ObstacleKind.HAZARD_SNAKE` and expanded `DynamicBatch2D(10240)` triangle budget.
