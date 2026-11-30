package com.android.nafijrahaman.tepantor.game.rendering

import com.android.nafijrahaman.tepantor.data.models.GraphicsQuality
import com.android.nafijrahaman.tepantor.data.models.RgbColor
import com.android.nafijrahaman.tepantor.data.models.WorldConfig
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.GameEngine
import com.android.nafijrahaman.tepantor.game.world.EnvironmentSystem
import com.android.nafijrahaman.tepantor.game.world.GameplayRocketPhase
import com.android.nafijrahaman.tepantor.game.world.LivingScenerySystem
import com.android.nafijrahaman.tepantor.game.world.RocketSystem
import com.android.nafijrahaman.tepantor.game.world.SceneryFloraKind
import com.android.nafijrahaman.tepantor.game.world.SceneryStructureEntity
import com.android.nafijrahaman.tepantor.game.world.SceneryStructureKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Modular OpenGL ES 2.0 renderer for TEPANTORER MATH Version 2.1 living world elements:
 * 1. Distant & midground settlements (desert huts, wooden/mountain cabins, rural houses,
 *    barns, abandoned/ruined houses, watchtowers, villages, bridges, fences, wind-driven windmills)
 *    with subtle warm nighttime illuminated windows, drifting chimney smoke, and storm lightning rim glow.
 * 2. Rare decorative background mystical folklore firework rockets rising from distant settlements.
 * 3. Wind-swaying decorative trees, shrubs, grass, wildflowers, fallen branches & roots (strictly outside chasms).
 * 4. Expanded decorative wildlife (deer, rabbits, butterflies, fireflies, distant wolves, decorative snakes).
 * 5. Crisp shaded chasm cliff drop-offs so gaps always read unmistakably as deep open drops.
 * 6. Interactive mystical folklore gameplay rockets & unmistakable warning indicators (100% quality-invariant).
 */
class LivingSceneryRenderer {

    /**
     * Renders distant settlements, windmills, nighttime window lights, chimney smoke,
     * and decorative background folklore rockets in screen-normalized coordinates [0..aspect, 0..1].
     */
    fun renderDistantSettlementsAndBgRockets(
        batch: DynamicBatch2D,
        aspect: Float,
        cameraLeft: Float,
        cameraRight: Float,
        world: WorldConfig,
        env: EnvironmentSystem,
        scenery: LivingScenerySystem,
        rockets: RocketSystem,
        quality: GraphicsQuality,
        clock: Float
    ) {
        val viewSpan = (cameraRight - cameraLeft).coerceAtLeast(12f)
        val light = env.ambientLightFactor
        val nearCol = world.palette.nearRidge
        val midCol = world.palette.midMountain
        val horizon = env.skyHorizon

        for (i in scenery.structures.indices) {
            val s = scenery.structures[i]
            if (!s.active) continue

            // Parallax projection anchored to worldX with gentle depth speed
            val parallaxFactor = if (s.parallaxLayer == 0) 0.52f else 0.76f
            val relX = (s.worldX - cameraLeft) * parallaxFactor / viewSpan
            val sx = relX * aspect
            if (sx < -0.25f || sx > aspect + 0.25f) continue

            val depthScale = if (s.parallaxLayer == 0) 0.030f else 0.044f
            val baseY = (if (s.parallaxLayer == 0) 0.235f else 0.175f) + s.baseYOffset
            val w = s.width * depthScale
            val h = s.height * depthScale

            // Atmospheric perspective tint + brief storm lightning illumination
            val baseTone = if (s.parallaxLayer == 0) {
                midCol.lerp(horizon, 0.28f)
            } else {
                nearCol.lerp(world.palette.ruinTone, 0.24f)
            }
            val lightScale = (0.48f + light * 0.48f).coerceIn(0.40f, 0.98f)
            val flashBoost = s.lightningGlow * 0.55f
            val r = (baseTone.r * lightScale + flashBoost * 0.72f).coerceIn(0f, 1f)
            val g = (baseTone.g * lightScale + flashBoost * 0.78f).coerceIn(0f, 1f)
            val b = (baseTone.b * lightScale + flashBoost * 0.92f).coerceIn(0f, 1f)
            val roofR = (r * 0.78f + flashBoost * 0.35f).coerceIn(0f, 1f)
            val roofG = (g * 0.74f + flashBoost * 0.38f).coerceIn(0f, 1f)
            val roofB = (b * 0.74f + flashBoost * 0.45f).coerceIn(0f, 1f)
            val alpha = if (s.parallaxLayer == 0) 0.88f else 0.94f

            drawStructureSilhouette(
                batch = batch,
                s = s,
                sx = sx,
                baseY = baseY,
                w = w,
                h = h,
                r = r,
                g = g,
                b = b,
                roofR = roofR,
                roofG = roofG,
                roofB = roofB,
                alpha = alpha,
                env = env,
                quality = quality,
                clock = clock
            )
        }

        // Rare decorative background mystical folklore firework rockets (zero collision)
        for (i in rockets.backgroundRockets.indices) {
            val br = rockets.backgroundRockets[i]
            if (!br.active) continue
            val bx = br.screenNormX.coerceIn(0.05f, aspect - 0.05f)
            val by = br.yNorm.coerceIn(0.18f, 0.92f)
            val (cr, cg, cb) = fireworkPalette(br.hueIndex)

            if (!br.bursted) {
                // Ascending folklore spark head + soft tapered tail
                val tailLen = 0.055f * br.scale
                batch.addLineSegment(
                    bx, by,
                    bx - br.vxNorm * 0.14f, by - tailLen,
                    0.0055f * br.scale, 1.0f, 0.84f, 0.52f, 0.65f
                )
                batch.addCircle(bx, by, 0.0065f * br.scale, 8, cr, cg, cb, 0.92f)
                batch.addGlowDisc(bx, by, 0.028f * br.scale, cr, cg, cb, 0.36f)
            } else {
                // Restrained, atmospheric folklore firework burst blooming & fading in distant sky
                val progress = (br.age / br.burstDuration).coerceIn(0f, 1f)
                val fade = (1f - progress) * (1f - progress)
                val radius = (0.018f + progress * 0.072f) * br.scale
                val rays = if (quality == GraphicsQuality.LOW) 6 else 10
                for (k in 0 until rays) {
                    val ang = (k.toFloat() / rays.toFloat()) * (PI.toFloat() * 2f) + br.hueIndex * 0.4f
                    val px = bx + cos(ang) * radius
                    val py = by + sin(ang) * radius - progress * progress * 0.022f
                    batch.addLineSegment(
                        bx + cos(ang) * radius * 0.35f,
                        by + sin(ang) * radius * 0.35f,
                        px,
                        py,
                        0.0038f * br.scale,
                        cr, cg, cb, fade * 0.72f
                    )
                    batch.addCircle(px, py, 0.0042f * br.scale, 6, 1.0f, 0.94f, 0.76f, fade * 0.86f)
                }
                batch.addGlowDisc(bx, by, radius * 1.15f, cr, cg, cb, fade * 0.24f)
            }
        }
    }

