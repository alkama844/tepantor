# TEPANTORER MATH (তেপান্তরের মাঠ) — Changelog

## v2.1.0 (`versionCode = 3`) — Chasm Physics Fix, Living World Scenery, Expanded Wildlife, Mystical Folklore Rockets & Ogg Vorbis Audio Optimization

### Chasm Physics & Fall Bug Fix (`TerrainSystem.kt`, `GameEngine.kt`, `GameCamera.kt`)
- Eliminated the far-bank teleportation bug where walking or falling into a chasm could snap the traveler onto the far edge.
- Added swept top-approach landing (`TerrainSystem.findSupportHeight(..., prevX)`) to prevent high-speed tunneling onto legitimate far-bank landings while strictly rejecting snap-up from below the cliff lip.
- Added vertical far cliff wall blocking (`TerrainSystem.resolveChasmFarWallX(...)`) so players falling short collide with the cliff face and fall cleanly under gravity to Game Over — while never blocking valid top landings.
- Verified early jumps, ideal jumps, late coyote-time jumps, falling short, direct walk-in, Flying Carpet crossing & mid-gap expiration, and single-use Phoenix Feather rescue to safe ground past the chasm.

### Living World Scenery, Windmills, Nighttime Windows & Weather Integration (`LivingScenerySystem.kt`, `LivingSceneryRenderer.kt`, `WorldBackdropRenderer.kt`)
- Added strictly zero-collision distant and midground settlements across all 4 worlds: houses, desert huts, cottages, wooden cabins, barns, watchtowers, villages, bridges, wooden fences, and wind-rotating windmills.
- Added warm nighttime illuminated house windows (off during bright day, glowing softly at night, with a subset of houses remaining dark/unlit for natural realism), drifting chimney smoke, and storm lightning rim illumination across distant settlements.
- Added wind-responsive decorative flora (trees, shrubs, grass tufts, wildflowers, fallen branches, exposed roots) strictly separated from interactive obstacles and never spawning inside chasm gaps.
- Integrated rain, fog, storms, lightning, wind, snow, and sand dust cleanly across all layers without obscuring gameplay hazards.

### Expanded Wildlife & Rare Telegraphed Hazard Snakes (`WildlifeSystem.kt`, `SegmentGenerator.kt`, `EntityRenderer.kt`)
- Expanded strictly zero-collision pooled wildlife filtered by biome, time of day, and weather: Deer, Rabbits, Butterflies, Fireflies/Wisps, Distant Wolves, and Decorative Snakes (alongside existing birds, foxes, owls, and Eagle Companion).
- Added rare, clearly telegraphed jumpable `ObstacleKind.HAZARD_SNAKE` (`0.86m × 0.62m`) in Golden Dunes and Emerald Forest with distinct upright coiled silhouette and glowing warning tongue/eyes.

### Mystical Folklore Firework Rockets (`RocketSystem.kt`, `EntityRenderer.kt`, `GameplayHudOverlay.kt`)
- Strictly separated decorative **Background Folklore Rockets** (zero collision, distant festival launches) from avoidable **Gameplay Folklore Rockets**.
- Guaranteed a minimum warning-to-impact reaction window (`>= 1.34s`) computed from actual relative player + rocket closing velocity even at `GLOBAL_MAX_SPEED = 10.8 m/s`.
- Suppressed gameplay rocket spawns during chasm proximity, chasm falls, world transitions, and dense obstacle clusters; implemented swept high-speed collision, single-hit `consumed` idempotency, deterministic superpower interactions (Golden Talisman absorption, Thunder Wave mid-air destruction, Flying Carpet clearance, Phoenix rescue, no Wind Spirit invulnerability), and a subtle right-edge HUD warning badge.
- Guaranteed **100% identical** gameplay physics, collision hitboxes, obstacle visibility, and rocket warning timing across `LOW`, `MEDIUM`, `HIGH`, and `AUTO` graphics modes.

