package com.android.nafijrahaman.tepantor.game.wildlife

import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.GameConfig
import com.android.nafijrahaman.tepantor.game.entities.LandmarkEntity
import com.android.nafijrahaman.tepantor.game.world.TerrainSystem
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight, zero-allocation pooled decorative wildlife system.
 * Adds living birds (flocks + perched birds that take flight), rare foxes, and nighttime owls
 * without ever blocking player controls or allocating inside the main loop.
 */
class WildlifeSystem {

    class BirdEntity {
        var active: Boolean = false
        var x: Float = 0f
        var y: Float = 0f
        var vx: Float = 0f
        var vy: Float = 0f
        var wingPhase: Float = 0f
        var wingSpeed: Float = 8f
        var scale: Float = 1f
        var perched: Boolean = false
        var scaredAway: Boolean = false
        var depthTint: Float = 0.7f // 0..1 atmospheric fade for distant flocks
        var waveAmp: Float = 0.25f
        var waveFreq: Float = 1.4f
        var baseY: Float = 0f
    }

    class FoxEntity {
        var active: Boolean = false
        var x: Float = 0f
        var y: Float = 0f
        var vx: Float = 0f
        var facingRight: Boolean = true
        var runCycle: Float = 0f
        var stateTimer: Float = 0f
        var fleeing: Boolean = false
        var opacity: Float = 1f
    }

    class OwlEntity {
        var active: Boolean = false
        var x: Float = 0f
        var y: Float = 0f
        var vx: Float = 0f
        var vy: Float = 0f
        var wingPhase: Float = 0f
        var perched: Boolean = false
        var scale: Float = 1f
    }

    val birds = Array(GameConfig.MAX_BIRDS) { BirdEntity() }
    val foxes = Array(GameConfig.MAX_FOXES) { FoxEntity() }
    val owls = Array(GameConfig.MAX_OWLS) { OwlEntity() }

    private val rng = Random(3109)
    private var birdSpawnTimer: Float = 3.5f
    private var foxCooldown: Float = 24f
    private var owlCooldown: Float = 14f
    private var lastPerchedLandmarkX: Float = -999f

    var owlCallRequested: Boolean = false
        private set
    var birdFlutterRequested: Boolean = false
        private set

    fun consumeOwlCall(): Boolean {
        val v = owlCallRequested
        owlCallRequested = false
        return v
    }

    fun consumeBirdFlutter(): Boolean {
        val v = birdFlutterRequested
        birdFlutterRequested = false
        return v
    }

    fun reset(seed: Long = 3109L) {
        for (b in birds) b.active = false
        for (f in foxes) f.active = false
        for (o in owls) o.active = false
        birdSpawnTimer = 2.8f
        foxCooldown = 22f + (abs(seed % 18L)).toFloat()
        owlCooldown = 10f
        lastPerchedLandmarkX = -999f
        owlCallRequested = false
        birdFlutterRequested = false
    }

    fun update(
        dt: Float,
        worldId: WorldId,
        playerX: Float,
        cameraLeft: Float,
        cameraRight: Float,
        cameraTop: Float,
        starOpacity: Float,
        stormIntensity: Float,
        terrain: TerrainSystem,
        landmarks: Array<LandmarkEntity>
    ) {
        val isNight = starOpacity > 0.42f
        val calmWeather = stormIntensity < 0.55f

        // 1. Spawn distant flying bird flocks at organic randomized intervals
        if (!isNight && calmWeather) {
            birdSpawnTimer -= dt
            if (birdSpawnTimer <= 0f) {
                birdSpawnTimer = 6.5f + rng.nextFloat() * 8.5f
                spawnBirdFlock(cameraRight, cameraTop, worldId)
            }
            // Occasionally perch a bird on an upcoming ruin or tree
            trySpawnPerchedBird(cameraRight, landmarks)
        }

        // 2. Rare fox appearances near distant vegetation or dunes (never forced every short run)
        if (calmWeather && (worldId == WorldId.GOLDEN_DUNES || worldId == WorldId.ENCHANTED_WILDS || worldId == WorldId.BEYOND_HORIZON)) {
            foxCooldown -= dt
            if (foxCooldown <= 0f) {
                foxCooldown = 34f + rng.nextFloat() * 32f
                if (rng.nextFloat() < 0.38f) {
                    spawnRareFox(cameraRight + 2.5f, terrain)
                }
            }
        }

        // 3. Nighttime owls perched on structures or gliding across moonlit sky
        if (isNight && calmWeather) {
            owlCooldown -= dt
            if (owlCooldown <= 0f) {
                owlCooldown = 14f + rng.nextFloat() * 14f
                spawnNightOwl(cameraRight, cameraTop, landmarks)
            }
        }

        updateBirds(dt, playerX, cameraLeft, cameraRight)
        updateFoxes(dt, playerX, cameraLeft, cameraRight, terrain)
        updateOwls(dt, playerX, cameraLeft, cameraRight, isNight)
    }