    private fun drawStructureSilhouette(
        batch: DynamicBatch2D,
        s: SceneryStructureEntity,
        sx: Float,
        baseY: Float,
        w: Float,
        h: Float,
        r: Float,
        g: Float,
        b: Float,
        roofR: Float,
        roofG: Float,
        roofB: Float,
        alpha: Float,
        env: EnvironmentSystem,
        quality: GraphicsQuality,
        clock: Float
    ) {
        when (s.kind) {
            SceneryStructureKind.WINDMILL -> {
                // Tapered traditional rural / highland windmill tower
                val baseHalf = w * 0.42f
                val topHalf = w * 0.22f
                batch.addTriangle(
                    sx - baseHalf, baseY, r, g, b, alpha,
                    sx + baseHalf, baseY, r * 0.92f, g * 0.92f, b * 0.94f, alpha,
                    sx - topHalf, baseY + h * 0.82f, r * 1.04f, g * 1.02f, b * 1.0f, alpha
                )
                batch.addTriangle(
                    sx + baseHalf, baseY, r * 0.92f, g * 0.92f, b * 0.94f, alpha,
                    sx + topHalf, baseY + h * 0.82f, r * 0.96f, g * 0.95f, b * 0.96f, alpha,
                    sx - topHalf, baseY + h * 0.82f, r * 1.04f, g * 1.02f, b * 1.0f, alpha
                )
                // Dome/conical cap
                batch.addTriangle(
                    sx - topHalf * 1.2f, baseY + h * 0.82f, roofR, roofG, roofB, alpha,
                    sx + topHalf * 1.2f, baseY + h * 0.82f, roofR, roofG, roofB, alpha,
                    sx, baseY + h, roofR * 1.12f, roofG * 1.10f, roofB * 1.08f, alpha
                )
                // Wind-responsive rotating 4-sail blades
                val hubX = sx
                val hubY = baseY + h * 0.78f
                val bladeLen = h * 0.56f
                val angleRad = (s.bladeAngleDeg * PI / 180.0).toFloat()
                for (bi in 0 until 4) {
                    val a = angleRad + bi * (PI.toFloat() * 0.5f)
                    val bx = hubX + cos(a) * bladeLen
                    val by = hubY + sin(a) * bladeLen
                    batch.addLineSegment(hubX, hubY, bx, by, w * 0.08f, roofR * 0.92f, roofG * 0.90f, roofB * 0.88f, alpha)
                    // Sail cloth vane along outer half of spar
                    val px = -sin(a) * (w * 0.14f)
                    val py = cos(a) * (w * 0.14f)
                    val midX = hubX + cos(a) * bladeLen * 0.34f
                    val midY = hubY + sin(a) * bladeLen * 0.34f
                    batch.addTriangle(
                        midX, midY, r * 1.16f, g * 1.14f, b * 1.10f, alpha * 0.78f,
                        bx, by, r * 1.16f, g * 1.14f, b * 1.10f, alpha * 0.78f,
                        bx + px, by + py, r * 1.06f, g * 1.04f, b * 1.02f, alpha * 0.68f
                    )
                }
                batch.addCircle(hubX, hubY, w * 0.09f, 8, roofR, roofG, roofB, alpha)
                drawStructureWindows(batch, s, sx, baseY + h * 0.34f, w * 0.36f, h * 0.24f, clock)
            }

            SceneryStructureKind.WATCHTOWER -> {
                val tw = w * 0.62f
                batch.addQuad(sx - tw * 0.5f, baseY, tw, h * 0.78f, r, g, b, alpha)
                // Flared observation balcony + peaked lookout roof
                batch.addQuad(sx - tw * 0.68f, baseY + h * 0.76f, tw * 1.36f, h * 0.12f, roofR, roofG, roofB, alpha)
                batch.addTriangle(
                    sx - tw * 0.78f, baseY + h * 0.88f, roofR, roofG, roofB, alpha,
                    sx + tw * 0.78f, baseY + h * 0.88f, roofR, roofG, roofB, alpha,
                    sx, baseY + h * 1.08f, roofR * 1.15f, roofG * 1.12f, roofB * 1.08f, alpha
                )
                drawStructureWindows(batch, s, sx, baseY + h * 0.56f, tw * 0.55f, h * 0.24f, clock)
            }

            SceneryStructureKind.VILLAGE_CLUSTER -> {
                // 3 varied nestled cottages with staggered roofs forming a peaceful distant hamlet
                val subW1 = w * 0.32f; val subH1 = h * 0.68f
                val subW2 = w * 0.36f; val subH2 = h * 0.86f
                val subW3 = w * 0.28f; val subH3 = h * 0.62f
                drawSimpleHouse(batch, sx - w * 0.30f, baseY, subW1, subH1, r, g, b, roofR, roofG, roofB, alpha, s.roofStyle)
                drawSimpleHouse(batch, sx, baseY, subW2, subH2, r * 1.05f, g * 1.04f, b * 1.03f, roofR, roofG, roofB, alpha, (s.roofStyle + 1) % 3)
                drawSimpleHouse(batch, sx + w * 0.31f, baseY, subW3, subH3, r * 0.94f, g * 0.94f, b * 0.95f, roofR, roofG, roofB, alpha, s.roofStyle)
                drawStructureWindows(batch, s, sx, baseY + h * 0.26f, w * 0.78f, h * 0.28f, clock)
                if (s.hasChimney && quality != GraphicsQuality.LOW) {
                    drawChimneySmoke(batch, sx + subW2 * 0.24f, baseY + subH2 * 1.05f, w * 0.06f, s.smokePhase, env)
                }
            }

            SceneryStructureKind.BARN -> {
                // Gambrel-roofed countryside barn
                val bw = w * 0.86f
                batch.addQuad(sx - bw * 0.5f, baseY, bw, h * 0.58f, r, g, b, alpha)
                batch.addTriangle(
                    sx - bw * 0.56f, baseY + h * 0.58f, roofR, roofG, roofB, alpha,
                    sx + bw * 0.56f, baseY + h * 0.58f, roofR, roofG, roofB, alpha,
                    sx, baseY + h * 1.02f, roofR * 1.1f, roofG * 1.06f, roofB * 1.04f, alpha
                )
                drawStructureWindows(batch, s, sx, baseY + h * 0.30f, bw * 0.56f, h * 0.24f, clock)
            }

            SceneryStructureKind.DECORATIVE_BRIDGE -> {
                // Distant arched stone/wooden valley footbridge
                batch.addQuad(sx - w * 0.5f, baseY + h * 0.45f, w, h * 0.16f, r, g, b, alpha)
                batch.addQuad(sx - w * 0.46f, baseY, w * 0.14f, h * 0.50f, roofR, roofG, roofB, alpha)
                batch.addQuad(sx - w * 0.07f, baseY, w * 0.14f, h * 0.48f, roofR, roofG, roofB, alpha)
                batch.addQuad(sx + w * 0.32f, baseY, w * 0.14f, h * 0.50f, roofR, roofG, roofB, alpha)
                // Low bridge handrail posts
                batch.addQuad(sx - w * 0.48f, baseY + h * 0.60f, w * 0.96f, h * 0.05f, r * 1.08f, g * 1.06f, b * 1.04f, alpha * 0.85f)
            }

            SceneryStructureKind.DECORATIVE_FENCE -> {
                val posts = 4
                val step = w / posts
                for (p in 0..posts) {
                    val px = sx - w * 0.5f + p * step
                    batch.addQuad(px - w * 0.025f, baseY, w * 0.05f, h, roofR, roofG, roofB, alpha * 0.88f)
                }
                batch.addQuad(sx - w * 0.5f, baseY + h * 0.65f, w, h * 0.12f, r, g, b, alpha * 0.86f)
                batch.addQuad(sx - w * 0.5f, baseY + h * 0.32f, w, h * 0.10f, r, g, b, alpha * 0.84f)
            }

            SceneryStructureKind.ABANDONED_HOUSE, SceneryStructureKind.RUINED_HOUSE -> {
                // Weathered cottage / ruined stone house with broken asymmetric roofline
                batch.addQuad(sx - w * 0.45f, baseY, w * 0.90f, h * 0.56f, r, g, b, alpha)
                batch.addTriangle(
                    sx - w * 0.48f, baseY + h * 0.56f, roofR, roofG, roofB, alpha,
                    sx + w * 0.15f, baseY + h * 0.56f, roofR, roofG, roofB, alpha,
                    sx - w * 0.18f, baseY + h * 0.92f, roofR * 1.08f, roofG * 1.06f, roofB * 1.04f, alpha
                )
                // Broken stone wall stub on right side
                batch.addQuad(sx + w * 0.22f, baseY + h * 0.56f, w * 0.22f, h * 0.18f, r * 0.92f, g * 0.90f, b * 0.90f, alpha)
                drawStructureWindows(batch, s, sx - w * 0.08f, baseY + h * 0.24f, w * 0.50f, h * 0.24f, clock)
            }

            SceneryStructureKind.DESERT_HUT,
            SceneryStructureKind.WOODEN_CABIN,
            SceneryStructureKind.MOUNTAIN_CABIN,
            SceneryStructureKind.RURAL_HOUSE -> {
                val style = if (s.kind == SceneryStructureKind.DESERT_HUT) 1 else 0
                drawSimpleHouse(batch, sx, baseY, w, h, r, g, b, roofR, roofG, roofB, alpha, style)
                if (s.kind == SceneryStructureKind.MOUNTAIN_CABIN && s.worldId == WorldId.NEON_FRONTIER) {
                    // Snow-dusted roof ridge for Frozen Peaks mountain cabins
                    batch.addTriangle(
                        sx - w * 0.56f, baseY + h * 0.64f, 0.86f, 0.93f, 0.99f, alpha * 0.88f,
                        sx + w * 0.56f, baseY + h * 0.64f, 0.86f, 0.93f, 0.99f, alpha * 0.88f,
                        sx, baseY + h * 1.03f, 0.95f, 0.98f, 1.0f, alpha * 0.94f
                    )
                }
                drawStructureWindows(batch, s, sx, baseY + h * 0.26f, w * 0.62f, h * 0.26f, clock)
                if (s.hasChimney && quality != GraphicsQuality.LOW) {
                    val chX = sx + w * 0.24f
                    val chY = baseY + h * 0.86f
                    batch.addQuad(chX - w * 0.05f, chY - h * 0.14f, w * 0.10f, h * 0.22f, roofR, roofG, roofB, alpha)
                    drawChimneySmoke(batch, chX, chY + h * 0.10f, w * 0.07f, s.smokePhase, env)
                }
            }
        }
    }

