package com.android.nafijrahaman.tepantor.game

import com.android.nafijrahaman.tepantor.data.models.AbilityType
import com.android.nafijrahaman.tepantor.data.models.GameMode
import com.android.nafijrahaman.tepantor.data.models.GameSettings
import com.android.nafijrahaman.tepantor.data.models.StoryMission
import com.android.nafijrahaman.tepantor.data.models.TimeOfDayPhase
import com.android.nafijrahaman.tepantor.data.models.WeatherType
import com.android.nafijrahaman.tepantor.data.models.WorldCatalog
import com.android.nafijrahaman.tepantor.data.models.WorldConfig
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.camera.GameCamera
import com.android.nafijrahaman.tepantor.game.collision.CollisionSystem
import com.android.nafijrahaman.tepantor.game.entities.CollectibleEntity
import com.android.nafijrahaman.tepantor.game.entities.CollectibleKind
import com.android.nafijrahaman.tepantor.game.entities.LandmarkEntity
import com.android.nafijrahaman.tepantor.game.entities.ObstacleEntity
import com.android.nafijrahaman.tepantor.game.entities.PlayerEntity
import com.android.nafijrahaman.tepantor.game.input.InputController
import com.android.nafijrahaman.tepantor.game.missions.MissionTracker
import com.android.nafijrahaman.tepantor.game.particles.ParticlePool
import com.android.nafijrahaman.tepantor.game.particles.ParticleStyle
import com.android.nafijrahaman.tepantor.game.procedural.SegmentGenerator
import com.android.nafijrahaman.tepantor.game.wildlife.EagleCompanion
import com.android.nafijrahaman.tepantor.game.wildlife.WildlifeSystem
import com.android.nafijrahaman.tepantor.game.world.EnvironmentSystem
import com.android.nafijrahaman.tepantor.game.world.TerrainSystem
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin 2D adventure runner simulation engine.
 * Uses lock-free command + SPSC input queues, fixed-timestep physics, continuous rock-formation
 * & obstacle-top terrain following, a living eagle companion, and live single-run world unlocks.
 */
