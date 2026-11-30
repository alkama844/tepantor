package com.android.nafijrahaman.tepantor.game.world

import com.android.nafijrahaman.tepantor.data.models.RgbColor
import com.android.nafijrahaman.tepantor.data.models.TimeOfDayPhase
import com.android.nafijrahaman.tepantor.data.models.WeatherType
import com.android.nafijrahaman.tepantor.data.models.WorldConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Independent in-game atmospheric time-of-day, cloud, and gradual 7-stage storm weather system.
 * Uses a configurable in-game clock (never depends on device wall clock).
 * Synchronizes visual lightning/rain/darkening with distant audio cues.
 */
class EnvironmentSystem {

    // Normalized day cycle [0..1): 0.00 Sunrise, 0.20 Morning, 0.42 Day, 0.65 Sunset, 0.85 Night
    var timeNormalized: Float = 0.66f
        private set

    var dayCycleDurationSeconds: Float = 135f

    var currentTimePhase: TimeOfDayPhase = TimeOfDayPhase.SUNSET
        private set

    var currentWeather: WeatherType = WeatherType.CLEAR
        private set
    private var weatherTimer: Float = 0f
    private var weatherCycleSeconds: Float = 38f
    private var weatherPool: List<WeatherType> = listOf(WeatherType.CLEAR, WeatherType.WIND)
    private var weatherIndex: Int = 0

    // Gradual storm progression [0..1] (buildup -> peak -> fade)
    var stormIntensity: Float = 0f
        private set
    var cloudCoverage: Float = 0.25f
        private set
    var cloudScrollOffset: Float = 0f
        private set

    var skyTop: RgbColor = RgbColor(0.16f, 0.12f, 0.26f)
        private set
    var skyMid: RgbColor = RgbColor(0.72f, 0.39f, 0.30f)
        private set
    var skyHorizon: RgbColor = RgbColor(0.97f, 0.74f, 0.45f)
        private set
    var sunColor: RgbColor = RgbColor(1.0f, 0.88f, 0.62f)
        private set

    var starOpacity: Float = 0.15f
        private set
    var celestialXNormalized: Float = 0.65f
        private set
    var celestialYNormalized: Float = 0.48f
        private set
    var isMoonActive: Boolean = false
        private set

    var windStrength: Float = 0.22f
        private set
    var fogDensity: Float = 0.08f
        private set
    var rainIntensity: Float = 0f
        private set
    var snowIntensity: Float = 0f
        private set
    var lightningFlash: Float = 0f
        private set
    var ambientLightFactor: Float = 0.85f
        private set

    private var worldTintBias: RgbColor = RgbColor(1f, 1f, 1f)
    private var targetWorldTintBias: RgbColor = RgbColor(1f, 1f, 1f)
    private var lightningCooldown: Float = 10f
    private var thunderRequested: Boolean = false

    fun consumeThunderCue(): Boolean {
        val v = thunderRequested
        thunderRequested = false
        return v
    }

    fun reset(
        world: WorldConfig,
        startPhase: TimeOfDayPhase = world.initialTimePhase,
        startWeather: WeatherType = WeatherType.CLEAR
    ) {
        worldTintBias = world.palette.skyTintBias
        targetWorldTintBias = world.palette.skyTintBias
        weatherPool = world.weatherPool.ifEmpty { listOf(WeatherType.CLEAR) }
        weatherIndex = weatherPool.indexOf(startWeather).coerceAtLeast(0)
        currentWeather = startWeather
        weatherTimer = 0f
        stormIntensity = if (startWeather == WeatherType.STORM) 0.35f else 0f
        snowIntensity = if (startWeather == WeatherType.SNOW) 0.72f else 0f
        cloudCoverage = when (startWeather) {
            WeatherType.STORM -> 0.60f
            WeatherType.SNOW -> 0.58f
            else -> 0.26f
        }
        cloudScrollOffset = 0f
        lightningFlash = 0f
        lightningCooldown = 11f
        thunderRequested = false
        timeNormalized = phaseToNormalized(startPhase)
        applyAtmosphericCurves(0f, reducedMotion = false)
    }

    /**
     * Smoothly transitions atmospheric tinting and weather pool to [nextWorld]
     * without resetting the continuous time-of-day progression or causing visual flashes.
     */
    fun transitionToWorld(nextWorld: WorldConfig) {
        targetWorldTintBias = nextWorld.palette.skyTintBias
        weatherPool = nextWorld.weatherPool.ifEmpty { listOf(WeatherType.CLEAR) }
        if (currentWeather !in weatherPool) {
            weatherIndex = 0
            currentWeather = weatherPool.first()
            weatherTimer = 0f
        } else {
            weatherIndex = weatherPool.indexOf(currentWeather).coerceAtLeast(0)
        }
    }

