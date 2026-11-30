package com.android.nafijrahaman.tepantor.game.world

import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.entities.ObstacleEntity
import com.android.nafijrahaman.tepantor.game.entities.PlayerEntity
import com.android.nafijrahaman.tepantor.game.powers.MagicalPowerManager
import kotlin.random.Random

enum class WorldTransitionPhase {
    IDLE,
    QUEUED,
    BLENDING
}

/**
 * Manages random safe-point world transitions across permanently unlocked worlds during Endless runs.
 *
 * Strict guarantees:
 * - Only selects from permanently unlocked worlds (never locked worlds).
 * - Avoids immediate repeats whenever >= 2 worlds are unlocked.
 * - Never executes a world switch during unsafe moments (mid-air, jump initiation, landing squash,
 *   sliding, recovery/invulnerability, chasm proximity, or imminent obstacle collision).
 * - Never resets run distance, score, speed progression, or active magical powers.
 * - Supports injectable [Random] for 100% deterministic JVM unit tests.
 */
class WorldTransitionManager(
    private var rng: Random = Random.Default
) {
    var phase: WorldTransitionPhase = WorldTransitionPhase.IDLE
        private set

    var previousWorldId: WorldId = WorldId.GOLDEN_DUNES
        private set

    var activeWorldId: WorldId = WorldId.GOLDEN_DUNES
        private set

    var queuedTargetWorldId: WorldId? = null
        private set

    /**
     * Normalized visual blend factor [0..1]:
     * 0.0 = previous world, 1.0 = active world (fully transitioned).
     */
    var blendProgress: Float = 1f
        private set

    var transitionBannerWorldId: WorldId? = null
        private set

    var transitionBannerTimer: Float = 0f
        private set

    var nextTransitionDistanceMeters: Int = FIRST_TRANSITION_MIN_METERS
        private set

    private val visitedWorldSet = LinkedHashSet<WorldId>()

    val visitedWorlds: List<WorldId>
        get() = visitedWorldSet.toList()

    fun setRandomForTesting(random: Random) {
        rng = random
    }

    fun reset(startingWorldId: WorldId, seed: Long? = null) {
        if (seed != null) {
            rng = Random(seed)
        }
        phase = WorldTransitionPhase.IDLE
        previousWorldId = startingWorldId
        activeWorldId = startingWorldId
        queuedTargetWorldId = null
        blendProgress = 1f
        transitionBannerWorldId = null
        transitionBannerTimer = 0f
        visitedWorldSet.clear()
        visitedWorldSet.add(startingWorldId)
        nextTransitionDistanceMeters = FIRST_TRANSITION_MIN_METERS + rng.nextInt(TRANSITION_INTERVAL_VARIANCE)
    }

    /**
     * Pure deterministic selection helper choosing the next unlocked world.
     * - Returns null if fewer than 2 worlds are unlocked (stays in current world).
     * - Never returns a locked world.
     * - Avoids immediate repeat of [currentWorld] when >= 2 worlds are unlocked.
     */
    fun selectNextUnlockedWorld(currentWorld: WorldId, unlockedWorlds: Set<WorldId>): WorldId? {
        if (unlockedWorlds.size <= 1) return null
        val candidates = WorldId.entries.filter { it in unlockedWorlds && it != currentWorld }
        if (candidates.isEmpty()) return null
        return candidates[rng.nextInt(candidates.size)]
    }

    /**
     * Evaluates whether the player is currently at a physically safe transition point.
     * Blocks transitions during jump initiation, mid-air, landing squash, sliding,
     * phoenix/talisman recovery, flying carpet descent, gaps, or imminent hazards.
     */
    fun isSafeTransitionPoint(
        player: PlayerEntity,
        terrain: TerrainSystem,
        obstacles: Array<ObstacleEntity>,
        powerManager: MagicalPowerManager
    ): Boolean {
        if (!player.onGround) return false
        if (player.standingOnElevatedSurface) return false
        if (player.jumpBufferTimer > 0f) return false
        if (player.landingSquashTimer > 0f) return false
        if (player.recoveryTimer > 0f) return false
        if (player.slideTimer > 0f) return false
        if (powerManager.isFlyingCarpetActive() || powerManager.isCarpetLandingGraceActive()) return false
        if (powerManager.isInRecoveryWindow()) return false

        // Do not transition right over or approaching a chasm
        if (terrain.isInsideGap(player.x) ||
            terrain.isInsideGap(player.x + 1.5f) ||
            terrain.isInsideGap(player.x + 3.2f)
        ) {
            return false
        }

        // Do not transition when an active hazard is immediately adjacent/ahead
        for (i in obstacles.indices) {
            val obs = obstacles[i]
            if (!obs.active || obs.smashed) continue
            val dx = obs.x - player.x
            if (dx > -1.2f && dx < SAFE_OBSTACLE_CLEARANCE_METERS) {
                return false
            }
        }
        return true
    }

    /**
     * Explicitly queues a transition (used by distance pacing and unit tests).
     * Returns the queued WorldId, or null if no eligible unlocked destination exists.
     */
    fun requestTransition(unlockedWorlds: Set<WorldId>): WorldId? {
        if (phase != WorldTransitionPhase.IDLE) return queuedTargetWorldId
        val target = selectNextUnlockedWorld(activeWorldId, unlockedWorlds) ?: return null
        queuedTargetWorldId = target
        phase = WorldTransitionPhase.QUEUED
        return target
    }

    /**
     * Advances transition state machine.
     * Returns the new [WorldId] on the exact tick a queued transition safely executes, or null otherwise.
     */
    fun update(
        dt: Float,
        distanceMeters: Int,
        allowRandomTransitions: Boolean,
        unlockedWorlds: Set<WorldId>,
        player: PlayerEntity,
        terrain: TerrainSystem,
        obstacles: Array<ObstacleEntity>,
        powerManager: MagicalPowerManager
    ): WorldId? {
        if (transitionBannerTimer > 0f) {
            transitionBannerTimer = (transitionBannerTimer - dt).coerceAtLeast(0f)
            if (transitionBannerTimer <= 0f) {
                transitionBannerWorldId = null
            }
        }

        if (phase == WorldTransitionPhase.BLENDING) {
            blendProgress = (blendProgress + dt / BLEND_DURATION_SECONDS).coerceIn(0f, 1f)
            if (blendProgress >= 1f) {
                previousWorldId = activeWorldId
                phase = WorldTransitionPhase.IDLE
            }
            return null
        }

        if (!allowRandomTransitions) return null

        // Trigger a new transition request once distance reaches the next interval (only if >= 2 worlds unlocked)
        if (phase == WorldTransitionPhase.IDLE && distanceMeters >= nextTransitionDistanceMeters) {
            if (unlockedWorlds.size >= 2) {
                requestTransition(unlockedWorlds)
            } else {
                // Re-check smoothly later if player unlocks World 2 mid-run
                nextTransitionDistanceMeters = distanceMeters + 120
            }
        }

        if (phase == WorldTransitionPhase.QUEUED) {
            val target = queuedTargetWorldId
            if (target == null || target !in unlockedWorlds || target == activeWorldId) {
                queuedTargetWorldId = null
                phase = WorldTransitionPhase.IDLE
                return null
            }
            if (isSafeTransitionPoint(player, terrain, obstacles, powerManager)) {
                previousWorldId = activeWorldId
                activeWorldId = target
                queuedTargetWorldId = null
                blendProgress = 0f
                phase = WorldTransitionPhase.BLENDING
                visitedWorldSet.add(target)
                transitionBannerWorldId = target
                transitionBannerTimer = TRANSITION_BANNER_DURATION
                nextTransitionDistanceMeters = distanceMeters + TRANSITION_INTERVAL_MIN_METERS + rng.nextInt(TRANSITION_INTERVAL_VARIANCE)
                return target
            }
        }

        return null
    }

    companion object {
        const val FIRST_TRANSITION_MIN_METERS = 380
        const val TRANSITION_INTERVAL_MIN_METERS = 420
        const val TRANSITION_INTERVAL_VARIANCE = 140
        const val BLEND_DURATION_SECONDS = 2.4f
        const val TRANSITION_BANNER_DURATION = 3.0f
        const val SAFE_OBSTACLE_CLEARANCE_METERS = 6.2f
    }
}
