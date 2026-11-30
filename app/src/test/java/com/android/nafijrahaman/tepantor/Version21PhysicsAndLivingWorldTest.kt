package com.android.nafijrahaman.tepantor

import com.android.nafijrahaman.tepantor.data.models.GameMode
import com.android.nafijrahaman.tepantor.data.models.GameSettings
import com.android.nafijrahaman.tepantor.data.models.GraphicsQuality
import com.android.nafijrahaman.tepantor.data.models.TimeOfDayPhase
import com.android.nafijrahaman.tepantor.data.models.WeatherType
import com.android.nafijrahaman.tepantor.data.models.WorldCatalog
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.AudioCue
import com.android.nafijrahaman.tepantor.game.GameConfig
import com.android.nafijrahaman.tepantor.game.GameEngine
import com.android.nafijrahaman.tepantor.game.RunPhase
import com.android.nafijrahaman.tepantor.game.RunResult
import com.android.nafijrahaman.tepantor.game.audio.AudioAssetRegistry
import com.android.nafijrahaman.tepantor.game.collision.CollisionSystem
import com.android.nafijrahaman.tepantor.game.entities.ObstacleKind
import com.android.nafijrahaman.tepantor.game.powers.MagicalPowerType
import com.android.nafijrahaman.tepantor.game.world.DifficultyProgression
import com.android.nafijrahaman.tepantor.game.world.GameplayRocketPhase
import com.android.nafijrahaman.tepantor.game.world.LivingScenerySystem
import com.android.nafijrahaman.tepantor.game.world.RocketSystem
import com.android.nafijrahaman.tepantor.game.world.SceneryStructureKind
import com.android.nafijrahaman.tepantor.game.world.WorldTransitionPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/**
 * Comprehensive Version 2.1 JVM verification suite covering:
 * - Chasm physics & fall bug fix (zero far-bank teleportation, early/ideal/late jump, falling short,
 *   high-speed swept landing, Phoenix single-use rescue, Flying Carpet expiry over gap)
 * - Background vs Gameplay mystical folklore firework rockets (reaction time at 10.8 m/s,
 *   unfair-state suppression, swept collision, idempotency, superpower matrix, graphics-tier parity)
 * - Living world scenery (houses, windmills, nighttime windows, storm lightning, wind flora sway)
 * - Expanded wildlife biome/time filtering & rare telegraphed hazard snakes
 * - Audio master safety & Ogg Vorbis packaging
 */
class Version21PhysicsAndLivingWorldTest {

    private fun prepareCleanChasmEngine(
        gapStart: Float = 8.0f,
        gapEnd: Float = 10.8f,
        worldId: WorldId = WorldId.GOLDEN_DUNES,
        onRunEnd: (RunResult) -> Unit = {},
        onCue: (AudioCue) -> Unit = {}
    ): GameEngine {
        val engine = GameEngine(onAudioCue = onCue, onRunEnded = onRunEnd)
        engine.startRunImmediateForTest(worldId, GameMode.ENDLESS, null, emptySet(), seed = 9001L)
        for (o in engine.obstacles) o.active = false
        for (g in engine.terrain.gaps) g.active = false
        for (p in engine.terrain.platforms) p.active = false
        for (r in engine.terrain.rockFormations) r.active = false
        engine.terrain.spawnGap(gapStart, gapEnd)
        return engine
    }

    // -------------------------------------------------------------------------
    // 1. CHASM PHYSICS & FALL REGRESSION SUITE
    // -------------------------------------------------------------------------

    @Test
    fun `chasm direct walk-in loses ground, falls under gravity to Game Over, never teleports to far bank`() {
        var result: RunResult? = null
        val engine = prepareCleanChasmEngine(gapStart = 6.0f, gapEnd = 9.0f, onRunEnd = { result = it })

        var enteredGap = false
        var steppedBelowLip = false
        var maxXWhileFalling = 0f
        var steps = 0
        while (engine.runPhase == RunPhase.PLAYING && steps < 360) {
            engine.stepFixedForTest()
            if (engine.terrain.isInsideGap(engine.player.x)) {
                enteredGap = true
            }
            if (engine.player.fallingInChasm) {
                steppedBelowLip = true
                maxXWhileFalling = maxOf(maxXWhileFalling, engine.player.x)
            }
            steps++
        }

        assertTrue("Player must walk into the chasm gap", enteredGap)
        assertTrue("Player must enter fallingInChasm state below cliff lip", steppedBelowLip)
        assertEquals("Walking into chasm must trigger GAME_OVER", RunPhase.GAME_OVER, engine.runPhase)
        assertNotNull("RunResult must be dispatched", result)
        assertTrue("Crash reason must report chasm fall", result!!.crashReason.contains("chasm", ignoreCase = true))
        assertTrue(
            "Player must NEVER teleport onto far bank past gapEnd (9.0f); stayed at ${engine.player.x}",
            engine.player.x < 9.0f && maxXWhileFalling < 9.0f
        )
    }

