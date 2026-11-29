package com.android.nafijrahaman.tepantor.game.entities

import com.android.nafijrahaman.tepantor.game.GameConfig
import com.android.nafijrahaman.tepantor.game.PlayerAnimState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class ObstacleKind {
    DESERT_ROCK,
    RUIN_PILLAR,
    CRYSTAL_SPIKE,
    HOVER_DRONE,
    ENERGY_BARRIER
}

enum class CollectibleKind {
    ENERGY_FRAGMENT,
    MAGICAL_CRYSTAL,
    ANCIENT_ARTIFACT,
    ENERGY_CELL
}

enum class LandmarkKind {
    SANDSTONE_ARCH,
    RUINED_OBELISK,
    GLOWING_TREE,
    FLOATING_CRYSTAL_SPIRE,
    NEON_PYLON,
    CONVERGENCE_RING
}

class PlayerEntity {
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 4.3f
    var vy: Float = 0f

    var rotationDeg: Float = 0f
    var slopeAngleDeg: Float = 0f
    var flipAccumulatedDeg: Float = 0f
    var flipsThisAirborne: Int = 0
    var activeFlipDirection: Int = 0 // +1 backflip, -1 frontflip

    var onGround: Boolean = true
    var airborneTime: Float = 0f
    var jumpHoldTime: Float = 0f
    var coyoteTimer: Float = 0f
    var jumpBufferTimer: Float = 0f
    var landingSquashTimer: Float = 0f
    var recoveryTimer: Float = 0f
    var standingOnElevatedSurface: Boolean = false

    var energy: Float = 35f
    var boostTimer: Float = 0f
    var isGliding: Boolean = false
    var glideAccumulatedSeconds: Float = 0f

    var animState: PlayerAnimState = PlayerAnimState.RUNNING
    var animClock: Float = 0f
    // Genuine distance-driven stride phase so foot motion matches actual ground movement
    var strideDistance: Float = 0f

    // Pre-allocated smooth-blended skeleton pose array (26 floats = 13 2D joints, zero allocation)
    // Order: hip(0,1), shoulder(2,3), head(4,5), bKnee(6,7), bFoot(8,9),
    // fKnee(10,11), fFoot(12,13), bElbow(14,15), bHand(16,17), fElbow(18,19), fHand(20,21),
    // cloakTip(22,23), boardAlpha(24), poseInitialized(25)
    val blendedPose = FloatArray(26)

    // Pre-allocated scarf trail physics nodes (zero per-frame allocations)
    val scarfX = FloatArray(GameConfig.SCARF_NODE_COUNT)
    val scarfY = FloatArray(GameConfig.SCARF_NODE_COUNT)

    // Cached world-space shoulder perch anchor updated every physics step for the Eagle Companion
    var shoulderWorldX: Float = 0f
    var shoulderWorldY: Float = 1.0f

    fun reset(startX: Float, groundY: Float, startSpeed: Float) {
        x = startX
        y = groundY
        vx = startSpeed
        vy = 0f
        rotationDeg = 0f
        slopeAngleDeg = 0f
        flipAccumulatedDeg = 0f
        flipsThisAirborne = 0
        activeFlipDirection = 0
        onGround = true
        airborneTime = 0f
        jumpHoldTime = 0f
        coyoteTimer = 0f
        jumpBufferTimer = 0f
        landingSquashTimer = 0f
        recoveryTimer = 0f
        standingOnElevatedSurface = false
        energy = 35f
        boostTimer = 0f
        isGliding = false
        glideAccumulatedSeconds = 0f
        animState = PlayerAnimState.RUNNING
        animClock = 0f
        strideDistance = 0f
        blendedPose[25] = 0f // mark pose uninitialized for immediate snap on first frame
        updateShoulderAnchor()
        for (i in 0 until GameConfig.SCARF_NODE_COUNT) {
            scarfX[i] = startX - i * 0.14f
            scarfY[i] = groundY + GameConfig.PLAYER_HEIGHT * 0.72f
        }
    }

    fun updateShoulderAnchor() {
        val rad = Math.toRadians(rotationDeg.toDouble()).toFloat()
        val cosA = cos(rad)
        val sinA = sin(rad)
        // Rear shoulder perch offset so the eagle sits naturally without blocking head silhouette
        val lx = if (blendedPose[25] > 0.5f) blendedPose[2] - 0.12f else -0.04f
        val ly = if (blendedPose[25] > 0.5f) blendedPose[3] + 0.08f else 0.98f
        shoulderWorldX = x + lx * cosA - ly * sinA
        shoulderWorldY = y + lx * sinA + ly * cosA
    }

    fun updateScarf(dt: Float, windX: Float) {
        val rad = Math.toRadians(rotationDeg.toDouble()).toFloat()
        val cosA = cos(rad)
        val sinA = sin(rad)
        val sxLocal = if (blendedPose[25] > 0.5f) blendedPose[2] - 0.06f else -0.02f
        val syLocal = if (blendedPose[25] > 0.5f) blendedPose[3] + 0.04f else GameConfig.PLAYER_HEIGHT * 0.74f
        val anchorX = x + sxLocal * cosA - syLocal * sinA
        val anchorY = y + sxLocal * sinA + syLocal * cosA
        scarfX[0] = anchorX
        scarfY[0] = anchorY
        val segLen = 0.15f
        val flutterFreq = 7.8f + vx * 0.35f
        for (i in 1 until GameConfig.SCARF_NODE_COUNT) {
            val targetX = scarfX[i - 1] - segLen - windX * 0.011f
            val wave = sin(animClock * flutterFreq - i * 0.72f) * (0.040f + i * 0.0075f)
            val targetY = scarfY[i - 1] + wave - vy * 0.007f
            val blend = (dt * 24f).coerceIn(0.14f, 0.85f)
            scarfX[i] += (targetX - scarfX[i]) * blend
            scarfY[i] += (targetY - scarfY[i]) * blend
        }
    }
}

