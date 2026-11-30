package com.android.nafijrahaman.tepantor.game

/**
 * Centralized movement & pacing configuration for TEPANTORER MATH.
 * Tuned together (speed, gravity, jump arc, acceleration, obstacle spacing)
 * for a noticeably slower, calmer, graceful exploration pace.
 */
data class MovementTuning(
    val defaultBaseSpeed: Float = 4.3f,
    val defaultMaxSpeed: Float = 7.4f,
    val groundAcceleration: Float = 0.95f,
    val uphillDeceleration: Float = 0.72f,
    val downhillAcceleration: Float = 1.45f,
    val jumpImpulse: Float = 9.4f,
    val gravity: Float = -17.8f,
    val holdJumpGravityScale: Float = 0.62f,
    val maxJumpHoldTime: Float = 0.26f,
    val airControlAccel: Float = 1.05f,
    val glideMaxFallSpeed: Float = -1.75f,
    val glideHorizontalBonus: Float = 0.85f,
    val safeLandingToleranceDeg: Float = 74f,
    val perfectLandingToleranceDeg: Float = 26f,
    val difficultyRampDistanceMeters: Float = 2600f,
    val slideSlopeThresholdDeg: Float = -8.0f
)

/**
 * Global simulation constants & fixed pool sizes.
 * Coordinate system: 1.0 world unit ≈ 1 meter. Y increases upward.
 */
object GameConfig {
    const val FIXED_DT = 1f / 60f
    const val MAX_FRAME_DT = 0.05f

    const val VIRTUAL_HEIGHT = 10.8f

    val movement = MovementTuning()

    // Player dimensions & forgiving hitbox
    const val PLAYER_WIDTH = 0.70f
    const val PLAYER_HEIGHT = 1.32f
    const val PLAYER_SLIDE_HEIGHT = 0.66f
    const val MANUAL_SLIDE_DURATION = 0.78f
    const val PLAYER_HITBOX_INSET_X = 0.16f
    const val PLAYER_HITBOX_INSET_Y = 0.12f

    // Smooth rock-wall / obstacle step-up & top-landing tolerances
    const val TRAVERSABLE_STEP_UP_HEIGHT = 0.62f
    const val OBSTACLE_TOP_LAND_TOLERANCE = 0.36f
    const val RECOVERY_DURATION_SECONDS = 0.38f

    // Backwards-compatible aliases referencing centralized MovementTuning
    val GRAVITY: Float get() = movement.gravity
    val JUMP_VELOCITY: Float get() = movement.jumpImpulse
    val HOLD_JUMP_GRAVITY_SCALE: Float get() = movement.holdJumpGravityScale
    val MAX_JUMP_HOLD_TIME: Float get() = movement.maxJumpHoldTime
    val DOWNHILL_ACCEL: Float get() = movement.downhillAcceleration
    val UPHILL_DRAG: Float get() = movement.uphillDeceleration
    val SAFE_LANDING_ANGLE_TOLERANCE_DEG: Float get() = movement.safeLandingToleranceDeg
    val PERFECT_LANDING_ANGLE_TOLERANCE_DEG: Float get() = movement.perfectLandingToleranceDeg
    val GLIDE_MAX_FALL_SPEED: Float get() = movement.glideMaxFallSpeed
    val GLIDE_HORIZONTAL_BONUS: Float get() = movement.glideHorizontalBonus

    // Forgiving jump windows
    const val COYOTE_TIME = 0.16f
    const val JUMP_BUFFER_TIME = 0.18f

    // Tricks (Frontflip / Backflip)
    const val FLIP_ANGULAR_SPEED_DEG = 340f
    const val FLIP_COMPLETION_THRESHOLD_DEG = 290f
    const val BASE_FLIP_SCORE = 150
    const val PERFECT_LANDING_BONUS = 75
    const val COMBO_DECAY_SECONDS = 7.0f

    // Special Abilities
    const val GLIDE_MIN_ALTITUDE = 0.48f
    const val MAX_ENERGY = 100f
    const val BOOST_ENERGY_COST = 40f
    const val BOOST_DURATION = 2.6f
    const val BOOST_SPEED_BONUS = 3.0f
    const val FRAGMENT_ENERGY_GAIN = 14f
    const val ARTIFACT_ENERGY_GAIN = 35f
    const val FLIP_ENERGY_GAIN = 18f

    const val MAGNET_RADIUS = 5.4f
    const val MAGNET_PULL_SPEED = 14.5f

    const val CHASM_DEATH_OFFSET = -5.4f
    const val CHASM_LIP_CLEARANCE = 0.34f
    const val GROUND_TOP_LAND_TOLERANCE = 0.44f

    // World unlock single-run distance thresholds (meters)
    const val WORLD_2_UNLOCK_METERS = 600
    const val WORLD_3_UNLOCK_METERS = 1500
    const val WORLD_4_UNLOCK_METERS = 2500

    // Pre-allocated pooling limits (zero unbounded growth)
    const val MAX_PARTICLES = 240
    const val MAX_OBSTACLES = 32
    const val MAX_COLLECTIBLES = 64
    const val MAX_LANDMARKS = 28
    const val MAX_PLATFORMS = 14
    const val MAX_ROCK_FORMATIONS = 16
    const val MAX_GAPS = 10
    const val MAX_BIRDS = 18
    const val MAX_FOXES = 2
    const val MAX_OWLS = 3
    const val MAX_DEER = 2
    const val MAX_RABBITS = 3
    const val MAX_BUTTERFLIES = 8
    const val MAX_FIREFLIES = 16
    const val MAX_WOLVES = 2
    const val MAX_DECORATIVE_SNAKES = 3
    const val MAX_SCENERY_STRUCTURES = 18
    const val MAX_SCENERY_FLORA = 36
    const val MAX_BACKGROUND_ROCKETS = 3
    const val MAX_GAMEPLAY_ROCKETS = 2
    const val SCARF_NODE_COUNT = 10
}
