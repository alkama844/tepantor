package com.android.nafijrahaman.tepantor.game.wildlife

import com.android.nafijrahaman.tepantor.game.PlayerAnimState
import com.android.nafijrahaman.tepantor.game.entities.PlayerEntity
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Behavioral animation states for the Traveler's living Eagle Companion.
 */
enum class EagleState {
    PERCHED_IDLE,
    PERCHED_LOOK_AROUND,
    TAKEOFF,
    FLYING_ALONGSIDE,
    FLYING_AWAY,
    RETURNING,
    LANDING
}

/**
 * Zero-allocation living Eagle Companion state machine.
 *
 * Naturally alternates between perching on the Traveler's shoulder (with subtle breathing,
 * head scanning, and wing adjustments), taking off gracefully when the Traveler leaps or on
 * natural exploration intervals, flying alongside with varied thermal height and wingbeats,
 * soaring farther across the landscape, and returning smoothly to land back on the shoulder.
 */
class EagleCompanion {

    var active: Boolean = true
    var state: EagleState = EagleState.FLYING_ALONGSIDE
        private set

    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f

    // Articulated visual animation parameters (zero allocation)
    var wingPhase: Float = 0f
    var wingOpenAmount: Float = 1f     // 0 = neatly folded on shoulder, 1 = full wingspan
    var bodyPitchDeg: Float = 0f
    var headTurnAmount: Float = 0f     // -1 = looking back, 0 = forward, +1 = scanning ahead/up
    var facingRight: Boolean = true
    var featherRuffle: Float = 0f
    var opacity: Float = 1f

    private var stateTimer: Float = 0f
    private var stateDuration: Float = 7.5f
    private var soarClock: Float = 0f
    private var targetOffsetX: Float = -1.6f
    private var targetOffsetY: Float = 2.6f
    private var callCooldown: Float = 8f
    private var eagleCallRequested: Boolean = false
    private var rng = Random(5189)

    fun consumeEagleCall(): Boolean {
        val v = eagleCallRequested
        eagleCallRequested = false
        return v
    }

    fun reset(player: PlayerEntity, seed: Long = 5189L, startPerched: Boolean = true) {
        rng = Random(seed + 331L)
        active = true
        soarClock = 0f
        opacity = 1f
        facingRight = true
        headTurnAmount = 0f
        featherRuffle = 0f
        callCooldown = 7.5f + rng.nextFloat() * 5.0f
        eagleCallRequested = false

        player.updateShoulderAnchor()
        if (startPerched) {
            state = EagleState.PERCHED_IDLE
            stateTimer = 0f
            stateDuration = 4.5f + rng.nextFloat() * 3.5f
            x = player.shoulderWorldX
            y = player.shoulderWorldY
            vx = player.vx
            vy = 0f
            wingOpenAmount = 0f
            wingPhase = 0f
            bodyPitchDeg = 0f
        } else {
            state = EagleState.FLYING_ALONGSIDE
            stateTimer = 0f
            stateDuration = 8.0f + rng.nextFloat() * 4.5f
            targetOffsetX = -1.5f
            targetOffsetY = 2.6f
            x = player.x + targetOffsetX
            y = player.y + targetOffsetY
            vx = player.vx
            vy = 0f
            wingOpenAmount = 1f
            wingPhase = 0f
            bodyPitchDeg = 0f
        }
    }

    /**
     * Deterministic state setter used by unit tests to verify every behavioral transition.
     */
    fun forceStateForTest(newState: EagleState, player: PlayerEntity) {
        transitionTo(newState, player, allowCall = true)
    }

