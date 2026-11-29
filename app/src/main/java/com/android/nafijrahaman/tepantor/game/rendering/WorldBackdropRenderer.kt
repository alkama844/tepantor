package com.android.nafijrahaman.tepantor.game.rendering

import com.android.nafijrahaman.tepantor.data.models.GraphicsQuality
import com.android.nafijrahaman.tepantor.data.models.RgbColor
import com.android.nafijrahaman.tepantor.data.models.WorldConfig
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.world.EnvironmentSystem
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Renders atmospheric 3-band sky gradients, warm horizon glow & subtle sunbeams,
 * dual-layer drifting clouds (high translucent cirrus + sculpted sunlit cumulus),
 * gentle twinkling stars, and up to 5 parallax mountain/dune silhouettes with sunlit crest rims.
 */
class WorldBackdropRenderer {

    private val starX = FloatArray(52) { i -> ((i * 73 + 19) % 100) / 100f }
    private val starY = FloatArray(52) { i -> 0.44f + ((i * 41 + 7) % 53) / 100f }
    private val starPhase = FloatArray(52) { i -> i * 0.87f }

    // Pre-allocated lower cumulus cloud layer (non-repeating spacing & proportions)
    private val cumulusX = floatArrayOf(0.10f, 0.62f, 1.18f, 1.72f, 2.28f, 2.84f, 3.38f)
    private val cumulusY = floatArrayOf(0.74f, 0.64f, 0.79f, 0.68f, 0.82f, 0.63f, 0.75f)
    private val cumulusScale = floatArrayOf(1.12f, 0.86f, 1.28f, 0.94f, 1.18f, 0.78f, 1.04f)
    private val cumulusSpeed = floatArrayOf(0.84f, 1.14f, 0.72f, 1.04f, 0.80f, 1.22f, 0.92f)

    // Pre-allocated high wispy cirrus cloud layer
    private val cirrusX = floatArrayOf(0.28f, 1.05f, 1.88f, 2.66f, 3.44f)
    private val cirrusY = floatArrayOf(0.88f, 0.83f, 0.91f, 0.85f, 0.89f)
    private val cirrusWidth = floatArrayOf(0.32f, 0.26f, 0.38f, 0.28f, 0.34f)
    private val cirrusSpeed = floatArrayOf(0.42f, 0.54f, 0.36f, 0.48f, 0.44f)

