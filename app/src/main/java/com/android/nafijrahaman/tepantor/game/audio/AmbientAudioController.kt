package com.android.nafijrahaman.tepantor.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import kotlin.random.Random

/**
 * Context-aware environmental & atmospheric audio controller.
 * Smoothly crossfades looping natural layers (wind, forest birds, night insects, storm),
 * schedules rare distant wolf calls exclusively in mysterious/night forest environments,
 * and supports an optional asset-ready eagle call (`audio/eagle-call.wav`) without ever
 * substituting wolf or jungle bird audio if the asset is absent.
 */
class AmbientAudioController(private val context: Context) {

    private class LoopingLayer(val assetPath: String) {
        var player: MediaPlayer? = null
        var available: Boolean = false
        var currentGain: Float = 0f
        var targetGain: Float = 0f

        fun prepare(context: Context): Boolean {
            available = runCatching {
                context.assets.openFd(assetPath).use { afd ->
                    val mp = MediaPlayer()
                    val attrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    mp.setAudioAttributes(attrs)
                    mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    mp.isLooping = true
                    mp.setVolume(0f, 0f)
                    mp.prepare()
                    player = mp
                    true
                }
            }.getOrDefault(false)
            if (!available) {
                Log.i(TAG, "Ambient asset not bundled: $assetPath")
            }
            return available
        }

        fun updateFade(dt: Float, allowPlayback: Boolean) {
            val mp = player ?: return
            val desired = if (allowPlayback) targetGain else 0f
            val rate = if (desired > currentGain) 0.75f else 1.25f
            currentGain += (desired - currentGain) * (dt * rate).coerceIn(0f, 1f)
            if (currentGain < 0.002f && desired == 0f) currentGain = 0f

            runCatching {
                mp.setVolume(currentGain, currentGain)
                if (allowPlayback && currentGain > 0.004f) {
                    if (!mp.isPlaying) mp.start()
                } else if (mp.isPlaying && currentGain <= 0.004f) {
                    mp.pause()
                }
            }
        }

        fun pause() {
            runCatching { player?.let { if (it.isPlaying) it.pause() } }
        }

        fun release() {
            pause()
            runCatching {
                player?.stop()
                player?.release()
            }
            player = null
            available = false
        }
    }

    private val windLayer = LoopingLayer(AudioAssetRegistry.WIND_LOOP)
    private val birdsLayer = LoopingLayer(AudioAssetRegistry.BIRDS_LOOP)
    private val nightInsectsLayer = LoopingLayer(AudioAssetRegistry.NIGHT_INSECTS_LOOP)
    private val stormLayer = LoopingLayer(AudioAssetRegistry.STORM_LOOP)

    // Rare non-looping wolf layer strictly limited to MYSTERIOUS_FOREST / FOREST_NIGHT
    private var wolfPlayer: MediaPlayer? = null
    private var wolfAvailable: Boolean = false
    private var wolvesAllowed: Boolean = false
    private var wolfTargetVolume: Float = 0f
    private var wolfCooldownSeconds: Float = 42f
    private val rng = Random(7019)

    // Optional asset-ready eagle call player (silently skipped if assets/audio/eagle-call.wav is absent)
    private var eagleCallPlayer: MediaPlayer? = null
    private var eagleCallAvailable: Boolean = false

    private var isPaused: Boolean = false

    fun initialize(): Map<String, Boolean> {
        val map = linkedMapOf<String, Boolean>()
        map[windLayer.assetPath] = windLayer.prepare(context)
        map[birdsLayer.assetPath] = birdsLayer.prepare(context)
        map[nightInsectsLayer.assetPath] = nightInsectsLayer.prepare(context)
        map[stormLayer.assetPath] = stormLayer.prepare(context)
        wolfAvailable = prepareOneShot(AudioAssetRegistry.WOLVES_OCCASIONAL) { wolfPlayer = it }
        map[AudioAssetRegistry.WOLVES_OCCASIONAL] = wolfAvailable
        eagleCallAvailable = prepareOneShot(AudioAssetRegistry.EAGLE_CALL_OPTIONAL) { eagleCallPlayer = it }
        map[AudioAssetRegistry.EAGLE_CALL_OPTIONAL] = eagleCallAvailable
        return map
    }

