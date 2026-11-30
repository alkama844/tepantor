package com.android.nafijrahaman.tepantor.game.world

import com.android.nafijrahaman.tepantor.data.models.GraphicsQuality
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.GameConfig
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Strictly decorative environmental structure kinds across all 4 worlds.
 * NEVER enters CollisionSystem or alters player physics.
 */
enum class SceneryStructureKind {
    DESERT_HUT,
    WOODEN_CABIN,
    MOUNTAIN_CABIN,
    RURAL_HOUSE,
    BARN,
    ABANDONED_HOUSE,
    WATCHTOWER,
    VILLAGE_CLUSTER,
    DECORATIVE_BRIDGE,
    DECORATIVE_FENCE,
    WINDMILL,
    RUINED_HOUSE
}

/**
 * Strictly decorative wind-responsive vegetation & small landscape details.
 * NEVER enters CollisionSystem or alters player physics.
 */
enum class SceneryFloraKind {
    DECORATIVE_TREE,
    SHRUB,
    GRASS_CLUSTER,
    WILDFLOWERS,
    FALLEN_BRANCH_DECOR,
    EXPOSED_ROOT_DECOR
}

class SceneryStructureEntity {
    var active: Boolean = false
    var worldId: WorldId = WorldId.GOLDEN_DUNES
    var kind: SceneryStructureKind = SceneryStructureKind.RURAL_HOUSE
    var parallaxLayer: Int = 0 // 0 = distant ridge, 1 = midground valley
    var worldX: Float = 0f
    var baseYOffset: Float = 0f
    var width: Float = 1.6f
    var height: Float = 1.4f
    var roofStyle: Int = 0 // 0 = pitched, 1 = dome/flat, 2 = stepped/ruined
    var windowCount: Int = 2
    var litWindowMask: Int = 0 // deterministic bitmask: some houses stay dark at night
    var windowWarmthBias: Float = 0.5f // slight per-house warm yellow/orange variation
    var windowGlowAlpha: Float = 0f // smoothly driven by sunset -> night curve
    var hasChimney: Boolean = false
    var smokePhase: Float = 0f
    var bladeAngleDeg: Float = 0f // windmills rotate smoothly with windStrength
    var bladeSpeedScale: Float = 1f
    var lightningGlow: Float = 0f // briefly rises during storm lightning flashes
    var isRocketLaunchSite: Boolean = false
}

class SceneryFloraEntity {
    var active: Boolean = false
    var worldId: WorldId = WorldId.GOLDEN_DUNES
    var kind: SceneryFloraKind = SceneryFloraKind.DECORATIVE_TREE
    var depthLayer: Int = 0 // 0 = midground behind terrain, 1 = foreground parallax rim
    var worldX: Float = 0f
    var scale: Float = 1f
    var phase: Float = 0f
    var swayOffset: Float = 0f
    var colorVariant: Int = 0
}

/**
 * Pooled, zero-allocation decorative living environment system.
 * Manages distant settlements (houses, cabins, huts, barns, watchtowers, bridges, fences,
 * villages), wind-responsive windmills, nighttime illuminated windows, storm-lightning highlights,
 * and wind-swaying decorative trees/shrubs/grass/flowers/branches/roots across all 4 worlds.
 *
 * Strict guarantees:
 * - Zero gameplay collision (never passed to CollisionSystem).
 * - World-authentic generation without cross-world leaks.
 * - Adaptive quality scales decorative density only, never gameplay hazards.
 */
class LivingScenerySystem {

    val structures = Array(GameConfig.MAX_SCENERY_STRUCTURES) { SceneryStructureEntity() }
    val flora = Array(GameConfig.MAX_SCENERY_FLORA) { SceneryFloraEntity() }

    private var rng = Random(6421L)
    private var nextStructureX: Float = 14f
    private var nextFloraX: Float = 4f
    private var currentWorldId: WorldId = WorldId.GOLDEN_DUNES

    var lastWindmillAngularSpeedDegPerSec: Float = 0f
        private set

