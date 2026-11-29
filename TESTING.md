# Testing & Verification — TEPANTORER MATH

## Automated Test Suite (`gradle :app:testDebugUnitTest`)

### 1. `GameEnginePhysicsAndGameplayTest` (Pure JVM — 13 tests)
- Relaxed Golden Dunes initial speed (`<= 6.0 m/s`), smooth forward progress & continuous terrain grounding
- Lock-free sub-frame touch tap (`DOWN` + `UP` within 4 ms) launching jump immediately on next step, recording latency, and firing `onFirstJumpPerformed`
- Jump takeoff velocity, gravity arc, and clean landing
- Aerial backflip rotation, flip registration, trick scoring, and combo multiplier
- Horizon Glide descent dampening & glide time accumulation
- Deterministic obstacle AABB hits, collectible hits, shard magnetism pull, and landing angle evaluation (`PERFECT` / `SAFE` / `CRASH`)
- Solar Surge energy boost smashing breakable obstacles without crashing
- Live Story Mission completion driven by real collectible events
- Pause/resume halting physics simulation cleanly without position or score drift
- Procedural segment generation & pool recycling over 1,500+ meters with bounded object counts
- Pooled `WildlifeSystem` capacity bounds and perched bird flee behavior + flutter audio cue
- Gradual storm buildup ramping `stormIntensity` & `rainIntensity` smoothly and emitting distant thunder cues
- `AudioContextResolver` strict environment mapping (verifying wolf ambience restricted to `MYSTERIOUS_FOREST`/`FOREST_NIGHT`, storm restricted to `STORM`, and calm daytime desert mix)

### 2. `PersistenceAndProgressionTest` (Robolectric SDK 36 — 4 tests)
- Official package name (`com.android.nafijrahaman.tepantor`), English label (`TEPANTORER MATH`), and Bengali title (`তেপান্তরের মাঠ`)
- Round-trip atomic JSON save & restore of `PlayerProgress` and all 6 independent audio volumes (`master`, `music`, `ambience`, `wildlife`, `weather`, `sfx`) + `tutorialCompleted`
- Graceful corruption recovery from `.bak` backup and fallback to clean default state
- Real mission & mastery unlock conditions for Abilities and Worlds

## Manual Device QA Checklist
Because no physical Android device or ADB emulator is attached to this build environment, verify on device/emulator:
1. Launch in landscape and confirm minimal Main Menu title over the live 4-layer parallax horizon with clouds and birds.
2. Tap Play and verify immediate frame-0 tap-to-jump responsiveness and that the subtle "Tap to jump" prompt vanishes after the first jump.
3. Observe articulated leg/arm running stride, downhill sandboard `SLIDING` crouch, jump/fall/landing squash, glide wings, and flips.
4. Test all 6 independent audio sliders in Settings and verify placing the 6 audio files in `app/src/main/assets/audio/` plays them with smooth crossfades.
5. Background/resume the app mid-run and test Airplane Mode offline persistence.
6. Validate smooth frame pacing on Android 5.0.1 / 5.1.1 (API 21/22) hardware.
