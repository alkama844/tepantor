package com.android.nafijrahaman.tepantor.game.world

import com.android.nafijrahaman.tepantor.data.models.WorldConfig
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.GameConfig
import com.android.nafijrahaman.tepantor.game.entities.ElevatedPlatform
import com.android.nafijrahaman.tepantor.game.entities.ObstacleEntity
import com.android.nafijrahaman.tepantor.game.entities.RockFormation
import com.android.nafijrahaman.tepantor.game.entities.TerrainGap
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Continuous procedural undulating terrain heightfield with reusable pools for chasm gaps,
 * traversable sloped rock formations, and elevated paths. Never grows unboundedly in memory.
 */
class TerrainSystem {

    val gaps = Array(GameConfig.MAX_GAPS) { TerrainGap() }
    val platforms = Array(GameConfig.MAX_PLATFORMS) { ElevatedPlatform() }
    val rockFormations = Array(GameConfig.MAX_ROCK_FORMATIONS) { RockFormation() }

    private var worldId: WorldId = WorldId.GOLDEN_DUNES
    private var slopeAmplitude: Float = 1.65f
    private var seedOffset: Float = 0f

    fun reset(world: WorldConfig, seed: Float = 0f) {
        worldId = world.id
        slopeAmplitude = world.slopeAmplitude
        seedOffset = seed
        for (g in gaps) g.active = false
        for (p in platforms) p.active = false
        for (r in rockFormations) r.active = false
    }

    /**
     * Smooth rolling dunes / hills base height (without rock formations) at world coordinate x.
     * Gentle opening slope for the first 18 meters so every run begins gracefully.
     */
    fun getBaseHeightAt(x: Float): Float {
        val introBlend = (x / 18f).coerceIn(0f, 1f)
        val sx = x + seedOffset
        val raw = when (worldId) {
            WorldId.GOLDEN_DUNES -> {
                sin(sx * 0.064f) * 1.10f +
                    sin(sx * 0.138f + 1.2f) * 0.54f +
                    cos(sx * 0.029f) * 0.72f
            }
            WorldId.ENCHANTED_WILDS -> {
                sin(sx * 0.076f) * 1.18f +
                    cos(sx * 0.158f + 0.7f) * 0.58f +
                    sin(sx * 0.034f) * 0.76f
            }
            WorldId.NEON_FRONTIER -> {
                sin(sx * 0.052f) * 0.90f +
                    sin(sx * 0.175f) * 0.34f +
                    cos(sx * 0.026f) * 0.52f
            }
            WorldId.BEYOND_HORIZON -> {
                sin(sx * 0.070f) * 1.26f +
                    sin(sx * 0.152f + 2.1f) * 0.62f +
                    cos(sx * 0.032f) * 0.84f
            }
        }
        return 1.8f + raw * (slopeAmplitude * 0.60f) * introBlend
    }

    /**
     * Additional smooth elevation contributed by any active traversable RockFormation at x.
     * Takes the highest formation when two consecutive formations overlap slightly.
     */
    fun getRockFormationOffsetAt(x: Float): Float {
        var maxOffset = 0f
        for (i in rockFormations.indices) {
            val rf = rockFormations[i]
            if (!rf.active) continue
            val off = rf.elevationAt(x)
            if (off > maxOffset) maxOffset = off
        }
        return maxOffset
    }

    /**
     * Unified continuous walkable ground height at x (base dunes + traversable rock formations).
     * Guarantees smooth ramp-up, flat top traversal, and ramp-down transitions.
     */
    fun getSurfaceHeightAt(x: Float): Float = getBaseHeightAt(x) + getRockFormationOffsetAt(x)

    fun getSlopeDerivativeAt(x: Float): Float {
        val eps = 0.18f
        return (getSurfaceHeightAt(x + eps) - getSurfaceHeightAt(x - eps)) / (2f * eps)
    }

    fun getSlopeAngleDegAt(x: Float): Float {
        val dyDx = getSlopeDerivativeAt(x)
        return Math.toDegrees(atan2(dyDx.toDouble(), 1.0)).toFloat()
    }

    fun isInsideGap(x: Float): Boolean {
        for (i in gaps.indices) {
            if (gaps[i].contains(x)) return true
        }
        return false
    }

