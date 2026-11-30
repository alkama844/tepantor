package com.android.nafijrahaman.tepantor.game.collision

import com.android.nafijrahaman.tepantor.game.GameConfig
import com.android.nafijrahaman.tepantor.game.entities.CollectibleEntity
import com.android.nafijrahaman.tepantor.game.entities.ObstacleCategory
import com.android.nafijrahaman.tepantor.game.entities.ObstacleEntity
import com.android.nafijrahaman.tepantor.game.entities.ObstacleKind
import com.android.nafijrahaman.tepantor.game.entities.PlayerEntity
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure, deterministic collision detection, obstacle top-surface resolution, slide-under clearance,
 * terrain hazard detection, and collectible-only magnetic attraction logic.
 */
object CollisionSystem {

    sealed class ObstacleContact {
        data object None : ObstacleContact()
        data class RideTop(val surfaceY: Float) : ObstacleContact()
        data class StepOver(val surfaceY: Float) : ObstacleContact()
        data object SlowHazard : ObstacleContact()
        data object SlipperySurface : ObstacleContact()
        data object Crash : ObstacleContact()
    }

    fun playerActiveHeight(player: PlayerEntity): Float =
        if (player.isCrouchingOrSliding()) GameConfig.PLAYER_SLIDE_HEIGHT else GameConfig.PLAYER_HEIGHT

    /**
     * Classifies contact between the player and an obstacle with slope/top & crouch/slide awareness:
     * - Allows smoothly landing on and running across the flat top of traversable rocks/pillars/trunks/walls.
     * - Allows gently stepping up/over low rounded rocks/roots/branches when feet nearly clear the crest.
     * - Allows sliding cleanly beneath SLIDE_UNDER overhead hazards (hanging vines, low branches, stone arches).
     * - Applies terrain surface effects for SAND_PIT and SLIPPERY_ICE_PATCH without instant death.
     * - Preserves fair hazard crashes for spikes, barriers, thorns, falling/rolling hazards, or front-wall impacts.
     */
    fun resolvePlayerObstacleContact(
        player: PlayerEntity,
        prevPlayerY: Float,
        obstacle: ObstacleEntity
    ): ObstacleContact {
        if (!obstacle.active || obstacle.smashed) return ObstacleContact.None

        val pHalfW = GameConfig.PLAYER_WIDTH * 0.5f - GameConfig.PLAYER_HITBOX_INSET_X
        val pLeft = player.x - pHalfW
        val pRight = player.x + pHalfW
        val pBottom = player.y + GameConfig.PLAYER_HITBOX_INSET_Y
        val pTop = player.y + playerActiveHeight(player) - GameConfig.PLAYER_HITBOX_INSET_Y

        val oHalfW = obstacle.width * 0.44f
        val oLeft = obstacle.x - oHalfW
        val oRight = obstacle.x + oHalfW
        val oBottom = obstacle.y
        val oTop = obstacle.topY()

        // Horizontal overlap check
        if (pRight <= oLeft || pLeft >= oRight) return ObstacleContact.None

        // Terrain surface patches (sand pits & slippery ice): trigger only when feet are near surface
        if (obstacle.kind == ObstacleKind.SAND_PIT) {
            return if (player.y <= oTop + 0.16f) ObstacleContact.SlowHazard else ObstacleContact.None
        }
        if (obstacle.kind == ObstacleKind.SLIPPERY_ICE_PATCH) {
            return if (player.y <= oTop + 0.16f) ObstacleContact.SlipperySurface else ObstacleContact.None
        }

        // Slide-under overhead hazards (hanging vines, low branches, frozen branches, stone arches)
        if (obstacle.kind.category == ObstacleCategory.SLIDE_UNDER) {
            return if (pTop > oBottom + 0.04f && pBottom < oTop) {
                ObstacleContact.Crash
            } else {
                ObstacleContact.None
            }
        }

        // 1. Standing on / descending cleanly onto a traversable obstacle top
        if (obstacle.traversableTop) {
            val approachingFromAbove = prevPlayerY >= oTop - GameConfig.OBSTACLE_TOP_LAND_TOLERANCE &&
                player.y <= oTop + 0.16f &&
                player.vy <= 0.5f
            if (approachingFromAbove) {
                return ObstacleContact.RideTop(oTop)
            }
        }

        // Standard solid AABB overlap check (with forgiving top inset)
        val hazardTop = oBottom + obstacle.height * 0.88f
        if (pTop <= oBottom || pBottom >= hazardTop) {
            return ObstacleContact.None
        }

        // 2. Smooth step-over for low traversable rocks, roots, fallen branches, and mushrooms
        val isStepOverEligible = obstacle.kind == ObstacleKind.DESERT_ROCK ||
            obstacle.kind == ObstacleKind.FALLEN_BRANCH ||
            obstacle.kind == ObstacleKind.EXPOSED_ROOTS ||
            obstacle.kind == ObstacleKind.SNOW_BOULDER ||
            obstacle.kind == ObstacleKind.GIANT_MUSHROOM
        if (isStepOverEligible && (oTop - player.y) <= GameConfig.TRAVERSABLE_STEP_UP_HEIGHT) {
            return ObstacleContact.StepOver(oTop)
        }

        return ObstacleContact.Crash
    }