    private fun drawSimpleHouse(
        batch: DynamicBatch2D,
        sx: Float,
        baseY: Float,
        w: Float,
        h: Float,
        r: Float,
        g: Float,
        b: Float,
        roofR: Float,
        roofG: Float,
        roofB: Float,
        alpha: Float,
        roofStyle: Int
    ) {
        batch.addQuad(sx - w * 0.45f, baseY, w * 0.90f, h * 0.62f, r, g, b, alpha)
        if (roofStyle == 1) {
            // Flat adobe roof with gentle desert dome
            batch.addQuad(sx - w * 0.49f, baseY + h * 0.60f, w * 0.98f, h * 0.10f, roofR, roofG, roofB, alpha)
            batch.addEllipse(sx, baseY + h * 0.70f, w * 0.34f, h * 0.24f, 10, roofR * 1.05f, roofG * 1.03f, roofB, alpha)
        } else {
            // Classic pitched gable roof
            batch.addTriangle(
                sx - w * 0.56f, baseY + h * 0.60f, roofR, roofG, roofB, alpha,
                sx + w * 0.56f, baseY + h * 0.60f, roofR, roofG, roofB, alpha,
                sx, baseY + h * 1.02f, roofR * 1.12f, roofG * 1.08f, roofB * 1.05f, alpha
            )
        }
    }

