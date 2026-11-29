package com.android.nafijrahaman.tepantor.game.collision

import com.android.nafijrahaman.tepantor.game.GameConfig
import com.android.nafijrahaman.tepantor.game.entities.CollectibleEntity
import com.android.nafijrahaman.tepantor.game.entities.ObstacleEntity
import com.android.nafijrahaman.tepantor.game.entities.ObstacleKind
import com.android.nafijrahaman.tepantor.game.entities.PlayerEntity
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure, deterministic collision detection, obstacle top-surface resolution, & magnetic attraction logic.
 * Independently unit-testable with zero graphics or Android framework dependencies.
 */
object CollisionSystem {

    sealed class ObstacleContact {
        data object None : ObstacleContact()
        data class RideTop(val surfaceY: Float) : ObstacleContact()
        data class StepOver(val surfaceY: Float) : ObstacleContact()
        data object Crash : ObstacleContact()
    }

    /**
     * Classifies contact between the player and an obstacle with slope/top awareness:
     * - Allows smoothly landing on and running across the flat top of traversable rocks/pillars.
     * - Allows gently stepping up/over low rounded rocks when the player's feet nearly clear the crest.
     * - Preserves fair hazard crashes for spikes, barriers, drones, or full front-wall impacts.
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
        val pTop = player.y + GameConfig.PLAYER_HEIGHT - GameConfig.PLAYER_HITBOX_INSET_Y

        val oHalfW = obstacle.width * 0.44f
        val oLeft = obstacle.x - oHalfW
        val oRight = obstacle.x + oHalfW
        val oBottom = obstacle.y
        val oTop = obstacle.topY()

        // Horizontal overlap check
        if (pRight <= oLeft || pLeft >= oRight) return ObstacleContact.None

        // 1. Standing on / descending cleanly onto a traversable obstacle top
        if (obstacle.traversableTop) {
            val approachingFromAbove = prevPlayerY >= oTop - GameConfig.OBSTACLE_TOP_LAND_TOLERANCE &&
                player.y <= oTop + 0.16f &&
                player.vy <= 0.5f
            if (approachingFromAbove) {
                return ObstacleContact.RideTop(oTop)
            }
        }

        // Standard solid AABB overlap check (with forgiving top inset so skimming the crest doesn't unfairly crash)
        val hazardTop = oBottom + obstacle.height * 0.88f
        if (pTop <= oBottom || pBottom >= hazardTop) {
            return ObstacleContact.None
        }

        // 2. Smooth step-over for low traversable rocks when feet are near the upper crest
        if (obstacle.kind == ObstacleKind.DESERT_ROCK &&
            (oTop - player.y) <= GameConfig.TRAVERSABLE_STEP_UP_HEIGHT
        ) {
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
        val pTop = player.y + GameConfig.PLAYER_HEIGHT - GameConfig.PLAYER_HITBOX_INSET_Y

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
        val pcy = player.y + GameConfig.PLAYER_HEIGHT * 0.52f
        val dx = pcx - collectible.x
        val dy = pcy - collectible.y
        val hitRadius = collectible.radius + 0.52f
        return (dx * dx + dy * dy) <= (hitRadius * hitRadius)
    }

    fun applyMagnetism(player: PlayerEntity, collectible: CollectibleEntity, dt: Float, magnetUnlocked: Boolean) {
        if (!magnetUnlocked || !collectible.active || collectible.collected) return

        val pcx = player.x
        val pcy = player.y + GameConfig.PLAYER_HEIGHT * 0.52f
        val dx = pcx - collectible.x
        val dy = pcy - collectible.y
        val distSq = dx * dx + dy * dy
        val maxR = GameConfig.MAGNET_RADIUS
        if (distSq < maxR * maxR && distSq > 0.0004f) {
            collectible.magnetized = true
            val dist = sqrt(distSq)
            val pull = GameConfig.MAGNET_PULL_SPEED * dt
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