    fun reset(worldId: WorldId, seed: Long = 6421L) {
        currentWorldId = worldId
        rng = Random(seed)
        for (s in structures) s.active = false
        for (f in flora) f.active = false
        nextStructureX = 12f
        nextFloraX = 3f
        lastWindmillAngularSpeedDegPerSec = 0f
        // Pre-seed initial peaceful vistas ahead of start position
        ensureGeneratedAhead(worldId, cameraRight = 28f, quality = GraphicsQuality.HIGH)
    }

    fun onWorldTransition(nextWorldId: WorldId) {
        currentWorldId = nextWorldId
    }

    fun update(
        dt: Float,
        worldId: WorldId,
        cameraLeft: Float,
        cameraRight: Float,
        env: EnvironmentSystem,
        quality: GraphicsQuality
    ) {
        currentWorldId = worldId
        ensureGeneratedAhead(worldId, cameraRight, quality)
        recycleBehind(cameraLeft - 18f)

        // Smooth dusk -> night window illumination curve (appears naturally at sunset, brightens at night, off in daytime)
        val nightFactor = computeNightWindowFactor(env)
        // Wind-responsive windmill angular speed (calm air -> slow/resting; wind/storm -> lively natural spin)
        val windNorm = (env.windStrength + env.stormIntensity * 0.45f).coerceIn(0f, 1.4f)
        val baseMillSpeedDeg = if (windNorm < 0.14f) 0f else (14f + windNorm * 46f).coerceAtMost(78f)
        lastWindmillAngularSpeedDegPerSec = baseMillSpeedDeg

        for (i in structures.indices) {
            val s = structures[i]
            if (!s.active) continue

            // Smooth window light ramp with subtle organic flicker for lit houses only
            val targetGlow = if (s.litWindowMask != 0) nightFactor else 0f
            s.windowGlowAlpha += (targetGlow - s.windowGlowAlpha) * (dt * 2.2f).coerceIn(0f, 1f)

            // Storm lightning briefly illuminates distant settlements
            val targetLightning = (env.lightningFlash * 2.6f).coerceIn(0f, 0.72f)
            s.lightningGlow += (targetLightning - s.lightningGlow) * (dt * 14f).coerceIn(0f, 1f)

            if (s.hasChimney) {
                s.smokePhase += dt * (1.2f + windNorm * 1.4f)
            }
            if (s.kind == SceneryStructureKind.WINDMILL) {
                s.bladeAngleDeg = (s.bladeAngleDeg + baseMillSpeedDeg * s.bladeSpeedScale * dt) % 360f
            }
        }

        val swayFreq = 1.6f + windNorm * 2.8f
        val swayAmp = (0.045f + windNorm * 0.14f) * (if (quality == GraphicsQuality.LOW) 0.55f else 1.0f)
        for (i in flora.indices) {
            val f = flora[i]
            if (!f.active) continue
            f.phase += dt * swayFreq
            f.swayOffset = sin(f.phase) * swayAmp * f.scale
        }
    }

    /**
     * Picks an active distant settlement/tower ahead of the camera as an authentic launch site
     * for rare decorative background firework rockets.
     */
    fun findBackgroundLaunchSite(cameraLeft: Float, cameraRight: Float): SceneryStructureEntity? {
        val minX = cameraLeft + (cameraRight - cameraLeft) * 0.35f
        val maxX = cameraRight + 6f
        for (i in structures.indices) {
            val s = structures[i]
            if (s.active && s.isRocketLaunchSite && s.worldX in minX..maxX) {
                return s
            }
        }
        return null
    }

    fun activeStructureCount(): Int = structures.count { it.active }
    fun activeFloraCount(): Int = flora.count { it.active }

    private fun ensureGeneratedAhead(worldId: WorldId, cameraRight: Float, quality: GraphicsQuality) {
        val targetX = cameraRight + 26f
        val structSpacingBase = when (quality) {
            GraphicsQuality.LOW -> 18.5f
            GraphicsQuality.MEDIUM -> 13.5f
            else -> 11.2f
        }
        while (nextStructureX < targetX) {
            spawnWorldStructure(worldId, nextStructureX)
            nextStructureX += structSpacingBase + rng.nextFloat() * 7.5f
        }

        val floraSpacingBase = when (quality) {
            GraphicsQuality.LOW -> 8.2f
            GraphicsQuality.MEDIUM -> 5.4f
            else -> 4.1f
        }
        while (nextFloraX < targetX) {
            spawnWorldFlora(worldId, nextFloraX)
            nextFloraX += floraSpacingBase + rng.nextFloat() * 3.2f
        }
    }