    /**
     * Renders subtle, atmospheric warm yellow/orange nighttime illuminated windows.
     * Only active on houses with non-zero [SceneryStructureEntity.litWindowMask] during sunset/night.
     */
    private fun drawStructureWindows(
        batch: DynamicBatch2D,
        s: SceneryStructureEntity,
        centerX: Float,
        windowY: Float,
        spanW: Float,
        windowH: Float,
        clock: Float
    ) {
        if (s.windowCount <= 0 || s.litWindowMask == 0 || s.windowGlowAlpha <= 0.03f) return
        val count = s.windowCount.coerceAtMost(5)
        val winW = (spanW / (count * 2.2f)).coerceIn(0.0045f, 0.011f)
        val winH = (windowH * 0.45f).coerceIn(0.0055f, 0.013f)

        // Subtle warm yellow -> honey-orange variation
        val warmR = 1.0f
        val warmG = 0.74f + s.windowWarmthBias * 0.16f
        val warmB = 0.28f + s.windowWarmthBias * 0.14f

        for (wIdx in 0 until count) {
            if ((s.litWindowMask and (1 shl wIdx)) == 0) continue
            val t = if (count == 1) 0f else (wIdx.toFloat() / (count - 1).toFloat()) - 0.5f
            val wx = centerX + t * spanW * 0.85f
            val flicker = 0.92f + 0.08f * sin(clock * 2.4f + s.worldX + wIdx * 1.7f)
            val a = (s.windowGlowAlpha * flicker * 0.90f).coerceIn(0f, 0.92f)
            batch.addQuad(wx - winW * 0.5f, windowY, winW, winH, warmR, warmG, warmB, a)
            // Restrained warm halo around the window (never oversized)
            batch.addGlowDisc(wx, windowY + winH * 0.5f, winW * 2.1f, warmR, warmG * 0.9f, warmB * 0.8f, a * 0.24f)
        }
    }

    private fun drawChimneySmoke(
        batch: DynamicBatch2D,
        x: Float,
        y: Float,
        baseRadius: Float,
        smokePhase: Float,
        env: EnvironmentSystem
    ) {
        val drift = (0.015f + env.windStrength * 0.045f)
        for (p in 0 until 3) {
            val cycle = ((smokePhase * 0.35f + p * 0.33f) % 1f)
            val px = x - cycle * drift + sin(smokePhase + p * 1.5f) * 0.004f
            val py = y + cycle * 0.052f
            val r = baseRadius * (0.65f + cycle * 1.15f)
            val a = (1f - cycle) * 0.18f
            batch.addCircle(px, py, r, 7, 0.84f, 0.85f, 0.90f, a)
        }
    }

