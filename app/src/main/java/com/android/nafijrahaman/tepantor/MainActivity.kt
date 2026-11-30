package com.android.nafijrahaman.tepantor

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.nafijrahaman.tepantor.data.models.AppLanguage
import com.android.nafijrahaman.tepantor.data.models.GameSettings
import com.android.nafijrahaman.tepantor.data.models.WorldCatalog
import com.android.nafijrahaman.tepantor.game.GameSurfaceView
import com.android.nafijrahaman.tepantor.game.RunPhase
import com.android.nafijrahaman.tepantor.ui.screens.GameplayHudOverlay
import com.android.nafijrahaman.tepantor.ui.screens.MainMenuScreen
import com.android.nafijrahaman.tepantor.ui.screens.PauseOverlay
import com.android.nafijrahaman.tepantor.ui.screens.ProgressScreen
import com.android.nafijrahaman.tepantor.ui.screens.RunResultOverlay
import com.android.nafijrahaman.tepantor.ui.screens.SettingsScreen
import com.android.nafijrahaman.tepantor.ui.screens.StoryMissionsScreen
import com.android.nafijrahaman.tepantor.ui.screens.WorldSelectionScreen
import com.android.nafijrahaman.tepantor.ui.theme.TepantorTheme
import com.android.nafijrahaman.tepantor.ui.viewmodel.AppScreen
import com.android.nafijrahaman.tepantor.ui.viewmodel.TepantorViewModel
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: TepantorViewModel by viewModels()
    private var gameSurfaceView: GameSurfaceView? = null
    private var glSurfacePaused: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val surfaceView = GameSurfaceView(
            context = this,
            engine = viewModel.gameEngine,
            onHudSnapshot = { snapshot -> viewModel.onHudSnapshotFromGl(snapshot) }
        )
        gameSurfaceView = surfaceView

        setContent {
            TepantorTheme {
                TepantorRootHost(
                    viewModel = viewModel,
                    surfaceView = surfaceView
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            configureImmersiveLandscapeWindow()
        }
    }

    private fun configureImmersiveLandscapeWindow() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onResume() {
        super.onResume()
        if (glSurfacePaused) {
            gameSurfaceView?.onResume()
            glSurfacePaused = false
        }
        viewModel.onAppResume()
    }

    override fun onPause() {
        viewModel.onAppPause()
        gameSurfaceView?.onPause()
        glSurfacePaused = true
        super.onPause()
    }

    override fun onDestroy() {
        gameSurfaceView?.queueEvent {
            gameSurfaceView?.gameRenderer?.release()
        }
        gameSurfaceView = null
        super.onDestroy()
    }
}

private fun createLocalizedContext(base: Context, language: AppLanguage): Context {
    val locale = Locale(language.localeTag)
    val config = Configuration(base.resources.configuration)
    config.setLocale(locale)
    return base.createConfigurationContext(config)
}

/**
 * Root host intentionally avoids collecting the 20 Hz HUD StateFlow directly so
 * AndroidView(surfaceView) is never recomposed during active gameplay — minimizing UI-thread
 * contention and touch input latency.
 */
