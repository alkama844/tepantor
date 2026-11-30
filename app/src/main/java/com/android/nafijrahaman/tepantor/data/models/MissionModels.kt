package com.android.nafijrahaman.tepantor.data.models

enum class GameMode {
    ATTRACT_MENU,
    ENDLESS,
    STORY_MISSION
}

enum class MissionObjectiveType {
    DISTANCE_METERS,
    COLLECT_FRAGMENTS,
    LAND_FLIPS,
    GLIDE_SECONDS,
    TRICK_COMBO,
    COLLECT_ARTIFACTS
}

data class MissionReward(
    val abilityUnlock: AbilityType? = null,
    val bonusFragments: Int = 0
)

data class StoryMission(
    val id: String,
    val worldId: WorldId,
    val chapterNumber: Int,
    val title: String,
    val bengaliTitle: String,
    val brief: String,
    val bengaliBrief: String,
    val objectiveType: MissionObjectiveType,
    val targetValue: Int,
    val reward: MissionReward,
    val startTimePhase: TimeOfDayPhase,
    val startWeather: WeatherType
) {
    fun displayTitle(language: AppLanguage): String =
        if (language == AppLanguage.BENGALI) bengaliTitle else title

    fun secondaryTitle(language: AppLanguage): String =
        if (language == AppLanguage.BENGALI) title else bengaliTitle

    fun displayBrief(language: AppLanguage): String =
        if (language == AppLanguage.BENGALI) bengaliBrief else brief

    fun objectiveLabel(language: AppLanguage = AppLanguage.ENGLISH): String {
        return if (language == AppLanguage.BENGALI) {
            when (objectiveType) {
                MissionObjectiveType.DISTANCE_METERS -> "একই যাত্রায় ${toBengaliDigits(targetValue)} মিটার অতিক্রম করুন"
                MissionObjectiveType.COLLECT_FRAGMENTS -> "${toBengaliDigits(targetValue)}টি শক্তি-কণা সংগ্রহ করুন"
                MissionObjectiveType.LAND_FLIPS -> "${toBengaliDigits(targetValue)}টি নিখুঁত আকাশ-উল্টানো সম্পন্ন করুন"
                MissionObjectiveType.GLIDE_SECONDS -> "মোট ${toBengaliDigits(targetValue)} সেকেন্ড বাতাসে ভেসে চলুন"
                MissionObjectiveType.TRICK_COMBO -> "${toBengaliDigits(targetValue)}x কম্বো অর্জন করুন"
                MissionObjectiveType.COLLECT_ARTIFACTS -> "${toBengaliDigits(targetValue)}টি প্রাচীন নিদর্শন খুঁজে নিন"
            }
        } else {
            when (objectiveType) {
                MissionObjectiveType.DISTANCE_METERS -> "Travel ${targetValue}m in a single run"
                MissionObjectiveType.COLLECT_FRAGMENTS -> "Gather $targetValue fragments"
                MissionObjectiveType.LAND_FLIPS -> "Land $targetValue clean flips"
                MissionObjectiveType.GLIDE_SECONDS -> "Glide for $targetValue seconds"
                MissionObjectiveType.TRICK_COMBO -> "Reach a ${targetValue}x combo"
                MissionObjectiveType.COLLECT_ARTIFACTS -> "Find $targetValue ancient artifacts"
            }
        }
    }

    fun rewardLabel(language: AppLanguage = AppLanguage.ENGLISH): String = buildString {
        if (language == AppLanguage.BENGALI) {
            reward.abilityUnlock?.let { append("উন্মুক্ত হবে: ${it.bengaliTitle}") }
            if (reward.bonusFragments > 0) {
                if (isNotEmpty()) append(" • ")
                append("+${toBengaliDigits(reward.bonusFragments)} কণা")
            }
        } else {
            reward.abilityUnlock?.let { append("Unlocks ${it.title}") }
            if (reward.bonusFragments > 0) {
                if (isNotEmpty()) append(" • ")
                append("+${reward.bonusFragments} Fragments")
            }
        }
    }
}