### Audio Optimization & Master Safety (`audio_masters/`, `assets/audio/`, `AmbientAudioController.kt`, `SoundEffectController.kt`)
- Archived all 5 original uncompressed `.wav` masters untouched in `/audio_masters/` (outside `app/src/main/assets/`), verified **0 `.wav` files** packaged in the release APK.
- Converted the 5 runtime ambience/wildlife loops to 192 kbps stereo 44.1 kHz Ogg Vorbis (`.ogg`) in `app/src/main/assets/audio/` (`noCompress += listOf("mp3", "ogg")`), reducing runtime audio from **61.00 MiB → 9.20 MiB** while preserving `background.mp3`, optional `eagle-call.wav`/`fox-call.wav` drop-in hooks, and `StreamingWavLooper` fallback.
- Added 3 synthesized rocket cues (`ROCKET_WARNING`, `ROCKET_LAUNCH`, `ROCKET_EXPLODE`, cache `tepantor_sfx_v5`) while preserving all V1/V2 SFX untouched.
- **Measured Release APK Size:** Reduced from **66,671,683 bytes (63.58 MiB)** in v2.0.0 to **12,381,610 bytes (11.81 MiB)** in v2.1.0 (**-54,290,073 bytes / -51.78 MiB / -81.43%**).

### Automated Testing
- Added `Version21PhysicsAndLivingWorldTest.kt` (19 deterministic tests) alongside all 42 existing V1/V2 regression tests (**61/61 passing**, 0 failures, 0 skipped).

---

## v2.0.0 (`versionCode = 2`) — Bengali Folklore Magical Powers, Random World Transitions, Expanded Obstacles, Audio Routing & APK Optimization

### APK Size & Packaging Optimization
- Enabled R8 code minification (`isMinifyEnabled = true`) and resource shrinking (`isShrinkResources = true`) in `app/build.gradle.kts` `release` build type with safe keep rules in `app/proguard-rules.pro`.
- Removed 5 unused V1 legacy drawables (`img_world_*.jpg` ×4 + `ic_tepantor_emblem_1795960994289.jpg`) totaling 2.93 MB.
- Converted all 4 active 16:9 hand-painted world vistas (`img_vista_*.jpg`) to high-quality WebP (`-quality 86`), reducing `app/src/main/res/drawable/` from **6.7 MB → 1.2 MB** (**5.5 MB saved**) with no visible quality loss.
- Commented out unused `libs.androidx.navigation.compose` dependency to shrink DEX footprint.
- Preserved all 6 bundled audio files in `app/src/main/assets/audio/` intact without lossy re-encoding or deletion.
- Measured release APK size reduced from **82,572,370 bytes (78.75 MiB)** to **66,671,683 bytes (63.58 MiB)** — **15,900,687 bytes (15.16 MiB / 19.26%) saved** (single R8-minified `classes.dex` shrunk from 41.5 MB uncompressed → 1.96 MB uncompressed / 993 KB compressed).

### Six Auto-Activating Bengali Folklore Magical Powers (`MagicalPowerSystem.kt`)
- Added 6 collectible folklore powers that activate automatically on pickup (no manual activation button):
  1. **Golden Talisman (সোনার তাবিজ)** — `10.0s` timer or `1` absorbed obstacle collision.
  2. **Flying Carpet (উড়ন্ত গালিচা)** — `6.5s` smooth hovering flight above ground hazards with safe descent handoff back to normal physics.
  3. **Wind Spirit (বাতাসের আত্মা)** — `5.5s` speed surge (`+2.2 m/s`, strictly clamped to `GLOBAL_MAX_SPEED = 10.8 m/s`) + jump lift bonus.
  4. **Forest Blessing (অরণ্যের আশীর্বাদ)** — `8.5s` collectible-only magnetism attracting nearby coins/orbs/powers (never pulls obstacles).
  5. **Thunder Power (বজ্র শক্তি)** — `6.0s` rhythmic electric shockwaves (`ThunderWaveEntity`) destroying eligible destructible obstacles ahead cleanly and idempotently.
  6. **Phoenix Feather (অগ্নিপাখির পালক)** — 1-charge fatal crash/hazard revival lifting the traveler safely into brief post-revive invulnerability.