@Composable
private fun TepantorRootHost(
    viewModel: TepantorViewModel,
    surfaceView: GameSurfaceView
) {
    val screen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val baseContext = LocalContext.current
    val localizedContext = remember(baseContext, settings.language) {
        createLocalizedContext(baseContext, settings.language)
    }

    LaunchedEffect(screen) {
        if (screen != AppScreen.GAMEPLAY) {
            surfaceView.touchInputEnabled = false
        }
    }

    CompositionLocalProvider(LocalContext provides localizedContext) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Persistent hardware-accelerated OpenGL ES 2.0 game surface (isolated from 20 Hz HUD)
            AndroidView(
                factory = { surfaceView },
                modifier = Modifier.fillMaxSize()
            )

            when (screen) {
                AppScreen.MAIN_MENU -> {
                    MainMenuScreen(
                        progress = progress,
                        language = settings.language,
                        onPlayEndless = { viewModel.startEndlessJourney() },
                        onOpenStory = { viewModel.openStoryScreen() },
                        onOpenWorlds = { viewModel.openWorldsScreen() },
                        onOpenProgress = { viewModel.openProgressScreen() },
                        onOpenSettings = { viewModel.openSettingsScreen(fromGameplayPause = false) }
                    )
                }

                AppScreen.GAMEPLAY -> {
                    GameplayOverlayHost(
                        viewModel = viewModel,
                        settings = settings,
                        surfaceView = surfaceView
                    )
                }

                AppScreen.WORLDS -> {
                    WorldSelectionScreen(
                        progress = progress,
                        language = settings.language,
                        onSelectWorld = { viewModel.selectWorld(it) },
                        onPlayWorld = { viewModel.startEndlessJourney(it) },
                        onBack = { viewModel.closeSubScreen() }
                    )
                }

                AppScreen.STORY -> {
                    StoryMissionsScreen(
                        progress = progress,
                        language = settings.language,
                        onStartMission = { viewModel.startStoryMission(it) },
                        onBack = { viewModel.closeSubScreen() }
                    )
                }

                AppScreen.PROGRESS -> {
                    ProgressScreen(
                        progress = progress,
                        language = settings.language,
                        onBack = { viewModel.closeSubScreen() }
                    )
                }

                AppScreen.SETTINGS -> {
                    SettingsScreen(
                        settings = settings,
                        onLanguageChange = { viewModel.updateLanguage(it) },
                        onQualityChange = { viewModel.updateGraphicsQuality(it) },
                        onControlModeChange = { viewModel.updateControlMode(it) },
                        onMasterVolumeChange = { viewModel.updateMasterVolume(it) },
                        onMusicVolumeChange = { viewModel.updateMusicVolume(it) },
                        onAmbienceVolumeChange = { viewModel.updateAmbienceVolume(it) },
                        onWildlifeVolumeChange = { viewModel.updateWildlifeVolume(it) },
                        onWeatherVolumeChange = { viewModel.updateWeatherVolume(it) },
                        onSfxVolumeChange = { viewModel.updateSfxVolume(it) },
                        onMuteChange = { viewModel.toggleMute(it) },
                        onReducedMotionChange = { viewModel.toggleReducedMotion(it) },
                        onHighContrastHudChange = { viewModel.toggleHighContrastHud(it) },
                        onControlHintsChange = { viewModel.toggleControlHints(it) },
                        onResetProgress = { viewModel.resetProgress() },
                        onBack = { viewModel.closeSubScreen() }
                    )
                }
            }
        }
    }
}

/**
 * Isolated gameplay overlay scope: collects the 20 Hz HUD snapshot without triggering
 * recompositions of the sibling GLSurfaceView host.
 */
@Composable
private fun GameplayOverlayHost(
    viewModel: TepantorViewModel,
    settings: GameSettings,
    surfaceView: GameSurfaceView
) {
    val hud by viewModel.hud.collectAsStateWithLifecycle()
    val lastRun by viewModel.lastRun.collectAsStateWithLifecycle()

    val isActivelyPlaying = hud.runPhase == RunPhase.PLAYING
    LaunchedEffect(isActivelyPlaying) {
        surfaceView.touchInputEnabled = isActivelyPlaying
    }

    BackHandler {
        when (hud.runPhase) {
            RunPhase.PLAYING -> viewModel.pauseGame()
            RunPhase.PAUSED -> viewModel.resumeGame()
            else -> viewModel.returnToMainMenu()
        }
    }

    GameplayHudOverlay(
        hud = hud,
        settings = settings,
        onPause = { viewModel.pauseGame() },
        onBoostTap = { viewModel.triggerBoostFromHud() }
    )

    if (hud.runPhase == RunPhase.PAUSED) {
        val worldName = WorldCatalog.byId(hud.worldId).displayName(settings.language)
        PauseOverlay(
            worldName = worldName,
            score = hud.score,
            distanceMeters = hud.distanceMeters,
            language = settings.language,
            onResume = { viewModel.resumeGame() },
            onRestart = { viewModel.restartCurrentRun() },
            onSettings = { viewModel.openSettingsScreen(fromGameplayPause = true) },
            onMainMenu = { viewModel.returnToMainMenu() }
        )
    }

    val finishedBanner = lastRun
    if ((hud.runPhase == RunPhase.GAME_OVER || hud.runPhase == RunPhase.MISSION_COMPLETE) && finishedBanner != null) {
        RunResultOverlay(
            banner = finishedBanner,
            language = settings.language,
            canContinueNextMission = viewModel.canContinueNextMission(),
            onRetry = { viewModel.restartCurrentRun() },
            onContinue = { viewModel.continueNextMission() },
            onMainMenu = { viewModel.returnToMainMenu() }
        )
    }
}