    /**
     * Renders wind-swaying decorative trees, shrubs, grass, wildflowers, fallen branches, and roots
     * strictly outside chasm X ranges so chasms are never visually obscured.
     */
    fun renderDecorativeFlora(
        batch: DynamicBatch2D,
        engine: GameEngine,
        world: WorldConfig,
        depthLayer: Int
    ) {
        val cam = engine.camera
        val light = (0.60f + engine.environment.ambientLightFactor * 0.42f).coerceIn(0.50f, 1.04f)
        val crest = world.palette.terrainCrest
        val ruin = world.palette.ruinTone

        for (i in engine.livingScenery.flora.indices) {
            val f = engine.livingScenery.flora[i]
            if (!f.active || f.depthLayer != depthLayer) continue
            if (f.worldX < cam.left - 2.5f || f.worldX > cam.right + 2.5f) continue
            // CRITICAL: never draw decorative flora inside or right over a chasm opening!
            if (engine.terrain.findGapOverlapping(f.worldX - 0.65f, f.worldX + 0.65f) != null) continue

            val gy = engine.terrain.getSurfaceHeightAt(f.worldX)
            val s = f.scale
            val sway = f.swayOffset

            when (f.kind) {
                SceneryFloraKind.DECORATIVE_TREE -> {
                    val trunkH = 1.65f * s
                    val barkR = 0.28f * light; val barkG = 0.20f * light; val barkB = 0.14f * light
                    // Slightly wind-leaning trunk
                    batch.addLineSegment(f.worldX, gy - 0.08f, f.worldX + sway * 0.45f, gy + trunkH, 0.22f * s, barkR, barkG, barkB, 0.86f)
                    val topX = f.worldX + sway * 0.95f
                    val topY = gy + trunkH
                    when (world.id) {
                        WorldId.GOLDEN_DUNES -> {
                            // Desert acacia / windswept palm silhouette
                            batch.addEllipse(topX, topY + 0.12f * s, 0.85f * s, 0.26f * s, 10, 0.46f * light, 0.48f * light, 0.26f * light, 0.84f)
                            batch.addEllipse(topX + 0.22f * s, topY + 0.24f * s, 0.56f * s, 0.18f * s, 8, 0.58f * light, 0.56f * light, 0.30f * light, 0.80f)
                        }
                        WorldId.NEON_FRONTIER -> {
                            // Snow-laden alpine pine swaying in highland wind
                            for (tier in 0 until 3) {
                                val ty = gy + trunkH * (0.36f + tier * 0.26f)
                                val tw = (0.76f - tier * 0.16f) * s
                                val th = 0.72f * s
                                val tx = f.worldX + sway * (0.4f + tier * 0.35f)
                                batch.addTriangle(
                                    tx - tw, ty, 0.18f * light, 0.30f * light, 0.38f * light, 0.86f,
                                    tx + tw, ty, 0.14f * light, 0.24f * light, 0.34f * light, 0.86f,
                                    tx + sway * 0.25f, ty + th, 0.82f * light, 0.90f * light, 0.98f * light, 0.88f
                                )
                            }
                        }
                        WorldId.BEYOND_HORIZON -> {
                            // Ancient twilight cypress & gilded-leaf ruin tree
                            batch.addEllipse(topX, topY + 0.25f * s, 0.54f * s, 0.72f * s, 10, 0.24f * light, 0.22f * light, 0.30f * light, 0.84f)
                            batch.addEllipse(topX + 0.14f * s, topY + 0.42f * s, 0.36f * s, 0.44f * s, 8, 0.58f * light, 0.44f * light, 0.26f * light, 0.78f)
                        }
                        WorldId.ENCHANTED_WILDS -> {
                            // Lush Emerald Forest broadleaf canopy swaying smoothly
                            batch.addCircle(topX - 0.36f * s, topY - 0.05f * s, 0.52f * s, 10, 0.14f * light, 0.36f * light, 0.18f * light, 0.86f)
                            batch.addCircle(topX + 0.36f * s, topY - 0.02f * s, 0.48f * s, 10, 0.16f * light, 0.40f * light, 0.20f * light, 0.86f)
                            batch.addCircle(topX, topY + 0.22f * s, 0.62f * s, 12, 0.24f * light, 0.54f * light, 0.24f * light, 0.88f)
                        }
                    }
                }
                SceneryFloraKind.SHRUB -> {
                    val sr = if (world.id == WorldId.GOLDEN_DUNES) 0.52f else if (world.id == WorldId.NEON_FRONTIER) 0.58f else 0.20f
                    val sg = if (world.id == WorldId.GOLDEN_DUNES) 0.46f else if (world.id == WorldId.NEON_FRONTIER) 0.72f else 0.46f
                    val sb = if (world.id == WorldId.GOLDEN_DUNES) 0.26f else if (world.id == WorldId.NEON_FRONTIER) 0.82f else 0.22f
                    batch.addEllipse(f.worldX + sway * 0.35f, gy + 0.18f * s, 0.38f * s, 0.22f * s, 8, sr * light, sg * light, sb * light, 0.80f)
                    batch.addEllipse(f.worldX + 0.22f * s + sway * 0.45f, gy + 0.14f * s, 0.26f * s, 0.17f * s, 8, sr * 1.12f * light, sg * 1.12f * light, sb * light, 0.78f)
                }
                SceneryFloraKind.GRASS_CLUSTER -> {
                    for (gIdx in -1..1) {
                        val bx = f.worldX + gIdx * 0.09f * s
                        val bh = (0.28f + (if (gIdx == 0) 0.14f else 0f)) * s
                        batch.addLineSegment(
                            bx, gy - 0.03f,
                            bx + gIdx * 0.07f * s + sway * 1.15f, gy + bh,
                            0.042f * s,
                            crest.r * 0.86f * light, crest.g * 0.90f * light, crest.b * 0.72f * light, 0.78f
                        )
                    }
                }
                SceneryFloraKind.WILDFLOWERS -> {
                    val (fr, fg, fb) = when (f.colorVariant % 3) {
                        0 -> Triple(0.98f, 0.78f, 0.26f)
                        1 -> Triple(0.96f, 0.54f, 0.62f)
                        else -> Triple(0.76f, 0.88f, 1.0f)
                    }
                    for (wIdx in -1..1) {
                        val bx = f.worldX + wIdx * 0.14f * s
                        val topX = bx + sway * 1.25f
                        val topY = gy + (0.26f + (wIdx and 1) * 0.08f) * s
                        batch.addLineSegment(bx, gy - 0.02f, topX, topY, 0.032f, 0.24f * light, 0.50f * light, 0.24f * light, 0.80f)
                        batch.addCircle(topX, topY, 0.055f * s, 6, fr * light, fg * light, fb * light, 0.88f)
                    }
                }
                SceneryFloraKind.FALLEN_BRANCH_DECOR -> {
                    // Low flat decorative twig (strictly visual, flat against ground)
                    batch.addLineSegment(
                        f.worldX - 0.34f * s, gy + 0.02f,
                        f.worldX + 0.36f * s, gy + 0.06f,
                        0.065f * s, ruin.r * 0.62f * light, ruin.g * 0.48f * light, ruin.b * 0.34f * light, 0.74f
                    )
                }
                SceneryFloraKind.EXPOSED_ROOT_DECOR -> {
                    batch.addLineSegment(
                        f.worldX - 0.28f * s, gy - 0.04f,
                        f.worldX + 0.06f * s, gy + 0.07f,
                        0.055f * s, 0.34f * light, 0.24f * light, 0.16f * light, 0.72f
                    )
                    batch.addLineSegment(
                        f.worldX + 0.04f * s, gy + 0.06f,
                        f.worldX + 0.32f * s, gy - 0.03f,
                        0.048f * s, 0.30f * light, 0.21f * light, 0.14f * light, 0.70f
                    )
                }
            }
        }
    }

