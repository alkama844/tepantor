package com.android.nafijrahaman.tepantor.data.models

import androidx.annotation.DrawableRes
import com.android.nafijrahaman.tepantor.R
import com.android.nafijrahaman.tepantor.game.GameConfig

enum class WorldId(val key: String) {
    GOLDEN_DUNES("golden_dunes"),
    ENCHANTED_WILDS("enchanted_wilds"),
    NEON_FRONTIER("neon_frontier"),
    BEYOND_HORIZON("beyond_horizon");

    companion object {
        fun fromKey(key: String?): WorldId = entries.firstOrNull { it.key == key } ?: GOLDEN_DUNES
    }
}

enum class WorldPhase(val label: String, val bengaliLabel: String) {
    NATURAL("Natural", "প্রাকৃতিক"),
    MAGICAL("Magical", "মায়াবী"),
    FUTURISTIC("Futuristic", "আধুনিক"),
    FUSION("Convergence", "মহাসংগমে");

    fun localizedLabel(language: AppLanguage): String =
        if (language == AppLanguage.BENGALI) bengaliLabel else label
}

enum class TimeOfDayPhase(val label: String, val bengaliLabel: String) {
    SUNRISE("Sunrise", "সূর্যোদয়"),
    MORNING("Morning", "সকাল"),
    DAY("Day", "দুপুর"),
    SUNSET("Sunset", "সন্ধ্যা"),
    NIGHT("Night", "রাত");

    fun localizedLabel(language: AppLanguage): String =
        if (language == AppLanguage.BENGALI) bengaliLabel else label
}

enum class WeatherType(val label: String, val bengaliLabel: String) {
    CLEAR("Clear Sky", "পরিষ্কার আকাশ"),
    WIND("Desert Wind", "মরু-বাতাস"),
    FOG("Horizon Mist", "দিগন্ত কুয়াশা"),
    RAIN("Twilight Rain", "সন্ধ্যার বৃষ্টি"),
    STORM("Horizon Storm", "দিগন্ত ঝড়");

    fun localizedLabel(language: AppLanguage): String =
        if (language == AppLanguage.BENGALI) bengaliLabel else label
}

enum class AbilityType(
    val key: String,
    val title: String,
    val bengaliTitle: String,
    val description: String,
    val bengaliDescription: String
) {
    GLIDE(
        key = "glide",
        title = "Horizon Glide",
        bengaliTitle = "দিগন্ত গ্লাইড",
        description = "Hold while descending in mid-air to glide gently across wide gaps.",
        bengaliDescription = "আকাশে নামার সময় চেপে ধরে প্রশস্ত খাদ ভেসে পার হোন।"
    ),
    ENERGY_BOOST(
        key = "energy_boost",
        title = "Solar Surge",
        bengaliTitle = "সৌর গতি",
        description = "Swipe right with full energy for a swift burst that clears obstacles ahead.",
        bengaliDescription = "পূর্ণ শক্তিতে ডানে সোয়াইপ করে সামনের বাধা ভেঙে এগিয়ে যান।"
    ),
    MAGNET(
        key = "magnet",
        title = "Shard Magnetism",
        bengaliTitle = "স্ফটিক আকর্ষণ",
        description = "Draws nearby fragments and artifacts smoothly toward you.",
        bengaliDescription = "কাছাকাছি থাকা স্ফটিক ও নিদর্শন সহজেই কাছে টেনে আনে।"
    );

    fun localizedTitle(language: AppLanguage): String =
        if (language == AppLanguage.BENGALI) bengaliTitle else title

    fun localizedDescription(language: AppLanguage): String =
        if (language == AppLanguage.BENGALI) bengaliDescription else description

    companion object {
        fun fromKey(key: String?): AbilityType? = entries.firstOrNull { it.key == key }
    }
}

data class RgbColor(val r: Float, val g: Float, val b: Float) {
    fun lerp(other: RgbColor, t: Float): RgbColor {
        val c = t.coerceIn(0f, 1f)
        return RgbColor(
            r = r + (other.r - r) * c,
            g = g + (other.g - g) * c,
            b = b + (other.b - b) * c
        )
    }
}

data class WorldPalette(
    val farMountain: RgbColor,
    val midMountain: RgbColor,
    val nearRidge: RgbColor,
    val terrainFill: RgbColor,
    val terrainCrest: RgbColor,
    val ruinTone: RgbColor,
    val accentGlow: RgbColor,
    val particleTint: RgbColor,
    val skyTintBias: RgbColor
)

data class WorldUnlockRequirement(
    val minSingleRunDistanceMeters: Int = 0,
    val summary: String = "Unlocked from start",
    val bengaliSummary: String = "শুরু থেকেই উন্মুক্ত"
) {
    fun localizedSummary(language: AppLanguage): String =
        if (language == AppLanguage.BENGALI) bengaliSummary else summary
}

