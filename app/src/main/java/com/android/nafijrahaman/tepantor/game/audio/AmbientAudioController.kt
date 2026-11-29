package com.android.nafijrahaman.tepantor.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager as AndroidAudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Build
import android.util.Log
import java.io.BufferedInputStream
import java.io.InputStream
import kotlin.math.min
import kotlin.random.Random

/**
 * Context-aware environmental & atmospheric audio controller.
 * Smoothly crossfades looping natural layers (wind, forest birds, night insects, storm),
 * schedules rare distant wolf calls exclusively in mysterious/night forest environments,
 * and supports an optional asset-ready eagle call (`audio/eagle-call.wav`) without ever
 * substituting wolf or jungle bird audio if the asset is absent.
 *
 * Automatically inspects WAV headers before passing assets to Android's native MediaPlayer:
 * standard 16-bit PCM uses MediaPlayer directly, while WAVE_FORMAT_EXTENSIBLE / 24-bit PCM
 * / 32-bit float WAV assets (such as birds-in-the-jungle.wav) stream cleanly through an
 * AudioTrack PCM16 decoder so MediaPlayerNative never emits error (1, -2147483648).
 */
class AmbientAudioController(private val context: Context) {

    internal data class WavInfo(
        val formatTag: Int,
        val subFormatTag: Int,
        val channels: Int,
        val sampleRate: Int,
        val bitsPerSample: Int,
        val dataOffset: Long,
        val dataSize: Long
    ) {
        val effectiveFormat: Int get() = if (formatTag == 0xFFFE) subFormatTag else formatTag
        val isMediaPlayerSafePcm16: Boolean
            get() = formatTag == 1 && bitsPerSample == 16 && (channels == 1 || channels == 2)
        val isStreamDecodable: Boolean
            get() = (channels == 1 || channels == 2) &&
                sampleRate in 8000..96000 &&
                dataSize > 0L &&
                ((effectiveFormat == 1 && (bitsPerSample == 16 || bitsPerSample == 24)) ||
                    (effectiveFormat == 3 && bitsPerSample == 32))
    }

