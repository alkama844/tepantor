# TEPANTORER MATH (তেপান্তরের মাঠ) — Gameplay Systems (Version 2.1.0)

## 1. Six Auto-Activating Bengali Folklore Magical Powers (`MagicalPowerSystem.kt`)
Magical powers spawn along fair collectible trajectories across all 4 worlds and **activate immediately on touch/pickup** (no manual activation button).

| Power | Bengali Name | Type | Duration / Charges | Gameplay Effect | Duplicate Pickup Rule |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Golden Talisman** | সোনার তাবিজ | Timed Shield | `10.0s` (or 1 absorbed collision) | Absorbs one eligible obstacle collision, shatters that obstacle safely, and grants brief post-hit grace | Refreshes timer to `10.0s` (no stacking) |
| **Flying Carpet** | উড়ন্ত গালিচা | Timed Flight | `6.5s` | Smoothly lifts traveler into an elevated glide corridor above ground hazards, then smoothly returns control to normal jump/gravity physics on expiry | Refreshes timer to `6.5s` (no stacking) |
| **Wind Spirit** | বাতাসের আত্মা | Timed Boost | `5.5s` | Adds `+2.2 m/s` forward speed surge (strictly clamped to `GLOBAL_MAX_SPEED = 10.8 m/s`) and enhanced jump responsiveness | Refreshes timer to `5.5s` (no stacking) |
| **Forest Blessing** | অরণ্যের আশীর্বাদ | Timed Magnet | `8.5s` | Pulls nearby eligible collectibles (coins, orbs, power pickups) smoothly toward the traveler; **never** attracts obstacles | Refreshes timer to `8.5s` (no stacking) |
| **Thunder Power** | বজ্র শক্তি | Timed Offense | `6.0s` | Emits periodic forward `ThunderWaveEntity` lightning bolts that cleanly and idempotently destroy eligible destructible obstacles ahead | Refreshes timer to `6.0s` (no stacking) |
| **Phoenix Feather** | অগ্নিপাখির পালক | 1-Use Revival | `1` charge (held until used or run end) | Intercepts a fatal collision/hazard, lifts the traveler to safety, grants brief recovery invulnerability, and clears immediate danger | Caps at `1` charge (does not stack to `2+`) |

### Coexistence & Deterministic Collision Defense Priority
Compatible powers coexist simultaneously (e.g., `Forest Blessing` + `Wind Spirit` + `Golden Talisman`). When an obstacle collision occurs, resolution follows a strict deterministic order:
1. **Flying Carpet** (elevated clearance bypasses ground hazards)
2. **Golden Talisman** (absorbs collision & shatters obstacle; consumed)
3. **Phoenix Feather** (intercepts otherwise-fatal event & revives safely; consumed)
4. **Solar Surge Boost Smash** (existing V1 momentum smash behavior)
5. **Standard Crash / Game Over**

---

## 2. Random Unlocked World Transition System (`WorldTransitionManager.kt`)
- **Permanent Unlock Boundaries (Preserved):**
  - World 1 — **Golden Dunes (`সোনালী প্রান্তর`)**: `0m` (always unlocked)
  - World 2 — **Emerald Forest (`পান্না অরণ্য`)**: `600m` in a single run
  - World 3 — **Frozen Peaks (`তুষার শিখর`)**: `1,500m` in a single run
  - World 4 — **Forgotten Kingdom (`বিস্মৃত রাজ্য`)**: `2,500m` in a single run
- **Unlocked-Only Selection:** `WorldTransitionManager` queries permanently unlocked worlds from `TepantorViewModel` (`unlockedWorldsProvider`) and **never** selects a locked world.
- **No Immediate Repeats:** When 2 or more worlds are unlocked, the current world is excluded from candidate selection so each transition enters a genuinely different biome.
- **Safe-Point Gating:** Once the transition distance interval elapses, a transition stays pending until the player reaches a safe state (grounded/stable, not mid-chasm, not mid-crash, no immediate overlapping hazard ahead).
- **Full Session Continuity:** Transitions preserve exact `distanceMeters`, continuous `speed`, active magical power timers/charges, score, combo, eagle companion state, and mission tracking. `TerrainSystem` applies a C1-continuous `22m` height blend while `WorldBackdropRenderer` and `EnvironmentSystem` crossfade vistas, lighting, and weather seamlessly.
- **Run Statistics:** `visitedWorlds` tracks all unique worlds traversed during the run and displays **Worlds Visited** alongside **Powers Collected** on the Game Over summary.

---

## 3. Continuous Speed & Difficulty Progression (`DifficultyProgression.kt`)
- **Single Authoritative Speed Calculator:**
  - Starts at `BASE_RUN_SPEED = 5.4 m/s`.
  - Smoothly ramps with total run distance via a saturating curve approaching `GLOBAL_MAX_SPEED = 10.8 m/s`.
  - Never resets on world transitions.
  - All temporary modifiers (`Wind Spirit`, `Solar Surge`, `Sand Pit` drag, `Slippery Ice` glide) resolve through `computeAuthoritativeTargetSpeed(...)` and are strictly bounded by `GLOBAL_MAX_SPEED`.
- **Fair Reaction-Time Obstacle Spacing:** Minimum inter-obstacle spacing scales dynamically with current speed so every Jumpable, Slide-under, Avoid, and Dynamic hazard remains physically clearable even at `10.8 m/s`.

---