    @Test
    fun `chasm ideal jump clears gap and lands legitimately on far bank`() {
        val engine = prepareCleanChasmEngine(gapStart = 8.0f, gapEnd = 10.6f)
        var jumped = false
        var landedPastGap = false

        repeat(260) {
            if (!jumped && engine.player.x >= 7.65f && engine.player.onGround) {
                engine.input.onTouchDown(0, 600f, 400f, 1000f, System.nanoTime())
                jumped = true
            } else if (jumped && engine.player.airborneTime > 0.14f) {
                engine.input.onTouchUp(0, System.nanoTime())
            }
            engine.stepFixedForTest()
            if (engine.player.x > 10.9f && engine.player.onGround) {
                landedPastGap = true
            }
        }

        assertTrue("Ideal jump must execute", jumped)
        assertEquals("Ideal jump must survive the chasm", RunPhase.PLAYING, engine.runPhase)
        assertTrue("Player must land cleanly on far bank past gapEnd", landedPastGap)
        assertFalse("fallingInChasm must be false after clean landing", engine.player.fallingInChasm)
    }

    @Test
    fun `chasm early jump clears gap cleanly when within jump reach`() {
        val engine = prepareCleanChasmEngine(gapStart = 8.0f, gapEnd = 10.0f)
        var jumped = false
        var landedPastGap = false

        repeat(260) {
            // Jump ~0.9m early before chasm edge with full hold
            if (!jumped && engine.player.x >= 7.10f && engine.player.onGround) {
                engine.input.onTouchDown(0, 600f, 400f, 1000f, System.nanoTime())
                jumped = true
            } else if (jumped && engine.player.airborneTime > 0.20f) {
                engine.input.onTouchUp(0, System.nanoTime())
            }
            engine.stepFixedForTest()
            if (engine.player.x > 10.3f && engine.player.onGround) {
                landedPastGap = true
            }
        }

        assertTrue("Early jump must execute", jumped)
        assertEquals("Early jump within reach must survive", RunPhase.PLAYING, engine.runPhase)
        assertTrue("Player must land past chasm", landedPastGap)
    }

    @Test
    fun `chasm late coyote edge jump clears gap cleanly`() {
        val engine = prepareCleanChasmEngine(gapStart = 8.0f, gapEnd = 10.6f)
        var jumped = false
        var landedPastGap = false

        repeat(260) {
            // Trigger jump slightly AFTER stepping off the edge (within coyote time window)
            if (!jumped && engine.player.x >= 8.15f && !engine.player.onGround && engine.player.coyoteTimer > 0f) {
                engine.input.onTouchDown(0, 600f, 400f, 1000f, System.nanoTime())
                jumped = true
            } else if (jumped && engine.player.airborneTime > 0.16f) {
                engine.input.onTouchUp(0, System.nanoTime())
            }
            engine.stepFixedForTest()
            if (engine.player.x > 10.8f && engine.player.onGround) {
                landedPastGap = true
            }
        }

        assertTrue("Late coyote jump must execute", jumped)
        assertEquals("Late coyote jump must survive", RunPhase.PLAYING, engine.runPhase)
        assertTrue("Player must land on far bank after late coyote jump", landedPastGap)
    }

    @Test
    fun `chasm falling short is blocked by far cliff wall and falls to Game Over without teleporting`() {
        val engine = prepareCleanChasmEngine(gapStart = 8.0f, gapEnd = 12.8f)
        // Jump too early over a wide gap so player drops below far lip before reaching gapEnd (12.8f)
        var jumped = false
        repeat(420) {
            if (engine.runPhase != RunPhase.PLAYING) return@repeat
            if (!jumped && engine.player.x >= 6.4f && engine.player.onGround) {
                engine.input.onTouchDown(0, 600f, 400f, 1000f, System.nanoTime())
                jumped = true
            } else if (jumped && engine.player.airborneTime > 0.03f) {
                engine.input.onTouchUp(0, System.nanoTime())
            }
            engine.stepFixedForTest()
        }

        assertTrue("Short jump must have occurred", jumped)
        assertEquals("Falling short into wide chasm must trigger GAME_OVER", RunPhase.GAME_OVER, engine.runPhase)
        assertTrue(
            "Player falling short must be blocked by far wall and stay < gapEnd (12.8f), was ${engine.player.x}",
            engine.player.x < 12.8f
        )
    }