    fun checkPlayerObstacleHit(player: PlayerEntity, obstacle: ObstacleEntity): Boolean {
        if (!obstacle.active || obstacle.smashed) return false

        val pHalfW = GameConfig.PLAYER_WIDTH * 0.5f - GameConfig.PLAYER_HITBOX_INSET_X
        val pLeft = player.x - pHalfW
        val pRight = player.x + pHalfW
        val pBottom = player.y + GameConfig.PLAYER_HITBOX_INSET_Y
        val pTop = player.y + playerActiveHeight(player) - GameConfig.PLAYER_HITBOX_INSET_Y

        val oHalfW = obstacle.width * 0.44f
        val oLeft = obstacle.x - oHalfW
        val oRight = obstacle.x + oHalfW
        val oBottom = obstacle.y
        val oTop = obstacle.y + obstacle.height * 0.90f

        return pRight > oLeft && pLeft < oRight && pTop > oBottom && pBottom < oTop
    }

    fun checkPlayerCollectibleHit(player: PlayerEntity, collectible: CollectibleEntity): Boolean {
        if (!collectible.active || collectible.collected) return false

        val pcx = player.x
        val pcy = player.y + playerActiveHeight(player) * 0.52f
        val dx = pcx - collectible.x
        val dy = pcy - collectible.y
        val hitRadius = collectible.radius + 0.52f
        return (dx * dx + dy * dy) <= (hitRadius * hitRadius)
    }

    /**
     * Pulls ONLY valid collectibles toward the player (never obstacles or hazards).
     */
    fun applyMagnetism(
        player: PlayerEntity,
        collectible: CollectibleEntity,
        dt: Float,
        magnetUnlocked: Boolean,
        radius: Float = GameConfig.MAGNET_RADIUS,
        pullSpeed: Float = GameConfig.MAGNET_PULL_SPEED
    ) {
        if (!magnetUnlocked || !collectible.active || collectible.collected) return

        val pcx = player.x
        val pcy = player.y + playerActiveHeight(player) * 0.52f
        val dx = pcx - collectible.x
        val dy = pcy - collectible.y
        val distSq = dx * dx + dy * dy
        if (distSq < radius * radius && distSq > 0.0004f) {
            collectible.magnetized = true
            val dist = sqrt(distSq)
            val pull = pullSpeed * dt
            collectible.x += (dx / dist) * pull
            collectible.y += (dy / dist) * pull
        }
    }

    enum class LandingEvaluation {
        PERFECT,
        SAFE,
        CRASH
    }

    fun evaluateLanding(playerRotationDeg: Float, slopeAngleDeg: Float): LandingEvaluation {
        var delta = (playerRotationDeg - slopeAngleDeg) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        val absDelta = abs(delta)
        return when {
            absDelta <= GameConfig.PERFECT_LANDING_ANGLE_TOLERANCE_DEG -> LandingEvaluation.PERFECT
            absDelta <= GameConfig.SAFE_LANDING_ANGLE_TOLERANCE_DEG -> LandingEvaluation.SAFE
            else -> LandingEvaluation.CRASH
        }
    }
}