    private fun spawnBirdFlock(cameraRight: Float, cameraTop: Float, worldId: WorldId) {
        val count = if (worldId == WorldId.GOLDEN_DUNES) 2 + rng.nextInt(3) else 3 + rng.nextInt(4)
        val baseY = cameraTop - 1.4f - rng.nextFloat() * 3.0f
        val flyingLeft = rng.nextFloat() < 0.72f
        val baseSpeed = if (flyingLeft) -(2.4f + rng.nextFloat() * 1.9f) else (2.2f + rng.nextFloat() * 1.6f)
        val startX = if (flyingLeft) cameraRight + 1.5f else cameraRight - 14f
        val depth = 0.45f + rng.nextFloat() * 0.45f

        var spawned = 0
        for (i in birds.indices) {
            if (spawned >= count) break
            val b = birds[i]
            if (b.active) continue
            b.active = true
            b.perched = false
            b.scaredAway = false
            b.x = startX + spawned * (0.75f + rng.nextFloat() * 0.65f) * (if (flyingLeft) 1f else -1f)
            b.baseY = baseY + (rng.nextFloat() - 0.5f) * 1.1f
            b.y = b.baseY
            b.vx = baseSpeed + (rng.nextFloat() - 0.5f) * 0.4f
            b.vy = (rng.nextFloat() - 0.5f) * 0.18f
            b.wingPhase = rng.nextFloat() * 6.28f
            b.wingSpeed = 7.2f + rng.nextFloat() * 2.8f
            b.scale = (0.55f + depth * 0.55f) * (0.88f + rng.nextFloat() * 0.24f)
            b.depthTint = depth
            b.waveAmp = 0.16f + rng.nextFloat() * 0.22f
            b.waveFreq = 1.1f + rng.nextFloat() * 0.9f
            spawned++
        }
    }

    private fun trySpawnPerchedBird(cameraRight: Float, landmarks: Array<LandmarkEntity>) {
        for (i in landmarks.indices) {
            val lm = landmarks[i]
            if (!lm.active) continue
            if (lm.x > cameraRight - 1.5f && lm.x < cameraRight + 6f && abs(lm.x - lastPerchedLandmarkX) > 14f) {
                val slot = birds.firstOrNull { !it.active } ?: return
                lastPerchedLandmarkX = lm.x
                slot.active = true
                slot.perched = true
                slot.scaredAway = false
                slot.x = lm.x + (rng.nextFloat() - 0.5f) * lm.width * 0.4f
                slot.y = lm.y + lm.height * 0.88f
                slot.baseY = slot.y
                slot.vx = 0f
                slot.vy = 0f
                slot.wingPhase = 0f
                slot.wingSpeed = 10.5f
                slot.scale = 0.95f
                slot.depthTint = 0.92f
                slot.waveAmp = 0.12f
                slot.waveFreq = 2.0f
                return
            }
        }
    }

    private fun spawnRareFox(spawnX: Float, terrain: TerrainSystem) {
        if (terrain.isInsideGap(spawnX)) return
        val slot = foxes.firstOrNull { !it.active } ?: return
        slot.active = true
        slot.x = spawnX
        slot.y = terrain.getBaseHeightAt(spawnX)
        slot.vx = 0f
        slot.facingRight = rng.nextBoolean()
        slot.runCycle = 0f
        slot.stateTimer = 0f
        slot.fleeing = false
        slot.opacity = 0.92f
    }