    /**
     * Renders expanded V2.1 ambient decorative wildlife:
     * Deer, Rabbits, Butterflies, Nighttime Fireflies / Wisps, Distant Wolves, Decorative Snakes.
     * Strictly decorative — zero collision.
     */
    fun renderExpandedWildlife(batch: DynamicBatch2D, engine: GameEngine, world: WorldConfig) {
        val cam = engine.camera
        val light = (0.58f + engine.environment.ambientLightFactor * 0.44f).coerceIn(0.45f, 1.0f)

        // 1. Deer (peaceful forest & highland silhouettes)
        for (i in engine.wildlife.deer.indices) {
            val d = engine.wildlife.deer[i]
            if (!d.active || d.opacity <= 0.02f) continue
            if (d.x < cam.left - 2f || d.x > cam.right + 2f) continue
            val dir = if (d.facingRight) 1f else -1f
            val s = 0.92f
            val a = d.opacity * 0.90f
            val r = 0.56f * light; val g = 0.38f * light; val b = 0.24f * light
            val stride = if (d.grazing) 0f else sin(d.walkPhase) * 0.20f * s
            // Legs
            batch.addLineSegment(d.x - 0.24f * dir * s, d.y + 0.55f * s, d.x - (0.26f + stride) * dir * s, d.y + 0.02f, 0.055f * s, r * 0.7f, g * 0.7f, b * 0.7f, a)
            batch.addLineSegment(d.x + 0.24f * dir * s, d.y + 0.55f * s, d.x + (0.26f - stride) * dir * s, d.y + 0.02f, 0.055f * s, r * 0.7f, g * 0.7f, b * 0.7f, a)
            // Body & graceful neck/head
            batch.addEllipse(d.x, d.y + 0.62f * s, 0.42f * s, 0.19f * s, 10, r, g, b, a)
            val neckX = d.x + 0.34f * dir * s
            val headX = d.x + 0.48f * dir * s
            val headY = if (d.grazing) d.y + 0.78f * s else d.y + 1.04f * s
            batch.addLineSegment(neckX, d.y + 0.70f * s, headX, headY, 0.11f * s, r, g, b, a)
            batch.addEllipse(headX + 0.08f * dir * s, headY, 0.14f * s, 0.09f * s, 8, r * 1.06f, g * 1.04f, b, a)
            // Branching antlers on alternate deer
            if ((i and 1) == 0) {
                batch.addLineSegment(headX, headY + 0.06f * s, headX - 0.10f * dir * s, headY + 0.32f * s, 0.032f * s, 0.76f * light, 0.68f * light, 0.54f * light, a)
                batch.addLineSegment(headX - 0.05f * dir * s, headY + 0.19f * s, headX + 0.08f * dir * s, headY + 0.28f * s, 0.028f * s, 0.76f * light, 0.68f * light, 0.54f * light, a)
            }
        }

        // 2. Rabbits (small hopping woodland creatures)
        for (i in engine.wildlife.rabbits.indices) {
            val rb = engine.wildlife.rabbits[i]
            if (!rb.active) continue
            if (rb.x < cam.left - 1.5f || rb.x > cam.right + 1.5f) continue
            val dir = if (rb.facingRight) 1f else -1f
            val a = 0.90f
            val rr = 0.78f * light; val rg = 0.72f * light; val rbl = 0.64f * light
            val hy = rb.y
            batch.addEllipse(rb.x, hy + 0.15f, 0.16f, 0.11f, 8, rr, rg, rbl, a)
            batch.addCircle(rb.x + 0.14f * dir, hy + 0.24f, 0.085f, 8, rr, rg, rbl, a)
            // Long ears + fluffy tail
            batch.addLineSegment(rb.x + 0.12f * dir, hy + 0.30f, rb.x + 0.06f * dir, hy + 0.45f, 0.036f, rr, rg, rbl, a)
            batch.addCircle(rb.x - 0.16f * dir, hy + 0.16f, 0.055f, 6, 0.96f, 0.95f, 0.92f, a)
        }

        // 3. Butterflies (gentle sunlit fluttering accents)
        for (i in engine.wildlife.butterflies.indices) {
            val bf = engine.wildlife.butterflies[i]
            if (!bf.active) continue
            if (bf.x < cam.left - 1f || bf.x > cam.right + 1f) continue
            val wingSpread = 0.04f + kotlin.math.abs(sin(bf.flutterPhase)) * 0.09f
            val (br, bg, bb) = when (bf.hueVariant % 3) {
                0 -> Triple(1.0f, 0.80f, 0.28f)
                1 -> Triple(0.96f, 0.60f, 0.34f)
                else -> Triple(0.62f, 0.88f, 1.0f)
            }
            batch.addEllipse(bf.x - wingSpread * 0.6f, bf.y + wingSpread * 0.25f, wingSpread, wingSpread * 0.65f, 6, br, bg, bb, 0.88f)
            batch.addEllipse(bf.x + wingSpread * 0.6f, bf.y + wingSpread * 0.25f, wingSpread, wingSpread * 0.65f, 6, br, bg, bb, 0.88f)
        }

        // 4. Fireflies / Nighttime Wisps (soft warm emerald-gold twilight glow)
        for (i in engine.wildlife.fireflies.indices) {
            val ff = engine.wildlife.fireflies[i]
            if (!ff.active) continue
            if (ff.x < cam.left - 1f || ff.x > cam.right + 1f) continue
            val pulse = 0.38f + 0.62f * (0.5f + 0.5f * sin(ff.pulsePhase))
            val a = (pulse * (0.45f + engine.environment.starOpacity * 0.50f)).coerceIn(0f, 0.95f)
            val isKingdom = ff.fantasyTint || world.id == WorldId.BEYOND_HORIZON
            val fr = if (isKingdom) 0.78f else 0.94f
            val fg = if (isKingdom) 0.88f else 1.00f
            val fb = if (isKingdom) 1.00f else 0.44f
            batch.addCircle(ff.x, ff.y, 0.036f, 6, 1.0f, 1.0f, 0.85f, a)
            batch.addGlowDisc(ff.x, ff.y, 0.24f, fr, fg, fb, a * 0.44f)
        }

        // 5. Distant Wolves (Frozen Peaks & Forgotten Kingdom silhouettes)
        for (i in engine.wildlife.wolves.indices) {
            val w = engine.wildlife.wolves[i]
            if (!w.active || w.opacity <= 0.02f) continue
            if (w.x < cam.left - 2f || w.x > cam.right + 2f) continue
            val dir = if (w.facingRight) 1f else -1f
            val a = w.opacity * 0.86f
            val s = 0.90f
            val wr = if (world.id == WorldId.NEON_FRONTIER) 0.64f * light else 0.34f * light
            val wg = if (world.id == WorldId.NEON_FRONTIER) 0.70f * light else 0.34f * light
            val wb = if (world.id == WorldId.NEON_FRONTIER) 0.78f * light else 0.40f * light
            val leg = sin(w.stridePhase) * 0.16f * s
            batch.addLineSegment(w.x - 0.24f * dir * s, w.y + 0.38f * s, w.x - (0.26f + leg) * dir * s, w.y + 0.02f, 0.06f * s, wr * 0.75f, wg * 0.75f, wb * 0.78f, a)
            batch.addLineSegment(w.x + 0.24f * dir * s, w.y + 0.38f * s, w.x + (0.26f - leg) * dir * s, w.y + 0.02f, 0.06f * s, wr * 0.75f, wg * 0.75f, wb * 0.78f, a)
            batch.addEllipse(w.x, w.y + 0.42f * s, 0.38f * s, 0.15f * s, 10, wr, wg, wb, a)
            batch.addLineSegment(w.x - 0.32f * dir * s, w.y + 0.44f * s, w.x - 0.64f * dir * s, w.y + 0.30f * s, 0.09f * s, wr * 0.85f, wg * 0.85f, wb * 0.90f, a)
            val hx = w.x + 0.38f * dir * s
            val hy = w.y + 0.56f * s
            batch.addEllipse(hx, hy, 0.16f * s, 0.10f * s, 8, wr, wg, wb, a)
            // Pointed wolf ears
            batch.addTriangle(hx - 0.04f * dir * s, hy + 0.07f * s, wr, wg, wb, a, hx + 0.05f * dir * s, hy + 0.07f * s, wr, wg, wb, a, hx, hy + 0.22f * s, wr, wg, wb, a)
        }

        // 6. Decorative Snakes (strictly low, flat slithering desert/forest ambient snakes — zero collision)
        for (i in engine.wildlife.decorativeSnakes.indices) {
            val sn = engine.wildlife.decorativeSnakes[i]
            if (!sn.active) continue
            if (sn.x < cam.left - 1.5f || sn.x > cam.right + 1.5f) continue
            val a = 0.82f
            val isDesert = sn.worldId == WorldId.GOLDEN_DUNES
            val sr = (if (isDesert) 0.56f else 0.24f) * light
            val sg = (if (isDesert) 0.46f else 0.46f) * light
            val sb = (if (isDesert) 0.28f else 0.22f) * light
            val segs = 5
            val halfL = sn.length * 0.5f
            var prevX = sn.x - halfL
            var prevY = sn.y + 0.04f
            for (k in 1..segs) {
                val t = k.toFloat() / segs.toFloat()
                val nx = sn.x - halfL + t * sn.length
                val ny = sn.y + 0.04f + sin(sn.slitherPhase + t * 5.2f) * 0.032f
                batch.addLineSegment(prevX, prevY, nx, ny, 0.052f * (1f - t * 0.35f), sr, sg, sb, a)
                prevX = nx
                prevY = ny
            }
        }
    }