    private fun spawnWorldStructure(worldId: WorldId, worldX: Float) {
        val slot = structures.firstOrNull { !it.active } ?: structures.minBy { it.worldX }
        val kind = pickStructureKind(worldId)
        val isDistant = kind == SceneryStructureKind.VILLAGE_CLUSTER ||
            kind == SceneryStructureKind.WATCHTOWER ||
            kind == SceneryStructureKind.WINDMILL ||
            rng.nextFloat() < 0.58f

        slot.active = true
        slot.worldId = worldId
        slot.kind = kind
        slot.parallaxLayer = if (isDistant) 0 else 1
        slot.worldX = worldX
        slot.baseYOffset = if (isDistant) 0.0f else -0.02f
        slot.roofStyle = rng.nextInt(3)
        slot.windowWarmthBias = rng.nextFloat()
        slot.smokePhase = rng.nextFloat() * 6.28f
        slot.bladeAngleDeg = rng.nextFloat() * 360f
        slot.bladeSpeedScale = 0.82f + rng.nextFloat() * 0.38f
        slot.lightningGlow = 0f

        when (kind) {
            SceneryStructureKind.DESERT_HUT -> {
                slot.width = 1.6f + rng.nextFloat() * 0.6f
                slot.height = 1.25f + rng.nextFloat() * 0.45f
                slot.windowCount = 2
                slot.hasChimney = rng.nextFloat() < 0.30f
                slot.isRocketLaunchSite = true
            }
            SceneryStructureKind.WOODEN_CABIN, SceneryStructureKind.MOUNTAIN_CABIN -> {
                slot.width = 1.9f + rng.nextFloat() * 0.7f
                slot.height = 1.6f + rng.nextFloat() * 0.55f
                slot.windowCount = 3
                slot.hasChimney = true
                slot.isRocketLaunchSite = true
            }
            SceneryStructureKind.RURAL_HOUSE -> {
                slot.width = 2.0f + rng.nextFloat() * 0.8f
                slot.height = 1.55f + rng.nextFloat() * 0.55f
                slot.windowCount = 3
                slot.hasChimney = rng.nextFloat() < 0.65f
                slot.isRocketLaunchSite = true
            }
            SceneryStructureKind.BARN -> {
                slot.width = 2.6f + rng.nextFloat() * 0.7f
                slot.height = 2.0f + rng.nextFloat() * 0.5f
                slot.windowCount = 2
                slot.hasChimney = false
                slot.isRocketLaunchSite = false
            }
            SceneryStructureKind.ABANDONED_HOUSE, SceneryStructureKind.RUINED_HOUSE -> {
                slot.width = 2.1f + rng.nextFloat() * 0.7f
                slot.height = 1.65f + rng.nextFloat() * 0.55f
                slot.windowCount = 2
                slot.hasChimney = false
                slot.isRocketLaunchSite = kind == SceneryStructureKind.RUINED_HOUSE && rng.nextFloat() < 0.35f
            }
            SceneryStructureKind.WATCHTOWER -> {
                slot.width = 1.35f + rng.nextFloat() * 0.45f
                slot.height = 3.1f + rng.nextFloat() * 0.9f
                slot.windowCount = 2
                slot.hasChimney = false
                slot.isRocketLaunchSite = true
            }
            SceneryStructureKind.VILLAGE_CLUSTER -> {
                slot.width = 4.6f + rng.nextFloat() * 1.6f
                slot.height = 1.9f + rng.nextFloat() * 0.6f
                slot.windowCount = 5
                slot.hasChimney = true
                slot.isRocketLaunchSite = true
            }
            SceneryStructureKind.WINDMILL -> {
                slot.width = 1.5f + rng.nextFloat() * 0.45f
                slot.height = 2.9f + rng.nextFloat() * 0.85f
                slot.windowCount = 1
                slot.hasChimney = false
                slot.isRocketLaunchSite = false
            }
            SceneryStructureKind.DECORATIVE_BRIDGE -> {
                slot.width = 3.8f + rng.nextFloat() * 1.4f
                slot.height = 1.05f + rng.nextFloat() * 0.35f
                slot.windowCount = 0
                slot.hasChimney = false
                slot.isRocketLaunchSite = false
            }
            SceneryStructureKind.DECORATIVE_FENCE -> {
                slot.width = 2.8f + rng.nextFloat() * 1.2f
                slot.height = 0.55f + rng.nextFloat() * 0.18f
                slot.windowCount = 0
                slot.hasChimney = false
                slot.isRocketLaunchSite = false
            }
        }

        // Not every house has illuminated windows at night: ~58% of habitable homes glow warmly,
        // abandoned/ruined buildings mostly stay dark (except rare arcane lantern in Forgotten Kingdom)
        val hasLightsChance = when (kind) {
            SceneryStructureKind.ABANDONED_HOUSE -> 0.12f
            SceneryStructureKind.RUINED_HOUSE -> if (worldId == WorldId.BEYOND_HORIZON) 0.38f else 0.10f
            SceneryStructureKind.DECORATIVE_BRIDGE, SceneryStructureKind.DECORATIVE_FENCE -> 0f
            else -> 0.62f
        }
        var mask = 0
        if (slot.windowCount > 0 && rng.nextFloat() < hasLightsChance) {
            for (w in 0 until slot.windowCount) {
                if (rng.nextFloat() < 0.66f) {
                    mask = mask or (1 shl w)
                }
            }
            if (mask == 0) {
                mask = 1 shl rng.nextInt(slot.windowCount)
            }
        }
        slot.litWindowMask = mask
        slot.windowGlowAlpha = 0f
    }