    fun render(
        batch: DynamicBatch2D,
        screenMvp: FloatArray,
        aspect: Float,
        cameraX: Float,
        world: WorldConfig,
        env: EnvironmentSystem,
        quality: GraphicsQuality,
        clock: Float
    ) {
        batch.begin()

        // 1. Rich 3-band atmospheric sky gradient (Zenith -> Upper -> Lower -> Horizon)
        val top = env.skyTop
        val mid = env.skyMid
        val hor = env.skyHorizon
        val upperMid = top.lerp(mid, 0.52f)
        val warmHorizon = hor.lerp(env.sunColor, (0.14f * (1f - env.starOpacity)).coerceIn(0f, 0.16f))

        batch.addGradientQuad(
            0f, 0.68f, aspect, 1f,
            upperMid.r, upperMid.g, upperMid.b, 1f,
            top.r, top.g, top.b, 1f
        )
        batch.addGradientQuad(
            0f, 0.36f, aspect, 0.68f,
            mid.r, mid.g, mid.b, 1f,
            upperMid.r, upperMid.g, upperMid.b, 1f
        )
        batch.addGradientQuad(
            0f, 0f, aspect, 0.36f,
            warmHorizon.r, warmHorizon.g, warmHorizon.b, 1f,
            mid.r, mid.g, mid.b, 1f
        )

        // Subtle distant sheet lightning during peak storms
        if (env.lightningFlash > 0.01f) {
            batch.addGradientQuad(
                0f, 0.25f, aspect, 1f,
                0.86f, 0.92f, 1.0f, env.lightningFlash * 0.32f,
                0.92f, 0.96f, 1.0f, env.lightningFlash * 0.78f
            )
        }

        // 2. Soft twinkling stars at twilight/night
        if (env.starOpacity > 0.02f) {
            val starCount = if (quality == GraphicsQuality.LOW) 20 else starX.size
            for (i in 0 until starCount) {
                val twinkle = 0.56f + 0.44f * sin(clock * 1.6f + starPhase[i])
                val alpha = env.starOpacity * twinkle * 0.84f
                val sx = starX[i] * aspect
                val sy = starY[i]
                val radius = if ((i and 3) == 0) 0.0085f else 0.0062f
                batch.addGlowDisc(sx, sy, radius, 0.95f, 0.97f, 1.0f, alpha)
            }
        }

        // 3. Celestial body (Sun or Moon) + atmospheric bloom + warm horizon sunbeams
        val celX = env.celestialXNormalized * aspect
        val celY = env.celestialYNormalized
        val sc = env.sunColor
        val cloudOcclusion = (1f - env.stormIntensity * 0.55f).coerceIn(0.35f, 1f)
        val coronaRadius = if (env.isMoonActive) 0.16f else 0.32f

        // Broad atmospheric horizon bloom behind the celestial body
        batch.addGlowDisc(celX, celY.coerceAtLeast(0.32f), coronaRadius * 1.45f, sc.r, sc.g, sc.b, 0.14f * cloudOcclusion)
        batch.addGlowDisc(celX, celY, coronaRadius, sc.r, sc.g, sc.b, 0.26f * cloudOcclusion)
        batch.addGlowDisc(celX, celY, coronaRadius * 0.48f, sc.r, sc.g, sc.b, 0.38f * cloudOcclusion)
        batch.addCircle(celX, celY, if (env.isMoonActive) 0.040f else 0.066f, 24, sc.r, sc.g, sc.b, 0.95f * cloudOcclusion)

        // Subtle angled atmospheric sunbeams during daytime / golden hour
        if (quality != GraphicsQuality.LOW && !env.isMoonActive && env.stormIntensity < 0.45f) {
            val rayAlpha = (0.048f * cloudOcclusion * (1f - env.starOpacity)).coerceIn(0f, 0.055f)
            if (rayAlpha > 0.006f) {
                for (r in 0 until 3) {
                    val spread = (r - 1) * 0.24f
                    val bx = (celX + spread - 0.18f).coerceIn(-0.2f, aspect + 0.2f)
                    batch.addTriangle(
                        celX, celY, sc.r, sc.g, sc.b, rayAlpha * 1.1f,
                        bx - 0.12f, 0.18f, sc.r, sc.g, sc.b, 0f,
                        bx + 0.12f, 0.18f, sc.r, sc.g, sc.b, 0f
                    )
                }
            }
        }

        batch.flushSolid(screenMvp)
        batch.flushGlow(screenMvp, additive = true)

        // 4. Dual-layer drifting clouds (wispy high cirrus + sculpted sunlit cumulus)
        drawCirrusClouds(batch, aspect, cameraX, env, quality)
        drawCumulusClouds(batch, aspect, cameraX, env, quality)

        // 5. Soft aurora veil in mystical worlds at night/twilight
        if (quality != GraphicsQuality.LOW &&
            (world.id == WorldId.ENCHANTED_WILDS || world.id == WorldId.BEYOND_HORIZON) &&
            env.starOpacity > 0.12f
        ) {
            val glow = world.palette.accentGlow
            val strips = 18
            val dx = aspect / strips
            val auroraAlpha = 0.12f * env.starOpacity
            for (i in 0 until strips) {
                val x0 = i * dx
                val x1 = x0 + dx
                val y0 = 0.69f + sin(i * 0.38f + clock * 0.42f) * 0.055f
                val y1 = 0.69f + sin((i + 1) * 0.38f + clock * 0.42f) * 0.055f
                batch.addTriangle(
                    x0, y0, glow.r, glow.g, glow.b, auroraAlpha,
                    x1, y1, glow.r, glow.g, glow.b, auroraAlpha,
                    x1, y1 + 0.15f, glow.r, glow.g, glow.b, 0.0f
                )
                batch.addTriangle(
                    x0, y0, glow.r, glow.g, glow.b, auroraAlpha,
                    x1, y1 + 0.15f, glow.r, glow.g, glow.b, 0.0f,
                    x0, y0 + 0.15f, glow.r, glow.g, glow.b, 0.0f
                )
            }
        }

        batch.flushSolid(screenMvp)

        // 6. Five layered parallax mountain & dune silhouettes with sunlit crest rims
        val pal = world.palette
        val lightMix = env.ambientLightFactor
        val horizonCol = tintWithHorizon(pal.farMountain, warmHorizon, 0.64f, lightMix)
        val distantColor = tintWithHorizon(pal.farMountain, warmHorizon, 0.46f, lightMix)
        val farColor = tintWithHorizon(pal.farMountain, warmHorizon, 0.28f, lightMix)
        val midColor = tintWithHorizon(pal.midMountain, warmHorizon, 0.14f, lightMix)
        val nearColor = tintWithHorizon(pal.nearRidge, warmHorizon, 0.05f, lightMix)
        val rimHighlight = sc.lerp(pal.terrainCrest, 0.45f)
        val rimStrength = (0.14f + (1f - env.starOpacity) * 0.16f) * cloudOcclusion

        if (quality == GraphicsQuality.HIGH) {
            drawParallaxLayer(batch, aspect, cameraX * 0.006f, 0.56f, 0.13f, horizonCol, rimHighlight, rimStrength * 0.45f, world.id, layerIdx = 0)
        }
        drawParallaxLayer(batch, aspect, cameraX * 0.013f, 0.49f, 0.135f, distantColor, rimHighlight, rimStrength * 0.65f, world.id, layerIdx = 1)
        if (quality != GraphicsQuality.LOW) {
            drawParallaxLayer(batch, aspect, cameraX * 0.028f, 0.40f, 0.115f, farColor, rimHighlight, rimStrength * 0.80f, world.id, layerIdx = 2)
        }
        if (quality.extraParallax || quality == GraphicsQuality.MEDIUM) {
            drawParallaxLayer(batch, aspect, cameraX * 0.056f, 0.31f, 0.095f, midColor, rimHighlight, rimStrength * 0.90f, world.id, layerIdx = 3)
        }
        drawParallaxLayer(batch, aspect, cameraX * 0.098f, 0.22f, 0.082f, nearColor, rimHighlight, rimStrength * 0.70f, world.id, layerIdx = 4)

        // Layered atmospheric mist separating distant silhouettes from playable foreground
        val hazeAlpha = (0.16f + env.fogDensity * 0.44f).coerceIn(0.12f, 0.56f)
        batch.addGradientQuad(
            0f, 0.0f, aspect, 0.52f,
            warmHorizon.r, warmHorizon.g, warmHorizon.b, hazeAlpha,
            warmHorizon.r, warmHorizon.g, warmHorizon.b, 0.0f
        )

        batch.flushSolid(screenMvp)
        batch.flushGlow(screenMvp, additive = true)
    }

