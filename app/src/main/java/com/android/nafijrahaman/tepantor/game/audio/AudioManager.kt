package com.android.nafijrahaman.tepantor.game.audio

import android.content.Context
import android.media.AudioManager as AndroidAudioManager
import com.android.nafijrahaman.tepantor.data.models.GameSettings
import com.android.nafijrahaman.tepantor.data.models.TimeOfDayPhase
import com.android.nafijrahaman.tepantor.data.models.WeatherType
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.AudioCue
import com.android.nafijrahaman.tepantor.game.RunPhase
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

/**
 * Centralized offline audio coordinator for TEPANTORER MATH.
 * Runs smooth crossfades on a lightweight 20 Hz daemon thread (never blocking UI or GL rendering),
 * respects Android audio focus, lifecycle pause/resume, and independent user volume channels.
 */
class AudioManager(context: Context) {

    private val appContext = context.applicationContext
    private val systemAudioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AndroidAudioManager

    private val musicController = MusicController(appContext)
    private val ambientController = AmbientAudioController(appContext)
    private val sfxController = SoundEffectController(appContext)

    private var fadeExecutor: ScheduledExecutorService? = null

    @Volatile
    private var initialized: Boolean = false

    @Volatile
    private var isAppForeground: Boolean = true

    @Volatile
    private var hasAudioFocus: Boolean = false

    @Volatile
    private var audioSettings: AudioSettings = AudioSettings()

    @Volatile
    private var currentEnvironment: AudioEnvironment = AudioEnvironment.MENU

    @Volatile
    private var currentStormIntensity: Float = 0f

    @Volatile
    var assetAvailability: Map<String, Boolean> = emptyMap()
        private set

    @Suppress("DEPRECATION")
    private val focusChangeListener = AndroidAudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AndroidAudioManager.AUDIOFOCUS_LOSS, AndroidAudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasAudioFocus = false
                musicController.pause()
                ambientController.pause()
            }
            AndroidAudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                if (isAppForeground) {
                    musicController.resume()
                    ambientController.resume()
                    recomputeTargets()
                }
            }
        }
    }

    fun initializeAsync() {
        if (initialized) return
        initialized = true
        val exec = Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "TepantorAudioMixer").apply { isDaemon = true }
        }
        fadeExecutor = exec
        // Brief startup delay lets the initial Compose + GLSurfaceView SurfaceSyncGroup commit cleanly
        exec.schedule(
            {
                runCatching {
                    sfxController.initialize()
                    val bgAvailable = musicController.initialize()
                    val ambientStatus = ambientController.initialize()
                    val status = LinkedHashMap<String, Boolean>()
                    status[AudioAssetRegistry.BACKGROUND_MUSIC] = bgAvailable
                    status.putAll(ambientStatus)
                    assetAvailability = status

                    recomputeTargets()
                    if (isAppForeground) {
                        requestFocus()
                    }
                }
            },
            250L,
            TimeUnit.MILLISECONDS
        )
        exec.scheduleAtFixedRate(
            {
                runCatching {
                    val active = isAppForeground && hasAudioFocus
                    musicController.updateFade(0.05f, active)
                    ambientController.update(0.05f, active)
                }
            },
            320L,
            50L,
            TimeUnit.MILLISECONDS
        )
    }

    fun applySettings(gameSettings: GameSettings) {
        audioSettings = AudioSettings.fromGameSettings(gameSettings)
        recomputeTargets()
    }

    fun updateGameContext(
        worldId: WorldId,
        timePhase: TimeOfDayPhase,
        weather: WeatherType,
        stormIntensity: Float,
        runPhase: RunPhase
    ) {
        val nextEnv = AudioContextResolver.resolveEnvironment(
            worldId = worldId,
            timePhase = timePhase,
            weather = weather,
            stormIntensity = stormIntensity,
            runPhase = runPhase
        )
        if (nextEnv != currentEnvironment || kotlin.math.abs(stormIntensity - currentStormIntensity) > 0.04f) {
            currentEnvironment = nextEnv
            currentStormIntensity = stormIntensity
            recomputeTargets()
        }
    }

    fun playCue(cue: AudioCue) {
        if (!isAppForeground) return
        if (cue == AudioCue.EAGLE_CALL) {
            ambientController.playEagleCallIfAvailable(audioSettings)
            return
        }
        if (cue == AudioCue.FOX_CALL) {
            if (!ambientController.playFoxCallIfAvailable(audioSettings)) {
                sfxController.play(cue, audioSettings)
            }
            return
        }
        sfxController.play(cue, audioSettings)
    }

    fun onPause() {
        isAppForeground = false
        val exec = fadeExecutor
        if (exec != null && !exec.isShutdown) {
            exec.execute {
                runCatching {
                    musicController.pause()
                    ambientController.pause()
                    sfxController.pause()
                    abandonFocus()
                }
            }
        } else {
            musicController.pause()
            ambientController.pause()
            sfxController.pause()
            abandonFocus()
        }
    }

    fun onResume() {
        isAppForeground = true
        val exec = fadeExecutor
        if (exec != null && !exec.isShutdown) {
            exec.execute {
                runCatching {
                    sfxController.resume()
                    musicController.resume()
                    ambientController.resume()
                    requestFocus()
                    recomputeTargets()
                }
            }
        } else {
            sfxController.resume()
            musicController.resume()
            ambientController.resume()
            requestFocus()
            recomputeTargets()
        }
    }

    fun release() {
        onPause()
        runCatching { fadeExecutor?.shutdownNow() }
        fadeExecutor = null
        musicController.release()
        ambientController.release()
        sfxController.release()
    }

    private fun recomputeTargets() {
        val profile = AudioContextResolver.mixProfileFor(currentEnvironment, currentStormIntensity)
        val settings = audioSettings
        musicController.setTargetGain(settings.effectiveMusicGain() * profile.musicDucking)
        ambientController.applyMix(profile, settings)
    }

    @Suppress("DEPRECATION")
    private fun requestFocus() {
        if (!hasAudioFocus) {
            val res = systemAudioManager?.requestAudioFocus(
                focusChangeListener,
                AndroidAudioManager.STREAM_MUSIC,
                AndroidAudioManager.AUDIOFOCUS_GAIN
            )
            hasAudioFocus = (res == AndroidAudioManager.AUDIOFOCUS_REQUEST_GRANTED)
        }
    }

    @Suppress("DEPRECATION")
    private fun abandonFocus() {
        if (hasAudioFocus) {
            runCatching { systemAudioManager?.abandonAudioFocus(focusChangeListener) }
            hasAudioFocus = false
        }
    }
}
