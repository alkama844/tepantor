package com.android.nafijrahaman.tepantor

import com.android.nafijrahaman.tepantor.data.models.AbilityType
import com.android.nafijrahaman.tepantor.data.models.GameMode
import com.android.nafijrahaman.tepantor.data.models.MissionCatalog
import com.android.nafijrahaman.tepantor.data.models.TimeOfDayPhase
import com.android.nafijrahaman.tepantor.data.models.WeatherType
import com.android.nafijrahaman.tepantor.data.models.WorldCatalog
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.GameConfig
import com.android.nafijrahaman.tepantor.game.GameEngine
import com.android.nafijrahaman.tepantor.game.PlayerAnimState
import com.android.nafijrahaman.tepantor.game.RunPhase
import com.android.nafijrahaman.tepantor.game.RunResult
import com.android.nafijrahaman.tepantor.game.audio.AudioContextResolver
import com.android.nafijrahaman.tepantor.game.audio.AudioEnvironment
import com.android.nafijrahaman.tepantor.game.collision.CollisionSystem
import com.android.nafijrahaman.tepantor.game.entities.CollectibleEntity
import com.android.nafijrahaman.tepantor.game.entities.CollectibleKind
import com.android.nafijrahaman.tepantor.game.entities.ObstacleEntity
import com.android.nafijrahaman.tepantor.game.entities.ObstacleKind
import com.android.nafijrahaman.tepantor.game.input.InputController
import com.android.nafijrahaman.tepantor.game.wildlife.EagleState
import com.android.nafijrahaman.tepantor.game.world.EnvironmentSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEnginePhysicsAndGameplayTest {

    @Test
    fun `player moves forward at calmer relaxed pace with distance-synced stride`() {
        val engine = GameEngine()
        engine.startRunImmediateForTest(WorldId.GOLDEN_DUNES, GameMode.ENDLESS, null, emptySet(), seed = 42L)
        val startX = engine.player.x
        assertTrue("Golden Dunes starting speed should feel calm (<= 4.6 m/s)", engine.player.vx <= 4.6f)

        repeat(45) { engine.stepFixedForTest() }

        assertTrue("Player should advance smoothly forward", engine.player.x > startX + 2.5f)
        assertTrue("Player should remain on ground without jumping", engine.player.onGround)
        assertTrue("Stride distance should advance proportionally with distance run", engine.player.strideDistance > 2.0f)
        assertTrue(
            "Grounded player anim state should be RUNNING or SLIDING",
            engine.player.animState == PlayerAnimState.RUNNING || engine.player.animState == PlayerAnimState.SLIDING
        )
        assertTrue("Distance and score should increase", engine.distanceMeters > 0 && engine.score > 0)
    }

    @Test
    fun `character smoothly climbs, runs across flat top, and descends small and large rock formations without stalling`() {
        val engine = GameEngine()
        engine.startRunImmediateForTest(WorldId.GOLDEN_DUNES, GameMode.ENDLESS, null, emptySet(), seed = 101L)
        engine.obstacles.forEach { it.active = false }
        engine.terrain.gaps.forEach { it.active = false }
        engine.terrain.rockFormations.forEach { it.active = false }

        // Spawn a small rock formation followed consecutively by a large rock formation
        val startX = engine.player.x
        engine.terrain.rockFormations[0].spawn(
            startX = startX + 2.0f,
            rampUpWidth = 1.6f,
            plateauWidth = 2.6f,
            rampDownWidth = 1.6f,
            height = 0.72f
        )
        engine.terrain.rockFormations[1].spawn(
            startX = startX + 9.2f,
            rampUpWidth = 2.6f,
            plateauWidth = 4.2f,
            rampDownWidth = 2.4f,
            height = 1.65f
        )

        var prevX = engine.player.x
        var reachedSmallPlateau = false
        var reachedLargePlateau = false
        var descendedAfterLarge = false

        repeat(360) {
            engine.stepFixedForTest()
            assertEquals("Player must never crash while traversing rock formations", RunPhase.PLAYING, engine.runPhase)
            assertTrue("Player horizontal position must advance monotonically (no stuck/freeze)", engine.player.x > prevX + 0.02f)
            assertTrue("Player horizontal speed must never collapse to zero", engine.player.vx >= 2.2f)

            val baseH = engine.terrain.getBaseHeightAt(engine.player.x)
            if (engine.player.x in (startX + 3.8f)..(startX + 6.0f) && engine.player.y > baseH + 0.55f) {
                reachedSmallPlateau = true
            }
            if (engine.player.x in (startX + 12.2f)..(startX + 15.8f) && engine.player.y > baseH + 1.45f) {
                reachedLargePlateau = true
            }
            if (engine.player.x > startX + 19.0f && engine.player.onGround) {
                descendedAfterLarge = true
            }
            prevX = engine.player.x
        }

        assertTrue("Character must climb and run across small rock plateau", reachedSmallPlateau)
        assertTrue("Character must climb and run across large rock plateau", reachedLargePlateau)
        assertTrue("Character must descend cleanly back onto normal ground", descendedAfterLarge)
    }

    @Test
    fun `character lands on top of traversable obstacle, runs across top, and transitions smoothly back to ground`() {
        val engine = GameEngine()
        engine.startRunImmediateForTest(WorldId.GOLDEN_DUNES, GameMode.ENDLESS, null, emptySet(), seed = 202L)
        engine.obstacles.forEach { it.active = false }
        engine.terrain.gaps.forEach { it.active = false }
        engine.terrain.rockFormations.forEach { it.active = false }

        val obsX = engine.player.x + 3.0f
        val baseY = engine.terrain.getSurfaceHeightAt(obsX)
        engine.obstacles[0].spawn(
            kind = ObstacleKind.RUIN_PILLAR,
            x = obsX,
            y = baseY,
            width = 2.8f,
            height = 1.1f
        )

        // Position player descending onto the flat top of the ruin pillar
        engine.player.x = obsX - 1.1f
        engine.player.y = baseY + 1.45f
        engine.player.vy = -2.2f
        engine.player.onGround = false

        var stoodOnObstacleTop = false
        var returnedToGround = false
        var prevX = engine.player.x

        repeat(140) {
            engine.stepFixedForTest()
            assertEquals("Landing on traversable obstacle top must not crash", RunPhase.PLAYING, engine.runPhase)
            assertTrue("Player must keep advancing smoothly across obstacle top", engine.player.x > prevX + 0.02f)

            if (engine.player.x in (obsX - 0.9f)..(obsX + 0.9f) &&
                engine.player.onGround &&
                engine.player.y >= baseY + 0.95f
            ) {
                stoodOnObstacleTop = true
            }
            if (stoodOnObstacleTop && engine.player.x > obsX + 2.2f && engine.player.onGround) {
                returnedToGround = true
            }
            prevX = engine.player.x
        }

        assertTrue("Character must remain supported while running across obstacle top", stoodOnObstacleTop)
        assertTrue("Character must drop and land cleanly back on flat ground after leaving obstacle", returnedToGround)
    }

    @Test
    fun `varying frame rates maintain smooth rock traversal with zero stalling`() {
        val frameDeltas = floatArrayOf(1f / 30f, 1f / 60f, 1f / 120f, 0.04f, 0.008f)
        val engine = GameEngine()
        engine.startRunImmediateForTest(WorldId.GOLDEN_DUNES, GameMode.ENDLESS, null, emptySet(), seed = 303L)
        engine.obstacles.forEach { it.active = false }
        engine.terrain.gaps.forEach { it.active = false }
        engine.terrain.rockFormations[0].spawn(
            startX = engine.player.x + 1.5f,
            rampUpWidth = 2.0f,
            plateauWidth = 3.0f,
            rampDownWidth = 2.0f,
            height = 1.2f
        )

        val startX = engine.player.x
        for (i in 0 until 180) {
            val dt = frameDeltas[i % frameDeltas.size]
            engine.update(dt)
            assertEquals(RunPhase.PLAYING, engine.runPhase)
        }
        assertTrue("Character must traverse completely across rock under variable frame timing", engine.player.x > startX + 12f)
    }

    @Test
    fun `eagle companion transitions cleanly across perched, look-around, takeoff, flying, away, returning, and landing`() {
        val engine = GameEngine()
        engine.startRunImmediateForTest(WorldId.GOLDEN_DUNES, GameMode.ENDLESS, null, emptySet(), seed = 404L)
        engine.obstacles.forEach { it.active = false }
        engine.terrain.gaps.forEach { it.active = false }

        // Starts perched on shoulder
        assertEquals(EagleState.PERCHED_IDLE, engine.eagle.state)
        assertTrue("Perched eagle tracks shoulder anchor", kotlin.math.abs(engine.eagle.x - engine.player.shoulderWorldX) < 0.25f)

        // Force look-around and verify expressive head scanning while staying perched
        engine.eagle.forceStateForTest(EagleState.PERCHED_LOOK_AROUND, engine.player)
        repeat(40) { engine.stepFixedForTest() }
        assertEquals(EagleState.PERCHED_LOOK_AROUND, engine.eagle.state)
        assertTrue("Perched eagle stays synced with moving shoulder", kotlin.math.abs(engine.eagle.x - engine.player.shoulderWorldX) < 0.35f)

        // Trigger jump -> eagle takes off gracefully
        engine.input.setHoldStateForTesting(jumpPressed = true, jumpHeld = true)
        engine.stepFixedForTest()
        engine.input.setHoldStateForTesting(jumpPressed = false, jumpHeld = false)
        assertEquals("Eagle must take off when Traveler leaps high", EagleState.TAKEOFF, engine.eagle.state)

        // Advance past takeoff into FLYING_ALONGSIDE
        repeat(70) { engine.stepFixedForTest() }
        assertEquals(EagleState.FLYING_ALONGSIDE, engine.eagle.state)
        assertTrue("Wings should be open in flight", engine.eagle.wingOpenAmount > 0.8f)

        // Transition FLYING_AWAY -> RETURNING -> LANDING -> PERCHED_IDLE
        engine.eagle.forceStateForTest(EagleState.FLYING_AWAY, engine.player)
        repeat(30) { engine.stepFixedForTest() }
        assertEquals(EagleState.FLYING_AWAY, engine.eagle.state)

        engine.eagle.forceStateForTest(EagleState.RETURNING, engine.player)
        repeat(20) { engine.stepFixedForTest() }
        assertTrue(
            "Eagle should return or transition into alongside/landing",
            engine.eagle.state in setOf(EagleState.RETURNING, EagleState.FLYING_ALONGSIDE, EagleState.LANDING)
        )

        // Land safely when player is calm on ground
        engine.player.onGround = true
        engine.player.rotationDeg = 0f
        engine.eagle.forceStateForTest(EagleState.LANDING, engine.player)
        repeat(160) { engine.stepFixedForTest() }
        assertTrue(
            "Eagle should smoothly perch back on shoulder",
            engine.eagle.state == EagleState.PERCHED_IDLE || engine.eagle.state == EagleState.PERCHED_LOOK_AROUND
        )
    }

    @Test
    fun `fast sub-frame touch tap and touch cancel work reliably without stuck input`() {
        var firstJumpFired = false
        val engine = GameEngine(onFirstJumpPerformed = { firstJumpFired = true })
        engine.startRunImmediateForTest(WorldId.GOLDEN_DUNES, GameMode.ENDLESS, null, emptySet(), seed = 42L)

        // Simulate an ultra-fast 4ms finger tap (DOWN + UP before the next simulation tick)
        val now = System.nanoTime()
        engine.input.onTouchDown(pointerId = 0, x = 640f, y = 360f, viewWidth = 1280f, timestampNanos = now - 4_000_000L)
        engine.input.onTouchUp(pointerId = 0, timestampNanos = now)

        engine.stepFixedForTest()

        assertFalse("Sub-frame tap must launch player immediately on the very next physics step", engine.player.onGround)
        assertTrue("Jump takeoff velocity must be positive", engine.player.vy > 7.5f)
        assertEquals(PlayerAnimState.JUMPING, engine.player.animState)
        assertTrue("First jump callback should fire to hide onboarding hint", firstJumpFired)

        // Simulate touch cancel while holding -> must clear all active holds cleanly
        engine.input.onTouchDown(pointerId = 1, x = 200f, y = 360f, viewWidth = 1280f, timestampNanos = now + 1_000_000L)
        engine.input.clearAll()
        val snap = InputController.InputFrame()
        engine.input.consumeFrame(snap)
        assertFalse("Touch cancel must clear jumpHeld", snap.jumpHeld)
        assertFalse("Touch cancel must clear backflipHeld", snap.backflipHeld)
        assertFalse("Touch cancel must clear glideHeld", snap.glideHeld)
    }

    @Test
    fun `jump launches player upward and gravity returns player to safe landing`() {
        val engine = GameEngine()
        engine.startRunImmediateForTest(WorldId.GOLDEN_DUNES, GameMode.ENDLESS, null, emptySet(), seed = 42L)

        engine.input.setHoldStateForTesting(jumpPressed = true, jumpHeld = false)
        engine.stepFixedForTest()

        assertFalse("Player should become airborne after jump", engine.player.onGround)
        assertTrue("Vertical velocity should be positive on takeoff", engine.player.vy > 7.5f)
        assertEquals(PlayerAnimState.JUMPING, engine.player.animState)

        engine.input.setHoldStateForTesting(jumpPressed = false, jumpHeld = false)
        var peakVyNeg = false
        var landed = false
        repeat(120) {
            engine.stepFixedForTest()
            if (engine.player.vy < -1f) peakVyNeg = true
            if (engine.player.onGround && peakVyNeg) landed = true
        }
        assertTrue("Gravity must pull player downward", peakVyNeg)
        assertTrue("Player should land cleanly on terrain", landed)
    }

    @Test
    fun `aerial flip awards trick score and increases combo multiplier on clean landing`() {
        val engine = GameEngine()
        engine.startRunImmediateForTest(WorldId.GOLDEN_DUNES, GameMode.ENDLESS, null, emptySet(), seed = 101L)
        engine.obstacles.forEach { it.active = false }
        engine.terrain.gaps.forEach { it.active = false }

        engine.player.onGround = false
        engine.player.y = engine.terrain.getSurfaceHeightAt(engine.player.x) + 1.2f
        engine.player.vy = 13.5f
        engine.player.airborneTime = 0.2f

        engine.input.setHoldStateForTesting(jumpPressed = false, jumpHeld = false, backflipHeld = true)
        var flipRegistered = false
        repeat(80) {
            engine.stepFixedForTest()
            if (engine.player.flipsThisAirborne >= 1 && !flipRegistered) {
                flipRegistered = true
                engine.input.setHoldStateForTesting(jumpPressed = false, jumpHeld = false, backflipHeld = false)
                engine.player.rotationDeg = engine.player.slopeAngleDeg
            }
        }
        repeat(140) {
            if (!engine.player.onGround) engine.stepFixedForTest()
        }

        assertTrue("Flip must register from real hold input in mid-air", flipRegistered)
        assertTrue("Landed flip count must increment", engine.flipsLanded >= 1)
        assertTrue("Combo multiplier must increase", engine.comboMultiplier >= 2)
        assertTrue("Score must include trick bonus", engine.score >= GameConfig.BASE_FLIP_SCORE)
    }

    @Test
    fun `glide slows descent and accumulates glide seconds when unlocked`() {
        val engine = GameEngine()
        engine.startRunImmediateForTest(
            WorldId.GOLDEN_DUNES,
            GameMode.ENDLESS,
            null,
            abilities = setOf(AbilityType.GLIDE),
            seed = 77L
        )
        engine.obstacles.forEach { it.active = false }
        engine.player.onGround = false
        engine.player.y = engine.terrain.getSurfaceHeightAt(engine.player.x) + 6.0f
        engine.player.vy = -4.5f

        engine.input.setHoldStateForTesting(jumpPressed = false, jumpHeld = false, backflipHeld = false, glideHeld = true)
        repeat(30) { engine.stepFixedForTest() }

        assertTrue("Player should enter gliding state", engine.player.isGliding)
        assertEquals(PlayerAnimState.GLIDING, engine.player.animState)
        assertTrue("Glide velocity should be capped softly", engine.player.vy >= GameConfig.GLIDE_MAX_FALL_SPEED - 0.1f)
        assertTrue("Glide seconds should accumulate", engine.player.glideAccumulatedSeconds > 0.3f)
    }

    @Test
    fun `collision system resolves step-over, ride-top, crash, magnetism, and landing angles accurately`() {
        val engine = GameEngine()
        engine.startRunImmediateForTest(WorldId.GOLDEN_DUNES, GameMode.ENDLESS, null, setOf(AbilityType.MAGNET), seed = 10L)

        // Small traversable desert rock: steps smoothly over instead of crashing
        val smallRock = ObstacleEntity().apply {
            spawn(ObstacleKind.DESERT_ROCK, engine.player.x, engine.player.y, 1.0f, 0.55f)
        }
        val stepResult = CollisionSystem.resolvePlayerObstacleContact(engine.player, engine.player.y, smallRock)
        assertTrue("Small rock should resolve as StepOver", stepResult is CollisionSystem.ObstacleContact.StepOver)

        // Tall crystal spike at body center: fatal crash
        val tallSpike = ObstacleEntity().apply {
            spawn(ObstacleKind.CRYSTAL_SPIKE, engine.player.x, engine.player.y, 1.0f, 1.4f)
        }
        assertTrue("Overlapping spike must crash", CollisionSystem.checkPlayerObstacleHit(engine.player, tallSpike))

        tallSpike.x = engine.player.x + 5.0f
        assertFalse("Distant obstacle must not register hit", CollisionSystem.checkPlayerObstacleHit(engine.player, tallSpike))

        val col = CollectibleEntity().apply {
            spawn(CollectibleKind.ENERGY_FRAGMENT, engine.player.x + 2.5f, engine.player.y + 0.6f)
        }
        val initialX = col.x
        CollisionSystem.applyMagnetism(engine.player, col, GameConfig.FIXED_DT, magnetUnlocked = true)
        assertTrue("Magnetism must pull nearby collectible toward player", col.x < initialX)

        assertEquals(CollisionSystem.LandingEvaluation.PERFECT, CollisionSystem.evaluateLanding(10f, 0f))
        assertEquals(CollisionSystem.LandingEvaluation.SAFE, CollisionSystem.evaluateLanding(45f, 0f))
        assertEquals(CollisionSystem.LandingEvaluation.CRASH, CollisionSystem.evaluateLanding(165f, 0f))
    }

    @Test
    fun `energy boost smashes breakable obstacle instead of crashing`() {
        var ended: RunResult? = null
        val engine = GameEngine(onRunEnded = { ended = it })
        engine.startRunImmediateForTest(
            WorldId.GOLDEN_DUNES,
            GameMode.ENDLESS,
            null,
            abilities = setOf(AbilityType.ENERGY_BOOST),
            seed = 12L
        )
        engine.obstacles.forEach { it.active = false }
        engine.terrain.gaps.forEach { it.active = false }
        engine.player.energy = 80f

        engine.input.requestBoost()
        engine.stepFixedForTest()
        assertTrue("Boost timer should activate", engine.player.boostTimer > 0f)
        assertEquals(PlayerAnimState.BOOSTING, engine.player.animState)

        engine.obstacles[0].spawn(
            ObstacleKind.CRYSTAL_SPIKE,
            engine.player.x + 0.25f,
            engine.player.y,
            0.9f,
            1.1f,
            breakable = true
        )
        repeat(6) { engine.stepFixedForTest() }

        assertTrue("Obstacle should be smashed during boost", engine.obstacles[0].smashed)
        assertEquals("Player must keep playing after smashing obstacle", RunPhase.PLAYING, engine.runPhase)
        assertEquals(null, ended)
    }

    @Test
    fun `story mission completes automatically from real collectible events`() {
        var capturedResult: RunResult? = null
        val engine = GameEngine(onRunEnded = { capturedResult = it })
        val mission1 = MissionCatalog.byId("gd_mission_1")!!
        engine.startRunImmediateForTest(WorldId.GOLDEN_DUNES, GameMode.STORY_MISSION, mission1, emptySet(), seed = 99L)
        engine.obstacles.forEach { it.active = false }
        engine.terrain.gaps.forEach { it.active = false }

        for (i in 0 until 10) {
            engine.collectibles[i].spawn(
                CollectibleKind.ENERGY_FRAGMENT,
                engine.player.x + 0.5f + i * 0.6f,
                engine.terrain.getSurfaceHeightAt(engine.player.x + 0.5f + i * 0.6f) + 0.55f
            )
        }

        repeat(150) {
            if (engine.runPhase == RunPhase.PLAYING) engine.stepFixedForTest()
        }

        assertEquals(RunPhase.MISSION_COMPLETE, engine.runPhase)
        assertNotNull("RunResult callback should fire on mission completion", capturedResult)
        assertTrue("Mission should be marked completed", capturedResult!!.missionCompleted)
        assertTrue("Should have collected at least 10 fragments", engine.fragmentsCollected >= 10)
    }

    @Test
    fun `pause halts simulation cleanly and resume preserves current-run distance`() {
        val engine = GameEngine()
        engine.startRunImmediateForTest(WorldId.GOLDEN_DUNES, GameMode.ENDLESS, null, emptySet(), seed = 55L)
        repeat(35) { engine.stepFixedForTest() }

        engine.pause()
        val pausedX = engine.player.x
        val pausedDistance = engine.distanceMeters
        val pausedScore = engine.score
        assertEquals(RunPhase.PAUSED, engine.runPhase)

        repeat(30) { engine.update(GameConfig.FIXED_DT) }
        assertEquals("Position must not drift while paused", pausedX, engine.player.x, 0.0001f)
        assertEquals("Distance must remain preserved while paused", pausedDistance, engine.distanceMeters)
        assertEquals("Score must not change while paused", pausedScore, engine.score)

        engine.resume()
        assertEquals(RunPhase.PLAYING, engine.runPhase)
        repeat(20) { engine.stepFixedForTest() }
        assertTrue("Player must resume moving after unpause", engine.player.x > pausedX + 0.7f)
        assertTrue("Distance must continue increasing from paused value", engine.distanceMeters >= pausedDistance)
    }

    @Test
    fun `procedural segment recycling prevents unbounded object growth across long distances`() {
        val engine = GameEngine()
        engine.startRunImmediateForTest(WorldId.GOLDEN_DUNES, GameMode.ENDLESS, null, emptySet(), seed = 2026L)

        for (dist in 0..2600 step 25) {
            engine.segmentGenerator.ensureAhead(dist.toFloat() + 20f, difficulty = (dist / 2600f).coerceIn(0f, 1f), attractMode = false)
            engine.segmentGenerator.recycleBehind(dist.toFloat() - 25f)
        }

        assertTrue("Obstacles must stay within fixed pool capacity", engine.obstacles.count { it.active } <= GameConfig.MAX_OBSTACLES)
        assertTrue("Collectibles must stay within fixed pool capacity", engine.collectibles.count { it.active } <= GameConfig.MAX_COLLECTIBLES)
        assertTrue("Gaps must stay within fixed pool capacity", engine.terrain.gaps.count { it.active } <= GameConfig.MAX_GAPS)
        assertTrue("Rock formations must stay within fixed pool capacity", engine.terrain.rockFormations.count { it.active } <= GameConfig.MAX_ROCK_FORMATIONS)
        assertTrue("Generator should continuously produce content ahead", engine.segmentGenerator.generatedUntilX > 2600f)
    }

    @Test
    fun `wildlife pool remains bounded and perched birds take flight when approached`() {
        val engine = GameEngine()
        engine.startRunImmediateForTest(WorldId.GOLDEN_DUNES, GameMode.ENDLESS, null, emptySet(), seed = 777L)

        val bird = engine.wildlife.birds[0]
        bird.active = true
        bird.perched = true
        bird.scaredAway = false
        bird.x = engine.player.x + 3.0f
        bird.y = engine.player.y + 2.0f

        engine.wildlife.update(
            dt = 0.016f,
            worldId = WorldId.GOLDEN_DUNES,
            playerX = engine.player.x,
            cameraLeft = engine.camera.left,
            cameraRight = engine.camera.right,
            cameraTop = engine.camera.top,
            starOpacity = 0f,
            stormIntensity = 0f,
            terrain = engine.terrain,
            landmarks = engine.landmarks
        )

        assertFalse("Perched bird should take flight when player approaches", bird.perched)
        assertTrue("Bird should mark scaredAway and gain upward velocity", bird.scaredAway && bird.vy > 0f)
        assertTrue("Bird flutter audio cue should trigger", engine.wildlife.consumeBirdFlutter())
        assertTrue(engine.wildlife.birds.size == GameConfig.MAX_BIRDS)
        assertTrue(engine.wildlife.foxes.size == GameConfig.MAX_FOXES)
        assertTrue(engine.wildlife.owls.size == GameConfig.MAX_OWLS)
    }

    @Test
    fun `gradual storm progression builds smoothly and emits distant thunder cue`() {
        val env = EnvironmentSystem()
        val world = WorldCatalog.byId(WorldId.ENCHANTED_WILDS)
        env.reset(world, startPhase = TimeOfDayPhase.SUNSET, startWeather = WeatherType.STORM)

        var sawPeakStorm = false
        var sawThunder = false
        repeat(900) {
            env.update(dt = 0.05f, reducedMotion = false)
            if (env.stormIntensity > 0.75f && env.rainIntensity > 0.45f) sawPeakStorm = true
            if (env.consumeThunderCue()) sawThunder = true
        }

        assertTrue("Storm intensity and rain should build smoothly during storm weather", sawPeakStorm)
        assertTrue("Distant thunder cue should synchronize with storm peak", sawThunder)
    }

    @Test
    fun `audio context resolver enforces biome rules including zero jungle birds in desert`() {
        // Golden Dunes daytime: desert wind only, NO jungle birds, NO wolves, NO storm
        val desertDay = AudioContextResolver.resolveEnvironment(
            WorldId.GOLDEN_DUNES, TimeOfDayPhase.DAY, WeatherType.CLEAR, 0f, RunPhase.PLAYING
        )
        assertEquals(AudioEnvironment.DESERT_DAY, desertDay)
        val desertMix = AudioContextResolver.mixProfileFor(desertDay)
        assertFalse("Wolves must NEVER play in bright daytime desert", desertMix.wolvesAllowed)
        assertEquals("Jungle birds must NEVER play in open desert", 0f, desertMix.birdsWeight, 0.001f)
        assertEquals(0f, desertMix.stormWeight, 0.001f)
        assertTrue("Desert day should have gentle wind ambience", desertMix.windWeight > 0.2f)

        // Enchanted Wilds daytime: forest birds active
        val forestDay = AudioContextResolver.resolveEnvironment(
            WorldId.ENCHANTED_WILDS, TimeOfDayPhase.DAY, WeatherType.CLEAR, 0f, RunPhase.PLAYING
        )
        assertEquals(AudioEnvironment.FOREST_DAY, forestDay)
        val forestDayMix = AudioContextResolver.mixProfileFor(forestDay)
        assertTrue("Jungle birds should play in Enchanted Wilds daytime", forestDayMix.birdsWeight > 0.5f)
        assertFalse("Wolves must not play during daytime", forestDayMix.wolvesAllowed)

        // Enchanted Wilds night: mysterious forest allows rare distant wolves + night insects
        val mysteriousForest = AudioContextResolver.resolveEnvironment(
            WorldId.ENCHANTED_WILDS, TimeOfDayPhase.NIGHT, WeatherType.CLEAR, 0f, RunPhase.PLAYING
        )
        assertEquals(AudioEnvironment.MYSTERIOUS_FOREST, mysteriousForest)
        val forestNightMix = AudioContextResolver.mixProfileFor(mysteriousForest)
        assertTrue("Rare distant wolf calls allowed in mysterious forest night", forestNightMix.wolvesAllowed)
        assertTrue("Night insects should be active at night", forestNightMix.nightInsectsWeight > 0.5f)
        assertEquals(0f, forestNightMix.birdsWeight, 0.001f)

        // Storm weather: activates storm layer, silences birds/wolves
        val stormEnv = AudioContextResolver.resolveEnvironment(
            WorldId.ENCHANTED_WILDS, TimeOfDayPhase.NIGHT, WeatherType.STORM, 0.85f, RunPhase.PLAYING
        )
        assertEquals(AudioEnvironment.STORM, stormEnv)
        val stormMix = AudioContextResolver.mixProfileFor(stormEnv, 0.85f)
        assertTrue("Storm audio must scale up during storm", stormMix.stormWeight > 0.7f)
        assertFalse("Wolves must pause during storm", stormMix.wolvesAllowed)
        assertEquals(0f, stormMix.birdsWeight, 0.001f)
    }

    @Test
    fun `wav header inspector validates archived wav masters and runtime ogg assets`() {
        val assetDir = java.io.File("src/main/assets/audio").takeIf { it.exists() }
            ?: java.io.File("app/src/main/assets/audio")
        assertTrue("Expected runtime audio assets directory to exist", assetDir.exists())

        val mastersDir = java.io.File("../audio_masters").takeIf { it.exists() }
            ?: java.io.File("audio_masters")
        assertTrue("Expected archived WAV masters directory outside app/src/main/assets/", mastersDir.exists())

        val birdsInfo = java.io.File(mastersDir, "birds-in-the-jungle.wav").inputStream().use {
            com.android.nafijrahaman.tepantor.game.audio.AmbientAudioController.parseWavHeader(it)
        }
        assertNotNull("birds-in-the-jungle.wav master header must parse", birdsInfo)
        assertFalse(
            "24-bit WAVE_FORMAT_EXTENSIBLE must bypass native MediaPlayer to avoid error (1, -2147483648)",
            birdsInfo!!.isMediaPlayerSafePcm16
        )
        assertTrue("birds-in-the-jungle.wav must be stream-decodable by AudioTrack fallback", birdsInfo.isStreamDecodable)

        val pcm16Masters = listOf(
            "evil-storm.wav",
            "night-forest-with--insects.wav",
            "wind-blowing-ambience.wav",
            "wolves-at-scary-forest.wav"
        )
        for (name in pcm16Masters) {
            val info = java.io.File(mastersDir, name).inputStream().use {
                com.android.nafijrahaman.tepantor.game.audio.AmbientAudioController.parseWavHeader(it)
            }
            assertNotNull("$name master header must parse", info)
            assertTrue("$name master should be standard 16-bit PCM", info!!.isMediaPlayerSafePcm16)
        }

        // Verify runtime assets are high-bitrate Ogg Vorbis + untouched background.mp3 with ZERO WAV files packaged
        val runtimeWavFiles = assetDir.listFiles { f -> f.extension.equals("wav", ignoreCase = true) }.orEmpty()
        assertEquals("Zero master WAV files should be packaged inside runtime assets/audio", 0, runtimeWavFiles.size)
        assertTrue("background.mp3 must remain intact", java.io.File(assetDir, "background.mp3").length() > 1_000_000L)

        val expectedOggs = listOf(
            "birds-in-the-jungle.ogg",
            "evil-storm.ogg",
            "night-forest-with--insects.ogg",
            "wind-blowing-ambience.ogg",
            "wolves-at-scary-forest.ogg"
        )
        for (ogg in expectedOggs) {
            val file = java.io.File(assetDir, ogg)
            assertTrue("$ogg must exist in assets/audio", file.exists() && file.length() > 100_000L)
            val magic = ByteArray(4)
            file.inputStream().use { it.read(magic) }
            assertEquals("OggS", String(magic, Charsets.US_ASCII))
        }
    }

    @Test
    fun `adaptive graphics controller scales smoothly with hysteresis and honors manual overrides`() {
        assertEquals(
            com.android.nafijrahaman.tepantor.data.models.GraphicsQuality.LOW,
            com.android.nafijrahaman.tepantor.game.rendering.AdaptiveGraphicsController.detectInitialAutoTier(maxHeapMb = 96L, cpuCores = 2)
        )
        assertEquals(
            com.android.nafijrahaman.tepantor.data.models.GraphicsQuality.MEDIUM,
            com.android.nafijrahaman.tepantor.game.rendering.AdaptiveGraphicsController.detectInitialAutoTier(maxHeapMb = 192L, cpuCores = 4)
        )
        assertEquals(
            com.android.nafijrahaman.tepantor.data.models.GraphicsQuality.HIGH,
            com.android.nafijrahaman.tepantor.game.rendering.AdaptiveGraphicsController.detectInitialAutoTier(maxHeapMb = 512L, cpuCores = 8)
        )

        val controller = com.android.nafijrahaman.tepantor.game.rendering.AdaptiveGraphicsController(
            initialAutoTier = com.android.nafijrahaman.tepantor.data.models.GraphicsQuality.HIGH
        )
        // Sustained low FPS (< 44) for > 2.5s steps down HIGH -> MEDIUM -> LOW
        repeat(30) {
            controller.update(com.android.nafijrahaman.tepantor.data.models.GraphicsQuality.AUTO, measuredFps = 34, dt = 0.1f)
        }
        assertEquals(com.android.nafijrahaman.tepantor.data.models.GraphicsQuality.MEDIUM, controller.effectiveQuality)

        repeat(30) {
            controller.update(com.android.nafijrahaman.tepantor.data.models.GraphicsQuality.AUTO, measuredFps = 30, dt = 0.1f)
        }
        assertEquals(com.android.nafijrahaman.tepantor.data.models.GraphicsQuality.LOW, controller.effectiveQuality)

        // Sustained 60 FPS (>= 56) for > 5.0s steps back up LOW -> MEDIUM
        repeat(55) {
            controller.update(com.android.nafijrahaman.tepantor.data.models.GraphicsQuality.AUTO, measuredFps = 60, dt = 0.1f)
        }
        assertEquals(com.android.nafijrahaman.tepantor.data.models.GraphicsQuality.MEDIUM, controller.effectiveQuality)

        // Explicit manual override applies immediately
        assertEquals(
            com.android.nafijrahaman.tepantor.data.models.GraphicsQuality.HIGH,
            controller.update(com.android.nafijrahaman.tepantor.data.models.GraphicsQuality.HIGH, measuredFps = 30, dt = 0.1f)
        )
    }

    @Test
    fun `frozen peaks snow weather builds snow intensity and routes cleanly to alpine wind without jungle birds`() {
        val env = EnvironmentSystem()
        val frozenPeaks = WorldCatalog.byId(WorldId.NEON_FRONTIER)
        assertEquals("Frozen Peaks", frozenPeaks.englishName)
        env.reset(frozenPeaks, startPhase = TimeOfDayPhase.DAY, startWeather = WeatherType.SNOW)
        repeat(40) { env.update(dt = 0.1f, reducedMotion = false) }
        assertTrue("Snow weather should maintain high snowIntensity", env.snowIntensity > 0.7f)

        val snowAudioEnv = AudioContextResolver.resolveEnvironment(
            WorldId.NEON_FRONTIER, TimeOfDayPhase.DAY, WeatherType.SNOW, 0f, RunPhase.PLAYING
        )
        assertEquals(AudioEnvironment.WINDY, snowAudioEnv)
        val mix = AudioContextResolver.mixProfileFor(snowAudioEnv)
        assertTrue("Snowy Frozen Peaks should play crisp wind ambience", mix.windWeight > 0.6f)
        assertEquals("Jungle birds must never play in snowy Frozen Peaks", 0f, mix.birdsWeight, 0.001f)
        assertFalse("Wolves must not play during daytime Frozen Peaks", mix.wolvesAllowed)
    }
}


