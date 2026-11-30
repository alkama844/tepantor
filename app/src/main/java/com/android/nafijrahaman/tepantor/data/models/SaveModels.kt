package com.android.nafijrahaman.tepantor.data.models

enum class AppLanguage(val key: String, val localeTag: String, val nativeLabel: String) {
    ENGLISH("en", "en", "English"),
    BENGALI("bn", "bn", "বাংলা");

    companion object {
        fun fromKey(key: String?): AppLanguage = entries.firstOrNull { it.key == key } ?: ENGLISH
    }
}

enum class GraphicsQuality(
    val key: String,
    val label: String,
    val particleScale: Float,
    val extraParallax: Boolean,
    val textureSampleSize: Int,
    val enableAtmosphericRays: Boolean,
    val enableDetailedFoliage: Boolean
) {
    AUTO("auto", "Auto", 1.0f, true, 1, true, true),
    LOW("low", "Low", 0.45f, false, 2, false, false),
    MEDIUM("medium", "Medium", 0.75f, true, 1, true, true),
    HIGH("high", "High", 1.0f, true, 1, true, true);

    companion object {
        fun fromKey(key: String?): GraphicsQuality = entries.firstOrNull { it.key == key } ?: AUTO
    }
}

enum class ControlMode(val key: String, val label: String, val description: String) {
    HYBRID_ONE_TOUCH(
        key = "hybrid",
        label = "One-Touch",
        description = "Tap to jump. Hold in mid-air to flip or glide. Swipe right to boost."
    ),
    PRO_DUAL_ZONE(
        key = "pro_dual",
        label = "Dual-Zone",
        description = "Right side jumps & glides. Left side performs aerial flips."
    );

    companion object {
        fun fromKey(key: String?): ControlMode = entries.firstOrNull { it.key == key } ?: HYBRID_ONE_TOUCH
    }
}

data class GameSettings(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.AUTO,
    val masterVolume: Float = 0.85f,
    val musicVolume: Float = 0.55f,
    val ambienceVolume: Float = 0.60f,
    val wildlifeVolume: Float = 0.55f,
    val weatherVolume: Float = 0.50f,
    val sfxVolume: Float = 0.85f,
    val muted: Boolean = false,
    val controlMode: ControlMode = ControlMode.HYBRID_ONE_TOUCH,
    val reducedMotion: Boolean = false,
    val highContrastHud: Boolean = false,
    val showControlHints: Boolean = true,
    val tutorialCompleted: Boolean = false
)

data class PlayerProgress(
    val bestSingleRunDistanceMeters: Int = 0,
    val totalDistanceMeters: Int = 0,
    val totalFragments: Int = 0,
    val totalArtifacts: Int = 0,
    val bestCombo: Int = 1,
    val totalFlipsLanded: Int = 0,
    val runsCompleted: Int = 0,
    val highScoresByWorld: Map<WorldId, Int> = emptyMap(),
    val bestDistanceByWorld: Map<WorldId, Int> = emptyMap(),
    val completedMissionIds: Set<String> = emptySet(),
    val unlockedWorldIds: Set<WorldId> = setOf(WorldId.GOLDEN_DUNES),
    val unlockedAbilities: Set<AbilityType> = emptySet(),
    val selectedWorldId: WorldId = WorldId.GOLDEN_DUNES
) {
    fun highScore(worldId: WorldId): Int = highScoresByWorld[worldId] ?: 0
    fun bestDistance(worldId: WorldId): Int = bestDistanceByWorld[worldId] ?: 0
    fun isWorldUnlocked(worldId: WorldId): Boolean = worldId in unlockedWorldIds
    fun isAbilityUnlocked(ability: AbilityType): Boolean = ability in unlockedAbilities
}

data class RunUnlockSummary(
    val newlyUnlockedWorlds: List<WorldId> = emptyList(),
    val newlyUnlockedAbilities: List<AbilityType> = emptyList(),
    val isNewHighScore: Boolean = false,
    val missionNewlyCompleted: Boolean = false
)
