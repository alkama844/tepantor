# TEPANTORER MATH (তেপান্তরের মাঠ) — Version 2.1 Implementation Report

**Version:** `2.1.0` (`versionCode = 3`)  
**Application ID:** `com.android.nafijrahaman.tepantor`  
**SDK Targets:** `minSdk = 21`, `targetSdk = 36`

---

## A. Chasm Physics Bug Analysis & Fix
- **Root Cause Identified:** In Version 2.0, `TerrainSystem.findSupportHeight` checked only the player's current `x` against active gaps without validating top-approach continuity (`prevFootY` / `prevX`) or enforcing a vertical cliff wall on the far bank (`gap.endX`). When a runner walked or fell into a chasm, forward horizontal velocity (`vx`) carried `player.x` past `gap.endX` before `player.y` crossed the death plane, causing the ground resolver to snap `player.y` upward onto the far-bank surface ("far-bank teleportation").
- **Exact Code Fix:**
  - `GameConfig.kt`: Added `CHASM_LIP_CLEARANCE = 0.14f`, `GROUND_TOP_LAND_TOLERANCE = 0.22f`, and `CHASM_DEATH_OFFSET = 4.2f`.
  - `GameEntities.kt`: Added `PlayerEntity.fallingInChasm: Boolean`.
  - `TerrainSystem.kt`:
    - Upgraded `findSupportHeight(x, prevFootY, currFootY, obstacles, prevX)` to verify top-approach eligibility before snapping onto any solid surface adjacent to a gap, while catching high-speed downward sweeps (`prevFootY >= surfaceY - tol && currFootY <= surfaceY + tol`) to prevent tunneling.
    - Added `resolveChasmFarWallX(prevX, currX, prevFootY, currFootY, playerHalfWidth)` which blocks horizontal crossing into the far cliff face **only** when both `prevFootY` and `currFootY` are below `farLipY - CHASM_LIP_CLEARANCE` — ensuring valid top landings are **never** obstructed.
    - Added `findGapContaining`, `findGapOverlapping`, `getChasmDeathBoundaryY`, and `findSafeRecoveryXAfterGap`.
  - `GameEngine.kt` & `GameCamera.kt`: Tracks `fallingInChasm`, zeroes horizontal motion on cliff wall impact so gravity carries the traveler cleanly to Game Over, handles Flying Carpet mid-gap expiry with true gravity resumption, and routes single-use Phoenix Feather chasm rescue onto safe terrain past `gap.endX`.

---

## B. Living World Environment, Settlements, Windmills, Flora & Weather Integration
- **`LivingScenerySystem.kt` (New, Strictly Zero-Collision):**
  - **Settlements & Structures:** Biome-matched houses, desert huts, cottages, wooden cabins, barns, watchtowers, village clusters, arched bridges, wooden fences, and wind-rotating windmills distributed across distant and midground parallax layers (`POOL = 28`).
  - **Nighttime Window Illumination:** `computeNightWindowFactor(env)` keeps windows dark during bright day (`< 0.05`), warms them softly at dusk/night (`> 0.8`), and uses deterministic per-house `litWindowMask` bitmasks so a natural subset of houses remain dark/unlit at night.
  - **Windmills & Chimney Smoke:** Windmill blade angular velocity scales continuously with `EnvironmentSystem.windStrength` (faster in wind/storms, gentle in calm air); occupied houses emit subtle drifting chimney smoke puffs.
  - **Storm Lightning Illumination:** `LivingSceneryRenderer.kt` applies brief pale-blue rim highlights to distant settlement silhouettes synchronized with `EnvironmentSystem.lightningFlash`.
  - **Wind-Swaying Decorative Flora (`POOL = 64`):** Biome-authentic trees, shrubs, grass tufts, wildflowers, fallen branches, and exposed roots strictly excluded from chasm gaps and physically isolated from all collision arrays.
  - **Weather Integration:** Rain, fog, storms, lightning, wind, snow (Frozen Peaks), and sand dust (Golden Dunes) harmonize across all parallax layers while preserving full contrast and readability on gameplay obstacles and rocket warnings.

