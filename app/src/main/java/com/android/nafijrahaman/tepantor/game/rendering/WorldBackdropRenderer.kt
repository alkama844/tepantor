package com.android.nafijrahaman.tepantor.game.rendering

import com.android.nafijrahaman.tepantor.data.models.GraphicsQuality
import com.android.nafijrahaman.tepantor.data.models.RgbColor
import com.android.nafijrahaman.tepantor.data.models.WorldConfig
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.world.EnvironmentSystem
import com.android.nafijrahaman.tepantor.game.world.LivingScenerySystem
import com.android.nafijrahaman.tepantor.game.world.RocketSystem
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Multi-layer hand-painted environment backdrop renderer.
 * Layers (back to front):
 * 1. Dynamic 3-band Time-of-Day sky gradient + storm darkening & sheet lightning.
 * 2. Twinkling twilight/night stars + celestial Sun/Moon + warm horizon sunbeams.
 * 3. Hand-painted world vista panorama (GL_MIRRORED_REPEAT seamless parallax, dynamically
 *    color-graded to current time of day & weather so each world keeps its signature artwork).
 * 4. Dual-layer drifting cirrus & sunlit cumulus clouds + subtle alpine/twilight aurora.
 * 5. Biome-specific multi-layer parallax ridges & distant architecture silhouettes with sunlit rims.
 * 6. Soft valley haze separating backdrop depth from playable foreground terrain.
 */
