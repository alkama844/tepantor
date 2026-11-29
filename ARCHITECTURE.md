# Architecture — TEPANTORER MATH (তেপান্তরের মাঠ)

## Layer Separation
The codebase strictly separates the pure-Kotlin simulation engine, lock-free touch input queue, OpenGL ES 2.0 rendering layer, modular context-aware audio architecture, local persistence, and Jetpack Compose UI:

```text
app/src/main/java/com/android/nafijrahaman/tepantor/
├── MainActivity.kt                     # Edge-to-edge landscape Activity hosting persistent GLSurfaceView + Compose UI
├── data/
│   ├── models/                         # WorldModels, MissionModels, SaveModels (6 independent audio volumes + progress)
│   ├── local/AtomicJsonStore.kt        # API 21+ atomic JSON writer with fsync + .bak corruption recovery
│   └── repository/TepantorRepository.kt
├── game/
│   ├── GameConfig.kt                   # Centralized MovementTuning, fixed timestep, and pool caps
│   ├── GameState.kt                    # 10+ PlayerAnimStates, RunPhase, AudioCue, HudSnapshot, RunResult
│   ├── GameEngine.kt                   # Lock-free command queue + fixed-timestep 60 Hz simulation
│   ├── GameSurfaceView.kt              # OpenGL ES 2.0 GLSurfaceView with instant MotionEvent dispatch
│   ├── input/InputController.kt        # Lock-free pre-allocated 64-slot SPSC touch ring buffer with latency tracking
│   ├── entities/GameEntities.kt        # Pre-allocated poolable Player, Obstacle, Collectible, Landmark, Gap, Platform
│   ├── wildlife/WildlifeSystem.kt      # Zero-allocation pooled bird flocks, perched birds, rare foxes & night owls
│   ├── world/TerrainSystem.kt          # Continuous procedural heightfield, slopes, gaps & elevated platforms
│   ├── world/EnvironmentSystem.kt      # Natural sky curves, drifting clouds & gradual 7-stage storm progression
│   ├── procedural/SegmentGenerator.kt  # Calm scenic level templates with generous spacing & bounded pool recycling
│   ├── collision/CollisionSystem.kt    # Deterministic AABB, circle, magnetism & landing angle evaluation
│   ├── camera/GameCamera.kt            # Critically-damped look-ahead camera with restrained micro-shake
│   ├── particles/ParticlePool.kt       # Struct-of-arrays zero-allocation particle pool scaled by GraphicsQuality
│   ├── missions/MissionTracker.kt      # Live gameplay-to-mission objective evaluator
│   ├── rendering/                      # GlShaderProgram, DynamicBatch2D, WorldBackdropRenderer, EntityRenderer, GameRenderer
│   └── audio/
│       ├── AudioEnvironment.kt         # Environment enum, exact AssetRegistry & deterministic AudioContextResolver
│       ├── AudioSettings.kt            # 6 independent volume channels + mute gain helpers
│       ├── MusicController.kt          # Looping assets/audio/background.mp3 + smooth fallback pad
│       ├── AmbientAudioController.kt   # Crossfaded wind/birds/insects/storm + strictly gated rare wolf cues
│       ├── SoundEffectController.kt    # Low-latency SoundPool SFX, owl/bird accents & distant thunder
│       └── AudioManager.kt             # Central audio coordinator, focus handling & 20 Hz off-thread fade mixer
└── ui/
    ├── theme/                          # Color, bundled Google Font Typography, Material 3 Theme
    ├── viewmodel/TepantorViewModel.kt
    └── screens/                        # Minimal MainMenu, GameplayHud, Pause/Result, Worlds, Story, Progress, Settings
```

## Key Engineering Decisions
1. **Lock-Free Input & Command Pipeline**: `GameSurfaceView.onTouchEvent` writes timestamped events into a pre-allocated SPSC ring buffer (`InputController`) with zero mutex locks and checks `engine.runPhase == RunPhase.PLAYING` directly so sub-frame taps never drop and frame-0 inputs after Play/Resume respond immediately.
2. **Persistent GLSurfaceView + Fixed Timestep**: One OpenGL ES 2.0 surface runs behind menus (`ATTRACT`) and gameplay (`PLAYING`) with a fixed `1/60 s` physics accumulator clamped at `50 ms`.
3. **Zero-Allocation Hot Path**: `DynamicBatch2D`, `ParticlePool`, `WildlifeSystem`, entity arrays, and scarf nodes are pre-allocated once to avoid GC pauses on Android 5.x (API 21) devices.
4. **Modular Context-Aware Offline Audio**: `AudioManager` crossfades music and environmental layers on a dedicated 20 Hz daemon thread (never blocking UI or GL rendering), obeys Android audio focus and lifecycle events, and probes `app/src/main/assets/audio/` safely without crashing when assets are absent.
5. **API 21 Compatibility**: `androidx.core:core-ktx` is pinned to `1.16.0` (`minSdk = 21`, `targetSdk = 36`), and all unused cloud/network libraries remain disabled.