    private fun drawCirrusClouds(
        batch: DynamicBatch2D,
        aspect: Float,
        cameraX: Float,
        env: EnvironmentSystem,
        quality: GraphicsQuality
    ) {
        if (quality == GraphicsQuality.LOW) return
        val count = if (quality == GraphicsQuality.HIGH) cirrusX.size else 3
        val wrapWidth = aspect + 1.4f
        val tint = env.sunColor.lerp(RgbColor(0.96f, 0.96f, 0.98f), 0.50f)
        val alpha = (0.08f + env.cloudCoverage * 0.14f) * (1f - env.stormIntensity * 0.5f)
        if (alpha <= 0.01f) return

        for (i in 0 until count) {
            val scroll = env.cloudScrollOffset * cirrusSpeed[i] + cameraX * 0.0024f * cirrusSpeed[i]
            var cx = (cirrusX[i] - scroll) % wrapWidth
            if (cx < -0.6f) cx += wrapWidth
            val cy = cirrusY[i]
            val w = cirrusWidth[i]
            batch.addEllipse(cx, cy, w * 0.55f, 0.014f, 10, tint.r, tint.g, tint.b, alpha)
            batch.addEllipse(cx + w * 0.24f, cy + 0.008f, w * 0.36f, 0.010f, 8, tint.r, tint.g, tint.b, alpha * 0.75f)
        }
    }