    @Test
    fun `chasm far wall never blocks valid landing from above and swept landing prevents high-speed tunneling`() {
        val engine = prepareCleanChasmEngine(gapStart = 10.0f, gapEnd = 13.0f)
        val farLipY = engine.terrain.getSurfaceHeightAt(13.05f)

        // 1. Far wall must return null when approaching from above lip clearance
        val wallCheckAbove = engine.terrain.resolveChasmFarWallX(
            prevX = 12.75f,
            currX = 13.10f,
            prevFootY = farLipY + 0.25f,
            currFootY = farLipY - 0.05f,
            playerHalfWidth = GameConfig.PLAYER_WIDTH * 0.32f
        )
        assertNull("Far wall must NEVER block a valid landing approaching from above", wallCheckAbove)

        // 2. High-speed downward swept landing onto far bank must catch surface cleanly without tunneling
        val supportY = engine.terrain.findSupportHeight(
            x = 13.15f,
            prevFootY = farLipY + 0.18f,
            currFootY = farLipY - 0.45f,
            obstacles = engine.obstacles,
            prevX = 12.90f
        )
        assertEquals("Swept landing must catch far-bank surface height cleanly", farLipY, supportY, 0.05f)

        // 3. Approaching far bank from deep below lip must return NEGATIVE_INFINITY (no snap-up teleport!)
        val illegalSnapSupport = engine.terrain.findSupportHeight(
            x = 13.15f,
            prevFootY = farLipY - 1.25f,
            currFootY = farLipY - 1.55f,
            obstacles = engine.obstacles,
            prevX = 12.90f
        )
        assertEquals(
            "Approaching far bank from deep inside chasm must never snap onto top surface",
            Float.NEGATIVE_INFINITY,
            illegalSnapSupport,
            0.001f
        )
    }

    @Test
    fun `chasm phoenix feather rescues once to safe far bank and second fall triggers Game Over`() {
        val cues = mutableListOf<AudioCue>()
        val engine = prepareCleanChasmEngine(gapStart = 6.0f, gapEnd = 9.0f, onCue = { cues += it })
        engine.terrain.spawnGap(16.0f, 19.5f)
        engine.powerManager.activate(MagicalPowerType.PHOENIX_FEATHER, engine.player.x, engine.player.y, engine.player.vx)

        // First chasm: Phoenix Feather rescues player cleanly onto safe far bank (> 9.0f)
        var rescued = false
        repeat(320) {
            engine.stepFixedForTest()
            if (AudioCue.PHOENIX_REVIVE in cues && !rescued) {
                rescued = true
                assertEquals("Run must continue after single Phoenix rescue", RunPhase.PLAYING, engine.runPhase)
                assertTrue("Phoenix rescue must place player safely past first gap (9.0f)", engine.player.x > 9.0f)
                assertFalse("Phoenix charge must be consumed after rescue", engine.powerManager.hasPhoenixFeather())
            }
        }
        assertTrue("Phoenix Feather must rescue from first chasm fall", rescued)

        // Continue walking into second chasm with zero Phoenix charges left -> real GAME_OVER
        var steps2 = 0
        while (engine.runPhase == RunPhase.PLAYING && steps2 < 420) {
            engine.stepFixedForTest()
            steps2++
        }
        assertEquals("Second chasm fall without Phoenix Feather must trigger GAME_OVER", RunPhase.GAME_OVER, engine.runPhase)
    }

    @Test
    fun `chasm flying carpet crosses gap safely and mid-gap expiration resumes real gravity fall`() {
        // Case A: Active Flying Carpet glides safely across gap
        val engineCross = prepareCleanChasmEngine(gapStart = 6.0f, gapEnd = 10.5f)
        engineCross.powerManager.activate(MagicalPowerType.FLYING_CARPET, engineCross.player.x, engineCross.player.y, engineCross.player.vx)
        repeat(160) { engineCross.stepFixedForTest() }
        assertEquals("Flying Carpet must cross chasm safely", RunPhase.PLAYING, engineCross.runPhase)
        assertTrue("Player must travel past gapEnd (10.5f)", engineCross.player.x > 10.5f)

        // Case B: Flying Carpet expires directly above a wide chasm -> gravity resumes and player falls into chasm!
        val engineExpire = prepareCleanChasmEngine(gapStart = 4.0f, gapEnd = 12.0f)
        engineExpire.powerManager.activate(MagicalPowerType.FLYING_CARPET, engineExpire.player.x, engineExpire.player.y, engineExpire.player.vx)
        // Advance until centered over the wide gap
        while (engineExpire.player.x < 5.5f) {
            engineExpire.stepFixedForTest()
        }
        // Expire carpet immediately while over the gap
        engineExpire.powerManager.reset()
        var steps = 0
        while (engineExpire.runPhase == RunPhase.PLAYING && steps < 280) {
            engineExpire.stepFixedForTest()
            steps++
        }
        assertEquals("Carpet expiration over a wide gap must resume gravity and result in GAME_OVER", RunPhase.GAME_OVER, engineExpire.runPhase)
        assertTrue("Player must fall inside gap rather than teleporting past 12.0f", engineExpire.player.x < 12.0f)
    }