fun toBengaliDigits(number: Int): String = toBengaliDigits(number.toString())

fun toBengaliDigits(text: String): String {
    val sb = StringBuilder(text.length)
    for (ch in text) {
        sb.append(
            when (ch) {
                '0' -> '০'
                '1' -> '১'
                '2' -> '২'
                '3' -> '৩'
                '4' -> '৪'
                '5' -> '৫'
                '6' -> '৬'
                '7' -> '৭'
                '8' -> '৮'
                '9' -> '৯'
                else -> ch
            }
        )
    }
    return sb.toString()
}

object MissionCatalog {
    val missions: List<StoryMission> = listOf(
        StoryMission(
            id = "gd_mission_1",
            worldId = WorldId.GOLDEN_DUNES,
            chapterNumber = 1,
            title = "First Footsteps on the Sand",
            bengaliTitle = "বালিয়াড়ির প্রথম পদচিহ্ন",
            brief = "Follow the sunset dunes and collect fragments scattered along the ridge.",
            bengaliBrief = "গোধূলির বালিয়াড়ি ধরে এগিয়ে চলুন এবং পথের ধারে ছড়িয়ে থাকা শক্তি-কণা সংগ্রহ করুন।",
            objectiveType = MissionObjectiveType.COLLECT_FRAGMENTS,
            targetValue = 10,
            reward = MissionReward(abilityUnlock = AbilityType.GLIDE, bonusFragments = 10),
            startTimePhase = TimeOfDayPhase.SUNSET,
            startWeather = WeatherType.CLEAR
        ),
        StoryMission(
            id = "gd_mission_2",
            worldId = WorldId.GOLDEN_DUNES,
            chapterNumber = 2,
            title = "Dance of the Desert Wind",
            bengaliTitle = "মরু-বাতাসের নৃত্য",
            brief = "Launch from high dunes and hold in mid-air to land clean aerial flips.",
            bengaliBrief = "উঁচু বালিয়াড়ি থেকে লাফিয়ে শূন্যে চেপে ধরে নিখুঁতভাবে উল্টে নামুন।",
            objectiveType = MissionObjectiveType.LAND_FLIPS,
            targetValue = 3,
            reward = MissionReward(abilityUnlock = AbilityType.ENERGY_BOOST, bonusFragments = 15),
            startTimePhase = TimeOfDayPhase.MORNING,
            startWeather = WeatherType.WIND
        ),
        StoryMission(
            id = "gd_mission_3",
            worldId = WorldId.GOLDEN_DUNES,
            chapterNumber = 3,
            title = "Beyond the Sunken Arches",
            bengaliTitle = "প্রাচীন তোরণের ওপারে",
            brief = "Journey 450 meters through the desert ruins under shifting mist.",
            bengaliBrief = "কুয়াশাচ্ছন্ন প্রাচীন তোরণের মধ্য দিয়ে একটানা ৪৫০ মিটার পথ পাড়ি দিন।",
            objectiveType = MissionObjectiveType.DISTANCE_METERS,
            targetValue = 450,
            reward = MissionReward(bonusFragments = 25),
            startTimePhase = TimeOfDayPhase.DAY,
            startWeather = WeatherType.FOG
        ),
        StoryMission(
            id = "ew_mission_1",
            worldId = WorldId.ENCHANTED_WILDS,
            chapterNumber = 4,
            title = "Wings of the Emerald Canopy",
            bengaliTitle = "পান্না অরণ্যের ডানা",
            brief = "Use Horizon Glide to drift gracefully across the misty woodland ravines.",
            bengaliBrief = "দিগন্ত গ্লাইড ব্যবহার করে কুয়াশাচ্ছন্ন পান্না অরণ্যের খাদের ওপর দিয়ে ভেসে চলুন।",
            objectiveType = MissionObjectiveType.GLIDE_SECONDS,
            targetValue = 6,
            reward = MissionReward(abilityUnlock = AbilityType.MAGNET, bonusFragments = 20),
            startTimePhase = TimeOfDayPhase.MORNING,
            startWeather = WeatherType.FOG
        ),
        StoryMission(
            id = "ew_mission_2",
            worldId = WorldId.ENCHANTED_WILDS,
            chapterNumber = 5,
            title = "Raindrops in the Ancient Grove",
            bengaliTitle = "অরণ্যের বৃষ্টিকণা",
            brief = "Gather 20 sunlit fragments beneath the gentle evening forest rain.",
            bengaliBrief = "সন্ধ্যার বৃষ্টির মাঝে সবুজ অরণ্য থেকে ২০টি উজ্জ্বল শক্তি-কণা সংগ্রহ করুন।",
            objectiveType = MissionObjectiveType.COLLECT_FRAGMENTS,
            targetValue = 20,
            reward = MissionReward(bonusFragments = 30),
            startTimePhase = TimeOfDayPhase.SUNSET,
            startWeather = WeatherType.RAIN
        ),
        StoryMission(
            id = "nf_mission_1",
            worldId = WorldId.NEON_FRONTIER,
            chapterNumber = 6,
            title = "Leap Across the Frost Ridge",
            bengaliTitle = "তুষার শিখরের উল্লম্ফন",
            brief = "Link consecutive aerial tricks to build a 3x combo across the snowy ridges.",
            bengaliBrief = "বরফঢাকা গিরিশৃঙ্গে পরপর কৌশল মিলিয়ে ৩x কম্বো অর্জন করুন।",
            objectiveType = MissionObjectiveType.TRICK_COMBO,
            targetValue = 3,
            reward = MissionReward(bonusFragments = 35),
            startTimePhase = TimeOfDayPhase.MORNING,
            startWeather = WeatherType.SNOW
        ),
        StoryMission(
            id = "nf_mission_2",
            worldId = WorldId.NEON_FRONTIER,
            chapterNumber = 7,
            title = "Storm of the White Summit",
            bengaliTitle = "হিমশৃঙ্গের ঝড়ো পথ",
            brief = "Travel 650 meters across the windswept glacier peaks in one uninterrupted run.",
            bengaliBrief = "তুষারঝড়ের মাঝে গিরিশৃঙ্গ ধরে একই যাত্রায় ৬৫০ মিটার পথ অতিক্রম করুন।",
            objectiveType = MissionObjectiveType.DISTANCE_METERS,
            targetValue = 650,
            reward = MissionReward(bonusFragments = 45),
            startTimePhase = TimeOfDayPhase.DAY,
            startWeather = WeatherType.STORM
        ),
        StoryMission(
            id = "bh_mission_1",
            worldId = WorldId.BEYOND_HORIZON,
            chapterNumber = 8,
            title = "Heart of the Forgotten Kingdom",
            bengaliTitle = "বিস্মৃত রাজ্যের হৃদয়ে",
            brief = "Discover 3 ancient artifacts resting along the weathered bronze arches.",
            bengaliBrief = "বিস্মৃত রাজ্যের প্রাচীন প্রস্তর তোরণের পথ থেকে ৩টি নিদর্শন খুঁজে বের করুন।",
            objectiveType = MissionObjectiveType.COLLECT_ARTIFACTS,
            targetValue = 3,
            reward = MissionReward(bonusFragments = 100),
            startTimePhase = TimeOfDayPhase.SUNSET,
            startWeather = WeatherType.CLEAR
        )
    )

    fun byId(id: String?): StoryMission? = missions.firstOrNull { it.id == id }

    fun nextMissionAfter(id: String?): StoryMission? {
        val idx = missions.indexOfFirst { it.id == id }
        return if (idx >= 0 && idx + 1 < missions.size) missions[idx + 1] else null
    }
}