---

## C. Wildlife & Snake Behavior
- **`WildlifeSystem.kt` + `LivingSceneryRenderer.kt` (Zero-Collision Ambient Wildlife):**
  - Added bounded object pools for **Deer**, **Rabbits**, **Butterflies**, **Fireflies / Wisps**, **Distant Wolves**, and **Decorative Snakes** alongside existing birds, foxes, owls, and the 7-state Eagle Companion.
  - Filtered deterministically by `WorldId`, `TimeOfDayPhase` (e.g., butterflies by day, fireflies & distant wolves at night/twilight), `WeatherType`, and `GraphicsQuality` (ambient density scales cleanly without altering gameplay).
- **Rare Telegraphed Hazard Snakes (`ObstacleKind.HAZARD_SNAKE`):**
  - Spawns rarely (`12%` candidate chance) in **Golden Dunes** and **Emerald Forest** as a non-traversable `ObstacleCategory.AVOID` hazard (`0.86m × 0.62m`).
  - Rendered in `EntityRenderer.kt` with a clear upright coiled hood, forked warning tongue, and glowing eyes so players distinguish it immediately from flat ground-slithering decorative snakes and jump cleanly over it.

---

## D. Mystical Folklore Firework Rockets (Background vs. Gameplay)
- **Strict Separation (`RocketSystem.kt`):**
  - **Background Folklore Rockets (`BackgroundRocketEntity`):** Rare decorative festival rockets rising from distant settlements with soft golden/amber/emerald/violet bursts and **zero** collision or gameplay impact.
  - **Gameplay Folklore Rockets (`GameplayRocketEntity`):** Rare avoidable hazards following `WARNING → FLYING → EXPLODED` in a low jumpable lane (`LOW_LANE_ALTITUDE`) or high duck/stay-low lane (`HIGH_LANE_ALTITUDE`).
- **Guaranteed Relative-Velocity Reaction Time at 10.8 m/s:**
  - Computes actual closing velocity `v_rel = playerVx + rocketSpeed` and places the rocket spawn / warning window so `plannedReactionSeconds >= 1.34s` even at `DifficultyProgression.GLOBAL_MAX_SPEED = 10.8 m/s` (verified in simulation at `>= 1.25s` actual wall-clock crossing time).
- **Fairness, Swept Collision & Superpower Matrix:**
  - Suppressed via `isFairRocketSpawnWindow(...)` during upcoming chasm proximity (`14m`), `fallingInChasm`, active `WorldTransitionPhase`, or overlapping obstacle clusters.
  - Swept segment-AABB collision prevents max-speed tunneling; `consumed` flag enforces single-hit idempotency.
  - Deterministic interactions: **Golden Talisman** absorbs hit & explodes rocket; **Thunder Power** waves destroy rockets mid-air (`+45` score); **Flying Carpet** clears low-lane rockets overhead; **Phoenix Feather** rescues once; **Wind Spirit** provides speed only (no invulnerability).
  - Minimal non-blocking right-edge HUD badge (`INCOMING` / `সাবধান`) in `GameplayHudOverlay.kt` + 3 synthesized cues (`ROCKET_WARNING`, `ROCKET_LAUNCH`, `ROCKET_EXPLODE`).
- **100% Graphics-Tier Parity:** Gameplay rocket physics, hitboxes, visibility, trajectory warning lines, and timing are completely independent of `GraphicsQuality` (`LOW`, `MEDIUM`, `HIGH`, `AUTO`).

---

