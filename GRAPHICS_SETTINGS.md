# TEPANTORER MATH (তেপান্তরের মাঠ) — Graphics & Adaptive Performance Settings (Version 2.0.0)

## Overview
TEPANTORER MATH includes an **Adaptive Graphics System** (`GraphicsQuality` + `AdaptiveGraphicsController` + `TextureManager`) engineered for OpenGL ES 2.0 (Android API 21+) so all Version 2 features — including magical power auras, Thunder Power waves, expanded world obstacles, and seamless mid-run world vista crossfades — remain smooth on lower-end handsets as well as modern flagships.

## Available Quality Modes
Users can choose from 4 graphics presets in **Settings → Graphics Quality**:

| Preset | Key | Texture Sampling | Bitmap Format | Particle Cap | Parallax & Crossfade Behavior | Atmospheric Rays & Foliage |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Auto** *(Default)* | `"auto"` | Dynamic (`1` / `2` / `4`) | Dynamic | Dynamic | Dynamic | Dynamic |
| **Low** | `"low"` | `inSampleSize = 4` | `RGB_565` | Reduced (low-memory cap) | Essential vista crossfade + crisp gameplay obstacles & powers | Off |
| **Medium** | `"medium"` | `inSampleSize = 2` | `ARGB_8888` | Balanced cap | Full WebP panorama crossfade + mid silhouettes | Detailed foliage on; rays scaled |
| **High** | `"high"` | `inSampleSize = 1` (full detail) | `ARGB_8888` | Full cap | Full WebP panorama crossfade + all parallax depth layers | Atmospheric sunbeams & full foliage on |

## How Auto Mode Works (`AdaptiveGraphicsController.kt`)
1. **Initial Device Tier Detection (`detectInitialAutoTier`):**
   - Evaluates available JVM max heap (`Runtime.getRuntime().maxMemory()`) and CPU core count (`Runtime.getRuntime().availableProcessors()`):
     - `<= 128 MB` heap or `<= 2` cores → starts at `LOW`
     - `<= 256 MB` heap or `<= 4` cores → starts at `MEDIUM`
     - Otherwise → starts at `HIGH`
2. **Hysteresis-Based Runtime Scaling:**
   - **Step Down:** Sustained `< 44 FPS` for `2.5s` steps down smoothly (`HIGH → MEDIUM → LOW`).
   - **Step Up:** Sustained `>= 56 FPS` for `5.0s` steps back up (`LOW → MEDIUM → HIGH`).
   - **Stability Deadband (`44–55 FPS`):** Prevents quality oscillation.
3. **Immediate Manual Override:** Selecting `LOW`, `MEDIUM`, or `HIGH` explicitly applies that tier immediately.

## Version 2 Memory & Transition Performance Guarantees
- **WebP Panoramas (`app/src/main/res/drawable/img_vista_*.webp`):** High-quality WebP (`-quality 86`) shrinks compressed asset size by over 80% while decoding directly via standard Android `BitmapFactory` on background worker threads (`TextureManager.kt`).
- **Zero-Stall World Crossfades (`WorldBackdropRenderer.kt`):** Previous and target world panorama textures are cached in GL texture memory and alpha-blended cleanly over the transition window with zero synchronous bitmap decoding on the GL thread and zero full-scene resets.
- **Bounded Pools & Zero Per-Frame Allocations:** `ParticlePool`, `EntityRenderer`, `CharacterAndEagleRenderer`, `SegmentGenerator`, and `MagicalPowerSystem` reuse fixed structures and bounded lists so obstacle spawns, power waves, and world switches remain GC-friendly even on `LOW` tier devices.
- **EGL Lifecycle Safety:** Decoded Android `Bitmap` objects are recycled immediately after `GLUtils.texImage2D` upload, and GL handles invalidate cleanly across EGL context recreation.

## Save Data Compatibility
- Fresh installations default to `GraphicsQuality.AUTO`.
- Existing save files storing `"low"`, `"medium"`, or `"high"` continue loading their exact saved preset via `GraphicsQuality.fromKey(...)`.
