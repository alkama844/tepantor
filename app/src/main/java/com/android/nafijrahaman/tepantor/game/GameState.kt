package com.android.nafijrahaman.tepantor.game

import com.android.nafijrahaman.tepantor.data.models.GameMode
import com.android.nafijrahaman.tepantor.data.models.TimeOfDayPhase
import com.android.nafijrahaman.tepantor.data.models.WeatherType
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.game.powers.ActivePowerHud

enum class PlayerAnimState {
    IDLE,
    RUNNING,
    JUMPING,
    FALLING,
    LANDING,
    SLIDING,
    GLIDING,
    FRONTFLIP,
    BACKFLIP,
    BOOSTING,
    RECOVERING,
    CRASHED
}

enum class RunPhase {
    ATTRACT,
    PLAYING,
    PAUSED,
    GAME_OVER,
    MISSION_COMPLETE
}

enum class AudioCue {
    JUMP,
    LAND_SOFT,
    LAND_PERFECT,
    COLLECT_FRAGMENT,
    COLLECT_ARTIFACT,
    TRICK_COMPLETE,
    BOOST_START,
    GLIDE_DEPLOY,
    OBSTACLE_SMASH,
    CRASH,
    MISSION_COMPLETE,
    WORLD_UNLOCKED,
    UI_CLICK,
    OWL_CALL,
    BIRD_FLUTTER,
    EAGLE_CALL,
    THUNDER_DISTANT,
    // Version 2 magical power, transition, slide, and fox wildlife cues
    POWER_COLLECT,
    TALISMAN_SHIELD,
    CARPET_FLY,
    WIND_SPIRIT,
    FOREST_BLESSING,
    THUNDER_WAVE,
    PHOENIX_REVIVE,
    WORLD_TRANSITION,
    SLIDE,
    FOX_CALL,
    // Version 2.1 mystical firework rocket cues
    ROCKET_WARNING,
    ROCKET_LAUNCH,
    ROCKET_EXPLODE
}

data class HudSnapshot(
    val runPhase: RunPhase = RunPhase.ATTRACT,
    val mode: GameMode = GameMode.ATTRACT_MENU,
    val worldId: WorldId = WorldId.GOLDEN_DUNES,
    val score: Int = 0,
    val distanceMeters: Int = 0,
    val speedMps: Float = 0f,
    val energyRatio: Float = 0f,
    val comboMultiplier: Int = 1,
    val comboTimerRatio: Float = 0f,
    val trickBannerText: String = "",
    val trickBannerAlpha: Float = 0f,
    val unlockedWorldBannerId: WorldId? = null,
    val unlockedWorldBannerAlpha: Float = 0f,
    val worldTransitionBannerId: WorldId? = null,
    val worldTransitionBannerAlpha: Float = 0f,
    val activePowers: List<ActivePowerHud> = emptyList(),
    val worldsVisitedCount: Int = 1,
    val powersCollectedCount: Int = 0,
    val fragmentsCollected: Int = 0,
    val artifactsCollected: Int = 0,
    val flipsLanded: Int = 0,
    val missionTitle: String = "",
    val missionObjectiveText: String = "",
    val missionProgress: Int = 0,
    val missionTarget: Int = 0,
    val missionCompleted: Boolean = false,
    val timePhase: TimeOfDayPhase = TimeOfDayPhase.SUNSET,
    val weatherType: WeatherType = WeatherType.CLEAR,
    val glideUnlocked: Boolean = false,
    val boostUnlocked: Boolean = false,
    val magnetUnlocked: Boolean = false,
    val isGliding: Boolean = false,
    val isBoosting: Boolean = false,
    val boostReady: Boolean = false,
    val fps: Int = 60,
    val elapsedPlaySeconds: Float = 0f,
    val hasJumpedOnce: Boolean = false,
    val inputLatencyMs: Float = 0f,
    val rocketWarningActive: Boolean = false,
    val rocketWarningNormalizedY: Float = 0.5f,
    val rocketWarningUrgency: Float = 0f
)

data class RunResult(
    val worldId: WorldId,
    val mode: GameMode,
    val missionId: String?,
    val score: Int,
    val distanceMeters: Int,
    val fragmentsCollected: Int,
    val artifactsCollected: Int,
    val flipsLanded: Int,
    val bestCombo: Int,
    val missionCompleted: Boolean,
    val crashReason: String,
    val worldsVisited: List<WorldId> = listOf(worldId),
    val powersCollected: Int = 0
)