class GameEngine(
    val input: InputController = InputController(),
    private val onAudioCue: (AudioCue) -> Unit = {},
    private val onAudioContextChanged: (WorldId, TimeOfDayPhase, WeatherType, Float, RunPhase) -> Unit = { _, _, _, _, _ -> },
    private val onFirstJumpPerformed: () -> Unit = {},
    private val onDistanceMilestoneReached: (Int) -> List<WorldId> = { emptyList() },
    private val onRunEnded: (RunResult) -> Unit = {}
) {
    val player = PlayerEntity()
    val terrain = TerrainSystem()
    val environment = EnvironmentSystem()
    val camera = GameCamera()
    val particles = ParticlePool()
    val wildlife = WildlifeSystem()
    val eagle = EagleCompanion()
    val missionTracker = MissionTracker()

    val obstacles = Array(GameConfig.MAX_OBSTACLES) { ObstacleEntity() }
    val collectibles = Array(GameConfig.MAX_COLLECTIBLES) { CollectibleEntity() }
    val landmarks = Array(GameConfig.MAX_LANDMARKS) { LandmarkEntity() }

    val segmentGenerator = SegmentGenerator(terrain, obstacles, collectibles, landmarks)

    @Volatile
    var worldConfig: WorldConfig = WorldCatalog.byId(WorldId.GOLDEN_DUNES)
        private set

    @Volatile
    var runPhase: RunPhase = RunPhase.ATTRACT
        private set

    @Volatile
    var gameMode: GameMode = GameMode.ATTRACT_MENU
        private set

    @Volatile
    var settings: GameSettings = GameSettings()
        private set

    private var unlockedAbilities: Set<AbilityType> = emptySet()

    // Lock-free command queue from UI thread -> GL simulation thread
    private val pendingCommands = ConcurrentLinkedQueue<() -> Unit>()

    // Scoring & telemetry
    var score: Int = 0
        private set
    var distanceMeters: Int = 0
        private set
    var fragmentsCollected: Int = 0
        private set
    var artifactsCollected: Int = 0
        private set
    var flipsLanded: Int = 0
        private set
    var comboMultiplier: Int = 1
        private set
    var bestComboThisRun: Int = 1
        private set
    private var comboTimer: Float = 0f

    private var trickBannerText: String = ""
    private var trickBannerTimer: Float = 0f
    private var unlockedWorldBannerId: WorldId? = null
    private var unlockedWorldBannerTimer: Float = 0f
    private var lastCheckedUnlockThreshold: Int = 0

    private var elapsedPlaySeconds: Float = 0f
    private var startPlayerX: Float = 0f
    private var prevStepPlayerY: Float = 0f
    private var runEndDispatched: Boolean = false
    private var hasJumpedOnce: Boolean = false

    // Fixed-timestep accumulator
    private var accumulator: Float = 0f
    private val inputFrame = InputController.InputFrame()
    private val ambientRng = Random(4093)
    private var ambientParticleTimer: Float = 0f
    private var sandSprayTimer: Float = 0f
    private var audioSyncTimer: Float = 0f

    init {
        startAttractModeImmediate(WorldId.GOLDEN_DUNES)
    }

    fun applySettings(newSettings: GameSettings) {
        input.controlMode = newSettings.controlMode
        pendingCommands.add {
            settings = newSettings
            particles.quality = newSettings.graphicsQuality
            particles.reducedMotion = newSettings.reducedMotion
        }
        settings = newSettings
    }

    fun startAttractMode(worldId: WorldId) {
        pendingCommands.add { startAttractModeImmediate(worldId) }
        runPhase = RunPhase.ATTRACT
        gameMode = GameMode.ATTRACT_MENU
    }

    private fun startAttractModeImmediate(worldId: WorldId) {
        worldConfig = WorldCatalog.byId(worldId)
        gameMode = GameMode.ATTRACT_MENU
        runPhase = RunPhase.ATTRACT
        missionTracker.start(null)
        resetSimulation(seed = 2026L + worldId.ordinal * 97L, attract = true)
        emitAudioContext()
    }

    fun startRun(
        worldId: WorldId,
        mode: GameMode,
        mission: StoryMission?,
        abilities: Set<AbilityType>,
        seed: Long = System.nanoTime()
    ) {
        val targetWorld = WorldCatalog.byId(mission?.worldId ?: worldId)
        val resolvedMode = if (mission != null) GameMode.STORY_MISSION else mode
        worldConfig = targetWorld
        gameMode = resolvedMode
        runPhase = RunPhase.PLAYING
        pendingCommands.add {
            worldConfig = targetWorld
            gameMode = resolvedMode
            unlockedAbilities = abilities
            runPhase = RunPhase.PLAYING
            missionTracker.start(mission)
            resetSimulation(seed = seed, attract = false, mission = mission)
            emitAudioContext()
        }
    }

    /**
     * Synchronous start helper for deterministic pure-JVM unit tests.
     */
    fun startRunImmediateForTest(
        worldId: WorldId,
        mode: GameMode,
        mission: StoryMission?,
        abilities: Set<AbilityType>,
        seed: Long = 42L
    ) {
        pendingCommands.clear()
        worldConfig = WorldCatalog.byId(mission?.worldId ?: worldId)
        gameMode = if (mission != null) GameMode.STORY_MISSION else mode
        unlockedAbilities = abilities
        runPhase = RunPhase.PLAYING
        missionTracker.start(mission)
        resetSimulation(seed = seed, attract = false, mission = mission)
    }

    fun pause() {
        if (runPhase == RunPhase.PLAYING) {
            runPhase = RunPhase.PAUSED
            input.clearAll()
            pendingCommands.add {
                runPhase = RunPhase.PAUSED
                input.clearAll()
                emitAudioContext()
            }
        }
    }

    fun resume() {
        if (runPhase == RunPhase.PAUSED) {
            runPhase = RunPhase.PLAYING
            input.clearAll()
            pendingCommands.add {
                runPhase = RunPhase.PLAYING
                accumulator = 0f
                input.clearAll()
                emitAudioContext()
            }
        }
    }

    fun updateViewport(width: Int, height: Int) {
        camera.updateViewport(width, height)
    }

    fun update(frameDt: Float) {
        drainCommands()
        if (runPhase == RunPhase.PAUSED) return
        val clamped = frameDt.coerceIn(0f, GameConfig.MAX_FRAME_DT)
        accumulator += clamped
        var steps = 0
        while (accumulator >= GameConfig.FIXED_DT && steps < 4) {
            stepFixed(GameConfig.FIXED_DT)
            accumulator -= GameConfig.FIXED_DT
            steps++
        }
    }

    fun stepFixedForTest(dt: Float = GameConfig.FIXED_DT) {
        drainCommands()
        if (runPhase == RunPhase.PAUSED) return
        stepFixed(dt)
    }

    private fun drainCommands() {
        while (true) {
            val cmd = pendingCommands.poll() ?: break
            cmd()
        }
    }

    private fun resetSimulation(seed: Long, attract: Boolean, mission: StoryMission? = null) {
        input.resetImmediateOnSimThread()
        particles.clear()
        particles.quality = settings.graphicsQuality
        particles.reducedMotion = settings.reducedMotion
        wildlife.reset(seed)
        terrain.reset(worldConfig, seed = (seed % 1000L).toFloat())
        environment.reset(
            world = worldConfig,
            startPhase = mission?.startTimePhase ?: worldConfig.initialTimePhase,
            startWeather = mission?.startWeather ?: worldConfig.weatherPool.first()
        )
        startPlayerX = 0f
        val startY = terrain.getSurfaceHeightAt(startPlayerX)
        player.reset(startPlayerX, startY, worldConfig.baseSpeed)
        prevStepPlayerY = startY
        eagle.reset(player, seed = seed, startPerched = !attract)
        camera.snapTo(player.x, player.y)
        segmentGenerator.reset(worldConfig, seed = seed)
        segmentGenerator.ensureAhead(camera.right, difficulty = 0f, attractMode = attract)

        score = 0
        distanceMeters = 0
        fragmentsCollected = 0
        artifactsCollected = 0
        flipsLanded = 0
        comboMultiplier = 1
        bestComboThisRun = 1
        comboTimer = 0f
        trickBannerText = ""
        trickBannerTimer = 0f
        unlockedWorldBannerId = null
        unlockedWorldBannerTimer = 0f
        lastCheckedUnlockThreshold = 0
        elapsedPlaySeconds = 0f
        accumulator = 0f
        runEndDispatched = false
        hasJumpedOnce = false
        audioSyncTimer = 0f
    }

    private fun stepFixed(dt: Float) {
        environment.update(dt, settings.reducedMotion)
        particles.update(dt)

        if (environment.consumeThunderCue()) {
            onAudioCue(AudioCue.THUNDER_DISTANT)
        }

        // Sync context-aware audio environment ~4 times per second
        audioSyncTimer += dt
        if (audioSyncTimer >= 0.25f) {
            audioSyncTimer = 0f
            emitAudioContext()
        }

        if (runPhase == RunPhase.GAME_OVER || runPhase == RunPhase.MISSION_COMPLETE) {
            player.animClock += dt
            player.updateShoulderAnchor()
            player.updateScarf(dt, environment.windStrength * 2.5f)
            eagle.update(
                dt = dt,
                player = player,
                cameraLeft = camera.left,
                cameraRight = camera.right,
                cameraTop = camera.top,
                windStrength = environment.windStrength,
                stormIntensity = environment.stormIntensity
            )
            return
        }

        val isAttract = runPhase == RunPhase.ATTRACT
        if (!isAttract) {
            elapsedPlaySeconds += dt
        }

        input.consumeFrame(inputFrame)
        if (isAttract) {
            inputFrame.jumpPressed = false
            inputFrame.jumpHeld = false
            inputFrame.backflipHeld = false
            inputFrame.frontflipHeld = false
            inputFrame.glideHeld = false
            inputFrame.boostTriggered = false
        }

        val difficulty = (distanceMeters / GameConfig.movement.difficultyRampDistanceMeters).coerceIn(0f, 1f)
        prevStepPlayerY = player.y
        updatePlayerPhysics(dt, difficulty, isAttract)
        updateEntities(dt, isAttract)

        // Update shoulder perch anchor & living Eagle Companion after player physics settle
        player.updateShoulderAnchor()
        eagle.update(
            dt = dt,
            player = player,
            cameraLeft = camera.left,
            cameraRight = camera.right,
            cameraTop = camera.top,
            windStrength = environment.windStrength,
            stormIntensity = environment.stormIntensity
        )
        if (eagle.consumeEagleCall()) {
            onAudioCue(AudioCue.EAGLE_CALL)
        }

        val localGroundY = terrain.getSurfaceHeightAt(player.x)
        camera.update(dt, player.x, player.y, player.vx, localGroundY, settings.reducedMotion)

        segmentGenerator.ensureAhead(camera.right, difficulty, attractMode = isAttract)
        segmentGenerator.recycleBehind(camera.left - 12f)

        wildlife.update(
            dt = dt,
            worldId = worldConfig.id,
            playerX = player.x,
            cameraLeft = camera.left,
            cameraRight = camera.right,
            cameraTop = camera.top,
            starOpacity = environment.starOpacity,
            stormIntensity = environment.stormIntensity,
            terrain = terrain,
            landmarks = landmarks
        )
        if (wildlife.consumeOwlCall()) onAudioCue(AudioCue.OWL_CALL)
        if (wildlife.consumeBirdFlutter()) onAudioCue(AudioCue.BIRD_FLUTTER)

        emitAmbientEnvironmentParticles(dt)

        if (!isAttract && runPhase == RunPhase.PLAYING) {
            val newDist = (player.x - startPlayerX).toInt().coerceAtLeast(0)
            if (newDist > distanceMeters) {
                score += (newDist - distanceMeters) * comboMultiplier
                distanceMeters = newDist
                checkLiveWorldUnlockMilestones(distanceMeters)
            }

            if (comboTimer > 0f) {
                comboTimer -= dt
                if (comboTimer <= 0f) {
                    comboMultiplier = 1
                    comboTimer = 0f
                }
            }
            if (trickBannerTimer > 0f) {
                trickBannerTimer = (trickBannerTimer - dt).coerceAtLeast(0f)
            }
            if (unlockedWorldBannerTimer > 0f) {
                unlockedWorldBannerTimer = (unlockedWorldBannerTimer - dt).coerceAtLeast(0f)
                if (unlockedWorldBannerTimer <= 0f) {
                    unlockedWorldBannerId = null
                }
            }

            if (missionTracker.updateFromGameplay(
                    distanceMeters = distanceMeters,
                    fragmentsCollected = fragmentsCollected,
                    artifactsCollected = artifactsCollected,
                    flipsLanded = flipsLanded,
                    glideSeconds = player.glideAccumulatedSeconds,
                    bestCombo = bestComboThisRun
                )
            ) {
                finishRun(completedMission = true, reason = "Mission completed")
            }
        }
    }

    private fun checkLiveWorldUnlockMilestones(currentRunDistance: Int) {
        val nextMilestone = when {
            lastCheckedUnlockThreshold < GameConfig.WORLD_2_UNLOCK_METERS &&
                currentRunDistance >= GameConfig.WORLD_2_UNLOCK_METERS -> GameConfig.WORLD_2_UNLOCK_METERS
            lastCheckedUnlockThreshold < GameConfig.WORLD_3_UNLOCK_METERS &&
                currentRunDistance >= GameConfig.WORLD_3_UNLOCK_METERS -> GameConfig.WORLD_3_UNLOCK_METERS
            lastCheckedUnlockThreshold < GameConfig.WORLD_4_UNLOCK_METERS &&
                currentRunDistance >= GameConfig.WORLD_4_UNLOCK_METERS -> GameConfig.WORLD_4_UNLOCK_METERS
            else -> 0
        }
        if (nextMilestone > 0) {
            lastCheckedUnlockThreshold = currentRunDistance
            val unlockedNow = onDistanceMilestoneReached(currentRunDistance)
            if (unlockedNow.isNotEmpty()) {
                unlockedWorldBannerId = unlockedNow.last()
                unlockedWorldBannerTimer = 3.6f
                onAudioCue(AudioCue.WORLD_UNLOCKED)
                val glow = worldConfig.palette.accentGlow
                particles.emitBurst(player.x, player.y + 1.0f, 16, 1.8f, 4.8f, glow.r, glow.g, glow.b)
            }
        }
    }

    private fun emitAudioContext() {
        onAudioContextChanged(
            worldConfig.id,
            environment.currentTimePhase,
            environment.currentWeather,
            environment.stormIntensity,
            runPhase
        )
    }

    private fun updatePlayerPhysics(dt: Float, difficulty: Float, isAttract: Boolean) {
        player.animClock += dt
        val tune = GameConfig.movement

        if (player.onGround) {
            player.coyoteTimer = GameConfig.COYOTE_TIME
        } else {
            player.coyoteTimer = (player.coyoteTimer - dt).coerceAtLeast(0f)
        }
        if (inputFrame.jumpPressed) {
            player.jumpBufferTimer = GameConfig.JUMP_BUFFER_TIME
        } else {
            player.jumpBufferTimer = (player.jumpBufferTimer - dt).coerceAtLeast(0f)
        }
        if (player.landingSquashTimer > 0f) {
            player.landingSquashTimer = (player.landingSquashTimer - dt).coerceAtLeast(0f)
        }
        if (player.recoveryTimer > 0f) {
            player.recoveryTimer = (player.recoveryTimer - dt).coerceAtLeast(0f)
        }

        // Solar Surge Boost
        val boostUnlocked = AbilityType.ENERGY_BOOST in unlockedAbilities
        if (!isAttract && boostUnlocked && inputFrame.boostTriggered && player.boostTimer <= 0f && player.energy >= GameConfig.BOOST_ENERGY_COST) {
            player.energy = (player.energy - GameConfig.BOOST_ENERGY_COST).coerceAtLeast(0f)
            player.boostTimer = GameConfig.BOOST_DURATION
            onAudioCue(AudioCue.BOOST_START)
            showBanner("SOLAR SURGE")
        }
        if (player.boostTimer > 0f) {
            player.boostTimer = (player.boostTimer - dt).coerceAtLeast(0f)
            val glow = worldConfig.palette.accentGlow
            particles.spawn(
                px = player.x - 0.35f,
                py = player.y + 0.55f + (ambientRng.nextFloat() - 0.5f) * 0.45f,
                pvx = -player.vx * 0.40f,
                pvy = (ambientRng.nextFloat() - 0.5f) * 0.6f,
                lifetime = 0.28f,
                pSize = 0.14f,
                pr = glow.r, pg = glow.g, pb = glow.b, pa = 0.72f,
                pStyle = ParticleStyle.GLOW_SPARK
            )
        }

        // Calm cruise speed with smooth gradual acceleration
        val targetBaseSpeed = worldConfig.baseSpeed + difficulty * (worldConfig.maxSpeed - worldConfig.baseSpeed)
        val rawSlopeDeg = if (player.standingOnElevatedSurface) 0f else terrain.getSlopeAngleDegAt(player.x)
        val slopeDeg = rawSlopeDeg.coerceIn(-38f, 38f)
        player.slopeAngleDeg = slopeDeg

        if (player.onGround) {
            val slopeAccel = if (slopeDeg < -2.5f) {
                (-slopeDeg / 28f) * tune.downhillAcceleration
            } else if (slopeDeg > 4.5f) {
                // Keep uphill slowdown mild so climbing rock formations NEVER stalls forward velocity
                -(slopeDeg / 40f) * tune.uphillDeceleration
            } else {
                0f
            }
            val desiredVx = (targetBaseSpeed + (if (player.boostTimer > 0f) GameConfig.BOOST_SPEED_BONUS else 0f))
                .coerceAtMost(worldConfig.maxSpeed + GameConfig.BOOST_SPEED_BONUS)
            player.vx += ((desiredVx - player.vx) * tune.groundAcceleration + slopeAccel) * dt
            player.vx = player.vx.coerceIn(worldConfig.baseSpeed * 0.82f, worldConfig.maxSpeed + GameConfig.BOOST_SPEED_BONUS)
        } else {
            val airTarget = targetBaseSpeed + (if (player.boostTimer > 0f) GameConfig.BOOST_SPEED_BONUS else 0f)
            player.vx += (airTarget - player.vx) * (dt * tune.airControlAccel)
            player.vx = player.vx.coerceAtLeast(worldConfig.baseSpeed * 0.78f)
        }

        // Immediate jump initiation with forgiving coyote time + jump buffer
        if (player.jumpBufferTimer > 0f && player.coyoteTimer > 0f) {
            val slopeBoost = if (slopeDeg > 4f) (slopeDeg / 38f) * 0.75f else 0f
            player.vy = tune.jumpImpulse + slopeBoost
            player.onGround = false
            player.standingOnElevatedSurface = false
            player.coyoteTimer = 0f
            player.jumpBufferTimer = 0f
            player.jumpHoldTime = 0f
            player.airborneTime = 0f
            player.flipAccumulatedDeg = 0f
            player.flipsThisAirborne = 0
            player.activeFlipDirection = 0
            player.isGliding = false
            if (!hasJumpedOnce && !isAttract) {
                hasJumpedOnce = true
                onFirstJumpPerformed()
            }
            onAudioCue(AudioCue.JUMP)
            val pTint = worldConfig.palette.particleTint
            particles.emitSandSpray(player.x, player.y, player.vx, pTint.r, pTint.g, pTint.b, count = 6)
        }

        val prevY = player.y
        val glideUnlocked = AbilityType.GLIDE in unlockedAbilities

        if (!player.onGround) {
            player.airborneTime += dt

            var gravity = tune.gravity * worldConfig.gravityScale
            if (inputFrame.jumpHeld && player.vy > 0f && player.jumpHoldTime < tune.maxJumpHoldTime) {
                gravity *= tune.holdJumpGravityScale
                player.jumpHoldTime += dt
            }

            val groundBelow = terrain.getSurfaceHeightAt(player.x)
            val altitude = player.y - groundBelow
            val wantsFrontflip = inputFrame.frontflipHeld
            val wantsBackflip = inputFrame.backflipHeld && (!glideUnlocked || player.vy > -1.0f || settings.controlMode.key == "pro_dual")
            val wantsGlide = glideUnlocked && inputFrame.glideHeld && player.vy < -0.5f && altitude > GameConfig.GLIDE_MIN_ALTITUDE && !wantsFrontflip && !(settings.controlMode.key == "pro_dual" && inputFrame.backflipHeld)

            if (wantsGlide) {
                if (!player.isGliding) {
                    player.isGliding = true
                    onAudioCue(AudioCue.GLIDE_DEPLOY)
                }
                player.glideAccumulatedSeconds += dt
                player.vy = (player.vy + gravity * 0.24f * dt).coerceAtLeast(tune.glideMaxFallSpeed)
                player.vx = maxOf(player.vx, targetBaseSpeed + tune.glideHorizontalBonus)
                player.rotationDeg += (0f - player.rotationDeg) * (dt * 7f).coerceIn(0f, 1f)
                player.activeFlipDirection = 0
            } else {
                player.isGliding = false
                player.vy += gravity * dt

                if (!isAttract && player.airborneTime > 0.16f && (wantsFrontflip || wantsBackflip)) {
                    val dir = if (wantsFrontflip) -1 else 1
                    player.activeFlipDirection = dir
                    val rotDelta = GameConfig.FLIP_ANGULAR_SPEED_DEG * dt
                    player.rotationDeg += rotDelta * dir
                    player.flipAccumulatedDeg += rotDelta
                    if (player.flipAccumulatedDeg >= GameConfig.FLIP_COMPLETION_THRESHOLD_DEG) {
                        player.flipAccumulatedDeg -= 360f
                        player.flipsThisAirborne++
                        onAudioCue(AudioCue.TRICK_COMPLETE)
                        val trickName = if (dir > 0) "BACKFLIP" else "FRONTFLIP"
                        showBanner(if (player.flipsThisAirborne > 1) "${player.flipsThisAirborne}x $trickName" else trickName)
                    }
                } else {
                    player.activeFlipDirection = 0
                    val normAngle = normalizeAngle(player.rotationDeg)
                    player.rotationDeg = normAngle + (slopeDeg * 0.7f - normAngle) * (dt * 4.5f).coerceIn(0f, 1f)
                }
            }

            player.x += player.vx * dt
            player.y += player.vy * dt

            val supportY = terrain.findSupportHeight(player.x, prevY, player.y, obstacles)
            if (player.vy <= 0f && supportY != Float.NEGATIVE_INFINITY && player.y <= supportY) {
                val baseSurface = terrain.getSurfaceHeightAt(player.x)
                val landedOnElevated = terrain.isInsideGap(player.x) || supportY > baseSurface + 0.14f
                handleLanding(supportY, landedOnElevated, isAttract)
            } else if (!isAttract && player.y < terrain.getBaseHeightAt(player.x) + GameConfig.CHASM_DEATH_OFFSET) {
                triggerCrash("Fell into a chasm")
            }
        } else {
            val dx = player.vx * dt
            player.x += dx
            // Genuine ground-synchronized stride progression
            player.strideDistance += dx

            if (player.standingOnElevatedSurface) {
                // Stay smoothly supported across elevated platforms or flat rock/pillar tops
                val elevatedY = terrain.findGroundedElevatedSupport(player.x, player.y, obstacles)
                if (elevatedY != Float.NEGATIVE_INFINITY) {
                    player.y = elevatedY
                    player.vy = 0f
                    player.rotationDeg += (0f - player.rotationDeg) * (dt * 12f).coerceIn(0f, 1f)
                    player.isGliding = false
                } else {
                    // Exited trailing edge of platform / obstacle top -> smoothly step down or fall
                    player.standingOnElevatedSurface = false
                    if (!isAttract && terrain.isInsideGap(player.x)) {
                        player.onGround = false
                        player.airborneTime = 0f
                    } else {
                        val groundY = terrain.getSurfaceHeightAt(player.x)
                        if (player.y - groundY <= 0.26f) {
                            player.y = groundY
                            player.vy = 0f
                        } else {
                            player.onGround = false
                            player.airborneTime = 0f
                        }
                    }
                }
            } else if (!isAttract && terrain.isInsideGap(player.x)) {
                player.onGround = false
                player.airborneTime = 0f
            } else {
                // Continuous slope-aware ground & rock-formation following
                val targetY = terrain.getSurfaceHeightAt(player.x)
                player.y = targetY
                player.vy = 0f
                player.rotationDeg += (slopeDeg - player.rotationDeg) * (dt * 12f).coerceIn(0f, 1f)
                player.isGliding = false

                // Emit gentle sand carving dust especially when sliding downhill
                val isSlidingSlope = slopeDeg <= tune.slideSlopeThresholdDeg
                sandSprayTimer += dt
                val sprayInterval = if (isSlidingSlope) 0.09f else 0.18f
                if (sandSprayTimer >= sprayInterval) {
                    sandSprayTimer = 0f
                    val pTint = worldConfig.palette.particleTint
                    particles.emitSandSpray(player.x, player.y, player.vx, pTint.r, pTint.g, pTint.b, count = if (isSlidingSlope) 2 else 1)
                }
            }
        }

        // All animation states derived strictly from real gameplay physics
        player.animState = when {
            runPhase == RunPhase.GAME_OVER -> PlayerAnimState.CRASHED
            player.boostTimer > 0f -> PlayerAnimState.BOOSTING
            player.isGliding -> PlayerAnimState.GLIDING
            !player.onGround && player.activeFlipDirection > 0 -> PlayerAnimState.BACKFLIP
            !player.onGround && player.activeFlipDirection < 0 -> PlayerAnimState.FRONTFLIP
            !player.onGround && player.vy > 0.6f -> PlayerAnimState.JUMPING
            !player.onGround -> PlayerAnimState.FALLING
            player.recoveryTimer > 0f -> PlayerAnimState.RECOVERING
            player.landingSquashTimer > 0f -> PlayerAnimState.LANDING
            player.vx < 0.4f -> PlayerAnimState.IDLE
            !player.standingOnElevatedSurface && slopeDeg <= tune.slideSlopeThresholdDeg -> PlayerAnimState.SLIDING
            else -> PlayerAnimState.RUNNING
        }

        player.updateScarf(dt, environment.windStrength * 2.8f)
    }

    private fun handleLanding(supportY: Float, landedOnElevated: Boolean, isAttract: Boolean) {
        val targetSlope = if (landedOnElevated) 0f else player.slopeAngleDeg
        val eval = CollisionSystem.evaluateLanding(player.rotationDeg, targetSlope)
        val attemptedFlip = player.flipsThisAirborne > 0 || abs(normalizeAngle(player.rotationDeg)) > 75f

        if (!isAttract && attemptedFlip && eval == CollisionSystem.LandingEvaluation.CRASH && player.boostTimer <= 0f) {
            player.y = supportY
            triggerCrash("Rough landing")
            return
        }

        player.y = supportY
        player.vy = 0f
        player.onGround = true
        player.standingOnElevatedSurface = landedOnElevated
        player.isGliding = false
        player.landingSquashTimer = 0.15f
        player.rotationDeg = targetSlope

        val pTint = worldConfig.palette.particleTint
        particles.emitSandSpray(player.x, player.y, player.vx, pTint.r, pTint.g, pTint.b, count = 6)

        if (!isAttract && player.flipsThisAirborne > 0) {
            flipsLanded += player.flipsThisAirborne
            comboMultiplier = (comboMultiplier + player.flipsThisAirborne).coerceAtMost(8)
            bestComboThisRun = maxOf(bestComboThisRun, comboMultiplier)
            comboTimer = GameConfig.COMBO_DECAY_SECONDS

            val isPerfect = eval == CollisionSystem.LandingEvaluation.PERFECT
            val trickPoints = (player.flipsThisAirborne * GameConfig.BASE_FLIP_SCORE +
                if (isPerfect) GameConfig.PERFECT_LANDING_BONUS else 0) * comboMultiplier
            score += trickPoints
            player.energy = (player.energy + player.flipsThisAirborne * GameConfig.FLIP_ENERGY_GAIN)
                .coerceAtMost(GameConfig.MAX_ENERGY)
            player.vx = (player.vx + 0.65f).coerceAtMost(worldConfig.maxSpeed + GameConfig.BOOST_SPEED_BONUS)

            onAudioCue(if (isPerfect) AudioCue.LAND_PERFECT else AudioCue.LAND_SOFT)
            val label = if (isPerfect) "PERFECT +$trickPoints" else "+$trickPoints"
            showBanner(label)
            val glow = worldConfig.palette.accentGlow
            particles.emitBurst(player.x, player.y + 0.4f, 11, 2.0f, 5.0f, glow.r, glow.g, glow.b)
        } else {
            onAudioCue(AudioCue.LAND_SOFT)
        }

        player.flipsThisAirborne = 0
        player.flipAccumulatedDeg = 0f
        player.activeFlipDirection = 0
    }

    private fun updateEntities(dt: Float, isAttract: Boolean) {
        val magnetUnlocked = AbilityType.MAGNET in unlockedAbilities

        for (i in obstacles.indices) {
            val obs = obstacles[i]
            if (!obs.active) continue
            if (obs.bobAmplitude > 0f) {
                obs.phase += obs.bobSpeed * dt
                obs.y = obs.baseY + sin(obs.phase) * obs.bobAmplitude
            }
            if (!isAttract && runPhase == RunPhase.PLAYING) {
                if (player.boostTimer > 0f && obs.breakableByBoost && CollisionSystem.checkPlayerObstacleHit(player, obs)) {
                    obs.smashed = true
                    obs.active = false
                    score += 80 * comboMultiplier
                    onAudioCue(AudioCue.OBSTACLE_SMASH)
                    camera.triggerShake(0.14f, settings.reducedMotion)
                    val glow = worldConfig.palette.accentGlow
                    particles.emitBurst(obs.x, obs.y + obs.height * 0.5f, 14, 2.5f, 6.0f, glow.r, glow.g, glow.b)
                    continue
                }
                when (val contact = CollisionSystem.resolvePlayerObstacleContact(player, prevStepPlayerY, obs)) {
                    CollisionSystem.ObstacleContact.None -> Unit
                    is CollisionSystem.ObstacleContact.RideTop -> {
                        // Smoothly continue across top of traversable boulder / pillar without stopping
                        player.y = contact.surfaceY
                        player.vy = 0f
                        player.onGround = true
                        player.standingOnElevatedSurface = true
                        player.rotationDeg += (0f - player.rotationDeg) * (dt * 14f).coerceIn(0f, 1f)
                    }
                    is CollisionSystem.ObstacleContact.StepOver -> {
                        // Smooth step-up over low rock crest with brief recovery animation & preserved momentum
                        player.y = contact.surfaceY
                        player.vy = 0f
                        player.onGround = true
                        player.standingOnElevatedSurface = true
                        player.recoveryTimer = GameConfig.RECOVERY_DURATION_SECONDS
                        player.vx = maxOf(player.vx * 0.94f, worldConfig.baseSpeed * 0.85f)
                        val pTint = worldConfig.palette.particleTint
                        particles.emitSandSpray(player.x, player.y, player.vx, pTint.r, pTint.g, pTint.b, count = 4)
                    }
                    CollisionSystem.ObstacleContact.Crash -> {
                        triggerCrash("Hit an obstacle")
                        return
                    }
                }
            }
        }

        for (i in collectibles.indices) {
            val col = collectibles[i]
            if (!col.active || col.collected) continue
            col.phase += dt * 2.8f
            if (!col.magnetized) {
                col.y = col.baseY + sin(col.phase) * 0.12f
            }
            if (!isAttract) {
                CollisionSystem.applyMagnetism(player, col, dt, magnetUnlocked)
            }
            if (CollisionSystem.checkPlayerCollectibleHit(player, col)) {
                col.collected = true
                col.active = false
                if (!isAttract) {
                    when (col.kind) {
                        CollectibleKind.ANCIENT_ARTIFACT -> {
                            artifactsCollected++
                            fragmentsCollected += 3
                            score += 250 * comboMultiplier
                            player.energy = (player.energy + GameConfig.ARTIFACT_ENERGY_GAIN)
                                .coerceAtMost(GameConfig.MAX_ENERGY)
                            onAudioCue(AudioCue.COLLECT_ARTIFACT)
                            showBanner("ARTIFACT +${250 * comboMultiplier}")
                            particles.emitBurst(col.x, col.y, 14, 1.8f, 5.0f, 1.0f, 0.86f, 0.42f)
                        }
                        else -> {
                            fragmentsCollected++
                            score += 25 * comboMultiplier
                            player.energy = (player.energy + GameConfig.FRAGMENT_ENERGY_GAIN)
                                .coerceAtMost(GameConfig.MAX_ENERGY)
                            onAudioCue(AudioCue.COLLECT_FRAGMENT)
                            val glow = worldConfig.palette.accentGlow
                            particles.emitBurst(col.x, col.y, 7, 1.4f, 3.6f, glow.r, glow.g, glow.b)
                        }
                    }
                }
            }
        }
    }

    private fun emitAmbientEnvironmentParticles(dt: Float) {
        ambientParticleTimer += dt
        val interval = when {
            environment.rainIntensity > 0.25f -> 0.032f
            environment.windStrength > 0.55f -> 0.075f
            else -> 0.14f
        }
        if (ambientParticleTimer < interval) return
        ambientParticleTimer = 0f

        val px = camera.left + ambientRng.nextFloat() * (camera.right - camera.left + 4f)
        val py = camera.bottom + ambientRng.nextFloat() * (camera.top - camera.bottom)
        val tint = worldConfig.palette.particleTint

        when {
            environment.rainIntensity > 0.25f -> {
                particles.spawn(
                    px = px + 2f,
                    py = camera.top + 0.5f,
                    pvx = -3.8f - environment.windStrength * 2.5f,
                    pvy = -13.5f,
                    lifetime = 0.90f,
                    pSize = 0.045f,
                    pr = 0.74f, pg = 0.86f, pb = 0.98f, pa = 0.48f * environment.rainIntensity,
                    pStyle = ParticleStyle.RAIN_DROP
                )
            }
            environment.windStrength > 0.55f -> {
                particles.spawn(
                    px = camera.right + 0.8f,
                    py = py,
                    pvx = -8.5f - environment.windStrength * 5.8f,
                    pvy = (ambientRng.nextFloat() - 0.5f) * 0.45f,
                    lifetime = 1.35f,
                    pSize = 0.075f,
                    pr = tint.r, pg = tint.g, pb = tint.b, pa = 0.36f,
                    pStyle = ParticleStyle.WIND_STREAK
                )
            }
            else -> {
                particles.spawn(
                    px = px,
                    py = py,
                    pvx = -0.9f - environment.windStrength * 2.0f,
                    pvy = 0.18f + ambientRng.nextFloat() * 0.32f,
                    lifetime = 2.6f,
                    pSize = 0.08f + ambientRng.nextFloat() * 0.06f,
                    pr = tint.r, pg = tint.g, pb = tint.b, pa = 0.36f,
                    pStyle = ParticleStyle.DUST_SOFT
                )
            }
        }
    }

    private fun triggerCrash(reason: String) {
        if (runEndDispatched) return
        player.animState = PlayerAnimState.CRASHED
        camera.triggerShake(0.22f, settings.reducedMotion)
        onAudioCue(AudioCue.CRASH)
        particles.emitBurst(player.x, player.y + 0.6f, 18, 2.0f, 5.8f, 0.95f, 0.62f, 0.34f, ParticleStyle.SAND_SPRAY)
        finishRun(completedMission = false, reason = reason)
    }

    private fun finishRun(completedMission: Boolean, reason: String) {
        if (runEndDispatched) return
        runEndDispatched = true
        runPhase = if (completedMission) RunPhase.MISSION_COMPLETE else RunPhase.GAME_OVER
        input.clearAll()
        if (completedMission) {
            onAudioCue(AudioCue.MISSION_COMPLETE)
        }
        emitAudioContext()
        val result = RunResult(
            worldId = worldConfig.id,
            mode = gameMode,
            missionId = missionTracker.activeMission?.id,
            score = score,
            distanceMeters = distanceMeters,
            fragmentsCollected = fragmentsCollected,
            artifactsCollected = artifactsCollected,
            flipsLanded = flipsLanded,
            bestCombo = bestComboThisRun,
            missionCompleted = completedMission,
            crashReason = reason
        )
        onRunEnded(result)
    }

    private fun showBanner(text: String) {
        trickBannerText = text
        trickBannerTimer = 1.45f
    }

    private fun normalizeAngle(angle: Float): Float {
        var a = angle % 360f
        if (a > 180f) a -= 360f
        if (a < -180f) a += 360f
        return a
    }

    fun snapshotHud(fps: Int): HudSnapshot {
        val mission = missionTracker.activeMission
        val boostUnlocked = AbilityType.ENERGY_BOOST in unlockedAbilities
        return HudSnapshot(
            runPhase = runPhase,
            mode = gameMode,
            worldId = worldConfig.id,
            score = score,
            distanceMeters = distanceMeters,
            speedMps = player.vx,
            energyRatio = (player.energy / GameConfig.MAX_ENERGY).coerceIn(0f, 1f),
            comboMultiplier = comboMultiplier,
            comboTimerRatio = (comboTimer / GameConfig.COMBO_DECAY_SECONDS).coerceIn(0f, 1f),
            trickBannerText = trickBannerText,
            trickBannerAlpha = (trickBannerTimer / 0.55f).coerceIn(0f, 1f),
            unlockedWorldBannerId = unlockedWorldBannerId,
            unlockedWorldBannerAlpha = (unlockedWorldBannerTimer / 0.8f).coerceIn(0f, 1f),
            fragmentsCollected = fragmentsCollected,
            artifactsCollected = artifactsCollected,
            flipsLanded = flipsLanded,
            missionTitle = mission?.title ?: "",
            missionObjectiveText = mission?.objectiveLabel() ?: "",
            missionProgress = missionTracker.currentProgress,
            missionTarget = mission?.targetValue ?: 0,
            missionCompleted = missionTracker.isCompleted,
            timePhase = environment.currentTimePhase,
            weatherType = environment.currentWeather,
            glideUnlocked = AbilityType.GLIDE in unlockedAbilities,
            boostUnlocked = boostUnlocked,
            magnetUnlocked = AbilityType.MAGNET in unlockedAbilities,
            isGliding = player.isGliding,
            isBoosting = player.boostTimer > 0f,
            boostReady = boostUnlocked && player.energy >= GameConfig.BOOST_ENERGY_COST && player.boostTimer <= 0f,
            fps = fps,
            elapsedPlaySeconds = elapsedPlaySeconds,
            hasJumpedOnce = hasJumpedOnce,
            inputLatencyMs = input.lastInputLatencyMs
        )
    }
}