class WorldBackdropRenderer(
    private val livingSceneryRenderer: LivingSceneryRenderer = LivingSceneryRenderer()
) {

    private val starX = FloatArray(52) { i -> ((i * 73 + 19) % 100) / 100f }
    private val starY = FloatArray(52) { i -> 0.56f + ((i * 41 + 7) % 42) / 100f }
    private val starPhase = FloatArray(52) { i -> i * 0.87f }

    private val cumulusX = floatArrayOf(0.10f, 0.62f, 1.18f, 1.72f, 2.28f, 2.84f, 3.38f)
    private val cumulusY = floatArrayOf(0.79f, 0.71f, 0.84f, 0.74f, 0.86f, 0.70f, 0.80f)
    private val cumulusScale = floatArrayOf(1.10f, 0.84f, 1.24f, 0.92f, 1.15f, 0.78f, 1.02f)
    private val cumulusSpeed = floatArrayOf(0.84f, 1.14f, 0.72f, 1.04f, 0.80f, 1.22f, 0.92f)

    private val cirrusX = floatArrayOf(0.28f, 1.05f, 1.88f, 2.66f, 3.44f)
    private val cirrusY = floatArrayOf(0.90f, 0.86f, 0.93f, 0.87f, 0.91f)
    private val cirrusWidth = floatArrayOf(0.32f, 0.26f, 0.38f, 0.28f, 0.34f)
    private val cirrusSpeed = floatArrayOf(0.42f, 0.54f, 0.36f, 0.48f, 0.44f)

    fun render(
        batch: DynamicBatch2D,
        textureManager: TextureManager,
        screenMvp: FloatArray,
        aspect: Float,
        cameraX: Float,
        cameraLeft: Float = cameraX - 10f,
        cameraRight: Float = cameraX + 10f,
        world: WorldConfig,
        env: EnvironmentSystem,
        scenery: LivingScenerySystem? = null,
        rockets: RocketSystem? = null,
        quality: GraphicsQuality,
        clock: Float,
        allowTextureUpload: Boolean = true,
        previousWorld: WorldConfig? = null,
        transitionBlend: Float = 1f
    ) {
        batch.begin()

        // 1. Dynamic 3-band atmospheric sky gradient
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

        // Restrained distant sheet lightning during peak storms
        if (env.lightningFlash > 0.01f) {
            batch.addGradientQuad(
                0f, 0.25f, aspect, 1f,
                0.86f, 0.92f, 1.0f, env.lightningFlash * 0.30f,
                0.92f, 0.96f, 1.0f, env.lightningFlash * 0.72f
            )
        }

        // 2. Soft twinkling stars at twilight/night
        if (env.starOpacity > 0.02f) {
            val starCount = if (quality == GraphicsQuality.LOW) 20 else starX.size
            for (i in 0 until starCount) {
                val twinkle = 0.56f + 0.44f * sin(clock * 1.6f + starPhase[i])
                val alpha = env.starOpacity * twinkle * 0.86f
                val sx = starX[i] * aspect
                val sy = starY[i]
                val radius = if ((i and 3) == 0) 0.0085f else 0.0062f
                batch.addGlowDisc(sx, sy, radius, 0.95f, 0.97f, 1.0f, alpha)
            }
        }

        // 3. Celestial body (Sun or Moon) + atmospheric bloom
        val celX = env.celestialXNormalized * aspect
        val celY = env.celestialYNormalized.coerceIn(0.46f, 0.88f)
        val sc = env.sunColor
        val cloudOcclusion = (1f - env.stormIntensity * 0.55f).coerceIn(0.35f, 1f)
        val coronaRadius = if (env.isMoonActive) 0.16f else 0.32f

        batch.addGlowDisc(celX, celY, coronaRadius * 1.45f, sc.r, sc.g, sc.b, 0.14f * cloudOcclusion)
        batch.addGlowDisc(celX, celY, coronaRadius, sc.r, sc.g, sc.b, 0.26f * cloudOcclusion)
        batch.addGlowDisc(celX, celY, coronaRadius * 0.48f, sc.r, sc.g, sc.b, 0.38f * cloudOcclusion)
        batch.addCircle(celX, celY, if (env.isMoonActive) 0.040f else 0.062f, 24, sc.r, sc.g, sc.b, 0.95f * cloudOcclusion)

        batch.flushSolid(screenMvp)
        batch.flushGlow(screenMvp, additive = true)

        // 4. Hand-painted world vista panorama seamlessly tiled with GL_MIRRORED_REPEAT
        //    Crossfades smoothly during mid-run random world transitions
        val blend = transitionBlend.coerceIn(0f, 1f)
        val smoothBlend = blend * blend * (3f - 2f * blend)
        val prevWorldSafe = if (previousWorld != null && previousWorld.id != world.id && smoothBlend < 0.995f) previousWorld else null
        val isBlendingWorlds = prevWorldSafe != null
        val vistaTex = if (allowTextureUpload) {
            textureManager.getVistaTexture(world.artworkResId, quality)
        } else {
            0
        }
        val prevVistaTex = if (allowTextureUpload && prevWorldSafe != null) {
            textureManager.getVistaTexture(prevWorldSafe.artworkResId, quality)
        } else {
            0
        }
        if (vistaTex != 0 || prevVistaTex != 0) {
            val light = env.ambientLightFactor
            val nightCool = env.starOpacity * 0.42f
            val stormDim = env.stormIntensity * 0.28f
            val tintR = ((0.64f + light * 0.38f) * (1f - nightCool * 0.55f) * (1f - stormDim)).coerceIn(0.28f, 1.0f)
            val tintG = ((0.64f + light * 0.38f) * (1f - nightCool * 0.34f) * (1f - stormDim)).coerceIn(0.32f, 1.0f)
            val tintB = ((0.66f + light * 0.36f) * (1f + nightCool * 0.12f) * (1f - stormDim * 0.7f)).coerceIn(0.38f, 1.0f)

            val vistaWidthUv = (aspect / (16f / 9f)) * 0.72f
            val uScroll = cameraX * 0.0055f

            if (prevVistaTex != 0) {
                val prevScale = 1f - smoothBlend
                batch.drawTexturedQuad(
                    mvpMatrix = screenMvp, textureId = prevVistaTex,
                    left = 0f, bottom = 0.04f, right = aspect, top = 0.68f,
                    uLeft = uScroll, uRight = uScroll + vistaWidthUv,
                    vBottom = 0.96f, vTop = 0.28f,
                    tintR = tintR, tintG = tintG, tintB = tintB,
                    bottomAlpha = 0.95f * prevScale, topAlpha = 0.84f * prevScale
                )
                batch.drawTexturedQuad(
                    mvpMatrix = screenMvp, textureId = prevVistaTex,
                    left = 0f, bottom = 0.68f, right = aspect, top = 0.88f,
                    uLeft = uScroll, uRight = uScroll + vistaWidthUv,
                    vBottom = 0.28f, vTop = 0.05f,
                    tintR = tintR, tintG = tintG, tintB = tintB,
                    bottomAlpha = 0.84f * prevScale, topAlpha = 0.0f
                )
            }
            if (vistaTex != 0) {
                val nextScale = if (isBlendingWorlds) smoothBlend else 1f
                batch.drawTexturedQuad(
                    mvpMatrix = screenMvp, textureId = vistaTex,
                    left = 0f, bottom = 0.04f, right = aspect, top = 0.68f,
                    uLeft = uScroll, uRight = uScroll + vistaWidthUv,
                    vBottom = 0.96f, vTop = 0.28f,
                    tintR = tintR, tintG = tintG, tintB = tintB,
                    bottomAlpha = 0.95f * nextScale, topAlpha = 0.84f * nextScale
                )
                batch.drawTexturedQuad(
                    mvpMatrix = screenMvp, textureId = vistaTex,
                    left = 0f, bottom = 0.68f, right = aspect, top = 0.88f,
                    uLeft = uScroll, uRight = uScroll + vistaWidthUv,
                    vBottom = 0.28f, vTop = 0.05f,
                    tintR = tintR, tintG = tintG, tintB = tintB,
                    bottomAlpha = 0.84f * nextScale, topAlpha = 0.0f
                )
            }
        }

        // 5. Atmospheric sunbeams, drifting clouds, and subtle night aurora over the painted vista
        if (quality.enableAtmosphericRays && !env.isMoonActive && env.stormIntensity < 0.45f) {
            val rayAlpha = (0.052f * cloudOcclusion * (1f - env.starOpacity)).coerceIn(0f, 0.060f)
            if (rayAlpha > 0.006f) {
                for (r in 0 until 3) {
                    val spread = (r - 1) * 0.26f
                    val bx = (celX + spread - 0.16f).coerceIn(-0.2f, aspect + 0.2f)
                    batch.addTriangle(
                        celX, celY, sc.r, sc.g, sc.b, rayAlpha * 1.15f,
                        bx - 0.14f, 0.14f, sc.r, sc.g, sc.b, 0f,
                        bx + 0.14f, 0.14f, sc.r, sc.g, sc.b, 0f
                    )
                }
            }
        }

        drawCirrusClouds(batch, aspect, cameraX, env, quality)
        drawCumulusClouds(batch, aspect, cameraX, env, quality)

        // Soft alpine / twilight aurora veil in Frozen Peaks & Forgotten Kingdom at night
        if (quality != GraphicsQuality.LOW &&
            (world.id == WorldId.NEON_FRONTIER || world.id == WorldId.BEYOND_HORIZON) &&
            env.starOpacity > 0.15f
        ) {
            val glow = world.palette.accentGlow
            val strips = 18
            val dx = aspect / strips
            val auroraAlpha = 0.13f * env.starOpacity
            for (i in 0 until strips) {
                val x0 = i * dx
                val x1 = x0 + dx
                val y0 = 0.72f + sin(i * 0.38f + clock * 0.42f) * 0.050f
                val y1 = 0.72f + sin((i + 1) * 0.38f + clock * 0.42f) * 0.050f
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

        // 6. Layered foreground parallax silhouettes with biome architecture & sunlit crest rims
        val pal = world.palette
        val prevPal = prevWorldSafe?.palette ?: pal
        val lightMix = env.ambientLightFactor
        val farColor = tintWithHorizon(prevPal.farMountain.lerp(pal.farMountain, smoothBlend), warmHorizon, 0.34f, lightMix)
        val midColor = tintWithHorizon(prevPal.midMountain.lerp(pal.midMountain, smoothBlend), warmHorizon, 0.18f, lightMix)
        val nearColor = tintWithHorizon(prevPal.nearRidge.lerp(pal.nearRidge, smoothBlend), warmHorizon, 0.06f, lightMix)
        val rimHighlight = sc.lerp(prevPal.terrainCrest.lerp(pal.terrainCrest, smoothBlend), 0.45f)
        val rimStrength = (0.16f + (1f - env.starOpacity) * 0.18f) * cloudOcclusion

        // When vista texture is loaded, keep parallax ridges focused on lower-mid depth so the painted sky & peaks shine
        val vistaLoaded = vistaTex != 0 || prevVistaTex != 0
        if (!vistaLoaded && quality == GraphicsQuality.HIGH) {
            val horizonCol = tintWithHorizon(pal.farMountain, warmHorizon, 0.60f, lightMix)
            drawParallaxLayer(batch, aspect, cameraX * 0.009f, 0.50f, 0.12f, horizonCol, rimHighlight, rimStrength * 0.50f, world.id, layerIdx = 1)
        }
        if (quality != GraphicsQuality.LOW) {
            drawParallaxLayer(
                batch, aspect, cameraX * 0.024f,
                baseY = if (vistaLoaded) 0.31f else 0.40f,
                amp = if (vistaLoaded) 0.085f else 0.115f,
                color = farColor, rimColor = rimHighlight, rimAlpha = rimStrength * 0.72f,
                worldId = world.id, layerIdx = 2
            )
        }
        if (quality.extraParallax || quality == GraphicsQuality.MEDIUM) {
            drawParallaxLayer(
                batch, aspect, cameraX * 0.052f,
                baseY = if (vistaLoaded) 0.24f else 0.30f,
                amp = if (vistaLoaded) 0.072f else 0.092f,
                color = midColor, rimColor = rimHighlight, rimAlpha = rimStrength * 0.88f,
                worldId = world.id, layerIdx = 3
            )
        }
        drawParallaxLayer(
            batch, aspect, cameraX * 0.092f,
            baseY = 0.17f,
            amp = 0.068f,
            color = nearColor, rimColor = rimHighlight, rimAlpha = rimStrength * 0.72f,
            worldId = world.id, layerIdx = 4
        )

        // 6b. Living distant settlements (houses, cabins, barns, watchtowers, villages, wind-driven windmills)
        //     with nighttime warm windows, storm lightning highlights, and rare background folklore rockets
        if (scenery != null && rockets != null) {
            livingSceneryRenderer.renderDistantSettlementsAndBgRockets(
                batch = batch,
                aspect = aspect,
                cameraLeft = cameraLeft,
                cameraRight = cameraRight,
                world = world,
                env = env,
                scenery = scenery,
                rockets = rockets,
                quality = quality,
                clock = clock
            )
        }

        // Soft valley atmospheric haze separating background layers from foreground gameplay terrain
        val hazeAlpha = (0.14f + env.fogDensity * 0.42f).coerceIn(0.10f, 0.52f)
        batch.addGradientQuad(
            0f, 0.0f, aspect, 0.44f,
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
        val alpha = (0.07f + env.cloudCoverage * 0.13f) * (1f - env.stormIntensity * 0.5f)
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
            else -> cumulusX.size
        }
        val wrapWidth = aspect + 1.35f
        val stormDark = env.stormIntensity
        val topLit = env.sunColor.lerp(RgbColor(0.99f, 0.97f, 0.95f), 0.52f)
        val baseShadow = env.skyMid.lerp(RgbColor(0.42f, 0.44f, 0.54f), 0.42f)
        val stormColor = RgbColor(0.22f, 0.25f, 0.34f)
        val highlightCol = topLit.lerp(stormColor, stormDark * 0.76f)
        val undersideCol = baseShadow.lerp(stormColor, stormDark * 0.85f)
        val baseAlpha = (0.14f + env.cloudCoverage * 0.28f).coerceIn(0.12f, 0.46f)

        for (i in 0 until count) {
            val scroll = env.cloudScrollOffset * cumulusSpeed[i] + cameraX * 0.0048f * cumulusSpeed[i]
            var cx = (cumulusX[i] - scroll) % wrapWidth
            if (cx < -0.5f) cx += wrapWidth
            val cy = cumulusY[i] - stormDark * 0.045f
            val s = cumulusScale[i] * (0.90f + env.cloudCoverage * 0.28f)
            val aMain = baseAlpha * (0.86f + (i and 1) * 0.14f)

            batch.addEllipse(cx, cy - 0.010f * s, 0.165f * s, 0.024f * s, 12, undersideCol.r, undersideCol.g, undersideCol.b, aMain * 0.80f)
            batch.addEllipse(cx - 0.02f * s, cy + 0.010f * s, 0.115f * s, 0.034f * s, 12, highlightCol.r, highlightCol.g, highlightCol.b, aMain)
            batch.addEllipse(cx - 0.092f * s, cy - 0.002f * s, 0.088f * s, 0.025f * s, 10, highlightCol.r, highlightCol.g, highlightCol.b, aMain * 0.88f)
            batch.addEllipse(cx + 0.084f * s, cy + 0.002f * s, 0.096f * s, 0.028f * s, 10, highlightCol.r, highlightCol.g, highlightCol.b, aMain * 0.86f)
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
        val segments = 38
        val stepX = aspect / segments
        val rimThickness = if (worldId == WorldId.NEON_FRONTIER) 0.014f else 0.0075f
        for (i in 0 until segments) {
            val sx0 = i * stepX
            val sx1 = sx0 + stepX
            val wx0 = sx0 + scroll
            val wx1 = sx1 + scroll
            val h0 = sampleSilhouette(worldId, wx0, baseY, amp, layerIdx)
            val h1 = sampleSilhouette(worldId, wx1, baseY, amp, layerIdx)

            batch.addTriangle(
                sx0, 0f, color.r, color.g, color.b, 0.96f,
                sx1, 0f, color.r, color.g, color.b, 0.96f,
                sx1, h1, color.r, color.g, color.b, 0.96f
            )
            batch.addTriangle(
                sx0, 0f, color.r, color.g, color.b, 0.96f,
                sx1, h1, color.r, color.g, color.b, 0.96f,
                sx0, h0, color.r, color.g, color.b, 0.96f
            )

            // Sunlit ridge crest or snow-capped alpine crest highlight
            if (rimAlpha > 0.02f) {
                val effectiveRimAlpha = if (worldId == WorldId.NEON_FRONTIER) (rimAlpha * 1.45f).coerceAtMost(0.75f) else rimAlpha
                batch.addTriangle(
                    sx0, h0 - rimThickness, color.r, color.g, color.b, 0f,
                    sx1, h1 - rimThickness, color.r, color.g, color.b, 0f,
                    sx1, h1, rimColor.r, rimColor.g, rimColor.b, effectiveRimAlpha
                )
                batch.addTriangle(
                    sx0, h0 - rimThickness, color.r, color.g, color.b, 0f,
                    sx1, h1, rimColor.r, rimColor.g, rimColor.b, effectiveRimAlpha,
                    sx0, h0, rimColor.r, rimColor.g, rimColor.b, effectiveRimAlpha
                )
            }
        }

        // Biome-authentic midground silhouettes on layer 3
        if (layerIdx == 3) {
            when (worldId) {
                WorldId.GOLDEN_DUNES -> {
                    // Distant weathered sandstone ruins & desert arches
                    val spacing = 1.48f
                    val first = floor(scroll / spacing).toInt()
                    for (k in first..(first + 3)) {
                        val rx = k * spacing - scroll + 0.32f
                        if (rx < -0.25f || rx > aspect + 0.25f) continue
                        val ry = sampleSilhouette(worldId, k * spacing + 0.32f, baseY, amp, layerIdx) - 0.015f
                        val rw = 0.095f + (k and 1) * 0.032f
                        val rh = 0.058f + ((k * 3) and 1) * 0.024f
                        batch.addQuad(rx - rw * 0.5f, ry, rw * 0.28f, rh, color.r * 0.95f, color.g * 0.92f, color.b * 0.90f, 0.95f)
                        batch.addQuad(rx + rw * 0.22f, ry, rw * 0.28f, rh * 0.92f, color.r * 0.90f, color.g * 0.88f, color.b * 0.86f, 0.95f)
                        batch.addQuad(rx - rw * 0.56f, ry + rh * 0.82f, rw * 1.12f, rh * 0.20f, color.r * 1.05f, color.g * 0.98f, color.b * 0.92f, 0.95f)
                    }
                }
                WorldId.ENCHANTED_WILDS -> {
                    // Layered pine & broadleaf canopy clusters along Emerald Forest hills
                    val spacing = 0.34f
                    val first = floor(scroll / spacing).toInt()
                    for (k in first..(first + 8)) {
                        if (((k * 13 + 7) and 3) == 0) continue
                        val tx = k * spacing - scroll
                        if (tx < -0.2f || tx > aspect + 0.2f) continue
                        val ty = sampleSilhouette(worldId, k * spacing, baseY, amp, layerIdx) - 0.012f
                        val th = 0.085f + ((k * 7) and 3) * 0.022f
                        val tw = 0.036f + ((k * 3) and 1) * 0.014f
                        // Layered pine spire silhouette
                        batch.addTriangle(
                            tx - tw, ty, color.r * 0.88f, color.g * 0.96f, color.b * 0.86f, 0.95f,
                            tx + tw, ty, color.r * 0.88f, color.g * 0.96f, color.b * 0.86f, 0.95f,
                            tx, ty + th, color.r * 1.05f, color.g * 1.14f, color.b * 0.95f, 0.95f
                        )
                        batch.addTriangle(
                            tx - tw * 0.72f, ty + th * 0.42f, color.r * 0.92f, color.g * 1.02f, color.b * 0.90f, 0.95f,
                            tx + tw * 0.72f, ty + th * 0.42f, color.r * 0.92f, color.g * 1.02f, color.b * 0.90f, 0.95f,
                            tx, ty + th * 1.18f, rimColor.r * 0.78f, rimColor.g * 0.88f, rimColor.b * 0.72f, 0.92f
                        )
                    }
                }
                WorldId.NEON_FRONTIER -> {
                    // Distant frost-dusted alpine conifers & glacial rock spires
                    val spacing = 0.48f
                    val first = floor(scroll / spacing).toInt()
                    for (k in first..(first + 6)) {
                        val px = k * spacing - scroll + 0.14f
                        if (px < -0.2f || px > aspect + 0.2f) continue
                        val py = sampleSilhouette(worldId, k * spacing + 0.14f, baseY, amp, layerIdx) - 0.015f
                        val ph = 0.075f + ((k * 5) and 3) * 0.018f
                        val pw = 0.032f + (k and 1) * 0.010f
                        batch.addTriangle(
                            px - pw, py, color.r * 0.9f, color.g * 0.94f, color.b * 1.02f, 0.94f,
                            px + pw, py, color.r * 0.9f, color.g * 0.94f, color.b * 1.02f, 0.94f,
                            px, py + ph, 0.86f, 0.92f, 0.98f, 0.92f
                        )
                    }
                }
                WorldId.BEYOND_HORIZON -> {
                    // Monumental weathered stone aqueducts & ruined kingdom arches
                    val spacing = 1.24f
                    val first = floor(scroll / spacing).toInt()
                    for (k in first..(first + 3)) {
                        val ax = k * spacing - scroll + 0.30f
                        if (ax < -0.35f || ax > aspect + 0.35f) continue
                        val ay = sampleSilhouette(worldId, k * spacing + 0.30f, baseY, amp, layerIdx) - 0.020f
                        val span = 0.22f
                        val h = 0.11f + (k and 1) * 0.035f
                        // 3 pillars + weathered lintel bridge
                        batch.addQuad(ax - span * 0.5f, ay, 0.032f, h, color.r * 0.96f, color.g * 0.90f, color.b * 0.84f, 0.95f)
                        batch.addQuad(ax - 0.016f, ay, 0.032f, h * 0.96f, color.r * 0.92f, color.g * 0.86f, color.b * 0.80f, 0.95f)
                        batch.addQuad(ax + span * 0.5f - 0.032f, ay, 0.032f, h * 0.88f, color.r * 0.88f, color.g * 0.82f, color.b * 0.78f, 0.95f)
                        batch.addQuad(ax - span * 0.54f, ay + h * 0.84f, span * 1.08f, 0.022f, rimColor.r * 0.72f, rimColor.g * 0.62f, rimColor.b * 0.50f, 0.94f)
                    }
                }
            }
        }
    }

    private fun sampleSilhouette(worldId: WorldId, wx: Float, baseY: Float, amp: Float, layerIdx: Int): Float {
        val phase = layerIdx * 1.75f
        return when (worldId) {
            WorldId.GOLDEN_DUNES -> {
                // Smooth wind-swept desert dunes
                val ridge = sin(wx * 1.75f + phase) * 0.54f +
                    sin(wx * 3.45f + phase * 1.55f) * 0.24f +
                    cos(wx * 0.90f + phase) * 0.34f
                baseY + ridge * amp
            }
            WorldId.ENCHANTED_WILDS -> {
                // Organic rolling wooded valleys & lush forested ridges
                val ridge = sin(wx * 2.15f + phase) * 0.46f +
                    sin(wx * 6.2f + phase) * 0.18f +
                    cos(wx * 1.15f) * 0.32f
                baseY + ridge * amp
            }
            WorldId.NEON_FRONTIER -> {
                // Crisp angular snow-covered alpine mountain peaks
                val tri1 = 1f - abs(((wx * 0.95f + phase) % 2f) - 1f) * 2f
                val tri2 = 1f - abs(((wx * 2.10f + phase * 1.3f) % 2f) - 1f) * 2f
                val ridge = tri1 * 0.58f + tri2 * 0.30f + sin(wx * 0.85f) * 0.22f
                baseY + ridge * amp
            }
            WorldId.BEYOND_HORIZON -> {
                // Dramatic stepped mesas & ancient valley silhouettes
                val ridge = sin(wx * 1.95f + phase) * 0.50f +
                    cos(wx * 4.2f + phase) * 0.26f +
                    sin(wx * 0.82f) * 0.34f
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
