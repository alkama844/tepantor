package com.android.nafijrahaman.tepantor.game.entities

import com.android.nafijrahaman.tepantor.game.GameConfig
import com.android.nafijrahaman.tepantor.game.PlayerAnimState
import com.android.nafijrahaman.tepantor.game.powers.MagicalPowerType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class ObstacleCategory {
    JUMPABLE,
    SLIDE_UNDER,
    AVOID,
    DYNAMIC,
    TERRAIN_HAZARD
}

enum class ObstacleKind(val category: ObstacleCategory) {
    // Original core kinds preserved for full compatibility
    DESERT_ROCK(ObstacleCategory.JUMPABLE),
    RUIN_PILLAR(ObstacleCategory.JUMPABLE),
    CRYSTAL_SPIKE(ObstacleCategory.AVOID),
    HOVER_DRONE(ObstacleCategory.AVOID),
    ENERGY_BARRIER(ObstacleCategory.AVOID),

    // Golden Dunes expanded biome obstacles
    LARGE_BOULDER(ObstacleCategory.JUMPABLE),
    FALLEN_BRANCH(ObstacleCategory.JUMPABLE),
    THORN_BUSH(ObstacleCategory.AVOID),
    SAND_PIT(ObstacleCategory.TERRAIN_HAZARD),
    SANDSTONE_STRUCTURE(ObstacleCategory.JUMPABLE),

    // Emerald Forest expanded biome obstacles
    TREE_TRUNK(ObstacleCategory.JUMPABLE),
    FALLEN_TREE(ObstacleCategory.JUMPABLE),
    EXPOSED_ROOTS(ObstacleCategory.JUMPABLE),
    HANGING_VINE(ObstacleCategory.SLIDE_UNDER),
    THORNY_PLANT(ObstacleCategory.AVOID),
    GIANT_MUSHROOM(ObstacleCategory.JUMPABLE),
    LOW_BRANCH(ObstacleCategory.SLIDE_UNDER),

    // Frozen Peaks expanded biome obstacles
    ICE_FORMATION(ObstacleCategory.AVOID),
    SNOW_BOULDER(ObstacleCategory.JUMPABLE),
    FROZEN_BRANCH(ObstacleCategory.SLIDE_UNDER),
    FALLING_ICICLE(ObstacleCategory.DYNAMIC),
    SLIPPERY_ICE_PATCH(ObstacleCategory.TERRAIN_HAZARD),

    // Forgotten Kingdom expanded biome obstacles
    COLLAPSED_WALL(ObstacleCategory.JUMPABLE),
    LOW_STONE_ARCH(ObstacleCategory.SLIDE_UNDER),
    MAGICAL_HAZARD(ObstacleCategory.AVOID),
    FALLING_STONE(ObstacleCategory.DYNAMIC),
    ROLLING_STONE(ObstacleCategory.DYNAMIC),

    // Rare clearly telegraphed coiled hazard snake (Golden Dunes & Emerald Forest)
    HAZARD_SNAKE(ObstacleCategory.AVOID)
}

enum class CollectibleKind {
    ENERGY_FRAGMENT,
    MAGICAL_CRYSTAL,
    ANCIENT_ARTIFACT,
    ENERGY_CELL,
    MAGICAL_POWER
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
    var slideTimer: Float = 0f
    var standingOnElevatedSurface: Boolean = false
    var fallingInChasm: Boolean = false
    var terrainSpeedMultiplier: Float = 1f
    var onSlipperyIce: Boolean = false

    var energy: Float = 35f
    var boostTimer: Float = 0f
    var isGliding: Boolean = false
    var glideAccumulatedSeconds: Float = 0f

    var animState: PlayerAnimState = PlayerAnimState.RUNNING
    var animClock: Float = 0f
    // Genuine distance-driven stride phase so foot motion matches actual ground movement
    var strideDistance: Float = 0f

    // Pre-allocated smooth-blended skeleton pose array (26 floats = 13 2D joints, zero allocation)
    val blendedPose = FloatArray(26)

    // Pre-allocated scarf trail physics nodes (zero per-frame allocations)
    val scarfX = FloatArray(GameConfig.SCARF_NODE_COUNT)
    val scarfY = FloatArray(GameConfig.SCARF_NODE_COUNT)

    // Cached world-space shoulder perch anchor updated every physics step for the Eagle Companion
    var shoulderWorldX: Float = 0f
    var shoulderWorldY: Float = 1.0f

    fun isCrouchingOrSliding(): Boolean =
        slideTimer > 0f || animState == PlayerAnimState.SLIDING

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
        slideTimer = 0f
        standingOnElevatedSurface = false
        fallingInChasm = false
        terrainSpeedMultiplier = 1f
        onSlipperyIce = false
        energy = 35f
        boostTimer = 0f
        isGliding = false
        glideAccumulatedSeconds = 0f
        animState = PlayerAnimState.RUNNING
        animClock = 0f
        strideDistance = 0f
        blendedPose[25] = 0f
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

    // Dynamic obstacle motion state (falling icicles, falling stones, rolling boulders)
    var vx: Float = 0f
    var vy: Float = 0f
    var triggered: Boolean = false
    var triggerDistance: Float = 0f
    var groundY: Float = 0f

    fun topY(): Float = y + height

    fun spawn(
        kind: ObstacleKind,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        bobAmplitude: Float = 0f,
        bobSpeed: Float = 0f,
        breakable: Boolean = true,
        vx: Float = 0f,
        vy: Float = 0f,
        triggerDistance: Float = 0f,
        groundY: Float = y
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
        this.breakableByBoost = breakable && kind.category != ObstacleCategory.TERRAIN_HAZARD
        this.traversableTop = when (kind) {
            ObstacleKind.DESERT_ROCK,
            ObstacleKind.RUIN_PILLAR,
            ObstacleKind.LARGE_BOULDER,
            ObstacleKind.SANDSTONE_STRUCTURE,
            ObstacleKind.TREE_TRUNK,
            ObstacleKind.FALLEN_TREE,
            ObstacleKind.GIANT_MUSHROOM,
            ObstacleKind.SNOW_BOULDER,
            ObstacleKind.COLLAPSED_WALL -> true
            else -> false
        }
        this.smashed = false
        this.vx = vx
        this.vy = vy
        this.triggered = triggerDistance <= 0f
        this.triggerDistance = triggerDistance
        this.groundY = groundY
    }
}

class CollectibleEntity {
    var active: Boolean = false
    var collected: Boolean = false
    var kind: CollectibleKind = CollectibleKind.ENERGY_FRAGMENT
    var powerType: MagicalPowerType? = null
    var x: Float = 0f
    var y: Float = 0f
    var baseY: Float = 0f
    var radius: Float = 0.34f
    var phase: Float = 0f
    var magnetized: Boolean = false

    fun spawn(kind: CollectibleKind, x: Float, y: Float, powerType: MagicalPowerType? = null) {
        this.active = true
        this.collected = false
        this.kind = kind
        this.powerType = powerType
        this.x = x
        this.y = y
        this.baseY = y
        this.radius = when (kind) {
            CollectibleKind.ANCIENT_ARTIFACT -> 0.46f
            CollectibleKind.MAGICAL_POWER -> 0.48f
            else -> 0.32f
        }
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