    fun update(
        dt: Float,
        player: PlayerEntity,
        cameraLeft: Float,
        cameraRight: Float,
        cameraTop: Float,
        windStrength: Float,
        stormIntensity: Float
    ) {
        if (!active) return

        soarClock += dt
        stateTimer += dt
        if (callCooldown > 0f) {
            callCooldown = (callCooldown - dt).coerceAtLeast(0f)
        }

        val shoulderX = player.shoulderWorldX
        val shoulderY = player.shoulderWorldY
        val playerAcrobatic = player.animState == PlayerAnimState.BACKFLIP ||
            player.animState == PlayerAnimState.FRONTFLIP ||
            player.animState == PlayerAnimState.BOOSTING ||
            player.animState == PlayerAnimState.CRASHED
        val playerHighJump = !player.onGround && player.vy > 6.2f
        val calmForPerch = player.onGround &&
            player.animState != PlayerAnimState.CRASHED &&
            player.boostTimer <= 0f &&
            abs(player.rotationDeg) < 28f &&
            stormIntensity < 0.70f

        when (state) {
            EagleState.PERCHED_IDLE -> {
                followShoulder(dt, shoulderX, shoulderY, player, windStrength)
                wingOpenAmount = approach(wingOpenAmount, 0.04f + windStrength * 0.08f, dt * 4.5f)
                headTurnAmount = approach(headTurnAmount, sin(soarClock * 0.9f) * 0.16f, dt * 3.0f)
                featherRuffle = sin(soarClock * 5.2f) * (0.04f + windStrength * 0.08f)

                when {
                    playerAcrobatic || playerHighJump || stormIntensity > 0.72f -> {
                        transitionTo(EagleState.TAKEOFF, player, allowCall = true)
                    }
                    stateTimer >= stateDuration -> {
                        if (rng.nextFloat() < 0.55f) {
                            transitionTo(EagleState.PERCHED_LOOK_AROUND, player, allowCall = false)
                        } else {
                            transitionTo(EagleState.TAKEOFF, player, allowCall = true)
                        }
                    }
                }
            }

            EagleState.PERCHED_LOOK_AROUND -> {
                followShoulder(dt, shoulderX, shoulderY, player, windStrength)
                // Expressive curious scanning & subtle wing shuffle
                val scanWave = sin(stateTimer * 2.6f)
                headTurnAmount = approach(headTurnAmount, scanWave * 0.85f, dt * 5.5f)
                wingOpenAmount = approach(
                    wingOpenAmount,
                    if (abs(scanWave) > 0.72f) 0.22f else 0.06f,
                    dt * 3.8f
                )
                featherRuffle = sin(soarClock * 7.5f) * (0.06f + windStrength * 0.10f)

                when {
                    playerAcrobatic || playerHighJump || stormIntensity > 0.72f -> {
                        transitionTo(EagleState.TAKEOFF, player, allowCall = true)
                    }
                    stateTimer >= stateDuration -> {
                        if (rng.nextFloat() < 0.58f) {
                            transitionTo(EagleState.TAKEOFF, player, allowCall = true)
                        } else {
                            transitionTo(EagleState.PERCHED_IDLE, player, allowCall = false)
                        }
                    }
                }
            }

            EagleState.TAKEOFF -> {
                // Spring upward and spread wings cleanly off the shoulder
                wingPhase += dt * 13.5f
                wingOpenAmount = approach(wingOpenAmount, 1.0f, dt * 5.2f)
                headTurnAmount = approach(headTurnAmount, 0.25f, dt * 4f)
                val targetVx = player.vx + 1.2f
                vx += (targetVx - vx) * (dt * 4.5f).coerceIn(0f, 1f)
                vy += (3.4f - vy) * (dt * 4.2f).coerceIn(0f, 1f)
                x += vx * dt
                y += vy * dt
                bodyPitchDeg = approach(bodyPitchDeg, 18f, dt * 7f)
                facingRight = true

                if (stateTimer >= stateDuration) {
                    transitionTo(EagleState.FLYING_ALONGSIDE, player, allowCall = false)
                }
            }

            EagleState.FLYING_ALONGSIDE -> {
                // Organic thermal height drift and occasional position variation
                val thermalY = sin(soarClock * 0.85f) * 0.75f + cos(soarClock * 0.42f) * 0.35f
                val driftX = sin(soarClock * 0.52f) * 1.45f
                val desiredX = player.x + targetOffsetX + driftX
                val desiredY = (player.y + targetOffsetY + thermalY).coerceAtMost(cameraTop - 1.05f)

                steerSmoothlyToward(dt, desiredX, desiredY, player.vx, maxLeadSpeed = 4.2f)

                // Natural alternating wing-flap and gliding soar
                val isFlapping = (sin(soarClock * 0.95f) > -0.25f) || vy > 0.55f
                val flapSpeed = if (isFlapping) 8.4f else 1.4f
                wingPhase += dt * flapSpeed
                wingOpenAmount = approach(wingOpenAmount, 1.0f, dt * 3.5f)
                headTurnAmount = approach(headTurnAmount, sin(soarClock * 1.1f) * 0.25f, dt * 3f)
                facingRight = true

                if (stateTimer >= stateDuration) {
                    val roll = rng.nextFloat()
                    when {
                        roll < 0.42f -> transitionTo(EagleState.FLYING_AWAY, player, allowCall = true)
                        roll < 0.78f && calmForPerch -> transitionTo(EagleState.LANDING, player, allowCall = false)
                        else -> {
                            // Refresh alongside cruising altitude & offset
                            stateTimer = 0f
                            stateDuration = 6.5f + rng.nextFloat() * 4.5f
                            targetOffsetX = -1.8f + rng.nextFloat() * 4.4f
                            targetOffsetY = 2.1f + rng.nextFloat() * 1.7f
                        }
                    }
                }
            }

            EagleState.FLYING_AWAY -> {
                // Soar gracefully ahead and higher into the sky across the landscape
                val desiredX = cameraRight + 3.2f
                val desiredY = (cameraTop - 0.8f).coerceAtLeast(player.y + 4.4f)
                steerSmoothlyToward(dt, desiredX, desiredY, player.vx + 2.8f, maxLeadSpeed = 5.4f)
                wingPhase += dt * 6.8f
                wingOpenAmount = approach(wingOpenAmount, 1.0f, dt * 3.5f)
                facingRight = true
                // Fade softly only if well outside the right viewport edge
                if (x > cameraRight + 1.8f) {
                    opacity = approach(opacity, 0.0f, dt * 1.6f)
                }

                if (stateTimer >= stateDuration) {
                    // Position gracefully off-screen ahead/above so returning sweep feels cinematic
                    x = cameraRight + 2.2f
                    y = (cameraTop - 0.9f).coerceAtLeast(player.y + 4.0f)
                    opacity = 0.05f
                    transitionTo(EagleState.RETURNING, player, allowCall = true)
                }
            }

            EagleState.RETURNING -> {
                // Sweep gracefully back from the upper horizon toward the traveler
                opacity = approach(opacity, 1.0f, dt * 2.2f)
                val targetX = player.x + 1.2f
                val targetY = player.y + 2.3f
                steerSmoothlyToward(dt, targetX, targetY, player.vx, maxLeadSpeed = 5.6f)
                wingPhase += dt * 7.8f
                wingOpenAmount = approach(wingOpenAmount, 1.0f, dt * 4f)
                facingRight = (vx >= player.vx - 2.6f)

                val dx = targetX - x
                val dy = targetY - y
                val dist = sqrt(dx * dx + dy * dy)
                if (dist < 1.35f || stateTimer >= stateDuration) {
                    if (calmForPerch && rng.nextFloat() < 0.65f) {
                        transitionTo(EagleState.LANDING, player, allowCall = false)
                    } else {
                        transitionTo(EagleState.FLYING_ALONGSIDE, player, allowCall = false)
                    }
                }
            }

            EagleState.LANDING -> {
                // Abort landing gracefully if player jumps/flips mid-approach
                if (!calmForPerch) {
                    transitionTo(EagleState.FLYING_ALONGSIDE, player, allowCall = false)
                    return
                }
                opacity = 1f
                facingRight = true
                // Aim slightly above shoulder then flare smoothly onto perch
                val dx = shoulderX - x
                val dy = shoulderY - y
                val dist = sqrt(dx * dx + dy * dy)
                val blend = (dt * 6.5f).coerceIn(0f, 1f)
                x += (shoulderX - x) * blend + player.vx * dt * 0.45f
                y += (shoulderY - y) * blend
                vx = player.vx
                vy = (shoulderY - y) * 3.0f
                // Flared braking wings during final descent
                wingPhase += dt * 11.5f
                wingOpenAmount = approach(wingOpenAmount, (dist * 0.65f).coerceIn(0.18f, 0.95f), dt * 4.5f)
                bodyPitchDeg = approach(bodyPitchDeg, 22f * dist.coerceIn(0f, 1f), dt * 6f)

                if (dist < 0.24f || stateTimer >= stateDuration) {
                    x = shoulderX
                    y = shoulderY
                    transitionTo(EagleState.PERCHED_IDLE, player, allowCall = false)
                }
            }
        }

        // Prevent eagle from ever getting lost far behind the left camera edge during fast surges
        if (state != EagleState.FLYING_AWAY && x < cameraLeft - 3.5f) {
            x = cameraLeft - 2.5f
            vx = player.vx + 3.5f
        }
    }

