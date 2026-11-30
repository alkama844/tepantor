package com.android.nafijrahaman.tepantor.game.world

import com.android.nafijrahaman.tepantor.data.models.WorldConfig
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.GameConfig
import com.android.nafijrahaman.tepantor.game.entities.ElevatedPlatform
import com.android.nafijrahaman.tepantor.game.entities.ObstacleEntity
import com.android.nafijrahaman.tepantor.game.entities.RockFormation
import com.android.nafijrahaman.tepantor.game.entities.TerrainGap
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Continuous procedural undulating terrain heightfield with reusable pools for chasm gaps,
 * traversable sloped rock formations, and elevated paths. Supports seamless C1-continuous
 * world-to-world terrain blending during mid-run world transitions with zero vertical seams.
 */
class TerrainSystem {

    val gaps = Array(GameConfig.MAX_GAPS) { TerrainGap() }
    val platforms = Array(GameConfig.MAX_PLATFORMS) { ElevatedPlatform() }
    val rockFormations = Array(GameConfig.MAX_ROCK_FORMATIONS) { RockFormation() }

    private var worldId: WorldId = WorldId.GOLDEN_DUNES
    private var slopeAmplitude: Float = 1.65f
    private var seedOffset: Float = 0f

    // Horizontal C1-continuous blend zone when transitioning between worlds mid-run
    private var prevWorldId: WorldId = WorldId.GOLDEN_DUNES
    private var prevSlopeAmplitude: Float = 1.65f
    private var blendStartX: Float = Float.NEGATIVE_INFINITY
    private var blendSpanMeters: Float = 22f

    fun reset(world: WorldConfig, seed: Float = 0f) {
        worldId = world.id
        slopeAmplitude = world.slopeAmplitude
        prevWorldId = world.id
        prevSlopeAmplitude = world.slopeAmplitude
        blendStartX = Float.NEGATIVE_INFINITY
        seedOffset = seed
        for (g in gaps) g.active = false
        for (p in platforms) p.active = false
        for (r in rockFormations) r.active = false
    }

    /**
     * Smoothly transitions upcoming terrain undulations to [nextWorld] starting at [fromX]
     * over [blendSpanMeters] using raised-cosine interpolation so ground elevation never pops.
     */
    fun transitionToWorld(nextWorld: WorldConfig, fromX: Float) {
        if (nextWorld.id == worldId) return
        prevWorldId = worldId
        prevSlopeAmplitude = slopeAmplitude
        worldId = nextWorld.id
        slopeAmplitude = nextWorld.slopeAmplitude
        blendStartX = fromX
    }

