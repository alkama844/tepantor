package com.android.nafijrahaman.tepantor

import com.android.nafijrahaman.tepantor.data.models.AppLanguage
import com.android.nafijrahaman.tepantor.data.models.GameMode
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.AudioCue
import com.android.nafijrahaman.tepantor.game.GameEngine
import com.android.nafijrahaman.tepantor.game.RunPhase
import com.android.nafijrahaman.tepantor.game.RunResult
import com.android.nafijrahaman.tepantor.game.audio.AudioAssetRegistry
import com.android.nafijrahaman.tepantor.game.entities.CollectibleKind
import com.android.nafijrahaman.tepantor.game.entities.ObstacleCategory
import com.android.nafijrahaman.tepantor.game.entities.ObstacleKind
import com.android.nafijrahaman.tepantor.game.powers.CollisionDefenseResult
import com.android.nafijrahaman.tepantor.game.powers.MagicalPowerConfig
import com.android.nafijrahaman.tepantor.game.powers.MagicalPowerManager
import com.android.nafijrahaman.tepantor.game.powers.MagicalPowerType
import com.android.nafijrahaman.tepantor.game.world.DifficultyProgression
import com.android.nafijrahaman.tepantor.game.world.WorldTransitionManager
import com.android.nafijrahaman.tepantor.game.world.WorldTransitionPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class Version2SystemsTest {

    private fun createCleanEngine(
        worldId: WorldId = WorldId.GOLDEN_DUNES,
        unlockedWorlds: Set<WorldId> = setOf(worldId),
        onAudioCue: (AudioCue) -> Unit = {},
        onRunEnded: (RunResult) -> Unit = {}
    ): GameEngine {
        val engine = GameEngine(
            onAudioCue = onAudioCue,
            unlockedWorldsProvider = { unlockedWorlds },
            onRunEnded = onRunEnded
        )
        engine.startRunImmediateForTest(worldId, GameMode.ENDLESS, null, emptySet(), seed = 9001L)
        engine.obstacles.forEach { it.active = false }
        engine.collectibles.forEach { it.active = false }
        engine.terrain.gaps.forEach { it.active = false }
        engine.terrain.rockFormations.forEach { it.active = false }
        return engine
    }

    @Test
    fun `all six Bengali folklore magical powers auto-activate immediately on pickup with EN and BN names`() {
        assertEquals(6, MagicalPowerType.entries.size)
        for (power in MagicalPowerType.entries) {
            assertTrue(power.displayName(AppLanguage.ENGLISH).isNotBlank())
            assertTrue(power.displayName(AppLanguage.BENGALI).isNotBlank())

            val cues = mutableListOf<AudioCue>()
            val engine = createCleanEngine(onAudioCue = { cues.add(it) })
            val pickupX = engine.player.x + 1.2f
            val pickupY = engine.terrain.getSurfaceHeightAt(pickupX) + 0.65f
            engine.collectibles[0].spawn(CollectibleKind.MAGICAL_POWER, pickupX, pickupY, power)

            repeat(35) { engine.stepFixedForTest() }

            assertTrue("Power orb $power should be collected", engine.collectibles[0].collected)
            assertTrue("Power $power must auto-activate on pickup without manual button", engine.powerManager.isActive(power))
            assertEquals(1, engine.powerManager.powersCollectedThisRun)
            assertTrue("Collecting $power should emit POWER_COLLECT cue", AudioCue.POWER_COLLECT in cues)
        }
    }

    @Test
    fun `duplicate magical power pickup refreshes timed duration and caps one-use charges at one`() {
        val mgr = MagicalPowerManager()

        // Timed power refresh (never stacks above durationSeconds)
        mgr.activate(MagicalPowerType.WIND_SPIRIT, 0f, 0f, 5f)
        repeat(180) { mgr.update(1f / 60f, 0f, 0f, 5f) } // ~3 seconds elapsed
        val midRemaining = mgr.remainingSeconds(MagicalPowerType.WIND_SPIRIT)
        assertTrue(midRemaining < MagicalPowerConfig.WIND_SPIRIT_DURATION - 2.0f)

        mgr.activate(MagicalPowerType.WIND_SPIRIT, 0f, 0f, 5f)
        assertEquals(
            "Duplicate timed power must refresh to full duration, never stack",
            MagicalPowerConfig.WIND_SPIRIT_DURATION,
            mgr.remainingSeconds(MagicalPowerType.WIND_SPIRIT),
            0.01f
        )

        // One-use charge powers cap strictly at 1 (never stack unlimited charges)
        mgr.activate(MagicalPowerType.GOLDEN_TALISMAN, 0f, 0f, 5f)
        mgr.activate(MagicalPowerType.GOLDEN_TALISMAN, 0f, 0f, 5f)
        assertEquals(1, mgr.chargesFor(MagicalPowerType.GOLDEN_TALISMAN))

        mgr.activate(MagicalPowerType.PHOENIX_FEATHER, 0f, 0f, 5f)
        mgr.activate(MagicalPowerType.PHOENIX_FEATHER, 0f, 0f, 5f)
        assertEquals(1, mgr.chargesFor(MagicalPowerType.PHOENIX_FEATHER))
    }

    @Test
    fun `collision defense priority deterministically consumes Golden Talisman, then Forest Blessing shield, then Phoenix Feather`() {
        val mgr = MagicalPowerManager()
        mgr.activate(MagicalPowerType.GOLDEN_TALISMAN, 0f, 0f, 5f)
        mgr.activate(MagicalPowerType.FOREST_BLESSING, 0f, 0f, 5f)
        mgr.activate(MagicalPowerType.PHOENIX_FEATHER, 0f, 0f, 5f)

        // Hit 1 -> Golden Talisman absorbs first
        assertEquals(CollisionDefenseResult.TALISMAN_ABSORBED, mgr.resolveCollisionDefense(isFatalFall = false))
        assertFalse(mgr.hasGoldenTalisman())
        assertTrue(mgr.hasForestShieldCharge())
        assertTrue(mgr.hasPhoenixFeather())

        // During brief invulnerability window -> INVULNERABLE (no extra charge burned)
        assertEquals(CollisionDefenseResult.INVULNERABLE, mgr.resolveCollisionDefense(isFatalFall = false))

        // Wait for invulnerability window to clear
        repeat(60) { mgr.update(1f / 60f, 0f, 0f, 5f) }

        // Hit 2 -> Forest Blessing limited shield absorbs second
        assertEquals(CollisionDefenseResult.FOREST_SHIELD_ABSORBED, mgr.resolveCollisionDefense(isFatalFall = false))
        assertFalse(mgr.hasForestShieldCharge())
        assertTrue(mgr.hasPhoenixFeather())

        repeat(60) { mgr.update(1f / 60f, 0f, 0f, 5f) }

        // Hit 3 -> Phoenix Feather triggers emergency recovery third
        assertEquals(CollisionDefenseResult.PHOENIX_REVIVE, mgr.resolveCollisionDefense(isFatalFall = false))
        assertFalse(mgr.hasPhoenixFeather())

        // Wait for Phoenix recovery window to clear
        repeat(120) { mgr.update(1f / 60f, 0f, 0f, 5f) }

        // Hit 4 -> No protection left -> NONE (Game Over)
        assertEquals(CollisionDefenseResult.NONE, mgr.resolveCollisionDefense(isFatalFall = false))
    }

    @Test
    fun `Golden Talisman absorbs one obstacle collision in engine and second unprotected hit ends run`() {
        var endedResult: RunResult? = null
        val engine = createCleanEngine(onRunEnded = { endedResult = it })

        // Activate Golden Talisman via orb pickup
        val orbX = engine.player.x + 1.0f
        engine.collectibles[0].spawn(
            CollectibleKind.MAGICAL_POWER,
            orbX,
            engine.terrain.getSurfaceHeightAt(orbX) + 0.6f,
            MagicalPowerType.GOLDEN_TALISMAN
        )
        // First hazard immediately after orb (absorbed by Golden Talisman)
        val haz1X = orbX + 2.5f
        engine.obstacles[0].spawn(
            ObstacleKind.CRYSTAL_SPIKE,
            haz1X,
            engine.terrain.getSurfaceHeightAt(haz1X),
            0.9f,
            1.15f
        )
        // Second hazard well after invulnerability window expires -> fatal Game Over
        val haz2X = haz1X + 9.0f
        engine.obstacles[1].spawn(
            ObstacleKind.CRYSTAL_SPIKE,
            haz2X,
            engine.terrain.getSurfaceHeightAt(haz2X),
            0.9f,
            1.15f
        )

        var survivedFirstHit = false
        repeat(260) {
            engine.stepFixedForTest()
            if (engine.obstacles[0].smashed && engine.runPhase == RunPhase.PLAYING) {
                survivedFirstHit = true
            }
            if (engine.runPhase == RunPhase.GAME_OVER) return@repeat
        }

        assertTrue("Golden Talisman should absorb first hazard collision", survivedFirstHit)
        assertFalse("Golden Talisman charge should be consumed", engine.powerManager.hasGoldenTalisman())
        assertEquals("Second unprotected hit should trigger Game Over", RunPhase.GAME_OVER, engine.runPhase)
        assertNotNull(endedResult)
        assertEquals(1, endedResult!!.powersCollected)
    }

    @Test
    fun `Forest Blessing attracts collectibles only, never pulls obstacles, and expires shield when timer ends`() {
        val engine = createCleanEngine()
        val startX = engine.player.x

        // Activate Forest Blessing directly via pickup
        engine.collectibles[0].spawn(
            CollectibleKind.MAGICAL_POWER,
            startX + 0.8f,
            engine.terrain.getSurfaceHeightAt(startX + 0.8f) + 0.6f,
            MagicalPowerType.FOREST_BLESSING
        )
        // High collectible well out of normal reach (should be pulled in by Forest Blessing magnetism)
        val fragX = startX + 4.5f
        val fragStartY = engine.terrain.getSurfaceHeightAt(fragX) + 3.4f
        engine.collectibles[1].spawn(CollectibleKind.ENERGY_FRAGMENT, fragX, fragStartY)

        // Obstacle nearby (must NEVER be pulled toward player)
        val obsX = startX + 5.8f
        val obsY = engine.terrain.getSurfaceHeightAt(obsX)
        engine.obstacles[0].spawn(ObstacleKind.THORN_BUSH, obsX, obsY, 0.9f, 0.9f)

        repeat(70) { engine.stepFixedForTest() }

        assertTrue("Forest Blessing should be active", engine.powerManager.isForestBlessingActive())
        assertEquals("Obstacles must NEVER be pulled by Forest Blessing", obsX, engine.obstacles[0].x, 0.001f)
        assertTrue(
            "Collectible should be magnetized closer or collected",
            engine.collectibles[1].collected || engine.collectibles[1].y < fragStartY - 0.3f
        )

        // Let Forest Blessing expire completely (> 8.0s)
        engine.obstacles[0].active = false
        repeat(520) { engine.stepFixedForTest() }
        assertFalse("Forest Blessing should expire", engine.powerManager.isForestBlessingActive())
        assertFalse("Forest Blessing shield charge must clear upon expiration", engine.powerManager.hasForestShieldCharge())
    }

    @Test
    fun `Flying Carpet hovers cleanly over ground hazards and returns safely to ground physics after expiration`() {
        val engine = createCleanEngine()
        val startX = engine.player.x

        engine.collectibles[0].spawn(
            CollectibleKind.MAGICAL_POWER,
            startX + 0.9f,
            engine.terrain.getSurfaceHeightAt(startX + 0.9f) + 0.6f,
            MagicalPowerType.FLYING_CARPET
        )
        // Place ground spikes and a gap along the carpet path
        val spikeX = startX + 7.5f
        engine.obstacles[0].spawn(
            ObstacleKind.CRYSTAL_SPIKE,
            spikeX,
            engine.terrain.getSurfaceHeightAt(spikeX),
            0.9f,
            1.2f
        )
        engine.terrain.gaps[0].spawn(startX + 12.0f, startX + 16.0f)

        var hoveredHigh = false
        repeat(300) {
            engine.stepFixedForTest()
            assertEquals("Flying Carpet must safely clear ground obstacles and chasms", RunPhase.PLAYING, engine.runPhase)
            if (engine.powerManager.isFlyingCarpetActive()) {
                val baseH = engine.terrain.getSurfaceHeightAt(engine.player.x)
                if (engine.player.y > baseH + 1.5f) {
                    hoveredHigh = true
                }
            }
        }
        assertTrue("Player must hover visibly above ground while on Flying Carpet", hoveredHigh)

        // Advance until carpet expires (>7s total) and player lands smoothly back on terrain
        engine.obstacles.forEach { it.active = false }
        engine.terrain.gaps.forEach { it.active = false }
        repeat(260) { engine.stepFixedForTest() }

        assertFalse("Flying Carpet should expire after configured duration", engine.powerManager.isFlyingCarpetActive())
        assertEquals("Player must remain alive after soft carpet descent", RunPhase.PLAYING, engine.runPhase)
        assertTrue("Player must return cleanly to grounded physics", engine.player.onGround)
    }

    @Test
    fun `Wind Spirit boosts speed while strictly enforcing global speed cap`() {
        val engine = createCleanEngine()
        val baseSpeedBefore = engine.player.vx

        engine.collectibles[0].spawn(
            CollectibleKind.MAGICAL_POWER,
            engine.player.x + 0.8f,
            engine.terrain.getSurfaceHeightAt(engine.player.x + 0.8f) + 0.6f,
            MagicalPowerType.WIND_SPIRIT
        )

        var peakSpeed = 0f
        repeat(120) {
            engine.stepFixedForTest()
            if (engine.player.vx > peakSpeed) peakSpeed = engine.player.vx
            assertTrue(
                "Speed (${engine.player.vx}) must NEVER exceed GLOBAL_MAX_SPEED (${DifficultyProgression.GLOBAL_MAX_SPEED})",
                engine.player.vx <= DifficultyProgression.GLOBAL_MAX_SPEED + 0.05f
            )
        }
        assertTrue("Wind Spirit should noticeably boost speed above base", peakSpeed > baseSpeedBefore + 0.7f)

        // Verify cap holds even at extreme distance (10,000m) + Wind Spirit + Solar Surge combined
        val extremeSpeed = DifficultyProgression.computeAuthoritativeTargetSpeed(
            runStartBaseSpeed = 5.0f,
            runMaxBaseSpeed = 9.0f,
            distanceMeters = 10_000,
            windSpiritActive = true,
            boostActive = true,
            terrainSpeedMultiplier = 1.0f
        )
        assertTrue(
            "Combined Wind Spirit + Solar Surge at 10,000m must still respect GLOBAL_MAX_SPEED",
            extremeSpeed <= DifficultyProgression.GLOBAL_MAX_SPEED + 0.001f
        )
    }

    @Test
    fun `Thunder Power emits forward lightning waves that destroy obstacles ahead idempotently without harming collectibles or terrain patches`() {
        val engine = createCleanEngine()
        val startX = engine.player.x

        engine.collectibles[0].spawn(
            CollectibleKind.MAGICAL_POWER,
            startX + 0.8f,
            engine.terrain.getSurfaceHeightAt(startX + 0.8f) + 0.6f,
            MagicalPowerType.THUNDER_POWER
        )
        // Eligible obstacle ahead -> must be destroyed by Thunder Wave
        val spikeX = startX + 7.2f
        engine.obstacles[0].spawn(
            ObstacleKind.CRYSTAL_SPIKE,
            spikeX,
            engine.terrain.getSurfaceHeightAt(spikeX),
            0.9f,
            1.15f
        )
        // Terrain patch ahead -> must NEVER be destroyed by lightning
        val pitX = startX + 9.0f
        engine.obstacles[1].spawn(
            ObstacleKind.SAND_PIT,
            pitX,
            engine.terrain.getSurfaceHeightAt(pitX),
            2.2f,
            0.22f,
            breakable = false
        )
        // Collectible ahead -> must NEVER be destroyed by lightning
        val fragX = startX + 8.5f
        engine.collectibles[1].spawn(
            CollectibleKind.ENERGY_FRAGMENT,
            fragX,
            engine.terrain.getSurfaceHeightAt(fragX) + 1.4f
        )

        repeat(75) { engine.stepFixedForTest() }

        assertTrue("Thunder Power should be active", engine.powerManager.isThunderPowerActive())
        assertTrue("Forward Thunder Wave must destroy eligible obstacle ahead", engine.obstacles[0].smashed)
        assertTrue("Terrain patch SAND_PIT must remain intact", engine.obstacles[1].active && !engine.obstacles[1].smashed)
        assertTrue("Collectible must never be destroyed by Thunder Wave", engine.collectibles[1].active)
        assertEquals(RunPhase.PLAYING, engine.runPhase)
    }

    @Test
    fun `Phoenix Feather rescues fatal obstacle collision AND rescues chasm fall once`() {
        // Case A: Rescues chasm fall
        val engineA = createCleanEngine()
        val startX = engineA.player.x
        engineA.collectibles[0].spawn(
            CollectibleKind.MAGICAL_POWER,
            startX + 0.8f,
            engineA.terrain.getSurfaceHeightAt(startX + 0.8f) + 0.6f,
            MagicalPowerType.PHOENIX_FEATHER
        )
        engineA.terrain.gaps[0].spawn(startX + 3.0f, startX + 8.0f)

        var revivedFromChasm = false
        repeat(240) {
            engineA.stepFixedForTest()
            if (engineA.powerManager.phoenixFlashTimer > 0f && engineA.runPhase == RunPhase.PLAYING) {
                revivedFromChasm = true
            }
        }
        assertTrue("Phoenix Feather must rescue player from fatal chasm fall", revivedFromChasm)
        assertFalse("Phoenix Feather charge must be consumed after chasm rescue", engineA.powerManager.hasPhoenixFeather())
        assertEquals(RunPhase.PLAYING, engineA.runPhase)

        // Case B: Rescues fatal obstacle collision
        val engineB = createCleanEngine()
        val startXB = engineB.player.x
        engineB.collectibles[0].spawn(
            CollectibleKind.MAGICAL_POWER,
            startXB + 0.8f,
            engineB.terrain.getSurfaceHeightAt(startXB + 0.8f) + 0.6f,
            MagicalPowerType.PHOENIX_FEATHER
        )
        val hazX = startXB + 3.5f
        engineB.obstacles[0].spawn(
            ObstacleKind.ENERGY_BARRIER,
            hazX,
            engineB.terrain.getSurfaceHeightAt(hazX),
            0.9f,
            1.4f
        )

        var revivedFromObstacle = false
        repeat(120) {
            engineB.stepFixedForTest()
            if (engineB.powerManager.phoenixFlashTimer > 0f && engineB.runPhase == RunPhase.PLAYING) {
                revivedFromObstacle = true
            }
        }
        assertTrue("Phoenix Feather must rescue player from fatal obstacle collision", revivedFromObstacle)
        assertFalse("Phoenix Feather must be consumed after fatal collision rescue", engineB.powerManager.hasPhoenixFeather())
        assertEquals(RunPhase.PLAYING, engineB.runPhase)
    }

    @Test
    fun `random world transition selects only unlocked worlds, avoids immediate repeats, and stays put with single unlocked world`() {
        val manager = WorldTransitionManager(Random(12345L))

        // Only 1 world unlocked -> never transitions to locked world
        assertNull(manager.selectNextUnlockedWorld(WorldId.GOLDEN_DUNES, setOf(WorldId.GOLDEN_DUNES)))

        // 2 worlds unlocked -> alternates cleanly, never picks locked World 3 or World 4
        val twoUnlocked = setOf(WorldId.GOLDEN_DUNES, WorldId.ENCHANTED_WILDS)
        var current = WorldId.GOLDEN_DUNES
        repeat(20) {
            val next = manager.selectNextUnlockedWorld(current, twoUnlocked)
            assertNotNull(next)
            assertTrue("Must only select unlocked world", next!! in twoUnlocked)
            assertNotEquals("Must avoid immediate repeat when >= 2 worlds unlocked", current, next)
            current = next
        }

        // All 4 worlds unlocked -> reaches all 4 worlds over seeded trials with zero immediate repeats
        val allUnlocked = WorldId.entries.toSet()
        val seen = mutableSetOf(WorldId.GOLDEN_DUNES)
        current = WorldId.GOLDEN_DUNES
        repeat(40) {
            val next = manager.selectNextUnlockedWorld(current, allUnlocked)!!
            assertNotEquals("No immediate repeat allowed", current, next)
            seen.add(next)
            current = next
        }
        assertEquals("All 4 unlocked worlds should be reachable via seeded random selection", allUnlocked, seen)
    }

    @Test
    fun `world transition blocks unsafe states and seamlessly preserves distance, score, speed, and active powers once safe`() {
        val unlocked = setOf(WorldId.GOLDEN_DUNES, WorldId.ENCHANTED_WILDS, WorldId.NEON_FRONTIER)
        val cues = mutableListOf<AudioCue>()
        val engine = createCleanEngine(
            worldId = WorldId.GOLDEN_DUNES,
            unlockedWorlds = unlocked,
            onAudioCue = { cues.add(it) }
        )
        engine.worldTransition.setRandomForTesting(Random(77L))

        // Give player active Golden Talisman + Wind Spirit so we verify active powers persist across transition
        engine.powerManager.activate(MagicalPowerType.GOLDEN_TALISMAN, engine.player.x, engine.player.y, engine.player.vx)
        engine.powerManager.activate(MagicalPowerType.WIND_SPIRIT, engine.player.x, engine.player.y, engine.player.vx)

        // Advance briefly on ground so player has non-zero distance & score
        repeat(40) { engine.stepFixedForTest() }

        // Put player airborne (unsafe) and queue a transition -> must NOT switch mid-air
        engine.player.onGround = false
        engine.player.vy = 4.0f
        val queuedTarget = engine.worldTransition.requestTransition(unlocked)
        assertNotNull(queuedTarget)
        assertEquals(WorldTransitionPhase.QUEUED, engine.worldTransition.phase)

        engine.stepFixedForTest()
        assertEquals(
            "Transition must stay QUEUED while player is airborne",
            WorldId.GOLDEN_DUNES,
            engine.worldConfig.id
        )

        // Now land safely on clear terrain -> transition should execute cleanly
        engine.obstacles.forEach { it.active = false }
        engine.terrain.gaps.forEach { it.active = false }
        engine.player.y = engine.terrain.getSurfaceHeightAt(engine.player.x)
        engine.player.vy = 0f
        engine.player.onGround = true
        engine.player.landingSquashTimer = 0f

        val distBefore = engine.distanceMeters
        val scoreBefore = engine.score
        val speedBefore = engine.player.vx

        repeat(10) { engine.stepFixedForTest() }

        assertEquals("Transition must execute once player is at a safe grounded point", queuedTarget, engine.worldConfig.id)
        assertTrue("Distance must NEVER reset on world transition", engine.distanceMeters >= distBefore)
        assertTrue("Score must NEVER reset on world transition", engine.score >= scoreBefore)
        assertTrue("Speed progression must remain continuous across world transition", engine.player.vx >= speedBefore * 0.90f)
        assertTrue("Golden Talisman must persist across world transition", engine.powerManager.hasGoldenTalisman())
        assertTrue("Wind Spirit must persist across world transition", engine.powerManager.isWindSpiritActive())
        assertTrue("WORLD_TRANSITION audio cue must play", AudioCue.WORLD_TRANSITION in cues)
        assertTrue("Visited worlds list must record both starting and destination worlds", engine.worldTransition.visitedWorlds.size >= 2)
    }

    @Test
    fun `continuous difficulty progression increases smoothly, preserves fair spacing at max speed, and stays stable under variable frame deltas`() {
        var prevSpeed = 0f
        for (d in 0..4000 step 200) {
            val s = DifficultyProgression.computeBaseCruiseSpeed(runStartBaseSpeed = 4.3f, runMaxBaseSpeed = 7.4f, distanceMeters = d)
            assertTrue("Speed must increase monotonically with distance (d=$d)", s >= prevSpeed - 0.001f)
            assertTrue("Speed must respect global cap", s <= DifficultyProgression.GLOBAL_MAX_SPEED)
            prevSpeed = s
        }

        val minGapAtMaxSpeed = DifficultyProgression.computeMinObstacleSpacing(DifficultyProgression.GLOBAL_MAX_SPEED, difficulty = 1f)
        val reactionTimeSec = minGapAtMaxSpeed / DifficultyProgression.GLOBAL_MAX_SPEED
        assertTrue("Obstacle spacing at max speed must allow fair human reaction (>= 0.85s)", reactionTimeSec >= 0.85f)

        // Variable FPS stability: 30 FPS (33ms) and 120 FPS (8.3ms) should produce nearly identical forward progression over 1.0s
        val engine30 = createCleanEngine()
        repeat(30) { engine30.update(1f / 30f) }

        val engine120 = createCleanEngine()
        repeat(120) { engine120.update(1f / 120f) }

        assertEquals(
            "Fixed-timestep engine must produce consistent forward travel across 30 FPS and 120 FPS",
            engine30.player.x,
            engine120.player.x,
            0.25f
        )
    }

    @Test
    fun `manual slide clears overhead slide-under obstacles while standing collides`() {
        // Standing upright hits LOW_STONE_ARCH
        val standEngine = createCleanEngine(worldId = WorldId.BEYOND_HORIZON)
        val archX = standEngine.player.x + 2.8f
        val groundY = standEngine.terrain.getSurfaceHeightAt(archX)
        standEngine.obstacles[0].spawn(
            kind = ObstacleKind.LOW_STONE_ARCH,
            x = archX,
            y = groundY + 0.86f,
            width = 1.5f,
            height = 0.72f,
            groundY = groundY
        )
        repeat(90) {
            standEngine.stepFixedForTest()
            if (standEngine.runPhase == RunPhase.GAME_OVER) return@repeat
        }
        assertEquals("Standing upright must collide with overhead slide-under barrier", RunPhase.GAME_OVER, standEngine.runPhase)

        // Sliding crouches hitbox under LOW_STONE_ARCH safely
        val slideEngine = createCleanEngine(worldId = WorldId.BEYOND_HORIZON)
        val archX2 = slideEngine.player.x + 2.6f
        val groundY2 = slideEngine.terrain.getSurfaceHeightAt(archX2)
        slideEngine.obstacles[0].spawn(
            kind = ObstacleKind.LOW_STONE_ARCH,
            x = archX2,
            y = groundY2 + 0.86f,
            width = 1.5f,
            height = 0.72f,
            groundY = groundY2
        )
        slideEngine.input.requestSlide()
        repeat(90) { slideEngine.stepFixedForTest() }
        assertEquals("Sliding player must cleanly clear overhead LOW_STONE_ARCH", RunPhase.PLAYING, slideEngine.runPhase)
        assertTrue("Player should have passed beyond the arch", slideEngine.player.x > archX2 + 1.0f)
    }

    @Test
    fun `terrain hazards and dynamic obstacles behave predictably across biomes`() {
        // SAND_PIT applies mild slowdown without instant Game Over
        val sandEngine = createCleanEngine(worldId = WorldId.GOLDEN_DUNES)
        val pitX = sandEngine.player.x + 2.0f
        sandEngine.obstacles[0].spawn(
            kind = ObstacleKind.SAND_PIT,
            x = pitX,
            y = sandEngine.terrain.getSurfaceHeightAt(pitX),
            width = 2.4f,
            height = 0.22f,
            breakable = false
        )
        var observedSlowdown = false
        repeat(80) {
            sandEngine.stepFixedForTest()
            if (sandEngine.player.terrainSpeedMultiplier < 0.9f) observedSlowdown = true
        }
        assertTrue("SAND_PIT should gently slow runner", observedSlowdown)
        assertEquals("SAND_PIT must never cause instant Game Over", RunPhase.PLAYING, sandEngine.runPhase)

        // SLIPPERY_ICE_PATCH engages low-friction glide without crashing
        val iceEngine = createCleanEngine(worldId = WorldId.NEON_FRONTIER)
        val iceX = iceEngine.player.x + 2.0f
        iceEngine.obstacles[0].spawn(
            kind = ObstacleKind.SLIPPERY_ICE_PATCH,
            x = iceX,
            y = iceEngine.terrain.getSurfaceHeightAt(iceX),
            width = 2.8f,
            height = 0.18f,
            breakable = false
        )
        var observedIce = false
        repeat(80) {
            iceEngine.stepFixedForTest()
            if (iceEngine.player.onSlipperyIce) observedIce = true
        }
        assertTrue("SLIPPERY_ICE_PATCH should set onSlipperyIce state", observedIce)
        assertEquals("SLIPPERY_ICE_PATCH must never crash player on contact", RunPhase.PLAYING, iceEngine.runPhase)

        // FALLING_ICICLE activates dynamically when player nears trigger distance and falls toward ground
        val icicleEngine = createCleanEngine(worldId = WorldId.NEON_FRONTIER)
        val icX = icicleEngine.player.x + 12.0f
        val gY = icicleEngine.terrain.getSurfaceHeightAt(icX)
        icicleEngine.obstacles[0].spawn(
            kind = ObstacleKind.FALLING_ICICLE,
            x = icX,
            y = gY + 4.4f,
            width = 0.52f,
            height = 1.05f,
            triggerDistance = 10.5f,
            groundY = gY
        )
        assertFalse("FALLING_ICICLE starts suspended before player approaches", icicleEngine.obstacles[0].triggered)
        repeat(90) { icicleEngine.stepFixedForTest() }
        assertTrue("FALLING_ICICLE should trigger when player enters approach range", icicleEngine.obstacles[0].triggered)
        assertTrue("FALLING_ICICLE should descend toward ground after trigger", icicleEngine.obstacles[0].y < gY + 4.2f)
    }

    @Test
    fun `all four worlds have expanded biome-specific obstacle variety and audio registry preserves all six bundled files plus optional wildlife slots`() {
        assertTrue(ObstacleKind.entries.any { it.category == ObstacleCategory.JUMPABLE })
        assertTrue(ObstacleKind.entries.any { it.category == ObstacleCategory.SLIDE_UNDER })
        assertTrue(ObstacleKind.entries.any { it.category == ObstacleCategory.AVOID })
        assertTrue(ObstacleKind.entries.any { it.category == ObstacleCategory.DYNAMIC })
        assertTrue(ObstacleKind.entries.any { it.category == ObstacleCategory.TERRAIN_HAZARD })

        // Verify procedural generation across all 4 worlds produces biome variety without crashing
        for (worldId in WorldId.entries) {
            val engine = GameEngine()
            engine.startRunImmediateForTest(worldId, GameMode.ENDLESS, null, emptySet(), seed = 555L + worldId.ordinal)
            engine.segmentGenerator.ensureAhead(cameraRightX = 260f, difficulty = 0.7f, attractMode = false, currentSpeed = 7.2f)
            val kinds = engine.obstacles.filter { it.active }.map { it.kind }.toSet()
            assertTrue("World $worldId should generate multiple obstacle kinds (got $kinds)", kinds.size >= 2)
        }

        // Verify audio registry preserves all 6 required bundled files and defines optional fox/eagle hooks
        assertEquals(6, AudioAssetRegistry.allRequiredAssets.size)
        assertEquals("audio/fox-call.wav", AudioAssetRegistry.FOX_CALL_OPTIONAL)
        assertEquals("audio/eagle-call.wav", AudioAssetRegistry.EAGLE_CALL_OPTIONAL)
    }
}