    private fun pickStructureKind(worldId: WorldId): SceneryStructureKind = when (worldId) {
        WorldId.GOLDEN_DUNES -> when (rng.nextInt(8)) {
            0, 1 -> SceneryStructureKind.DESERT_HUT
            2 -> SceneryStructureKind.VILLAGE_CLUSTER
            3 -> SceneryStructureKind.WINDMILL
            4 -> SceneryStructureKind.ABANDONED_HOUSE
            5 -> SceneryStructureKind.BARN
            6 -> SceneryStructureKind.DECORATIVE_FENCE
            else -> SceneryStructureKind.WATCHTOWER
        }
        WorldId.ENCHANTED_WILDS -> when (rng.nextInt(8)) {
            0, 1 -> SceneryStructureKind.WOODEN_CABIN
            2 -> SceneryStructureKind.VILLAGE_CLUSTER
            3 -> SceneryStructureKind.RURAL_HOUSE
            4 -> SceneryStructureKind.BARN
            5 -> SceneryStructureKind.DECORATIVE_BRIDGE
            6 -> SceneryStructureKind.DECORATIVE_FENCE
            else -> SceneryStructureKind.WINDMILL
        }
        WorldId.NEON_FRONTIER -> when (rng.nextInt(7)) {
            0, 1 -> SceneryStructureKind.MOUNTAIN_CABIN
            2 -> SceneryStructureKind.VILLAGE_CLUSTER
            3 -> SceneryStructureKind.WINDMILL
            4 -> SceneryStructureKind.DECORATIVE_BRIDGE
            5 -> SceneryStructureKind.WATCHTOWER
            else -> SceneryStructureKind.DECORATIVE_FENCE
        }
        WorldId.BEYOND_HORIZON -> when (rng.nextInt(8)) {
            0, 1 -> SceneryStructureKind.RUINED_HOUSE
            2 -> SceneryStructureKind.WATCHTOWER
            3 -> SceneryStructureKind.VILLAGE_CLUSTER
            4 -> SceneryStructureKind.DECORATIVE_BRIDGE
            5 -> SceneryStructureKind.WINDMILL
            6 -> SceneryStructureKind.ABANDONED_HOUSE
            else -> SceneryStructureKind.DECORATIVE_FENCE
        }
    }

