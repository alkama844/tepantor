package com.android.nafijrahaman.tepantor.game.audio

import com.android.nafijrahaman.tepantor.data.models.GameSettings

/**
 * Independent offline audio mixer channels persisted through GameSettings.
 */
data class AudioSettings(
    val masterVolume: Float = 0.80f,
    val musicVolume: Float = 0.65f,
    val ambienceVolume: Float = 0.68f,
    val wildlifeVolume: Float = 0.62f,
    val weatherVolume: Float = 0.72f,
    val sfxVolume: Float = 0.82f,
    val muted: Boolean = false
) {
    fun effectiveMusicGain(): Float =
        if (muted) 0f else (masterVolume * musicVolume).coerceIn(0f, 1f)

    fun effectiveAmbienceGain(): Float =
        if (muted) 0f else (masterVolume * ambienceVolume).coerceIn(0f, 1f)

    fun effectiveWildlifeGain(): Float =
        if (muted) 0f else (masterVolume * wildlifeVolume).coerceIn(0f, 1f)

    fun effectiveWeatherGain(): Float =
        if (muted) 0f else (masterVolume * weatherVolume).coerceIn(0f, 1f)

    fun effectiveSfxGain(): Float =
        if (muted) 0f else (masterVolume * sfxVolume).coerceIn(0f, 1f)

    companion object {
        fun fromGameSettings(gs: GameSettings): AudioSettings = AudioSettings(
            masterVolume = gs.masterVolume.coerceIn(0f, 1f),
            musicVolume = gs.musicVolume.coerceIn(0f, 1f),
            ambienceVolume = gs.ambienceVolume.coerceIn(0f, 1f),
            wildlifeVolume = gs.wildlifeVolume.coerceIn(0f, 1f),
            weatherVolume = gs.weatherVolume.coerceIn(0f, 1f),
            sfxVolume = gs.sfxVolume.coerceIn(0f, 1f),
            muted = gs.muted
        )
    }
}