    private fun followShoulder(
        dt: Float,
        shoulderX: Float,
        shoulderY: Float,
        player: PlayerEntity,
        windStrength: Float
    ) {
        opacity = 1f
        facingRight = true
        val bob = sin(soarClock * 2.8f) * 0.015f
        val snap = (dt * 24f).coerceIn(0.25f, 1f)
        x += (shoulderX - x) * snap
        y += ((shoulderY + bob) - y) * snap
        vx = player.vx
        vy = player.vy
        val targetPitch = (player.rotationDeg * 0.35f - windStrength * 4f).coerceIn(-16f, 16f)
        bodyPitchDeg = approach(bodyPitchDeg, targetPitch, dt * 8f)
    }

    private fun steerSmoothlyToward(
        dt: Float,
        targetX: Float,
        targetY: Float,
        referenceVx: Float,
        maxLeadSpeed: Float
    ) {
        val dx = targetX - x
        val dy = targetY - y
        val desiredVx = referenceVx + (dx * 1.45f).coerceIn(-maxLeadSpeed, maxLeadSpeed)
        val desiredVy = (dy * 1.85f).coerceIn(-3.6f, 3.8f)
        val blend = (dt * 3.4f).coerceIn(0f, 1f)
        vx += (desiredVx - vx) * blend
        vy += (desiredVy - vy) * blend
        x += vx * dt
        y += vy * dt
        val pitchTarget = (vy * 6.5f).coerceIn(-22f, 24f)
        bodyPitchDeg = approach(bodyPitchDeg, pitchTarget, dt * 6f)
    }

