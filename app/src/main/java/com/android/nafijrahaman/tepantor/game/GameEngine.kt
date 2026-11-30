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
import com.android.nafijrahaman.tepantor.game.entities.ObstacleKind
import com.android.nafijrahaman.tepantor.game.entities.PlayerEntity
import com.android.nafijrahaman.tepantor.game.input.InputController
import com.android.nafijrahaman.tepantor.game.missions.MissionTracker
import com.android.nafijrahaman.tepantor.game.particles.ParticlePool
import com.android.nafijrahaman.tepantor.game.particles.ParticleStyle
import com.android.nafijrahaman.tepantor.game.powers.CollisionDefenseResult
import com.android.nafijrahaman.tepantor.game.powers.MagicalPowerConfig
import com.android.nafijrahaman.tepantor.game.powers.MagicalPowerManager
import com.android.nafijrahaman.tepantor.game.powers.MagicalPowerType
import com.android.nafijrahaman.tepantor.game.procedural.SegmentGenerator
import com.android.nafijrahaman.tepantor.game.wildlife.EagleCompanion
import com.android.nafijrahaman.tepantor.game.wildlife.WildlifeSystem
import com.android.nafijrahaman.tepantor.data.models.GraphicsQuality
import com.android.nafijrahaman.tepantor.game.world.DifficultyProgression
import com.android.nafijrahaman.tepantor.game.world.EnvironmentSystem
import com.android.nafijrahaman.tepantor.game.world.GameplayRocketPhase
import com.android.nafijrahaman.tepantor.game.world.LivingScenerySystem
import com.android.nafijrahaman.tepantor.game.world.RocketSystem
import com.android.nafijrahaman.tepantor.game.world.TerrainSystem
import com.android.nafijrahaman.tepantor.game.world.WorldTransitionManager
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin 2D adventure runner simulation engine for TEPANTORER MATH Version 2.
 * Integrates lock-free command + SPSC input queues, fixed-timestep physics,
 * continuous difficulty/speed progression, all 6 auto-activating Bengali folklore magical powers,
 * safe-point random world transitions across unlocked worlds, expanded biome obstacles,
 * living wildlife & eagle companion, and live single-run world unlocks.
 */
