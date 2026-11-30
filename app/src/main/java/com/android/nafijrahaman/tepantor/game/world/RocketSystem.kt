package com.android.nafijrahaman.tepantor.game.world

import com.android.nafijrahaman.tepantor.data.models.GraphicsQuality
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.GameConfig
import com.android.nafijrahaman.tepantor.game.collision.CollisionSystem
import com.android.nafijrahaman.tepantor.game.entities.ObstacleEntity
import com.android.nafijrahaman.tepantor.game.entities.PlayerEntity
import com.android.nafijrahaman.tepantor.game.powers.MagicalPowerConfig
import com.android.nafijrahaman.tepantor.game.powers.MagicalPowerManager
import com.android.nafijrahaman.tepantor.game.powers.ThunderWaveEntity
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Decorative distant mystical folklore firework launch rising from a background settlement.
 * STRICTLY VISUAL: never collides with player, never alters gameplay state, never causes damage.
 */
class BackgroundRocketEntity {
    var active: Boolean = false
    var worldId: WorldId = WorldId.GOLDEN_DUNES
    var screenNormX: Float = 0.5f // screen-normalized [0..aspect] anchored gently with parallax
    var worldAnchorX: Float = 0f
    var yNorm: Float = 0.22f
    var vyNorm: Float = 0.24f
    var vxNorm: Float = 0.02f
    var age: Float = 0f
    var burstTime: Float = 1.65f
    var burstDuration: Float = 0.85f
    var bursted: Boolean = false
    var hueIndex: Int = 0 // 0=crimson-gold, 1=amber-saffron, 2=mystic-cyan, 3=festival-violet
    var scale: Float = 1f
}

enum class GameplayRocketPhase {
    INACTIVE,
    WARNING,
    FLYING,
    EXPLODED
}

/**
 * Deterministic interactive mystical folklore firework rocket hazard.
 * Strictly separate from [BackgroundRocketEntity].
 *
 * Guarantees:
 * - Guaranteed reaction time derived from actual relative velocity (playerVx + rocketApproachSpeed)
 *   even at GLOBAL_MAX_SPEED (10.8 m/s).
 * - Swept collision against player hitbox preventing max-speed tunneling.
 * - Single-hit idempotency via [consumed] flag (never deals duplicate damage or double explosions).
 * - Identical warning timing, trajectory, visibility, and hitboxes across LOW/MEDIUM/HIGH/AUTO.
 */
class GameplayRocketEntity {
    var phase: GameplayRocketPhase = GameplayRocketPhase.INACTIVE
    var worldId: WorldId = WorldId.GOLDEN_DUNES
    var x: Float = 0f
    var y: Float = 0f
    var prevX: Float = 0f
    var prevY: Float = 0f
    var vx: Float = -5.5f
    var vy: Float = 0f
    var warningTimer: Float = 0f
    var totalWarningDuration: Float = 0.85f
    var targetAltitudeOffset: Float = 0.72f // height above ground: low lane (jumpable) or mid lane (slide-under)
    var radius: Float = 0.36f
    var halfLength: Float = 0.58f
    var animClock: Float = 0f
    var consumed: Boolean = false // guarantees at most one collision/explosion per rocket event
    var explodeTimer: Float = 0f
    var plannedReactionSeconds: Float = 0f

    val isActive: Boolean
        get() = phase != GameplayRocketPhase.INACTIVE
}

enum class RocketHitOutcome {
    NONE,
    HIT_PLAYER,
    DESTROYED_BY_THUNDER
}

/**
 * Coordinates both strictly separated rocket systems:
 * 1. [backgroundRockets] — rare distant mystical folklore firework launches (zero collision).
 * 2. [gameplayRockets] — rare fair interactive firework rocket hazards with exact
 *    relative-velocity warning timing, swept max-speed collision, and superpower interactions.
 */