- Implemented strict duplicate-pickup refresh (no duration stacking, 1-charge cap for one-use powers) and deterministic collision defense priority (`Flying Carpet` → `Golden Talisman` → `Phoenix Feather` → `Solar Surge Smash` → `Crash`).

### Seamless Random World Transitions & Continuous Difficulty
- Added `WorldTransitionManager.kt`: mid-run seamless realm transitions restricted strictly to permanently unlocked worlds (`0m`, `600m`, `1,500m`, `2,500m`), avoiding immediate repeats when `>= 2` worlds are unlocked, and gating execution to safe grounded/low-hazard segments.
- Added `DifficultyProgression.kt`: single authoritative continuous speed ramp (`BASE_RUN_SPEED = 5.4 m/s` → `GLOBAL_MAX_SPEED = 10.8 m/s`) preserved across world transitions with fair reaction-time obstacle spacing.
- Upgraded `TerrainSystem.kt` (C1-continuous 22m terrain blend), `EnvironmentSystem.kt`, and `WorldBackdropRenderer.kt` (smooth hand-painted vista crossfading and silhouette palette interpolation).

### Expanded World-Specific Obstacles & Manual Slide
- Added swipe-down manual **Slide / Crouch (`SLIDE`)** input in `InputController.kt` with crouching hitbox clearance for slide-under hazards.
- Added distinct world-specific Jumpable, Slide-under, Avoid, Terrain-effect, and Dynamic obstacles across all 4 worlds:
  - **Golden Dunes:** Small Rocks, Large Boulders, Fallen Branches, Thorn Bushes, Sand Pits (non-lethal speed drag), Broken Sandstone Structures.
  - **Emerald Forest:** Tree Trunks, Fallen Trees, Exposed Roots, Hanging Vines, Thorny Plants, Forest Mushrooms, Low Branches.
  - **Frozen Peaks:** Ice Formations, Snow-Covered Boulders, Frozen Branches, Falling Icicles, Slippery Ice Patches (momentum glide).
  - **Forgotten Kingdom:** Broken Pillars, Collapsed Walls, Ancient Stone Arches, Ruined Structures, Arcane Runes, Falling Stones.

### Audio, Visual Polish, Minimal HUD & Verification
- Preserved all 6 bundled audio files in `app/src/main/assets/audio/` and hardened WAV playback with `StreamingOneShotWavPlayer` + `StreamingWavLooper` fallback for 24-bit/non-standard WAV formats.
- Added ambient wildlife fox call routing (`AudioCue.FOX_CALL`) with an optional drop-in `assets/audio/fox-call.wav` slot alongside `assets/audio/eagle-call.wav`, plus 10 synthesized V2 SoundPool SFX cues (`tepantor_sfx_v4`) for magical powers, transitions, and new obstacle interactions.
- Updated `GameplayHudOverlay.kt` with compact read-only active power pills (EN/BN names, countdown bars / `1x` charge badges) and subtle world transition banners; updated `PauseAndResultOverlays.kt` with **Worlds Visited** and **Powers Collected** run stats.
- Added `Version2SystemsTest.kt` (15 tests) alongside all 27 existing regression tests (**42/42 passing**).

---

## v1.5.0 (Prior Baseline) — Hand-Painted Art Direction, 4 Worlds Overhaul, Adaptive Graphics & Fantasy UI
- Added OpenGL ES 2.0 textured rendering pipeline (`GlShaderProgram`, `DynamicBatch2D.drawTexturedQuad`, `TextureManager`), 4 original hand-painted 16:9 world panoramas, `CharacterAndEagleRenderer`, `AdaptiveGraphicsController` (`AUTO`/`LOW`/`MEDIUM`/`HIGH`), `WeatherType.SNOW`, and Fantasy Adventure UI overhaul (`FantasyUiComponents`).
