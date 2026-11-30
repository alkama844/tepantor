package com.android.nafijrahaman.tepantor

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.android.nafijrahaman.tepantor.data.local.AtomicJsonStore
import com.android.nafijrahaman.tepantor.data.models.AbilityType
import com.android.nafijrahaman.tepantor.data.models.AppLanguage
import com.android.nafijrahaman.tepantor.data.models.ControlMode
import com.android.nafijrahaman.tepantor.data.models.GameSettings
import com.android.nafijrahaman.tepantor.data.models.GraphicsQuality
import com.android.nafijrahaman.tepantor.data.models.MissionCatalog
import com.android.nafijrahaman.tepantor.data.models.PlayerProgress
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.data.repository.TepantorRepository
import com.android.nafijrahaman.tepantor.game.audio.AudioAssetRegistry
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PersistenceAndProgressionTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `official app identity, Bengali strings, and natural chapter 2 translation match specification`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("com.android.nafijrahaman.tepantor", context.packageName)
        assertEquals("TEPANTORER MATH", context.getString(R.string.app_name))
        assertEquals("তেপান্তরের মাঠ", context.getString(R.string.app_bengali_name))

        // Verify Bengali locale resources resolve cleanly
        val bnConfig = Configuration(context.resources.configuration).apply {
            setLocale(Locale("bn"))
        }
        val bnContext = context.createConfigurationContext(bnConfig)
        assertEquals("খেলুন", bnContext.getString(R.string.menu_play_endless))
        assertEquals("সেটিংস", bnContext.getString(R.string.menu_settings))
        assertEquals("জগৎসমূহ", bnContext.getString(R.string.menu_worlds))

        // Verify natural Bengali Chapter 2 title fix (must NOT use unnatural "নর্তকী")
        val ch2 = MissionCatalog.byId("gd_mission_2")!!
        assertEquals("মরু-বাতাসের নৃত্য", ch2.bengaliTitle)
        assertFalse("Must not use awkward 'নর্তকী' phrasing", ch2.bengaliTitle.contains("নর্তকী"))
    }

    @Test
    fun `all six audio assets are bundled and readable in android assets`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(6, AudioAssetRegistry.allRequiredAssets.size)
        for (assetPath in AudioAssetRegistry.allRequiredAssets) {
            val bytesRead = context.assets.open(assetPath).use { input ->
                val header = ByteArray(16)
                input.read(header)
            }
            assertTrue("Audio asset $assetPath should be bundled and non-empty", bytesRead >= 4)
        }
    }

    @Test
    fun `exact single-run distance thresholds unlock worlds 2, 3, and 4 while cumulative distance never does`() {
        val dir = tempFolder.newFolder("world_unlock_boundaries")
        val repo = TepantorRepository(AtomicJsonStore(dir), Dispatchers.Unconfined)

        // World 1 unlocked from start, Worlds 2/3/4 locked
        assertTrue(repo.progress.value.isWorldUnlocked(WorldId.GOLDEN_DUNES))
        assertFalse(repo.progress.value.isWorldUnlocked(WorldId.ENCHANTED_WILDS))
        assertFalse(repo.progress.value.isWorldUnlocked(WorldId.NEON_FRONTIER))
        assertFalse(repo.progress.value.isWorldUnlocked(WorldId.BEYOND_HORIZON))

        // Multiple short runs totaling 650m cumulative must NOT unlock World 2 (600m single-run rule!)
        repo.recordRunResult(WorldId.GOLDEN_DUNES, score = 900, distanceMeters = 350, fragmentsCollected = 10, artifactsCollected = 0, flipsLanded = 1, bestCombo = 1)
        repo.recordRunResult(WorldId.GOLDEN_DUNES, score = 800, distanceMeters = 300, fragmentsCollected = 10, artifactsCollected = 0, flipsLanded = 1, bestCombo = 1)
        assertEquals("Cumulative distance tracks lifetime total (650m)", 650, repo.progress.value.totalDistanceMeters)
        assertEquals("Best single run remains 350m", 350, repo.progress.value.bestSingleRunDistanceMeters)
        assertFalse("Cumulative 650m across 2 runs must NOT unlock World 2", repo.progress.value.isWorldUnlocked(WorldId.ENCHANTED_WILDS))

        // Exact boundary 599m -> World 2 STILL locked
        assertTrue(repo.unlockWorldsForSingleRunDistance(599).isEmpty())
        assertFalse(repo.progress.value.isWorldUnlocked(WorldId.ENCHANTED_WILDS))

        // Exact boundary 600m -> World 2 unlocks immediately!
        assertEquals(listOf(WorldId.ENCHANTED_WILDS), repo.unlockWorldsForSingleRunDistance(600))
        assertTrue(repo.progress.value.isWorldUnlocked(WorldId.ENCHANTED_WILDS))
        assertFalse(repo.progress.value.isWorldUnlocked(WorldId.NEON_FRONTIER))

        // Exact boundary 1,499m -> World 3 STILL locked
        assertTrue(repo.unlockWorldsForSingleRunDistance(1499).isEmpty())
        assertFalse(repo.progress.value.isWorldUnlocked(WorldId.NEON_FRONTIER))

        // Exact boundary 1,500m -> World 3 unlocks immediately!
        assertEquals(listOf(WorldId.NEON_FRONTIER), repo.unlockWorldsForSingleRunDistance(1500))
        assertTrue(repo.progress.value.isWorldUnlocked(WorldId.NEON_FRONTIER))
        assertFalse(repo.progress.value.isWorldUnlocked(WorldId.BEYOND_HORIZON))

        // Exact boundary 2,499m -> World 4 STILL locked
        assertTrue(repo.unlockWorldsForSingleRunDistance(2499).isEmpty())
        assertFalse(repo.progress.value.isWorldUnlocked(WorldId.BEYOND_HORIZON))

        // Exact boundary 2,500m -> World 4 unlocks immediately!
        assertEquals(listOf(WorldId.BEYOND_HORIZON), repo.unlockWorldsForSingleRunDistance(2500))
        assertTrue(repo.progress.value.isWorldUnlocked(WorldId.BEYOND_HORIZON))

        // After Game Over on a shorter follow-up run and simulated app restart, ALL unlocked worlds persist permanently
        repo.recordRunResult(WorldId.GOLDEN_DUNES, score = 200, distanceMeters = 80, fragmentsCollected = 2, artifactsCollected = 0, flipsLanded = 0, bestCombo = 1)
        val reloadedRepo = TepantorRepository(AtomicJsonStore(dir), Dispatchers.Unconfined)
        assertEquals(
            setOf(WorldId.GOLDEN_DUNES, WorldId.ENCHANTED_WILDS, WorldId.NEON_FRONTIER, WorldId.BEYOND_HORIZON),
            reloadedRepo.progress.value.unlockedWorldIds
        )
        assertEquals(2500, reloadedRepo.progress.value.bestSingleRunDistanceMeters)
    }

    @Test
    fun `backward-compatible v1 save migration preserves unlocked worlds, high scores, and settings`() {
        val dir = tempFolder.newFolder("v1_migration")
        val legacyProgressJson = """
            {
              "schemaVersion": 1,
              "totalDistanceMeters": 1400,
              "totalFragments": 42,
              "totalArtifacts": 2,
              "bestCombo": 4,
              "totalFlipsLanded": 9,
              "runsCompleted": 5,
              "highScoresByWorld": { "golden_dunes": 3100, "enchanted_wilds": 1800 },
              "bestDistanceByWorld": { "golden_dunes": 720, "enchanted_wilds": 410 },
              "completedMissionIds": ["gd_mission_1"],
              "unlockedWorldIds": ["golden_dunes", "enchanted_wilds"],
              "unlockedAbilities": ["glide"],
              "selectedWorldId": "enchanted_wilds"
            }
        """.trimIndent()
        val legacySettingsJson = """
            {
              "schemaVersion": 1,
              "graphicsQuality": "medium",
              "masterVolume": 0.7,
              "musicVolume": 0.5,
              "ambienceVolume": 0.6,
              "wildlifeVolume": 0.4,
              "weatherVolume": 0.8,
              "sfxVolume": 0.9,
              "muted": false,
              "controlMode": "hybrid"
            }
        """.trimIndent()

        File(dir, "tepantor_progress.json").writeText(legacyProgressJson)
        File(dir, "tepantor_settings.json").writeText(legacySettingsJson)

        val store = AtomicJsonStore(dir)
        val migratedProgress = store.loadProgress()
        val migratedSettings = store.loadSettings()

        assertEquals(720, migratedProgress.bestSingleRunDistanceMeters)
        assertEquals(1400, migratedProgress.totalDistanceMeters)
        assertEquals(3100, migratedProgress.highScore(WorldId.GOLDEN_DUNES))
        assertTrue(WorldId.ENCHANTED_WILDS in migratedProgress.unlockedWorldIds)
        assertTrue(AbilityType.GLIDE in migratedProgress.unlockedAbilities)
        assertEquals(WorldId.ENCHANTED_WILDS, migratedProgress.selectedWorldId)

        assertEquals(AppLanguage.ENGLISH, migratedSettings.language)
        assertEquals(GraphicsQuality.MEDIUM, migratedSettings.graphicsQuality)
        assertEquals(0.7f, migratedSettings.masterVolume, 0.01f)
    }

    @Test
    fun `save and restore preserves player progress, best single run, and language setting across restarts`() {
        val dir = tempFolder.newFolder("save_roundtrip")
        val store = AtomicJsonStore(dir)

        val savedProgress = PlayerProgress(
            bestSingleRunDistanceMeters = 1520,
            totalDistanceMeters = 3280,
            totalFragments = 54,
            totalArtifacts = 3,
            bestCombo = 5,
            totalFlipsLanded = 14,
            runsCompleted = 7,
            highScoresByWorld = mapOf(WorldId.GOLDEN_DUNES to 4820, WorldId.ENCHANTED_WILDS to 2150),
            bestDistanceByWorld = mapOf(WorldId.GOLDEN_DUNES to 1520),
            completedMissionIds = setOf("gd_mission_1", "gd_mission_2"),
            unlockedWorldIds = setOf(WorldId.GOLDEN_DUNES, WorldId.ENCHANTED_WILDS, WorldId.NEON_FRONTIER),
            unlockedAbilities = setOf(AbilityType.GLIDE, AbilityType.ENERGY_BOOST),
            selectedWorldId = WorldId.NEON_FRONTIER
        )
        assertTrue(store.saveProgress(savedProgress))

        val savedSettings = GameSettings(
            language = AppLanguage.BENGALI,
            graphicsQuality = GraphicsQuality.MEDIUM,
            masterVolume = 0.6f,
            musicVolume = 0.4f,
            ambienceVolume = 0.55f,
            wildlifeVolume = 0.45f,
            weatherVolume = 0.85f,
            sfxVolume = 0.75f,
            muted = false,
            controlMode = ControlMode.PRO_DUAL_ZONE,
            reducedMotion = true,
            highContrastHud = true,
            showControlHints = false,
            tutorialCompleted = true
        )
        assertTrue(store.saveSettings(savedSettings))

        val reloadedStore = AtomicJsonStore(dir)
        val loadedProgress = reloadedStore.loadProgress()
        val loadedSettings = reloadedStore.loadSettings()

        assertEquals(1520, loadedProgress.bestSingleRunDistanceMeters)
        assertEquals(3280, loadedProgress.totalDistanceMeters)
        assertEquals(54, loadedProgress.totalFragments)
        assertEquals(4820, loadedProgress.highScore(WorldId.GOLDEN_DUNES))
        assertEquals(WorldId.NEON_FRONTIER, loadedProgress.selectedWorldId)
        assertTrue(AbilityType.GLIDE in loadedProgress.unlockedAbilities)
        assertTrue(WorldId.NEON_FRONTIER in loadedProgress.unlockedWorldIds)

        assertEquals(AppLanguage.BENGALI, loadedSettings.language)
        assertEquals(GraphicsQuality.MEDIUM, loadedSettings.graphicsQuality)
        assertEquals(ControlMode.PRO_DUAL_ZONE, loadedSettings.controlMode)
        assertEquals(0.6f, loadedSettings.masterVolume, 0.01f)
        assertTrue(loadedSettings.reducedMotion)
        assertTrue(loadedSettings.highContrastHud)
        assertFalse(loadedSettings.showControlHints)
        assertTrue(loadedSettings.tutorialCompleted)
    }

    @Test
    fun `corrupted primary save recovers gracefully from backup or clean default`() {
        val dir = tempFolder.newFolder("corrupt_recovery")
        val store = AtomicJsonStore(dir)

        store.saveProgress(PlayerProgress(bestSingleRunDistanceMeters = 450, totalDistanceMeters = 450, totalFragments = 18))
        store.saveProgress(PlayerProgress(bestSingleRunDistanceMeters = 700, totalDistanceMeters = 700, totalFragments = 32))

        File(dir, "tepantor_progress.json").writeText("{corrupted:::not-json")
        val recoveredFromBak = store.loadProgress()
        assertEquals(450, recoveredFromBak.totalDistanceMeters)

        File(dir, "tepantor_progress.json.bak").writeText("%%%broken%%%")
        val recoveredDefault = store.loadProgress()
        assertEquals(0, recoveredDefault.totalDistanceMeters)
        assertEquals(setOf(WorldId.GOLDEN_DUNES), recoveredDefault.unlockedWorldIds)
    }

    @Test
    fun `four redesigned worlds preserve ids, bilingual titles, vista drawables, and auto graphics persistence`() {
        val worlds = com.android.nafijrahaman.tepantor.data.models.WorldCatalog.worlds
        assertEquals(4, worlds.size)
        assertEquals("Golden Dunes", worlds[0].englishName)
        assertEquals("Emerald Forest", worlds[1].englishName)
        assertEquals("Frozen Peaks", worlds[2].englishName)
        assertEquals("Forgotten Kingdom", worlds[3].englishName)
        assertEquals("সোনালী প্রান্তর", worlds[0].bengaliName)
        assertEquals("পান্না অরণ্য", worlds[1].bengaliName)
        assertEquals("তুষার শিখর", worlds[2].bengaliName)
        assertEquals("বিস্মৃত রাজ্য", worlds[3].bengaliName)

        val context = ApplicationProvider.getApplicationContext<Context>()
        worlds.forEach { w ->
            assertTrue("World ${w.englishName} must reference a valid drawable vista", w.artworkResId != 0)
            assertTrue(
                "Drawable resource for ${w.englishName} must resolve",
                context.resources.getResourceEntryName(w.artworkResId).startsWith("img_vista_")
            )
        }

        val dir = tempFolder.newFolder("auto_quality_roundtrip")
        val store = AtomicJsonStore(dir)
        assertEquals("Fresh settings should default to AUTO graphics", GraphicsQuality.AUTO, store.loadSettings().graphicsQuality)
        assertTrue(store.saveSettings(GameSettings(graphicsQuality = GraphicsQuality.AUTO)))
        assertEquals(GraphicsQuality.AUTO, store.loadSettings().graphicsQuality)
    }
}

