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
    NATURAL("Sunlit Desert", "রৌদ্রস্নাত মরু"),
    MAGICAL("Living Forest", "সবুজ অরণ্য"),
    FUTURISTIC("Alpine Peaks", "হিমালয় শিখর"),
    FUSION("Ancient Realm", "প্রাচীন রাজ্য");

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
    WIND("Mountain Wind", "প্রবল বাতাস"),
    FOG("Valley Mist", "উপত্যকার কুয়াশা"),
    RAIN("Forest Rain", "অরণ্য বৃষ্টি"),
    SNOW("Alpine Snow", "তুষারপাত"),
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
            subtitle = "Warm Amber Sands & Desert Ruins",
            bengaliSubtitle = "সোনালী বালিয়াড়ি ও প্রাচীন মরু-তোরণ",
            storyLore = "Sun-warmed dunes, sandstone arches, and golden winds where the journey begins.",
            bengaliLore = "রোদমাখা সোনালী বালিয়াড়ি আর প্রাচীন বেলেপাথরের তোরণ পেরিয়ে শুরু হয় এই যাত্রা।",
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
            artworkResId = R.drawable.img_vista_golden_dunes_1796033585682,
            palette = WorldPalette(
                farMountain = RgbColor(0.56f, 0.36f, 0.28f),
                midMountain = RgbColor(0.45f, 0.27f, 0.20f),
                nearRidge = RgbColor(0.32f, 0.19f, 0.14f),
                terrainFill = RgbColor(0.24f, 0.14f, 0.10f),
                terrainCrest = RgbColor(0.95f, 0.74f, 0.40f),
                ruinTone = RgbColor(0.62f, 0.42f, 0.28f),
                accentGlow = RgbColor(0.99f, 0.80f, 0.42f),
                particleTint = RgbColor(0.96f, 0.82f, 0.56f),
                skyTintBias = RgbColor(1.00f, 0.96f, 0.88f)
            )
        ),
        WorldConfig(
            id = WorldId.ENCHANTED_WILDS,
            index = 1,
            englishName = "Emerald Forest",
            bengaliName = "পান্না অরণ্য",
            subtitle = "Sunlit Canopy, Moss & Forest Trails",
            bengaliSubtitle = "রোদমাখা সবুজ অরণ্য ও শ্যাওলাধরা পাহাড়ি পথ",
            storyLore = "Towering emerald pines, sunlit mossy ridges, and living woodland trails.",
            bengaliLore = "সূর্যালোকে ঝলমলে পান্না-সবুজ অরণ্য, শ্যাওলাধরা পাথর আর পাখির কলতানে মুখর উপত্যকা।",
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
            initialTimePhase = TimeOfDayPhase.MORNING,
            artworkResId = R.drawable.img_vista_emerald_forest_1796033588243,
            palette = WorldPalette(
                farMountain = RgbColor(0.18f, 0.34f, 0.28f),
                midMountain = RgbColor(0.14f, 0.29f, 0.21f),
                nearRidge = RgbColor(0.10f, 0.22f, 0.14f),
                terrainFill = RgbColor(0.12f, 0.16f, 0.11f),
                terrainCrest = RgbColor(0.46f, 0.74f, 0.36f),
                ruinTone = RgbColor(0.32f, 0.39f, 0.31f),
                accentGlow = RgbColor(0.95f, 0.86f, 0.46f),
                particleTint = RgbColor(0.62f, 0.86f, 0.44f),
                skyTintBias = RgbColor(0.94f, 1.00f, 0.90f)
            )
        ),
        WorldConfig(
            id = WorldId.NEON_FRONTIER,
            index = 2,
            englishName = "Frozen Peaks",
            bengaliName = "তুষার শিখর",
            subtitle = "Glacial Ridges & Drifting Snow",
            bengaliSubtitle = "বরফঢাকা গিরিশৃঙ্গ ও শীতল তুষারবাতাস",
            storyLore = "Crisp alpine spires, frost-carved slate cliffs, and drifting mountain snow.",
            bengaliLore = "বরফে মোড়া নীলচে গিরিশৃঙ্গ, হিমেল কুয়াশা আর তুষারপাতের শান্ত প্রান্তর।",
            phase = WorldPhase.FUTURISTIC,
            unlockRequirement = WorldUnlockRequirement(
                minSingleRunDistanceMeters = GameConfig.WORLD_3_UNLOCK_METERS,
                summary = "Reach 1,500m in a single run",
                bengaliSummary = "একই যাত্রায় ১,৫০০ মিটার অতিক্রম করুন"
            ),
            baseSpeed = 4.9f,
            maxSpeed = 8.4f,
            gravityScale = 1.0f,
            slopeAmplitude = 1.48f,
            gapFrequency = 0.23f,
            hazardDensity = 0.30f,
            weatherPool = listOf(WeatherType.SNOW, WeatherType.CLEAR, WeatherType.FOG, WeatherType.WIND, WeatherType.STORM),
            initialTimePhase = TimeOfDayPhase.MORNING,
            artworkResId = R.drawable.img_vista_frozen_peaks_1796033589965,
            palette = WorldPalette(
                farMountain = RgbColor(0.36f, 0.48f, 0.62f),
                midMountain = RgbColor(0.24f, 0.34f, 0.46f),
                nearRidge = RgbColor(0.16f, 0.23f, 0.33f),
                terrainFill = RgbColor(0.14f, 0.19f, 0.27f),
                terrainCrest = RgbColor(0.88f, 0.94f, 0.99f),
                ruinTone = RgbColor(0.54f, 0.68f, 0.80f),
                accentGlow = RgbColor(0.68f, 0.90f, 1.00f),
                particleTint = RgbColor(0.92f, 0.96f, 1.00f),
                skyTintBias = RgbColor(0.88f, 0.95f, 1.00f)
            )
        ),
        WorldConfig(
            id = WorldId.BEYOND_HORIZON,
            index = 3,
            englishName = "Forgotten Kingdom",
            bengaliName = "বিস্মৃত রাজ্য",
            subtitle = "Bronze Aqueducts & Sunset Ruins",
            bengaliSubtitle = "প্রাচীন প্রস্তর তোরণ ও গোধূলির উপত্যকা",
            storyLore = "Monumental weathered stone arches and gilded valleys at the edge of Tepantor.",
            bengaliLore = "গোধূলির সোনালী আভায় মোড়া প্রাচীন প্রস্তর তোরণ আর তেপান্তরের শেষ সীমানার বিস্মৃত রাজ্য।",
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
            initialTimePhase = TimeOfDayPhase.SUNSET,
            artworkResId = R.drawable.img_vista_forgotten_kingdom_1796033589962,
            palette = WorldPalette(
                farMountain = RgbColor(0.38f, 0.26f, 0.28f),
                midMountain = RgbColor(0.28f, 0.20f, 0.21f),
                nearRidge = RgbColor(0.20f, 0.15f, 0.14f),
                terrainFill = RgbColor(0.16f, 0.13f, 0.12f),
                terrainCrest = RgbColor(0.86f, 0.69f, 0.42f),
                ruinTone = RgbColor(0.58f, 0.47f, 0.35f),
                accentGlow = RgbColor(0.98f, 0.78f, 0.42f),
                particleTint = RgbColor(0.98f, 0.82f, 0.50f),
                skyTintBias = RgbColor(1.00f, 0.92f, 0.84f)
            )
        )
    )

    fun byId(id: WorldId): WorldConfig = worlds.first { it.id == id }
}