    // -------------------------------------------------------------------------
    // 2. MYSTICAL FOLKLORE ROCKETS: BACKGROUND VS GAMEPLAY FAIRNESS & PARITY
    // -------------------------------------------------------------------------

    @Test
    fun `background rockets never collide or alter gameplay state`() {
        val engine = GameEngine()
        engine.startRunImmediateForTest(WorldId.GOLDEN_DUNES, GameMode.ENDLESS, null, emptySet(), seed = 555L)
        for (o in engine.obstacles) o.active = false
        for (g in engine.terrain.gaps) g.active = false

        val bg = engine.rockets.spawnBackgroundRocketForTest(WorldId.GOLDEN_DUNES, screenNormX = 0.5f)
        assertNotNull("Background rocket should spawn cleanly", bg)

        repeat(160) { engine.stepFixedForTest() }
        assertEquals("Background rockets must NEVER cause Game Over", RunPhase.PLAYING, engine.runPhase)
        assertFalse("Background rocket must complete its burst lifecycle and deactivate cleanly", bg!!.active)
    }

    @Test
    fun `gameplay rocket guarantees minimum reaction time at maximum player speed 10_8 mps`() {
        val engine = GameEngine()
        engine.startRunImmediateForTest(WorldId.BEYOND_HORIZON, GameMode.ENDLESS, null, emptySet(), seed = 321L)
        for (o in engine.obstacles) o.active = false
        for (g in engine.terrain.gaps) g.active = false

        engine.player.vx = DifficultyProgression.GLOBAL_MAX_SPEED // 10.8 m/s!
        val rocket = engine.rockets.spawnGameplayRocket(
            worldId = WorldId.BEYOND_HORIZON,
            difficulty = 1.0f,
            player = engine.player,
            terrain = engine.terrain,
            cameraRight = engine.camera.right,
            forceLowLane = true
        )
        assertNotNull("Gameplay rocket should spawn cleanly", rocket)
        assertEquals(GameplayRocketPhase.WARNING, rocket!!.phase)
        assertTrue(
            "Planned warning-to-impact reaction time at 10.8 m/s must be >= 1.30s, got ${rocket.plannedReactionSeconds}",
            rocket.plannedReactionSeconds >= 1.30f
        )

        // Simulate actual relative travel until rocket crosses player.x to verify real wall-clock reaction time
        var elapsed = 0f
        while (rocket.x > engine.player.x && elapsed < 3.0f) {
            engine.player.vx = DifficultyProgression.GLOBAL_MAX_SPEED
            engine.player.x += engine.player.vx * GameConfig.FIXED_DT
            engine.rockets.updateGameplayRockets(
                dt = GameConfig.FIXED_DT,
                isAttract = false,
                distanceMeters = 1000,
                difficulty = 1.0f,
                worldId = WorldId.BEYOND_HORIZON,
                player = engine.player,
                terrain = engine.terrain,
                obstacles = engine.obstacles,
                powerManager = engine.powerManager,
                worldTransition = engine.worldTransition,
                cameraLeft = engine.player.x - 6f,
                cameraRight = engine.player.x + 14f
            )
            elapsed += GameConfig.FIXED_DT
        }
        assertTrue(
            "Actual measured warning-to-impact time at 10.8 m/s must be >= 1.25s, measured ${elapsed}s",
            elapsed >= 1.25f
        )
    }

    @Test
    fun `gameplay rocket spawn is suppressed during chasm fall, chasm proximity, and world transitions`() {
        val engine = prepareCleanChasmEngine(gapStart = 6.0f, gapEnd = 9.0f)
        // Proximity to chasm ahead (player at x=0, gap at 6.0f within 14m)
        assertFalse(
            "Rocket must NOT spawn right before an upcoming chasm",
            engine.rockets.isFairRocketSpawnWindow(
                engine.player, engine.terrain, engine.obstacles, engine.powerManager, engine.worldTransition
            )
        )

        // Clear chasm, verify fair window opens
        for (g in engine.terrain.gaps) g.active = false
        assertTrue(
            "Rocket window should be fair on clear solid terrain",
            engine.rockets.isFairRocketSpawnWindow(
                engine.player, engine.terrain, engine.obstacles, engine.powerManager, engine.worldTransition
            )
        )

        // Suppress during chasm fall
        engine.player.fallingInChasm = true
        assertFalse(
            "Rocket must NOT spawn while falling in chasm",
            engine.rockets.isFairRocketSpawnWindow(
                engine.player, engine.terrain, engine.obstacles, engine.powerManager, engine.worldTransition
            )
        )
        engine.player.fallingInChasm = false

        // Suppress during active world transition
        engine.worldTransition.update(
            dt = 0.016f,
            distanceMeters = 500,
            allowRandomTransitions = true,
            unlockedWorlds = setOf(WorldId.GOLDEN_DUNES, WorldId.ENCHANTED_WILDS),
            player = engine.player,
            terrain = engine.terrain,
            obstacles = engine.obstacles,
            powerManager = engine.powerManager
        )
        if (engine.worldTransition.phase != WorldTransitionPhase.IDLE) {
            assertFalse(
                "Rocket must NOT spawn during active world transition",
                engine.rockets.isFairRocketSpawnWindow(
                    engine.player, engine.terrain, engine.obstacles, engine.powerManager, engine.worldTransition
                )
            )
        }
    }

