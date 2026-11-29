package com.android.nafijrahaman.tepantor.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager as AndroidAudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Build
import android.util.Log
import kotlin.math.PI
import kotlin.math.sin

/**
 * Manages smooth looping background music from assets/audio/background.mp3.
 * Uses MediaPlayer with synchronized lifecycle management and gradual fade/ducking;
 * if background.mp3 is unavailable or fails native playback, releases cleanly and falls
 * back to a calm synthesized D-pentatonic ambient pad without crashing or leaking players.
 */
class MusicController(private val context: Context) {

    private val lock = Any()
    private var mediaPlayer: MediaPlayer? = null
    private var fallbackTrack: AudioTrack? = null
    private var usingAssetFile: Boolean = false

    private var currentVolume: Float = 0f

    @Volatile
    private var targetVolume: Float = 0f

    @Volatile
    private var isPaused: Boolean = false

    fun initialize(): Boolean = synchronized(lock) {
        val assetLoaded = tryPrepareAssetMediaPlayerLocked()
        if (!assetLoaded) {
            Log.i(TAG, "Asset ${AudioAssetRegistry.BACKGROUND_MUSIC} unavailable; using gentle procedural ambient pad fallback.")
            prepareFallbackDroneLocked()
        }
        assetLoaded
    }

    fun setTargetGain(gain: Float) {
        targetVolume = gain.coerceIn(0f, 1f)
    }

    fun updateFade(dt: Float, foregroundWithFocus: Boolean) = synchronized(lock) {
        val desired = if (!foregroundWithFocus || isPaused) 0f else targetVolume
        val speed = if (desired > currentVolume) 0.9f else 1.6f
        currentVolume += (desired - currentVolume) * (dt * speed).coerceIn(0f, 1f)
        if (currentVolume < 0.002f && desired == 0f) currentVolume = 0f

        applyVolumeLocked(currentVolume, foregroundWithFocus && !isPaused)
    }

    fun pause() {
        isPaused = true
        synchronized(lock) {
            runCatching {
                mediaPlayer?.let { if (it.isPlaying) it.pause() }
                fallbackTrack?.let { if (it.playState == AudioTrack.PLAYSTATE_PLAYING) it.pause() }
            }
        }
    }

    fun resume() {
        isPaused = false
    }

    fun release() {
        isPaused = true
        synchronized(lock) {
            runCatching {
                mediaPlayer?.reset()
                mediaPlayer?.release()
            }
            mediaPlayer = null
            runCatching {
                fallbackTrack?.pause()
                fallbackTrack?.flush()
                fallbackTrack?.release()
            }
            fallbackTrack = null
            usingAssetFile = false
        }
    }

    private fun tryPrepareAssetMediaPlayerLocked(): Boolean {
        var createdMp: MediaPlayer? = null
        return runCatching {
            context.assets.openFd(AudioAssetRegistry.BACKGROUND_MUSIC).use { afd ->
                val mp = MediaPlayer()
                createdMp = mp
                mp.setOnErrorListener { failed, what, extra ->
                    Log.w(TAG, "Music MediaPlayer error ($what, $extra); switching safely to ambient pad fallback")
                    synchronized(lock) {
                        runCatching {
                            failed.reset()
                            failed.release()
                        }
                        if (mediaPlayer === failed) {
                            mediaPlayer = null
                            usingAssetFile = false
                            if (fallbackTrack == null) {
                                prepareFallbackDroneLocked()
                            }
                        }
                    }
                    true
                }
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                mp.setAudioAttributes(attrs)
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                mp.isLooping = true
                mp.setVolume(0f, 0f)
                mp.prepare()
                mediaPlayer = mp
                usingAssetFile = true
                true
            }
        }.getOrElse {
            runCatching {
                createdMp?.reset()
                createdMp?.release()
            }
            false
        }
    }

    private fun prepareFallbackDroneLocked() {
        runCatching {
            val sampleRate = 22050
            val durationSec = 4
            val count = sampleRate * durationSec
            val pcm = ShortArray(count)
            val freqs = doubleArrayOf(146.83, 220.0, 293.66, 369.99)
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                val loopEnv = 0.86 + 0.14 * sin(2.0 * PI * t / durationSec)
                var sample = 0.0
                sample += sin(2.0 * PI * freqs[0] * t) * 0.32
                sample += sin(2.0 * PI * freqs[1] * t) * 0.22
                sample += sin(2.0 * PI * freqs[2] * t) * (0.14 + 0.06 * sin(2.0 * PI * 0.5 * t))
                sample += sin(2.0 * PI * freqs[3] * t) * (0.07 + 0.05 * sin(2.0 * PI * 0.25 * t + 1.1))
                val out = (sample * loopEnv * 0.36).coerceIn(-0.95, 0.95)
                pcm[i] = (out * Short.MAX_VALUE).toInt().toShort()
            }

            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val format = AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()

            val track = AudioTrack(
                attrs,
                format,
                pcm.size * 2,
                AudioTrack.MODE_STATIC,
                AndroidAudioManager.AUDIO_SESSION_ID_GENERATE
            )
            track.write(pcm, 0, pcm.size)
            track.setLoopPoints(0, pcm.size, -1)
            fallbackTrack = track
            usingAssetFile = false
        }
    }

    private fun applyVolumeLocked(vol: Float, shouldPlay: Boolean) {
        runCatching {
            if (usingAssetFile) {
                val mp = mediaPlayer ?: return
                mp.setVolume(vol, vol)
                if (shouldPlay && vol > 0.004f) {
                    if (!mp.isPlaying) mp.start()
                } else if (mp.isPlaying && vol <= 0.004f) {
                    mp.pause()
                }
            } else {
                val track = fallbackTrack ?: return
                val padVol = vol * 0.40f
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    track.setVolume(padVol)
                } else {
                    @Suppress("DEPRECATION")
                    track.setStereoVolume(padVol, padVol)
                }
                if (shouldPlay && padVol > 0.004f) {
                    if (track.playState != AudioTrack.PLAYSTATE_PLAYING) track.play()
                } else if (track.playState == AudioTrack.PLAYSTATE_PLAYING && padVol <= 0.004f) {
                    track.pause()
                }
            }
        }
    }

    companion object {
        private const val TAG = "MusicController"
    }
}