## 4. Expanded World-Specific Obstacles & Manual Slide (`InputController.kt`, `CollisionSystem.kt`, `SegmentGenerator.kt`)
- **Manual Slide / Crouch:** Swiping downward triggers a responsive crouch-slide (`SLIDE` action) lowering the traveler's collision box height to pass underneath overhead barriers.
- **Interaction Categories:**
  - **Jumpable:** Small Rocks, Exposed Roots, Fallen Trees, Tree Trunks, Thorn Bushes, Thorny Plants, Forest Mushrooms, Ice Formations, Snow-Covered Boulders, Broken Pillars, Collapsed Walls, Arcane Runes.
  - **Slide-Under:** Fallen Branches, Hanging Vines, Low Branches, Frozen Branches, Ancient Stone Arches.
  - **Avoid / Tall Barriers:** Large Boulders, Broken Sandstone Structures, Ruined Structures, Chasms.
  - **Terrain-Effect (Non-Lethal):** Sand Pits (temporary desert drag in Golden Dunes), Slippery Ice Patches (brief low-friction glide impulse in Frozen Peaks).
  - **Dynamic:** Rolling Stones, Falling Icicles, Falling Stones (telegraphed & fairly spaced).
  - **Power-Interactive:** Destructible obstacles shattered by `Thunder Power` waves or absorbed by `Golden Talisman`; ground hazards bypassed by `Flying Carpet`.
- **Bounded Pooling & Cleanup:** Segments and entities behind the camera are pruned/recycled continuously to keep entity counts bounded across arbitrarily long runs.

---

## 5. Version 2.1 Chasm Physics & Far-Bank Landing Integrity (`TerrainSystem.kt`, `GameEngine.kt`)
- **Zero Far-Bank Teleportation:** Entering a chasm gap without clearing its far lip transitions the traveler into `player.fallingInChasm = true` once feet drop below `farLipY - CHASM_LIP_CLEARANCE` (`0.14m`), disabling any top-surface ground snapping onto the far bank.
- **Swept Top-Approach Landing:** `TerrainSystem.findSupportHeight(..., prevX)` checks both previous and current foot heights against the landing surface (`GROUND_TOP_LAND_TOLERANCE = 0.22m`), preventing high-speed downward tunneling onto valid far-bank landings while rejecting snap-up from below.
- **Vertical Far Cliff Wall:** `TerrainSystem.resolveChasmFarWallX(...)` clamps horizontal motion against the far cliff wall only when the traveler is genuinely below the far lip (`prevFootY < farLipY - CHASM_LIP_CLEARANCE && currFootY < farLipY - CHASM_LIP_CLEARANCE`), never obstructing a valid top landing.
- **Power Interactions Over Chasms:**
  - **Flying Carpet:** Glides safely across chasms; if its timer expires mid-chasm, real gravity resumes cleanly (resulting in a genuine fall if the traveler cannot reach the far bank).
  - **Phoenix Feather:** Intercepts a chasm death boundary once (`1` charge), placing the traveler safely onto solid terrain past the chasm (`findSafeRecoveryXAfterGap`) with brief recovery invulnerability.

---

## 6. Version 2.1 Mystical Folklore Firework Rockets (`RocketSystem.kt`)
- **Strict Separation:**
  - **Background Folklore Rockets (`BackgroundRocketEntity`):** Rare atmospheric launches rising from distant settlements with zero collision, zero damage, and pure visual/festive charm.
  - **Gameplay Folklore Rockets (`GameplayRocketEntity`):** Rare horizontal avoidable hazards in low (jumpable) or high (duck/slide/stay-low) lanes with a `WARNING → FLYING → EXPLODED` lifecycle.
- **Guaranteed Relative-Velocity Reaction Time:** Spawn lead distance and warning duration (`MIN_GUARANTEED_REACTION_SECONDS = 1.34s`) are calculated from actual closing velocity (`playerVx + rocketSpeed`) so even at `GLOBAL_MAX_SPEED = 10.8 m/s`, players always receive a fair warning-to-impact window.
- **Fair-Window Suppression:** Never spawns near upcoming chasms, during `fallingInChasm`, during active world transitions, or inside dense obstacle clusters; swept collision prevents max-speed tunneling and enforces single-hit `consumed` idempotency.
- **Superpower Interactions:** Absorbed by **Golden Talisman**, destroyed mid-air by **Thunder Power** waves (`+45` score), bypassed overhead by **Flying Carpet** (low lane), rescued once by **Phoenix Feather**, and **not** bypassed by **Wind Spirit** (speed only).
- **Graphics-Tier Parity:** Gameplay rocket physics, hitboxes, visibility, and warning timing are **100% identical** across `LOW`, `MEDIUM`, `HIGH`, and `AUTO`.

---

## 7. Version 2.1 Living World Scenery, Expanded Wildlife & Rare Hazard Snakes
- **Living Scenery (`LivingScenerySystem.kt`, zero collision):** Distant and midground biome-matched settlements (houses, huts, cabins, barns, watchtowers, villages, bridges, fences, wind-rotating windmills), warm nighttime house window glow (off in day, some houses dark at night), drifting chimney smoke, lightning rim illumination during storms, and wind-swaying decorative flora (trees, shrubs, grass, wildflowers, fallen branches, roots — strictly outside chasm gaps).
- **Expanded Wildlife (`WildlifeSystem.kt`, zero collision):** Pooled Deer, Rabbits, Butterflies, Fireflies/Wisps, Distant Wolves, and Decorative Snakes filtered by world, day/night, weather, and graphics tier.
- **Rare Telegraphed Hazard Snake (`ObstacleKind.HAZARD_SNAKE`):** Rare (`12%`) jumpable avoid hazard (`0.86m × 0.62m`) in Golden Dunes and Emerald Forest with distinct upright coiled posture and warning telegraph.