data class WorldConfig(
    val id: WorldId,
    val index: Int,
    val englishName: String,
    val bengaliName: String,
    val subtitle: String,
    val bengaliSubtitle: String,
    val storyLore: String,
    val bengaliLore: String,
    val phase: WorldPhase,
    val unlockRequirement: WorldUnlockRequirement,
    val baseSpeed: Float,
    val maxSpeed: Float,
    val gravityScale: Float,
    val slopeAmplitude: Float,
    val gapFrequency: Float,
    val hazardDensity: Float,
    val weatherPool: List<WeatherType>,
    val initialTimePhase: TimeOfDayPhase,
    @DrawableRes val artworkResId: Int,
    val palette: WorldPalette
) {
    fun displayName(language: AppLanguage): String =
        if (language == AppLanguage.BENGALI) bengaliName else englishName

    fun secondaryName(language: AppLanguage): String =
        if (language == AppLanguage.BENGALI) englishName else bengaliName

    fun displaySubtitle(language: AppLanguage): String =
        if (language == AppLanguage.BENGALI) bengaliSubtitle else subtitle
}

object WorldCatalog {
    val worlds: List<WorldConfig> = listOf(
        WorldConfig(
            id = WorldId.GOLDEN_DUNES,
            index = 0,
            englishName = "Golden Dunes",
            bengaliName = "সোনালী প্রান্তর",
            subtitle = "Sunlit Dunes & Sandstone Ruins",
            bengaliSubtitle = "রৌদ্রস্নাত বালিয়াড়ি ও প্রাচীন ধ্বংসাবশেষ",
            storyLore = "Sun-warmed dunes and quiet sandstone arches where the journey begins.",
            bengaliLore = "রোদমাখা বালিয়াড়ি আর প্রাচীন তোরণের মধ্য দিয়ে শুরু হয় এই যাত্রা।",
            phase = WorldPhase.NATURAL,
            unlockRequirement = WorldUnlockRequirement(
                minSingleRunDistanceMeters = 0,
                summary = "Unlocked from start",
                bengaliSummary = "শুরু থেকেই উন্মুক্ত"
            ),
            baseSpeed = 4.3f,
            maxSpeed = 7.4f,
            gravityScale = 1.0f,
            slopeAmplitude = 1.65f,
            gapFrequency = 0.14f,
            hazardDensity = 0.22f,
            weatherPool = listOf(WeatherType.CLEAR, WeatherType.WIND, WeatherType.FOG, WeatherType.STORM),
            initialTimePhase = TimeOfDayPhase.SUNSET,
            artworkResId = R.drawable.img_world_golden_dunes_1795960995556,
            palette = WorldPalette(
                farMountain = RgbColor(0.52f, 0.31f, 0.32f),
                midMountain = RgbColor(0.39f, 0.22f, 0.26f),
                nearRidge = RgbColor(0.26f, 0.15f, 0.19f),
                terrainFill = RgbColor(0.16f, 0.09f, 0.13f),
                terrainCrest = RgbColor(0.94f, 0.72f, 0.38f),
                ruinTone = RgbColor(0.50f, 0.32f, 0.25f),
                accentGlow = RgbColor(0.98f, 0.78f, 0.40f),
                particleTint = RgbColor(0.96f, 0.80f, 0.56f),
                skyTintBias = RgbColor(1.00f, 0.96f, 0.90f)
            )
        ),
        WorldConfig(
            id = WorldId.ENCHANTED_WILDS,
            index = 1,
            englishName = "Enchanted Wilds",
            bengaliName = "মায়াবী অরণ্য",
            subtitle = "Luminous Canopy & Mist Valleys",
            bengaliSubtitle = "আলোকিত অরণ্য ও কুয়াশাঘেরা উপত্যকা",
            storyLore = "A calm emerald forest glowing softly beneath mist-veiled ravines.",
            bengaliLore = "কুয়াশাঘেরা উপত্যকায় নরম আলোয় জেগে থাকা শান্ত সবুজ অরণ্য।",
            phase = WorldPhase.MAGICAL,
            unlockRequirement = WorldUnlockRequirement(
                minSingleRunDistanceMeters = GameConfig.WORLD_2_UNLOCK_METERS,
                summary = "Reach 600m in a single run",
                bengaliSummary = "একই যাত্রায় ৬০০ মিটার অতিক্রম করুন"
            ),
            baseSpeed = 4.6f,
            maxSpeed = 7.9f,
            gravityScale = 0.95f,
            slopeAmplitude = 1.78f,
            gapFrequency = 0.19f,
            hazardDensity = 0.26f,
            weatherPool = listOf(WeatherType.CLEAR, WeatherType.FOG, WeatherType.RAIN, WeatherType.WIND),
            initialTimePhase = TimeOfDayPhase.NIGHT,
            artworkResId = R.drawable.img_world_enchanted_wilds_1795960997431,
            palette = WorldPalette(
                farMountain = RgbColor(0.11f, 0.26f, 0.30f),
                midMountain = RgbColor(0.08f, 0.19f, 0.24f),
                nearRidge = RgbColor(0.05f, 0.14f, 0.18f),
                terrainFill = RgbColor(0.04f, 0.10f, 0.14f),
                terrainCrest = RgbColor(0.32f, 0.86f, 0.74f),
                ruinTone = RgbColor(0.16f, 0.40f, 0.42f),
                accentGlow = RgbColor(0.34f, 0.92f, 0.78f),
                particleTint = RgbColor(0.48f, 0.95f, 0.84f),
                skyTintBias = RgbColor(0.86f, 0.98f, 0.95f)
            )
        ),
        WorldConfig(
            id = WorldId.NEON_FRONTIER,
            index = 2,
            englishName = "Neon Frontier",
            bengaliName = "ভবিষ্যৎ দিগন্ত",
            subtitle = "Twilight Skyways & Horizon Towers",
            bengaliSubtitle = "গোধূলি আকাশপথ ও দিগন্ত মিনার",
            storyLore = "Serene elevated pathways stretching over quiet twilight valleys.",
            bengaliLore = "গোধূলি উপত্যকার ওপর দিয়ে বয়ে যাওয়া শান্ত আলোর আকাশপথ।",
            phase = WorldPhase.FUTURISTIC,
            unlockRequirement = WorldUnlockRequirement(
                minSingleRunDistanceMeters = GameConfig.WORLD_3_UNLOCK_METERS,
                summary = "Reach 1,500m in a single run",
                bengaliSummary = "একই যাত্রায় ১,৫০০ মিটার অতিক্রম করুন"
            ),
            baseSpeed = 4.9f,
            maxSpeed = 8.4f,
            gravityScale = 1.0f,
            slopeAmplitude = 1.38f,
            gapFrequency = 0.23f,
            hazardDensity = 0.30f,
            weatherPool = listOf(WeatherType.CLEAR, WeatherType.RAIN, WeatherType.FOG, WeatherType.STORM),
            initialTimePhase = TimeOfDayPhase.NIGHT,
            artworkResId = R.drawable.img_world_neon_frontier_1795960996657,
            palette = WorldPalette(
                farMountain = RgbColor(0.12f, 0.15f, 0.28f),
                midMountain = RgbColor(0.09f, 0.11f, 0.22f),
                nearRidge = RgbColor(0.06f, 0.08f, 0.17f),
                terrainFill = RgbColor(0.05f, 0.06f, 0.13f),
                terrainCrest = RgbColor(0.26f, 0.82f, 0.96f),
                ruinTone = RgbColor(0.18f, 0.24f, 0.40f),
                accentGlow = RgbColor(0.32f, 0.86f, 0.96f),
                particleTint = RgbColor(0.96f, 0.74f, 0.40f),
                skyTintBias = RgbColor(0.88f, 0.92f, 1.00f)
            )
        ),
        WorldConfig(
            id = WorldId.BEYOND_HORIZON,
            index = 3,
            englishName = "Beyond the Horizon",
            bengaliName = "তেপান্তরের ওপারে",
            subtitle = "Where Earth, Sky & Light Meet",
            bengaliSubtitle = "মাটি, আকাশ ও আলোর মিলনভূমি",
            storyLore = "The boundless field at the edge of worlds bathed in golden dawn.",
            bengaliLore = "সোনালী ভোরের আলোয় ভরা জগতের শেষ প্রান্তের অনন্ত প্রান্তর।",
            phase = WorldPhase.FUSION,
            unlockRequirement = WorldUnlockRequirement(
                minSingleRunDistanceMeters = GameConfig.WORLD_4_UNLOCK_METERS,
                summary = "Reach 2,500m in a single run",
                bengaliSummary = "একই যাত্রায় ২,৫০০ মিটার অতিক্রম করুন"
            ),
            baseSpeed = 5.1f,
            maxSpeed = 8.8f,
            gravityScale = 0.96f,
            slopeAmplitude = 1.85f,
            gapFrequency = 0.24f,
            hazardDensity = 0.32f,
            weatherPool = listOf(WeatherType.CLEAR, WeatherType.WIND, WeatherType.FOG, WeatherType.STORM),
            initialTimePhase = TimeOfDayPhase.SUNRISE,
            artworkResId = R.drawable.img_world_beyond_horizon_1795960998196,
            palette = WorldPalette(
                farMountain = RgbColor(0.24f, 0.18f, 0.38f),
                midMountain = RgbColor(0.16f, 0.13f, 0.29f),
                nearRidge = RgbColor(0.11f, 0.09f, 0.22f),
                terrainFill = RgbColor(0.08f, 0.07f, 0.17f),
                terrainCrest = RgbColor(0.96f, 0.78f, 0.44f),
                ruinTone = RgbColor(0.32f, 0.38f, 0.52f),
                accentGlow = RgbColor(0.46f, 0.96f, 0.94f),
                particleTint = RgbColor(1.00f, 0.88f, 0.56f),
                skyTintBias = RgbColor(0.96f, 0.92f, 1.00f)
            )
        )
    )

    fun byId(id: WorldId): WorldConfig = worlds.first { it.id == id }
}