## E. Audio Asset Safety & Optimization
- **Original WAV Masters Preserved:** All 5 uncompressed WAV masters (`59 MB` total) were moved untouched into `/audio_masters/` at the repository root (outside `app/src/main/assets/`).
- **Runtime Conversion to Ogg Vorbis:** Encoded at `192 kbps` stereo `44.1 kHz` (`libvorbis`) in `app/src/main/assets/audio/`, verified via `ffprobe` for exact duration and stereo channel retention:
  - `birds-in-the-jungle.ogg`: `1,532,677 B` (`60.83s`) — down from `16 MB` WAV
  - `evil-storm.ogg`: `1,913,112 B` (`99.73s`) — down from `17 MB` WAV
  - `night-forest-with--insects.ogg`: `2,200,164 B` (`84.00s`) — down from `15 MB` WAV
  - `wind-blowing-ambience.ogg`: `947,605 B` (`61.84s`) — down from `11 MB` WAV
  - `wolves-at-scary-forest.ogg`: `225,705 B` (`9.74s`) — down from `1.7 MB` WAV
- **Preserved Assets & Fallbacks:** `background.mp3` (`2,823,039 B`), all V1/V2 synthesized SoundPool SFX (`tepantor_sfx_v5`), optional `eagle-call.wav` / `fox-call.wav` drop-in hooks, and `AmbientAudioController` `.ogg` → `.wav` (`StreamingWavLooper`) fallback remain fully intact.
- **APK Packaging Audit:** Confirmed **`0` `.wav` files** inside `apk/tepantor-signed-release.apk` (`unzip -l` check passed) and `Stored` (uncompressed) packaging for `.mp3` and `.ogg` (`noCompress += listOf("mp3", "ogg")`) for API 21+ `MediaPlayer` streaming.

---

## F. APK Size & Performance Impact
| Artifact / Component | v2.0.0 Baseline | v2.1.0 Final | Delta |
| :--- | ---: | ---: | ---: |
| **Signed Release APK (`apk/tepantor-signed-release.apk`)** | `66,671,683 B` (`63.58 MiB`) | **`12,381,610 B` (`11.81 MiB`)** | **`-54,290,073 B` (`-51.78 MiB` / `-81.43%`)** |
| **Bundled Audio (`assets/audio/`)** | `63,956,867 B` (`61.00 MiB`) | **`9,642,302 B` (`9.20 MiB`)** | **`-54,314,565 B` (`-51.80 MiB` / `-84.92%`)** |
| **Single Minified `classes.dex`** | `1,959,500 B` (`993 KB` zip) | **`1,997,928 B` (`1,017 KB` zip)** | `+38 KB` (+24 KB zip) |

- **Zero-Allocation Hot Loop & Adaptive Pacing:** All new scenery, wildlife, and rocket systems use fixed-capacity pre-allocated arrays (zero per-frame heap allocations in `update()`/`render()`), `DynamicBatch2D` expanded safely to `10,240` triangles, and `AdaptiveGraphicsController` (`LOW`/`MEDIUM`/`HIGH`/`AUTO`) scales only decorative background density for stable device-appropriate frame pacing without altering gameplay physics or hazard visibility.

---

## G. Files Changed
- **Added Files:**
  - `app/src/main/java/com/android/nafijrahaman/tepantor/game/world/LivingScenerySystem.kt`
  - `app/src/main/java/com/android/nafijrahaman/tepantor/game/world/RocketSystem.kt`
  - `app/src/main/java/com/android/nafijrahaman/tepantor/game/rendering/LivingSceneryRenderer.kt`
  - `app/src/test/java/com/android/nafijrahaman/tepantor/Version21PhysicsAndLivingWorldTest.kt`
  - `audio_masters/{birds-in-the-jungle,evil-storm,night-forest-with--insects,wind-blowing-ambience,wolves-at-scary-forest}.wav` (archived outside `assets/`)
  - `app/src/main/assets/audio/{birds-in-the-jungle,evil-storm,night-forest-with--insects,wind-blowing-ambience,wolves-at-scary-forest}.ogg`
  - `VERSION_2_1_IMPLEMENTATION_REPORT.md`
