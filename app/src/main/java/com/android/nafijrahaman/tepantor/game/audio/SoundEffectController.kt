package com.android.nafijrahaman.tepantor.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.android.nafijrahaman.tepantor.game.AudioCue
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Low-latency SoundPool controller for gameplay, UI, and subtle wildlife/weather one-shot cues.
 * Synthesizes clean offline WAV clips into app cache on first run with zero network access.
 */
class SoundEffectController(private val context: Context) {

    private var soundPool: SoundPool? = null
    private val cueSoundIds = mutableMapOf<AudioCue, Int>()

    fun initialize() {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val sp = SoundPool.Builder()
            .setMaxStreams(8)
            .setAudioAttributes(attrs)
            .build()
        soundPool = sp

        val cacheDir = File(context.cacheDir, "tepantor_sfx_v5").apply { mkdirs() }
        for (cue in AudioCue.entries) {
            // Eagle call is handled strictly by optional bundled asset audio/eagle-call.wav (never synthesized)
            if (cue == AudioCue.EAGLE_CALL) continue
            val wavFile = File(cacheDir, "sfx_${cue.name.lowercase()}.wav")
            if (!wavFile.exists() || wavFile.length() == 0L) {
                val pcm = synthesizeCuePcm(cue)
                FileOutputStream(wavFile).use { it.write(encodeWav(pcm, SAMPLE_RATE)) }
            }
            cueSoundIds[cue] = sp.load(wavFile.absolutePath, 1)
        }
    }

    fun play(cue: AudioCue, settings: AudioSettings) {
        if (settings.muted) return
        val vol = when (cue) {
            AudioCue.OWL_CALL, AudioCue.BIRD_FLUTTER -> settings.effectiveWildlifeGain() * 0.52f
            AudioCue.FOX_CALL -> settings.effectiveWildlifeGain() * 0.46f
            AudioCue.THUNDER_DISTANT -> settings.effectiveWeatherGain() * 0.68f
            else -> settings.effectiveSfxGain()
        }.coerceIn(0f, 1f)
        if (vol <= 0.01f) return
        val id = cueSoundIds[cue] ?: return
        val rate = when (cue) {
            AudioCue.COLLECT_FRAGMENT -> 0.96f + Random.nextFloat() * 0.14f
            AudioCue.JUMP, AudioCue.SLIDE -> 0.97f + Random.nextFloat() * 0.06f
            AudioCue.BIRD_FLUTTER, AudioCue.FOX_CALL -> 0.92f + Random.nextFloat() * 0.16f
            else -> 1.0f
        }
        runCatching {
            soundPool?.play(id, vol, vol, 1, 0, rate)
        }
    }

    fun pause() {
        runCatching { soundPool?.autoPause() }
    }

    fun resume() {
        runCatching { soundPool?.autoResume() }
    }

    fun release() {
        runCatching { soundPool?.release() }
        soundPool = null
        cueSoundIds.clear()
    }

