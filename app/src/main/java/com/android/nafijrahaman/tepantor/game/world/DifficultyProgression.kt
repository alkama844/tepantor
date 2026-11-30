package com.android.nafijrahaman.tepantor.game.world

import com.android.nafijrahaman.tepantor.game.GameConfig
import com.android.nafijrahaman.tepantor.game.powers.MagicalPowerConfig

/**
 * Single authoritative speed & difficulty progression calculator for TEPANTORER MATH Version 2.
 *
 * Guarantees:
 * - Starts at each world's relaxed starting speed (e.g., 4.3 m/s in Golden Dunes).
 * - Scales smoothly and continuously with run distance without sudden jumps or resets on world transitions.
 * - Enforces a configurable global maximum speed cap that even Wind Spirit and Solar Surge respect.
 * - Computes fair reaction-time-based minimum obstacle spacing across all speeds.
 */
object DifficultyProgression {

    /**
     * Configurable global speed ceiling (m/s).
     * Even with Wind Spirit or Solar Surge active, horizontal velocity stays safely playable.
     */
    const val GLOBAL_MAX_SPEED: Float = 10.8f

    /**
     * Extra continuous endurance cruise speed gained beyond the first 2,600m ramp,
     * still bounded strictly below GLOBAL_MAX_SPEED.
     */
    private const val ENDURANCE_EXTRA_SPEED: Float = 1.1f

    /**
     * Smooth normalized difficulty curve [0..1] across distance.
     * Reaches ~0.78 by 2,600m and approaches 1.0 asymptotically for long runs.
     */
    fun computeDifficulty(distanceMeters: Int): Float {
        val d = distanceMeters.coerceAtLeast(0).toFloat()
        val ramp = GameConfig.movement.difficultyRampDistanceMeters.coerceAtLeast(100f)
        val linear = (d / ramp).coerceIn(0f, 1f)
        // Blend gentle early ramp with sustained long-run scaling
        val asymptotic = d / (d + ramp * 0.55f)
        return (linear * 0.65f + asymptotic * 0.35f).coerceIn(0f, 1f)
    }

    /**
     * Computes the continuous base cruise speed for the current run distance.
     * Uses the run's initial starting speed baseline so transitioning between worlds
     * NEVER causes a jarring speed reset or abrupt jump.
     */
    fun computeBaseCruiseSpeed(
        runStartBaseSpeed: Float,
        runMaxBaseSpeed: Float,
        distanceMeters: Int
    ): Float {
        val d = distanceMeters.coerceAtLeast(0).toFloat()
        val ramp = GameConfig.movement.difficultyRampDistanceMeters.coerceAtLeast(100f)
        val primaryProgress = (d / ramp).coerceIn(0f, 1f)
        val smoothPrimary = primaryProgress * primaryProgress * (3f - 2f * primaryProgress)

        // Gentle endurance ramp past 2,600m (2,600m -> 6,000m)
        val enduranceProgress = ((d - ramp) / 3400f).coerceIn(0f, 1f)
        val cruise = runStartBaseSpeed +
            smoothPrimary * (runMaxBaseSpeed - runStartBaseSpeed) +
            enduranceProgress * ENDURANCE_EXTRA_SPEED

        return cruise.coerceIn(runStartBaseSpeed, GLOBAL_MAX_SPEED - 1.0f)
    }

    /**
     * Single authoritative horizontal target speed integrating:
     * - continuous distance progression
     * - Wind Spirit magical multiplier
     * - Solar Surge boost bonus
     * - optional terrain modifiers (sand pit drag / ice glide)
     * - strict enforcement of [globalMaxSpeed]
     */
    fun computeAuthoritativeTargetSpeed(
        runStartBaseSpeed: Float,
        runMaxBaseSpeed: Float,
        distanceMeters: Int,
        windSpiritActive: Boolean,
        boostActive: Boolean,
        terrainSpeedMultiplier: Float = 1f,
        globalMaxSpeed: Float = GLOBAL_MAX_SPEED
    ): Float {
        var target = computeBaseCruiseSpeed(runStartBaseSpeed, runMaxBaseSpeed, distanceMeters)
        if (windSpiritActive) {
            target *= MagicalPowerConfig.WIND_SPIRIT_SPEED_MULTIPLIER
        }
        if (boostActive) {
            target += GameConfig.BOOST_SPEED_BONUS
        }
        target *= terrainSpeedMultiplier.coerceIn(0.65f, 1.18f)
        return target.coerceIn(runStartBaseSpeed * 0.72f, globalMaxSpeed)
    }

    /**
     * Minimum fair horizontal distance (meters) between sequential hazards so the player always
     * has comfortable reaction time, jump/slide recovery, and landing space at any speed.
     */
    fun computeMinObstacleSpacing(currentSpeed: Float, difficulty: Float): Float {
        val safeSpeed = currentSpeed.coerceIn(4.0f, GLOBAL_MAX_SPEED)
        // Reaction window scales gently from 1.75s early -> 1.25s at high difficulty
        val reactionSeconds = (1.75f - difficulty * 0.50f).coerceIn(1.20f, 1.85f)
        return (safeSpeed * reactionSeconds + 2.8f).coerceAtLeast(9.5f)
    }

    /**
     * Probability [0..1] of spawning a dynamic obstacle (falling icicle / rolling stone / falling stone)
     * inside eligible hazard segments. Scales smoothly with difficulty.
     */
    fun computeDynamicHazardChance(difficulty: Float): Float {
        return (0.14f + difficulty.coerceIn(0f, 1f) * 0.24f).coerceIn(0.14f, 0.38f)
    }

    /**
     * Probability [0..1] of spawning a magical collectible power in an eligible segment.
     */
    fun computePowerSpawnChance(difficulty: Float): Float {
        return (0.28f + difficulty.coerceIn(0f, 1f) * 0.14f).coerceIn(0.28f, 0.42f)
    }
}