- **Modified Files:**
  - `app/build.gradle.kts` (`versionCode = 3`, `versionName = "2.1.0"`, `noCompress += listOf("mp3", "ogg")`)
  - `game/GameConfig.kt`, `game/entities/GameEntities.kt`, `game/GameState.kt`
  - `game/world/TerrainSystem.kt`, `game/camera/GameCamera.kt`, `game/wildlife/WildlifeSystem.kt`, `game/procedural/SegmentGenerator.kt`, `game/GameEngine.kt`
  - `game/rendering/GameRenderer.kt`, `game/rendering/WorldBackdropRenderer.kt`, `game/rendering/EntityRenderer.kt`
  - `game/audio/AudioEnvironment.kt`, `game/audio/AmbientAudioController.kt`, `game/audio/SoundEffectController.kt`
  - `ui/screens/GameplayHudOverlay.kt`, `res/values/strings.xml`, `res/values-bn/strings.xml`
  - `app/src/test/java/com/android/nafijrahaman/tepantor/GameEnginePhysicsAndGameplayTest.kt`
  - `CHANGELOG.md`, `ASSET_INVENTORY.md`, `AUDIO_ASSETS.md`, `GAMEPLAY_SYSTEMS.md`
  - `apk/tepantor-signed-release.apk` (rebuilt & verified v2.1.0 signed release APK)
- **Moved Out of APK Assets (Preserved in `/audio_masters/`):**
  - Removed the 5 `.wav` duplicates from `app/src/main/assets/audio/` after verified archival to `/audio_masters/` and Ogg Vorbis conversion.

---

## H. Automated Verification Results (JVM & Robolectric — Distinct from Device Testing)
> **Scope Disclosure:** All tests below were executed in the headless Linux build container via Gradle JVM JUnit and Robolectric. **No physical Android device or Android Emulator was executed in this container**; real-device verification must follow Section J below.

| Command / Test Suite | Result | Details |
| :--- | :--- | :--- |
| `compile_applet` (Debug APK) | **PASSED** | Zero errors |
| `GameEnginePhysicsAndGameplayTest` (V1/V2 Regression) | **20/20 PASSED** | 0 failed, 0 skipped (includes updated `/audio_masters/` + `.ogg` audit) |
| `PersistenceAndProgressionTest` (Robolectric SDK 36) | **7/7 PASSED** | 0 failed, 0 skipped (save compatibility, backup/restore, unlock persistence) |
| `Version2SystemsTest` (V2 Regression) | **15/15 PASSED** | 0 failed, 0 skipped (all 6 powers, manual slide, `600m`/`1500m`/`2500m` unlocks, safe transitions, continuous speed, scoring) |
| `Version21PhysicsAndLivingWorldTest` (New V2.1 Suite) | **19/19 PASSED** | 0 failed, 0 skipped (all 7 chasm scenarios, rocket reaction time at `10.8 m/s`, unfair-state suppression, swept collision/idempotency, superpower matrix, `LOW`/`MEDIUM`/`HIGH`/`AUTO` parity, living scenery, night windows, windmills/lightning, wildlife, `HAZARD_SNAKE`, audio packaging) |
| **Total Automated Test Pass Rate** | **61/61 PASSED** | `gradle :app:testDebugUnitTest --rerun-tasks` (`BUILD SUCCESSFUL`) |
| `gradle :app:assembleRelease` | **PASSED** | R8 minification, resource shrinking, `lintVitalRelease` clean |
| `aapt2 dump badging` | **PASSED** | `com.android.nafijrahaman.tepantor`, `versionCode=3`, `versionName=2.1.0`, `minSdk=21`, `targetSdk=36` |
| `apksigner verify --print-certs` | **PASSED** | Exit code 0, SHA-256 cert `0f3d08782ab7c06b2079c9f11ba5cad94ff7751b03f357b83f5c57475019767d` |
| `unzip -l` WAV leakage audit | **PASSED** | `ZERO_WAV_IN_APK` confirmed |

---