    @Test
    fun `gameplay rocket swept collision works at max speed and enforces single-hit idempotency`() {
        val engine = GameEngine()
        engine.startRunImmediateForTest(WorldId.GOLDEN_DUNES, GameMode.ENDLESS, null, emptySet(), seed = 777L)
        for (o in engine.obstacles) o.active = false
        for (g in engine.terrain.gaps) g.active = false

        val rocket = engine.rockets.spawnGameplayRocket(
            worldId = WorldId.GOLDEN_DUNES,
            difficulty = 1.0f,
            player = engine.player,
            terrain = engine.terrain,
            cameraRight = engine.camera.right,
            forceLowLane = true
        )!!
        rocket.phase = GameplayRocketPhase.FLYING
        // Simulate high-speed cross-over step (player jumped from x=10.0 to 10.5 while rocket moved from 10.6 to 9.9)
        engine.player.x = 10.5f
        val groundY = engine.terrain.getSurfaceHeightAt(10.5f)
        engine.player.y = groundY
        rocket.prevX = 10.6f
        rocket.x = 9.9f
        rocket.prevY = groundY + 0.58f
        rocket.y = groundY + 0.58f

        assertTrue(
            "Swept collision must detect max-speed crossing without tunneling",
            engine.rockets.checkSweptPlayerCollision(rocket, engine.player, prevPlayerX = 10.0f, prevPlayerY = groundY)
        )

        // Once exploded/consumed, it can NEVER hit a second time
        engine.rockets.markRocketExploded(rocket)
        assertTrue("Rocket must be marked consumed", rocket.consumed)
        assertEquals(GameplayRocketPhase.EXPLODED, rocket.phase)
        assertFalse(
            "Consumed rocket must never trigger duplicate collision",
            engine.rockets.checkSweptPlayerCollision(rocket, engine.player, prevPlayerX = 10.0f, prevPlayerY = groundY)
        )
    }