    private fun spawnWorldFlora(worldId: WorldId, worldX: Float) {
        val slot = flora.firstOrNull { !it.active } ?: flora.minBy { it.worldX }
        val kind = when (worldId) {
            WorldId.GOLDEN_DUNES -> when (rng.nextInt(6)) {
                0 -> SceneryFloraKind.DECORATIVE_TREE
                1, 2 -> SceneryFloraKind.SHRUB
                3 -> SceneryFloraKind.GRASS_CLUSTER
                4 -> SceneryFloraKind.FALLEN_BRANCH_DECOR
                else -> SceneryFloraKind.EXPOSED_ROOT_DECOR
            }
            WorldId.ENCHANTED_WILDS -> when (rng.nextInt(6)) {
                0 -> SceneryFloraKind.DECORATIVE_TREE
                1 -> SceneryFloraKind.SHRUB
                2 -> SceneryFloraKind.GRASS_CLUSTER
                3 -> SceneryFloraKind.WILDFLOWERS
                4 -> SceneryFloraKind.FALLEN_BRANCH_DECOR
                else -> SceneryFloraKind.EXPOSED_ROOT_DECOR
            }
            WorldId.NEON_FRONTIER -> when (rng.nextInt(5)) {
                0, 1 -> SceneryFloraKind.DECORATIVE_TREE
                2 -> SceneryFloraKind.SHRUB
                3 -> SceneryFloraKind.GRASS_CLUSTER
                else -> SceneryFloraKind.FALLEN_BRANCH_DECOR
            }
            WorldId.BEYOND_HORIZON -> when (rng.nextInt(6)) {
                0 -> SceneryFloraKind.DECORATIVE_TREE
                1 -> SceneryFloraKind.SHRUB
                2 -> SceneryFloraKind.WILDFLOWERS
                3 -> SceneryFloraKind.GRASS_CLUSTER
                4 -> SceneryFloraKind.FALLEN_BRANCH_DECOR
                else -> SceneryFloraKind.EXPOSED_ROOT_DECOR
            }
        }
        slot.active = true
        slot.worldId = worldId
        slot.kind = kind
        slot.depthLayer = if (kind == SceneryFloraKind.DECORATIVE_TREE) 0 else if (rng.nextFloat() < 0.35f) 1 else 0
        slot.worldX = worldX
        slot.scale = 0.78f + rng.nextFloat() * 0.48f
        slot.phase = rng.nextFloat() * 6.28f
        slot.swayOffset = 0f
        slot.colorVariant = abs(rng.nextInt(4))
    }

    private fun recycleBehind(cutoffX: Float) {
        for (i in structures.indices) {
            if (structures[i].active && structures[i].worldX + structures[i].width < cutoffX) {
                structures[i].active = false
            }
        }
        for (i in flora.indices) {
            if (flora[i].active && flora[i].worldX + 2.5f < cutoffX) {
                flora[i].active = false
            }
        }
    }

    companion object {
        /**
         * Maps EnvironmentSystem time-of-day into a smooth [0..1] house-window illumination factor:
         * 0.0 during bright morning/day, warm gradual rise at sunset/dusk, 0.85–1.0 at night.
         */
        fun computeNightWindowFactor(env: EnvironmentSystem): Float {
            val t = env.timeNormalized
            val duskRise = when {
                t >= 0.70f && t < 0.84f -> ((t - 0.70f) / 0.14f).coerceIn(0f, 1f)
                t >= 0.84f || t < 0.06f -> 1.0f
                t in 0.06f..0.16f -> (1f - (t - 0.06f) / 0.10f).coerceIn(0f, 1f)
                else -> 0f
            }
            val stormDimBoost = if (env.stormIntensity > 0.45f) (env.stormIntensity - 0.45f) * 0.45f else 0f
            return maxOf(duskRise, env.starOpacity, stormDimBoost).coerceIn(0f, 1f)
        }
    }
}
