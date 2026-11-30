package com.android.nafijrahaman.tepantor.game.rendering

import com.android.nafijrahaman.tepantor.data.models.GraphicsQuality
import com.android.nafijrahaman.tepantor.data.models.WorldConfig
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.GameEngine
import com.android.nafijrahaman.tepantor.game.entities.CollectibleKind
import com.android.nafijrahaman.tepantor.game.entities.LandmarkKind
import com.android.nafijrahaman.tepantor.game.entities.ObstacleCategory
import com.android.nafijrahaman.tepantor.game.entities.ObstacleKind
import com.android.nafijrahaman.tepantor.game.particles.ParticleStyle
import com.android.nafijrahaman.tepantor.game.powers.MagicalPowerType
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Renders world-space landmarks, living ambient wildlife, biome-crafted continuous terrain
 * (strictly aligned with TerrainSystem physics height), elevated paths, readable obstacles,
 * collectibles, articulated Nomad Traveler + Eagle Companion, biome particles, and
 * adaptive foreground parallax flora.
 */
class EntityRenderer(
    private val livingSceneryRenderer: LivingSceneryRenderer = LivingSceneryRenderer()
) {

    private val characterAndEagleRenderer = CharacterAndEagleRenderer()

    fun render(
        batch: DynamicBatch2D,
        worldMvp: FloatArray,
        engine: GameEngine,
        quality: GraphicsQuality = GraphicsQuality.HIGH
    ) {
        val cam = engine.camera
        val world = engine.worldConfig
        val pal = world.palette

        batch.begin()

        // 1. Midground biome landmarks & decorative wind-swaying trees/shrubs/flora behind terrain crest
        renderLandmarks(batch, engine, world)
        livingSceneryRenderer.renderDecorativeFlora(batch, engine, world, depthLayer = 0)

        // 2. Living ambient wildlife (birds, foxes, owls + deer, rabbits, butterflies, fireflies, wolves, decorative snakes)
        renderWildlife(batch, engine, world)
        livingSceneryRenderer.renderExpandedWildlife(batch, engine, world)

        // 3. Biome-crafted continuous terrain + crisp chasm cliff drop-offs
        renderTerrain(batch, engine, world, quality)
        livingSceneryRenderer.renderChasmCliffs(batch, engine, world)

        // 4. Elevated hidden platforms
        renderPlatforms(batch, engine, world)

        // 5. Biome-styled obstacles with soft ground contact shadows
        renderObstacles(batch, engine, world)

        // 6. Collectibles (faceted shards, ancient artifacts, and Bengali folklore magical powers)
        renderCollectibles(batch, engine, world)

        // 6b. Active forward-moving Thunder Power lightning waves
        renderThunderWaves(batch, engine)

        // 7. Ground contact shadow + upgraded Nomad Traveler + Eagle Companion
        characterAndEagleRenderer.renderPlayerShadow(batch, engine)
        characterAndEagleRenderer.renderPlayer(batch, engine, world)
        characterAndEagleRenderer.renderEagleCompanion(batch, engine, world)

        // 8. Biome-context particles (sand, snow, floating leaves, rain, wind, sparks)
        renderParticles(batch, engine)

        // 8b. Interactive mystical folklore gameplay rockets & unmistakable right-edge warning indicators
        //     Rendered crisply above weather/fog and identical across LOW/MEDIUM/HIGH/AUTO
        livingSceneryRenderer.renderGameplayRocketsAndWarnings(batch, engine)

        // 9. Adaptive foreground parallax flora rim at very bottom edge (skipping chasm gaps)
        if (quality.enableDetailedFoliage) {
            livingSceneryRenderer.renderDecorativeFlora(batch, engine, world, depthLayer = 1)
            renderForegroundParallax(batch, engine, world)
        }

        // Soft ground depth fade at bottom of viewport
        val hor = engine.environment.skyHorizon
        batch.addGradientQuad(
            cam.left, cam.bottom, cam.right, cam.bottom + 0.90f,
            pal.terrainFill.r * 0.58f, pal.terrainFill.g * 0.58f, pal.terrainFill.b * 0.62f, 0.45f,
            hor.r, hor.g, hor.b, 0.0f
        )

        batch.flushSolid(worldMvp)
        batch.flushGlow(worldMvp, additive = true)
    }

    private fun renderWildlife(batch: DynamicBatch2D, engine: GameEngine, world: WorldConfig) {
        val cam = engine.camera
        val darkR = world.palette.nearRidge.r * 0.45f
        val darkG = world.palette.nearRidge.g * 0.42f
        val darkB = world.palette.nearRidge.b * 0.50f

        for (i in engine.wildlife.birds.indices) {
            val b = engine.wildlife.birds[i]
            if (!b.active) continue
            if (b.x < cam.left - 2f || b.x > cam.right + 2f) continue

            val s = 0.24f * b.scale
            val alpha = (0.48f + b.depthTint * 0.46f).coerceIn(0.4f, 0.95f)
            val r = darkR * (0.7f + 0.3f * b.depthTint)
            val g = darkG * (0.7f + 0.3f * b.depthTint)
            val bl = darkB * (0.7f + 0.3f * b.depthTint)

            if (b.perched) {
                batch.addEllipse(b.x, b.y + s * 0.42f, s * 0.48f, s * 0.32f, 8, r, g, bl, alpha)
                batch.addCircle(b.x + s * 0.34f, b.y + s * 0.72f, s * 0.22f, 8, r, g, bl, alpha)
                batch.addLineSegment(
                    b.x - s * 0.25f, b.y + s * 0.35f,
                    b.x - s * 0.78f, b.y + s * 0.14f,
                    s * 0.18f, r, g, bl, alpha
                )
            } else {
                val flap = sin(b.wingPhase) * s * 0.72f
                val wingX = s * 1.15f
                val dir = if (b.vx >= 0f) 1f else -1f
                batch.addLineSegment(b.x, b.y, b.x - wingX * dir, b.y + flap, s * 0.22f, r, g, bl, alpha)
                batch.addLineSegment(b.x, b.y, b.x + wingX * 0.78f * dir, b.y + flap * 0.85f, s * 0.20f, r, g, bl, alpha)
                batch.addEllipse(b.x, b.y - s * 0.04f, s * 0.34f, s * 0.14f, 6, r, g, bl, alpha)
            }
        }

        for (i in engine.wildlife.foxes.indices) {
            val f = engine.wildlife.foxes[i]
            if (!f.active || f.opacity <= 0.02f) continue
            if (f.x < cam.left - 2f || f.x > cam.right + 2f) continue

            val dir = if (f.facingRight) 1f else -1f
            val a = f.opacity
            // Arctic white fox in Frozen Peaks, warm russet fox in other worlds
            val isArctic = world.id == WorldId.NEON_FRONTIER
            val foxR = if (isArctic) 0.90f else 0.72f
            val foxG = if (isArctic) 0.93f else 0.34f
            val foxB = if (isArctic) 0.97f else 0.16f
            val legSwing = if (f.fleeing) sin(f.runCycle) * 0.18f else 0f

            batch.addEllipse(f.x, f.y + 0.03f, 0.42f, 0.07f, 10, 0.05f, 0.04f, 0.08f, 0.26f * a)
            batch.addLineSegment(
                f.x - 0.28f * dir, f.y + 0.36f,
                f.x - 0.72f * dir, f.y + 0.46f + sin(f.runCycle * 0.7f) * 0.04f,
                0.15f, foxR, foxG, foxB, a
            )
            batch.addCircle(f.x - 0.74f * dir, f.y + 0.47f, 0.075f, 6, 0.96f, 0.94f, 0.88f, a)
            batch.addLineSegment(f.x - 0.18f * dir, f.y + 0.30f, f.x - (0.20f + legSwing) * dir, f.y + 0.02f, 0.07f, 0.18f, 0.14f, 0.16f, a)
            batch.addLineSegment(f.x + 0.18f * dir, f.y + 0.30f, f.x + (0.20f + legSwing) * dir, f.y + 0.02f, 0.07f, 0.18f, 0.14f, 0.16f, a)
            batch.addEllipse(f.x, f.y + 0.34f, 0.34f, 0.14f, 10, foxR, foxG, foxB, a)
            val hx = f.x + 0.36f * dir
            val hy = f.y + 0.46f
            batch.addEllipse(hx, hy, 0.16f, 0.11f, 8, foxR * 1.04f, foxG * 1.03f, foxB, a)
            batch.addTriangle(
                hx - 0.04f * dir, hy + 0.08f, foxR, foxG, foxB, a,
                hx + 0.05f * dir, hy + 0.08f, foxR, foxG, foxB, a,
                hx, hy + 0.22f, 0.22f, 0.16f, 0.16f, a
            )
        }

        for (i in engine.wildlife.owls.indices) {
            val o = engine.wildlife.owls[i]
            if (!o.active) continue
            if (o.x < cam.left - 2f || o.x > cam.right + 2f) continue

            val s = 0.34f * o.scale
            val owlR = if (world.id == WorldId.NEON_FRONTIER) 0.84f else 0.20f
            val owlG = if (world.id == WorldId.NEON_FRONTIER) 0.88f else 0.17f
            val owlB = if (world.id == WorldId.NEON_FRONTIER) 0.94f else 0.19f
            if (o.perched) {
                batch.addEllipse(o.x, o.y + s * 0.62f, s * 0.42f, s * 0.58f, 10, owlR, owlG, owlB, 0.94f)
                batch.addCircle(o.x, o.y + s * 1.18f, s * 0.34f, 10, owlR, owlG, owlB, 0.96f)
                batch.addTriangle(
                    o.x - s * 0.28f, o.y + s * 1.38f, owlR, owlG, owlB, 0.96f,
                    o.x - s * 0.08f, o.y + s * 1.44f, owlR, owlG, owlB, 0.96f,
                    o.x - s * 0.24f, o.y + s * 1.66f, owlR, owlG, owlB, 0.96f
                )
                batch.addTriangle(
                    o.x + s * 0.28f, o.y + s * 1.38f, owlR, owlG, owlB, 0.96f,
                    o.x + s * 0.08f, o.y + s * 1.44f, owlR, owlG, owlB, 0.96f,
                    o.x + s * 0.24f, o.y + s * 1.66f, owlR, owlG, owlB, 0.96f
                )
                batch.addCircle(o.x - s * 0.11f, o.y + s * 1.20f, s * 0.06f, 6, 0.98f, 0.84f, 0.36f, 0.95f)
                batch.addCircle(o.x + s * 0.11f, o.y + s * 1.20f, s * 0.06f, 6, 0.98f, 0.84f, 0.36f, 0.95f)
            } else {
                val flap = sin(o.wingPhase) * s * 0.65f
                batch.addLineSegment(o.x, o.y, o.x - s * 1.55f, o.y + flap, s * 0.36f, owlR, owlG, owlB, 0.88f)
                batch.addLineSegment(o.x, o.y, o.x + s * 1.45f, o.y + flap * 0.92f, s * 0.34f, owlR, owlG, owlB, 0.88f)
                batch.addEllipse(o.x, o.y, s * 0.48f, s * 0.26f, 8, owlR, owlG, owlB, 0.92f)
            }
        }
    }

    private fun renderLandmarks(batch: DynamicBatch2D, engine: GameEngine, world: WorldConfig) {
        val cam = engine.camera
        val rTone = world.palette.ruinTone
        val crest = world.palette.terrainCrest
        val glow = world.palette.accentGlow
        val light = (0.64f + engine.environment.ambientLightFactor * 0.40f).coerceIn(0.55f, 1.04f)

        for (i in engine.landmarks.indices) {
            val lm = engine.landmarks[i]
            if (!lm.active) continue
            if (lm.x + lm.width < cam.left - 2.5f || lm.x - lm.width > cam.right + 2.5f) continue

            val base = lm.y - 0.6f
            val h = lm.height
            val w = lm.width

            when (lm.kind) {
                LandmarkKind.SANDSTONE_ARCH -> {
                    val pillarW = w * 0.22f
                    batch.addQuad(lm.x - w * 0.5f, base, pillarW, h, rTone.r * light, rTone.g * light, rTone.b * light, 0.92f)
                    batch.addQuad(lm.x + w * 0.5f - pillarW, base, pillarW, h * 0.92f, rTone.r * 0.86f * light, rTone.g * 0.86f * light, rTone.b * 0.86f * light, 0.92f)
                    batch.addQuad(lm.x - w * 0.56f, base + h * 0.84f, w * 1.12f, h * 0.16f, rTone.r * 1.08f * light, rTone.g * 1.02f * light, rTone.b * 0.94f * light, 0.94f)
                    // Sunlit stone rim
                    batch.addQuad(lm.x - w * 0.56f, base + h * 0.98f, w * 1.12f, 0.08f, crest.r * light, crest.g * light, crest.b * light, 0.82f)
                    batch.addGlowDisc(lm.x, base + h * 0.62f, 0.72f, glow.r, glow.g, glow.b, 0.14f)
                }
                LandmarkKind.RUINED_OBELISK -> {
                    batch.addTriangle(
                        lm.x - w * 0.24f, base, rTone.r * light, rTone.g * light, rTone.b * light, 0.92f,
                        lm.x + w * 0.24f, base, rTone.r * 0.78f * light, rTone.g * 0.78f * light, rTone.b * 0.78f * light, 0.92f,
                        lm.x, base + h * 1.14f, crest.r * 0.92f * light, crest.g * 0.90f * light, crest.b * 0.88f * light, 0.94f
                    )
                    batch.addGlowDisc(lm.x, base + h * 0.86f, 0.46f, glow.r, glow.g, glow.b, 0.18f)
                }
                LandmarkKind.GLOWING_TREE -> {
                    // Lush layered hand-painted broadleaf & pine canopy for Emerald Forest
                    val barkR = 0.28f * light; val barkG = 0.19f * light; val barkB = 0.13f * light
                    val foliageDeepR = 0.12f * light; val foliageDeepG = 0.30f * light; val foliageDeepB = 0.16f * light
                    val foliageLitR = 0.26f * light; val foliageLitG = 0.52f * light; val foliageLitB = 0.24f * light
                    val foliageSunR = 0.52f * light; val foliageSunG = 0.74f * light; val foliageSunB = 0.30f * light
                    batch.addQuad(lm.x - 0.24f, base, 0.48f, h * 0.80f, barkR, barkG, barkB, 0.95f)
                    batch.addCircle(lm.x - w * 0.24f, base + h * 0.70f, w * 0.34f, 12, foliageDeepR, foliageDeepG, foliageDeepB, 0.92f)
                    batch.addCircle(lm.x + w * 0.22f, base + h * 0.74f, w * 0.32f, 12, foliageDeepR, foliageDeepG, foliageDeepB, 0.92f)
                    batch.addCircle(lm.x, base + h * 0.88f, w * 0.46f, 14, foliageLitR, foliageLitG, foliageLitB, 0.94f)
                    batch.addCircle(lm.x + w * 0.10f, base + h * 0.98f, w * 0.26f, 10, foliageSunR, foliageSunG, foliageSunB, 0.86f)
                    batch.addGlowDisc(lm.x, base + h * 0.90f, w * 0.54f, glow.r, glow.g, glow.b, 0.14f)
                }
                LandmarkKind.FLOATING_CRYSTAL_SPIRE -> {
                    if (world.id == WorldId.ENCHANTED_WILDS) {
                        // Tall mossy pine tree in Emerald Forest
                        val barkR = 0.26f * light; val barkG = 0.18f * light; val barkB = 0.12f * light
                        batch.addQuad(lm.x - 0.18f, base, 0.36f, h * 0.68f, barkR, barkG, barkB, 0.94f)
                        for (tier in 0 until 3) {
                            val ty = base + h * (0.35f + tier * 0.26f)
                            val tw = w * (0.48f - tier * 0.10f)
                            val th = h * 0.42f
                            batch.addTriangle(
                                lm.x - tw, ty, 0.13f * light, 0.34f * light, 0.18f * light, 0.94f,
                                lm.x + tw, ty, 0.10f * light, 0.28f * light, 0.15f * light, 0.94f,
                                lm.x, ty + th, 0.34f * light, 0.62f * light, 0.28f * light, 0.95f
                            )
                        }
                    } else {
                        // Glacial ice spire in Frozen Peaks / ancient rune monolith
                        batch.addTriangle(
                            lm.x - 0.52f, base, rTone.r * 0.72f * light, rTone.g * 0.82f * light, rTone.b * 0.92f * light, 0.92f,
                            lm.x + 0.52f, base, rTone.r * 0.56f * light, rTone.g * 0.66f * light, rTone.b * 0.80f * light, 0.92f,
                            lm.x, base + h * 1.18f, crest.r * light, crest.g * light, crest.b * light, 0.96f
                        )
                        batch.addGlowDisc(lm.x, base + h * 0.72f, 0.90f, glow.r, glow.g, glow.b, 0.18f)
                    }
                }
                LandmarkKind.NEON_PYLON -> {
                    // Snow-capped glacial rock pillar / alpine cairn in Frozen Peaks
                    batch.addTriangle(
                        lm.x - 0.62f, base, 0.26f * light, 0.36f * light, 0.48f * light, 0.94f,
                        lm.x + 0.58f, base, 0.18f * light, 0.26f * light, 0.38f * light, 0.94f,
                        lm.x - 0.08f, base + h * 1.06f, 0.78f * light, 0.88f * light, 0.96f * light, 0.96f
                    )
                    batch.addTriangle(
                        lm.x - 0.10f, base + h * 0.62f, 0.84f * light, 0.92f * light, 0.99f * light, 0.96f,
                        lm.x + 0.38f, base + h * 0.48f, 0.68f * light, 0.80f * light, 0.92f * light, 0.92f,
                        lm.x - 0.08f, base + h * 1.06f, 0.96f * light, 0.98f * light, 1.0f * light, 0.98f
                    )
                    batch.addGlowDisc(lm.x, base + h * 0.92f, 0.72f, glow.r, glow.g, glow.b, 0.16f)
                }
                LandmarkKind.CONVERGENCE_RING -> {
                    // Ancient Forgotten Kingdom bronze sanctuary arch & sunlit stone ring
                    val cy = base + h * 0.72f
                    val radius = w * 0.42f
                    // Twin weathered stone buttresses supporting the bronze medallion
                    batch.addQuad(lm.x - radius - 0.18f, base, 0.34f, h * 0.76f, rTone.r * light, rTone.g * light, rTone.b * light, 0.94f)
                    batch.addQuad(lm.x + radius - 0.16f, base, 0.34f, h * 0.72f, rTone.r * 0.85f * light, rTone.g * 0.85f * light, rTone.b * 0.85f * light, 0.94f)
                    val segs = 16
                    for (s in 0 until segs) {
                        val a0 = (s * Math.PI * 2.0 / segs).toFloat()
                        val a1 = ((s + 1) * Math.PI * 2.0 / segs).toFloat()
                        batch.addLineSegment(
                            lm.x + cos(a0) * radius, cy + sin(a0) * radius,
                            lm.x + cos(a1) * radius, cy + sin(a1) * radius,
                            0.14f, crest.r * light, crest.g * light, crest.b * light, 0.88f
                        )
                    }
                    batch.addGlowDisc(lm.x, cy, radius * 1.15f, glow.r, glow.g, glow.b, 0.18f)
                }
            }
        }
    }

    private fun renderTerrain(
        batch: DynamicBatch2D,
        engine: GameEngine,
        world: WorldConfig,
        quality: GraphicsQuality
    ) {
        val cam = engine.camera
        val fill = world.palette.terrainFill
        val crest = world.palette.terrainCrest
        val ruin = world.palette.ruinTone
        val light = engine.environment.ambientLightFactor
        val deepBottom = cam.bottom - 3.5f

        val step = 0.38f
        val startX = (floor(cam.left / step) * step) - step
        val endX = cam.right + step * 2f

        val topR = (fill.r * (0.66f + light * 0.40f)).coerceIn(0f, 1f)
        val topG = (fill.g * (0.66f + light * 0.40f)).coerceIn(0f, 1f)
        val topB = (fill.b * (0.68f + light * 0.38f)).coerceIn(0f, 1f)
        val subR = ((fill.r * 0.55f + ruin.r * 0.45f) * (0.64f + light * 0.38f)).coerceIn(0f, 1f)
        val subG = ((fill.g * 0.55f + ruin.g * 0.45f) * (0.64f + light * 0.38f)).coerceIn(0f, 1f)
        val subB = ((fill.b * 0.55f + ruin.b * 0.45f) * (0.66f + light * 0.36f)).coerceIn(0f, 1f)
        val crestR = (crest.r * (0.70f + light * 0.34f)).coerceIn(0f, 1f)
        val crestG = (crest.g * (0.70f + light * 0.34f)).coerceIn(0f, 1f)
        val crestB = (crest.b * (0.72f + light * 0.32f)).coerceIn(0f, 1f)
        val rockR = ((ruin.r * 0.74f + fill.r * 0.26f) * (0.66f + light * 0.38f)).coerceIn(0f, 1f)
        val rockG = ((ruin.g * 0.74f + fill.g * 0.26f) * (0.66f + light * 0.38f)).coerceIn(0f, 1f)
        val rockB = ((ruin.b * 0.74f + fill.b * 0.26f) * (0.68f + light * 0.36f)).coerceIn(0f, 1f)

        var x = startX
        while (x < endX) {
            val nextX = x + step
            val midX = (x + nextX) * 0.5f
            if (!engine.terrain.isInsideGap(midX)) {
                val base0 = engine.terrain.getBaseHeightAt(x)
                val base1 = engine.terrain.getBaseHeightAt(nextX)
                val surf0 = engine.terrain.getSurfaceHeightAt(x)
                val surf1 = engine.terrain.getSurfaceHeightAt(nextX)
                val onRock = (surf0 - base0 > 0.04f) || (surf1 - base1 > 0.04f)

                val dr = topR * 0.42f
                val dg = topG * 0.42f
                val db = topB * 0.46f

                // Deep earth / bedrock base
                batch.addTriangle(
                    x, deepBottom, dr, dg, db, 1f,
                    nextX, deepBottom, dr, dg, db, 1f,
                    nextX, base1 - 0.55f, topR, topG, topB, 1f
                )
                batch.addTriangle(
                    x, deepBottom, dr, dg, db, 1f,
                    nextX, base1 - 0.55f, topR, topG, topB, 1f,
                    x, base0 - 0.55f, topR, topG, topB, 1f
                )

                // Stratified upper soil / sandstone / frost shelf layer
                batch.addTriangle(
                    x, base0 - 0.55f, topR, topG, topB, 1f,
                    nextX, base1 - 0.55f, topR, topG, topB, 1f,
                    nextX, base1, subR, subG, subB, 1f
                )
                batch.addTriangle(
                    x, base0 - 0.55f, topR, topG, topB, 1f,
                    nextX, base1, subR, subG, subB, 1f,
                    x, base0, subR, subG, subB, 1f
                )

                // Traversable rock formation strictly matching TerrainSystem physics surface
                if (onRock) {
                    batch.addTriangle(
                        x, base0 - 0.14f, topR * 0.85f, topG * 0.85f, topB * 0.88f, 1f,
                        nextX, base1 - 0.14f, topR * 0.85f, topG * 0.85f, topB * 0.88f, 1f,
                        nextX, surf1, rockR, rockG, rockB, 1f
                    )
                    batch.addTriangle(
                        x, base0 - 0.14f, topR * 0.85f, topG * 0.85f, topB * 0.88f, 1f,
                        nextX, surf1, rockR, rockG, rockB, 1f,
                        x, surf0, rockR, rockG, rockB, 1f
                    )
                    val rimDepth = if (world.id == WorldId.NEON_FRONTIER) 0.24f else 0.18f
                    batch.addTriangle(
                        x, surf0 - rimDepth, rockR, rockG, rockB, 1f,
                        nextX, surf1 - rimDepth, rockR, rockG, rockB, 1f,
                        nextX, surf1, crestR, crestG, crestB, 0.96f
                    )
                    batch.addTriangle(
                        x, surf0 - rimDepth, rockR, rockG, rockB, 1f,
                        nextX, surf1, crestR, crestG, crestB, 0.96f,
                        x, surf0, crestR, crestG, crestB, 0.96f
                    )
                } else {
                    val rimDepth = when (world.id) {
                        WorldId.ENCHANTED_WILDS -> 0.28f
                        WorldId.NEON_FRONTIER -> 0.30f
                        else -> 0.24f
                    }
                    batch.addTriangle(
                        x, base0 - rimDepth, subR, subG, subB, 1f,
                        nextX, base1 - rimDepth, subR, subG, subB, 1f,
                        nextX, base1, crestR, crestG, crestB, 0.98f
                    )
                    batch.addTriangle(
                        x, base0 - rimDepth, subR, subG, subB, 1f,
                        nextX, base1, crestR, crestG, crestB, 0.98f,
                        x, base0, crestR, crestG, crestB, 0.98f
                    )
                }
            }
            x = nextX
        }

        // Biome-specific surface flora, stones, snow tufts, and ancient masonry along ground crest
        val tuftSpacing = if (quality == GraphicsQuality.LOW) 4.4f else 2.8f
        val firstTuft = floor(cam.left / tuftSpacing).toInt()
        val lastTuft = floor(cam.right / tuftSpacing).toInt() + 1
        val swayBase = engine.player.animClock * (1.8f + engine.environment.windStrength * 3.0f)
        for (k in firstTuft..lastTuft) {
            val hash = ((k * 37 + 13) and 15)
            if (hash > 9) continue
            val gx = k * tuftSpacing + (hash * 0.18f)
            if (engine.terrain.isInsideGap(gx)) continue
            val gy = engine.terrain.getSurfaceHeightAt(gx)
            val sway = sin(swayBase + k * 0.9f) * (0.06f + engine.environment.windStrength * 0.10f)

            when (world.id) {
                WorldId.GOLDEN_DUNES -> {
                    if (hash < 6) {
                        // Sun-bleached desert grass & dune scrub
                        batch.addLineSegment(gx, gy - 0.04f, gx - 0.09f + sway, gy + 0.25f, 0.045f, crestR * 0.82f, crestG * 0.74f, crestB * 0.52f, 0.88f)
                        batch.addLineSegment(gx + 0.05f, gy - 0.04f, gx + 0.04f + sway * 1.2f, gy + 0.34f, 0.045f, crestR * 0.88f, crestG * 0.80f, crestB * 0.56f, 0.90f)
                    } else {
                        // Smooth desert sandstone pebbles
                        batch.addEllipse(gx, gy + 0.04f, 0.16f, 0.065f, 8, rockR, rockG, rockB, 0.90f)
                    }
                }
                WorldId.ENCHANTED_WILDS -> {
                    if (hash < 7) {
                        // Lush emerald woodland fern blades
                        batch.addLineSegment(gx, gy - 0.04f, gx - 0.14f + sway, gy + 0.30f, 0.055f, crestR * 0.78f, crestG * 0.92f, crestB * 0.72f, 0.92f)
                        batch.addLineSegment(gx + 0.04f, gy - 0.04f, gx + 0.04f + sway * 1.15f, gy + 0.42f, 0.055f, crestR, crestG, crestB, 0.95f)
                        batch.addLineSegment(gx + 0.10f, gy - 0.04f, gx + 0.20f + sway, gy + 0.28f, 0.050f, crestR * 0.84f, crestG * 0.95f, crestB * 0.76f, 0.90f)
                    } else {
                        // Moss-covered forest stone
                        batch.addEllipse(gx, gy + 0.05f, 0.18f, 0.08f, 8, rockR, rockG, rockB, 0.92f)
                        batch.addEllipse(gx, gy + 0.09f, 0.13f, 0.04f, 8, crestR, crestG, crestB, 0.90f)
                    }
                }
                WorldId.NEON_FRONTIER -> {
                    if (hash < 6) {
                        // Frost-glazed ice pebbles & snow drifts
                        batch.addEllipse(gx, gy + 0.03f, 0.22f, 0.06f, 8, crestR, crestG, crestB, 0.92f)
                    } else {
                        // Small alpine slate rock with snow cap
                        batch.addTriangle(
                            gx - 0.14f, gy, rockR * 0.8f, rockG * 0.85f, rockB * 0.95f, 0.92f,
                            gx + 0.14f, gy, rockR * 0.6f, rockG * 0.70f, rockB * 0.82f, 0.92f,
                            gx, gy + 0.22f, crestR, crestG, crestB, 0.96f
                        )
                    }
                }
                WorldId.BEYOND_HORIZON -> {
                    if (hash < 6) {
                        // Ancient weathered stone curb & gilded moss tuft
                        batch.addQuad(gx - 0.16f, gy - 0.04f, 0.32f, 0.12f, rockR, rockG, rockB, 0.92f)
                        batch.addQuad(gx - 0.16f, gy + 0.06f, 0.32f, 0.03f, crestR, crestG, crestB, 0.86f)
                    } else {
                        batch.addLineSegment(gx, gy - 0.04f, gx - 0.08f + sway, gy + 0.28f, 0.048f, crestR * 0.78f, crestG * 0.72f, crestB * 0.54f, 0.88f)
                        batch.addLineSegment(gx + 0.06f, gy - 0.04f, gx + 0.12f + sway, gy + 0.24f, 0.044f, crestR * 0.70f, crestG * 0.66f, crestB * 0.48f, 0.85f)
                    }
                }
            }
        }
    }

    private fun renderForegroundParallax(batch: DynamicBatch2D, engine: GameEngine, world: WorldConfig) {
        val cam = engine.camera
        val fgR = world.palette.terrainFill.r * 0.32f
        val fgG = world.palette.terrainFill.g * 0.34f
        val fgB = world.palette.terrainFill.b * 0.34f
        val scroll = cam.x * 1.24f
        val spacing = 4.6f
        val viewSpan = (cam.right - cam.left) + 6f
        val first = floor((scroll - viewSpan * 0.5f) / spacing).toInt()
        val last = floor((scroll + viewSpan * 0.5f) / spacing).toInt() + 1
        val swayClock = engine.player.animClock * (2.2f + engine.environment.windStrength * 2.8f)

        for (k in first..last) {
            if (((k * 19 + 5) and 3) == 0) continue
            val sx = cam.x + (k * spacing - scroll)
            if (sx < cam.left - 1.5f || sx > cam.right + 1.5f) continue
            val sy = cam.bottom - 0.05f
            val h = 0.42f + ((k * 7) and 3) * 0.11f
            val sway = sin(swayClock + k * 1.3f) * (0.08f + engine.environment.windStrength * 0.10f)
            if (world.id == WorldId.NEON_FRONTIER) {
                // Frosty foreground rock silhouette
                batch.addTriangle(sx - 0.24f, sy, fgR, fgG, fgB, 0.68f, sx + 0.26f, sy, fgR, fgG, fgB, 0.68f, sx + 0.02f, sy + h * 0.72f, fgR * 1.5f, fgG * 1.6f, fgB * 1.8f, 0.72f)
            } else {
                batch.addLineSegment(sx, sy, sx - 0.14f + sway, sy + h, 0.075f, fgR, fgG, fgB, 0.66f)
                batch.addLineSegment(sx + 0.10f, sy, sx + 0.12f + sway * 1.15f, sy + h * 1.18f, 0.075f, fgR, fgG, fgB, 0.70f)
                batch.addLineSegment(sx + 0.22f, sy, sx + 0.34f + sway * 0.9f, sy + h * 0.85f, 0.070f, fgR, fgG, fgB, 0.64f)
            }
        }
    }

    private fun renderPlatforms(batch: DynamicBatch2D, engine: GameEngine, world: WorldConfig) {
        val cam = engine.camera
        val crest = world.palette.terrainCrest
        val ruin = world.palette.ruinTone
        val glow = world.palette.accentGlow

        for (i in engine.terrain.platforms.indices) {
            val p = engine.terrain.platforms[i]
            if (!p.active || p.endX < cam.left - 1f || p.startX > cam.right + 1f) continue
            val w = p.endX - p.startX
            batch.addQuad(p.startX, p.y - p.thickness, w, p.thickness, ruin.r, ruin.g, ruin.b, 0.96f)
            batch.addQuad(p.startX, p.y - 0.09f, w, 0.10f, crest.r, crest.g, crest.b, 0.98f)
            batch.addGlowDisc(p.startX + w * 0.5f, p.y - p.thickness, w * 0.28f, glow.r, glow.g, glow.b, 0.14f)
        }
    }

    private fun renderObstacles(batch: DynamicBatch2D, engine: GameEngine, world: WorldConfig) {
        val cam = engine.camera
        val glow = world.palette.accentGlow
        val crest = world.palette.terrainCrest
        val ruin = world.palette.ruinTone
        val light = (0.68f + engine.environment.ambientLightFactor * 0.34f).coerceIn(0.60f, 1.02f)

        for (i in engine.obstacles.indices) {
            val o = engine.obstacles[i]
            if (!o.active || o.smashed) continue
            if (o.x + o.width < cam.left - 1.2f || o.x - o.width > cam.right + 1.2f) continue

            val hw = o.width * 0.5f

            if (o.kind != ObstacleKind.HOVER_DRONE &&
                o.kind.category != ObstacleCategory.SLIDE_UNDER &&
                o.kind.category != ObstacleCategory.TERRAIN_HAZARD &&
                o.kind != ObstacleKind.FALLING_ICICLE &&
                o.kind != ObstacleKind.FALLING_STONE
            ) {
                batch.addEllipse(o.x, o.y + 0.02f, hw * 1.18f, 0.11f, 12, 0.04f, 0.03f, 0.06f, 0.38f)
            }

            when (o.kind) {
                ObstacleKind.DESERT_ROCK, ObstacleKind.LARGE_BOULDER, ObstacleKind.SNOW_BOULDER -> {
                    val isSnow = o.kind == ObstacleKind.SNOW_BOULDER || world.id == WorldId.NEON_FRONTIER
                    val baseR = (if (isSnow) 0.42f else ruin.r * 0.55f) * light
                    val baseG = (if (isSnow) 0.54f else ruin.g * 0.55f) * light
                    val baseB = (if (isSnow) 0.68f else ruin.b * 0.55f) * light
                    val litR = (if (isSnow) 0.86f else ruin.r * 0.98f) * light
                    val litG = (if (isSnow) 0.93f else ruin.g * 0.95f) * light
                    val litB = (if (isSnow) 0.99f else ruin.b * 0.92f) * light
                    batch.addTriangle(
                        o.x - hw, o.y, baseR, baseG, baseB, 1f,
                        o.x + hw, o.y, baseR * 0.72f, baseG * 0.72f, baseB * 0.76f, 1f,
                        o.x - hw * 0.55f, o.y + o.height, litR, litG, litB, 1f
                    )
                    batch.addTriangle(
                        o.x - hw * 0.55f, o.y + o.height, litR * 1.06f, litG * 1.04f, litB * 1.02f, 1f,
                        o.x + hw, o.y, baseR * 0.72f, baseG * 0.72f, baseB * 0.76f, 1f,
                        o.x + hw * 0.58f, o.y + o.height * 0.96f, litR * 0.85f, litG * 0.84f, litB * 0.84f, 1f
                    )
                    batch.addQuad(o.x - hw * 0.55f, o.y + o.height - 0.09f, o.width * 0.56f, 0.09f, crest.r * light, crest.g * light, crest.b * light, 0.92f)
                }
                ObstacleKind.RUIN_PILLAR, ObstacleKind.SANDSTONE_STRUCTURE, ObstacleKind.COLLAPSED_WALL -> {
                    batch.addQuad(o.x - hw * 0.78f, o.y, o.width * 0.78f, o.height, ruin.r * 0.78f * light, ruin.g * 0.74f * light, ruin.b * 0.70f * light, 1f)
                    batch.addQuad(o.x - hw * 0.88f, o.y + o.height * 0.82f, o.width * 0.88f, o.height * 0.18f, ruin.r * 1.05f * light, ruin.g * 0.98f * light, ruin.b * 0.88f * light, 1f)
                    batch.addQuad(o.x - hw * 0.84f, o.y + o.height - 0.07f, o.width * 0.84f, 0.07f, crest.r * light, crest.g * light, crest.b * light, 0.92f)
                    batch.addQuad(o.x - hw * 0.55f, o.y + o.height * 0.48f, o.width * 0.55f, 0.08f, glow.r, glow.g * 0.72f, glow.b * 0.36f, 0.88f)
                }
                ObstacleKind.FALLEN_BRANCH, ObstacleKind.TREE_TRUNK, ObstacleKind.FALLEN_TREE, ObstacleKind.EXPOSED_ROOTS -> {
                    val barkR = 0.38f * light; val barkG = 0.24f * light; val barkB = 0.14f * light
                    val hiR = 0.56f * light; val hiG = 0.38f * light; val hiB = 0.22f * light
                    batch.addQuad(o.x - hw * 0.92f, o.y, o.width * 0.92f, o.height * 0.88f, barkR, barkG, barkB, 1f)
                    batch.addQuad(o.x - hw * 0.90f, o.y + o.height * 0.72f, o.width * 0.90f, o.height * 0.24f, hiR, hiG, hiB, 0.96f)
                    // Moss or desert scrub accent on log crest
                    batch.addEllipse(o.x - hw * 0.25f, o.y + o.height * 0.94f, hw * 0.48f, 0.08f, 8, crest.r * light, crest.g * light, crest.b * light, 0.90f)
                }
                ObstacleKind.GIANT_MUSHROOM -> {
                    // Forest storybook giant mushroom (sturdy cream stem + crimson-gold spotted cap)
                    batch.addQuad(o.x - hw * 0.28f, o.y, o.width * 0.28f, o.height * 0.64f, 0.86f * light, 0.80f * light, 0.68f * light, 1f)
                    batch.addEllipse(o.x, o.y + o.height * 0.72f, hw * 0.98f, o.height * 0.32f, 12, 0.82f * light, 0.22f * light, 0.20f * light, 1f)
                    batch.addCircle(o.x - hw * 0.35f, o.y + o.height * 0.78f, 0.09f, 6, 0.98f, 0.94f, 0.82f, 0.95f)
                    batch.addCircle(o.x + hw * 0.28f, o.y + o.height * 0.82f, 0.08f, 6, 0.98f, 0.94f, 0.82f, 0.95f)
                    batch.addCircle(o.x + hw * 0.04f, o.y + o.height * 0.68f, 0.07f, 6, 0.98f, 0.94f, 0.82f, 0.92f)
                }
                ObstacleKind.CRYSTAL_SPIKE, ObstacleKind.ICE_FORMATION -> {
                    val isIce = o.kind == ObstacleKind.ICE_FORMATION || world.id == WorldId.NEON_FRONTIER
                    val tipR = if (isIce) 0.76f else 0.95f
                    val tipG = if (isIce) 0.95f else 0.38f
                    val tipB = if (isIce) 1.00f else 0.44f
                    batch.addTriangle(
                        o.x - hw, o.y, tipR * 0.50f, tipG * 0.46f, tipB * 0.64f, 1f,
                        o.x + hw, o.y, tipR * 0.34f, tipG * 0.34f, tipB * 0.50f, 1f,
                        o.x, o.y + o.height, tipR, tipG, tipB, 1f
                    )
                    batch.addTriangle(
                        o.x - hw * 0.45f, o.y, tipR * 0.42f, tipG * 0.42f, tipB * 0.58f, 0.94f,
                        o.x + hw * 0.78f, o.y, tipR * 0.30f, tipG * 0.30f, tipB * 0.46f, 0.94f,
                        o.x + hw * 0.46f, o.y + o.height * 0.72f, tipR, tipG, tipB, 0.96f
                    )
                    batch.addGlowDisc(o.x, o.y + o.height * 0.65f, 0.62f, tipR, tipG, tipB, 0.28f)
                }
                ObstacleKind.THORN_BUSH, ObstacleKind.THORNY_PLANT -> {
                    val isForest = o.kind == ObstacleKind.THORNY_PLANT
                    val bushR = (if (isForest) 0.22f else 0.42f) * light
                    val bushG = (if (isForest) 0.40f else 0.28f) * light
                    val bushB = (if (isForest) 0.20f else 0.16f) * light
                    batch.addEllipse(o.x, o.y + o.height * 0.44f, hw * 0.92f, o.height * 0.46f, 10, bushR, bushG, bushB, 0.98f)
                    batch.addTriangle(o.x - hw * 0.55f, o.y + o.height * 0.4f, bushR, bushG, bushB, 1f, o.x - hw * 0.15f, o.y + o.height * 0.5f, bushR, bushG, bushB, 1f, o.x - hw * 0.42f, o.y + o.height * 1.04f, 0.88f, 0.34f, 0.28f, 1f)
                    batch.addTriangle(o.x + hw * 0.15f, o.y + o.height * 0.45f, bushR, bushG, bushB, 1f, o.x + hw * 0.58f, o.y + o.height * 0.4f, bushR, bushG, bushB, 1f, o.x + hw * 0.36f, o.y + o.height * 1.02f, 0.88f, 0.34f, 0.28f, 1f)
                    batch.addGlowDisc(o.x, o.y + o.height * 0.62f, 0.52f, 0.94f, 0.36f, 0.28f, 0.18f)
                }
                ObstacleKind.HANGING_VINE, ObstacleKind.LOW_BRANCH, ObstacleKind.FROZEN_BRANCH, ObstacleKind.LOW_STONE_ARCH -> {
                    // Overhead slide-under barrier with clear gap beneath and subtle warning edge
                    val barR = when (o.kind) {
                        ObstacleKind.HANGING_VINE -> 0.18f * light
                        ObstacleKind.FROZEN_BRANCH -> 0.56f * light
                        ObstacleKind.LOW_STONE_ARCH -> ruin.r * 0.84f * light
                        else -> 0.36f * light
                    }
                    val barG = when (o.kind) {
                        ObstacleKind.HANGING_VINE -> 0.48f * light
                        ObstacleKind.FROZEN_BRANCH -> 0.78f * light
                        ObstacleKind.LOW_STONE_ARCH -> ruin.g * 0.80f * light
                        else -> 0.24f * light
                    }
                    val barB = when (o.kind) {
                        ObstacleKind.HANGING_VINE -> 0.22f * light
                        ObstacleKind.FROZEN_BRANCH -> 0.94f * light
                        ObstacleKind.LOW_STONE_ARCH -> ruin.b * 0.74f * light
                        else -> 0.15f * light
                    }
                    // Support posts / canopy drapes rising upward from the barrier
                    batch.addQuad(o.x - hw * 0.96f, o.y, o.width * 0.96f, o.height, barR, barG, barB, 0.96f)
                    batch.addQuad(o.x - hw * 0.18f, o.y + o.height, o.width * 0.18f, 1.85f, barR * 0.82f, barG * 0.82f, barB * 0.82f, 0.86f)
                    if (o.kind == ObstacleKind.LOW_STONE_ARCH) {
                        // Left & right weathered arch piers framing the slide opening
                        batch.addQuad(o.x - hw * 1.02f, o.groundY, 0.22f, (o.y + o.height) - o.groundY, barR * 0.86f, barG * 0.86f, barB * 0.86f, 0.94f)
                        batch.addQuad(o.x + hw * 0.80f, o.groundY, 0.22f, (o.y + o.height) - o.groundY, barR * 0.82f, barG * 0.82f, barB * 0.82f, 0.94f)
                    }
                    // Luminous underside trim so the player instantly reads "crouch/slide under"
                    batch.addQuad(o.x - hw * 0.94f, o.y, o.width * 0.94f, 0.08f, 1.0f, 0.78f, 0.34f, 0.90f)
                    batch.addGlowDisc(o.x, o.y + 0.06f, 0.56f, 1.0f, 0.76f, 0.32f, 0.16f)
                }
                ObstacleKind.SAND_PIT -> {
                    // Sunken amber shifting sand patch flush on terrain
                    batch.addEllipse(o.x, o.y + 0.05f, hw * 1.02f, 0.16f, 14, 0.76f * light, 0.52f * light, 0.22f * light, 0.94f)
                    batch.addEllipse(o.x, o.y + 0.07f, hw * 0.68f, 0.09f, 10, 0.54f * light, 0.34f * light, 0.14f * light, 0.88f)
                }
                ObstacleKind.SLIPPERY_ICE_PATCH -> {
                    // Glossy translucent glacial ice sheet flush on terrain
                    batch.addEllipse(o.x, o.y + 0.05f, hw * 1.02f, 0.14f, 14, 0.68f, 0.92f, 1.0f, 0.86f)
                    batch.addLineSegment(o.x - hw * 0.65f, o.y + 0.08f, o.x + hw * 0.55f, o.y + 0.09f, 0.045f, 0.96f, 0.99f, 1.0f, 0.92f)
                    batch.addGlowDisc(o.x, o.y + 0.08f, hw * 0.75f, 0.72f, 0.94f, 1.0f, 0.18f)
                }
                ObstacleKind.FALLING_ICICLE -> {
                    // Sharp downward-pointing glacier icicle
                    batch.addTriangle(
                        o.x - hw * 0.82f, o.y + o.height, 0.72f, 0.92f, 1.0f, 0.96f,
                        o.x + hw * 0.82f, o.y + o.height, 0.54f, 0.80f, 0.96f, 0.96f,
                        o.x, o.y, 0.94f, 0.99f, 1.0f, 1f
                    )
                    batch.addGlowDisc(o.x, o.y + o.height * 0.4f, 0.52f, 0.72f, 0.94f, 1.0f, 0.24f)
                }
                ObstacleKind.FALLING_STONE -> {
                    // Jagged plummeting ancient stone block
                    batch.addRotatedRect(o.x, o.y + o.height * 0.5f, o.width * 0.92f, o.height * 0.92f, o.phase * 0.5f, ruin.r * 0.88f * light, ruin.g * 0.82f * light, ruin.b * 0.76f * light, 1f)
                    batch.addGlowDisc(o.x, o.y + o.height * 0.5f, 0.62f, 0.98f, 0.62f, 0.28f, 0.22f)
                }
                ObstacleKind.ROLLING_STONE -> {
                    // Tumbling circular ruined temple boulder with radial cracks
                    val cy = o.y + o.height * 0.5f
                    val r = hw * 0.96f
                    batch.addCircle(o.x, cy, r, 14, ruin.r * 0.78f * light, ruin.g * 0.74f * light, ruin.b * 0.70f * light, 1f)
                    val a = o.phase
                    batch.addLineSegment(o.x - cos(a) * r * 0.72f, cy - sin(a) * r * 0.72f, o.x + cos(a) * r * 0.72f, cy + sin(a) * r * 0.72f, 0.055f, crest.r * light, crest.g * light, crest.b * light, 0.88f)
                    batch.addLineSegment(o.x - sin(a) * r * 0.65f, cy + cos(a) * r * 0.65f, o.x + sin(a) * r * 0.65f, cy - cos(a) * r * 0.65f, 0.045f, 0.22f, 0.18f, 0.16f, 0.72f)
                }
                ObstacleKind.MAGICAL_HAZARD -> {
                    // Forgotten Kingdom arcane violet-crimson ward crystal
                    val cy = o.y + o.height * 0.5f
                    batch.addRotatedRect(o.x, cy, o.width * 0.68f, o.height * 0.84f, o.phase * 0.9f, 0.86f, 0.26f, 0.72f, 0.95f)
                    batch.addCircle(o.x, cy, hw * 0.34f, 10, 1.0f, 0.82f, 0.94f, 0.96f)
                    batch.addGlowDisc(o.x, cy, hw * 1.45f, 0.92f, 0.32f, 0.76f, 0.34f)
                }
                ObstacleKind.HOVER_DRONE -> {
                    val cy = o.y + o.height * 0.5f
                    batch.addCircle(o.x, cy, hw * 0.72f, 12, ruin.r * 0.65f, ruin.g * 0.62f, ruin.b * 0.68f, 1f)
                    batch.addCircle(o.x, cy, hw * 0.36f, 10, 0.98f, 0.44f, 0.28f, 1f)
                    batch.addGlowDisc(o.x, cy, hw * 1.25f, 0.98f, 0.46f, 0.26f, 0.32f)
                }
                ObstacleKind.ENERGY_BARRIER -> {
                    batch.addQuad(o.x - hw * 0.42f, o.y, o.width * 0.42f, o.height, 0.92f, 0.34f, 0.32f, 0.88f)
                    batch.addQuad(o.x - hw * 0.72f, o.y, o.width * 0.72f, 0.20f, ruin.r * 0.62f, ruin.g * 0.60f, ruin.b * 0.64f, 1f)
                    batch.addGlowDisc(o.x, o.y + o.height * 0.5f, 0.78f, 0.98f, 0.42f, 0.32f, 0.26f)
                }
                ObstacleKind.HAZARD_SNAKE -> {
                    // Clearly telegraphed upright coiled cobra/viper hazard (unmistakably distinct from flat decorative snakes)
                    val sway = sin(engine.player.animClock * 6.5f + o.x) * 0.05f
                    val bodyR = if (world.id == WorldId.GOLDEN_DUNES) 0.58f * light else 0.16f * light
                    val bodyG = if (world.id == WorldId.GOLDEN_DUNES) 0.34f * light else 0.46f * light
                    val bodyB = if (world.id == WorldId.GOLDEN_DUNES) 0.16f * light else 0.18f * light
                    // Coiled base
                    batch.addEllipse(o.x, o.y + 0.12f, hw * 0.86f, 0.13f, 10, bodyR, bodyG, bodyB, 1f)
                    batch.addEllipse(o.x + 0.03f, o.y + 0.23f, hw * 0.62f, 0.10f, 10, bodyR * 1.15f, bodyG * 1.10f, bodyB, 1f)
                    // Raised upright neck & flared amber-crimson warning hood
                    val headX = o.x - 0.08f + sway
                    val headY = o.y + o.height * 0.86f
                    batch.addLineSegment(o.x, o.y + 0.22f, headX, headY, 0.14f, bodyR * 1.12f, bodyG * 1.05f, bodyB, 1f)
                    batch.addEllipse(headX + 0.03f, headY - 0.08f, 0.22f, 0.17f, 10, 0.88f, 0.28f, 0.18f, 0.96f)
                    batch.addEllipse(headX - 0.02f, headY + 0.04f, 0.15f, 0.10f, 8, bodyR * 1.18f, bodyG * 1.12f, bodyB, 1f)
                    // Glowing amber eyes & flicking tongue telegraph
                    batch.addCircle(headX - 0.06f, headY + 0.06f, 0.038f, 6, 1.0f, 0.88f, 0.24f, 1f)
                    batch.addLineSegment(headX - 0.14f, headY + 0.03f, headX - 0.28f, headY + 0.06f + sway, 0.024f, 0.98f, 0.24f, 0.20f, 0.96f)
                    batch.addGlowDisc(headX, headY, 0.42f, 1.0f, 0.46f, 0.20f, 0.24f)
                }
            }
            if (o.kind.category != ObstacleCategory.TERRAIN_HAZARD) {
                batch.addGlowDisc(o.x, o.y + o.height * 0.45f, 0.38f, glow.r, glow.g * 0.58f, glow.b * 0.42f, 0.08f)
            }
        }
    }

    private fun renderCollectibles(batch: DynamicBatch2D, engine: GameEngine, world: WorldConfig) {
        val cam = engine.camera
        val accent = world.palette.accentGlow

        for (i in engine.collectibles.indices) {
            val c = engine.collectibles[i]
            if (!c.active || c.collected) continue
            if (c.x < cam.left - 1f || c.x > cam.right + 1f) continue

            val pulse = 0.90f + 0.12f * sin(c.phase * 1.4f)
            val rad = c.radius * pulse

            when (c.kind) {
                CollectibleKind.MAGICAL_POWER -> {
                    val power = c.powerType ?: MagicalPowerType.GOLDEN_TALISMAN
                    val pCol = power.primaryColor
                    val aCol = power.accentColor
                    // Outer folklore aura ring
                    batch.addGlowDisc(c.x, c.y, rad * 2.65f, pCol.r, pCol.g, pCol.b, 0.38f)
                    batch.addCircle(c.x, c.y, rad * 0.95f, 14, pCol.r * 0.32f, pCol.g * 0.32f, pCol.b * 0.32f, 0.78f)
                    when (power) {
                        MagicalPowerType.GOLDEN_TALISMAN -> {
                            // Octagonal golden amulet sigil
                            batch.addRotatedRect(c.x, c.y, rad * 1.18f, rad * 1.18f, 0f, pCol.r, pCol.g, pCol.b, 1f)
                            batch.addRotatedRect(c.x, c.y, rad * 1.18f, rad * 1.18f, 0.785f, pCol.r, pCol.g, pCol.b, 1f)
                            batch.addCircle(c.x, c.y, rad * 0.40f, 10, aCol.r, aCol.g, aCol.b, 1f)
                        }
                        MagicalPowerType.FLYING_CARPET -> {
                            // Woven crimson & gold miniature magic carpet emblem
                            batch.addRotatedRect(c.x, c.y, rad * 1.42f, rad * 0.78f, sin(c.phase) * 0.18f, pCol.r, pCol.g, pCol.b, 1f)
                            batch.addRotatedRect(c.x, c.y, rad * 1.02f, rad * 0.42f, sin(c.phase) * 0.18f, aCol.r, aCol.g, aCol.b, 1f)
                        }
                        MagicalPowerType.WIND_SPIRIT -> {
                            // Swirling cyan wind vortex ribbon
                            batch.addCircle(c.x, c.y, rad * 0.74f, 12, pCol.r, pCol.g, pCol.b, 0.95f)
                            batch.addLineSegment(c.x - rad * 0.72f, c.y + rad * 0.24f, c.x + rad * 0.65f, c.y + rad * 0.24f, 0.08f, aCol.r, aCol.g, aCol.b, 1f)
                            batch.addLineSegment(c.x - rad * 0.55f, c.y - rad * 0.16f, c.x + rad * 0.75f, c.y - rad * 0.16f, 0.07f, aCol.r, aCol.g, aCol.b, 0.95f)
                        }
                        MagicalPowerType.FOREST_BLESSING -> {
                            // Emerald sacred leaf-lotus emblem
                            batch.addRotatedRect(c.x, c.y, rad * 1.24f, rad * 0.64f, 0.55f, pCol.r, pCol.g, pCol.b, 1f)
                            batch.addRotatedRect(c.x, c.y, rad * 1.24f, rad * 0.64f, -0.55f, pCol.r, pCol.g, pCol.b, 1f)
                            batch.addCircle(c.x, c.y, rad * 0.34f, 8, aCol.r, aCol.g, aCol.b, 1f)
                        }
                        MagicalPowerType.THUNDER_POWER -> {
                            // Blue-white crackling lightning bolt orb
                            batch.addCircle(c.x, c.y, rad * 0.76f, 12, pCol.r, pCol.g, pCol.b, 0.92f)
                            batch.addLineSegment(c.x + rad * 0.18f, c.y + rad * 0.68f, c.x - rad * 0.24f, c.y + rad * 0.04f, 0.10f, aCol.r, aCol.g, aCol.b, 1f)
                            batch.addLineSegment(c.x - rad * 0.24f, c.y + rad * 0.04f, c.x + rad * 0.26f, c.y - rad * 0.04f, 0.10f, aCol.r, aCol.g, aCol.b, 1f)
                            batch.addLineSegment(c.x + rad * 0.26f, c.y - rad * 0.04f, c.x - rad * 0.18f, c.y - rad * 0.68f, 0.09f, aCol.r, aCol.g, aCol.b, 1f)
                        }
                        MagicalPowerType.PHOENIX_FEATHER -> {
                            // Fiery orange-gold phoenix plume
                            batch.addTriangle(
                                c.x - rad * 0.42f, c.y - rad * 0.56f, pCol.r, pCol.g, pCol.b, 1f,
                                c.x + rad * 0.52f, c.y + rad * 0.66f, aCol.r, aCol.g, aCol.b, 1f,
                                c.x - rad * 0.34f, c.y + rad * 0.34f, 1.0f, 0.64f, 0.20f, 1f
                            )
                            batch.addLineSegment(c.x - rad * 0.44f, c.y - rad * 0.58f, c.x + rad * 0.46f, c.y + rad * 0.58f, 0.055f, aCol.r, aCol.g, aCol.b, 1f)
                        }
                    }
                }
                CollectibleKind.ANCIENT_ARTIFACT -> {
                    batch.addRotatedRect(c.x, c.y, rad * 1.42f, rad * 1.42f, c.phase * 0.8f, 1.0f, 0.86f, 0.34f, 1f)
                    batch.addRotatedRect(c.x, c.y, rad * 0.82f, rad * 0.82f, -c.phase * 1.2f, 1.0f, 0.98f, 0.84f, 1f)
                    batch.addGlowDisc(c.x, c.y, rad * 2.4f, 1.0f, 0.82f, 0.32f, 0.34f)
                }
                else -> {
                    batch.addRotatedRect(c.x, c.y, rad * 1.08f, rad * 1.08f, 0.785f + sin(c.phase) * 0.22f, accent.r, accent.g, accent.b, 0.98f)
                    batch.addCircle(c.x, c.y, rad * 0.34f, 8, 1f, 1f, 0.95f, 0.95f)
                    batch.addGlowDisc(c.x, c.y, rad * 1.90f, accent.r, accent.g, accent.b, 0.28f)
                }
            }
        }
    }

    private fun renderThunderWaves(batch: DynamicBatch2D, engine: GameEngine) {
        val cam = engine.camera
        for (i in engine.powerManager.thunderWaves.indices) {
            val w = engine.powerManager.thunderWaves[i]
            if (!w.active) continue
            if (w.x < cam.left - 2f || w.x > cam.right + 2f) continue

            val fade = (w.life / w.maxLife).coerceIn(0f, 1f)
            val jag = sin(w.phase) * 0.28f
            batch.addGlowDisc(w.x, w.y, 1.45f, 0.54f, 0.80f, 1.0f, 0.44f * fade)
            batch.addLineSegment(w.x - 0.18f, w.y - 1.15f, w.x + 0.22f + jag, w.y - 0.35f, 0.14f, 0.62f, 0.86f, 1.0f, 0.92f * fade)
            batch.addLineSegment(w.x + 0.22f + jag, w.y - 0.35f, w.x - 0.12f - jag, w.y + 0.38f, 0.16f, 0.96f, 0.99f, 1.0f, 0.98f * fade)
            batch.addLineSegment(w.x - 0.12f - jag, w.y + 0.38f, w.x + 0.24f, w.y + 1.15f, 0.14f, 0.62f, 0.86f, 1.0f, 0.92f * fade)
        }
    }

    private fun renderParticles(batch: DynamicBatch2D, engine: GameEngine) {
        val pool = engine.particles
        val cam = engine.camera
        for (i in 0 until pool.active.size) {
            if (!pool.active[i]) continue
            val px = pool.x[i]
            val py = pool.y[i]
            if (px < cam.left - 2f || px > cam.right + 2f || py < cam.bottom - 2f || py > cam.top + 2f) continue

            val lifeRatio = (pool.life[i] / pool.maxLife[i]).coerceIn(0f, 1f)
            val alpha = pool.a[i] * lifeRatio
            val sz = pool.size[i]

            when (pool.style[i]) {
                ParticleStyle.GLOW_SPARK -> {
                    batch.addGlowDisc(px, py, sz * 1.9f, pool.r[i], pool.g[i], pool.b[i], alpha * 0.85f)
                }
                ParticleStyle.DUST_SOFT -> {
                    batch.addGlowDisc(px, py, sz * 1.7f, pool.r[i], pool.g[i], pool.b[i], alpha * 0.62f)
                }
                ParticleStyle.SAND_SPRAY -> {
                    batch.addQuad(px - sz * 0.5f, py - sz * 0.5f, sz, sz, pool.r[i], pool.g[i], pool.b[i], alpha)
                }
                ParticleStyle.WIND_STREAK -> {
                    batch.addLineSegment(px, py, px + 0.90f, py + 0.04f, sz * 0.42f, pool.r[i], pool.g[i], pool.b[i], alpha)
                }
                ParticleStyle.RAIN_DROP -> {
                    batch.addLineSegment(px, py, px + 0.14f, py + 0.50f, sz * 0.55f, pool.r[i], pool.g[i], pool.b[i], alpha)
                }
                ParticleStyle.SNOW_FLAKE -> {
                    batch.addCircle(px, py, sz * 0.72f, 6, pool.r[i], pool.g[i], pool.b[i], alpha)
                    batch.addGlowDisc(px, py, sz * 1.55f, pool.r[i], pool.g[i], pool.b[i], alpha * 0.42f)
                }
                ParticleStyle.FLOATING_LEAF -> {
                    val spin = pool.life[i] * 2.4f + i
                    batch.addRotatedRect(px, py, sz * 1.45f, sz * 0.68f, spin, pool.r[i], pool.g[i], pool.b[i], alpha)
                }
            }
        }
    }
}