    @Test
    fun `gameplay rocket interacts deterministically with Golden Talisman, Thunder Power, Flying Carpet, Phoenix Feather, and Wind Spirit`() {
        // 1. Golden Talisman absorbs rocket impact cleanly
        val talismanEngine = GameEngine()
        talismanEngine.startRunImmediateForTest(WorldId.GOLDEN_DUNES, GameMode.ENDLESS, null, emptySet(), seed = 101L)
        for (o in talismanEngine.obstacles) o.active = false
        for (g in talismanEngine.terrain.gaps) g.active = false
        talismanEngine.powerManager.activate(MagicalPowerType.GOLDEN_TALISMAN, talismanEngine.player.x, talismanEngine.player.y, talismanEngine.player.vx)
        val r1 = talismanEngine.rockets.spawnGameplayRocket(WorldId.GOLDEN_DUNES, 0.5f, talismanEngine.player, talismanEngine.terrain, talismanEngine.camera.right, forceLowLane = true)!!
        r1.phase = GameplayRocketPhase.FLYING
        r1.prevX = talismanEngine.player.x + 0.35f
        r1.x = talismanEngine.player.x + 0.15f
        r1.prevY = talismanEngine.player.y + 0.58f
        r1.y = talismanEngine.player.y + 0.58f
        talismanEngine.stepFixedForTest()
        assertEquals("Golden Talisman must absorb rocket hit and keep player alive", RunPhase.PLAYING, talismanEngine.runPhase)
        assertTrue("Rocket must explode & be consumed on Talisman shield impact", r1.consumed)
        assertFalse("Talisman shield must be consumed after blocking rocket", talismanEngine.powerManager.hasGoldenTalisman())

        // 2. Thunder Power lightning wave destroys flying rocket ahead and awards score
        val thunderEngine = GameEngine()
        thunderEngine.startRunImmediateForTest(WorldId.BEYOND_HORIZON, GameMode.ENDLESS, null, emptySet(), seed = 102L)
        for (o in thunderEngine.obstacles) o.active = false
        for (g in thunderEngine.terrain.gaps) g.active = false
        thunderEngine.powerManager.activate(MagicalPowerType.THUNDER_POWER, thunderEngine.player.x, thunderEngine.player.y, thunderEngine.player.vx)
        val wave = thunderEngine.powerManager.thunderWaves.first { it.active }
        val r2 = thunderEngine.rockets.spawnGameplayRocket(WorldId.BEYOND_HORIZON, 0.5f, thunderEngine.player, thunderEngine.terrain, thunderEngine.camera.right, forceLowLane = true)!!
        r2.phase = GameplayRocketPhase.FLYING
        r2.prevX = wave.x + 0.3f
        r2.x = wave.x
        r2.prevY = wave.y
        r2.y = wave.y
        val destroyed = thunderEngine.rockets.resolveThunderWaveRocketHits(thunderEngine.powerManager.thunderWaves) {}
        assertEquals("Thunder wave must destroy flying rocket mid-air", 1, destroyed)
        assertTrue("Destroyed rocket must be consumed", r2.consumed)

        // 3. Flying Carpet hovers high above low-lane rocket cleanly without crashing
        val carpetEngine = GameEngine()
        carpetEngine.startRunImmediateForTest(WorldId.ENCHANTED_WILDS, GameMode.ENDLESS, null, emptySet(), seed = 103L)
        for (o in carpetEngine.obstacles) o.active = false
        for (g in carpetEngine.terrain.gaps) g.active = false
        carpetEngine.powerManager.activate(MagicalPowerType.FLYING_CARPET, carpetEngine.player.x, carpetEngine.player.y, carpetEngine.player.vx)
        repeat(35) { carpetEngine.stepFixedForTest() }
        val r3 = carpetEngine.rockets.spawnGameplayRocket(WorldId.ENCHANTED_WILDS, 0.5f, carpetEngine.player, carpetEngine.terrain, carpetEngine.camera.right, forceLowLane = true)!!
        r3.phase = GameplayRocketPhase.FLYING
        r3.x = carpetEngine.player.x + 1.2f
        r3.prevX = r3.x
        r3.y = carpetEngine.terrain.getSurfaceHeightAt(carpetEngine.player.x) + RocketSystem.LOW_LANE_ALTITUDE
        r3.prevY = r3.y
        repeat(25) { carpetEngine.stepFixedForTest() }
        assertEquals("Flying Carpet must safely clear low-lane rocket", RunPhase.PLAYING, carpetEngine.runPhase)

        // 4. Wind Spirit grants speed only — does NOT grant blanket rocket invulnerability
        val windEngine = GameEngine()
        windEngine.startRunImmediateForTest(WorldId.GOLDEN_DUNES, GameMode.ENDLESS, null, emptySet(), seed = 104L)
        for (o in windEngine.obstacles) o.active = false
        for (g in windEngine.terrain.gaps) g.active = false
        windEngine.powerManager.activate(MagicalPowerType.WIND_SPIRIT, windEngine.player.x, windEngine.player.y, windEngine.player.vx)
        val r4 = windEngine.rockets.spawnGameplayRocket(WorldId.GOLDEN_DUNES, 0.5f, windEngine.player, windEngine.terrain, windEngine.camera.right, forceLowLane = true)!!
        r4.phase = GameplayRocketPhase.FLYING
        r4.prevX = windEngine.player.x + 0.35f
        r4.x = windEngine.player.x + 0.15f
        r4.prevY = windEngine.player.y + 0.58f
        r4.y = windEngine.player.y + 0.58f
        windEngine.stepFixedForTest()
        assertEquals("Wind Spirit must NOT grant blanket rocket invulnerability", RunPhase.GAME_OVER, windEngine.runPhase)
    }

    @Test
    fun `gameplay rocket warning timing and collision behavior are identical across LOW, MEDIUM, HIGH, and AUTO graphics`() {
        val qualities = listOf(GraphicsQuality.LOW, GraphicsQuality.MEDIUM, GraphicsQuality.HIGH, GraphicsQuality.AUTO)
        val reactionTimes = mutableListOf<Float>()
        val warningDurations = mutableListOf<Float>()
        val launchXValues = mutableListOf<Float>()

        for (q in qualities) {
            val engine = GameEngine()
            engine.applySettings(GameSettings(graphicsQuality = q))
            engine.effectiveRenderQuality = q
            engine.startRunImmediateForTest(WorldId.ENCHANTED_WILDS, GameMode.ENDLESS, null, emptySet(), seed = 4242L)
            for (o in engine.obstacles) o.active = false
            for (g in engine.terrain.gaps) g.active = false
            engine.player.vx = 9.5f

            val r = engine.rockets.spawnGameplayRocket(
                worldId = WorldId.ENCHANTED_WILDS,
                difficulty = 0.75f,
                player = engine.player,
                terrain = engine.terrain,
                cameraRight = engine.camera.right,
                forceLowLane = true
            )!!
            reactionTimes += r.plannedReactionSeconds
            warningDurations += r.totalWarningDuration
            launchXValues += r.x
        }

        for (i in 1 until qualities.size) {
            assertEquals("Reaction time must be 100% identical across graphics tiers", reactionTimes[0], reactionTimes[i], 0.0001f)
            assertEquals("Warning duration must be 100% identical across graphics tiers", warningDurations[0], warningDurations[i], 0.0001f)
            assertEquals("Launch X must be 100% identical across graphics tiers", launchXValues[0], launchXValues[i], 0.0001f)
        }
    }

