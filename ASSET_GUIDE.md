# Asset Guide — TEPANTORER MATH (তেপান্তরের মাঠ)

All visual, typography, and audio assets are bundled locally inside the APK for 100% offline operation.

## Custom Adaptive Launcher Icon
- `app/src/main/res/drawable/ic_tepantor_emblem_1795960994289.jpg` — Original sunset dunes & traveler emblem on `#1A1026`.
- `app/src/main/res/drawable/ic_launcher_foreground.xml` — 66dp safe-zone adaptive foreground layer.
- `app/src/main/res/drawable/ic_launcher_background.xml` — Matching `#1A1026` solid background.
- `app/src/main/res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png` & `ic_launcher_round.png` — Pre-rendered square and circular raster icons for Android 5.0+ compatibility.

## World Banner Artwork (`app/src/main/res/drawable/`)
- `img_world_golden_dunes_1795960995556.jpg` — Golden Dunes (`সোনালী প্রান্তর`) 16:9 banner.
- `img_world_enchanted_wilds_1795960997431.jpg` — Enchanted Wilds (`মায়াবী অরণ্য`) 16:9 banner.
- `img_world_neon_frontier_1795960996657.jpg` — Neon Frontier (`ভবিষ্যৎ দিগন্ত`) 16:9 banner.
- `img_world_beyond_horizon_1795960998196.jpg` — Beyond the Horizon (`তেপান্তরের ওপারে`) 16:9 banner.

## Bundled Fonts (`app/src/main/res/font/`)
- `cinzel.ttf` — Display serif headings & title branding.
- `plus_jakarta_sans.ttf` — Clean modern body & button UI typography.
- `jetbrains_mono.ttf` — Tabular numeric HUD telemetry.
- `noto_sans_bengali.ttf` — Crisp Bengali script rendering (`তেপান্তরের মাঠ`).

## Runtime Procedural Rendering & Audio
- **In-Game Visuals**: Rendered procedurally via OpenGL ES 2.0 batched geometry and radial-glow SDF shaders (`WorldBackdropRenderer`, `EntityRenderer`) so art styles scale crisply across any aspect ratio and DPI without bloating APK size.
- **Audio**: `TepantorAudioEngine` synthesizes original 16-bit PCM ambient pentatonic soundscape and gameplay SFX locally into app cache on launch — replaceable with custom `.ogg`/`.wav` raw resources without modifying `GameEngine`.
