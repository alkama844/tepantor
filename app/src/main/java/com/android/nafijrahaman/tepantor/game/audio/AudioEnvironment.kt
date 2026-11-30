package com.android.nafijrahaman.tepantor.game.audio

import com.android.nafijrahaman.tepantor.data.models.TimeOfDayPhase
import com.android.nafijrahaman.tepantor.data.models.WeatherType
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.RunPhase

/**
 * Context-aware audio environments driving smooth crossfades and natural soundscape layering.
 */
enum class AudioEnvironment {
    MENU,
    DESERT_DAY,
    DESERT_SUNSET,
    DESERT_NIGHT,
    FOREST_DAY,
    FOREST_NIGHT,
    WINDY,
    STORM,
    MYSTERIOUS_FOREST,
    PAUSED
}

/**
 * Exact asset paths under app/src/main/assets/audio/.
 * Android assets preserve exact hyphens and double-hyphens (res/raw forbids hyphens).
 */
object AudioAssetRegistry {
    const val DIRECTORY = "audio"
    const val BACKGROUND_MUSIC = "audio/background.mp3"
    const val STORM_LOOP = "audio/evil-storm.ogg"
    const val BIRDS_LOOP = "audio/birds-in-the-jungle.ogg"
    const val NIGHT_INSECTS_LOOP = "audio/night-forest-with--insects.ogg"
    const val WIND_LOOP = "audio/wind-blowing-ambience.ogg"
    const val WOLVES_OCCASIONAL = "audio/wolves-at-scary-forest.ogg"

    // Optional asset-ready wildlife call slots (silently skipped if not bundled; never substituted)
    const val EAGLE_CALL_OPTIONAL = "audio/eagle-call.wav"
    const val FOX_CALL_OPTIONAL = "audio/fox-call.wav"

    val allRequiredAssets: List<String> = listOf(
        BACKGROUND_MUSIC,
        STORM_LOOP,
        BIRDS_LOOP,
        NIGHT_INSECTS_LOOP,
        WIND_LOOP,
        WOLVES_OCCASIONAL
    )
}

/**
 * Normalized [0..1] target layer weights for a given audio environment before user volume sliders.
 */
data class EnvironmentMixProfile(
    val musicDucking: Float,
    val windWeight: Float,
    val birdsWeight: Float,
    val nightInsectsWeight: Float,
    val stormWeight: Float,
    val wolvesAllowed: Boolean
)

/**
 * Pure deterministic environment resolver and mix table (unit-testable on JVM without Android runtime).
 */
object AudioContextResolver {

    fun resolveEnvironment(
        worldId: WorldId,
        timePhase: TimeOfDayPhase,
        weather: WeatherType,
        stormIntensity: Float,
        runPhase: RunPhase
    ): AudioEnvironment {
        if (runPhase == RunPhase.PAUSED) return AudioEnvironment.PAUSED
        if (runPhase == RunPhase.ATTRACT) return AudioEnvironment.MENU
        if (weather == WeatherType.STORM || stormIntensity > 0.25f) return AudioEnvironment.STORM
        if (weather == WeatherType.WIND || weather == WeatherType.SNOW) return AudioEnvironment.WINDY

        val isNight = timePhase == TimeOfDayPhase.NIGHT
        val isSunset = timePhase == TimeOfDayPhase.SUNSET || timePhase == TimeOfDayPhase.SUNRISE

        return when (worldId) {
            WorldId.GOLDEN_DUNES -> when {
                isNight -> AudioEnvironment.DESERT_NIGHT
                isSunset -> AudioEnvironment.DESERT_SUNSET
                else -> AudioEnvironment.DESERT_DAY
            }
            WorldId.ENCHANTED_WILDS -> if (isNight) AudioEnvironment.MYSTERIOUS_FOREST else AudioEnvironment.FOREST_DAY
            WorldId.BEYOND_HORIZON -> if (isNight) AudioEnvironment.FOREST_NIGHT else AudioEnvironment.DESERT_SUNSET
            WorldId.NEON_FRONTIER -> if (isNight) AudioEnvironment.DESERT_NIGHT else AudioEnvironment.WINDY
        }
    }

    fun mixProfileFor(env: AudioEnvironment, stormIntensity: Float = 0f): EnvironmentMixProfile {
        val stormFactor = stormIntensity.coerceIn(0f, 1f)
        return when (env) {
            AudioEnvironment.MENU -> EnvironmentMixProfile(
                musicDucking = 0.72f,
                windWeight = 0.24f,
                birdsWeight = 0f,
                nightInsectsWeight = 0f,
                stormWeight = 0f,
                wolvesAllowed = false
            )
            AudioEnvironment.PAUSED -> EnvironmentMixProfile(
                musicDucking = 0.34f,
                windWeight = 0.10f,
                birdsWeight = 0f,
                nightInsectsWeight = 0f,
                stormWeight = 0f,
                wolvesAllowed = false
            )
            // Desert environments: calm desert wind only — never jungle birds
            AudioEnvironment.DESERT_DAY -> EnvironmentMixProfile(
                musicDucking = 0.85f,
                windWeight = 0.44f,
                birdsWeight = 0f,
                nightInsectsWeight = 0f,
                stormWeight = 0f,
                wolvesAllowed = false
            )
            AudioEnvironment.DESERT_SUNSET -> EnvironmentMixProfile(
                musicDucking = 0.88f,
                windWeight = 0.48f,
                birdsWeight = 0f,
                nightInsectsWeight = 0.10f,
                stormWeight = 0f,
                wolvesAllowed = false
            )
            AudioEnvironment.DESERT_NIGHT -> EnvironmentMixProfile(
                musicDucking = 0.78f,
                windWeight = 0.36f,
                birdsWeight = 0f,
                nightInsectsWeight = 0.44f,
                stormWeight = 0f,
                wolvesAllowed = false
            )
            // Jungle / Enchanted daytime forest: birds-in-the-jungle plays here only
            AudioEnvironment.FOREST_DAY -> EnvironmentMixProfile(
                musicDucking = 0.82f,
                windWeight = 0.28f,
                birdsWeight = 0.62f,
                nightInsectsWeight = 0f,
                stormWeight = 0f,
                wolvesAllowed = false
            )
            AudioEnvironment.FOREST_NIGHT -> EnvironmentMixProfile(
                musicDucking = 0.74f,
                windWeight = 0.26f,
                birdsWeight = 0f,
                nightInsectsWeight = 0.66f,
                stormWeight = 0f,
                wolvesAllowed = true
            )
            AudioEnvironment.MYSTERIOUS_FOREST -> EnvironmentMixProfile(
                musicDucking = 0.70f,
                windWeight = 0.32f,
                birdsWeight = 0f,
                nightInsectsWeight = 0.70f,
                stormWeight = 0f,
                wolvesAllowed = true
            )
            AudioEnvironment.WINDY -> EnvironmentMixProfile(
                musicDucking = 0.78f,
                windWeight = 0.84f,
                birdsWeight = 0f,
                nightInsectsWeight = 0f,
                stormWeight = 0f,
                wolvesAllowed = false
            )
            AudioEnvironment.STORM -> EnvironmentMixProfile(
                musicDucking = 0.54f,
                windWeight = 0.68f + stormFactor * 0.24f,
                birdsWeight = 0f,
                nightInsectsWeight = 0f,
                stormWeight = (0.30f + stormFactor * 0.70f).coerceIn(0f, 1f),
                wolvesAllowed = false
            )
        }
    }
}
