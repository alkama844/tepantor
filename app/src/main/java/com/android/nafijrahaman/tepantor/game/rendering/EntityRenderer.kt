package com.android.nafijrahaman.tepantor.game.rendering

import com.android.nafijrahaman.tepantor.data.models.WorldConfig
import com.android.nafijrahaman.tepantor.game.GameConfig
import com.android.nafijrahaman.tepantor.game.GameEngine
import com.android.nafijrahaman.tepantor.game.PlayerAnimState
import com.android.nafijrahaman.tepantor.game.entities.CollectibleKind
import com.android.nafijrahaman.tepantor.game.entities.LandmarkKind
import com.android.nafijrahaman.tepantor.game.entities.ObstacleKind
import com.android.nafijrahaman.tepantor.game.particles.ParticleStyle
import com.android.nafijrahaman.tepantor.game.wildlife.EagleState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Renders world-space landmarks, wildlife (bird flocks, rare foxes, night owls), continuous terrain
 * with integrated traversable rock formations, elevated paths, readable obstacles, collectibles,
 * redesigned articulated Nomad Traveler with smooth pose blending across all 12 animation states,
 * the living Eagle Companion, atmospheric particles, and a subtle foreground parallax rim.
 */
class EntityRenderer {

    private val targetPose = FloatArray(22)

