package com.android.nafijrahaman.tepantor.game.procedural

import com.android.nafijrahaman.tepantor.data.models.WorldConfig
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.entities.CollectibleEntity
import com.android.nafijrahaman.tepantor.game.entities.CollectibleKind
import com.android.nafijrahaman.tepantor.game.entities.LandmarkEntity
import com.android.nafijrahaman.tepantor.game.entities.LandmarkKind
import com.android.nafijrahaman.tepantor.game.entities.ObstacleEntity
import com.android.nafijrahaman.tepantor.game.entities.ObstacleKind
import com.android.nafijrahaman.tepantor.game.powers.MagicalPowerType
import com.android.nafijrahaman.tepantor.game.world.DifficultyProgression
import com.android.nafijrahaman.tepantor.game.world.TerrainSystem
import kotlin.math.sin
import kotlin.random.Random

/**
 * Reusable procedural level segment generator for TEPANTORER MATH Version 2.
 * Produces rich world-specific obstacles (jumpable, slide-under, terrain hazards, dynamic hazards),
 * traversable rock ridges, elevated paths, and well-spaced Bengali folklore magical powers,
 * always enforcing fair speed-scaled spacing and zero unbounded pool growth.
 */
class SegmentGenerator(
    private val terrain: TerrainSystem,
    private val obstacles: Array<ObstacleEntity>,
    private val collectibles: Array<CollectibleEntity>,
    private val landmarks: Array<LandmarkEntity>
) {
    var generatedUntilX: Float = 0f
        private set

    private var segmentIndex: Int = 0
    private var segmentsSinceLastPower: Int = 0
    private var lastPowerType: MagicalPowerType? = null
    private var rng: Random = Random(1089)
    private var world: WorldConfig? = null

    fun reset(worldConfig: WorldConfig, seed: Long = 1089L) {
        world = worldConfig
        rng = Random(seed)
        generatedUntilX = 28f
        segmentIndex = 0
        segmentsSinceLastPower = 0
        lastPowerType = null
        for (o in obstacles) o.active = false
        for (c in collectibles) c.active = false
        for (l in landmarks) l.active = false

        spawnLandmark(primaryLandmark(worldConfig.id), 14f, terrain.getSurfaceHeightAt(14f), 3.6f, 4.1f)
        spawnCollectibleArc(worldConfig.id, startX = 16f, count = 4, spacing = 1.65f, arcHeight = 0.85f)
    }

    /**
     * Switches upcoming procedural generation seamlessly to [nextWorld] during mid-run transitions
     * without clearing active ahead entities or resetting [generatedUntilX].
     */
    fun setActiveWorld(nextWorld: WorldConfig) {
        world = nextWorld
    }

    fun ensureAhead(
        cameraRightX: Float,
        difficulty: Float,
        attractMode: Boolean,
        currentSpeed: Float = 4.5f
    ) {
        val currentWorld = world ?: return
        val targetX = cameraRightX + 30f
        while (generatedUntilX < targetX) {
            generateNextSegment(currentWorld, difficulty.coerceIn(0f, 1f), attractMode, currentSpeed)
        }
    }

    fun recycleBehind(cutoffX: Float) {
        terrain.recycleBehind(cutoffX)
        for (i in obstacles.indices) {
            if (obstacles[i].active && obstacles[i].x + obstacles[i].width < cutoffX) {
                obstacles[i].active = false
            }
        }
        for (i in collectibles.indices) {
            if (collectibles[i].active && collectibles[i].x < cutoffX) {
                collectibles[i].active = false
            }
        }
        for (i in landmarks.indices) {
            if (landmarks[i].active && landmarks[i].x + landmarks[i].width < cutoffX) {
                landmarks[i].active = false
            }
        }
    }

    private fun generateNextSegment(
        worldConfig: WorldConfig,
        difficulty: Float,
        attractMode: Boolean,
        currentSpeed: Float
    ) {
        val startX = generatedUntilX
        val minSpacing = DifficultyProgression.computeMinObstacleSpacing(currentSpeed, difficulty)
        val segmentLength = maxOf(26f + rng.nextFloat() * 11f, minSpacing * 2.15f)
        segmentIndex++
        segmentsSinceLastPower++

        // Atmospheric ruin/landmark in scenic intervals
        if (segmentIndex % 2 == 0) {
            val lx = startX + 4.5f + rng.nextFloat() * 7f
            val ly = terrain.getBaseHeightAt(lx)
            val kind = if (segmentIndex % 4 == 0) secondaryLandmark(worldConfig.id) else primaryLandmark(worldConfig.id)
            spawnLandmark(kind, lx, ly, width = 3.0f + rng.nextFloat() * 1.4f, height = 3.5f + rng.nextFloat() * 1.6f)
        }

        if (attractMode) {
            if (segmentIndex % 2 == 1) {
                terrain.spawnRockFormation(
                    startX = startX + 8f,
                    rampUpWidth = 3.2f,
                    plateauWidth = 3.6f,
                    rampDownWidth = 3.4f,
                    height = 0.85f + rng.nextFloat() * 0.45f
                )
            }
            spawnCollectibleArc(worldConfig.id, startX + 6f, count = 4, spacing = 1.8f, arcHeight = 1.0f)
            generatedUntilX = startX + segmentLength
            return
        }

        val patternRoll = rng.nextFloat()
        val gapChance = (worldConfig.gapFrequency + difficulty * 0.08f).coerceIn(0.11f, 0.27f)

        when {
            // Pattern A: Scenic valley leap across a fair chasm + optional upper bridge
            patternRoll < gapChance -> {
                val gapStart = startX + 8.5f
                val gapWidth = (1.9f + difficulty * 1.15f + rng.nextFloat() * 0.45f).coerceIn(1.9f, 3.6f)
                val gapEnd = gapStart + gapWidth
                terrain.spawnGap(gapStart, gapEnd)

                spawnCollectibleArc(worldConfig.id, gapStart - 0.5f, count = 4, spacing = (gapWidth + 1.0f) / 3.5f, arcHeight = 1.65f)

                if (rng.nextFloat() < 0.50f) {
                    val platStart = gapEnd + 2.8f
                    val platEnd = platStart + 6.8f
                    val platY = terrain.getBaseHeightAt((platStart + platEnd) * 0.5f) + 2.15f
                    terrain.spawnPlatform(platStart, platEnd, platY)
                    if (shouldSpawnPower(difficulty)) {
                        spawnMagicalPower((platStart + platEnd) * 0.5f, platY + 0.92f)
                    } else {
                        spawnCollectible(CollectibleKind.ANCIENT_ARTIFACT, (platStart + platEnd) * 0.5f, platY + 0.85f)
                    }
                    spawnCollectible(primaryCollectible(worldConfig.id), platStart + 1.4f, platY + 0.70f)
                    spawnCollectible(primaryCollectible(worldConfig.id), platEnd - 1.4f, platY + 0.70f)
                }
                generatedUntilX = maxOf(startX + segmentLength, gapEnd + minSpacing + 3.5f)
            }

            // Pattern B: Traversable rock formation ridge (smooth climb -> flat top -> smooth descent)
            patternRoll < gapChance + 0.22f -> {
                val rfStart = startX + 5.5f
                val isLarge = rng.nextBoolean()
                val rampUp = if (isLarge) 3.4f + rng.nextFloat() * 1.0f else 2.0f + rng.nextFloat() * 0.6f
                val plateau = if (isLarge) 4.2f + rng.nextFloat() * 2.2f else 2.2f + rng.nextFloat() * 1.4f
                val rampDown = if (isLarge) 3.6f + rng.nextFloat() * 1.0f else 2.2f + rng.nextFloat() * 0.6f
                val height = if (isLarge) 1.20f + rng.nextFloat() * 0.55f else 0.65f + rng.nextFloat() * 0.35f

                val formation = terrain.spawnRockFormation(rfStart, rampUp, plateau, rampDown, height)
                val arcCount = 5
                val span = (formation.endX - formation.startX - 1.5f).coerceAtLeast(3.5f)
                val step = span / (arcCount - 1)
                for (i in 0 until arcCount) {
                    val cx = formation.startX + 0.75f + i * step
                    val cy = terrain.getSurfaceHeightAt(cx) + 0.78f
                    if (i == 2 && shouldSpawnPower(difficulty)) {
                        spawnMagicalPower(cx, cy + 0.25f)
                    } else {
                        spawnCollectible(primaryCollectible(worldConfig.id), cx, cy)
                    }
                }
                generatedUntilX = maxOf(startX + segmentLength, formation.endX + 7.5f)
            }

            // Pattern C: Elevated hidden bridge + biome-specific ground or slide-under route
            patternRoll < gapChance + 0.42f -> {
                val platStart = startX + 6.5f
                val platLen = 7.8f
                val platEnd = platStart + platLen
                val midY = terrain.getBaseHeightAt(platStart + platLen * 0.5f)
                val platY = midY + 2.05f
                terrain.spawnPlatform(platStart, platEnd, platY)

                for (i in 0 until 4) {
                    val cx = platStart + 1.1f + i * 1.80f
                    if (i == 2 && shouldSpawnPower(difficulty)) {
                        spawnMagicalPower(cx, platY + 0.90f)
                    } else {
                        val kind = if (i == 2 && segmentIndex % 3 == 0) CollectibleKind.ANCIENT_ARTIFACT else primaryCollectible(worldConfig.id)
                        spawnCollectible(kind, cx, platY + 0.80f)
                    }
                }
                if (difficulty > 0.10f || rng.nextFloat() < 0.55f) {
                    val obsX = platStart + platLen * 0.52f
                    spawnBiomeObstacle(worldConfig.id, obsX, difficulty)
                }
                generatedUntilX = startX + segmentLength
            }

            // Pattern D: Fairly spaced multi-category biome obstacle sequence (Jumpable / Slide-under / Dynamic)
            patternRoll < gapChance + 0.78f -> {
                val obs1X = startX + 8.5f
                val spawnedSlideFirst = supportsSlideUnder(worldConfig.id) && rng.nextFloat() < 0.34f
                if (spawnedSlideFirst) {
                    spawnSlideUnderObstacle(worldConfig.id, obs1X)
                    // Low collectible trail guiding the player to slide cleanly beneath
                    spawnLowCollectibleLine(worldConfig.id, obs1X - 1.4f, count = 3, spacing = 1.4f)
                } else {
                    spawnBiomeObstacle(worldConfig.id, obs1X, difficulty)
                    spawnCollectibleArc(worldConfig.id, obs1X - 1.5f, count = 3, spacing = 1.5f, arcHeight = 1.65f)
                }

                val obs2X = obs1X + minSpacing + rng.nextFloat() * 3.5f
                if (obs2X < startX + segmentLength - 4.0f &&
                    (difficulty > 0.14f || rng.nextFloat() < worldConfig.hazardDensity + 0.25f)
                ) {
                    val dynChance = DifficultyProgression.computeDynamicHazardChance(difficulty)
                    when {
                        rng.nextFloat() < dynChance -> spawnDynamicObstacle(worldConfig.id, obs2X, currentSpeed)
                        supportsSlideUnder(worldConfig.id) && !spawnedSlideFirst && rng.nextFloat() < 0.40f -> {
                            spawnSlideUnderObstacle(worldConfig.id, obs2X)
                            spawnLowCollectibleLine(worldConfig.id, obs2X - 1.3f, count = 3, spacing = 1.3f)
                        }
                        else -> spawnBiomeObstacle(worldConfig.id, obs2X, difficulty)
                    }
                }

                // Offer a clear magical power orb safely between or past hazards
                if (shouldSpawnPower(difficulty)) {
                    val powerX = obs1X + minSpacing * 0.52f
                    if (!terrain.isInsideGap(powerX)) {
                        spawnMagicalPower(powerX, terrain.getSurfaceHeightAt(powerX) + 1.25f)
                    }
                }
                generatedUntilX = startX + segmentLength
            }

            // Pattern E: Scenic vista stretch with gentle collectible wave + guaranteed magical power opportunity
            else -> {
                val lineStart = startX + 5.0f
                for (i in 0 until 5) {
                    val cx = lineStart + i * 2.1f
                    val cy = terrain.getSurfaceHeightAt(cx) + 0.80f + sin(i * 0.65f) * 0.42f
                    spawnCollectible(primaryCollectible(worldConfig.id), cx, cy)
                }
                val bonusX = startX + segmentLength * 0.72f
                if (shouldSpawnPower(difficulty, guaranteedAfter = 3)) {
                    spawnMagicalPower(bonusX, terrain.getSurfaceHeightAt(bonusX) + 1.45f)
                } else if (segmentIndex % 3 == 0) {
                    spawnCollectible(CollectibleKind.ANCIENT_ARTIFACT, bonusX, terrain.getSurfaceHeightAt(bonusX) + 2.0f)
                }
                generatedUntilX = startX + segmentLength
            }
        }
    }

    private fun shouldSpawnPower(difficulty: Float, guaranteedAfter: Int = 5): Boolean {
        if (segmentsSinceLastPower < 2) return false
        if (segmentsSinceLastPower >= guaranteedAfter) return true
        return rng.nextFloat() < DifficultyProgression.computePowerSpawnChance(difficulty)
    }

    private fun spawnMagicalPower(x: Float, y: Float) {
        val types = MagicalPowerType.entries
        var chosen = types[rng.nextInt(types.size)]
        if (chosen == lastPowerType && types.size > 1) {
            chosen = types[(chosen.ordinal + 1 + rng.nextInt(types.size - 1)) % types.size]
        }
        lastPowerType = chosen
        segmentsSinceLastPower = 0
        val slot = collectibles.firstOrNull { !it.active } ?: collectibles.minBy { it.x }
        slot.spawn(CollectibleKind.MAGICAL_POWER, x, y, powerType = chosen)
    }

    private fun supportsSlideUnder(worldId: WorldId): Boolean = when (worldId) {
        WorldId.ENCHANTED_WILDS, WorldId.NEON_FRONTIER, WorldId.BEYOND_HORIZON -> true
        WorldId.GOLDEN_DUNES -> false
    }

    private fun spawnSlideUnderObstacle(worldId: WorldId, x: Float) {
        val groundY = terrain.getSurfaceHeightAt(x)
        val kind = when (worldId) {
            WorldId.ENCHANTED_WILDS -> if (rng.nextBoolean()) ObstacleKind.HANGING_VINE else ObstacleKind.LOW_BRANCH
            WorldId.NEON_FRONTIER -> ObstacleKind.FROZEN_BRANCH
            WorldId.BEYOND_HORIZON -> ObstacleKind.LOW_STONE_ARCH
            WorldId.GOLDEN_DUNES -> ObstacleKind.FALLEN_BRANCH
        }
        val slot = obstacles.firstOrNull { !it.active } ?: obstacles.minBy { it.x }
        // Overhead clearance of 0.86m: standing player (1.32m) hits it, sliding player (0.66m) clears cleanly!
        slot.spawn(
            kind = kind,
            x = x,
            y = groundY + 0.86f,
            width = 1.65f,
            height = 0.82f,
            breakable = true,
            groundY = groundY
        )
    }

    private fun spawnDynamicObstacle(worldId: WorldId, x: Float, currentSpeed: Float) {
        val groundY = terrain.getSurfaceHeightAt(x)
        val slot = obstacles.firstOrNull { !it.active } ?: obstacles.minBy { it.x }
        when (worldId) {
            WorldId.NEON_FRONTIER -> {
                // Falling icicle suspended above trail; drops with clear telegraph as player approaches
                slot.spawn(
                    kind = ObstacleKind.FALLING_ICICLE,
                    x = x,
                    y = groundY + 3.8f,
                    width = 0.62f,
                    height = 1.15f,
                    breakable = true,
                    vx = 0f,
                    vy = 0f,
                    triggerDistance = maxOf(9.5f, currentSpeed * 1.45f),
                    groundY = groundY
                )
            }
            WorldId.BEYOND_HORIZON -> {
                if (rng.nextBoolean()) {
                    // Falling masonry stone
                    slot.spawn(
                        kind = ObstacleKind.FALLING_STONE,
                        x = x,
                        y = groundY + 3.9f,
                        width = 0.92f,
                        height = 0.92f,
                        breakable = true,
                        vx = 0f,
                        vy = 0f,
                        triggerDistance = maxOf(9.5f, currentSpeed * 1.45f),
                        groundY = groundY
                    )
                } else {
                    // Rolling ancient stone sphere rolling gently leftward down the trail
                    slot.spawn(
                        kind = ObstacleKind.ROLLING_STONE,
                        x = x,
                        y = groundY,
                        width = 0.92f,
                        height = 0.92f,
                        breakable = true,
                        vx = -(2.1f + rng.nextFloat() * 1.1f),
                        vy = 0f,
                        triggerDistance = maxOf(13.5f, currentSpeed * 2.0f),
                        groundY = groundY
                    )
                }
            }
            WorldId.GOLDEN_DUNES -> {
                // Rolling desert boulder
                slot.spawn(
                    kind = ObstacleKind.ROLLING_STONE,
                    x = x,
                    y = groundY,
                    width = 0.88f,
                    height = 0.88f,
                    breakable = true,
                    vx = -(1.9f + rng.nextFloat() * 0.9f),
                    vy = 0f,
                    triggerDistance = maxOf(13.0f, currentSpeed * 1.9f),
                    groundY = groundY
                )
            }
            WorldId.ENCHANTED_WILDS -> {
                // Falling heavy forest branch
                slot.spawn(
                    kind = ObstacleKind.FALLING_STONE,
                    x = x,
                    y = groundY + 3.6f,
                    width = 0.95f,
                    height = 0.72f,
                    breakable = true,
                    vx = 0f,
                    vy = 0f,
                    triggerDistance = maxOf(9.2f, currentSpeed * 1.4f),
                    groundY = groundY
                )
            }
        }
    }

    private fun spawnBiomeObstacle(worldId: WorldId, x: Float, difficulty: Float) {
        val groundY = terrain.getSurfaceHeightAt(x)
        val kind = when (worldId) {
            WorldId.GOLDEN_DUNES -> if (rng.nextFloat() < 0.12f) {
                ObstacleKind.HAZARD_SNAKE
            } else when (rng.nextInt(6)) {
                0 -> ObstacleKind.DESERT_ROCK
                1 -> ObstacleKind.LARGE_BOULDER
                2 -> ObstacleKind.FALLEN_BRANCH
                3 -> ObstacleKind.THORN_BUSH
                4 -> ObstacleKind.SAND_PIT
                else -> ObstacleKind.SANDSTONE_STRUCTURE
            }
            WorldId.ENCHANTED_WILDS -> if (rng.nextFloat() < 0.12f) {
                ObstacleKind.HAZARD_SNAKE
            } else when (rng.nextInt(6)) {
                0 -> ObstacleKind.TREE_TRUNK
                1 -> ObstacleKind.FALLEN_TREE
                2 -> ObstacleKind.EXPOSED_ROOTS
                3 -> ObstacleKind.THORNY_PLANT
                4 -> ObstacleKind.GIANT_MUSHROOM
                else -> ObstacleKind.RUIN_PILLAR
            }
            WorldId.NEON_FRONTIER -> when (rng.nextInt(5)) {
                0 -> ObstacleKind.ICE_FORMATION
                1 -> ObstacleKind.SNOW_BOULDER
                2 -> ObstacleKind.SLIPPERY_ICE_PATCH
                3 -> ObstacleKind.CRYSTAL_SPIKE
                else -> ObstacleKind.ENERGY_BARRIER
            }
            WorldId.BEYOND_HORIZON -> when (rng.nextInt(5)) {
                0 -> ObstacleKind.RUIN_PILLAR
                1 -> ObstacleKind.COLLAPSED_WALL
                2 -> ObstacleKind.MAGICAL_HAZARD
                3 -> ObstacleKind.CRYSTAL_SPIKE
                else -> ObstacleKind.HOVER_DRONE
            }
        }

        val (width, height, yOffset) = when (kind) {
            ObstacleKind.DESERT_ROCK -> Triple(1.08f, 0.74f + rng.nextFloat() * 0.22f, 0f)
            ObstacleKind.LARGE_BOULDER -> Triple(1.55f, 1.12f + difficulty * 0.16f, 0f)
            ObstacleKind.FALLEN_BRANCH -> Triple(1.35f, 0.56f, 0f)
            ObstacleKind.THORN_BUSH -> Triple(1.05f, 0.78f, 0f)
            ObstacleKind.SAND_PIT -> Triple(2.85f, 0.22f, -0.06f)
            ObstacleKind.SANDSTONE_STRUCTURE -> Triple(1.22f, 1.08f + difficulty * 0.18f, 0f)
            ObstacleKind.TREE_TRUNK -> Triple(1.15f, 0.92f + rng.nextFloat() * 0.22f, 0f)
            ObstacleKind.FALLEN_TREE -> Triple(1.85f, 0.84f, 0f)
            ObstacleKind.EXPOSED_ROOTS -> Triple(1.25f, 0.54f, 0f)
            ObstacleKind.THORNY_PLANT -> Triple(0.98f, 0.86f, 0f)
            ObstacleKind.GIANT_MUSHROOM -> Triple(1.18f, 0.78f, 0f)
            ObstacleKind.ICE_FORMATION -> Triple(0.95f, 1.05f + rng.nextFloat() * 0.20f, 0f)
            ObstacleKind.SNOW_BOULDER -> Triple(1.28f, 0.88f, 0f)
            ObstacleKind.SLIPPERY_ICE_PATCH -> Triple(3.40f, 0.16f, -0.04f)
            ObstacleKind.RUIN_PILLAR -> Triple(0.84f, 1.04f + difficulty * 0.18f, 0f)
            ObstacleKind.COLLAPSED_WALL -> Triple(1.60f, 1.08f, 0f)
            ObstacleKind.MAGICAL_HAZARD -> Triple(0.86f, 1.12f, 0f)
            ObstacleKind.CRYSTAL_SPIKE -> Triple(0.76f, 0.94f + rng.nextFloat() * 0.18f, 0f)
            ObstacleKind.ENERGY_BARRIER -> Triple(0.74f, 1.05f, 0f)
            ObstacleKind.HOVER_DRONE -> Triple(0.74f, 0.72f, 1.22f)
            ObstacleKind.HAZARD_SNAKE -> Triple(0.86f, 0.62f, 0f)
            else -> Triple(0.90f, 0.85f, 0f)
        }

        val slot = obstacles.firstOrNull { !it.active } ?: obstacles.minBy { it.x }
        slot.spawn(
            kind = kind,
            x = x,
            y = groundY + yOffset,
            width = width,
            height = height,
            bobAmplitude = if (kind == ObstacleKind.HOVER_DRONE || kind == ObstacleKind.MAGICAL_HAZARD) 0.28f else 0f,
            bobSpeed = if (kind == ObstacleKind.HOVER_DRONE || kind == ObstacleKind.MAGICAL_HAZARD) 2.4f else 0f,
            breakable = true,
            groundY = groundY
        )
    }

    private fun spawnCollectibleArc(worldId: WorldId, startX: Float, count: Int, spacing: Float, arcHeight: Float) {
        val kind = primaryCollectible(worldId)
        for (i in 0 until count) {
            val t = if (count <= 1) 0.5f else i.toFloat() / (count - 1).toFloat()
            val cx = startX + i * spacing
            val baseY = terrain.getSurfaceHeightAt(cx)
            val arch = sin(t * Math.PI).toFloat() * arcHeight
            spawnCollectible(kind, cx, baseY + 0.72f + arch)
        }
    }

    private fun spawnLowCollectibleLine(worldId: WorldId, startX: Float, count: Int, spacing: Float) {
        val kind = primaryCollectible(worldId)
        for (i in 0 until count) {
            val cx = startX + i * spacing
            val baseY = terrain.getSurfaceHeightAt(cx)
            spawnCollectible(kind, cx, baseY + 0.38f)
        }
    }

    private fun spawnCollectible(kind: CollectibleKind, x: Float, y: Float) {
        val slot = collectibles.firstOrNull { !it.active } ?: collectibles.minBy { it.x }
        slot.spawn(kind, x, y)
    }

    private fun spawnLandmark(kind: LandmarkKind, x: Float, y: Float, width: Float, height: Float) {
        val slot = landmarks.firstOrNull { !it.active } ?: landmarks.minBy { it.x }
        slot.spawn(kind, x, y, width, height)
    }

    private fun primaryCollectible(worldId: WorldId): CollectibleKind = when (worldId) {
        WorldId.GOLDEN_DUNES -> CollectibleKind.ENERGY_FRAGMENT
        WorldId.ENCHANTED_WILDS -> CollectibleKind.MAGICAL_CRYSTAL
        WorldId.NEON_FRONTIER -> CollectibleKind.ENERGY_CELL
        WorldId.BEYOND_HORIZON -> CollectibleKind.MAGICAL_CRYSTAL
    }

    private fun primaryLandmark(worldId: WorldId): LandmarkKind = when (worldId) {
        WorldId.GOLDEN_DUNES -> LandmarkKind.SANDSTONE_ARCH
        WorldId.ENCHANTED_WILDS -> LandmarkKind.GLOWING_TREE
        WorldId.NEON_FRONTIER -> LandmarkKind.NEON_PYLON
        WorldId.BEYOND_HORIZON -> LandmarkKind.CONVERGENCE_RING
    }

    private fun secondaryLandmark(worldId: WorldId): LandmarkKind = when (worldId) {
        WorldId.GOLDEN_DUNES -> LandmarkKind.RUINED_OBELISK
        WorldId.ENCHANTED_WILDS -> LandmarkKind.FLOATING_CRYSTAL_SPIRE
        WorldId.NEON_FRONTIER -> LandmarkKind.CONVERGENCE_RING
        WorldId.BEYOND_HORIZON -> LandmarkKind.GLOWING_TREE
    }
}