    /**
     * Draws unmistakable vertical shaded cliff faces & chasm depth shadow at every TerrainGap edge
     * so chasms never look flat or ambiguous.
     */
    fun renderChasmCliffs(batch: DynamicBatch2D, engine: GameEngine, world: WorldConfig) {
        val cam = engine.camera
        val deepBottom = cam.bottom - 4.0f
        val fill = world.palette.terrainFill
        val crest = world.palette.terrainCrest
        val light = (0.55f + engine.environment.ambientLightFactor * 0.40f).coerceIn(0.45f, 0.96f)

        for (i in engine.terrain.gaps.indices) {
            val g = engine.terrain.gaps[i]
            if (!g.active) continue
            if (g.endX < cam.left - 1.5f || g.startX > cam.right + 1.5f) continue

            val leftLipY = engine.terrain.getSurfaceHeightAt(g.startX - 0.05f)
            val rightLipY = engine.terrain.getSurfaceHeightAt(g.endX + 0.05f)
            val cliffW = 0.28f

            // Subtle deep chasm abyss shadow gradient between cliffs
            val minLip = minOf(leftLipY, rightLipY)
            batch.addGradientQuad(
                g.startX, deepBottom, g.endX, minLip - 0.35f,
                0.02f, 0.02f, 0.05f, 0.78f,
                0.04f, 0.04f, 0.08f, 0.0f
            )

            // Left cliff drop-off face
            batch.addQuad(
                g.startX - cliffW, deepBottom, cliffW, (leftLipY - deepBottom).coerceAtLeast(0.5f),
                fill.r * 0.38f * light, fill.g * 0.38f * light, fill.b * 0.42f * light, 0.98f
            )
            batch.addQuad(
                g.startX - cliffW * 0.65f, leftLipY - 0.14f, cliffW * 0.75f, 0.16f,
                crest.r * light, crest.g * light, crest.b * light, 0.96f
            )

            // Right (far) cliff solid wall face
            batch.addQuad(
                g.endX, deepBottom, cliffW, (rightLipY - deepBottom).coerceAtLeast(0.5f),
                fill.r * 0.44f * light, fill.g * 0.42f * light, fill.b * 0.46f * light, 0.98f
            )
            batch.addQuad(
                g.endX - 0.04f, rightLipY - 0.14f, cliffW * 0.75f, 0.16f,
                crest.r * light, crest.g * light, crest.b * light, 0.96f
            )
        }
    }