    fun update(dt: Float, reducedMotion: Boolean) {
        timeNormalized = (timeNormalized + dt / dayCycleDurationSeconds) % 1f
        cloudScrollOffset += dt * (0.012f + windStrength * 0.025f)
        worldTintBias = worldTintBias.lerp(targetWorldTintBias, (dt * 0.65f).coerceIn(0f, 1f))

        weatherTimer += dt
        if (weatherTimer >= weatherCycleSeconds) {
            weatherTimer = 0f
            weatherIndex = (weatherIndex + 1) % weatherPool.size
            currentWeather = weatherPool[weatherIndex]
        }

        applyAtmosphericCurves(dt, reducedMotion)
    }

    private fun applyAtmosphericCurves(dt: Float, reducedMotion: Boolean) {
        val t = timeNormalized
        currentTimePhase = when {
            t < 0.16f -> TimeOfDayPhase.SUNRISE
            t < 0.34f -> TimeOfDayPhase.MORNING
            t < 0.58f -> TimeOfDayPhase.DAY
            t < 0.78f -> TimeOfDayPhase.SUNSET
            else -> TimeOfDayPhase.NIGHT
        }

        // Gradual storm envelope: builds up gently, peaks calmly, then fades out
        val stormTarget = if (currentWeather == WeatherType.STORM) {
            val phase = (weatherTimer / weatherCycleSeconds).coerceIn(0f, 1f)
            when {
                phase < 0.30f -> phase / 0.30f
                phase < 0.72f -> 1.0f
                else -> ((1f - phase) / 0.28f).coerceIn(0f, 1f)
            }
        } else {
            0f
        }
        val stormBlend = if (dt <= 0f) 1f else (dt * 0.45f).coerceIn(0f, 1f)
        stormIntensity += (stormTarget - stormIntensity) * stormBlend

        // Smooth 5-stop circular sky interpolation
        val (topA, midA, horA, topB, midB, horB, frac) = sampleKeyframes(t)
        val rawTop = multiplyTint(topA.lerp(topB, frac), worldTintBias)
        val rawMid = multiplyTint(midA.lerp(midB, frac), worldTintBias)
        val rawHor = multiplyTint(horA.lerp(horB, frac), worldTintBias)

        // Stage 2 of storm buildup: darken sky smoothly without hurting foreground readability
        val stormCloudTint = RgbColor(0.11f, 0.13f, 0.20f)
        val darkenAmt = stormIntensity * 0.42f
        skyTop = rawTop.lerp(stormCloudTint, darkenAmt)
        skyMid = rawMid.lerp(stormCloudTint, darkenAmt * 0.85f)
        skyHorizon = rawHor.lerp(RgbColor(0.24f, 0.26f, 0.34f), darkenAmt * 0.65f)

        // Stars fade gently during clouds/storm
        val baseStars = when {
            t >= 0.78f -> ((t - 0.78f) / 0.10f).coerceIn(0f, 1f)
            t < 0.12f -> (1f - t / 0.12f).coerceIn(0f, 1f)
            else -> 0f
        }
        starOpacity = baseStars * (1f - stormIntensity * 0.75f)

        isMoonActive = t >= 0.80f || t < 0.05f
        val arcPhase = if (!isMoonActive) {
            ((t - 0.05f) / 0.75f).coerceIn(0f, 1f)
        } else {
            val nt = if (t >= 0.80f) t - 0.80f else t + 0.20f
            (nt / 0.25f).coerceIn(0f, 1f)
        }
        celestialXNormalized = 0.18f + arcPhase * 0.64f
        celestialYNormalized = 0.28f + sin(arcPhase * PI).toFloat() * 0.52f
        sunColor = if (isMoonActive) {
            RgbColor(0.84f, 0.90f, 0.98f)
        } else if (currentTimePhase == TimeOfDayPhase.SUNSET || currentTimePhase == TimeOfDayPhase.SUNRISE) {
            RgbColor(1.0f, 0.78f, 0.46f)
        } else {
            RgbColor(1.0f, 0.96f, 0.84f)
        }

        ambientLightFactor = ((0.48f + (1f - baseStars) * 0.52f) * (1f - stormIntensity * 0.22f)).coerceIn(0.42f, 1.0f)

        // Synchronized smooth weather targets
        val targetWind = when (currentWeather) {
            WeatherType.CLEAR -> 0.18f
            WeatherType.WIND -> 0.85f
            WeatherType.FOG -> 0.15f
            WeatherType.RAIN -> 0.48f
            WeatherType.SNOW -> 0.52f
            WeatherType.STORM -> 0.35f + stormIntensity * 0.65f
        }
        val targetFog = when (currentWeather) {
            WeatherType.CLEAR -> 0.07f
            WeatherType.WIND -> 0.15f
            WeatherType.FOG -> 0.42f
            WeatherType.RAIN -> 0.24f
            WeatherType.SNOW -> 0.28f
            WeatherType.STORM -> 0.16f + stormIntensity * 0.24f
        }
        val targetRain = when (currentWeather) {
            WeatherType.RAIN -> 0.68f
            WeatherType.STORM -> ((stormIntensity - 0.28f) / 0.72f).coerceIn(0f, 0.90f)
            else -> 0f
        }
        val targetSnow = when (currentWeather) {
            WeatherType.SNOW -> 0.85f
            else -> 0f
        }
        val targetClouds = when (currentWeather) {
            WeatherType.CLEAR -> 0.24f
            WeatherType.WIND -> 0.42f
            WeatherType.FOG -> 0.52f
            WeatherType.RAIN -> 0.74f
            WeatherType.SNOW -> 0.64f
            WeatherType.STORM -> 0.35f + stormIntensity * 0.62f
        }

        val blend = if (dt <= 0f) 1f else (dt * 0.55f).coerceIn(0f, 1f)
        windStrength += (targetWind - windStrength) * blend
        fogDensity += (targetFog - fogDensity) * blend
        rainIntensity += (targetRain - rainIntensity) * blend
        snowIntensity += (targetSnow - snowIntensity) * blend
        cloudCoverage += (targetClouds - cloudCoverage) * blend

        // Stages 5 & 6: Occasional distant thunder & subtle sheet lightning only at storm peak
        if (stormIntensity > 0.58f && !reducedMotion) {
            lightningCooldown -= dt
            if (lightningCooldown <= 0f) {
                lightningFlash = 0.22f // Restrained distant illumination, never blinding
                thunderRequested = true
                lightningCooldown = 11.5f + (cos(timeNormalized * 47f) * 3.5f + 3.5f)
            }
            lightningFlash = (lightningFlash - dt * 1.4f).coerceAtLeast(0f)
        } else {
            lightningFlash = (lightningFlash - dt * 2.0f).coerceAtLeast(0f)
        }
    }