    private fun drawCumulusClouds(
        batch: DynamicBatch2D,
        aspect: Float,
        cameraX: Float,
        env: EnvironmentSystem,
        quality: GraphicsQuality
    ) {
        val count = when (quality) {
            GraphicsQuality.LOW -> 3
            GraphicsQuality.MEDIUM -> 5
            GraphicsQuality.HIGH -> cumulusX.size
        }
        val wrapWidth = aspect + 1.35f
        val stormDark = env.stormIntensity
        val topLit = env.sunColor.lerp(RgbColor(0.99f, 0.97f, 0.95f), 0.52f)
        val baseShadow = env.skyMid.lerp(RgbColor(0.42f, 0.44f, 0.54f), 0.42f)
        val stormColor = RgbColor(0.22f, 0.25f, 0.34f)
        val highlightCol = topLit.lerp(stormColor, stormDark * 0.76f)
        val undersideCol = baseShadow.lerp(stormColor, stormDark * 0.85f)
        val baseAlpha = (0.16f + env.cloudCoverage * 0.30f).coerceIn(0.14f, 0.48f)

        for (i in 0 until count) {
            val scroll = env.cloudScrollOffset * cumulusSpeed[i] + cameraX * 0.0048f * cumulusSpeed[i]
            var cx = (cumulusX[i] - scroll) % wrapWidth
            if (cx < -0.5f) cx += wrapWidth
            val cy = cumulusY[i] - stormDark * 0.045f
            val s = cumulusScale[i] * (0.90f + env.cloudCoverage * 0.30f)
            val aMain = baseAlpha * (0.86f + (i and 1) * 0.14f)

            // Shaded cloud belly (softer flat underside)
            batch.addEllipse(cx, cy - 0.010f * s, 0.165f * s, 0.025f * s, 12, undersideCol.r, undersideCol.g, undersideCol.b, aMain * 0.82f)
            // Sunlit upper puffs (asymmetric organic silhouette)
            batch.addEllipse(cx - 0.02f * s, cy + 0.010f * s, 0.115f * s, 0.036f * s, 12, highlightCol.r, highlightCol.g, highlightCol.b, aMain)
            batch.addEllipse(cx - 0.092f * s, cy - 0.002f * s, 0.088f * s, 0.026f * s, 10, highlightCol.r, highlightCol.g, highlightCol.b, aMain * 0.90f)
            batch.addEllipse(cx + 0.084f * s, cy + 0.002f * s, 0.096f * s, 0.029f * s, 10, highlightCol.r, highlightCol.g, highlightCol.b, aMain * 0.88f)
        }
    }

    private fun drawParallaxLayer(
        batch: DynamicBatch2D,
        aspect: Float,
        scroll: Float,
        baseY: Float,
        amp: Float,
        color: RgbColor,
        rimColor: RgbColor,
        rimAlpha: Float,
        worldId: WorldId,
        layerIdx: Int
    ) {
        val segments = 36
        val stepX = aspect / segments
        val rimThickness = 0.0065f
        for (i in 0 until segments) {
            val sx0 = i * stepX
            val sx1 = sx0 + stepX
            val wx0 = sx0 + scroll
            val wx1 = sx1 + scroll
            val h0 = sampleSilhouette(worldId, wx0, baseY, amp, layerIdx)
            val h1 = sampleSilhouette(worldId, wx1, baseY, amp, layerIdx)

            batch.addTriangle(
                sx0, 0f, color.r, color.g, color.b, 1f,
                sx1, 0f, color.r, color.g, color.b, 1f,
                sx1, h1, color.r, color.g, color.b, 1f
            )
            batch.addTriangle(
                sx0, 0f, color.r, color.g, color.b, 1f,
                sx1, h1, color.r, color.g, color.b, 1f,
                sx0, h0, color.r, color.g, color.b, 1f
            )

            // Soft sunlit ridge crest highlight for atmospheric separation between layers
            if (rimAlpha > 0.02f) {
                batch.addTriangle(
                    sx0, h0 - rimThickness, color.r, color.g, color.b, 0f,
                    sx1, h1 - rimThickness, color.r, color.g, color.b, 0f,
                    sx1, h1, rimColor.r, rimColor.g, rimColor.b, rimAlpha
                )
                batch.addTriangle(
                    sx0, h0 - rimThickness, color.r, color.g, color.b, 0f,
                    sx1, h1, rimColor.r, rimColor.g, rimColor.b, rimAlpha,
                    sx0, h0, rimColor.r, rimColor.g, rimColor.b, rimAlpha
                )
            }
        }

        // Restrained world-specific distant landmarks on mid-far layer
        if (layerIdx == 3) {
            when (worldId) {
                WorldId.GOLDEN_DUNES -> {
                    val spacing = 1.48f
                    val first = floor(scroll / spacing).toInt()
                    for (k in first..(first + 3)) {
                        val rx = k * spacing - scroll + 0.32f
                        if (rx < -0.25f || rx > aspect + 0.25f) continue
                        val ry = sampleSilhouette(worldId, k * spacing + 0.32f, baseY, amp, layerIdx) - 0.015f
                        val rw = 0.095f + (k and 1) * 0.032f
                        val rh = 0.056f + ((k * 3) and 1) * 0.024f
                        batch.addQuad(rx - rw * 0.5f, ry, rw, rh, color.r * 0.94f, color.g * 0.92f, color.b * 0.95f, 0.96f)
                        batch.addTriangle(
                            rx - rw * 0.55f, ry + rh, color.r * 0.94f, color.g * 0.92f, color.b * 0.95f, 0.96f,
                            rx + rw * 0.55f, ry + rh, color.r * 0.94f, color.g * 0.92f, color.b * 0.95f, 0.96f,
                            rx, ry + rh + 0.032f, color.r * 0.98f, color.g * 0.95f, color.b * 0.96f, 0.96f
                        )
                    }
                }
                WorldId.ENCHANTED_WILDS, WorldId.BEYOND_HORIZON -> {
                    val islandSpacing = 1.38f
                    val first = floor(scroll / islandSpacing).toInt()
                    for (k in first..(first + 3)) {
                        val ix = k * islandSpacing - scroll + 0.4f
                        if (ix < -0.3f || ix > aspect + 0.3f) continue
                        val iy = 0.58f + sin(k * 2.3f) * 0.06f
                        val iw = 0.14f + (k and 1) * 0.04f
                        batch.addTriangle(
                            ix - iw, iy, color.r, color.g, color.b, 0.88f,
                            ix + iw, iy, color.r, color.g, color.b, 0.88f,
                            ix, iy - 0.095f, color.r, color.g, color.b, 0.82f
                        )
                        batch.addGlowDisc(ix, iy - 0.095f, 0.038f, 0.38f, 0.96f, 0.86f, 0.26f)
                    }
                }
                WorldId.NEON_FRONTIER -> {
                    val spacing = 0.62f
                    val first = floor(scroll / spacing).toInt()
                    for (k in first..(first + 5)) {
                        val bx = k * spacing - scroll
                        if (bx < -0.2f || bx > aspect + 0.2f) continue
                        val bh = 0.14f + ((k * 17) and 7) * 0.028f
                        val bw = 0.058f + ((k * 7) and 3) * 0.014f
                        batch.addQuad(bx, baseY - 0.07f, bw, bh, color.r * 0.88f, color.g * 0.90f, color.b * 1.04f, 0.94f)
                        batch.addQuad(bx + bw * 0.22f, baseY + bh - 0.10f, bw * 0.56f, 0.005f, 0.30f, 0.90f, 0.98f, 0.56f)
                    }
                }
            }
        }
    }