/**
 * Traversable natural rock formation (smooth approach slope -> flat or gently crowned top -> smooth descent slope).
 * Integrated directly into TerrainSystem's continuous surface heightfield so the character climbs,
 * runs across the top, and descends naturally without ever getting stuck.
 */
class RockFormation {
    var active: Boolean = false
    var startX: Float = 0f
    var plateauStartX: Float = 0f
    var plateauEndX: Float = 0f
    var endX: Float = 0f
    var height: Float = 0.85f

    fun spawn(
        startX: Float,
        rampUpWidth: Float,
        plateauWidth: Float,
        rampDownWidth: Float,
        height: Float
    ) {
        this.active = true
        this.startX = startX
        this.plateauStartX = startX + rampUpWidth.coerceAtLeast(0.6f)
        this.plateauEndX = this.plateauStartX + plateauWidth.coerceAtLeast(0.4f)
        this.endX = this.plateauEndX + rampDownWidth.coerceAtLeast(0.6f)
        this.height = height.coerceAtLeast(0.25f)
    }

    /**
     * Smooth C1-continuous elevation offset added on top of base terrain at world x.
     * Zero at startX and endX, full height across [plateauStartX, plateauEndX],
     * with raised-cosine smoothstep transitions so slopes never snag or stall horizontal motion.
     */
    fun elevationAt(x: Float): Float {
        if (!active || x <= startX || x >= endX) return 0f
        return when {
            x < plateauStartX -> {
                val u = ((x - startX) / (plateauStartX - startX)).coerceIn(0f, 1f)
                height * (0.5f - 0.5f * cos(u * PI).toFloat())
            }
            x <= plateauEndX -> height
            else -> {
                val u = ((x - plateauEndX) / (endX - plateauEndX)).coerceIn(0f, 1f)
                height * (0.5f + 0.5f * cos(u * PI).toFloat())
            }
        }
    }
}

class ObstacleEntity {
    var active: Boolean = false
    var kind: ObstacleKind = ObstacleKind.DESERT_ROCK
    var x: Float = 0f
    var y: Float = 0f
    var baseY: Float = 0f
    var width: Float = 0.8f
    var height: Float = 0.9f
    var bobAmplitude: Float = 0f
    var bobSpeed: Float = 0f
    var phase: Float = 0f
    var breakableByBoost: Boolean = true
    var traversableTop: Boolean = true
    var smashed: Boolean = false

    fun topY(): Float = y + height

    fun spawn(
        kind: ObstacleKind,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        bobAmplitude: Float = 0f,
        bobSpeed: Float = 0f,
        breakable: Boolean = true
    ) {
        this.active = true
        this.kind = kind
        this.x = x
        this.y = y
        this.baseY = y
        this.width = width
        this.height = height
        this.bobAmplitude = bobAmplitude
        this.bobSpeed = bobSpeed
        this.phase = (x * 0.7f) % 6.283f
        this.breakableByBoost = breakable
        this.traversableTop = (kind == ObstacleKind.DESERT_ROCK || kind == ObstacleKind.RUIN_PILLAR)
        this.smashed = false
    }
}

class CollectibleEntity {
    var active: Boolean = false
    var collected: Boolean = false
    var kind: CollectibleKind = CollectibleKind.ENERGY_FRAGMENT
    var x: Float = 0f
    var y: Float = 0f
    var baseY: Float = 0f
    var radius: Float = 0.34f
    var phase: Float = 0f
    var magnetized: Boolean = false

    fun spawn(kind: CollectibleKind, x: Float, y: Float) {
        this.active = true
        this.collected = false
        this.kind = kind
        this.x = x
        this.y = y
        this.baseY = y
        this.radius = if (kind == CollectibleKind.ANCIENT_ARTIFACT) 0.46f else 0.32f
        this.phase = (x * 1.15f) % 6.283f
        this.magnetized = false
    }
}

class LandmarkEntity {
    var active: Boolean = false
    var kind: LandmarkKind = LandmarkKind.SANDSTONE_ARCH
    var x: Float = 0f
    var y: Float = 0f
    var width: Float = 2.8f
    var height: Float = 3.2f
    var scale: Float = 1f

    fun spawn(kind: LandmarkKind, x: Float, y: Float, width: Float, height: Float) {
        this.active = true
        this.kind = kind
        this.x = x
        this.y = y
        this.width = width
        this.height = height
        this.scale = 1f
    }
}

class TerrainGap {
    var active: Boolean = false
    var startX: Float = 0f
    var endX: Float = 0f

    fun spawn(startX: Float, endX: Float) {
        this.active = true
        this.startX = startX
        this.endX = endX
    }

    fun contains(x: Float): Boolean = active && x > startX && x < endX
}

class ElevatedPlatform {
    var active: Boolean = false
    var startX: Float = 0f
    var endX: Float = 0f
    var y: Float = 0f
    var thickness: Float = 0.32f

    fun spawn(startX: Float, endX: Float, y: Float) {
        this.active = true
        this.startX = startX
        this.endX = endX
        this.y = y
    }
}