    fun render(batch: DynamicBatch2D, worldMvp: FloatArray, engine: GameEngine) {
        val cam = engine.camera
        val world = engine.worldConfig
        val pal = world.palette

        batch.begin()

        // 1. Midground landmarks behind terrain crest
        renderLandmarks(batch, engine, world)

        // 2. Living ambient wildlife (bird flocks, rare foxes, nighttime owls)
        renderWildlife(batch, engine, world)

        // 3. Smooth continuous terrain + seamlessly integrated traversable rock formations
        renderTerrain(batch, engine, world)

        // 4. Elevated hidden platforms
        renderPlatforms(batch, engine, world)

        // 5. Obstacles with soft ground contact shadows
        renderObstacles(batch, engine, world)

        // 6. Collectibles (faceted shards + soft glow)
        renderCollectibles(batch, engine, world)

        // 7. Ground contact shadow + redesigned Nomad Traveler + living Eagle Companion
        renderPlayerShadow(batch, engine)
        renderPlayer(batch, engine, world)
        renderEagleCompanion(batch, engine, world)

        // 8. Subtle particles (sand spray, wind streaks, dust motes, sparks, rain)
        renderParticles(batch, engine)

        // 9. Restrained foreground parallax silhouette rim at very bottom edge
        renderForegroundParallax(batch, engine, world)

        // Soft ground depth fade at bottom of viewport
        val hor = engine.environment.skyHorizon
        batch.addGradientQuad(
            cam.left, cam.bottom, cam.right, cam.bottom + 0.95f,
            pal.terrainFill.r * 0.62f, pal.terrainFill.g * 0.62f, pal.terrainFill.b * 0.66f, 0.48f,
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
            val foxR = 0.68f
            val foxG = 0.31f
            val foxB = 0.16f
            val legSwing = if (f.fleeing) sin(f.runCycle) * 0.18f else 0f

            batch.addEllipse(f.x, f.y + 0.03f, 0.42f, 0.07f, 10, 0.05f, 0.04f, 0.08f, 0.26f * a)
            batch.addLineSegment(
                f.x - 0.28f * dir, f.y + 0.36f,
                f.x - 0.72f * dir, f.y + 0.46f + sin(f.runCycle * 0.7f) * 0.04f,
                0.15f, foxR, foxG, foxB, a
            )
            batch.addCircle(f.x - 0.74f * dir, f.y + 0.47f, 0.075f, 6, 0.94f, 0.88f, 0.80f, a)
            batch.addLineSegment(f.x - 0.18f * dir, f.y + 0.30f, f.x - (0.20f + legSwing) * dir, f.y + 0.02f, 0.07f, 0.16f, 0.11f, 0.12f, a)
            batch.addLineSegment(f.x + 0.18f * dir, f.y + 0.30f, f.x + (0.20f + legSwing) * dir, f.y + 0.02f, 0.07f, 0.16f, 0.11f, 0.12f, a)
            batch.addEllipse(f.x, f.y + 0.34f, 0.34f, 0.14f, 10, foxR, foxG, foxB, a)
            val hx = f.x + 0.36f * dir
            val hy = f.y + 0.46f
            batch.addEllipse(hx, hy, 0.16f, 0.11f, 8, foxR * 1.06f, foxG * 1.04f, foxB, a)
            batch.addTriangle(
                hx - 0.04f * dir, hy + 0.08f, foxR, foxG, foxB, a,
                hx + 0.05f * dir, hy + 0.08f, foxR, foxG, foxB, a,
                hx, hy + 0.22f, 0.20f, 0.12f, 0.12f, a
            )
        }

        for (i in engine.wildlife.owls.indices) {
            val o = engine.wildlife.owls[i]
            if (!o.active) continue
            if (o.x < cam.left - 2f || o.x > cam.right + 2f) continue

            val s = 0.34f * o.scale
            val owlR = 0.14f
            val owlG = 0.15f
            val owlB = 0.24f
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
                batch.addCircle(o.x - s * 0.11f, o.y + s * 1.20f, s * 0.06f, 6, 0.96f, 0.86f, 0.44f, 0.95f)
                batch.addCircle(o.x + s * 0.11f, o.y + s * 1.20f, s * 0.06f, 6, 0.96f, 0.86f, 0.44f, 0.95f)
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
        val glow = world.palette.accentGlow

        for (i in engine.landmarks.indices) {
            val lm = engine.landmarks[i]
            if (!lm.active) continue
            if (lm.x + lm.width < cam.left - 2f || lm.x - lm.width > cam.right + 2f) continue

            val base = lm.y - 0.6f
            val h = lm.height
            val w = lm.width

            when (lm.kind) {
                LandmarkKind.SANDSTONE_ARCH -> {
                    val pillarW = w * 0.22f
                    batch.addQuad(lm.x - w * 0.5f, base, pillarW, h, rTone.r, rTone.g, rTone.b, 0.86f)
                    batch.addQuad(lm.x + w * 0.5f - pillarW, base, pillarW, h * 0.92f, rTone.r * 0.88f, rTone.g * 0.88f, rTone.b * 0.88f, 0.86f)
                    batch.addQuad(lm.x - w * 0.56f, base + h * 0.84f, w * 1.12f, h * 0.16f, rTone.r * 1.08f, rTone.g * 1.04f, rTone.b, 0.88f)
                    batch.addGlowDisc(lm.x, base + h * 0.62f, 0.75f, glow.r, glow.g, glow.b, 0.16f)
                }
                LandmarkKind.RUINED_OBELISK -> {
                    batch.addTriangle(
                        lm.x - w * 0.22f, base, rTone.r, rTone.g, rTone.b, 0.88f,
                        lm.x + w * 0.22f, base, rTone.r * 0.82f, rTone.g * 0.82f, rTone.b * 0.82f, 0.88f,
                        lm.x, base + h * 1.12f, rTone.r * 1.12f, rTone.g * 1.08f, rTone.b * 1.04f, 0.88f
                    )
                    batch.addGlowDisc(lm.x, base + h * 0.85f, 0.48f, glow.r, glow.g, glow.b, 0.20f)
                }
                LandmarkKind.GLOWING_TREE -> {
                    batch.addQuad(lm.x - 0.22f, base, 0.44f, h * 0.78f, rTone.r * 0.55f, rTone.g * 0.55f, rTone.b * 0.6f, 0.9f)
                    batch.addCircle(lm.x, base + h * 0.84f, w * 0.46f, 14, rTone.r * 0.75f, rTone.g * 0.95f, rTone.b * 0.9f, 0.84f)
                    batch.addCircle(lm.x - w * 0.26f, base + h * 0.70f, w * 0.30f, 12, rTone.r * 0.68f, rTone.g * 0.88f, rTone.b * 0.85f, 0.84f)
                    batch.addGlowDisc(lm.x, base + h * 0.84f, w * 0.58f, glow.r, glow.g, glow.b, 0.22f)
                }
                LandmarkKind.FLOATING_CRYSTAL_SPIRE -> {
                    val floatY = base + h * 0.55f + sin(engine.player.animClock * 1.5f + lm.x) * 0.22f
                    batch.addTriangle(
                        lm.x - 0.34f, floatY, glow.r * 0.65f, glow.g * 0.85f, glow.b * 0.9f, 0.85f,
                        lm.x + 0.34f, floatY, glow.r * 0.5f, glow.g * 0.7f, glow.b * 0.8f, 0.85f,
                        lm.x, floatY + 1.25f, glow.r, glow.g, glow.b, 0.92f
                    )
                    batch.addTriangle(
                        lm.x - 0.34f, floatY, glow.r * 0.6f, glow.g * 0.8f, glow.b * 0.85f, 0.85f,
                        lm.x + 0.34f, floatY, glow.r * 0.45f, glow.g * 0.65f, glow.b * 0.75f, 0.85f,
                        lm.x, floatY - 0.82f, glow.r * 0.8f, glow.g * 0.9f, glow.b, 0.85f
                    )
                    batch.addGlowDisc(lm.x, floatY + 0.2f, 1.15f, glow.r, glow.g, glow.b, 0.24f)
                }
                LandmarkKind.NEON_PYLON -> {
                    batch.addQuad(lm.x - 0.24f, base, 0.48f, h * 1.05f, rTone.r, rTone.g, rTone.b, 0.92f)
                    batch.addQuad(lm.x - 0.05f, base + 0.4f, 0.10f, h * 0.92f, glow.r, glow.g, glow.b, 0.78f)
                    batch.addGlowDisc(lm.x, base + h * 0.95f, 0.82f, glow.r, glow.g, glow.b, 0.24f)
                }
                LandmarkKind.CONVERGENCE_RING -> {
                    val cy = base + h * 0.78f
                    val radius = w * 0.44f
                    val segs = 16
                    for (s in 0 until segs) {
                        val a0 = (s * Math.PI * 2.0 / segs).toFloat()
                        val a1 = ((s + 1) * Math.PI * 2.0 / segs).toFloat()
                        batch.addLineSegment(
                            lm.x + cos(a0) * radius, cy + sin(a0) * radius,
                            lm.x + cos(a1) * radius, cy + sin(a1) * radius,
                            0.12f, glow.r, glow.g, glow.b, 0.72f
                        )
                    }
                    batch.addGlowDisc(lm.x, cy, radius * 1.25f, glow.r, glow.g, glow.b, 0.18f)
                }
            }
        }
    }

    private fun renderTerrain(batch: DynamicBatch2D, engine: GameEngine, world: WorldConfig) {
        val cam = engine.camera
        val fill = world.palette.terrainFill
        val crest = world.palette.terrainCrest
        val ruin = world.palette.ruinTone
        val light = engine.environment.ambientLightFactor
        val deepBottom = cam.bottom - 3.5f

        val step = 0.38f
        val startX = (floor(cam.left / step) * step) - step
        val endX = cam.right + step * 2f

        val topR = (fill.r * (0.62f + light * 0.42f)).coerceIn(0f, 1f)
        val topG = (fill.g * (0.62f + light * 0.42f)).coerceIn(0f, 1f)
        val topB = (fill.b * (0.66f + light * 0.38f)).coerceIn(0f, 1f)
        val crestR = (crest.r * (0.66f + light * 0.38f)).coerceIn(0f, 1f)
        val crestG = (crest.g * (0.66f + light * 0.38f)).coerceIn(0f, 1f)
        val crestB = (crest.b * (0.68f + light * 0.36f)).coerceIn(0f, 1f)
        val rockR = ((ruin.r * 0.70f + fill.r * 0.30f) * (0.62f + light * 0.40f)).coerceIn(0f, 1f)
        val rockG = ((ruin.g * 0.70f + fill.g * 0.30f) * (0.62f + light * 0.40f)).coerceIn(0f, 1f)
        val rockB = ((ruin.b * 0.70f + fill.b * 0.30f) * (0.65f + light * 0.38f)).coerceIn(0f, 1f)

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

                val dr = topR * 0.46f
                val dg = topG * 0.46f
                val db = topB * 0.52f

                // Main terrain mass beneath continuous surface
                batch.addTriangle(
                    x, deepBottom, dr, dg, db, 1f,
                    nextX, deepBottom, dr, dg, db, 1f,
                    nextX, base1, topR, topG, topB, 1f
                )
                batch.addTriangle(
                    x, deepBottom, dr, dg, db, 1f,
                    nextX, base1, topR, topG, topB, 1f,
                    x, base0, topR, topG, topB, 1f
                )

                // Traversable layered rock formation strata merged cleanly with ground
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
                    // Subtle warm sunlit stone highlight ribbon across rock crest
                    val rimDepth = 0.18f
                    batch.addTriangle(
                        x, surf0 - rimDepth, rockR, rockG, rockB, 1f,
                        nextX, surf1 - rimDepth, rockR, rockG, rockB, 1f,
                        nextX, surf1, crestR, crestG, crestB, 0.92f
                    )
                    batch.addTriangle(
                        x, surf0 - rimDepth, rockR, rockG, rockB, 1f,
                        nextX, surf1, crestR, crestG, crestB, 0.92f,
                        x, surf0, crestR, crestG, crestB, 0.92f
                    )
                } else {
                    val rimDepth = 0.22f
                    batch.addTriangle(
                        x, base0 - rimDepth, topR, topG, topB, 1f,
                        nextX, base1 - rimDepth, topR, topG, topB, 1f,
                        nextX, base1, crestR, crestG, crestB, 0.96f
                    )
                    batch.addTriangle(
                        x, base0 - rimDepth, topR, topG, topB, 1f,
                        nextX, base1, crestR, crestG, crestB, 0.96f,
                        x, base0, crestR, crestG, crestB, 0.96f
                    )
                }
            }
            x = nextX
        }

        // Subtle swaying grass tufts & small natural pebbles along continuous surface
        val tuftSpacing = 3.2f
        val firstTuft = floor(cam.left / tuftSpacing).toInt()
        val lastTuft = floor(cam.right / tuftSpacing).toInt() + 1
        val swayBase = engine.player.animClock * (1.8f + engine.environment.windStrength * 3.0f)
        for (k in firstTuft..lastTuft) {
            val hash = ((k * 37 + 13) and 15)
            if (hash > 8) continue
            val gx = k * tuftSpacing + (hash * 0.19f)
            if (engine.terrain.isInsideGap(gx)) continue
            val gy = engine.terrain.getSurfaceHeightAt(gx)
            val sway = sin(swayBase + k * 0.9f) * (0.06f + engine.environment.windStrength * 0.10f)
            val gR = topR * 0.72f
            val gG = topG * 0.76f
            val gB = topB * 0.70f

            if (hash < 6) {
                batch.addLineSegment(gx, gy - 0.04f, gx - 0.09f + sway, gy + 0.26f, 0.045f, gR, gG, gB, 0.85f)
                batch.addLineSegment(gx + 0.04f, gy - 0.04f, gx + 0.03f + sway * 1.2f, gy + 0.34f, 0.045f, gR, gG, gB, 0.88f)
                batch.addLineSegment(gx + 0.09f, gy - 0.04f, gx + 0.16f + sway, gy + 0.22f, 0.042f, gR, gG, gB, 0.82f)
            } else {
                batch.addEllipse(gx, gy + 0.04f, 0.14f, 0.06f, 8, gR * 0.9f, gG * 0.9f, gB * 0.9f, 0.86f)
            }
        }
    }

    private fun renderForegroundParallax(batch: DynamicBatch2D, engine: GameEngine, world: WorldConfig) {
        val cam = engine.camera
        val fgR = world.palette.terrainFill.r * 0.28f
        val fgG = world.palette.terrainFill.g * 0.26f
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
            batch.addLineSegment(sx, sy, sx - 0.14f + sway, sy + h, 0.075f, fgR, fgG, fgB, 0.65f)
            batch.addLineSegment(sx + 0.10f, sy, sx + 0.12f + sway * 1.15f, sy + h * 1.18f, 0.075f, fgR, fgG, fgB, 0.68f)
            batch.addLineSegment(sx + 0.22f, sy, sx + 0.34f + sway * 0.9f, sy + h * 0.85f, 0.070f, fgR, fgG, fgB, 0.62f)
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
            batch.addQuad(p.startX, p.y - p.thickness, w, p.thickness, ruin.r, ruin.g, ruin.b, 0.95f)
            batch.addQuad(p.startX, p.y - 0.08f, w, 0.09f, crest.r, crest.g, crest.b, 0.98f)
            batch.addGlowDisc(p.startX + w * 0.5f, p.y - p.thickness, w * 0.30f, glow.r, glow.g, glow.b, 0.14f)
        }
    }

    private fun renderObstacles(batch: DynamicBatch2D, engine: GameEngine, world: WorldConfig) {
        val cam = engine.camera
        val glow = world.palette.accentGlow
        val crest = world.palette.terrainCrest

        for (i in engine.obstacles.indices) {
            val o = engine.obstacles[i]
            if (!o.active || o.smashed) continue
            if (o.x + o.width < cam.left - 1f || o.x - o.width > cam.right + 1f) continue

            val hw = o.width * 0.5f

            if (o.kind != ObstacleKind.HOVER_DRONE) {
                batch.addEllipse(o.x, o.y + 0.02f, hw * 1.18f, 0.11f, 12, 0.04f, 0.03f, 0.07f, 0.36f)
            }

            when (o.kind) {
                ObstacleKind.DESERT_ROCK -> {
                    // Sculpted traversable flat-crowned boulder with sunlit top edge
                    batch.addTriangle(
                        o.x - hw, o.y, 0.22f, 0.12f, 0.13f, 1f,
                        o.x + hw, o.y, 0.14f, 0.08f, 0.10f, 1f,
                        o.x - hw * 0.55f, o.y + o.height, 0.44f, 0.25f, 0.19f, 1f
                    )
                    batch.addTriangle(
                        o.x - hw * 0.55f, o.y + o.height, 0.48f, 0.28f, 0.21f, 1f,
                        o.x + hw, o.y, 0.14f, 0.08f, 0.10f, 1f,
                        o.x + hw * 0.58f, o.y + o.height * 0.96f, 0.36f, 0.20f, 0.16f, 1f
                    )
                    batch.addQuad(o.x - hw * 0.55f, o.y + o.height - 0.07f, o.width * 0.56f, 0.07f, crest.r, crest.g, crest.b, 0.78f)
                }
                ObstacleKind.RUIN_PILLAR -> {
                    batch.addQuad(o.x - hw * 0.72f, o.y, o.width * 0.72f, o.height, 0.34f, 0.19f, 0.20f, 1f)
                    batch.addQuad(o.x - hw * 0.86f, o.y + o.height * 0.85f, o.width * 0.86f, o.height * 0.15f, 0.54f, 0.34f, 0.26f, 1f)
                    batch.addQuad(o.x - hw * 0.84f, o.y + o.height - 0.06f, o.width * 0.84f, 0.06f, crest.r, crest.g, crest.b, 0.82f)
                    batch.addQuad(o.x - hw * 0.55f, o.y + o.height * 0.5f, o.width * 0.55f, 0.08f, 0.96f, 0.46f, 0.26f, 0.88f)
                }
                ObstacleKind.CRYSTAL_SPIKE -> {
                    batch.addTriangle(
                        o.x - hw, o.y, 0.52f, 0.15f, 0.34f, 1f,
                        o.x + hw, o.y, 0.32f, 0.09f, 0.24f, 1f,
                        o.x, o.y + o.height, 0.95f, 0.36f, 0.52f, 1f
                    )
                    batch.addGlowDisc(o.x, o.y + o.height * 0.65f, 0.62f, 1.0f, 0.34f, 0.48f, 0.28f)
                }
                ObstacleKind.HOVER_DRONE -> {
                    val cy = o.y + o.height * 0.5f
                    batch.addCircle(o.x, cy, hw * 0.72f, 12, 0.16f, 0.18f, 0.28f, 1f)
                    batch.addCircle(o.x, cy, hw * 0.35f, 10, 1.0f, 0.36f, 0.28f, 1f)
                    batch.addGlowDisc(o.x, cy, hw * 1.30f, 1.0f, 0.32f, 0.24f, 0.34f)
                }
                ObstacleKind.ENERGY_BARRIER -> {
                    batch.addQuad(o.x - hw * 0.4f, o.y, o.width * 0.4f, o.height, 0.94f, 0.30f, 0.38f, 0.88f)
                    batch.addQuad(o.x - hw * 0.7f, o.y, o.width * 0.7f, 0.18f, 0.20f, 0.24f, 0.36f, 1f)
                    batch.addGlowDisc(o.x, o.y + o.height * 0.5f, 0.80f, 1.0f, 0.30f, 0.40f, 0.28f)
                }
            }
            batch.addGlowDisc(o.x, o.y + o.height * 0.45f, 0.40f, glow.r, glow.g * 0.55f, glow.b * 0.4f, 0.09f)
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
                CollectibleKind.ANCIENT_ARTIFACT -> {
                    batch.addRotatedRect(c.x, c.y, rad * 1.42f, rad * 1.42f, c.phase * 0.8f, 1.0f, 0.88f, 0.36f, 1f)
                    batch.addRotatedRect(c.x, c.y, rad * 0.82f, rad * 0.82f, -c.phase * 1.2f, 1.0f, 0.98f, 0.84f, 1f)
                    batch.addGlowDisc(c.x, c.y, rad * 2.4f, 1.0f, 0.84f, 0.34f, 0.36f)
                }
                else -> {
                    batch.addRotatedRect(c.x, c.y, rad * 1.08f, rad * 1.08f, 0.785f + sin(c.phase) * 0.22f, accent.r, accent.g, accent.b, 0.98f)
                    batch.addCircle(c.x, c.y, rad * 0.34f, 8, 1f, 1f, 0.96f, 0.95f)
                    batch.addGlowDisc(c.x, c.y, rad * 1.95f, accent.r, accent.g, accent.b, 0.30f)
                }
            }
        }
    }

    private fun renderPlayerShadow(batch: DynamicBatch2D, engine: GameEngine) {
        val p = engine.player
        val elevated = engine.terrain.findGroundedElevatedSupport(p.x, p.y, engine.obstacles)
        val groundY = when {
            elevated != null -> elevated
            !engine.terrain.isInsideGap(p.x) -> engine.terrain.getSurfaceHeightAt(p.x)
            else -> return
        }
        val altitude = (p.y - groundY).coerceAtLeast(0f)
        if (altitude > 5.5f) return
        val factor = (1f - altitude / 5.5f).coerceIn(0f, 1f)
        val rx = 0.52f * (0.55f + 0.45f * factor)
        val ry = 0.105f * (0.55f + 0.45f * factor)
        batch.addEllipse(p.x, groundY + 0.02f, rx, ry, 14, 0.04f, 0.03f, 0.08f, 0.38f * factor)
    }

    /**
     * Redesigned Nomad Traveler with smooth pose blending across all 12 animation states,
     * distance-synchronized running stride, layered cloak with golden trim, wrapped boots,
     * sunlit cowl hood, and flowing physics scarf.
     */
    private fun renderPlayer(batch: DynamicBatch2D, engine: GameEngine, world: WorldConfig) {
        val p = engine.player
        val glow = world.palette.accentGlow
        val rad = Math.toRadians(p.rotationDeg.toDouble()).toFloat()
        val cosA = cos(rad)
        val sinA = sin(rad)

        fun wx(lx: Float, ly: Float): Float = p.x + lx * cosA - ly * sinA
        fun wy(lx: Float, ly: Float): Float = p.y + lx * sinA + ly * cosA

        // 1. Flowing crimson-ochre scarf trail
        for (i in 0 until GameConfig.SCARF_NODE_COUNT - 1) {
            val t = i.toFloat() / (GameConfig.SCARF_NODE_COUNT - 1).toFloat()
            val thick = 0.115f * (1f - t * 0.54f)
            val sr = 0.88f + t * 0.08f
            val sg = 0.26f + t * 0.38f
            val sb = 0.20f
            batch.addLineSegment(
                p.scarfX[i], p.scarfY[i],
                p.scarfX[i + 1], p.scarfY[i + 1],
                thick, sr, sg, sb, 0.95f * (1f - t * 0.22f)
            )
        }

        // 2. Solar Surge Boost Aura
        if (p.boostTimer > 0f) {
            batch.addGlowDisc(wx(0f, 0.64f), wy(0f, 0.64f), 1.25f, glow.r, glow.g, glow.b, 0.36f)
            batch.addLineSegment(
                wx(-0.22f, 0.56f), wy(-0.22f, 0.56f),
                wx(-1.45f, 0.48f), wy(-1.45f, 0.48f),
                0.24f, glow.r, glow.g, glow.b, 0.44f
            )
        }

        // 3. Horizon Glide luminous energy wings
        if (p.isGliding) {
            batch.addTriangle(
                wx(0.06f, 0.88f), wy(0.06f, 0.88f), glow.r, glow.g, glow.b, 0.78f,
                wx(-0.98f, 1.26f), wy(-0.98f, 1.26f), glow.r, glow.g, glow.b, 0.18f,
                wx(-0.30f, 0.58f), wy(-0.30f, 0.58f), glow.r, glow.g, glow.b, 0.54f
            )
            batch.addTriangle(
                wx(0.06f, 0.88f), wy(0.06f, 0.88f), 1f, 0.97f, 0.86f, 0.68f,
                wx(0.76f, 1.18f), wy(0.76f, 1.18f), glow.r, glow.g, glow.b, 0.16f,
                wx(0.20f, 0.64f), wy(0.20f, 0.64f), glow.r, glow.g, glow.b, 0.48f
            )
            batch.addGlowDisc(wx(0f, 0.94f), wy(0f, 0.94f), 0.95f, glow.r, glow.g, glow.b, 0.24f)
        }

        val showBoard = when (p.animState) {
            PlayerAnimState.SLIDING,
            PlayerAnimState.BACKFLIP,
            PlayerAnimState.FRONTFLIP,
            PlayerAnimState.BOOSTING -> true
            PlayerAnimState.JUMPING, PlayerAnimState.FALLING -> p.flipsThisAirborne > 0 || abs(p.slopeAngleDeg) > 6f
            else -> false
        }

        // 4. Sculpted desert sandboard (downhill carving, flips, boost)
        if (showBoard) {
            batch.addLineSegment(
                wx(-0.46f, 0.05f), wy(-0.46f, 0.05f),
                wx(0.48f, 0.07f), wy(0.48f, 0.07f),
                0.095f, 0.88f, 0.66f, 0.34f, 1f
            )
            batch.addLineSegment(
                wx(0.45f, 0.07f), wy(0.45f, 0.07f),
                wx(0.62f, 0.17f), wy(0.62f, 0.17f),
                0.08f, 0.98f, 0.82f, 0.46f, 1f
            )
        }

        // Compute target skeleton joints driven by true distance stride (never skates)
        val stridePhase = p.strideDistance * 2.55f
        val sSin = sin(stridePhase)
        val sCos = cos(stridePhase)
        val breath = sin(p.animClock * 2.4f) * 0.02f

        var hipX = 0f; var hipY = 0.54f
        var shoulderX = 0.06f; var shoulderY = 0.94f
        var headX = 0.09f; var headY = 1.15f
        var bKneeX = -0.10f; var bKneeY = 0.28f; var bFootX = -0.16f; var bFootY = 0.04f
        var fKneeX = 0.12f; var fKneeY = 0.28f; var fFootX = 0.18f; var fFootY = 0.04f
        var bElbowX = -0.14f; var bElbowY = 0.74f; var bHandX = -0.24f; var bHandY = 0.58f
        var fElbowX = 0.22f; var fElbowY = 0.75f; var fHandX = 0.34f; var fHandY = 0.65f

        when (p.animState) {
            PlayerAnimState.IDLE -> {
                hipY = 0.53f + breath
                shoulderX = 0.02f; shoulderY = 0.95f + breath
                headX = 0.03f; headY = 1.16f + breath
                bKneeX = -0.08f; bKneeY = 0.27f; bFootX = -0.10f; bFootY = 0.04f
                fKneeX = 0.09f; fKneeY = 0.27f; fFootX = 0.12f; fFootY = 0.04f
                bElbowX = -0.12f; bElbowY = 0.73f; bHandX = -0.14f; bHandY = 0.53f
                fElbowX = 0.14f; fElbowY = 0.73f; fHandX = 0.16f; fHandY = 0.53f
            }
            PlayerAnimState.RUNNING -> {
                val bounce = abs(sSin) * 0.052f
                val uphillLean = (p.slopeAngleDeg * 0.004f).coerceIn(-0.08f, 0.10f)
                hipX = 0.02f; hipY = 0.52f + bounce
                shoulderX = 0.11f + uphillLean; shoulderY = 0.94f + bounce
                headX = 0.15f + uphillLean; headY = 1.15f + bounce

                fKneeX = 0.05f + sSin * 0.22f
                fKneeY = 0.29f + (sCos.coerceAtLeast(0f)) * 0.11f
                fFootX = fKneeX + sSin * 0.17f - 0.05f
                fFootY = (0.04f + (sCos.coerceAtLeast(0f)) * 0.15f).coerceAtLeast(0.03f)

                bKneeX = 0.05f - sSin * 0.22f
                bKneeY = 0.29f + ((-sCos).coerceAtLeast(0f)) * 0.11f
                bFootX = bKneeX - sSin * 0.17f - 0.05f
                bFootY = (0.04f + ((-sCos).coerceAtLeast(0f)) * 0.15f).coerceAtLeast(0.03f)

                fElbowX = shoulderX - sSin * 0.18f
                fElbowY = shoulderY - 0.19f
                fHandX = fElbowX + 0.14f - sSin * 0.12f
                fHandY = fElbowY + 0.04f + (-sSin).coerceAtLeast(0f) * 0.12f

                bElbowX = shoulderX + sSin * 0.18f
                bElbowY = shoulderY - 0.19f
                bHandX = bElbowX + 0.14f + sSin * 0.12f
                bHandY = bElbowY + 0.04f + sSin.coerceAtLeast(0f) * 0.12f
            }
            PlayerAnimState.SLIDING -> {
                hipX = -0.02f; hipY = 0.43f
                shoulderX = 0.14f; shoulderY = 0.79f
                headX = 0.20f; headY = 0.98f
                bKneeX = -0.14f; bKneeY = 0.24f; bFootX = -0.22f; bFootY = 0.08f
                fKneeX = 0.18f; fKneeY = 0.26f; fFootX = 0.22f; fFootY = 0.09f
                bElbowX = -0.14f; bElbowY = 0.69f; bHandX = -0.34f; bHandY = 0.63f
                fElbowX = 0.30f; fElbowY = 0.69f; fHandX = 0.42f; fHandY = 0.73f
            }
            PlayerAnimState.JUMPING -> {
                hipX = 0.02f; hipY = 0.57f
                shoulderX = 0.10f; shoulderY = 0.99f
                headX = 0.13f; headY = 1.20f
                fKneeX = 0.22f; fKneeY = 0.44f; fFootX = 0.14f; fFootY = 0.18f
                bKneeX = -0.10f; bKneeY = 0.30f; bFootX = -0.22f; bFootY = 0.06f
                fElbowX = 0.28f; fElbowY = 1.03f; fHandX = 0.38f; fHandY = 1.19f
                bElbowX = -0.12f; bElbowY = 0.85f; bHandX = -0.26f; bHandY = 0.71f
            }
            PlayerAnimState.FALLING -> {
                hipX = 0.0f; hipY = 0.53f
                shoulderX = 0.06f; shoulderY = 0.93f
                headX = 0.10f; headY = 1.14f
                fKneeX = 0.16f; fKneeY = 0.32f; fFootX = 0.18f; fFootY = 0.08f
                bKneeX = -0.14f; bKneeY = 0.34f; bFootX = -0.22f; bFootY = 0.14f
                fElbowX = 0.26f; fElbowY = 0.91f; fHandX = 0.42f; fHandY = 0.99f
                bElbowX = -0.16f; bElbowY = 0.89f; bHandX = -0.32f; bHandY = 0.97f
            }
            PlayerAnimState.LANDING -> {
                hipX = -0.02f; hipY = 0.39f
                shoulderX = 0.12f; shoulderY = 0.75f
                headX = 0.17f; headY = 0.94f
                fKneeX = 0.22f; fKneeY = 0.24f; fFootX = 0.18f; fFootY = 0.05f
                bKneeX = -0.12f; bKneeY = 0.22f; bFootX = -0.18f; bFootY = 0.05f
                fElbowX = 0.28f; fElbowY = 0.63f; fHandX = 0.38f; fHandY = 0.53f
                bElbowX = -0.12f; bElbowY = 0.63f; bHandX = -0.26f; bHandY = 0.55f
            }
            PlayerAnimState.RECOVERING -> {
                // Smooth athletic recovery rising back into full stride after a heavy landing
                val sway = sin(p.animClock * 9.5f) * 0.04f
                hipX = 0.0f; hipY = 0.46f
                shoulderX = 0.14f; shoulderY = 0.85f
                headX = 0.19f; headY = 1.05f
                fKneeX = 0.18f + sway; fKneeY = 0.27f; fFootX = 0.18f; fFootY = 0.04f
                bKneeX = -0.14f - sway; bKneeY = 0.25f; bFootX = -0.20f; bFootY = 0.04f
                fElbowX = 0.26f; fElbowY = 0.72f; fHandX = 0.38f; fHandY = 0.68f
                bElbowX = -0.12f; bElbowY = 0.70f; bHandX = -0.28f; bHandY = 0.64f
            }
            PlayerAnimState.GLIDING -> {
                hipX = -0.14f; hipY = 0.65f
                shoulderX = 0.16f; shoulderY = 0.83f
                headX = 0.32f; headY = 0.91f
                fKneeX = -0.38f; fKneeY = 0.52f; fFootX = -0.62f; fFootY = 0.42f
                bKneeX = -0.42f; bKneeY = 0.58f; bFootX = -0.66f; bFootY = 0.50f
                fElbowX = 0.34f; fElbowY = 0.94f; fHandX = 0.52f; fHandY = 1.02f
                bElbowX = -0.08f; bElbowY = 0.94f; bHandX = -0.34f; bHandY = 1.00f
            }
            PlayerAnimState.BACKFLIP, PlayerAnimState.FRONTFLIP -> {
                hipX = 0.0f; hipY = 0.45f
                shoulderX = 0.08f; shoulderY = 0.79f
                headX = 0.12f; headY = 0.97f
                fKneeX = 0.24f; fKneeY = 0.42f; fFootX = 0.12f; fFootY = 0.14f
                bKneeX = 0.14f; bKneeY = 0.36f; bFootX = -0.04f; bFootY = 0.12f
                fElbowX = 0.24f; fElbowY = 0.62f; fHandX = 0.20f; fHandY = 0.44f
                bElbowX = -0.06f; bElbowY = 0.62f; bHandX = 0.08f; bHandY = 0.42f
            }
            PlayerAnimState.BOOSTING -> {
                hipX = -0.04f; hipY = 0.45f
                shoulderX = 0.22f; shoulderY = 0.79f
                headX = 0.34f; headY = 0.95f
                fKneeX = 0.20f; fKneeY = 0.26f; fFootX = 0.22f; fFootY = 0.08f
                bKneeX = -0.18f; bKneeY = 0.24f; bFootX = -0.26f; bFootY = 0.08f
                fElbowX = 0.36f; fElbowY = 0.72f; fHandX = 0.48f; fHandY = 0.74f
                bElbowX = -0.06f; bElbowY = 0.66f; bHandX = -0.32f; bHandY = 0.58f
            }
            PlayerAnimState.CRASHED -> {
                hipX = -0.08f; hipY = 0.26f
                shoulderX = 0.14f; shoulderY = 0.40f
                headX = 0.26f; headY = 0.52f
                fKneeX = 0.18f; fKneeY = 0.16f; fFootX = 0.26f; fFootY = 0.06f
                bKneeX = -0.20f; bKneeY = 0.18f; bFootX = -0.34f; bFootY = 0.08f
                fElbowX = 0.28f; fElbowY = 0.32f; fHandX = 0.40f; fHandY = 0.18f
                bElbowX = -0.06f; bElbowY = 0.36f; bHandX = -0.22f; bHandY = 0.26f
            }
        }

        // Pack into pre-allocated targetPose & smoothly interpolate into p.blendedPose (zero allocation)
        targetPose[0] = hipX; targetPose[1] = hipY
        targetPose[2] = shoulderX; targetPose[3] = shoulderY
        targetPose[4] = headX; targetPose[5] = headY
        targetPose[6] = bKneeX; targetPose[7] = bKneeY
        targetPose[8] = bFootX; targetPose[9] = bFootY
        targetPose[10] = fKneeX; targetPose[11] = fKneeY
        targetPose[12] = fFootX; targetPose[13] = fFootY
        targetPose[14] = bElbowX; targetPose[15] = bElbowY
        targetPose[16] = bHandX; targetPose[17] = bHandY
        targetPose[18] = fElbowX; targetPose[19] = fElbowY
        targetPose[20] = fHandX; targetPose[21] = fHandY

        val bp = p.blendedPose
        val blendAlpha = if (bp[25] < 0.5f) 1f else 0.34f
        for (i in 0 until 22) {
            bp[i] = bp[i] + (targetPose[i] - bp[i]) * blendAlpha
        }
        bp[25] = 1f

        val jHipX = bp[0]; val jHipY = bp[1]
        val jShX = bp[2]; val jShY = bp[3]
        val jHeadX = bp[4]; val jHeadY = bp[5]
        val jBKneeX = bp[6]; val jBKneeY = bp[7]
        val jBFootX = bp[8]; val jBFootY = bp[9]
        val jFKneeX = bp[10]; val jFKneeY = bp[11]
        val jFFootX = bp[12]; val jFFootY = bp[13]
        val jBElbowX = bp[14]; val jBElbowY = bp[15]
        val jBHandX = bp[16]; val jBHandY = bp[17]
        val jFElbowX = bp[18]; val jFElbowY = bp[19]
        val jFHandX = bp[20]; val jFHandY = bp[21]

        // Refined Nomad Traveler palette: deep obsidian-indigo tunic, warm ochre cloak trim, golden clasp
        val tunicR = 0.11f; val tunicG = 0.10f; val tunicB = 0.20f
        val backLimbR = 0.07f; val backLimbG = 0.06f; val backLimbB = 0.14f
        val frontLimbR = 0.16f; val frontLimbG = 0.14f; val frontLimbB = 0.26f
        val bootR = 0.24f; val bootG = 0.16f; val bootB = 0.14f
        val cloakR = 0.21f; val cloakG = 0.15f; val cloakB = 0.28f
        val trimR = 0.90f; val trimG = 0.68f; val trimB = 0.34f

        // 5. Back arm & back leg + boot
        batch.addLineSegment(wx(jShX, jShY), wy(jShX, jShY), wx(jBElbowX, jBElbowY), wy(jBElbowX, jBElbowY), 0.080f, backLimbR, backLimbG, backLimbB, 1f)
        batch.addLineSegment(wx(jBElbowX, jBElbowY), wy(jBElbowX, jBElbowY), wx(jBHandX, jBHandY), wy(jBHandX, jBHandY), 0.070f, backLimbR, backLimbG, backLimbB, 1f)
        batch.addLineSegment(wx(jHipX, jHipY), wy(jHipX, jHipY), wx(jBKneeX, jBKneeY), wy(jBKneeX, jBKneeY), 0.098f, backLimbR, backLimbG, backLimbB, 1f)
        batch.addLineSegment(wx(jBKneeX, jBKneeY), wy(jBKneeX, jBKneeY), wx(jBFootX, jBFootY), wy(jBFootX, jBFootY), 0.086f, bootR * 0.78f, bootG * 0.78f, bootB * 0.82f, 1f)

        // 6. Layered fluttering traveler cloak with warm embroidered hem
        val flutter = sin(p.animClock * 7.0f) * 0.055f + (p.vx * 0.012f)
        val cloakTailX = jHipX - 0.38f - flutter * 0.4f
        val cloakTailY = jHipY - 0.10f + flutter
        batch.addTriangle(
            wx(jShX - 0.04f, jShY + 0.03f), wy(jShX - 0.04f, jShY + 0.03f), cloakR, cloakG, cloakB, 0.97f,
            wx(cloakTailX, cloakTailY), wy(cloakTailX, cloakTailY), cloakR * 0.76f, cloakG * 0.72f, cloakB * 0.84f, 0.94f,
            wx(jHipX + 0.06f, jHipY - 0.06f), wy(jHipX + 0.06f, jHipY - 0.06f), tunicR, tunicG, tunicB, 0.97f
        )
        batch.addLineSegment(
            wx(cloakTailX, cloakTailY), wy(cloakTailX, cloakTailY),
            wx(jHipX + 0.05f, jHipY - 0.06f), wy(jHipX + 0.05f, jHipY - 0.06f),
            0.032f, trimR, trimG, trimB, 0.85f
        )

        // 7. Articulated torso, crimson sash & golden waist clasp
        batch.addLineSegment(wx(jHipX, jHipY), wy(jHipX, jHipY), wx(jShX, jShY), wy(jShX, jShY), 0.21f, tunicR, tunicG, tunicB, 1f)
        batch.addLineSegment(
            wx(jHipX - 0.10f, jHipY + 0.04f), wy(jHipX - 0.10f, jHipY + 0.04f),
            wx(jHipX + 0.11f, jHipY + 0.06f), wy(jHipX + 0.11f, jHipY + 0.06f),
            0.068f, 0.86f, 0.28f, 0.22f, 1f
        )
        batch.addCircle(wx(jHipX + 0.05f, jHipY + 0.055f), wy(jHipX + 0.05f, jHipY + 0.055f), 0.032f, 8, trimR, trimG, trimB, 0.98f)

        // 8. Front leg (with wrapped boot) & front arm
        batch.addLineSegment(wx(jHipX, jHipY), wy(jHipX, jHipY), wx(jFKneeX, jFKneeY), wy(jFKneeX, jFKneeY), 0.104f, frontLimbR, frontLimbG, frontLimbB, 1f)
        batch.addLineSegment(wx(jFKneeX, jFKneeY), wy(jFKneeX, jFKneeY), wx(jFFootX, jFFootY), wy(jFFootX, jFFootY), 0.090f, bootR, bootG, bootB, 1f)
        batch.addLineSegment(wx(jShX, jShY), wy(jShX, jShY), wx(jFElbowX, jFElbowY), wy(jFElbowX, jFElbowY), 0.085f, frontLimbR, frontLimbG, frontLimbB, 1f)
        batch.addLineSegment(wx(jFElbowX, jFElbowY), wy(jFElbowX, jFElbowY), wx(jFHandX, jFHandY), wy(jFHandX, jFHandY), 0.072f, frontLimbR, frontLimbG, frontLimbB, 1f)

        // 9. Sculpted Traveler head + hooded cowl + warm rim accent
        batch.addCircle(wx(jHeadX, jHeadY), wy(jHeadX, jHeadY), 0.148f, 12, tunicR, tunicG, tunicB, 1f)
        batch.addTriangle(
            wx(jHeadX - 0.04f, jHeadY + 0.14f), wy(jHeadX - 0.04f, jHeadY + 0.14f), cloakR, cloakG, cloakB, 1f,
            wx(jHeadX - 0.24f, jHeadY + 0.02f), wy(jHeadX - 0.24f, jHeadY + 0.02f), cloakR * 0.82f, cloakG * 0.78f, cloakB * 0.88f, 1f,
            wx(jHeadX - 0.04f, jHeadY - 0.10f), wy(jHeadX - 0.04f, jHeadY - 0.10f), tunicR, tunicG, tunicB, 1f
        )
        // Warm sunlit cowl rim + subtle luminous eye highlight for silhouette legibility
        batch.addLineSegment(
            wx(jHeadX - 0.03f, jHeadY + 0.13f), wy(jHeadX - 0.03f, jHeadY + 0.13f),
            wx(jHeadX + 0.11f, jHeadY + 0.09f), wy(jHeadX + 0.11f, jHeadY + 0.09f),
            0.026f, trimR, trimG, trimB, 0.90f
        )
        batch.addCircle(wx(jHeadX + 0.085f, jHeadY + 0.01f), wy(jHeadX + 0.085f, jHeadY + 0.01f), 0.032f, 8, glow.r, glow.g, glow.b, 0.95f)
        batch.addGlowDisc(wx(jHeadX + 0.085f, jHeadY + 0.01f), wy(jHeadX + 0.085f, jHeadY + 0.01f), 0.18f, glow.r, glow.g, glow.b, 0.22f)
    }

    /**
     * Renders the living Eagle Companion across perched, look-around, takeoff, soaring,
     * distant flight, returning, and shoulder-landing states with articulated wings & head turns.
     */
    private fun renderEagleCompanion(batch: DynamicBatch2D, engine: GameEngine, world: WorldConfig) {
        val e = engine.eagle
        if (!e.active || e.opacity <= 0.02f) return
        val cam = engine.camera
        if (e.x < cam.left - 2.5f || e.x > cam.right + 2.5f) return

        val a = e.opacity
        val dir = if (e.facingRight) 1f else -1f
        val rad = Math.toRadians(e.bodyPitchDeg.toDouble()).toFloat() * dir
        val cosA = cos(rad)
        val sinA = sin(rad)

        fun ex(lx: Float, ly: Float): Float = e.x + (lx * dir) * cosA - ly * sinA
        fun ey(lx: Float, ly: Float): Float = e.y + (lx * dir) * sinA + ly * cosA

        // Natural Golden Eagle palette: dark chestnut plumage, warm golden head mantle, amber beak
        val bodyR = 0.24f; val bodyG = 0.15f; val bodyB = 0.11f
        val wingDarkR = 0.17f; val wingDarkG = 0.10f; val wingDarkB = 0.08f
        val wingTipR = 0.34f; val wingTipG = 0.22f; val wingTipB = 0.14f
        val headR = 0.62f; val headG = 0.44f; val headB = 0.22f
        val beakR = 0.95f; val beakG = 0.76f; val beakB = 0.26f

        val isPerched = e.state == EagleState.PERCHED_IDLE || e.state == EagleState.PERCHED_LOOK_AROUND

        if (isPerched) {
            val headShiftX = e.headTurnAmount * 0.055f
            val headShiftY = abs(e.headTurnAmount) * 0.018f
            val ruffle = e.featherRuffle

            // Talons gripping the Traveler's shoulder
            batch.addLineSegment(ex(-0.04f, 0.02f), ey(-0.04f, 0.02f), ex(-0.06f, -0.04f), ey(-0.06f, -0.04f), 0.030f, beakR, beakG * 0.85f, beakB, a)
            batch.addLineSegment(ex(0.05f, 0.02f), ey(0.05f, 0.02f), ex(0.07f, -0.04f), ey(0.07f, -0.04f), 0.030f, beakR, beakG * 0.85f, beakB, a)

            // Tail feathers angled gracefully downward behind shoulder
            batch.addTriangle(
                ex(-0.08f, 0.14f), ey(-0.08f, 0.14f), wingDarkR, wingDarkG, wingDarkB, a,
                ex(-0.30f, -0.04f + ruffle * 0.3f), ey(-0.30f, -0.04f + ruffle * 0.3f), wingDarkR, wingDarkG, wingDarkB, a,
                ex(-0.20f, -0.10f), ey(-0.20f, -0.10f), bodyR, bodyG, bodyB, a
            )

            // Upright perched torso
            batch.addEllipse(ex(0f, 0.18f), ey(0f, 0.18f), 0.13f, 0.19f, 10, bodyR, bodyG, bodyB, a)

            // Folded wing (slightly opens during look-around shuffle or breeze)
            val wingLift = e.wingOpenAmount * 0.26f + ruffle * 0.2f
            batch.addTriangle(
                ex(-0.02f, 0.28f), ey(-0.02f, 0.28f), wingDarkR, wingDarkG, wingDarkB, a,
                ex(-0.22f - wingLift * 0.5f, 0.08f + wingLift), ey(-0.22f - wingLift * 0.5f, 0.08f + wingLift), wingTipR, wingTipG, wingTipB, a,
                ex(0.08f, 0.08f), ey(0.08f, 0.08f), wingDarkR, wingDarkG, wingDarkB, a
            )

            // Expressive golden-crested head + curved beak
            val hx = 0.04f + headShiftX
            val hy = 0.37f + headShiftY
            batch.addCircle(ex(hx, hy), ey(hx, hy), 0.095f, 10, headR, headG, headB, a)
            val beakDir = if (e.headTurnAmount < -0.35f) -1f else 1f
            batch.addTriangle(
                ex(hx + 0.07f * beakDir, hy + 0.02f), ey(hx + 0.07f * beakDir, hy + 0.02f), beakR, beakG, beakB, a,
                ex(hx + 0.07f * beakDir, hy - 0.04f), ey(hx + 0.07f * beakDir, hy - 0.04f), beakR * 0.9f, beakG * 0.85f, beakB, a,
                ex(hx + 0.16f * beakDir, hy - 0.02f), ey(hx + 0.16f * beakDir, hy - 0.02f), beakR, beakG, beakB, a
            )
            // Crisp amber eye
            batch.addCircle(ex(hx + 0.035f * beakDir, hy + 0.02f), ey(hx + 0.035f * beakDir, hy + 0.02f), 0.018f, 6, 1f, 0.92f, 0.48f, a)
        } else {
            // In-flight articulated eagle (TAKEOFF, FLYING_ALONGSIDE, FLYING_AWAY, RETURNING, LANDING)
            val span = 0.58f * (0.45f + 0.55f * e.wingOpenAmount)
            val flap = sin(e.wingPhase) * 0.34f * e.wingOpenAmount
            val secondaryFlap = sin(e.wingPhase - 0.55f) * 0.28f * e.wingOpenAmount

            // Back wing (behind torso for 3D depth)
            batch.addTriangle(
                ex(0.02f, 0.04f), ey(0.02f, 0.04f), wingDarkR * 0.85f, wingDarkG * 0.85f, wingDarkB * 0.85f, a * 0.95f,
                ex(-span * 0.35f, 0.10f + flap * 0.78f), ey(-span * 0.35f, 0.10f + flap * 0.78f), wingDarkR, wingDarkG, wingDarkB, a * 0.92f,
                ex(span * 0.55f, 0.14f + secondaryFlap * 0.85f), ey(span * 0.55f, 0.14f + secondaryFlap * 0.85f), wingTipR * 0.85f, wingTipG * 0.85f, wingTipB * 0.85f, a * 0.92f
            )

            // Fanned tail feathers
            batch.addTriangle(
                ex(-0.14f, 0.0f), ey(-0.14f, 0.0f), bodyR, bodyG, bodyB, a,
                ex(-0.46f, 0.10f), ey(-0.46f, 0.10f), wingDarkR, wingDarkG, wingDarkB, a,
                ex(-0.44f, -0.09f), ey(-0.44f, -0.09f), wingTipR, wingTipG, wingTipB, a
            )

            // Streamlined chestnut body
            batch.addEllipse(ex(0.02f, 0f), ey(0.02f, 0f), 0.24f, 0.11f, 10, bodyR, bodyG, bodyB, a)

            // Golden head & curved beak
            val hx = 0.26f
            val hy = 0.05f + e.headTurnAmount * 0.02f
            batch.addCircle(ex(hx, hy), ey(hx, hy), 0.092f, 10, headR, headG, headB, a)
            batch.addTriangle(
                ex(hx + 0.07f, hy + 0.025f), ey(hx + 0.07f, hy + 0.025f), beakR, beakG, beakB, a,
                ex(hx + 0.07f, hy - 0.035f), ey(hx + 0.07f, hy - 0.035f), beakR * 0.9f, beakG * 0.85f, beakB, a,
                ex(hx + 0.17f, hy - 0.025f), ey(hx + 0.17f, hy - 0.025f), beakR, beakG, beakB, a
            )
            batch.addCircle(ex(hx + 0.035f, hy + 0.02f), ey(hx + 0.035f, hy + 0.02f), 0.017f, 6, 1f, 0.94f, 0.50f, a)

            // Foreground articulated 2-segment primary wing
            val elbowX = -0.06f
            val elbowY = 0.06f + flap * 0.62f
            val tipX = -span * 1.05f
            val tipY = 0.08f + secondaryFlap * 1.12f
            batch.addTriangle(
                ex(0.12f, 0.02f), ey(0.12f, 0.02f), bodyR, bodyG, bodyB, a,
                ex(elbowX, elbowY), ey(elbowX, elbowY), wingDarkR, wingDarkG, wingDarkB, a,
                ex(-0.18f, -0.03f), ey(-0.18f, -0.03f), wingDarkR, wingDarkG, wingDarkB, a
            )
            batch.addTriangle(
                ex(elbowX, elbowY), ey(elbowX, elbowY), wingDarkR, wingDarkG, wingDarkB, a,
                ex(tipX, tipY), ey(tipX, tipY), wingTipR, wingTipG, wingTipB, a,
                ex(-0.24f, -0.02f + flap * 0.25f), ey(-0.24f, -0.02f + flap * 0.25f), wingTipR * 0.85f, wingTipG * 0.85f, wingTipB * 0.85f, a
            )

            // Subtle warm rim glow in dark/night worlds so the companion always reads clearly
            val glow = world.palette.accentGlow
            batch.addGlowDisc(ex(0.05f, 0.04f), ey(0.05f, 0.04f), 0.38f, glow.r, glow.g, glow.b, 0.09f * a)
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
            }
        }
    }
}