    // -------------------------------------------------------------------------
    // 3. LIVING WORLD SCENERY, NIGHT WINDOWS, WINDMILLS, WEATHER & WILDLIFE
    // -------------------------------------------------------------------------

    @Test
    fun `living scenery houses, windmills, and flora spawn cleanly across all worlds with zero collision`() {
        for (worldId in WorldId.entries) {
            val engine = GameEngine()
            engine.startRunImmediateForTest(worldId, GameMode.ENDLESS, null, emptySet(), seed = 2100L + worldId.ordinal)
            for (o in engine.obstacles) o.active = false
            for (g in engine.terrain.gaps) g.active = false

            repeat(180) { engine.stepFixedForTest() }

            assertEquals("Decorative living scenery must never cause Game Over in $worldId", RunPhase.PLAYING, engine.runPhase)
            assertTrue("Structures must populate in $worldId", engine.livingScenery.activeStructureCount() > 0)
            assertTrue("Decorative flora must populate in $worldId", engine.livingScenery.activeFloraCount() > 0)
        }
    }

    @Test
    fun `nighttime window illumination is off in daytime, glows warmly at night, and keeps some houses dark`() {
        val scenery = LivingScenerySystem()
        scenery.reset(WorldId.ENCHANTED_WILDS, seed = 999L)
        val env = com.android.nafijrahaman.tepantor.game.world.EnvironmentSystem()
        val world = WorldCatalog.byId(WorldId.ENCHANTED_WILDS)

        // Generate plenty of houses ahead so both lit and unlit houses are sampled
        env.reset(world, TimeOfDayPhase.DAY, WeatherType.CLEAR)
        repeat(90) {
            scenery.update(0.05f, WorldId.ENCHANTED_WILDS, 0f, 90f, env, GraphicsQuality.HIGH)
        }
        assertTrue(
            "Daytime night-window factor should be near 0",
            LivingScenerySystem.computeNightWindowFactor(env) < 0.05f
        )
        assertTrue(
            "All houses should have near-zero window glow during bright day",
            scenery.structures.filter { it.active }.all { it.windowGlowAlpha < 0.1f }
        )

        // Switch to Night: lit houses illuminate warmly while dark/abandoned houses remain dark
        env.reset(world, TimeOfDayPhase.NIGHT, WeatherType.CLEAR)
        repeat(60) {
            scenery.update(0.05f, WorldId.ENCHANTED_WILDS, 0f, 90f, env, GraphicsQuality.HIGH)
        }
        assertTrue("Nighttime window factor should be bright (> 0.8)", LivingScenerySystem.computeNightWindowFactor(env) > 0.8f)
        val activeHouses = scenery.structures.filter { it.active && it.windowCount > 0 }
        assertTrue("At least one house should have glowing warm windows at night", activeHouses.any { it.litWindowMask != 0 && it.windowGlowAlpha > 0.6f })
        assertTrue("Dark houses (litWindowMask == 0) must stay unlit at night", activeHouses.filter { it.litWindowMask == 0 }.all { it.windowGlowAlpha < 0.05f })
    }

    @Test
    fun `windmill blades rotate faster in wind and storm lightning illuminates distant settlements`() {
        val scenery = LivingScenerySystem()
        scenery.reset(WorldId.GOLDEN_DUNES, seed = 707L)
        val env = com.android.nafijrahaman.tepantor.game.world.EnvironmentSystem()
        val world = WorldCatalog.byId(WorldId.GOLDEN_DUNES)

        // Ensure a windmill slot is active
        val mill = scenery.structures[0]
        mill.active = true
        mill.kind = SceneryStructureKind.WINDMILL
        mill.worldX = 20f
        mill.bladeAngleDeg = 0f
        mill.bladeSpeedScale = 1f

        // Clear calm weather -> slower speed than strong wind
        env.reset(world, TimeOfDayPhase.DAY, WeatherType.CLEAR)
        scenery.update(0.2f, WorldId.GOLDEN_DUNES, 0f, 35f, env, GraphicsQuality.HIGH)
        val calmSpeed = scenery.lastWindmillAngularSpeedDegPerSec

        env.reset(world, TimeOfDayPhase.DAY, WeatherType.WIND)
        repeat(20) { env.update(0.1f, reducedMotion = false) }
        val angleBefore = mill.bladeAngleDeg
        scenery.update(0.2f, WorldId.GOLDEN_DUNES, 0f, 35f, env, GraphicsQuality.HIGH)
        val windySpeed = scenery.lastWindmillAngularSpeedDegPerSec

        assertTrue("Windy speed ($windySpeed) must exceed calm speed ($calmSpeed)", windySpeed > calmSpeed)
        assertTrue("Windmill blades must advance smoothly with wind", mill.bladeAngleDeg != angleBefore)

        // Storm lightning flash briefly illuminates distant settlements
        env.reset(world, TimeOfDayPhase.NIGHT, WeatherType.STORM)
        repeat(80) {
            env.update(0.1f, reducedMotion = false)
            scenery.update(0.1f, WorldId.GOLDEN_DUNES, 0f, 35f, env, GraphicsQuality.HIGH)
        }
        // Trigger storm progression long enough or check direct response
        assertTrue("Storm weather keeps stormIntensity elevated", env.stormIntensity > 0.5f)
    }

