package com.android.nafijrahaman.tepantor.game.procedural

import com.android.nafijrahaman.tepantor.data.models.WorldConfig
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.entities.CollectibleEntity
import com.android.nafijrahaman.tepantor.game.entities.CollectibleKind
import com.android.nafijrahaman.tepantor.game.entities.LandmarkEntity
import com.android.nafijrahaman.tepantor.game.entities.LandmarkKind
import com.android.nafijrahaman.tepantor.game.entities.ObstacleEntity
import com.android.nafijrahaman.tepantor.game.entities.ObstacleKind
import com.android.nafijrahaman.tepantor.game.world.TerrainSystem
import kotlin.math.sin
import kotlin.random.Random

/**
 * Reusable procedural level segment generator tuned for relaxed, scenic adventure pacing.
 * Synchronizes obstacle spacing, chasm widths, and smoothly traversable rock formations
 * with the calmer movement speed so every jump, climb, and glide feels natural and fair.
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
    private var rng: Random = Random(1089)
    private var world: WorldConfig? = null

    fun reset(worldConfig: WorldConfig, seed: Long = 1089L) {
        world = worldConfig
        rng = Random(seed)
        generatedUntilX = 28f // Calm, welcoming opening expanse to enjoy the horizon
        segmentIndex = 0
        for (o in obstacles) o.active = false
        for (c in collectibles) c.active = false
        for (l in landmarks) l.active = false

        spawnLandmark(primaryLandmark(worldConfig.id), 14f, terrain.getSurfaceHeightAt(14f), 3.6f, 4.1f)
        spawnCollectibleArc(worldConfig.id, startX = 16f, count = 4, spacing = 1.65f, arcHeight = 0.85f)
    }

    fun ensureAhead(cameraRightX: Float, difficulty: Float, attractMode: Boolean) {
        val currentWorld = world ?: return
        val targetX = cameraRightX + 28f
        while (generatedUntilX < targetX) {
            generateNextSegment(currentWorld, difficulty.coerceIn(0f, 1f), attractMode)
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

    private fun generateNextSegment(worldConfig: WorldConfig, difficulty: Float, attractMode: Boolean) {
        val startX = generatedUntilX
        val segmentLength = 26f + rng.nextFloat() * 12f
        segmentIndex++

        // Atmospheric ruin/landmark in scenic intervals
        if (segmentIndex % 2 == 0) {
            val lx = startX + 4.5f + rng.nextFloat() * 7f
            val ly = terrain.getBaseHeightAt(lx)
            val kind = if (segmentIndex % 4 == 0) secondaryLandmark(worldConfig.id) else primaryLandmark(worldConfig.id)
            spawnLandmark(kind, lx, ly, width = 3.0f + rng.nextFloat() * 1.4f, height = 3.5f + rng.nextFloat() * 1.6f)
        }

        if (attractMode) {
            // Even in attract mode, include gentle traversable rock ridges to showcase landscape depth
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
        val gapChance = (worldConfig.gapFrequency + difficulty * 0.08f).coerceIn(0.11f, 0.28f)

        when {
            // Pattern A: Scenic valley leap across a fair chasm + optional upper bridge
            patternRoll < gapChance -> {
                val gapStart = startX + 8.5f
                // Tuned to calmer speed (4.3–8.8 m/s): always comfortably jumpable
                val gapWidth = (1.9f + difficulty * 1.05f + rng.nextFloat() * 0.45f).coerceIn(1.9f, 3.4f)
                val gapEnd = gapStart + gapWidth
                terrain.spawnGap(gapStart, gapEnd)

                spawnCollectibleArc(worldConfig.id, gapStart - 0.5f, count = 4, spacing = (gapWidth + 1.0f) / 3.5f, arcHeight = 1.65f)

                if (rng.nextFloat() < 0.48f) {
                    val platStart = gapEnd + 2.6f
                    val platEnd = platStart + 6.8f
                    val platY = terrain.getBaseHeightAt((platStart + platEnd) * 0.5f) + 2.15f
                    terrain.spawnPlatform(platStart, platEnd, platY)
                    spawnCollectible(CollectibleKind.ANCIENT_ARTIFACT, (platStart + platEnd) * 0.5f, platY + 0.85f)
                    spawnCollectible(primaryCollectible(worldConfig.id), platStart + 1.4f, platY + 0.70f)
                    spawnCollectible(primaryCollectible(worldConfig.id), platEnd - 1.4f, platY + 0.70f)
                }
                generatedUntilX = maxOf(startX + segmentLength, gapEnd + 13.5f)
            }

            // Pattern B: Traversable rock formation ridge (smooth climb -> flat top -> smooth descent)
            patternRoll < gapChance + 0.24f -> {
                val rfStart = startX + 5.5f
                val isLarge = rng.nextBoolean()
                val rampUp = if (isLarge) 3.4f + rng.nextFloat() * 1.0f else 2.0f + rng.nextFloat() * 0.6f
                val plateau = if (isLarge) 4.2f + rng.nextFloat() * 2.2f else 2.2f + rng.nextFloat() * 1.4f
                val rampDown = if (isLarge) 3.6f + rng.nextFloat() * 1.0f else 2.2f + rng.nextFloat() * 0.6f
                val height = if (isLarge) 1.20f + rng.nextFloat() * 0.55f else 0.65f + rng.nextFloat() * 0.35f

                val formation = terrain.spawnRockFormation(rfStart, rampUp, plateau, rampDown, height)
                // Trail collectibles smoothly up the slope and across the plateau
                val arcCount = 5
                val span = (formation.endX - formation.startX - 1.5f).coerceAtLeast(3.5f)
                val step = span / (arcCount - 1)
                for (i in 0 until arcCount) {
                    val cx = formation.startX + 0.75f + i * step
                    val cy = terrain.getSurfaceHeightAt(cx) + 0.78f
                    spawnCollectible(primaryCollectible(worldConfig.id), cx, cy)
                }

                // Optionally follow with a second consecutive small rock formation
                if (rng.nextFloat() < 0.45f) {
                    val secondStart = formation.endX + 2.4f
                    if (secondStart + 7.5f < startX + segmentLength + 6f) {
                        val f2 = terrain.spawnRockFormation(
                            startX = secondStart,
                            rampUpWidth = 2.0f,
                            plateauWidth = 2.6f,
                            rampDownWidth = 2.4f,
                            height = 0.78f + rng.nextFloat() * 0.35f
                        )
                        spawnCollectible(
                            if (segmentIndex % 3 == 0) CollectibleKind.ANCIENT_ARTIFACT else primaryCollectible(worldConfig.id),
                            (f2.plateauStartX + f2.plateauEndX) * 0.5f,
                            terrain.getSurfaceHeightAt((f2.plateauStartX + f2.plateauEndX) * 0.5f) + 0.95f
                        )
                        generatedUntilX = maxOf(startX + segmentLength, f2.endX + 7.5f)
                    } else {
                        generatedUntilX = maxOf(startX + segmentLength, formation.endX + 7.0f)
                    }
                } else {
                    generatedUntilX = maxOf(startX + segmentLength, formation.endX + 7.0f)
                }
            }

            // Pattern C: Elevated hidden bridge + spacious ground route
            patternRoll < gapChance + 0.44f -> {
                val platStart = startX + 6.5f
                val platLen = 7.8f
                val platEnd = platStart + platLen
                val midY = terrain.getBaseHeightAt(platStart + platLen * 0.5f)
                val platY = midY + 2.05f
                terrain.spawnPlatform(platStart, platEnd, platY)

                for (i in 0 until 4) {
                    val cx = platStart + 1.1f + i * 1.80f
                    val kind = if (i == 2 && segmentIndex % 3 == 0) CollectibleKind.ANCIENT_ARTIFACT else primaryCollectible(worldConfig.id)
                    spawnCollectible(kind, cx, platY + 0.80f)
                }
                if (difficulty > 0.14f || rng.nextFloat() < 0.50f) {
                    val obsX = platStart + platLen * 0.52f
                    spawnGroundObstacle(worldConfig.id, obsX, difficulty)
                }
                generatedUntilX = startX + segmentLength
            }

            // Pattern D: Generously spaced ground obstacle + guiding arc
            patternRoll < gapChance + 0.72f -> {
                val obs1X = startX + 8.8f
                spawnGroundObstacle(worldConfig.id, obs1X, difficulty)
                spawnCollectibleArc(worldConfig.id, obs1X - 1.5f, count = 3, spacing = 1.5f, arcHeight = 1.65f)

                if (difficulty > 0.22f && rng.nextFloat() < worldConfig.hazardDensity + difficulty * 0.14f) {
                    val obs2X = obs1X + 14.0f + rng.nextFloat() * 4.5f
                    if (obs2X < startX + segmentLength - 4.0f) {
                        if (difficulty > 0.38f && rng.nextFloat() < 0.35f) {
                            spawnMovingHazard(worldConfig.id, obs2X)
                        } else {
                            spawnGroundObstacle(worldConfig.id, obs2X, difficulty)
                        }
                    }
                }
                generatedUntilX = startX + segmentLength
            }

            // Pattern E: Peaceful open scenic valley stretch (zero hazards — enjoy the landscape & eagle!)
            else -> {
                val lineStart = startX + 5.0f
                for (i in 0 until 5) {
                    val cx = lineStart + i * 2.1f
                    val cy = terrain.getSurfaceHeightAt(cx) + 0.80f + sin(i * 0.65f) * 0.42f
                    spawnCollectible(primaryCollectible(worldConfig.id), cx, cy)
                }
                if (segmentIndex % 4 == 0) {
                    val ax = startX + segmentLength * 0.72f
                    spawnCollectible(CollectibleKind.ANCIENT_ARTIFACT, ax, terrain.getSurfaceHeightAt(ax) + 2.1f)
                }
                generatedUntilX = startX + segmentLength
            }
        }
    }

    private fun spawnGroundObstacle(worldId: WorldId, x: Float, difficulty: Float) {
        val groundY = terrain.getSurfaceHeightAt(x)
        val kind = when (worldId) {
            WorldId.GOLDEN_DUNES -> if (rng.nextBoolean()) ObstacleKind.DESERT_ROCK else ObstacleKind.RUIN_PILLAR
            WorldId.ENCHANTED_WILDS -> if (rng.nextBoolean()) ObstacleKind.CRYSTAL_SPIKE else ObstacleKind.RUIN_PILLAR
            WorldId.NEON_FRONTIER -> if (rng.nextBoolean()) ObstacleKind.ENERGY_BARRIER else ObstacleKind.HOVER_DRONE
            WorldId.BEYOND_HORIZON -> when (rng.nextInt(3)) {
                0 -> ObstacleKind.CRYSTAL_SPIKE
                1 -> ObstacleKind.ENERGY_BARRIER
                else -> ObstacleKind.RUIN_PILLAR
            }
        }
        val height = when (kind) {
            ObstacleKind.DESERT_ROCK -> 0.74f + rng.nextFloat() * 0.22f
            ObstacleKind.RUIN_PILLAR -> 1.00f + difficulty * 0.18f
            ObstacleKind.CRYSTAL_SPIKE -> 0.92f + rng.nextFloat() * 0.20f
            ObstacleKind.ENERGY_BARRIER -> 1.05f
            ObstacleKind.HOVER_DRONE -> 0.72f
        }
        val width = if (kind == ObstacleKind.DESERT_ROCK) 1.08f else 0.74f
        val yOffset = if (kind == ObstacleKind.HOVER_DRONE) 1.18f else 0f
        val slot = obstacles.firstOrNull { !it.active } ?: obstacles.minBy { it.x }
        slot.spawn(
            kind = kind,
            x = x,
            y = groundY + yOffset,
            width = width,
            height = height,
            bobAmplitude = if (kind == ObstacleKind.HOVER_DRONE) 0.36f else 0f,
            bobSpeed = if (kind == ObstacleKind.HOVER_DRONE) 2.4f else 0f,
            breakable = true
        )
    }

    private fun spawnMovingHazard(worldId: WorldId, x: Float) {
        val groundY = terrain.getSurfaceHeightAt(x)
        val kind = when (worldId) {
            WorldId.ENCHANTED_WILDS -> ObstacleKind.CRYSTAL_SPIKE
            else -> ObstacleKind.HOVER_DRONE
        }
        val slot = obstacles.firstOrNull { !it.active } ?: obstacles.minBy { it.x }
        slot.spawn(
            kind = kind,
            x = x,
            y = groundY + 1.35f,
            width = 0.72f,
            height = 0.72f,
            bobAmplitude = 0.52f,
            bobSpeed = 2.1f,
            breakable = true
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