    private fun sampleSilhouette(worldId: WorldId, wx: Float, baseY: Float, amp: Float, layerIdx: Int): Float {
        val phase = layerIdx * 1.75f
        return when (worldId) {
            WorldId.GOLDEN_DUNES -> {
                val ridge = sin(wx * 1.85f + phase) * 0.54f +
                    sin(wx * 3.65f + phase * 1.55f) * 0.26f +
                    cos(wx * 0.92f + phase) * 0.34f
                baseY + ridge * amp
            }
            WorldId.ENCHANTED_WILDS -> {
                val ridge = sin(wx * 2.35f + phase) * 0.44f +
                    sin(wx * 7.4f + phase) * 0.20f +
                    cos(wx * 1.18f) * 0.30f
                baseY + ridge * amp
            }
            WorldId.NEON_FRONTIER -> {
                val macro = sin(wx * 1.6f + phase) * 0.44f
                val step = ((sin(wx * 6.8f + phase) * 2.0f).toInt() / 3.0f) * 0.24f
                baseY + (macro + step) * amp
            }
            WorldId.BEYOND_HORIZON -> {
                val ridge = sin(wx * 2.1f + phase) * 0.52f +
                    cos(wx * 4.6f + phase) * 0.28f +
                    sin(wx * 0.85f) * 0.32f
                baseY + ridge * amp
            }
        }
    }

    private fun tintWithHorizon(base: RgbColor, horizon: RgbColor, horizonWeight: Float, lightFactor: Float): RgbColor {
        val mixed = base.lerp(horizon, horizonWeight)
        val scale = (0.50f + lightFactor * 0.52f).coerceIn(0.46f, 1.02f)
        return RgbColor(
            r = (mixed.r * scale).coerceIn(0f, 1f),
            g = (mixed.g * scale).coerceIn(0f, 1f),
            b = (mixed.b * scale).coerceIn(0f, 1f)
        )
    }
}