    private fun transitionTo(next: EagleState, player: PlayerEntity, allowCall: Boolean) {
        state = next
        stateTimer = 0f
        when (next) {
            EagleState.PERCHED_IDLE -> {
                stateDuration = 4.2f + rng.nextFloat() * 4.0f
                wingOpenAmount = 0.04f
            }
            EagleState.PERCHED_LOOK_AROUND -> {
                stateDuration = 2.6f + rng.nextFloat() * 2.2f
            }
            EagleState.TAKEOFF -> {
                stateDuration = 0.85f
                vx = player.vx + 1.0f
                vy = 3.6f
                if (allowCall) tryTriggerEagleCall(probability = 0.45f)
            }
            EagleState.FLYING_ALONGSIDE -> {
                stateDuration = 7.5f + rng.nextFloat() * 5.5f
                targetOffsetX = -1.6f + rng.nextFloat() * 4.2f
                targetOffsetY = 2.1f + rng.nextFloat() * 1.6f
            }
            EagleState.FLYING_AWAY -> {
                stateDuration = 5.5f + rng.nextFloat() * 4.5f
                if (allowCall) tryTriggerEagleCall(probability = 0.55f)
            }
            EagleState.RETURNING -> {
                stateDuration = 4.5f
                if (allowCall) tryTriggerEagleCall(probability = 0.65f)
            }
            EagleState.LANDING -> {
                stateDuration = 2.4f
            }
        }
    }

    private fun tryTriggerEagleCall(probability: Float) {
        if (callCooldown <= 0f && rng.nextFloat() < probability) {
            eagleCallRequested = true
            callCooldown = 18f + rng.nextFloat() * 18f
        }
    }

    private fun approach(current: Float, target: Float, maxDelta: Float): Float {
        val diff = target - current
        return when {
            diff > maxDelta -> current + maxDelta
            diff < -maxDelta -> current - maxDelta
            else -> target
        }
    }
}
