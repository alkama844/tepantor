# Game Design Document — TEPANTORER MATH (তেপান্তরের মাঠ)

## Core Pillars
1. **Calm Atmospheric Horizon**: Minimalist 4-layer parallax silhouettes, drifting clouds, subtle foreground grass parallax, soft contact shadows, living wildlife (bird flocks, perched birds, rare foxes, nighttime owls), and natural sunrise-to-night transitions.
2. **Relaxed, Responsive Flow**: Centralized `MovementTuning` calibrated for serene Alto-like pacing (Golden Dunes starts at `5.6 m/s` and ramps gently toward `10.8 m/s` over 1,800 meters), floatier predictable jump arcs, `120 ms` coyote time, `140 ms` jump buffering, and lock-free sub-frame touch responsiveness.
3. **Expressive Articulated Traveler**: Proportional human silhouette with 2-segment articulated arms and legs, fluttering cloak, flowing scarf, and sandboard animating cleanly across all 10 real states (`IDLE`, `RUNNING`, `SLIDING`, `JUMPING`, `FALLING`, `LANDING`, `GLIDING`, `FRONTFLIP`, `BACKFLIP`, `BOOSTING`).

## Controls (Accessible Anytime in Settings → Controls)

### Hybrid One-Touch (Default)
- **Tap**: Jump (hold briefly during ascent for a slightly higher arc).
- **Hold in Mid-Air**: Perform aerial Backflip (or deploy **Horizon Glide** while descending once unlocked).
- **Second Finger in Air**: Perform Frontflip.
- **Swipe Right or HUD Surge Button**: Activate **Solar Surge** energy boost when unlocked and charged.

### Pro Dual-Zone (Configurable in Settings)
- **Right Zone**: Tap to Jump, hold while falling to Glide.
- **Left Zone**: Hold in Mid-Air to spin Backflips.
- **Surge Button / Swipe Right**: Activate **Solar Surge**.

## Weather, Wildlife & Context-Aware Soundscape
- **Gradual 7-Stage Storms**: Clouds thicken and darken gently before wind rises, rain gradually builds, and occasional distant sheet lightning pairs with muffled thunder—never blinding or abrupt.
- **Living Wildlife**: Flocks of birds cross daytime skies; perched birds take flight with a soft flutter as the traveler passes; rare foxes dart across distant dunes; owls perch on ruins or glide across moonlit night skies.
- **Independent Audio Mixer**: Master, Music, Ambience, Wildlife, Weather, Sound Effects, and Mute controls persisted locally, with strict biome rules (see `AUDIO_ASSETS.md`).

## The Four Worlds
| # | Realm | Bengali | Phase | Unlock Condition |
|---|---|---|---|---|
| 1 | Golden Dunes | সোনালী প্রান্তর | Natural | Unlocked from start |
| 2 | Enchanted Wilds | মায়াবী অরণ্য | Magical | Golden Dunes Ch. 3 or 900m & 25 fragments |
| 3 | Neon Frontier | ভবিষ্যৎ দিগন্ত | Futuristic | Enchanted Wilds Ch. 2 or 2,200m & 65 fragments |
| 4 | Beyond the Horizon | তেপান্তরের ওপারে | Fusion | Neon Frontier Ch. 2 or 4,000m & 120 fragments |