## I. Release Artifact Summary
- **Path:** `apk/tepantor-signed-release.apk`
- **Package / Version:** `com.android.nafijrahaman.tepantor` — `versionName = "2.1.0"` (`versionCode = 3`)
- **Size:** `12,381,610 bytes` (`11.81 MiB`)
- **SHA-256:** `7cf1bb673504cf1da9b373c9a2244732c78c000fe75b511dd0f0f2246aabd65a`
- **Signing & Upgrade Compatibility:** Signed with the exact same project signing certificate (`0f3d0878...67d`) as v2.0.0 (`versionCode = 2`), preserving seamless in-place upgrades and existing JSON save files.

---

## J. Manual Real-Device Verification Checklist (To Execute on Physical Hardware / Emulator)
Perform the following checks on at least one modern Android device (API 30–36) and, if available, one older/low-end device (API 21–26):

1. **In-Place Upgrade & Save Compatibility:**
   - [ ] Install v2.1.0 (`apk/tepantor-signed-release.apk`) directly over an existing v2.0.0 installation; confirm existing high score, unlocked worlds (`0m`/`600m`/`1500m`/`2500m`), language (`EN`/`BN`), and audio/graphics settings load intact.
2. **Chasm Physics & Visual Feel:**
   - [ ] Walk directly into a chasm: verify traveler drops smoothly under gravity with zero snap/teleport onto the far bank and reaches Game Over.
   - [ ] Perform early, ideal, and late coyote-edge jumps across chasms: verify clean far-bank landings without clipping or tunneling.
   - [ ] Jump deliberately short: verify traveler hits the vertical far cliff face and falls cleanly.
   - [ ] Carry **Flying Carpet** over a chasm (crossing + mid-gap expiry) and **Phoenix Feather** (single rescue onto safe far bank, second fall ends run).
3. **Living World Scenery, Wildlife & Weather:**
   - [ ] Play across all 4 worlds during Day, Sunset, and Night: verify distant houses, barns, bridges, fences, wind-rotating windmills, warm nighttime lit windows (with some houses unlit), drifting chimney smoke, and wind-swaying trees/flora never block or collide with the runner.
   - [ ] Observe Storm weather: verify lightning flashes briefly illuminate distant settlements while keeping obstacles and chasm edges clearly legible.
   - [ ] Spot decorative wildlife (deer, rabbits, butterflies, fireflies, distant wolves, decorative snakes) and confirm rare upright coiled `HAZARD_SNAKE` in Golden Dunes / Emerald Forest is clearly readable and jumpable.
4. **Mystical Folklore Rockets:**
   - [ ] Observe decorative distant background rockets (no collision) vs. rare gameplay rockets with dashed trajectory line + right-edge `INCOMING` / `সাবধান` badge.
   - [ ] Verify gameplay rockets feel fair at high speed, never spawn mid-chasm/transition, and interact cleanly with Golden Talisman, Thunder Power, and Flying Carpet.
5. **Audio Playback & Gapless Looping (API 21+):**
   - [ ] Listen through full loop boundaries for `background.mp3` and all 5 `.ogg` tracks (`birds-in-the-jungle.ogg`, `evil-storm.ogg`, `night-forest-with--insects.ogg`, `wind-blowing-ambience.ogg`, `wolves-at-scary-forest.ogg`) — verify clean stereo playback, smooth crossfades, and zero pops/stutters or `MediaPlayer` errors in Logcat.
   - [ ] Verify all V1, V2, and new V2.1 rocket SFX play crisply and respect Master/Music/SFX/Ambience/Wildlife/Weather volume sliders and pause/background lifecycle.
6. **Touch Responsiveness & Graphics Quality Tiers (`LOW`, `MEDIUM`, `HIGH`, `AUTO`):**
   - [ ] Verify tap-to-jump, hold-to-flip/glide, swipe-right Solar Surge, and swipe-down manual slide remain responsive across all 4 graphics modes.
   - [ ] Switch between `LOW`, `MEDIUM`, `HIGH`, and `AUTO`: confirm decorative background density adjusts smoothly for stable device-appropriate frame pacing while obstacle hitboxes, visibility, and rocket warning timing stay identical.
