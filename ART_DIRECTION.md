# TEPANTORER MATH (তেপান্তরের মাঠ) — Art Direction (Version 2.0.0)

## Visual Philosophy
TEPANTORER MATH adopts an original, hand-painted 2D atmospheric adventure aesthetic inspired by sunlit sandstone vistas, emerald mythic forests, alpine glaciers, and gilded forgotten sanctuaries. Every visual element is harmonized with the custom app emblem (`ic_tepantor_logo.png`): warm golden-amber sunlight, flowing crimson cloth, sunlit linen, chestnut-and-ivory eagle plumage, and deep twilight slate accents.

## Core Hero & Companion Design
- **Nomad Traveler (`CharacterAndEagleRenderer.kt`):**
  - Flowing layered crimson cloak and sunlit red scarf driven by velocity-reactive wave physics.
  - Warm cream-linen adventurer tunic with a diagonal dark-leather satchel strap and hip pouch.
  - Dark-brown traveler boots and dark tousled windswept hair that responds to running stride, crouch-sliding, jumping, mid-air flips, gliding, rock climbing, and magical power states.
- **Eagle Companion (`CharacterAndEagleRenderer.kt`):**
  - Modeled directly on the emblem's raptor silhouette: ivory-white head and tail feathers, rich chestnut-brown torso, sunlit golden-umber wing coverts, splayed primary flight feathers, amber talons, and curved golden beak.
  - Animates smoothly across all 7 states (`PERCHED_IDLE`, `PERCHED_LOOK_AROUND`, `TAKEOFF`, `FLYING_ALONGSIDE`, `FLYING_AWAY`, `RETURNING`, `LANDING`).

## Version 2 Magical Power Visual Language
All six Bengali folklore magical powers communicate state cleanly in world space without obscuring gameplay readability or introducing full-screen flashes:
- **Golden Talisman (`সোনার তাবিজ`):** Warm gilded protective aura halo encircling the traveler, dissolving in a golden spark ring on impact absorption.
- **Flying Carpet (`উড়ন্ত গালিচা`):** Crimson-and-gold woven folklore carpet with animated swaying tassels gliding beneath the traveler's boots.
- **Wind Spirit (`বাতাসের আত্মা`):** Crisp sky-cyan slipstream ribbons trailing the traveler's stride and jump arc.
- **Forest Blessing (`অরণ্যের আশীর্বাদ`):** Orbiting emerald botanical leaves and gentle jade radiance around the hero while collectibles curve inward.
- **Thunder Power (`বজ্র শক্তি`):** Subtle indigo-white electrical arcs around the traveler paired with crackling forward `ThunderWaveEntity` lightning bolts shattering obstacles ahead.
- **Phoenix Feather (`অগ্নিপাখির পালক`):** Trailing ember-orange feather glow while armed, blossoming into a brief warm wing-burst flame aura when preventing a fatal crash.

## The Four Hand-Painted Worlds & Mid-Run Crossfades
All 4 worlds preserve their stable `WorldId` enum keys and single-run unlock boundaries (`0m`, `600m`, `1,500m`, `2,500m`) while now supporting seamless mid-run vista crossfading (`WorldBackdropRenderer.kt`) during random unlocked world transitions:

| World | English Name | Bengali Name | Unlock Rule | Visual & Obstacle Signature |
| :--- | :--- | :--- | :--- | :--- |
| 1 (`golden_dunes`) | **Golden Dunes** | সোনালী প্রান্তর | Unlocked from start | Sun-drenched rolling amber dunes, carved sandstone ruins, small rocks, large boulders, fallen branches, thorn bushes, sand pits, desert foxes, and warm drifting sand motes. |
| 2 (`enchanted_wilds`) | **Emerald Forest** | পান্না অরণ্য | 600m in a single run | Lush sunlit emerald canopy, ancient mossy stone arches, tree trunks, fallen trees, exposed roots, hanging vines, thorny plants, mushrooms, low branches, and drifting leaves. |
| 3 (`neon_frontier`) | **Frozen Peaks** | তুষার শিখর | 1,500m in a single run | Crisp glacier valleys, jagged snow-capped ridges, ice formations, snow boulders, frozen branches, falling icicles, slippery ice patches, snowflakes, snowy owls, and arctic foxes. |
| 4 (`beyond_horizon`) | **Forgotten Kingdom** | বিস্মৃত রাজ্য | 2,500m in a single run | Monumental bronze-stone arches and aqueducts in crimson-gold sunset light, broken pillars, collapsed walls, ancient stone arches, arcane runes, falling stones, and floating embers. |

## Lighting, Weather & Parallax Layering
Each world renders through a multi-layer OpenGL ES 2.0 pipeline (`WorldBackdropRenderer.kt` + `DynamicBatch2D.kt`):
1. **Dynamic Sky Gradient** modulated smoothly across Dawn, Day, Sunset, Dusk, Night, and mid-run realm blends.
2. **Celestial Disk & Stars** with twinkling night sky and storm-adaptive sun/moon glow.
3. **Hand-Painted Seamless WebP Panorama (`GL_MIRRORED_REPEAT`)** decoded off-thread via `TextureManager`, alpha-feathered into the horizon, tinted by Time-of-Day/Weather, and crossfaded cleanly without texture stalls during world transitions.
4. **Atmospheric Sunbeams & Layered Cloud Deck** (scaled by `GraphicsQuality`).
5. **Biome-Specific Multi-Depth Parallax Silhouettes** (far ridges, mid-range landmarks/trees/peaks, foreground silhouettes).
6. **Stratified Biome Terrain, Expanded Obstacles, Folklore Power Orbs, Wildlife & Particles** rendered with crisp contrast above the backdrop.

## UI & Bilingual Typography Direction
- **Frames & Surfaces (`FantasyUiComponents.kt`):** Warm obsidian-slate translucent glass (`#1A1421` / `#261D2F`) framed in antique bronze (`#A87A3C`) and gilded gold (`#F4B94F`) with corner filigree.
- **Typography:** `Cinzel` display serif for English headings, bundled `Noto Sans Bengali` for all Bengali labels/power names/world banners, and `JetBrains Mono` for tabular HUD metrics and power countdowns.
- **Minimal HUD (`GameplayHudOverlay.kt`):** Compact Score/Distance pill, circular Pause seal, read-only active power pills (with timer progress bar or `1x` badge — no manual power buttons), and subtle translucent world transition banner leave the live playfield unobstructed.
