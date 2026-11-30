package com.android.nafijrahaman.tepantor.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.android.nafijrahaman.tepantor.data.local.AtomicJsonStore
import com.android.nafijrahaman.tepantor.data.models.AppLanguage
import com.android.nafijrahaman.tepantor.data.models.ControlMode
import com.android.nafijrahaman.tepantor.data.models.GameMode
import com.android.nafijrahaman.tepantor.data.models.GameSettings
import com.android.nafijrahaman.tepantor.data.models.GraphicsQuality
import com.android.nafijrahaman.tepantor.data.models.MissionCatalog
import com.android.nafijrahaman.tepantor.data.models.PlayerProgress
import com.android.nafijrahaman.tepantor.data.models.RunUnlockSummary
import com.android.nafijrahaman.tepantor.data.models.StoryMission
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.data.repository.TepantorRepository
import com.android.nafijrahaman.tepantor.game.AudioCue
import com.android.nafijrahaman.tepantor.game.GameEngine
import com.android.nafijrahaman.tepantor.game.HudSnapshot
import com.android.nafijrahaman.tepantor.game.RunPhase
import com.android.nafijrahaman.tepantor.game.RunResult
import com.android.nafijrahaman.tepantor.game.audio.AudioManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppScreen {
    MAIN_MENU,
    GAMEPLAY,
    WORLDS,
    STORY,
    PROGRESS,
    SETTINGS
}

data class LastRunBanner(
    val result: RunResult,
    val unlocks: RunUnlockSummary
)

class TepantorViewModel(application: Application) : AndroidViewModel(application) {

    private val store = AtomicJsonStore(application.filesDir)
    val repository = TepantorRepository(store)
    val audioManager = AudioManager(application.applicationContext)

    val progress: StateFlow<PlayerProgress> = repository.progress
    val settings: StateFlow<GameSettings> = repository.settings

    private val _currentScreen = MutableStateFlow(AppScreen.MAIN_MENU)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private var screenBeforeSettings: AppScreen = AppScreen.MAIN_MENU

    private val _hud = MutableStateFlow(HudSnapshot())
    val hud: StateFlow<HudSnapshot> = _hud.asStateFlow()

    private val _lastRun = MutableStateFlow<LastRunBanner?>(null)
    val lastRun: StateFlow<LastRunBanner?> = _lastRun.asStateFlow()

    private var activeMission: StoryMission? = null
    private var activeMode: GameMode = GameMode.ENDLESS
    private val runLock = Any()
    private val worldsUnlockedLiveThisRun = mutableSetOf<WorldId>()

    val gameEngine: GameEngine = GameEngine(
        onAudioCue = { cue -> audioManager.playCue(cue) },
        onAudioContextChanged = { worldId, timePhase, weather, stormIntensity, runPhase ->
            audioManager.updateGameContext(worldId, timePhase, weather, stormIntensity, runPhase)
        },
        onFirstJumpPerformed = { markTutorialCompleted() },
        onDistanceMilestoneReached = { distMeters -> handleLiveDistanceMilestone(distMeters) },
        unlockedWorldsProvider = { progress.value.unlockedWorldIds },
        onRunEnded = { result -> handleRunEnded(result) }
    )

    init {
        val initialSettings = repository.settings.value
        val initialProgress = repository.progress.value
        gameEngine.applySettings(initialSettings)
        gameEngine.startAttractMode(initialProgress.selectedWorldId)
        audioManager.applySettings(initialSettings)
        audioManager.initializeAsync()
    }

    fun onHudSnapshotFromGl(snapshot: HudSnapshot) {
        _hud.value = snapshot
    }

    fun playUiClick() {
        audioManager.playCue(AudioCue.UI_CLICK)
    }

    fun startEndlessJourney(worldId: WorldId = progress.value.selectedWorldId) {
        playUiClick()
        val chosen = if (progress.value.isWorldUnlocked(worldId)) worldId else WorldId.GOLDEN_DUNES
        repository.selectWorld(chosen)
        activeMission = null
        activeMode = GameMode.ENDLESS
        synchronized(runLock) { worldsUnlockedLiveThisRun.clear() }
        _lastRun.value = null
        gameEngine.startRun(
            worldId = chosen,
            mode = GameMode.ENDLESS,
            mission = null,
            abilities = progress.value.unlockedAbilities
        )
        _hud.value = gameEngine.snapshotHud(60)
        _currentScreen.value = AppScreen.GAMEPLAY
    }