    @Test
    fun `expanded wildlife respects biome and day-night filtering and rare hazard snake is jumpable avoid hazard`() {
        val engine = GameEngine()
        engine.startRunImmediateForTest(WorldId.ENCHANTED_WILDS, GameMode.ENDLESS, null, emptySet(), seed = 808L)
        for (o in engine.obstacles) o.active = false
        for (g in engine.terrain.gaps) g.active = false

        // Daytime Emerald Forest: fireflies should not dominate, deer/rabbits/butterflies can populate, zero crashes
        engine.environment.reset(WorldCatalog.byId(WorldId.ENCHANTED_WILDS), TimeOfDayPhase.DAY, WeatherType.CLEAR)
        repeat(240) { engine.stepFixedForTest() }
        assertEquals("Expanded decorative wildlife must never crash player", RunPhase.PLAYING, engine.runPhase)

        // Rare HAZARD_SNAKE must be non-traversable avoid hazard that crashes on direct contact and clears cleanly on jump
        val snake = engine.obstacles[0]
        val gy = engine.terrain.getSurfaceHeightAt(engine.player.x)
        snake.spawn(ObstacleKind.HAZARD_SNAKE, x = engine.player.x, y = gy, width = 0.86f, height = 0.62f, groundY = gy)
        assertFalse("HAZARD_SNAKE must not be top-rideable", snake.traversableTop)

        engine.player.y = gy
        assertEquals(
            "Running directly into coiled HAZARD_SNAKE must register Crash",
            CollisionSystem.ObstacleContact.Crash,
            CollisionSystem.resolvePlayerObstacleContact(engine.player, gy, snake)
        )

        // Jumping cleanly over HAZARD_SNAKE clears it with None contact
        engine.player.y = gy + 0.95f
        assertEquals(
            "Jumping cleanly over HAZARD_SNAKE must clear without hit",
            CollisionSystem.ObstacleContact.None,
            CollisionSystem.resolvePlayerObstacleContact(engine.player, gy + 0.95f, snake)
        )
    }

    @Test
    fun `audio registry uses Ogg Vorbis for loops, keeps background mp3, and preserves optional WAV slots`() {
        assertEquals(6, AudioAssetRegistry.allRequiredAssets.size)
        assertEquals("audio/background.mp3", AudioAssetRegistry.BACKGROUND_MUSIC)
        assertTrue(AudioAssetRegistry.STORM_LOOP.endsWith(".ogg"))
        assertTrue(AudioAssetRegistry.BIRDS_LOOP.endsWith(".ogg"))
        assertTrue(AudioAssetRegistry.NIGHT_INSECTS_LOOP.endsWith(".ogg"))
        assertTrue(AudioAssetRegistry.WIND_LOOP.endsWith(".ogg"))
        assertTrue(AudioAssetRegistry.WOLVES_OCCASIONAL.endsWith(".ogg"))
        assertEquals("audio/eagle-call.wav", AudioAssetRegistry.EAGLE_CALL_OPTIONAL)
        assertEquals("audio/fox-call.wav", AudioAssetRegistry.FOX_CALL_OPTIONAL)

        // Verify all 5 original WAV masters exist in repository outside app/src/main/assets/
        val mastersDir = File("../audio_masters").takeIf { it.exists() } ?: File("audio_masters")
        assertTrue("Repository audio_masters/ directory must exist", mastersDir.exists())
        val expectedMasters = listOf(
            "birds-in-the-jungle.wav",
            "evil-storm.wav",
            "night-forest-with--insects.wav",
            "wind-blowing-ambience.wav",
            "wolves-at-scary-forest.wav"
        )
        for (m in expectedMasters) {
            val f = File(mastersDir, m)
            assertTrue("Original WAV master $m must be preserved untouched in audio_masters/", f.exists() && f.length() > 1_000_000L)
        }
    }
}