    /**
     * Renders interactive mystical folklore firework gameplay rockets and unmistakable warning cues
     * in world space, rendered cleanly above fog/weather and 100% identical across all quality tiers.
     */
    fun renderGameplayRocketsAndWarnings(batch: DynamicBatch2D, engine: GameEngine) {
        val cam = engine.camera
        for (i in engine.rockets.gameplayRockets.indices) {
            val r = engine.rockets.gameplayRockets[i]
            when (r.phase) {
                GameplayRocketPhase.WARNING -> {
                    val urgency = if (r.totalWarningDuration > 0f) {
                        (1f - r.warningTimer / r.totalWarningDuration).coerceIn(0f, 1f)
                    } else {
                        1f
                    }
                    val pulse = 0.65f + 0.35f * sin(r.animClock * (14f + urgency * 12f))
                    val edgeX = cam.right - 0.72f
                    val wy = r.y.coerceIn(cam.bottom + 0.9f, cam.top - 0.9f)

                    // Faint crisp horizontal dashed trajectory telegraph line so jump/slide height is crystal clear
                    val dashCount = 7
                    val startX = edgeX - 0.6f
                    for (d in 0 until dashCount) {
                        val dx0 = startX - d * 1.15f
                        val dx1 = dx0 - 0.52f
                        if (dx0 < cam.left) break
                        val dashAlpha = (0.38f + urgency * 0.32f) * pulse * (1f - d * 0.11f).coerceAtLeast(0.18f)
                        batch.addLineSegment(dx0, wy, dx1, wy, 0.048f, 1.0f, 0.78f, 0.26f, dashAlpha)
                    }

                    // Right-edge glowing folklore lantern-alert diamond + exclamation bar
                    batch.addGlowDisc(edgeX, wy, 0.85f + pulse * 0.20f, 1.0f, 0.42f, 0.16f, 0.45f * pulse)
                    batch.addRotatedRect(edgeX, wy, 0.56f, 0.56f, 0.785f, 0.92f, 0.22f, 0.16f, 0.96f)
                    batch.addRotatedRect(edgeX, wy, 0.42f, 0.42f, 0.785f, 1.0f, 0.82f, 0.28f, 0.98f)
                    batch.addQuad(edgeX - 0.045f, wy - 0.04f, 0.09f, 0.20f, 0.20f, 0.06f, 0.04f, 0.98f)
                    batch.addCircle(edgeX, wy - 0.13f, 0.052f, 8, 0.20f, 0.06f, 0.04f, 0.98f)
                }

                GameplayRocketPhase.FLYING -> {
                    if (r.x < cam.left - 2f || r.x > cam.right + 2.5f) continue
                    val hl = r.halfLength
                    val rad = r.radius

                    // Vibrant flame exhaust & trailing golden folklore sparks (rocket flies right -> left)
                    val flamePulse = 0.85f + 0.25f * sin(r.animClock * 34f)
                    batch.addGlowDisc(r.x + hl * 0.85f, r.y, rad * 2.4f * flamePulse, 1.0f, 0.58f, 0.18f, 0.46f)
                    batch.addTriangle(
                        r.x + hl * 0.65f, r.y + rad * 0.52f, 1.0f, 0.56f, 0.16f, 0.95f,
                        r.x + hl * 0.65f, r.y - rad * 0.52f, 1.0f, 0.56f, 0.16f, 0.95f,
                        r.x + hl * 0.65f + 0.88f * flamePulse, r.y + sin(r.animClock * 26f) * 0.06f, 1.0f, 0.92f, 0.42f, 0.20f
                    )
                    // Festival tail ribbon streamers
                    val ribbonWave = sin(r.animClock * 18f) * 0.12f
                    batch.addLineSegment(r.x + hl * 0.7f, r.y + rad * 0.28f, r.x + hl + 0.72f, r.y + rad * 0.42f + ribbonWave, 0.055f, 1.0f, 0.82f, 0.24f, 0.85f)
                    batch.addLineSegment(r.x + hl * 0.7f, r.y - rad * 0.28f, r.x + hl + 0.68f, r.y - rad * 0.42f - ribbonWave, 0.055f, 0.96f, 0.26f, 0.24f, 0.85f)

                    // Hand-painted crimson & antique-gold folklore firework cylinder body
                    batch.addQuad(r.x - hl * 0.55f, r.y - rad * 0.58f, hl * 1.25f, rad * 1.16f, 0.84f, 0.18f, 0.16f, 1f)
                    // Decorative gold bands
                    batch.addQuad(r.x - hl * 0.22f, r.y - rad * 0.58f, 0.14f, rad * 1.16f, 0.98f, 0.78f, 0.26f, 1f)
                    batch.addQuad(r.x + hl * 0.34f, r.y - rad * 0.58f, 0.12f, rad * 1.16f, 0.98f, 0.78f, 0.26f, 1f)

                    // Stabilizer fins
                    batch.addTriangle(
                        r.x + hl * 0.35f, r.y + rad * 0.52f, 0.96f, 0.74f, 0.24f, 1f,
                        r.x + hl * 0.72f, r.y + rad * 0.52f, 0.76f, 0.18f, 0.14f, 1f,
                        r.x + hl * 0.78f, r.y + rad * 1.12f, 0.98f, 0.78f, 0.28f, 1f
                    )
                    batch.addTriangle(
                        r.x + hl * 0.35f, r.y - rad * 0.52f, 0.96f, 0.74f, 0.24f, 1f,
                        r.x + hl * 0.72f, r.y - rad * 0.52f, 0.76f, 0.18f, 0.14f, 1f,
                        r.x + hl * 0.78f, r.y - rad * 1.12f, 0.98f, 0.78f, 0.28f, 1f
                    )

                    // Tapered painted brass nosecone pointing left toward player
                    batch.addTriangle(
                        r.x - hl * 0.55f, r.y + rad * 0.62f, 0.98f, 0.80f, 0.30f, 1f,
                        r.x - hl * 0.55f, r.y - rad * 0.62f, 0.86f, 0.62f, 0.18f, 1f,
                        r.x - hl * 1.16f, r.y, 1.0f, 0.94f, 0.72f, 1f
                    )
                }

                GameplayRocketPhase.EXPLODED -> {
                    val progress = (1f - (r.explodeTimer / 0.42f)).coerceIn(0f, 1f)
                    val fade = 1f - progress
                    val burstR = 0.35f + progress * 1.35f
                    batch.addGlowDisc(r.x, r.y, burstR * 1.4f, 1.0f, 0.64f, 0.22f, fade * 0.55f)
                    for (k in 0 until 8) {
                        val ang = k * (PI.toFloat() / 4f)
                        batch.addLineSegment(
                            r.x + cos(ang) * burstR * 0.3f,
                            r.y + sin(ang) * burstR * 0.3f,
                            r.x + cos(ang) * burstR,
                            r.y + sin(ang) * burstR,
                            0.08f * fade, 1.0f, 0.86f, 0.38f, fade * 0.92f
                        )
                    }
                }

                GameplayRocketPhase.INACTIVE -> Unit
            }
        }
    }

    private fun fireworkPalette(hueIndex: Int): Triple<Float, Float, Float> = when (hueIndex % 4) {
        0 -> Triple(1.0f, 0.72f, 0.28f) // Festive saffron-gold
        1 -> Triple(0.98f, 0.38f, 0.32f) // Vermilion folklore crimson
        2 -> Triple(0.56f, 0.90f, 0.98f) // Mystic celestial cyan
        else -> Triple(0.92f, 0.64f, 0.98f) // Twilight festival orchid
    }
}