    private fun phaseToNormalized(phase: TimeOfDayPhase): Float = when (phase) {
        TimeOfDayPhase.SUNRISE -> 0.06f
        TimeOfDayPhase.MORNING -> 0.24f
        TimeOfDayPhase.DAY -> 0.45f
        TimeOfDayPhase.SUNSET -> 0.67f
        TimeOfDayPhase.NIGHT -> 0.88f
    }

    private fun multiplyTint(base: RgbColor, bias: RgbColor): RgbColor = RgbColor(
        r = (base.r * bias.r).coerceIn(0f, 1f),
        g = (base.g * bias.g).coerceIn(0f, 1f),
        b = (base.b * bias.b).coerceIn(0f, 1f)
    )

    private data class KeyframeSample(
        val topA: RgbColor, val midA: RgbColor, val horA: RgbColor,
        val topB: RgbColor, val midB: RgbColor, val horB: RgbColor,
        val t: Float
    )

    private fun sampleKeyframes(norm: Float): KeyframeSample {
        // Warm sunrise, clear natural daylight, golden sunset, restrained cool night
        val stops = floatArrayOf(0.00f, 0.20f, 0.44f, 0.66f, 0.86f, 1.00f)
        val tops = arrayOf(
            RgbColor(0.20f, 0.16f, 0.34f),
            RgbColor(0.28f, 0.48f, 0.72f),
            RgbColor(0.22f, 0.52f, 0.80f),
            RgbColor(0.18f, 0.14f, 0.30f),
            RgbColor(0.06f, 0.07f, 0.15f),
            RgbColor(0.20f, 0.16f, 0.34f)
        )
        val mids = arrayOf(
            RgbColor(0.70f, 0.40f, 0.38f),
            RgbColor(0.64f, 0.72f, 0.78f),
            RgbColor(0.54f, 0.75f, 0.86f),
            RgbColor(0.72f, 0.36f, 0.31f),
            RgbColor(0.10f, 0.13f, 0.25f),
            RgbColor(0.70f, 0.40f, 0.38f)
        )
        val horizons = arrayOf(
            RgbColor(0.98f, 0.72f, 0.48f),
            RgbColor(0.96f, 0.88f, 0.70f),
            RgbColor(0.94f, 0.90f, 0.78f),
            RgbColor(0.98f, 0.72f, 0.42f),
            RgbColor(0.19f, 0.24f, 0.36f),
            RgbColor(0.98f, 0.72f, 0.48f)
        )
        var i = 0
        while (i < stops.size - 2 && norm > stops[i + 1]) i++
        val span = (stops[i + 1] - stops[i]).coerceAtLeast(0.001f)
        val localT = ((norm - stops[i]) / span).coerceIn(0f, 1f)
        return KeyframeSample(tops[i], mids[i], horizons[i], tops[i + 1], mids[i + 1], horizons[i + 1], localT)
    }
}