    fun applyMix(profile: EnvironmentMixProfile, settings: AudioSettings) {
        val amb = settings.effectiveAmbienceGain()
        val wild = settings.effectiveWildlifeGain()
        val weather = settings.effectiveWeatherGain()

        windLayer.targetGain = (profile.windWeight * amb * 0.72f).coerceIn(0f, 1f)
        birdsLayer.targetGain = (profile.birdsWeight * wild * 0.65f).coerceIn(0f, 1f)
        nightInsectsLayer.targetGain = (profile.nightInsectsWeight * amb * 0.62f).coerceIn(0f, 1f)
        stormLayer.targetGain = (profile.stormWeight * weather * 0.78f).coerceIn(0f, 1f)

        wolvesAllowed = profile.wolvesAllowed
        wolfTargetVolume = (wild * 0.36f).coerceIn(0f, 1f)
        if (!wolvesAllowed) {
            stopOneShotIfPlaying(wolfPlayer)
        }
    }

    /**
     * Plays the optional eagle call asset if bundled in `app/src/main/assets/audio/eagle-call.wav`.
     * Routed through Master x Wildlife gain. Silently no-ops if not bundled (never substitutes wolf/bird audio).
     */
    fun playEagleCallIfAvailable(settings: AudioSettings) {
        if (isPaused || !eagleCallAvailable || settings.muted) return
        val gain = (settings.effectiveWildlifeGain() * 0.58f).coerceIn(0f, 1f)
        if (gain <= 0.01f) return
        val ep = eagleCallPlayer ?: return
        runCatching {
            if (!ep.isPlaying) {
                ep.seekTo(0)
                ep.setVolume(gain, gain)
                ep.start()
            }
        }
    }

    fun update(dt: Float, foregroundWithFocus: Boolean) {
        val active = foregroundWithFocus && !isPaused
        windLayer.updateFade(dt, active)
        birdsLayer.updateFade(dt, active)
        nightInsectsLayer.updateFade(dt, active)
        stormLayer.updateFade(dt, active)

        if (active && wolvesAllowed && wolfAvailable && wolfTargetVolume > 0.01f) {
            val wp = wolfPlayer
            if (wp != null && !wp.isPlaying) {
                wolfCooldownSeconds -= dt
                if (wolfCooldownSeconds <= 0f) {
                    wolfCooldownSeconds = 48f + rng.nextFloat() * 44f
                    runCatching {
                        wp.seekTo(0)
                        wp.setVolume(wolfTargetVolume, wolfTargetVolume)
                        wp.start()
                    }
                }
            }
        } else if (!active) {
            stopOneShotIfPlaying(wolfPlayer)
            stopOneShotIfPlaying(eagleCallPlayer)
        }
    }

    fun pause() {
        isPaused = true
        windLayer.pause()
        birdsLayer.pause()
        nightInsectsLayer.pause()
        stormLayer.pause()
        stopOneShotIfPlaying(wolfPlayer)
        stopOneShotIfPlaying(eagleCallPlayer)
    }

    fun resume() {
        isPaused = false
    }

    fun release() {
        pause()
        windLayer.release()
        birdsLayer.release()
        nightInsectsLayer.release()
        stormLayer.release()
        runCatching {
            wolfPlayer?.stop()
            wolfPlayer?.release()
        }
        wolfPlayer = null
        wolfAvailable = false
        runCatching {
            eagleCallPlayer?.stop()
            eagleCallPlayer?.release()
        }
        eagleCallPlayer = null
        eagleCallAvailable = false
    }

    private fun prepareOneShot(assetPath: String, assign: (MediaPlayer) -> Unit): Boolean {
        val ok = runCatching {
            context.assets.openFd(assetPath).use { afd ->
                val mp = MediaPlayer()
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                mp.setAudioAttributes(attrs)
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                mp.isLooping = false
                mp.setVolume(0f, 0f)
                mp.prepare()
                assign(mp)
                true
            }
        }.getOrDefault(false)
        if (!ok) {
            Log.i(TAG, "Optional one-shot wildlife asset not bundled: $assetPath")
        }
        return ok
    }

    private fun stopOneShotIfPlaying(player: MediaPlayer?) {
        runCatching {
            player?.let {
                if (it.isPlaying) {
                    it.pause()
                    it.seekTo(0)
                }
            }
        }
    }

    companion object {
        private const val TAG = "AmbientAudioController"
    }
}