    /**
     * Streaming AudioTrack looper for 24-bit / WAVE_FORMAT_EXTENSIBLE / 32-bit float WAV files
     * that Android's Stagefright MediaPlayer rejects. Zero CPU usage while volume is silent/paused.
     */
    private class StreamingWavLooper(
        private val context: Context,
        private val assetPath: String,
        private val info: WavInfo
    ) {
        private val stateLock = Any()
        private var track: AudioTrack? = null
        private var worker: Thread? = null

        @Volatile
        private var released: Boolean = false

        @Volatile
        private var playing: Boolean = false

        @Volatile
        private var volume: Float = 0f

        fun prepare(): Boolean = synchronized(stateLock) {
            if (!info.isStreamDecodable) return false
            val channelMask = if (info.channels == 1) {
                AudioFormat.CHANNEL_OUT_MONO
            } else {
                AudioFormat.CHANNEL_OUT_STEREO
            }
            val minBuf = AudioTrack.getMinBufferSize(
                info.sampleRate,
                channelMask,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) return false
            val bufSize = (minBuf * 2).coerceAtLeast(16384)
            return runCatching {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setSampleRate(info.sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(channelMask)
                    .build()
                val at = AudioTrack(
                    attrs,
                    format,
                    bufSize,
                    AudioTrack.MODE_STREAM,
                    AndroidAudioManager.AUDIO_SESSION_ID_GENERATE
                )
                applyTrackVolume(at, 0f)
                track = at
                true
            }.getOrElse {
                Log.w(TAG, "Failed to init StreamingWavLooper for $assetPath", it)
                false
            }
        }

        fun setVolumeAndActive(vol: Float, shouldPlay: Boolean) {
            val clamped = vol.coerceIn(0f, 1f)
            volume = clamped
            synchronized(stateLock) {
                if (released) return
                val at = track ?: return
                runCatching { applyTrackVolume(at, clamped) }
                if (shouldPlay && !playing) {
                    playing = true
                    runCatching { at.play() }
                    ensureWorkerRunningLocked()
                } else if (!shouldPlay && playing) {
                    playing = false
                    runCatching {
                        if (at.playState == AudioTrack.PLAYSTATE_PLAYING) at.pause()
                    }
                }
            }
        }

        fun pause() {
            setVolumeAndActive(volume, shouldPlay = false)
        }

        fun release() {
            val t: Thread?
            synchronized(stateLock) {
                released = true
                playing = false
                t = worker
                worker = null
                runCatching {
                    track?.pause()
                    track?.flush()
                    track?.release()
                }
                track = null
            }
            t?.interrupt()
        }

        private fun ensureWorkerRunningLocked() {
            if (worker?.isAlive == true) return
            val thread = Thread({ streamLoop() }, "TepantorWav-${assetPath.substringAfterLast('/')}")
            thread.isDaemon = true
            worker = thread
            thread.start()
        }

        private fun streamLoop() {
            val bytesPerSample = info.bitsPerSample / 8
            val frameBytes = bytesPerSample * info.channels
            val framesPerChunk = 1024
            val rawBuf = ByteArray(frameBytes * framesPerChunk)
            val pcm16Buf = ByteArray(2 * info.channels * framesPerChunk)

            while (!released) {
                if (!playing) {
                    try {
                        Thread.sleep(60L)
                    } catch (_: InterruptedException) {
                        if (released) break
                    }
                    continue
                }

                val openResult = runCatching { BufferedInputStream(context.assets.open(assetPath), 16384) }
                val stream = openResult.getOrNull() ?: break
                try {
                    if (!skipFully(stream, info.dataOffset)) break
                    var remaining = info.dataSize
                    while (!released && remaining > 0L) {
                        if (!playing) {
                            try {
                                Thread.sleep(60L)
                            } catch (_: InterruptedException) {
                                if (released) break
                            }
                            continue
                        }
                        val maxToRead = min(rawBuf.size.toLong(), remaining).toInt()
                        val alignedToRead = (maxToRead / frameBytes) * frameBytes
                        if (alignedToRead <= 0) break
                        val read = readExactOrEof(stream, rawBuf, alignedToRead)
                        val validBytes = (read / frameBytes) * frameBytes
                        if (validBytes <= 0) break
                        remaining -= validBytes

                        val outBytes = convertToPcm16Le(rawBuf, validBytes, pcm16Buf)
                        val at = synchronized(stateLock) { if (released) null else track } ?: break
                        if (playing && outBytes > 0) {
                            val written = runCatching { at.write(pcm16Buf, 0, outBytes) }.getOrDefault(-1)
                            if (written < 0) {
                                Thread.sleep(50L)
                            }
                        }
                    }
                } catch (_: InterruptedException) {
                    if (released) break
                } catch (e: Throwable) {
                    Log.w(TAG, "StreamingWavLooper error for $assetPath", e)
                    try {
                        Thread.sleep(150L)
                    } catch (_: InterruptedException) {
                        break
                    }
                } finally {
                    runCatching { stream.close() }
                }
            }
        }

        private fun convertToPcm16Le(src: ByteArray, srcLen: Int, dst: ByteArray): Int {
            var outIdx = 0
            when {
                info.effectiveFormat == 1 && info.bitsPerSample == 24 -> {
                    // 24-bit signed little-endian PCM: bytes [lsb, mid, msb] -> top 16 bits [mid, msb]
                    var i = 0
                    while (i + 2 < srcLen) {
                        dst[outIdx++] = src[i + 1]
                        dst[outIdx++] = src[i + 2]
                        i += 3
                    }
                }
                info.effectiveFormat == 1 && info.bitsPerSample == 16 -> {
                    System.arraycopy(src, 0, dst, 0, srcLen)
                    outIdx = srcLen
                }
                info.effectiveFormat == 3 && info.bitsPerSample == 32 -> {
                    // 32-bit IEEE float little-endian -> signed 16-bit little-endian PCM
                    var i = 0
                    while (i + 3 < srcLen) {
                        val bits = (src[i].toInt() and 0xFF) or
                            ((src[i + 1].toInt() and 0xFF) shl 8) or
                            ((src[i + 2].toInt() and 0xFF) shl 16) or
                            ((src[i + 3].toInt() and 0xFF) shl 24)
                        val f = Float.fromBits(bits).coerceIn(-1f, 1f)
                        val s = (f * 32767f).toInt().coerceIn(-32768, 32767)
                        dst[outIdx++] = (s and 0xFF).toByte()
                        dst[outIdx++] = ((s ushr 8) and 0xFF).toByte()
                        i += 4
                    }
                }
            }
            return outIdx
        }

        private fun applyTrackVolume(at: AudioTrack, vol: Float) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                at.setVolume(vol)
            } else {
                @Suppress("DEPRECATION")
                at.setStereoVolume(vol, vol)
            }
        }
    }

    private class LoopingLayer(val assetPath: String) {
        private val lock = Any()
        var player: MediaPlayer? = null
        var wavLooper: StreamingWavLooper? = null
        var available: Boolean = false
        var currentGain: Float = 0f

        @Volatile
        var targetGain: Float = 0f

        fun prepare(context: Context): Boolean = synchronized(lock) {
            val wavInfo = if (assetPath.endsWith(".wav", ignoreCase = true)) {
                inspectWavAsset(context, assetPath)
            } else {
                null
            }

            // Route non-standard WAV formats (e.g. 24-bit WAVE_FORMAT_EXTENSIBLE) to StreamingWavLooper
            // so Android's MediaPlayerNative never sees an unsupported WAV container and never logs error (1, -2147483648).
            if (wavInfo != null && !wavInfo.isMediaPlayerSafePcm16) {
                if (wavInfo.isStreamDecodable) {
                    val looper = StreamingWavLooper(context, assetPath, wavInfo)
                    available = looper.prepare()
                    if (available) {
                        wavLooper = looper
                        Log.i(TAG, "Prepared StreamingWavLooper for ${wavInfo.bitsPerSample}-bit WAV: $assetPath")
                        return@synchronized true
                    }
                }
                available = false
                Log.w(TAG, "Unsupported WAV format for $assetPath (tag=${wavInfo.formatTag}, bits=${wavInfo.bitsPerSample})")
                return@synchronized false
            }

            var createdMp: MediaPlayer? = null
            available = runCatching {
                context.assets.openFd(assetPath).use { afd ->
                    val mp = MediaPlayer()
                    createdMp = mp
                    mp.setOnErrorListener { failed, what, extra ->
                        Log.w(TAG, "MediaPlayer error on $assetPath ($what, $extra); disabling layer safely")
                        synchronized(lock) {
                            runCatching {
                                failed.reset()
                                failed.release()
                            }
                            if (player === failed) {
                                player = null
                                available = false
                            }
                        }
                        true
                    }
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
            }.getOrElse {
                runCatching {
                    createdMp?.reset()
                    createdMp?.release()
                }
                false
            }
            if (!available) {
                Log.i(TAG, "Ambient asset not bundled or unavailable: $assetPath")
            }
            available
        }

        fun updateFade(dt: Float, allowPlayback: Boolean) {
            synchronized(lock) {
                if (!available) return
                val desired = if (allowPlayback) targetGain else 0f
                val rate = if (desired > currentGain) 0.75f else 1.25f
                currentGain += (desired - currentGain) * (dt * rate).coerceIn(0f, 1f)
                if (currentGain < 0.002f && desired == 0f) currentGain = 0f

                val looper = wavLooper
                if (looper != null) {
                    looper.setVolumeAndActive(currentGain, allowPlayback && currentGain > 0.004f)
                    return
                }

                val mp = player ?: return
                runCatching {
                    mp.setVolume(currentGain, currentGain)
                    if (allowPlayback && currentGain > 0.004f) {
                        if (!mp.isPlaying) mp.start()
                    } else if (mp.isPlaying && currentGain <= 0.004f) {
                        mp.pause()
                    }
                }
            }
        }

        fun pause() {
            synchronized(lock) {
                wavLooper?.pause()
                runCatching { player?.let { if (it.isPlaying) it.pause() } }
            }
        }

        fun release() {
            synchronized(lock) {
                wavLooper?.release()
                wavLooper = null
                runCatching {
                    player?.reset()
                    player?.release()
                }
                player = null
                available = false
            }
        }
    }

    private val windLayer = LoopingLayer(AudioAssetRegistry.WIND_LOOP)
    private val birdsLayer = LoopingLayer(AudioAssetRegistry.BIRDS_LOOP)
    private val nightInsectsLayer = LoopingLayer(AudioAssetRegistry.NIGHT_INSECTS_LOOP)
    private val stormLayer = LoopingLayer(AudioAssetRegistry.STORM_LOOP)

    private val oneShotLock = Any()

    // Rare non-looping wolf layer strictly limited to MYSTERIOUS_FOREST / FOREST_NIGHT
    private var wolfPlayer: MediaPlayer? = null
    private var wolfAvailable: Boolean = false
    @Volatile
    private var wolvesAllowed: Boolean = false
    @Volatile
    private var wolfTargetVolume: Float = 0f
    private var wolfCooldownSeconds: Float = 42f
    private val rng = Random(7019)

    // Optional asset-ready eagle call player (silently skipped if assets/audio/eagle-call.wav is absent)
    private var eagleCallPlayer: MediaPlayer? = null
    private var eagleCallAvailable: Boolean = false

    @Volatile
    private var isPaused: Boolean = false

    fun initialize(): Map<String, Boolean> {
        val map = linkedMapOf<String, Boolean>()
        map[windLayer.assetPath] = windLayer.prepare(context)
        map[birdsLayer.assetPath] = birdsLayer.prepare(context)
        map[nightInsectsLayer.assetPath] = nightInsectsLayer.prepare(context)
        map[stormLayer.assetPath] = stormLayer.prepare(context)
        synchronized(oneShotLock) {
            wolfAvailable = prepareOneShot(AudioAssetRegistry.WOLVES_OCCASIONAL) { wolfPlayer = it }
            map[AudioAssetRegistry.WOLVES_OCCASIONAL] = wolfAvailable
            eagleCallAvailable = prepareOneShot(AudioAssetRegistry.EAGLE_CALL_OPTIONAL) { eagleCallPlayer = it }
            map[AudioAssetRegistry.EAGLE_CALL_OPTIONAL] = eagleCallAvailable
        }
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
            synchronized(oneShotLock) { stopOneShotIfPlaying(wolfPlayer) }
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
        synchronized(oneShotLock) {
            val ep = eagleCallPlayer ?: return
            runCatching {
                if (!ep.isPlaying) {
                    ep.seekTo(0)
                    ep.setVolume(gain, gain)
                    ep.start()
                }
            }
        }
    }

    fun update(dt: Float, foregroundWithFocus: Boolean) {
        val active = foregroundWithFocus && !isPaused
        windLayer.updateFade(dt, active)
        birdsLayer.updateFade(dt, active)
        nightInsectsLayer.updateFade(dt, active)
        stormLayer.updateFade(dt, active)

        synchronized(oneShotLock) {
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
    }

    fun pause() {
        isPaused = true
        windLayer.pause()
        birdsLayer.pause()
        nightInsectsLayer.pause()
        stormLayer.pause()
        synchronized(oneShotLock) {
            stopOneShotIfPlaying(wolfPlayer)
            stopOneShotIfPlaying(eagleCallPlayer)
        }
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
        synchronized(oneShotLock) {
            runCatching {
                wolfPlayer?.reset()
                wolfPlayer?.release()
            }
            wolfPlayer = null
            wolfAvailable = false
            runCatching {
                eagleCallPlayer?.reset()
                eagleCallPlayer?.release()
            }
            eagleCallPlayer = null
            eagleCallAvailable = false
        }
    }

    private fun prepareOneShot(assetPath: String, assign: (MediaPlayer?) -> Unit): Boolean {
        if (assetPath.endsWith(".wav", ignoreCase = true)) {
            val wavInfo = inspectWavAsset(context, assetPath)
            if (wavInfo != null && !wavInfo.isMediaPlayerSafePcm16) {
                Log.w(TAG, "Skipping MediaPlayer for non-PCM16 one-shot WAV: $assetPath")
                return false
            }
        }
        var createdMp: MediaPlayer? = null
        val ok = runCatching {
            context.assets.openFd(assetPath).use { afd ->
                val mp = MediaPlayer()
                createdMp = mp
                mp.setOnErrorListener { failed, what, extra ->
                    Log.w(TAG, "One-shot MediaPlayer error on $assetPath ($what, $extra)")
                    synchronized(oneShotLock) {
                        runCatching {
                            failed.reset()
                            failed.release()
                        }
                        assign(null)
                    }
                    true
                }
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
        }.getOrElse {
            runCatching {
                createdMp?.reset()
                createdMp?.release()
            }
            false
        }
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

        internal fun inspectWavAsset(context: Context, assetPath: String): WavInfo? {
            return runCatching {
                context.assets.open(assetPath).use { input ->
                    parseWavHeader(BufferedInputStream(input, 4096))
                }
            }.getOrNull()
        }

        internal fun parseWavHeader(input: InputStream): WavInfo? {
            val riffHeader = ByteArray(12)
            if (readExactOrEof(input, riffHeader, 12) < 12) return null
            if (riffHeader[0] != 'R'.code.toByte() || riffHeader[1] != 'I'.code.toByte() ||
                riffHeader[2] != 'F'.code.toByte() || riffHeader[3] != 'F'.code.toByte() ||
                riffHeader[8] != 'W'.code.toByte() || riffHeader[9] != 'A'.code.toByte() ||
                riffHeader[10] != 'V'.code.toByte() || riffHeader[11] != 'E'.code.toByte()
            ) {
                return null
            }

            var pos = 12L
            var formatTag = -1
            var subFormatTag = -1
            var channels = 0
            var sampleRate = 0
            var bitsPerSample = 0
            var dataOffset = -1L
            var dataSize = 0L

            val chunkHdr = ByteArray(8)
            var chunksScanned = 0
            while (chunksScanned < 32) {
                chunksScanned++
                if (readExactOrEof(input, chunkHdr, 8) < 8) break
                pos += 8L
                val id = String(chunkHdr, 0, 4, Charsets.US_ASCII)
                val size = readUInt32Le(chunkHdr, 4)
                val paddedSize = size + (size and 1L)

                if (id == "fmt " && size >= 16L) {
                    val fmtLen = min(size, 64L).toInt()
                    val fmt = ByteArray(fmtLen)
                    if (readExactOrEof(input, fmt, fmtLen) < 16) return null
                    formatTag = readUInt16Le(fmt, 0)
                    channels = readUInt16Le(fmt, 2)
                    sampleRate = readUInt32Le(fmt, 4).toInt()
                    bitsPerSample = readUInt16Le(fmt, 14)
                    if (formatTag == 0xFFFE && fmtLen >= 26) {
                        subFormatTag = readUInt16Le(fmt, 24)
                    } else {
                        subFormatTag = formatTag
                    }
                    val rest = paddedSize - fmtLen
                    if (rest > 0L && !skipFully(input, rest)) break
                    pos += paddedSize
                } else if (id == "data") {
                    dataOffset = pos
                    dataSize = size
                    break
                } else {
                    if (paddedSize > 0L && !skipFully(input, paddedSize)) break
                    pos += paddedSize
                }
            }

            if (formatTag < 0 || dataOffset < 0L) return null
            return WavInfo(
                formatTag = formatTag,
                subFormatTag = subFormatTag,
                channels = channels,
                sampleRate = sampleRate,
                bitsPerSample = bitsPerSample,
                dataOffset = dataOffset,
                dataSize = dataSize
            )
        }

        private fun readUInt16Le(buf: ByteArray, offset: Int): Int {
            return (buf[offset].toInt() and 0xFF) or
                ((buf[offset + 1].toInt() and 0xFF) shl 8)
        }

        private fun readUInt32Le(buf: ByteArray, offset: Int): Long {
            return (buf[offset].toLong() and 0xFFL) or
                ((buf[offset + 1].toLong() and 0xFFL) shl 8) or
                ((buf[offset + 2].toLong() and 0xFFL) shl 16) or
                ((buf[offset + 3].toLong() and 0xFFL) shl 24)
        }

        private fun readExactOrEof(input: InputStream, buf: ByteArray, len: Int): Int {
            var total = 0
            while (total < len) {
                val n = input.read(buf, total, len - total)
                if (n <= 0) break
                total += n
            }
            return total
        }

        private fun skipFully(input: InputStream, bytes: Long): Boolean {
            var remaining = bytes
            while (remaining > 0L) {
                val skipped = input.skip(remaining)
                if (skipped > 0L) {
                    remaining -= skipped
                } else {
                    if (input.read() < 0) return false
                    remaining -= 1L
                }
            }
            return true
        }
    }
}