class RocketSystem(
    private var rng: Random = Random(8831L)
) {
    val backgroundRockets = Array(GameConfig.MAX_BACKGROUND_ROCKETS) { BackgroundRocketEntity() }
    val gameplayRockets = Array(GameConfig.MAX_GAMEPLAY_ROCKETS) { GameplayRocketEntity() }

    private var backgroundCooldown: Float = 16f
    private var gameplayCooldown: Float = 19f

    var warningCueRequested: Boolean = false
        private set
    var launchCueRequested: Boolean = false
        private set
    var explodeCueRequested: Boolean = false
        private set

    fun consumeWarningCue(): Boolean {
        val v = warningCueRequested
        warningCueRequested = false
        return v
    }

    fun consumeLaunchCue(): Boolean {
        val v = launchCueRequested
        launchCueRequested = false
        return v
    }

    fun consumeExplodeCue(): Boolean {
        val v = explodeCueRequested
        explodeCueRequested = false
        return v
    }

    fun setRandomForTesting(random: Random) {
        rng = random
    }

    fun reset(seed: Long = 8831L) {
        rng = Random(seed)
        for (b in backgroundRockets) b.active = false
        for (g in gameplayRockets) {
            g.phase = GameplayRocketPhase.INACTIVE
            g.consumed = false
        }
        backgroundCooldown = 14f + rng.nextFloat() * 12f
        gameplayCooldown = 20f + rng.nextFloat() * 10f
        warningCueRequested = false
        launchCueRequested = false
        explodeCueRequested = false
    }

    /**
     * Advances rare decorative background fireworks. Never mutates player or gameplay state.
     */
    fun updateBackgroundRockets(
        dt: Float,
        worldId: WorldId,
        cameraLeft: Float,
        cameraRight: Float,
        env: EnvironmentSystem,
        scenery: LivingScenerySystem,
        quality: GraphicsQuality
    ) {
        // Reduce rare decorative launch frequency slightly on LOW graphics tier only
        val qualityIntervalMult = when (quality) {
            GraphicsQuality.LOW -> 1.65f
            GraphicsQuality.MEDIUM -> 1.18f
            else -> 1.0f
        }
        if (env.stormIntensity < 0.72f) {
            backgroundCooldown -= dt
            if (backgroundCooldown <= 0f) {
                val nightBonus = if (env.starOpacity > 0.35f) 0.78f else 1.15f
                backgroundCooldown = (18f + rng.nextFloat() * 18f) * qualityIntervalMult * nightBonus
                spawnBackgroundRocket(worldId, cameraLeft, cameraRight, scenery)
            }
        }

        for (i in backgroundRockets.indices) {
            val r = backgroundRockets[i]
            if (!r.active) continue
            r.age += dt
            if (!r.bursted) {
                r.yNorm += r.vyNorm * dt
                r.vyNorm = (r.vyNorm - 0.055f * dt).coerceAtLeast(0.06f)
                r.screenNormX += r.vxNorm * dt
                if (r.age >= r.burstTime) {
                    r.bursted = true
                    r.age = 0f
                }
            } else {
                if (r.age >= r.burstDuration) {
                    r.active = false
                }
            }
        }
    }

    fun spawnBackgroundRocketForTest(worldId: WorldId, screenNormX: Float = 0.9f): BackgroundRocketEntity? {
        val slot = backgroundRockets.firstOrNull { !it.active } ?: return null
        slot.active = true
        slot.worldId = worldId
        slot.screenNormX = screenNormX
        slot.worldAnchorX = 0f
        slot.yNorm = 0.24f
        slot.vyNorm = 0.24f
        slot.vxNorm = 0.015f
        slot.age = 0f
        slot.burstTime = 1.5f
        slot.burstDuration = 0.8f
        slot.bursted = false
        slot.hueIndex = 0
        slot.scale = 0.95f
        return slot
    }

    private fun spawnBackgroundRocket(
        worldId: WorldId,
        cameraLeft: Float,
        cameraRight: Float,
        scenery: LivingScenerySystem
    ) {
        val slot = backgroundRockets.firstOrNull { !it.active } ?: return
        val site = scenery.findBackgroundLaunchSite(cameraLeft, cameraRight)
        val viewSpan = (cameraRight - cameraLeft).coerceAtLeast(12f)
        val normX = if (site != null) {
            ((site.worldX - cameraLeft) / viewSpan).coerceIn(0.28f, 0.88f) * (16f / 9f)
        } else {
            (0.45f + rng.nextFloat() * 0.42f) * (16f / 9f)
        }
        slot.active = true
        slot.worldId = worldId
        slot.worldAnchorX = site?.worldX ?: (cameraLeft + viewSpan * 0.65f)
        slot.screenNormX = normX
        slot.yNorm = 0.21f + rng.nextFloat() * 0.06f
        slot.vyNorm = 0.21f + rng.nextFloat() * 0.08f
        slot.vxNorm = (rng.nextFloat() - 0.5f) * 0.03f
        slot.age = 0f
        slot.burstTime = 1.45f + rng.nextFloat() * 0.65f
        slot.burstDuration = 0.80f + rng.nextFloat() * 0.30f
        slot.bursted = false
        slot.hueIndex = rng.nextInt(4)
        slot.scale = 0.72f + rng.nextFloat() * 0.42f
    }

    /**
     * Advances deterministic gameplay rockets.
     * NOTE: Intentionally takes NO GraphicsQuality parameter so gameplay timing, warnings,
     * trajectories, and collision remain 100% identical across LOW, MEDIUM, HIGH, and AUTO.
     */
    fun updateGameplayRockets(
        dt: Float,
        isAttract: Boolean,
        distanceMeters: Int,
        difficulty: Float,
        worldId: WorldId,
        player: PlayerEntity,
        terrain: TerrainSystem,
        obstacles: Array<ObstacleEntity>,
        powerManager: MagicalPowerManager,
        worldTransition: WorldTransitionManager,
        cameraLeft: Float,
        cameraRight: Float
    ) {
        if (!isAttract && distanceMeters >= MIN_GAMEPLAY_ROCKET_DISTANCE_METERS) {
            val activeCount = gameplayRockets.count { it.phase == GameplayRocketPhase.WARNING || it.phase == GameplayRocketPhase.FLYING }
            if (activeCount == 0) {
                gameplayCooldown -= dt
                if (gameplayCooldown <= 0f) {
                    if (isFairRocketSpawnWindow(player, terrain, obstacles, powerManager, worldTransition)) {
                        spawnGameplayRocket(worldId, difficulty, player, terrain, cameraRight)
                        // Difficulty-scaled calm pacing so rockets remain exciting rare events
                        val baseInterval = (22f - difficulty * 7.5f).coerceIn(13.5f, 22f)
                        gameplayCooldown = baseInterval + rng.nextFloat() * 6.5f
                    } else {
                        // Retry gently once player exits chasm/transition/obstacle cluster
                        gameplayCooldown = 1.25f
                    }
                }
            }
        }

        for (i in gameplayRockets.indices) {
            val r = gameplayRockets[i]
            if (r.phase == GameplayRocketPhase.INACTIVE) continue
            r.animClock += dt

            when (r.phase) {
                GameplayRocketPhase.WARNING -> {
                    r.warningTimer -= dt
                    // Anchor launch Y smoothly to upcoming terrain right ahead of player
                    val groundAhead = terrain.getSurfaceHeightAt(player.x + 8.5f)
                    r.y = groundAhead + r.targetAltitudeOffset
                    r.prevY = r.y
                    val approachSpeed = abs(r.vx)
                    val relativeSpeed = (player.vx.coerceAtLeast(4.3f) + approachSpeed)
                    val launchLeadX = computeLaunchLeadDistance(relativeSpeed, remainingWarning = 0f)
                    r.x = max(cameraRight + 1.8f, player.x + launchLeadX)
                    r.prevX = r.x

                    if (r.warningTimer <= 0f) {
                        r.phase = GameplayRocketPhase.FLYING
                        launchCueRequested = true
                    }
                }
                GameplayRocketPhase.FLYING -> {
                    r.prevX = r.x
                    r.prevY = r.y
                    r.x += r.vx * dt
                    r.y += r.vy * dt + sin(r.animClock * 9f) * 0.008f

                    if (r.x < cameraLeft - 5f || r.x < player.x - 10f) {
                        r.phase = GameplayRocketPhase.INACTIVE
                        r.consumed = false
                    }
                }
                GameplayRocketPhase.EXPLODED -> {
                    r.explodeTimer -= dt
                    if (r.explodeTimer <= 0f) {
                        r.phase = GameplayRocketPhase.INACTIVE
                        r.consumed = false
                    }
                }
                GameplayRocketPhase.INACTIVE -> Unit
            }
        }
    }

    /**
     * Suppresses gameplay rocket spawns during chasm crossing/falling, recovery invulnerability,
     * active world transitions, or overlapping obstacle clusters so encounters are always fair.
     */
    fun isFairRocketSpawnWindow(
        player: PlayerEntity,
        terrain: TerrainSystem,
        obstacles: Array<ObstacleEntity>,
        powerManager: MagicalPowerManager,
        worldTransition: WorldTransitionManager
    ): Boolean {
        if (player.fallingInChasm) return false
        if (player.recoveryTimer > 0f || powerManager.isInRecoveryWindow()) return false
        if (powerManager.isCarpetLandingGraceActive()) return false
        if (worldTransition.phase != WorldTransitionPhase.IDLE) return false
        // Suppress if a chasm is beneath or within 14m ahead
        if (terrain.findGapOverlapping(player.x - 1.5f, player.x + 14.0f) != null) return false
        // Suppress if any active obstacle is right ahead to prevent unavoidable combo traps
        for (i in obstacles.indices) {
            val obs = obstacles[i]
            if (!obs.active || obs.smashed) continue
            val dx = obs.x - player.x
            if (dx in -1.0f..7.2f) return false
        }
        return true
    }

    /**
     * Spawns a gameplay rocket with mathematically guaranteed warning-to-impact reaction time
     * computed directly from actual relative velocity (playerVx + rocketApproachSpeed) and trajectory.
     */
    fun spawnGameplayRocket(
        worldId: WorldId,
        difficulty: Float,
        player: PlayerEntity,
        terrain: TerrainSystem,
        cameraRight: Float,
        forceLowLane: Boolean? = null
    ): GameplayRocketEntity? {
        val slot = gameplayRockets.firstOrNull { it.phase == GameplayRocketPhase.INACTIVE } ?: return null
        val approachSpeed = computeRocketApproachSpeed(difficulty)
        val playerSpeed = player.vx.coerceIn(4.0f, DifficultyProgression.GLOBAL_MAX_SPEED)
        val relativeSpeed = playerSpeed + approachSpeed

        // Guarantee >= MIN_TOTAL_REACTION_SECONDS warning-to-impact even at GLOBAL_MAX_SPEED (10.8 m/s)
        val warningDuration = WARNING_LEAD_SECONDS
        val launchLeadDistance = computeLaunchLeadDistance(relativeSpeed, remainingWarning = 0f)
        val flightTime = launchLeadDistance / relativeSpeed
        val totalReactionTime = warningDuration + flightTime

        // Alternate fair jumpable low lane (0.58m) and slide-under chest lane (1.06m)
        val lowLane = forceLowLane ?: (rng.nextFloat() < 0.68f)
        val altitudeOffset = if (lowLane) LOW_LANE_ALTITUDE else HIGH_LANE_ALTITUDE
        val spawnY = terrain.getSurfaceHeightAt(player.x + 9f) + altitudeOffset

        slot.phase = GameplayRocketPhase.WARNING
        slot.worldId = worldId
        slot.vx = -approachSpeed
        slot.vy = 0f
        slot.targetAltitudeOffset = altitudeOffset
        slot.x = max(cameraRight + 1.8f, player.x + launchLeadDistance)
        slot.y = spawnY
        slot.prevX = slot.x
        slot.prevY = slot.y
        slot.warningTimer = warningDuration
        slot.totalWarningDuration = warningDuration
        slot.animClock = 0f
        slot.consumed = false
        slot.explodeTimer = 0f
        slot.plannedReactionSeconds = totalReactionTime

        warningCueRequested = true
        return slot
    }

    /**
     * Resolves Thunder Power forward waves against eligible flying gameplay rockets cleanly and idempotently.
     */
    fun resolveThunderWaveRocketHits(
        waves: Array<ThunderWaveEntity>,
        onRocketDestroyed: (GameplayRocketEntity) -> Unit
    ): Int {
        var destroyed = 0
        for (wi in waves.indices) {
            val wave = waves[wi]
            if (!wave.active) continue
            val wLeft = wave.x - MagicalPowerConfig.THUNDER_WAVE_HALF_WIDTH
            val wRight = wave.x + MagicalPowerConfig.THUNDER_WAVE_HALF_WIDTH
            val wBottom = wave.y - MagicalPowerConfig.THUNDER_WAVE_HALF_HEIGHT
            val wTop = wave.y + MagicalPowerConfig.THUNDER_WAVE_HALF_HEIGHT

            for (ri in gameplayRockets.indices) {
                val rocket = gameplayRockets[ri]
                if (rocket.phase != GameplayRocketPhase.FLYING || rocket.consumed) continue
                val rLeft = min(rocket.prevX, rocket.x) - rocket.halfLength
                val rRight = max(rocket.prevX, rocket.x) + rocket.halfLength
                val rBottom = min(rocket.prevY, rocket.y) - rocket.radius
                val rTop = max(rocket.prevY, rocket.y) + rocket.radius

                if (wRight >= rLeft && wLeft <= rRight && wTop >= rBottom && wBottom <= rTop) {
                    markRocketExploded(rocket)
                    destroyed++
                    onRocketDestroyed(rocket)
                }
            }
        }
        return destroyed
    }

    /**
     * Swept bounding-volume collision check between player's swept path [prevPlayerX..player.x]
     * and flying rocket's swept path [rocket.prevX..rocket.x], ensuring zero tunneling at 10.8 m/s
     * and strict single-hit idempotency.
     */
    fun checkSweptPlayerCollision(
        rocket: GameplayRocketEntity,
        player: PlayerEntity,
        prevPlayerX: Float,
        prevPlayerY: Float
    ): Boolean {
        if (rocket.phase != GameplayRocketPhase.FLYING || rocket.consumed) return false

        val pHalfW = GameConfig.PLAYER_WIDTH * 0.5f - GameConfig.PLAYER_HITBOX_INSET_X
        val pHeight = CollisionSystem.playerActiveHeight(player)
        val pMinX = min(prevPlayerX, player.x) - pHalfW
        val pMaxX = max(prevPlayerX, player.x) + pHalfW
        val pMinY = min(prevPlayerY, player.y) + GameConfig.PLAYER_HITBOX_INSET_Y
        val pMaxY = max(prevPlayerY, player.y) + pHeight - GameConfig.PLAYER_HITBOX_INSET_Y

        val rMinX = min(rocket.prevX, rocket.x) - rocket.halfLength * 0.78f
        val rMaxX = max(rocket.prevX, rocket.x) + rocket.halfLength * 0.78f
        val rMinY = min(rocket.prevY, rocket.y) - rocket.radius * 0.82f
        val rMaxY = max(rocket.prevY, rocket.y) + rocket.radius * 0.82f

        return pMaxX >= rMinX && pMinX <= rMaxX && pMaxY >= rMinY && pMinY <= rMaxY
    }

    fun markRocketExploded(rocket: GameplayRocketEntity) {
        if (rocket.consumed) return
        rocket.consumed = true
        rocket.phase = GameplayRocketPhase.EXPLODED
        rocket.explodeTimer = 0.42f
        explodeCueRequested = true
    }

    /**
     * Returns active warning rocket for crisp HUD/edge cue rendering (identical across all quality tiers).
     */
    fun activeWarningRocket(): GameplayRocketEntity? {
        for (i in gameplayRockets.indices) {
            val r = gameplayRockets[i]
            if (r.phase == GameplayRocketPhase.WARNING) return r
        }
        return null
    }

    companion object {
        const val MIN_GAMEPLAY_ROCKET_DISTANCE_METERS = 220
        const val WARNING_LEAD_SECONDS = 0.78f
        const val FLIGHT_APPROACH_SECONDS = 0.56f
        const val MIN_GUARANTEED_REACTION_SECONDS = WARNING_LEAD_SECONDS + FLIGHT_APPROACH_SECONDS // 1.34s even at 10.8 m/s
        const val LOW_LANE_ALTITUDE = 0.58f
        const val HIGH_LANE_ALTITUDE = 1.06f

        fun computeRocketApproachSpeed(difficulty: Float): Float =
            (4.8f + difficulty.coerceIn(0f, 1f) * 2.0f).coerceIn(4.8f, 6.8f)

        /**
         * Solves exact launch lead distance ahead of the player so time-from-launch-to-impact
         * equals at least [FLIGHT_APPROACH_SECONDS] at any relative closing speed up to 10.8 + 6.8 = 17.6 m/s.
         */
        fun computeLaunchLeadDistance(relativeClosingSpeed: Float, remainingWarning: Float = 0f): Float {
            return relativeClosingSpeed * (FLIGHT_APPROACH_SECONDS + remainingWarning) + 1.4f
        }
    }
}