class GameEngine(
    val input: InputController = InputController(),
    private val onAudioCue: (AudioCue) -> Unit = {},
    private val onAudioContextChanged: (WorldId, TimeOfDayPhase, WeatherType, Float, RunPhase) -> Unit = { _, _, _, _, _ -> },
    private val onFirstJumpPerformed: () -> Unit = {},
    private val onDistanceMilestoneReached: (Int) -> List<WorldId> = { emptyList() },
    private val unlockedWorldsProvider: () -> Set<WorldId> = { setOf(WorldId.GOLDEN_DUNES) },
    private val onRunEnded: (RunResult) -> Unit = {}
) {
    val player = PlayerEntity()
    val terrain = TerrainSystem()
    val environment = EnvironmentSystem()
    val camera = GameCamera()
    val particles = ParticlePool()
    val wildlife = WildlifeSystem()
    val livingScenery = LivingScenerySystem()
    val rockets = RocketSystem()
    val eagle = EagleCompanion()
    val missionTracker = MissionTracker()
    val powerManager = MagicalPowerManager()
    val worldTransition = WorldTransitionManager()

    val obstacles = Array(GameConfig.MAX_OBSTACLES) { ObstacleEntity() }
    val collectibles = Array(GameConfig.MAX_COLLECTIBLES) { CollectibleEntity() }
    val landmarks = Array(GameConfig.MAX_LANDMARKS) { LandmarkEntity() }

    val segmentGenerator = SegmentGenerator(terrain, obstacles, collectibles, landmarks)

    /**
     * Effective visual quality tier synced from GameRenderer for decorative scenery/wildlife/bg-rockets ONLY.
     * Gameplay physics, obstacle hitboxes, and gameplay rockets intentionally never read this field.
     */
    @Volatile
    var effectiveRenderQuality: GraphicsQuality = GraphicsQuality.HIGH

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
    private val pendingCommands = ConcurrentLinkedQueue<() -> Unit>()

    // Continuous speed anchors preserved smoothly across mid-run world transitions
    private var runStartBaseSpeed: Float = 4.3f
    private var runMaxBaseSpeed: Float = 7.4f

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
    private var prevStepPlayerX: Float = 0f
    private var prevStepPlayerY: Float = 0f
    private var runEndDispatched: Boolean = false
    private var hasJumpedOnce: Boolean = false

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
        powerManager.reset()
        worldTransition.reset(worldConfig.id, seed = seed xor 0x5A3CL)
        wildlife.reset(seed)
        livingScenery.reset(worldConfig.id, seed = seed xor 0x2F19L)
        rockets.reset(seed = seed xor 0x7A4DL)
        terrain.reset(worldConfig, seed = (seed % 1000L).toFloat())
        environment.reset(
            world = worldConfig,
            startPhase = mission?.startTimePhase ?: worldConfig.initialTimePhase,
            startWeather = mission?.startWeather ?: worldConfig.weatherPool.first()
        )
        runStartBaseSpeed = worldConfig.baseSpeed
        runMaxBaseSpeed = worldConfig.maxSpeed
        startPlayerX = 0f
        val startY = terrain.getSurfaceHeightAt(startPlayerX)
        player.reset(startPlayerX, startY, runStartBaseSpeed)
        prevStepPlayerX = startPlayerX
        prevStepPlayerY = startY
        eagle.reset(player, seed = seed, startPerched = !attract)
        camera.snapTo(player.x, player.y)
        segmentGenerator.reset(worldConfig, seed = seed)
        segmentGenerator.ensureAhead(camera.right, difficulty = 0f, attractMode = attract, currentSpeed = runStartBaseSpeed)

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
            inputFrame.slideTriggered = false
        }

        // Advance magical power timers & periodic thunder waves
        if (!isAttract) {
            val periodicWave = powerManager.update(dt, player.x, player.y, player.vx)
            if (periodicWave) {
                onAudioCue(AudioCue.THUNDER_WAVE)
            }
            emitActivePowerParticles(dt)
        }

        val difficulty = DifficultyProgression.computeDifficulty(distanceMeters)
        prevStepPlayerX = player.x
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
        camera.update(
            dt = dt,
            playerX = player.x,
            playerY = player.y,
            playerVx = player.vx,
            groundY = localGroundY,
            reducedMotion = settings.reducedMotion,
            fallingInChasm = player.fallingInChasm
        )

        segmentGenerator.ensureAhead(camera.right, difficulty, attractMode = isAttract, currentSpeed = player.vx)
        segmentGenerator.recycleBehind(camera.left - 12f)

        val decorativeQuality = effectiveRenderQuality
        livingScenery.update(
            dt = dt,
            worldId = worldConfig.id,
            cameraLeft = camera.left,
            cameraRight = camera.right,
            env = environment,
            quality = decorativeQuality
        )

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
            landmarks = landmarks,
            windStrength = environment.windStrength,
            quality = decorativeQuality
        )
        if (wildlife.consumeOwlCall()) onAudioCue(AudioCue.OWL_CALL)
        if (wildlife.consumeBirdFlutter()) onAudioCue(AudioCue.BIRD_FLUTTER)
        if (wildlife.consumeFoxCall()) onAudioCue(AudioCue.FOX_CALL)

        // Decorative background rockets (strictly visual) vs interactive gameplay rockets (strictly fair & quality-invariant)
        rockets.updateBackgroundRockets(
            dt = dt,
            worldId = worldConfig.id,
            cameraLeft = camera.left,
            cameraRight = camera.right,
            env = environment,
            scenery = livingScenery,
            quality = decorativeQuality
        )
        rockets.updateGameplayRockets(
            dt = dt,
            isAttract = isAttract,
            distanceMeters = distanceMeters,
            difficulty = difficulty,
            worldId = worldConfig.id,
            player = player,
            terrain = terrain,
            obstacles = obstacles,
            powerManager = powerManager,
            worldTransition = worldTransition,
            cameraLeft = camera.left,
            cameraRight = camera.right
        )
        if (rockets.consumeWarningCue()) onAudioCue(AudioCue.ROCKET_WARNING)
        if (rockets.consumeLaunchCue()) onAudioCue(AudioCue.ROCKET_LAUNCH)
        if (rockets.consumeExplodeCue()) onAudioCue(AudioCue.ROCKET_EXPLODE)

        emitAmbientEnvironmentParticles(dt)

        if (!isAttract && runPhase == RunPhase.PLAYING) {
            val newDist = (player.x - startPlayerX).toInt().coerceAtLeast(0)
            if (newDist > distanceMeters) {
                score += (newDist - distanceMeters) * comboMultiplier
                distanceMeters = newDist
                checkLiveWorldUnlockMilestones(distanceMeters)
            }

            // Random safe-point world transition across permanently unlocked worlds (Endless Mode only)
            val transitionedWorldId = worldTransition.update(
                dt = dt,
                distanceMeters = distanceMeters,
                allowRandomTransitions = gameMode == GameMode.ENDLESS,
                unlockedWorlds = unlockedWorldsProvider(),
                player = player,
                terrain = terrain,
                obstacles = obstacles,
                powerManager = powerManager
            )
            if (transitionedWorldId != null) {
                applySeamlessWorldTransition(transitionedWorldId)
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

    /**
     * Smoothly transitions world atmosphere, upcoming terrain/obstacles, and audio context
     * WITHOUT resetting run distance, score, continuous speed progression, or active magical powers.
     */
    private fun applySeamlessWorldTransition(nextWorldId: WorldId) {
        val nextWorld = WorldCatalog.byId(nextWorldId)
        worldConfig = nextWorld
        terrain.transitionToWorld(nextWorld, fromX = player.x + 2.0f)
        environment.transitionToWorld(nextWorld)
        livingScenery.onWorldTransition(nextWorldId)
        segmentGenerator.setActiveWorld(nextWorld)
        onAudioCue(AudioCue.WORLD_TRANSITION)
        emitAudioContext()
        val glow = nextWorld.palette.accentGlow
        particles.emitBurst(player.x, player.y + 1.1f, 14, 1.5f, 4.4f, glow.r, glow.g, glow.b)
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

        if (player.onGround && !player.fallingInChasm) {
            player.coyoteTimer = GameConfig.COYOTE_TIME
        } else if (player.fallingInChasm) {
            player.coyoteTimer = 0f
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
        if (player.slideTimer > 0f) {
            player.slideTimer = (player.slideTimer - dt).coerceAtLeast(0f)
        }

        // Decay transient terrain surface speed modifiers (sand pit drag / slippery ice glide)
        player.terrainSpeedMultiplier += (1f - player.terrainSpeedMultiplier) * (dt * 4.5f).coerceIn(0f, 1f)
        player.onSlipperyIce = false

        // Trigger manual low slide (swipe down) to duck under vines, low branches, and stone arches
        val carpetActive = !isAttract && powerManager.isFlyingCarpetActive()
        if (!isAttract && !carpetActive && !player.fallingInChasm && inputFrame.slideTriggered && player.onGround) {
            player.slideTimer = GameConfig.MANUAL_SLIDE_DURATION
            onAudioCue(AudioCue.SLIDE)
            val pTint = worldConfig.palette.particleTint
            particles.emitSandSpray(player.x, player.y, player.vx, pTint.r, pTint.g, pTint.b, count = 4)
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

        // Single authoritative continuous speed calculation respecting global max speed cap
        val windActive = !isAttract && powerManager.isWindSpiritActive()
        val desiredVx = DifficultyProgression.computeAuthoritativeTargetSpeed(
            runStartBaseSpeed = runStartBaseSpeed,
            runMaxBaseSpeed = runMaxBaseSpeed,
            distanceMeters = distanceMeters,
            windSpiritActive = windActive,
            boostActive = player.boostTimer > 0f,
            terrainSpeedMultiplier = player.terrainSpeedMultiplier
        )
        val rawSlopeDeg = if (player.standingOnElevatedSurface || carpetActive) 0f else terrain.getSlopeAngleDegAt(player.x)
        val slopeDeg = rawSlopeDeg.coerceIn(-38f, 38f)
        player.slopeAngleDeg = slopeDeg

        if (player.onGround && !carpetActive) {
            val slopeAccel = if (slopeDeg < -2.5f) {
                (-slopeDeg / 28f) * tune.downhillAcceleration
            } else if (slopeDeg > 4.5f) {
                -(slopeDeg / 40f) * tune.uphillDeceleration
            } else {
                0f
            }
            val accelRate = if (windActive) tune.groundAcceleration * 2.2f else tune.groundAcceleration
            player.vx += ((desiredVx - player.vx) * accelRate + slopeAccel) * dt
            player.vx = player.vx.coerceIn(runStartBaseSpeed * 0.78f, DifficultyProgression.GLOBAL_MAX_SPEED)
        } else if (player.fallingInChasm && !carpetActive) {
            // Once committed inside a chasm below the cliff lip, damp horizontal drift instead of boosting toward far wall
            player.vx = (player.vx * (1f - (dt * 3.2f).coerceIn(0f, 1f))).coerceAtLeast(0f)
        } else {
            val airAccel = if (windActive || carpetActive) tune.airControlAccel * 2.2f else tune.airControlAccel
            player.vx += (desiredVx - player.vx) * (dt * airAccel)
            player.vx = player.vx.coerceIn(runStartBaseSpeed * 0.76f, DifficultyProgression.GLOBAL_MAX_SPEED)
        }

        // Flying Carpet magical flight mode: hovers smoothly over obstacles and chasms
        if (carpetActive) {
            val safeGround = maxOf(terrain.getSurfaceHeightAt(player.x), terrain.getBaseHeightAt(player.x))
            val hoverBob = sin(player.animClock * 3.4f) * 0.14f
            val targetFlightY = safeGround + MagicalPowerConfig.FLYING_CARPET_HOVER_OFFSET + hoverBob
            player.onGround = false
            player.fallingInChasm = false
            player.standingOnElevatedSurface = false
            player.slideTimer = 0f
            player.isGliding = true
            player.activeFlipDirection = 0
            player.flipsThisAirborne = 0
            player.flipAccumulatedDeg = 0f
            player.vy = ((targetFlightY - player.y) * 5.8f).coerceIn(-4.5f, 8.5f)
            player.x += player.vx * dt
            player.y += player.vy * dt
            player.rotationDeg += (0f - player.rotationDeg) * (dt * 10f).coerceIn(0f, 1f)
            player.animState = PlayerAnimState.GLIDING
            player.updateScarf(dt, environment.windStrength * 3.0f + 1.5f)
            return
        }

        // Immediate jump initiation with forgiving coyote time + jump buffer
        if (player.jumpBufferTimer > 0f && player.coyoteTimer > 0f) {
            val slopeBoost = if (slopeDeg > 4f) (slopeDeg / 38f) * 0.75f else 0f
            player.vy = tune.jumpImpulse + slopeBoost
            player.onGround = false
            player.standingOnElevatedSurface = false
            player.slideTimer = 0f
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

        val prevX = player.x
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
            val wantsGlide = !player.fallingInChasm && glideUnlocked && inputFrame.glideHeld && player.vy < -0.5f && altitude > GameConfig.GLIDE_MIN_ALTITUDE && !wantsFrontflip && !(settings.controlMode.key == "pro_dual" && inputFrame.backflipHeld)

            if (wantsGlide) {
                if (!player.isGliding) {
                    player.isGliding = true
                    onAudioCue(AudioCue.GLIDE_DEPLOY)
                }
                player.glideAccumulatedSeconds += dt
                player.vy = (player.vy + gravity * 0.24f * dt).coerceAtLeast(tune.glideMaxFallSpeed)
                player.vx = maxOf(player.vx, desiredVx + tune.glideHorizontalBonus).coerceAtMost(DifficultyProgression.GLOBAL_MAX_SPEED)
                player.rotationDeg += (0f - player.rotationDeg) * (dt * 7f).coerceIn(0f, 1f)
                player.activeFlipDirection = 0
            } else {
                player.isGliding = false
                player.vy += gravity * dt
                // Smooth gentle descent after Flying Carpet ends ONLY over solid terrain (not preventing real chasm fall)
                if (powerManager.isCarpetLandingGraceActive() && !terrain.isInsideGap(player.x) && !player.fallingInChasm) {
                    player.vy = player.vy.coerceAtLeast(-4.2f)
                }

                if (!isAttract && !player.fallingInChasm && player.airborneTime > 0.16f && (wantsFrontflip || wantsBackflip)) {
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

            val rawNextX = player.x + player.vx * dt
            val nextY = player.y + player.vy * dt

            // CRITICAL CHASM FIX:
            // Prevent tunneling horizontally through the solid far cliff wall when feet are below the far lip,
            // while NEVER blocking a legitimate jump landing approaching from above!
            val farWallX = if (!isAttract) {
                terrain.resolveChasmFarWallX(
                    prevX = prevX,
                    currX = rawNextX,
                    prevFootY = prevY,
                    currFootY = nextY,
                    playerHalfWidth = GameConfig.PLAYER_WIDTH * 0.32f
                )
            } else {
                null
            }

            if (farWallX != null) {
                player.x = farWallX
                player.vx = 0f
                player.y = nextY
                player.fallingInChasm = true
                player.coyoteTimer = 0f
            } else {
                player.x = rawNextX
                player.y = nextY
                if (!isAttract && terrain.isInsideGap(player.x)) {
                    val gap = terrain.findGapContaining(player.x)
                    val lipReferenceY = if (gap != null) {
                        minOf(terrain.getSurfaceHeightAt(gap.startX), terrain.getSurfaceHeightAt(gap.endX))
                    } else {
                        terrain.getBaseHeightAt(player.x)
                    }
                    if (player.y < lipReferenceY - GameConfig.CHASM_LIP_CLEARANCE) {
                        player.fallingInChasm = true
                        player.coyoteTimer = 0f
                    }
                }
            }

            // Swept top-approach landing check: rejects any far-bank snap when approaching from below
            val supportY = terrain.findSupportHeight(
                x = player.x,
                prevFootY = prevY,
                currFootY = player.y,
                obstacles = obstacles,
                prevX = prevX
            )
            if (!player.fallingInChasm && player.vy <= 0f && supportY != Float.NEGATIVE_INFINITY && player.y <= supportY) {
                val baseSurface = terrain.getSurfaceHeightAt(player.x)
                val landedOnElevated = terrain.isInsideGap(player.x) || supportY > baseSurface + 0.14f
                handleLanding(supportY, landedOnElevated, isAttract)
            } else if (!isAttract && player.y < terrain.getChasmDeathBoundaryY(player.x)) {
                handleFatalOrProtectedImpact(reason = "Fell into a chasm", isFatalFall = true, obstacle = null)
            }
        } else {
            val dx = player.vx * dt
            player.x += dx
            player.strideDistance += dx

            if (player.standingOnElevatedSurface) {
                val elevatedY = terrain.findGroundedElevatedSupport(player.x, player.y, obstacles)
                if (elevatedY != Float.NEGATIVE_INFINITY) {
                    player.y = elevatedY
                    player.vy = 0f
                    player.rotationDeg += (0f - player.rotationDeg) * (dt * 12f).coerceIn(0f, 1f)
                    player.isGliding = false
                } else {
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
                val targetY = terrain.getSurfaceHeightAt(player.x)
                player.y = targetY
                player.vy = 0f
                player.rotationDeg += (slopeDeg - player.rotationDeg) * (dt * 12f).coerceIn(0f, 1f)
                player.isGliding = false

                val isSlidingSlope = slopeDeg <= tune.slideSlopeThresholdDeg || player.slideTimer > 0f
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
            player.slideTimer > 0f -> PlayerAnimState.SLIDING
            player.recoveryTimer > 0f -> PlayerAnimState.RECOVERING
            player.landingSquashTimer > 0f -> PlayerAnimState.LANDING
            player.vx < 0.4f -> PlayerAnimState.IDLE
            !player.standingOnElevatedSurface && slopeDeg <= tune.slideSlopeThresholdDeg -> PlayerAnimState.SLIDING
            else -> PlayerAnimState.RUNNING
        }

        player.updateScarf(dt, environment.windStrength * 2.8f + if (windActive) 3.5f else 0f)
    }

    private fun handleLanding(supportY: Float, landedOnElevated: Boolean, isAttract: Boolean) {
        val targetSlope = if (landedOnElevated) 0f else player.slopeAngleDeg
        val eval = CollisionSystem.evaluateLanding(player.rotationDeg, targetSlope)
        val attemptedFlip = player.flipsThisAirborne > 0 || abs(normalizeAngle(player.rotationDeg)) > 75f

        if (!isAttract &&
            attemptedFlip &&
            eval == CollisionSystem.LandingEvaluation.CRASH &&
            player.boostTimer <= 0f &&
            !powerManager.isCarpetLandingGraceActive()
        ) {
            player.y = supportY
            val survived = handleFatalOrProtectedImpact(reason = "Rough landing", isFatalFall = false, obstacle = null)
            if (!survived) return
        }

        player.y = supportY
        player.vy = 0f
        player.onGround = true
        player.fallingInChasm = false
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
            player.vx = (player.vx + 0.65f).coerceAtMost(DifficultyProgression.GLOBAL_MAX_SPEED)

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
        val permanentMagnet = AbilityType.MAGNET in unlockedAbilities
        val forestMagnet = !isAttract && powerManager.isForestBlessingActive()
        val carpetActive = !isAttract && powerManager.isFlyingCarpetActive()

        // Resolve Thunder Power forward lightning waves against eligible obstacles & flying gameplay rockets
        if (!isAttract && runPhase == RunPhase.PLAYING) {
            powerManager.resolveThunderWaveHits(obstacles) { obs ->
                score += 85 * comboMultiplier
                onAudioCue(AudioCue.OBSTACLE_SMASH)
                camera.triggerShake(0.11f, settings.reducedMotion)
                val col = MagicalPowerType.THUNDER_POWER.primaryColor
                particles.emitBurst(obs.x, obs.y + obs.height * 0.5f, 14, 2.5f, 6.2f, col.r, col.g, col.b)
            }
            rockets.resolveThunderWaveRocketHits(powerManager.thunderWaves) { rocket ->
                score += 110 * comboMultiplier
                onAudioCue(AudioCue.OBSTACLE_SMASH)
                camera.triggerShake(0.12f, settings.reducedMotion)
                val col = MagicalPowerType.THUNDER_POWER.primaryColor
                particles.emitBurst(rocket.x, rocket.y, 16, 2.4f, 6.4f, col.r, col.g, col.b)
                showBanner("ROCKET SHATTERED")
            }

            // Swept player collision against active flying gameplay rockets (strictly single-hit idempotent)
            for (ri in rockets.gameplayRockets.indices) {
                val rocket = rockets.gameplayRockets[ri]
                if (rocket.phase != GameplayRocketPhase.FLYING || rocket.consumed) continue
                if (rockets.checkSweptPlayerCollision(rocket, player, prevStepPlayerX, prevStepPlayerY)) {
                    rockets.markRocketExploded(rocket)
                    particles.emitBurst(rocket.x, rocket.y, 18, 2.2f, 5.8f, 1.0f, 0.56f, 0.22f)
                    if (!carpetActive) {
                        val survived = handleFatalOrProtectedImpact(
                            reason = "Hit by a firework rocket",
                            isFatalFall = false,
                            obstacle = null
                        )
                        if (!survived) return
                    }
                }
            }
        }

        for (i in obstacles.indices) {
            val obs = obstacles[i]
            if (!obs.active) continue

            // Floating bob motion
            if (obs.bobAmplitude > 0f) {
                obs.phase += obs.bobSpeed * dt
                obs.y = obs.baseY + sin(obs.phase) * obs.bobAmplitude
            }

            // Dynamic obstacle motion (falling icicles, falling stones, rolling boulders)
            updateDynamicObstacle(obs, dt)

            if (!isAttract && runPhase == RunPhase.PLAYING) {
                if (carpetActive) continue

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
                        player.y = contact.surfaceY
                        player.vy = 0f
                        player.onGround = true
                        player.standingOnElevatedSurface = true
                        player.rotationDeg += (0f - player.rotationDeg) * (dt * 14f).coerceIn(0f, 1f)
                    }
                    is CollisionSystem.ObstacleContact.StepOver -> {
                        player.y = contact.surfaceY
                        player.vy = 0f
                        player.onGround = true
                        player.standingOnElevatedSurface = true
                        player.recoveryTimer = GameConfig.RECOVERY_DURATION_SECONDS
                        player.vx = maxOf(player.vx * 0.94f, runStartBaseSpeed * 0.85f)
                        val pTint = worldConfig.palette.particleTint
                        particles.emitSandSpray(player.x, player.y, player.vx, pTint.r, pTint.g, pTint.b, count = 4)
                    }
                    CollisionSystem.ObstacleContact.SlowHazard -> {
                        // Sand pit slows runner mildly without unfair instant death
                        player.terrainSpeedMultiplier = 0.76f
                    }
                    CollisionSystem.ObstacleContact.SlipperySurface -> {
                        // Slippery frozen ice patch adds crisp low-friction glide momentum
                        player.onSlipperyIce = true
                        player.terrainSpeedMultiplier = 1.09f
                    }
                    CollisionSystem.ObstacleContact.Crash -> {
                        val survived = handleFatalOrProtectedImpact(reason = "Hit an obstacle", isFatalFall = false, obstacle = obs)
                        if (!survived) return
                    }
                }
            }
        }

        // Collectibles (fragments, crystals, ancient artifacts, and 6 magical powers)
        val magnetActive = permanentMagnet || forestMagnet
        val magnetRadius = if (forestMagnet) MagicalPowerConfig.FOREST_BLESSING_MAGNET_RADIUS else GameConfig.MAGNET_RADIUS
        val magnetSpeed = if (forestMagnet) MagicalPowerConfig.FOREST_BLESSING_MAGNET_SPEED else GameConfig.MAGNET_PULL_SPEED

        for (i in collectibles.indices) {
            val col = collectibles[i]
            if (!col.active || col.collected) continue
            col.phase += dt * 2.8f
            if (!col.magnetized) {
                col.y = col.baseY + sin(col.phase) * 0.12f
            }
            if (!isAttract && magnetActive) {
                CollisionSystem.applyMagnetism(player, col, dt, true, magnetRadius, magnetSpeed)
            }
            if (CollisionSystem.checkPlayerCollectibleHit(player, col)) {
                col.collected = true
                col.active = false
                if (!isAttract) {
                    handleCollectiblePickedUp(col)
                }
            }
        }
    }

    private fun updateDynamicObstacle(obs: ObstacleEntity, dt: Float) {
        when (obs.kind) {
            ObstacleKind.FALLING_ICICLE, ObstacleKind.FALLING_STONE -> {
                if (!obs.triggered && (obs.x - player.x) <= obs.triggerDistance) {
                    obs.triggered = true
                    obs.vy = -1.8f
                }
                if (obs.triggered && obs.y > obs.groundY) {
                    obs.vy -= 12.0f * dt
                    obs.y = (obs.y + obs.vy * dt).coerceAtLeast(obs.groundY)
                    if (obs.y <= obs.groundY) {
                        obs.vy = 0f
                    }
                }
            }
            ObstacleKind.ROLLING_STONE -> {
                if (!obs.triggered && (obs.x - player.x) <= obs.triggerDistance) {
                    obs.triggered = true
                }
                if (obs.triggered) {
                    obs.x += obs.vx * dt
                    obs.phase += abs(obs.vx) * dt * 2.6f
                    if (!terrain.isInsideGap(obs.x)) {
                        obs.y = terrain.getSurfaceHeightAt(obs.x)
                    } else {
                        obs.y -= 9.5f * dt
                    }
                }
            }
            else -> Unit
        }
    }

    private fun handleCollectiblePickedUp(col: CollectibleEntity) {
        when (col.kind) {
            CollectibleKind.MAGICAL_POWER -> {
                val type = col.powerType ?: MagicalPowerType.GOLDEN_TALISMAN
                val emittedWave = powerManager.activate(type, player.x, player.y, player.vx)
                score += 120 * comboMultiplier
                player.energy = (player.energy + 18f).coerceAtMost(GameConfig.MAX_ENERGY)
                onAudioCue(AudioCue.POWER_COLLECT)
                when (type) {
                    MagicalPowerType.FLYING_CARPET -> onAudioCue(AudioCue.CARPET_FLY)
                    MagicalPowerType.WIND_SPIRIT -> onAudioCue(AudioCue.WIND_SPIRIT)
                    MagicalPowerType.FOREST_BLESSING -> onAudioCue(AudioCue.FOREST_BLESSING)
                    MagicalPowerType.THUNDER_POWER -> if (emittedWave) onAudioCue(AudioCue.THUNDER_WAVE)
                    MagicalPowerType.GOLDEN_TALISMAN, MagicalPowerType.PHOENIX_FEATHER -> Unit
                }
                val pCol = type.primaryColor
                particles.emitBurst(col.x, col.y, 16, 1.8f, 5.2f, pCol.r, pCol.g, pCol.b)
                showBanner(type.englishName.uppercase())
            }
            CollectibleKind.ANCIENT_ARTIFACT -> {
                artifactsCollected++
                fragmentsCollected += 3
                score += 250 * comboMultiplier
                player.energy = (player.energy + GameConfig.ARTIFACT_ENERGY_GAIN).coerceAtMost(GameConfig.MAX_ENERGY)
                onAudioCue(AudioCue.COLLECT_ARTIFACT)
                showBanner("ARTIFACT +${250 * comboMultiplier}")
                particles.emitBurst(col.x, col.y, 14, 1.8f, 5.0f, 1.0f, 0.86f, 0.42f)
            }
            else -> {
                fragmentsCollected++
                score += 25 * comboMultiplier
                player.energy = (player.energy + GameConfig.FRAGMENT_ENERGY_GAIN).coerceAtMost(GameConfig.MAX_ENERGY)
                onAudioCue(AudioCue.COLLECT_FRAGMENT)
                val glow = worldConfig.palette.accentGlow
                particles.emitBurst(col.x, col.y, 7, 1.4f, 3.6f, glow.r, glow.g, glow.b)
            }
        }
    }

    /**
     * Resolves an otherwise fatal hit or chasm fall against active magical powers using deterministic priority:
     * Invulnerability -> Golden Talisman -> Forest Blessing Shield -> Phoenix Feather -> Game Over.
     * Returns true if the player survived and the run continues.
     */
    private fun handleFatalOrProtectedImpact(
        reason: String,
        isFatalFall: Boolean,
        obstacle: ObstacleEntity?
    ): Boolean {
        when (powerManager.resolveCollisionDefense(isFatalFall)) {
            CollisionDefenseResult.INVULNERABLE -> {
                if (obstacle != null && obstacle.breakableByBoost) {
                    obstacle.smashed = true
                    obstacle.active = false
                }
                return true
            }
            CollisionDefenseResult.TALISMAN_ABSORBED -> {
                if (obstacle != null && obstacle.breakableByBoost) {
                    obstacle.smashed = true
                    obstacle.active = false
                }
                player.recoveryTimer = GameConfig.RECOVERY_DURATION_SECONDS
                camera.triggerShake(0.14f, settings.reducedMotion)
                onAudioCue(AudioCue.TALISMAN_SHIELD)
                val c = MagicalPowerType.GOLDEN_TALISMAN.primaryColor
                particles.emitBurst(player.x, player.y + 0.7f, 18, 2.0f, 5.5f, c.r, c.g, c.b)
                showBanner("TALISMAN SHIELD")
                return true
            }
            CollisionDefenseResult.FOREST_SHIELD_ABSORBED -> {
                if (obstacle != null && obstacle.breakableByBoost) {
                    obstacle.smashed = true
                    obstacle.active = false
                }
                player.recoveryTimer = GameConfig.RECOVERY_DURATION_SECONDS
                camera.triggerShake(0.12f, settings.reducedMotion)
                onAudioCue(AudioCue.FOREST_BLESSING)
                val c = MagicalPowerType.FOREST_BLESSING.primaryColor
                particles.emitBurst(player.x, player.y + 0.7f, 16, 1.8f, 5.0f, c.r, c.g, c.b)
                showBanner("FOREST SHIELD")
                return true
            }
            CollisionDefenseResult.PHOENIX_REVIVE -> {
                if (obstacle != null && obstacle.breakableByBoost) {
                    obstacle.smashed = true
                    obstacle.active = false
                }
                if (isFatalFall) {
                    val safeX = terrain.findSafeRecoveryXAfterGap(player.x)
                    if (safeX == null) {
                        triggerCrash(reason)
                        return false
                    }
                    player.x = safeX
                    val safeGroundY = terrain.getSurfaceHeightAt(safeX)
                    player.y = safeGroundY + 1.45f
                    player.vy = 7.8f
                } else {
                    val safeGroundY = maxOf(terrain.getSurfaceHeightAt(player.x), terrain.getBaseHeightAt(player.x))
                    player.y = maxOf(player.y, safeGroundY + 1.4f)
                    player.vy = 7.4f
                }
                player.onGround = false
                player.fallingInChasm = false
                player.standingOnElevatedSurface = false
                player.coyoteTimer = 0f
                player.rotationDeg = 0f
                player.flipsThisAirborne = 0
                player.flipAccumulatedDeg = 0f
                player.vx = maxOf(player.vx, runStartBaseSpeed)
                player.recoveryTimer = GameConfig.RECOVERY_DURATION_SECONDS
                camera.triggerShake(0.18f, settings.reducedMotion)
                onAudioCue(AudioCue.PHOENIX_REVIVE)
                val c = MagicalPowerType.PHOENIX_FEATHER.primaryColor
                particles.emitBurst(player.x, player.y + 0.6f, 24, 2.4f, 6.8f, c.r, c.g, c.b)
                showBanner("PHOENIX REVIVE")
                return true
            }
            CollisionDefenseResult.NONE -> {
                triggerCrash(reason)
                return false
            }
        }
    }

    private fun emitActivePowerParticles(dt: Float) {
        if (ambientRng.nextFloat() > dt * 22f) return
        if (powerManager.isFlyingCarpetActive()) {
            val c = MagicalPowerType.FLYING_CARPET.accentColor
            particles.spawn(
                px = player.x - 0.55f,
                py = player.y + 0.05f + (ambientRng.nextFloat() - 0.5f) * 0.22f,
                pvx = -player.vx * 0.45f,
                pvy = (ambientRng.nextFloat() - 0.5f) * 0.4f,
                lifetime = 0.42f,
                pSize = 0.12f,
                pr = c.r, pg = c.g, pb = c.b, pa = 0.78f,
                pStyle = ParticleStyle.GLOW_SPARK
            )
        }
        if (powerManager.isWindSpiritActive()) {
            val c = MagicalPowerType.WIND_SPIRIT.primaryColor
            particles.spawn(
                px = player.x - 0.2f,
                py = player.y + 0.35f + ambientRng.nextFloat() * 0.75f,
                pvx = -player.vx * 0.9f,
                pvy = (ambientRng.nextFloat() - 0.5f) * 0.35f,
                lifetime = 0.34f,
                pSize = 0.09f,
                pr = c.r, pg = c.g, pb = c.b, pa = 0.68f,
                pStyle = ParticleStyle.WIND_STREAK
            )
        }
        if (powerManager.isForestBlessingActive()) {
            val c = MagicalPowerType.FOREST_BLESSING.primaryColor
            particles.spawn(
                px = player.x + (ambientRng.nextFloat() - 0.5f) * 0.9f,
                py = player.y + 0.4f + ambientRng.nextFloat() * 0.8f,
                pvx = -1.4f,
                pvy = 0.35f + ambientRng.nextFloat() * 0.4f,
                lifetime = 0.55f,
                pSize = 0.10f,
                pr = c.r, pg = c.g, pb = c.b, pa = 0.72f,
                pStyle = ParticleStyle.FLOATING_LEAF
            )
        }
    }

    private fun emitAmbientEnvironmentParticles(dt: Float) {
        ambientParticleTimer += dt
        val interval = when {
            environment.rainIntensity > 0.25f -> 0.032f
            environment.snowIntensity > 0.25f -> 0.055f
            environment.windStrength > 0.55f -> 0.075f
            else -> 0.13f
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
            environment.snowIntensity > 0.25f -> {
                particles.spawn(
                    px = px + 1.5f,
                    py = camera.top + 0.4f,
                    pvx = -1.6f - environment.windStrength * 2.4f,
                    pvy = -1.75f - ambientRng.nextFloat() * 1.15f,
                    lifetime = 3.4f,
                    pSize = 0.065f + ambientRng.nextFloat() * 0.060f,
                    pr = 0.94f, pg = 0.97f, pb = 1.0f, pa = 0.76f * environment.snowIntensity,
                    pStyle = ParticleStyle.SNOW_FLAKE
                )
            }
            worldConfig.id == WorldId.ENCHANTED_WILDS && ambientRng.nextFloat() < 0.62f -> {
                val warmLeaf = ambientRng.nextFloat() < 0.28f
                particles.spawn(
                    px = camera.right + 0.6f,
                    py = camera.bottom + (camera.top - camera.bottom) * (0.38f + ambientRng.nextFloat() * 0.62f),
                    pvx = -2.2f - environment.windStrength * 2.8f,
                    pvy = -0.65f - ambientRng.nextFloat() * 0.55f,
                    lifetime = 3.2f,
                    pSize = 0.11f + ambientRng.nextFloat() * 0.06f,
                    pr = if (warmLeaf) 0.78f else 0.34f,
                    pg = if (warmLeaf) 0.74f else 0.68f,
                    pb = if (warmLeaf) 0.26f else 0.28f,
                    pa = 0.82f,
                    pStyle = ParticleStyle.FLOATING_LEAF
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
                    pr = tint.r, pg = tint.g, pb = tint.b, pa = 0.42f,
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
            crashReason = reason,
            worldsVisited = worldTransition.visitedWorlds,
            powersCollected = powerManager.powersCollectedThisRun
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
        val warningRocket = rockets.activeWarningRocket()
        val warningNormY = if (warningRocket != null) {
            val viewH = (camera.top - camera.bottom).coerceAtLeast(1f)
            (1f - ((warningRocket.y - camera.bottom) / viewH)).coerceIn(0.18f, 0.82f)
        } else {
            0.5f
        }
        val warningUrgency = if (warningRocket != null && warningRocket.totalWarningDuration > 0f) {
            (1f - warningRocket.warningTimer / warningRocket.totalWarningDuration).coerceIn(0f, 1f)
        } else {
            0f
        }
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
            worldTransitionBannerId = worldTransition.transitionBannerWorldId,
            worldTransitionBannerAlpha = (worldTransition.transitionBannerTimer / 0.75f).coerceIn(0f, 1f),
            activePowers = powerManager.snapshotActivePowers(),
            worldsVisitedCount = worldTransition.visitedWorlds.size,
            powersCollectedCount = powerManager.powersCollectedThisRun,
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
            inputLatencyMs = input.lastInputLatencyMs,
            rocketWarningActive = warningRocket != null,
            rocketWarningNormalizedY = warningNormY,
            rocketWarningUrgency = warningUrgency
        )
    }
}