    private fun sampleWorldHeight(id: WorldId, amp: Float, x: Float): Float {
        val introBlend = (x / 18f).coerceIn(0f, 1f)
        val sx = x + seedOffset
        val raw = when (id) {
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
        return 1.8f + raw * (amp * 0.60f) * introBlend
    }

    fun getBaseHeightAt(x: Float): Float {
        if (blendStartX == Float.NEGATIVE_INFINITY || prevWorldId == worldId || x >= blendStartX + blendSpanMeters) {
            return sampleWorldHeight(worldId, slopeAmplitude, x)
        }
        if (x <= blendStartX) {
            return sampleWorldHeight(prevWorldId, prevSlopeAmplitude, x)
        }
        val u = ((x - blendStartX) / blendSpanMeters).coerceIn(0f, 1f)
        val smooth = 0.5f - 0.5f * cos(u * PI).toFloat()
        val hPrev = sampleWorldHeight(prevWorldId, prevSlopeAmplitude, x)
        val hNext = sampleWorldHeight(worldId, slopeAmplitude, x)
        return hPrev + (hNext - hPrev) * smooth
    }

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

    fun findGapContaining(x: Float): TerrainGap? {
        for (i in gaps.indices) {
            val g = gaps[i]
            if (g.contains(x)) return g
        }
        return null
    }

    /**
     * Returns the first active gap overlapped by [minX, maxX] (used for chasm far-wall checks
     * and safe transition / rocket suppression checks).
     */
    fun findGapOverlapping(minX: Float, maxX: Float): TerrainGap? {
        for (i in gaps.indices) {
            val g = gaps[i]
            if (g.active && maxX >= g.startX && minX <= g.endX) return g
        }
        return null
    }

    /**
     * Evaluates vertical chasm far-wall blocking so a character falling inside a gap cannot
     * tunnel horizontally through the solid cliff wall below the far lip.
     *
     * CRITICAL GUARANTEE: Never blocks a valid landing from above — returns null whenever the
     * character's previous foot height [prevFootY] is at or above `farLipY - CHASM_LIP_CLEARANCE`.
     */
    fun resolveChasmFarWallX(
        prevX: Float,
        currX: Float,
        prevFootY: Float,
        currFootY: Float,
        playerHalfWidth: Float
    ): Float? {
        for (i in gaps.indices) {
            val g = gaps[i]
            if (!g.active) continue
            // Only applies when approaching or descending inside this gap toward its far wall
            if (prevX < g.startX - playerHalfWidth) continue
            if (prevX > g.endX + 0.20f) continue

            val farLipY = getSurfaceHeightAt(g.endX)
            val wallX = g.endX - playerHalfWidth
            val belowFarLip = prevFootY < farLipY - GameConfig.CHASM_LIP_CLEARANCE &&
                currFootY < farLipY - GameConfig.CHASM_LIP_CLEARANCE * 0.5f

            if (belowFarLip && currX > wallX && prevX <= g.endX + 0.05f) {
                return wallX.coerceAtLeast(g.startX + 0.08f)
            }
        }
        return null
    }

    /**
     * Computes the consistent world-space death boundary below playable terrain for [x].
     * Inside a gap, anchors to the lower of the two cliff lips so the player always visibly falls
     * a consistent vertical distance before Game Over triggers.
     */
    fun getChasmDeathBoundaryY(x: Float): Float {
        val gap = findGapContaining(x) ?: findGapOverlapping(x - 0.5f, x + 0.5f)
        val referenceSurfaceY = if (gap != null) {
            minOf(getBaseHeightAt(gap.startX), getBaseHeightAt(gap.endX))
        } else {
            getBaseHeightAt(x)
        }
        return referenceSurfaceY + GameConfig.CHASM_DEATH_OFFSET
    }

    /**
     * Finds a valid solid-ground X coordinate safely past any active chasm at or ahead of [x]
     * for single-use Phoenix Feather fall recovery. Returns null if no valid safe bank exists.
     */
    fun findSafeRecoveryXAfterGap(x: Float): Float? {
        var candidateX = x
        val gap = findGapContaining(x) ?: findGapOverlapping(x - 0.6f, x + 0.6f)
        if (gap != null) {
            candidateX = gap.endX + 0.85f
        }
        // Step forward slightly if another gap immediately overlaps the candidate
        var attempts = 0
        while (attempts < 8 && isInsideGap(candidateX)) {
            val blocking = findGapContaining(candidateX) ?: break
            candidateX = blocking.endX + 0.85f
            attempts++
        }
        return if (!isInsideGap(candidateX)) candidateX else null
    }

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
     * Swept vertical top-surface support check for platforms, traversable obstacle tops, and ground.
     *
     * CRITICAL CHASM FIX:
     * Ground support is ONLY returned if:
     * 1. Actual solid ground exists at [x] (`!isInsideGap(x)`), AND
     * 2. The player's swept vertical path approached from ABOVE the terrain surface
     *    (`prevFootY >= entrySurfaceY - GROUND_TOP_LAND_TOLERANCE` and `currFootY <= surfaceY + 0.04f`).
     *
     * This both prevents high-speed tunneling through landing surfaces AND eliminates the V2.0 bug
     * where a falling player crossing `gap.endX` below the cliff lip snapped up onto the far bank.
     */
    fun findSupportHeight(
        x: Float,
        prevFootY: Float,
        currFootY: Float,
        obstacles: Array<ObstacleEntity>? = null,
        prevX: Float = x
    ): Float {
        var support = Float.NEGATIVE_INFINITY

        for (i in platforms.indices) {
            val plat = platforms[i]
            if (!plat.active) continue
            if (x >= plat.startX && x <= plat.endX) {
                if (prevFootY >= plat.y - 0.26f && currFootY <= plat.y + 0.20f) {
                    if (plat.y > support) support = plat.y
                }
            }
        }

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

        val surfaceY = getSurfaceHeightAt(x)
        val prevSurfaceY = if (isInsideGap(prevX)) surfaceY else getSurfaceHeightAt(prevX)
        val topThreshold = minOf(surfaceY, prevSurfaceY) - GameConfig.GROUND_TOP_LAND_TOLERANCE
        if (prevFootY >= topThreshold && currFootY <= surfaceY + 0.04f) {
            return surfaceY
        }
        return Float.NEGATIVE_INFINITY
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