    fun startStoryMission(mission: StoryMission) {
        playUiClick()
        if (!progress.value.isWorldUnlocked(mission.worldId)) return
        repository.selectWorld(mission.worldId)
        activeMission = mission
        activeMode = GameMode.STORY_MISSION
        synchronized(runLock) { worldsUnlockedLiveThisRun.clear() }
        _lastRun.value = null
        gameEngine.startRun(
            worldId = mission.worldId,
            mode = GameMode.STORY_MISSION,
            mission = mission,
            abilities = progress.value.unlockedAbilities
        )
        _hud.value = gameEngine.snapshotHud(60)
        _currentScreen.value = AppScreen.GAMEPLAY
    }

    fun restartCurrentRun() {
        playUiClick()
        val mission = activeMission
        if (activeMode == GameMode.STORY_MISSION && mission != null) {
            startStoryMission(mission)
        } else {
            startEndlessJourney(progress.value.selectedWorldId)
        }
    }

    fun continueNextMission() {
        val next = MissionCatalog.nextMissionAfter(activeMission?.id)
        if (next != null && progress.value.isWorldUnlocked(next.worldId)) {
            startStoryMission(next)
        } else {
            openStoryScreen()
        }
    }

    fun canContinueNextMission(): Boolean {
        val next = MissionCatalog.nextMissionAfter(activeMission?.id) ?: return false
        return progress.value.isWorldUnlocked(next.worldId)
    }

    fun pauseGame() {
        playUiClick()
        gameEngine.pause()
        _hud.value = gameEngine.snapshotHud(_hud.value.fps)
    }

    fun resumeGame() {
        playUiClick()
        gameEngine.resume()
        _hud.value = gameEngine.snapshotHud(_hud.value.fps)
    }

    fun triggerBoostFromHud() {
        gameEngine.input.requestBoost()
    }

    fun returnToMainMenu() {
        playUiClick()
        _lastRun.value = null
        activeMission = null
        synchronized(runLock) { worldsUnlockedLiveThisRun.clear() }
        gameEngine.startAttractMode(progress.value.selectedWorldId)
        _hud.value = gameEngine.snapshotHud(60)
        _currentScreen.value = AppScreen.MAIN_MENU
    }

    fun openWorldsScreen() {
        playUiClick()
        _currentScreen.value = AppScreen.WORLDS
    }

    fun openStoryScreen() {
        playUiClick()
        _currentScreen.value = AppScreen.STORY
    }

    fun openProgressScreen() {
        playUiClick()
        _currentScreen.value = AppScreen.PROGRESS
    }

    fun openSettingsScreen(fromGameplayPause: Boolean = false) {
        playUiClick()
        screenBeforeSettings = if (fromGameplayPause) AppScreen.GAMEPLAY else AppScreen.MAIN_MENU
        _currentScreen.value = AppScreen.SETTINGS
    }

    fun closeSubScreen() {
        playUiClick()
        _currentScreen.value = if (_currentScreen.value == AppScreen.SETTINGS) {
            screenBeforeSettings
        } else {
            AppScreen.MAIN_MENU
        }
    }

    fun selectWorld(worldId: WorldId) {
        playUiClick()
        if (!progress.value.isWorldUnlocked(worldId)) return
        repository.selectWorld(worldId)
        if (_currentScreen.value != AppScreen.GAMEPLAY) {
            gameEngine.startAttractMode(worldId)
        }
    }

    fun updateLanguage(language: AppLanguage) {
        playUiClick()
        applyAndSaveSettings { it.copy(language = language) }
    }

    fun updateGraphicsQuality(quality: GraphicsQuality) {
        playUiClick()
        applyAndSaveSettings { it.copy(graphicsQuality = quality) }
    }

