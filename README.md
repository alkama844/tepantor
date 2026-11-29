# TEPANTORER MATH — তেপান্তরের মাঠ

A native Android 2D atmospheric adventure runner built with **Kotlin**, **Jetpack Compose**, and **GLSurfaceView + OpenGL ES 2.0**.

## Official Project Identity

| Property | Value |
|---|---|
| English App Name | `TEPANTORER MATH` |
| Bengali Identity | `তেপান্তরের মাঠ` |
| Application ID | `com.android.nafijrahaman.tepantor` |
| Package Namespace | `com.android.nafijrahaman.tepantor` |
| Orientation | Landscape (`sensorLandscape`) |
| Minimum Android | Android 5.0.1 (API 21) |
| Target Android | Android 16 (API 36) |
| Connectivity | 100% Offline-First (no server, no login, no WebView) |

## Implemented Features

- **Native OpenGL ES 2.0 2D Engine**: Hardware-accelerated batched geometry & radial-glow SDF rendering, zero-allocation fixed-timestep (`1/60s`) physics loop, smooth follow camera, and pooled particle effects.
- **Four Data-Driven Realms**:
  1. **Golden Dunes (`সোনালী প্রান্তর`)** — Natural desert sandboarding, ancient arches, golden dust, and sunset-to-night skies (unlocked from start).
  2. **Enchanted Wilds (`মায়াবী অরণ্য`)** — Bioluminescent twilight forests, floating islands, glowing crystals, and mist.
  3. **Neon Frontier (`ভবিষ্যৎ দিগন্ত`)** — Futuristic horizon citadels, elevated energy bridges, and hover drones.
  4. **Beyond the Horizon (`তেপান্তরের ওপারে`)** — Convergence of natural, magical, and futuristic elements.
- **Dynamic Time & Weather**: Independent in-game 5-phase day cycle (`Sunrise → Morning → Day → Sunset → Night`) and weather transitions (`Clear`, `Wind`, `Fog`, `Rain`, `Storm`).
- **Endless Journey & Story Missions**: Reusable procedural level segments with terrain chasms, hidden upper paths, obstacles, collectibles, and 8 live gameplay-bound Story Chapters.
- **Tricks & Special Abilities**: Aerial Backflips/Frontflips, Precision Landings, Combo Multipliers, **Horizon Glide**, **Solar Surge (Energy Boost)**, and **Shard Magnetism**.
- **Offline Local Save System**: API 21-compatible atomic JSON storage with `.bak` corruption recovery for progress, unlocks, high scores, and settings.
- **Offline Procedural Audio Engine**: Native synthesized ambient soundscape (`AudioTrack`) and tactile SFX (`SoundPool`) with lifecycle pause/resume and volume controls.

## Documentation

- [ARCHITECTURE.md](ARCHITECTURE.md) — Engine, rendering, state, and persistence architecture.
- [GAME_DESIGN.md](GAME_DESIGN.md) — Worlds, controls, physics, tricks, abilities, and story missions.
- [BUILD_AND_RUN.md](BUILD_AND_RUN.md) — Building Debug/Release APKs and running in Android Studio.
- [TESTING.md](TESTING.md) — Automated JVM/Robolectric tests and manual QA checklist.
- [ASSET_GUIDE.md](ASSET_GUIDE.md) — Visual assets, fonts, launcher icon, and procedural audio organization.