    private fun synthesizeCuePcm(cue: AudioCue): ShortArray {
        val durationSec = when (cue) {
            AudioCue.UI_CLICK -> 0.055f
            AudioCue.LAND_SOFT -> 0.11f
            AudioCue.JUMP -> 0.16f
            AudioCue.SLIDE -> 0.19f
            AudioCue.COLLECT_FRAGMENT -> 0.18f
            AudioCue.BIRD_FLUTTER -> 0.22f
            AudioCue.GLIDE_DEPLOY -> 0.24f
            AudioCue.FOX_CALL -> 0.28f
            AudioCue.TRICK_COMPLETE, AudioCue.LAND_PERFECT -> 0.28f
            AudioCue.OBSTACLE_SMASH, AudioCue.CRASH -> 0.32f
            AudioCue.POWER_COLLECT, AudioCue.TALISMAN_SHIELD -> 0.36f
            AudioCue.BOOST_START, AudioCue.COLLECT_ARTIFACT -> 0.38f
            AudioCue.WIND_SPIRIT, AudioCue.CARPET_FLY, AudioCue.FOREST_BLESSING -> 0.44f
            AudioCue.THUNDER_WAVE -> 0.46f
            AudioCue.OWL_CALL -> 0.56f
            AudioCue.MISSION_COMPLETE -> 0.58f
            AudioCue.PHOENIX_REVIVE -> 0.62f
            AudioCue.WORLD_TRANSITION -> 0.66f
            AudioCue.WORLD_UNLOCKED -> 0.68f
            AudioCue.THUNDER_DISTANT -> 0.95f
            AudioCue.EAGLE_CALL -> 0.05f
            AudioCue.ROCKET_WARNING -> 0.24f
            AudioCue.ROCKET_LAUNCH -> 0.36f
            AudioCue.ROCKET_EXPLODE -> 0.42f
        }
        val count = (SAMPLE_RATE * durationSec).toInt().coerceAtLeast(256)
        val pcm = ShortArray(count)
        val rng = Random(cue.ordinal * 37 + 11)

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val u = i.toDouble() / count
            val env = sin(PI * u.coerceIn(0.0, 1.0)) * exp(-u * 2.8)
            val s = when (cue) {
                AudioCue.JUMP -> {
                    val f = 230.0 + u * 290.0
                    sin(2.0 * PI * f * t) * 0.52 * env
                }
                AudioCue.SLIDE -> {
                    // Crisp low whoosh + soft grit for crouching slide
                    val f = 220.0 - u * 110.0
                    (sin(2.0 * PI * f * t) * 0.28 + (rng.nextDouble() * 2 - 1) * 0.26) * env
                }
                AudioCue.LAND_SOFT -> {
                    val f = 135.0 - u * 65.0
                    (sin(2.0 * PI * f * t) * 0.46 + (rng.nextDouble() * 2 - 1) * 0.16) * exp(-u * 6.5)
                }
                AudioCue.LAND_PERFECT -> {
                    (sin(2.0 * PI * 523.25 * t) * 0.38 + sin(2.0 * PI * 783.99 * t) * 0.32) * env
                }
                AudioCue.COLLECT_FRAGMENT -> {
                    (sin(2.0 * PI * 659.25 * t) * 0.42 + sin(2.0 * PI * 987.77 * t) * 0.28) * exp(-u * 4.2)
                }
                AudioCue.COLLECT_ARTIFACT -> {
                    (sin(2.0 * PI * 587.33 * t) * 0.34 + sin(2.0 * PI * 880.0 * t) * 0.30 + sin(2.0 * PI * 1174.66 * t) * 0.22) * env
                }
                AudioCue.POWER_COLLECT -> {
                    // Shimmering mystical folklore bell arpeggio
                    val note = if (u < 0.35) 587.33 else if (u < 0.70) 783.99 else 1046.50
                    (sin(2.0 * PI * note * t) * 0.36 + sin(2.0 * PI * note * 1.5 * t) * 0.22) * env
                }
                AudioCue.TALISMAN_SHIELD -> {
                    // Resonant golden bronze ward shimmer
                    (sin(2.0 * PI * 440.0 * t) * 0.34 + sin(2.0 * PI * 659.25 * t) * 0.30 + sin(2.0 * PI * 1318.5 * t) * 0.16) * env
                }
                AudioCue.CARPET_FLY -> {
                    // Airy ascending magical carpet lift hum
                    val f = 320.0 + u * 310.0
                    (sin(2.0 * PI * f * t) * 0.32 + sin(2.0 * PI * f * 1.5 * t) * 0.18 + (rng.nextDouble() * 2 - 1) * 0.08) * env
                }
                AudioCue.WIND_SPIRIT -> {
                    // Swift bright gale rush with harmonic sweep
                    val f = 420.0 + u * 520.0
                    (sin(2.0 * PI * f * t) * 0.28 + (rng.nextDouble() * 2 - 1) * 0.24) * env
                }
                AudioCue.FOREST_BLESSING -> {
                    // Warm emerald pentatonic chime
                    val chord = if (u < 0.45) 523.25 else 659.25
                    (sin(2.0 * PI * chord * t) * 0.34 + sin(2.0 * PI * chord * 1.25 * t) * 0.24 + sin(2.0 * PI * 987.77 * t) * 0.14) * env
                }
                AudioCue.THUNDER_WAVE -> {
                    // Crisp lightning snap + low discharge roll
                    val crack = (rng.nextDouble() * 2 - 1) * 0.38 * exp(-u * 6.0)
                    val zap = sin(2.0 * PI * (680.0 - u * 480.0) * t) * 0.30 * env
                    val low = sin(2.0 * PI * 85.0 * t) * 0.28 * env
                    crack + zap + low
                }
                AudioCue.PHOENIX_REVIVE -> {
                    // Rising fiery chord + warm ember flare
                    val f = 392.0 + u * 490.0
                    val flare = (rng.nextDouble() * 2 - 1) * 0.16 * env
                    (sin(2.0 * PI * f * t) * 0.34 + sin(2.0 * PI * f * 1.5 * t) * 0.24 + flare) * env
                }
                AudioCue.WORLD_TRANSITION -> {
                    // Gentle ethereal portal chime signaling seamless world shift
                    val note = when {
                        u < 0.33 -> 392.0
                        u < 0.66 -> 523.25
                        else -> 659.25
                    }
                    (sin(2.0 * PI * note * t) * 0.30 + sin(2.0 * PI * note * 2.0 * t) * 0.14) * sin(PI * u) * exp(-u * 1.6)
                }
                AudioCue.TRICK_COMPLETE -> {
                    val f = 440.0 + u * 420.0
                    (sin(2.0 * PI * f * t) * 0.38 + sin(2.0 * PI * f * 1.5 * t) * 0.22) * env
                }
                AudioCue.BOOST_START -> {
                    val f = 180.0 + u * 520.0
                    (sin(2.0 * PI * f * t) * 0.42 + (rng.nextDouble() * 2 - 1) * 0.14) * env
                }
                AudioCue.GLIDE_DEPLOY -> {
                    val f = 310.0 + sin(u * PI) * 130.0
                    (sin(2.0 * PI * f * t) * 0.30 + (rng.nextDouble() * 2 - 1) * 0.09) * env
                }
                AudioCue.OBSTACLE_SMASH -> {
                    (sin(2.0 * PI * (215.0 - u * 115.0) * t) * 0.44 + (rng.nextDouble() * 2 - 1) * 0.30) * exp(-u * 4.5)
                }
                AudioCue.CRASH -> {
                    (sin(2.0 * PI * (145.0 - u * 90.0) * t) * 0.52 + (rng.nextDouble() * 2 - 1) * 0.34) * exp(-u * 4.0)
                }
                AudioCue.MISSION_COMPLETE -> {
                    val chord = when {
                        u < 0.33 -> 440.0
                        u < 0.66 -> 554.37
                        else -> 659.25
                    }
                    (sin(2.0 * PI * chord * t) * 0.42 + sin(2.0 * PI * chord * 2.0 * t) * 0.20) * exp(-(u % 0.33) * 5.0)
                }
                AudioCue.UI_CLICK -> {
                    sin(2.0 * PI * 680.0 * t) * 0.30 * exp(-u * 8.5)
                }
                AudioCue.OWL_CALL -> {
                    // Gentle hollow two-note nocturnal owl hoot
                    val pulse = if (u < 0.35) sin(PI * (u / 0.35)) else if (u > 0.45) sin(PI * ((u - 0.45) / 0.55)) * 0.85 else 0.0
                    val f = if (u < 0.40) 410.0 - u * 45.0 else 360.0 - (u - 0.45) * 40.0
                    sin(2.0 * PI * f * t) * 0.36 * pulse
                }
                AudioCue.FOX_CALL -> {
                    // Light, short two-pulse distant fox yip
                    val pulse = when {
                        u < 0.34 -> sin(PI * (u / 0.34))
                        u in 0.48..0.88 -> sin(PI * ((u - 0.48) / 0.40)) * 0.80
                        else -> 0.0
                    }
                    val f = 760.0 + sin(PI * u * 2.0) * 180.0 - u * 90.0
                    (sin(2.0 * PI * f * t) * 0.26 + sin(2.0 * PI * f * 2.0 * t) * 0.10) * pulse
                }
                AudioCue.BIRD_FLUTTER -> {
                    // Soft rapid wing flutter rustle
                    val mod = 0.5 + 0.5 * sin(2.0 * PI * 18.0 * t)
                    (rng.nextDouble() * 2 - 1) * 0.24 * mod * env
                }
                AudioCue.WORLD_UNLOCKED -> {
                    // Warm ascending harmonic chime for single-run world unlocks
                    val chord = when {
                        u < 0.25 -> 523.25
                        u < 0.50 -> 659.25
                        u < 0.75 -> 783.99
                        else -> 1046.50
                    }
                    (sin(2.0 * PI * chord * t) * 0.36 + sin(2.0 * PI * chord * 1.5 * t) * 0.16) * exp(-(u % 0.25) * 4.5)
                }
                AudioCue.THUNDER_DISTANT -> {
                    // Low muffled distant thunder rumble (calm, never harsh)
                    val rumble = sin(2.0 * PI * 52.0 * t) * 0.34 + sin(2.0 * PI * 76.0 * t) * 0.22 + (rng.nextDouble() * 2 - 1) * 0.24
                    rumble * sin(PI * u.coerceIn(0.0, 1.0)) * exp(-u * 2.1)
                }
                AudioCue.EAGLE_CALL -> 0.0
                AudioCue.ROCKET_WARNING -> {
                    // Clear double bronze folklore alert chime before rocket launch
                    val pulse = if (u < 0.42) sin(PI * (u / 0.42)) else if (u > 0.54) sin(PI * ((u - 0.54) / 0.46)) else 0.0
                    val freq = if (u < 0.48) 740.0 else 987.77
                    (sin(2.0 * PI * freq * t) * 0.34 + sin(2.0 * PI * freq * 1.5 * t) * 0.14) * pulse
                }
                AudioCue.ROCKET_LAUNCH -> {
                    // Folklore firework whistle + crisp paper-tube ignition whoosh
                    val whistle = sin(2.0 * PI * (560.0 + u * 640.0) * t) * 0.26
                    val hiss = (rng.nextDouble() * 2 - 1) * 0.28
                    (whistle + hiss) * env
                }
                AudioCue.ROCKET_EXPLODE -> {
                    // Warm muffled firework pop + sparkling crackle decay
                    val thump = sin(2.0 * PI * (125.0 - u * 75.0) * t) * 0.46 * exp(-u * 5.2)
                    val crackle = (rng.nextDouble() * 2 - 1) * 0.30 * exp(-u * 3.8)
                    thump + crackle
                }
            }
            pcm[i] = (s.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
        }
        return pcm
    }

    private fun encodeWav(pcm: ShortArray, sampleRate: Int): ByteArray {
        val dataSize = pcm.size * 2
        val out = ByteArrayOutputStream(44 + dataSize)
        fun writeStr(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
        fun writeIntLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF)
            out.write((v shr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }
        writeStr("RIFF")
        writeIntLE(36 + dataSize)
        writeStr("WAVE")
        writeStr("fmt ")
        writeIntLE(16)
        writeShortLE(1)
        writeShortLE(1)
        writeIntLE(sampleRate)
        writeIntLE(sampleRate * 2)
        writeShortLE(2)
        writeShortLE(16)
        writeStr("data")
        writeIntLE(dataSize)
        for (sample in pcm) {
            writeShortLE(sample.toInt())
        }
        return out.toByteArray()
    }

    companion object {
        private const val SAMPLE_RATE = 22050
    }
}