    private fun spawnNightOwl(cameraRight: Float, cameraTop: Float, landmarks: Array<LandmarkEntity>) {
        val slot = owls.firstOrNull { !it.active } ?: return
        // 50% chance perched on a ruin/tree, 50% gliding across moonlit background
        val lm = landmarks.firstOrNull { it.active && it.x > cameraRight - 1f && it.x < cameraRight + 8f }
        if (lm != null && rng.nextBoolean()) {
            slot.active = true
            slot.perched = true
            slot.x = lm.x
            slot.y = lm.y + lm.height * 0.90f
            slot.vx = 0f
            slot.vy = 0f
            slot.wingPhase = 0f
            slot.scale = 1.0f
        } else {
            slot.active = true
            slot.perched = false
            slot.x = cameraRight + 1.5f
            slot.y = cameraTop - 1.8f - rng.nextFloat() * 2.2f
            slot.vx = -(1.9f + rng.nextFloat() * 1.1f)
            slot.vy = -0.06f
            slot.wingPhase = rng.nextFloat() * 6.28f
            slot.scale = 1.05f
        }
        if (rng.nextFloat() < 0.55f) {
            owlCallRequested = true
        }
    }

    private fun updateBirds(dt: Float, playerX: Float, cameraLeft: Float, cameraRight: Float) {
        for (i in birds.indices) {
            val b = birds[i]
            if (!b.active) continue
            if (b.perched) {
                // Take flight naturally as the traveler glides nearby
                if (abs(b.x - playerX) < 6.5f) {
                    b.perched = false
                    b.scaredAway = true
                    b.vx = 3.2f + rng.nextFloat() * 2.4f
                    b.vy = 2.6f + rng.nextFloat() * 1.2f
                    birdFlutterRequested = true
                }
            } else {
                b.wingPhase += b.wingSpeed * dt
                b.x += b.vx * dt
                if (b.scaredAway) {
                    b.y += b.vy * dt
                    b.vy = (b.vy - 0.6f * dt).coerceAtLeast(0.6f)
                } else {
                    b.baseY += b.vy * dt
                    b.y = b.baseY + sin(b.wingPhase * 0.25f * b.waveFreq) * b.waveAmp
                }
            }
            if (b.x < cameraLeft - 6f || b.x > cameraRight + 12f) {
                b.active = false
            }
        }
    }

    private fun updateFoxes(dt: Float, playerX: Float, cameraLeft: Float, cameraRight: Float, terrain: TerrainSystem) {
        for (i in foxes.indices) {
            val f = foxes[i]
            if (!f.active) continue
            f.stateTimer += dt
            if (!f.fleeing && abs(f.x - playerX) < 7.8f) {
                f.fleeing = true
                f.facingRight = true
                f.vx = 4.6f
            }
            if (f.fleeing) {
                f.x += f.vx * dt
                f.runCycle += dt * 11f
                if (!terrain.isInsideGap(f.x)) {
                    f.y = terrain.getBaseHeightAt(f.x)
                } else {
                    f.opacity = (f.opacity - dt * 2.2f).coerceAtLeast(0f)
                }
                if (f.stateTimer > 5.5f) {
                    f.opacity = (f.opacity - dt * 1.4f).coerceAtLeast(0f)
                }
            }
            if (f.opacity <= 0.02f || f.x < cameraLeft - 5f || f.x > cameraRight + 10f) {
                f.active = false
            }
        }
    }

    private fun updateOwls(dt: Float, playerX: Float, cameraLeft: Float, cameraRight: Float, isNight: Boolean) {
        for (i in owls.indices) {
            val o = owls[i]
            if (!o.active) continue
            if (o.perched) {
                if (abs(o.x - playerX) < 4.5f || !isNight) {
                    o.perched = false
                    o.vx = -2.2f
                    o.vy = 1.6f
                }
            } else {
                o.wingPhase += 4.2f * dt
                o.x += o.vx * dt
                o.y += o.vy * dt + sin(o.wingPhase) * 0.01f
            }
            if (o.x < cameraLeft - 6f || o.x > cameraRight + 12f) {
                o.active = false
            }
        }
    }
}