    fun updateControlMode(mode: ControlMode) {
        playUiClick()
        applyAndSaveSettings { it.copy(controlMode = mode) }
    }

    fun updateMasterVolume(vol: Float) = applyAndSaveSettings { it.copy(masterVolume = vol.coerceIn(0f, 1f)) }
    fun updateMusicVolume(vol: Float) = applyAndSaveSettings { it.copy(musicVolume = vol.coerceIn(0f, 1f)) }
    fun updateAmbienceVolume(vol: Float) = applyAndSaveSettings { it.copy(ambienceVolume = vol.coerceIn(0f, 1f)) }
    fun updateWildlifeVolume(vol: Float) = applyAndSaveSettings { it.copy(wildlifeVolume = vol.coerceIn(0f, 1f)) }
    fun updateWeatherVolume(vol: Float) = applyAndSaveSettings { it.copy(weatherVolume = vol.coerceIn(0f, 1f)) }
    fun updateSfxVolume(vol: Float) = applyAndSaveSettings { it.copy(sfxVolume = vol.coerceIn(0f, 1f)) }

    fun toggleMute(muted: Boolean) {
        applyAndSaveSettings { it.copy(muted = muted) }
    }

    fun toggleReducedMotion(enabled: Boolean) {
        playUiClick()
        applyAndSaveSettings { it.copy(reducedMotion = enabled) }
    }

    fun toggleHighContrastHud(enabled: Boolean) {
        playUiClick()
        applyAndSaveSettings { it.copy(highContrastHud = enabled) }
    }

    fun toggleControlHints(enabled: Boolean) {
        playUiClick()
        applyAndSaveSettings {
            it.copy(
                showControlHints = enabled,
                tutorialCompleted = if (enabled) false else it.tutorialCompleted
            )
        }
    }

    private fun markTutorialCompleted() {
        if (!repository.settings.value.tutorialCompleted) {
            applyAndSaveSettings { it.copy(tutorialCompleted = true) }
        }
    }

    fun resetProgress() {
        playUiClick()
        repository.resetProgress()
        gameEngine.startAttractMode(WorldId.GOLDEN_DUNES)
    }

    private fun applyAndSaveSettings(transform: (GameSettings) -> GameSettings) {
        repository.updateSettings(transform)
        val latest = repository.settings.value
        gameEngine.applySettings(latest)
        audioManager.applySettings(latest)
    }

    private fun handleLiveDistanceMilestone(distanceMeters: Int): List<WorldId> {
        val unlocked = repository.unlockWorldsForSingleRunDistance(distanceMeters)
        if (unlocked.isNotEmpty()) {
            synchronized(runLock) {
                worldsUnlockedLiveThisRun.addAll(unlocked)
            }
        }
        return unlocked
    }

    private fun handleRunEnded(result: RunResult) {
        val liveUnlocks = synchronized(runLock) {
            val copy = worldsUnlockedLiveThisRun.toList()
            worldsUnlockedLiveThisRun.clear()
            copy
        }
        val unlockSummary = repository.recordRunResult(
            worldId = result.worldId,
            score = result.score,
            distanceMeters = result.distanceMeters,
            fragmentsCollected = result.fragmentsCollected,
            artifactsCollected = result.artifactsCollected,
            flipsLanded = result.flipsLanded,
            bestCombo = result.bestCombo,
            completedMissionId = if (result.missionCompleted) result.missionId else null,
            alreadyUnlockedWorldsThisRun = liveUnlocks
        )
        _lastRun.value = LastRunBanner(result = result, unlocks = unlockSummary)
        _hud.value = gameEngine.snapshotHud(_hud.value.fps)
    }

    fun onAppPause() {
        if (_currentScreen.value == AppScreen.GAMEPLAY && gameEngine.runPhase == RunPhase.PLAYING) {
            gameEngine.pause()
            _hud.value = gameEngine.snapshotHud(_hud.value.fps)
        }
        audioManager.onPause()
    }

    fun onAppResume() {
        audioManager.onResume()
    }

    override fun onCleared() {
        audioManager.release()
        super.onCleared()
    }
}
