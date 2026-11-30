package com.android.nafijrahaman.tepantor.game.wildlife

import com.android.nafijrahaman.tepantor.data.models.GraphicsQuality
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.GameConfig
import com.android.nafijrahaman.tepantor.game.entities.LandmarkEntity
import com.android.nafijrahaman.tepantor.game.world.TerrainSystem
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightweight, zero-allocation pooled decorative wildlife system across all 4 biomes.
 *
 * Biome & Day/Night Awareness:
 * - Golden Dunes: desert foxes, decorative desert snakes, desert birds (day).
 * - Emerald Forest: deer (day), rabbits (day), foxes, birds & butterflies (day),
 *   owls & fireflies (night), decorative forest snakes (day/night).
 * - Frozen Peaks: mountain birds (day), arctic foxes, snowy owls (night),
 *   rare distant wolf silhouettes (twilight/night/cold), wind/snow drift coupling.
 * - Forgotten Kingdom: twilight/fantasy birds, mystical lantern wisps (night), foxes, owls.
 *
 * STRICT RULE: 100% decorative — NEVER collides with the player or causes damage.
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
        var depthTint: Float = 0.7f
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

    class DeerEntity {
        var active: Boolean = false
        var x: Float = 0f
        var y: Float = 0f
        var vx: Float = 0f
        var walkPhase: Float = 0f
        var grazing: Boolean = true
        var facingRight: Boolean = true
        var opacity: Float = 0.9f
    }

    class RabbitEntity {
        var active: Boolean = false
        var x: Float = 0f
        var y: Float = 0f
        var baseY: Float = 0f
        var vx: Float = 0f
        var hopPhase: Float = 0f
        var facingRight: Boolean = true
    }

    class ButterflyEntity {
        var active: Boolean = false
        var x: Float = 0f
        var y: Float = 0f
        var baseY: Float = 0f
        var vx: Float = 0f
        var flutterPhase: Float = 0f
        var hueVariant: Int = 0
    }

    class FireflyEntity {
        var active: Boolean = false
        var x: Float = 0f
        var y: Float = 0f
        var baseY: Float = 0f
        var vx: Float = 0f
        var pulsePhase: Float = 0f
        var fantasyTint: Boolean = false // gold/violet wisp in Forgotten Kingdom, warm green-gold in Emerald Forest
    }

    class WolfEntity {
        var active: Boolean = false
        var x: Float = 0f
        var y: Float = 0f
        var vx: Float = 0f
        var stridePhase: Float = 0f
        var facingRight: Boolean = true
        var opacity: Float = 0.78f
    }

    class DecorativeSnakeEntity {
        var active: Boolean = false
        var worldId: WorldId = WorldId.GOLDEN_DUNES
        var x: Float = 0f
        var y: Float = 0f
        var vx: Float = 0f
        var slitherPhase: Float = 0f
        var length: Float = 0.75f
        var facingRight: Boolean = true
    }

    val birds = Array(GameConfig.MAX_BIRDS) { BirdEntity() }
    val foxes = Array(GameConfig.MAX_FOXES) { FoxEntity() }
    val owls = Array(GameConfig.MAX_OWLS) { OwlEntity() }
    val deer = Array(GameConfig.MAX_DEER) { DeerEntity() }
    val rabbits = Array(GameConfig.MAX_RABBITS) { RabbitEntity() }
    val butterflies = Array(GameConfig.MAX_BUTTERFLIES) { ButterflyEntity() }
    val fireflies = Array(GameConfig.MAX_FIREFLIES) { FireflyEntity() }
    val wolves = Array(GameConfig.MAX_WOLVES) { WolfEntity() }
    val decorativeSnakes = Array(GameConfig.MAX_DECORATIVE_SNAKES) { DecorativeSnakeEntity() }

    private var rng = Random(3109)
    private var birdSpawnTimer: Float = 3.5f
    private var foxCooldown: Float = 24f
    private var owlCooldown: Float = 14f
    private var deerCooldown: Float = 16f
    private var rabbitCooldown: Float = 12f
    private var butterflyCooldown: Float = 6f
    private var fireflyCooldown: Float = 3.5f
    private var wolfCooldown: Float = 22f
    private var snakeCooldown: Float = 14f
    private var lastPerchedLandmarkX: Float = -999f

    var owlCallRequested: Boolean = false
        private set
    var birdFlutterRequested: Boolean = false
        private set
    var foxCallRequested: Boolean = false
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

    fun consumeFoxCall(): Boolean {
        val v = foxCallRequested
        foxCallRequested = false
        return v
    }

    fun reset(seed: Long = 3109L) {
        rng = Random(seed)
        for (b in birds) b.active = false
        for (f in foxes) f.active = false
        for (o in owls) o.active = false
        for (d in deer) d.active = false
        for (r in rabbits) r.active = false
        for (bf in butterflies) bf.active = false
        for (ff in fireflies) ff.active = false
        for (w in wolves) w.active = false
        for (s in decorativeSnakes) s.active = false

        birdSpawnTimer = 2.8f
        foxCooldown = 18f + (abs(seed % 14L)).toFloat()
        owlCooldown = 10f
        deerCooldown = 14f
        rabbitCooldown = 11f
        butterflyCooldown = 5f
        fireflyCooldown = 2.5f
        wolfCooldown = 20f
        snakeCooldown = 13f
        lastPerchedLandmarkX = -999f
        owlCallRequested = false
        birdFlutterRequested = false
        foxCallRequested = false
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
        landmarks: Array<LandmarkEntity>,
        windStrength: Float = 0.25f,
        quality: GraphicsQuality = GraphicsQuality.HIGH
    ) {
        val isNight = starOpacity > 0.42f
        val calmWeather = stormIntensity < 0.55f
        val densityMult = when (quality) {
            GraphicsQuality.LOW -> 1.65f
            GraphicsQuality.MEDIUM -> 1.15f
            else -> 1.0f
        }

        // 1. Daytime flying bird flocks & perched birds (all worlds)
        if (!isNight && calmWeather) {
            birdSpawnTimer -= dt
            if (birdSpawnTimer <= 0f) {
                birdSpawnTimer = (6.5f + rng.nextFloat() * 8.5f) * densityMult
                spawnBirdFlock(cameraRight, cameraTop, worldId, windStrength)
            }
            trySpawnPerchedBird(cameraRight, landmarks)
        }

        // 2. Rare foxes across biomes
        if (calmWeather) {
            foxCooldown -= dt
            if (foxCooldown <= 0f) {
                foxCooldown = (26f + rng.nextFloat() * 24f) * densityMult
                if (rng.nextFloat() < 0.50f) {
                    spawnRareFox(cameraRight + 2.5f, terrain)
                }
            }
        }

        // 3. Nighttime owls
        if (isNight && calmWeather) {
            owlCooldown -= dt
            if (owlCooldown <= 0f) {
                owlCooldown = (14f + rng.nextFloat() * 14f) * densityMult
                spawnNightOwl(cameraRight, cameraTop, landmarks)
            }
        }

        // 4. Emerald Forest daytime deer, rabbits & butterflies
        if (worldId == WorldId.ENCHANTED_WILDS && !isNight && calmWeather) {
            deerCooldown -= dt
            if (deerCooldown <= 0f) {
                deerCooldown = (18f + rng.nextFloat() * 18f) * densityMult
                spawnDeer(cameraRight + 3.0f, terrain)
            }
            rabbitCooldown -= dt
            if (rabbitCooldown <= 0f) {
                rabbitCooldown = (13f + rng.nextFloat() * 14f) * densityMult
                spawnRabbit(cameraRight + 2.2f, terrain)
            }
            if (quality != GraphicsQuality.LOW) {
                butterflyCooldown -= dt
                if (butterflyCooldown <= 0f) {
                    butterflyCooldown = (6.5f + rng.nextFloat() * 6.0f) * densityMult
                    spawnButterflyCluster(cameraRight + 1.5f, terrain)
                }
            }
        }

        // 5. Nighttime fireflies (Emerald Forest) & mystical lantern wisps (Forgotten Kingdom)
        if (isNight && calmWeather && (worldId == WorldId.ENCHANTED_WILDS || worldId == WorldId.BEYOND_HORIZON)) {
            fireflyCooldown -= dt
            if (fireflyCooldown <= 0f) {
                fireflyCooldown = (3.8f + rng.nextFloat() * 4.2f) * densityMult
                spawnFireflyCluster(
                    cameraRight + 1.2f,
                    terrain,
                    fantasyTint = worldId == WorldId.BEYOND_HORIZON,
                    maxPerCluster = if (quality == GraphicsQuality.LOW) 2 else 4
                )
            }
        }

        // 6. Frozen Peaks rare distant wolf silhouettes
        if (worldId == WorldId.NEON_FRONTIER && stormIntensity < 0.72f) {
            wolfCooldown -= dt
            if (wolfCooldown <= 0f) {
                wolfCooldown = (24f + rng.nextFloat() * 24f) * densityMult
                if (rng.nextFloat() < (if (isNight) 0.65f else 0.35f)) {
                    spawnDistantWolf(cameraRight + 3.2f, terrain)
                }
            }
        }

        // 7. Decorative snakes in Golden Dunes & Emerald Forest (more common at dusk/night, purely visual)
        if ((worldId == WorldId.GOLDEN_DUNES || worldId == WorldId.ENCHANTED_WILDS) && calmWeather) {
            snakeCooldown -= dt
            if (snakeCooldown <= 0f) {
                snakeCooldown = (15f + rng.nextFloat() * 16f) * densityMult
                val nightWeight = if (isNight) 0.70f else 0.45f
                if (rng.nextFloat() < nightWeight) {
                    spawnDecorativeSnake(worldId, cameraRight + 2.5f, terrain)
                }
            }
        }

        updateBirds(dt, playerX, cameraLeft, cameraRight, windStrength)
        updateFoxes(dt, playerX, cameraLeft, cameraRight, terrain)
        updateOwls(dt, playerX, cameraLeft, cameraRight, isNight)
        updateDeer(dt, playerX, cameraLeft, cameraRight, terrain)
        updateRabbits(dt, playerX, cameraLeft, cameraRight, terrain)
        updateButterflies(dt, cameraLeft, cameraRight, windStrength, isNight)
        updateFireflies(dt, cameraLeft, cameraRight, windStrength, isNight)
        updateWolves(dt, cameraLeft, cameraRight, terrain)
        updateDecorativeSnakes(dt, cameraLeft, cameraRight, terrain)
    }

    private fun spawnBirdFlock(cameraRight: Float, cameraTop: Float, worldId: WorldId, windStrength: Float) {
        val count = if (worldId == WorldId.GOLDEN_DUNES) 2 + rng.nextInt(3) else 3 + rng.nextInt(4)
        val baseY = cameraTop - 1.4f - rng.nextFloat() * 3.0f
        val flyingLeft = rng.nextFloat() < 0.72f
        val windDrift = windStrength * 0.85f
        val baseSpeed = if (flyingLeft) -(2.4f + rng.nextFloat() * 1.9f + windDrift) else (2.2f + rng.nextFloat() * 1.6f)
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

    private fun spawnDeer(spawnX: Float, terrain: TerrainSystem) {
        if (terrain.isInsideGap(spawnX)) return
        val slot = deer.firstOrNull { !it.active } ?: return
        slot.active = true
        slot.x = spawnX
        slot.y = terrain.getBaseHeightAt(spawnX) + 0.04f
        slot.vx = 0f
        slot.walkPhase = 0f
        slot.grazing = true
        slot.facingRight = rng.nextBoolean()
        slot.opacity = 0.88f
    }

    private fun spawnRabbit(spawnX: Float, terrain: TerrainSystem) {
        if (terrain.isInsideGap(spawnX)) return
        val slot = rabbits.firstOrNull { !it.active } ?: return
        slot.active = true
        slot.x = spawnX
        slot.baseY = terrain.getBaseHeightAt(spawnX)
        slot.y = slot.baseY
        slot.facingRight = rng.nextBoolean()
        slot.vx = if (slot.facingRight) 2.2f else -1.8f
        slot.hopPhase = rng.nextFloat() * 6.28f
    }

    private fun spawnButterflyCluster(spawnX: Float, terrain: TerrainSystem) {
        val count = 2 + rng.nextInt(2)
        val ground = terrain.getBaseHeightAt(spawnX)
        var spawned = 0
        for (i in butterflies.indices) {
            if (spawned >= count) break
            val bf = butterflies[i]
            if (bf.active) continue
            bf.active = true
            bf.x = spawnX + spawned * 0.7f
            bf.baseY = ground + 0.85f + rng.nextFloat() * 1.35f
            bf.y = bf.baseY
            bf.vx = -0.45f - rng.nextFloat() * 0.55f
            bf.flutterPhase = rng.nextFloat() * 6.28f
            bf.hueVariant = rng.nextInt(3)
            spawned++
        }
    }

    private fun spawnFireflyCluster(spawnX: Float, terrain: TerrainSystem, fantasyTint: Boolean, maxPerCluster: Int) {
        val ground = terrain.getBaseHeightAt(spawnX)
        var spawned = 0
        for (i in fireflies.indices) {
            if (spawned >= maxPerCluster) break
            val ff = fireflies[i]
            if (ff.active) continue
            ff.active = true
            ff.x = spawnX + rng.nextFloat() * 3.5f
            ff.baseY = ground + 0.65f + rng.nextFloat() * 2.2f
            ff.y = ff.baseY
            ff.vx = -0.25f - rng.nextFloat() * 0.35f
            ff.pulsePhase = rng.nextFloat() * 6.28f
            ff.fantasyTint = fantasyTint
            spawned++
        }
    }

    private fun spawnDistantWolf(spawnX: Float, terrain: TerrainSystem) {
        if (terrain.isInsideGap(spawnX)) return
        val slot = wolves.firstOrNull { !it.active } ?: return
        slot.active = true
        slot.x = spawnX
        slot.y = terrain.getBaseHeightAt(spawnX) + 0.08f
        slot.facingRight = rng.nextFloat() < 0.6f
        slot.vx = if (slot.facingRight) 2.4f else -2.1f
        slot.stridePhase = 0f
        slot.opacity = 0.76f
    }

    private fun spawnDecorativeSnake(worldId: WorldId, spawnX: Float, terrain: TerrainSystem) {
        if (terrain.isInsideGap(spawnX)) return
        val slot = decorativeSnakes.firstOrNull { !it.active } ?: return
        slot.active = true
        slot.worldId = worldId
        slot.x = spawnX
        slot.y = terrain.getBaseHeightAt(spawnX)
        slot.facingRight = rng.nextBoolean()
        slot.vx = if (slot.facingRight) 1.05f else -0.95f
        slot.slitherPhase = rng.nextFloat() * 6.28f
        slot.length = 0.65f + rng.nextFloat() * 0.28f
    }

    private fun updateBirds(dt: Float, playerX: Float, cameraLeft: Float, cameraRight: Float, windStrength: Float) {
        for (i in birds.indices) {
            val b = birds[i]
            if (!b.active) continue
            if (b.perched) {
                if (abs(b.x - playerX) < 6.5f) {
                    b.perched = false
                    b.scaredAway = true
                    b.vx = 3.2f + rng.nextFloat() * 2.4f
                    b.vy = 2.6f + rng.nextFloat() * 1.2f
                    birdFlutterRequested = true
                }
            } else {
                b.wingPhase += b.wingSpeed * dt
                b.x += (b.vx - windStrength * 0.35f) * dt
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
                foxCallRequested = true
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

    private fun updateDeer(dt: Float, playerX: Float, cameraLeft: Float, cameraRight: Float, terrain: TerrainSystem) {
        for (i in deer.indices) {
            val d = deer[i]
            if (!d.active) continue
            if (d.grazing && abs(d.x - playerX) < 9.5f) {
                d.grazing = false
                d.facingRight = true
                d.vx = 3.8f
            }
            if (!d.grazing) {
                d.x += d.vx * dt
                d.walkPhase += dt * 9.5f
                if (!terrain.isInsideGap(d.x)) {
                    d.y = terrain.getBaseHeightAt(d.x) + 0.04f
                } else {
                    d.opacity = (d.opacity - dt * 2.2f).coerceAtLeast(0f)
                }
            }
            if (d.opacity <= 0.02f || d.x < cameraLeft - 6f || d.x > cameraRight + 11f) {
                d.active = false
            }
        }
    }

    private fun updateRabbits(dt: Float, playerX: Float, cameraLeft: Float, cameraRight: Float, terrain: TerrainSystem) {
        for (i in rabbits.indices) {
            val r = rabbits[i]
            if (!r.active) continue
            if (abs(r.x - playerX) < 7.0f) {
                r.facingRight = true
                r.vx = 3.6f
            }
            r.x += r.vx * dt
            r.hopPhase += dt * 8.5f
            if (!terrain.isInsideGap(r.x)) {
                r.baseY = terrain.getBaseHeightAt(r.x)
                r.y = r.baseY + abs(sin(r.hopPhase)) * 0.28f
            } else {
                r.active = false
                continue
            }
            if (r.x < cameraLeft - 5f || r.x > cameraRight + 10f) {
                r.active = false
            }
        }
    }

    private fun updateButterflies(dt: Float, cameraLeft: Float, cameraRight: Float, windStrength: Float, isNight: Boolean) {
        for (i in butterflies.indices) {
            val bf = butterflies[i]
            if (!bf.active) continue
            if (isNight) {
                bf.active = false
                continue
            }
            bf.flutterPhase += dt * 11.5f
            bf.x += (bf.vx - windStrength * 0.5f) * dt
            bf.y = bf.baseY + sin(bf.flutterPhase * 0.45f) * 0.32f
            if (bf.x < cameraLeft - 4f || bf.x > cameraRight + 9f) {
                bf.active = false
            }
        }
    }

    private fun updateFireflies(dt: Float, cameraLeft: Float, cameraRight: Float, windStrength: Float, isNight: Boolean) {
        for (i in fireflies.indices) {
            val ff = fireflies[i]
            if (!ff.active) continue
            if (!isNight) {
                ff.active = false
                continue
            }
            ff.pulsePhase += dt * 3.8f
            ff.x += (ff.vx - windStrength * 0.25f) * dt
            ff.y = ff.baseY + sin(ff.pulsePhase * 0.7f) * 0.22f
            if (ff.x < cameraLeft - 4f || ff.x > cameraRight + 9f) {
                ff.active = false
            }
        }
    }

    private fun updateWolves(dt: Float, cameraLeft: Float, cameraRight: Float, terrain: TerrainSystem) {
        for (i in wolves.indices) {
            val w = wolves[i]
            if (!w.active) continue
            w.x += w.vx * dt
            w.stridePhase += dt * 8.0f
            if (!terrain.isInsideGap(w.x)) {
                w.y = terrain.getBaseHeightAt(w.x) + 0.08f
            } else {
                w.opacity = (w.opacity - dt * 2.0f).coerceAtLeast(0f)
            }
            if (w.opacity <= 0.02f || w.x < cameraLeft - 6f || w.x > cameraRight + 11f) {
                w.active = false
            }
        }
    }

    private fun updateDecorativeSnakes(dt: Float, cameraLeft: Float, cameraRight: Float, terrain: TerrainSystem) {
        for (i in decorativeSnakes.indices) {
            val s = decorativeSnakes[i]
            if (!s.active) continue
            s.slitherPhase += dt * 6.5f
            s.x += s.vx * dt
            if (!terrain.isInsideGap(s.x)) {
                s.y = terrain.getBaseHeightAt(s.x)
            } else {
                s.active = false
                continue
            }
            if (s.x < cameraLeft - 4f || s.x > cameraRight + 10f) {
                s.active = false
            }
        }
    }
}