    /**
     * Returns the Y elevation of an elevated platform if the player is currently standing on it
     * (within its horizontal span and near its surface), or Float.NEGATIVE_INFINITY otherwise.
     */
    fun findGroundedElevatedSupport(
        x: Float,
        currentFootY: Float,
        obstacles: Array<ObstacleEntity>? = null
    ): Float {
        var best = Float.NEGATIVE_INFINITY
        for (i in platforms.indices) {
            val plat = platforms[i]
            if (!plat.active) continue
            if (x >= plat.startX && x <= plat.endX &&
                currentFootY >= plat.y - 0.28f && currentFootY <= plat.y + 0.28f
            ) {
                if (plat.y > best) best = plat.y
            }
        }
        if (obstacles != null) {
            for (i in obstacles.indices) {
                val obs = obstacles[i]
                if (!obs.active || obs.smashed || !obs.traversableTop) continue
                val halfW = obs.width * 0.50f + 0.16f
                if (x >= obs.x - halfW && x <= obs.x + halfW) {
                    val top = obs.topY()
                    if (currentFootY >= top - 0.26f && currentFootY <= top + 0.26f) {
                        if (top > best) best = top
                    }
                }
            }
        }
        return best
    }

    /**
     * Returns ground elevation if solid ground, a traversable rock formation, a traversable obstacle top,
     * or an elevated platform supports the player at (x, prevFootY -> currFootY),
     * or Float.NEGATIVE_INFINITY if over an open chasm.
     */
    fun findSupportHeight(
        x: Float,
        prevFootY: Float,
        currFootY: Float,
        obstacles: Array<ObstacleEntity>? = null
    ): Float {
        var support = Float.NEGATIVE_INFINITY

        // 1. Elevated platforms (one-way landing from above)
        for (i in platforms.indices) {
            val plat = platforms[i]
            if (!plat.active) continue
            if (x >= plat.startX && x <= plat.endX) {
                if (prevFootY >= plat.y - 0.26f && currFootY <= plat.y + 0.20f) {
                    if (plat.y > support) support = plat.y
                }
            }
        }

        // 2. Solid traversable obstacle tops (e.g. jumping onto a boulder or stone pillar top)
        if (obstacles != null) {
            for (i in obstacles.indices) {
                val obs = obstacles[i]
                if (!obs.active || obs.smashed || !obs.traversableTop) continue
                val halfW = obs.width * 0.48f + 0.14f
                if (x >= obs.x - halfW && x <= obs.x + halfW) {
                    val top = obs.topY()
                    if (prevFootY >= top - GameConfig.OBSTACLE_TOP_LAND_TOLERANCE && currFootY <= top + 0.18f) {
                        if (top > support) support = top
                    }
                }
            }
        }

        if (support != Float.NEGATIVE_INFINITY) {
            return support
        }
        if (isInsideGap(x)) {
            return Float.NEGATIVE_INFINITY
        }
        return getSurfaceHeightAt(x)
    }

    fun spawnGap(startX: Float, endX: Float) {
        val slot = gaps.firstOrNull { !it.active } ?: gaps.minBy { it.endX }
        slot.spawn(startX, endX)
    }

    fun spawnPlatform(startX: Float, endX: Float, y: Float) {
        val slot = platforms.firstOrNull { !it.active } ?: platforms.minBy { it.endX }
        slot.spawn(startX, endX, y)
    }

    fun spawnRockFormation(
        startX: Float,
        rampUpWidth: Float,
        plateauWidth: Float,
        rampDownWidth: Float,
        height: Float
    ): RockFormation {
        val slot = rockFormations.firstOrNull { !it.active } ?: rockFormations.minBy { it.endX }
        slot.spawn(startX, rampUpWidth, plateauWidth, rampDownWidth, height)
        return slot
    }

    fun recycleBehind(cutoffX: Float) {
        for (i in gaps.indices) {
            if (gaps[i].active && gaps[i].endX < cutoffX) {
                gaps[i].active = false
            }
        }
        for (i in platforms.indices) {
            if (platforms[i].active && platforms[i].endX < cutoffX) {
                platforms[i].active = false
            }
        }
        for (i in rockFormations.indices) {
            if (rockFormations[i].active && rockFormations[i].endX < cutoffX) {
                rockFormations[i].active = false
            }
        }
    }
}
