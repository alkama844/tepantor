package com.android.nafijrahaman.tepantor.data.local

import com.android.nafijrahaman.tepantor.data.models.AbilityType
import com.android.nafijrahaman.tepantor.data.models.AppLanguage
import com.android.nafijrahaman.tepantor.data.models.ControlMode
import com.android.nafijrahaman.tepantor.data.models.GameSettings
import com.android.nafijrahaman.tepantor.data.models.GraphicsQuality
import com.android.nafijrahaman.tepantor.data.models.PlayerProgress
import com.android.nafijrahaman.tepantor.data.models.WorldId
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * API 21-compatible atomic local JSON persistence with automatic backup, corruption recovery,
 * and backward-compatible schema migration (v1 -> v2).
 */
class AtomicJsonStore(private val storageDir: File) {

    private val progressFile = File(storageDir, "tepantor_progress.json")
    private val progressBackup = File(storageDir, "tepantor_progress.json.bak")
    private val settingsFile = File(storageDir, "tepantor_settings.json")
    private val settingsBackup = File(storageDir, "tepantor_settings.json.bak")

    private val writeLock = Any()

    fun loadProgress(): PlayerProgress {
        val raw = readWithFallback(progressFile, progressBackup) ?: return PlayerProgress()
        return parseProgressSafely(raw) ?: PlayerProgress()
    }

    fun saveProgress(progress: PlayerProgress): Boolean {
        val json = serializeProgress(progress).toString()
        return writeAtomically(progressFile, progressBackup, json)
    }

    fun loadSettings(): GameSettings {
        val raw = readWithFallback(settingsFile, settingsBackup) ?: return GameSettings()
        return parseSettingsSafely(raw) ?: GameSettings()
    }

    fun saveSettings(settings: GameSettings): Boolean {
        val json = serializeSettings(settings).toString()
        return writeAtomically(settingsFile, settingsBackup, json)
    }

    private fun readWithFallback(primary: File, backup: File): String? {
        synchronized(writeLock) {
            if (primary.exists() && primary.length() > 0L) {
                runCatching { primary.readText(Charsets.UTF_8) }
                    .getOrNull()
                    ?.takeIf { isValidJson(it) }
                    ?.let { return it }
            }
            if (backup.exists() && backup.length() > 0L) {
                runCatching { backup.readText(Charsets.UTF_8) }
                    .getOrNull()
                    ?.takeIf { isValidJson(it) }
                    ?.let { return it }
            }
            return null
        }
    }

    private fun writeAtomically(target: File, backup: File, content: String): Boolean {
        synchronized(writeLock) {
            return runCatching {
                if (!storageDir.exists()) {
                    storageDir.mkdirs()
                }
                val tmp = File(storageDir, "${target.name}.tmp")
                FileOutputStream(tmp).use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                    out.flush()
                    out.fd.sync()
                }
                if (target.exists() && target.length() > 0L) {
                    runCatching { target.copyTo(backup, overwrite = true) }
                }
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
                true
            }.getOrDefault(false)
        }
    }

    private fun isValidJson(raw: String): Boolean = runCatching {
        JSONObject(raw)
        true
    }.getOrDefault(false)

    companion object {
        private const val SCHEMA_VERSION = 2

        fun serializeProgress(p: PlayerProgress): JSONObject {
            val highScores = JSONObject()
            p.highScoresByWorld.forEach { (world, score) -> highScores.put(world.key, score) }

            val bestDistances = JSONObject()
            p.bestDistanceByWorld.forEach { (world, dist) -> bestDistances.put(world.key, dist) }

            val missions = JSONArray()
            p.completedMissionIds.forEach { missions.put(it) }

            val worlds = JSONArray()
            p.unlockedWorldIds.forEach { worlds.put(it.key) }

            val abilities = JSONArray()
            p.unlockedAbilities.forEach { abilities.put(it.key) }

            return JSONObject().apply {
                put("schemaVersion", SCHEMA_VERSION)
                put("bestSingleRunDistanceMeters", p.bestSingleRunDistanceMeters)
                put("totalDistanceMeters", p.totalDistanceMeters)
                put("totalFragments", p.totalFragments)
                put("totalArtifacts", p.totalArtifacts)
                put("bestCombo", p.bestCombo)
                put("totalFlipsLanded", p.totalFlipsLanded)
                put("runsCompleted", p.runsCompleted)
                put("highScoresByWorld", highScores)
                put("bestDistanceByWorld", bestDistances)
                put("completedMissionIds", missions)
                put("unlockedWorldIds", worlds)
                put("unlockedAbilities", abilities)
                put("selectedWorldId", p.selectedWorldId.key)
            }
        }

        fun parseProgressSafely(raw: String): PlayerProgress? = runCatching {
            val obj = JSONObject(raw)
            val highScores = mutableMapOf<WorldId, Int>()
            obj.optJSONObject("highScoresByWorld")?.let { hs ->
                for (world in WorldId.entries) {
                    if (hs.has(world.key)) {
                        highScores[world] = hs.optInt(world.key, 0).coerceAtLeast(0)
                    }
                }
            }

            val bestDistances = mutableMapOf<WorldId, Int>()
            obj.optJSONObject("bestDistanceByWorld")?.let { bd ->
                for (world in WorldId.entries) {
                    if (bd.has(world.key)) {
                        bestDistances[world] = bd.optInt(world.key, 0).coerceAtLeast(0)
                    }
                }
            }

            val completedMissions = mutableSetOf<String>()
            obj.optJSONArray("completedMissionIds")?.let { arr ->
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf { it.isNotBlank() }?.let { completedMissions.add(it) }
                }
            }

            // Preserve all previously unlocked worlds across schema upgrades; World 1 always unlocked.
            val unlockedWorlds = mutableSetOf(WorldId.GOLDEN_DUNES)
            obj.optJSONArray("unlockedWorldIds")?.let { arr ->
                for (i in 0 until arr.length()) {
                    unlockedWorlds.add(WorldId.fromKey(arr.optString(i)))
                }
            }

            val unlockedAbilities = mutableSetOf<AbilityType>()
            obj.optJSONArray("unlockedAbilities")?.let { arr ->
                for (i in 0 until arr.length()) {
                    AbilityType.fromKey(arr.optString(i))?.let { unlockedAbilities.add(it) }
                }
            }

            val maxWorldBest = bestDistances.values.maxOrNull() ?: 0
            val bestSingleRun = if (obj.has("bestSingleRunDistanceMeters")) {
                maxOf(obj.optInt("bestSingleRunDistanceMeters", 0).coerceAtLeast(0), maxWorldBest)
            } else {
                // Backward-compatible migration from schema v1
                maxWorldBest
            }

            val selectedWorld = WorldId.fromKey(obj.optString("selectedWorldId"))
            PlayerProgress(
                bestSingleRunDistanceMeters = bestSingleRun,
                totalDistanceMeters = obj.optInt("totalDistanceMeters", 0).coerceAtLeast(0),
                totalFragments = obj.optInt("totalFragments", 0).coerceAtLeast(0),
                totalArtifacts = obj.optInt("totalArtifacts", 0).coerceAtLeast(0),
                bestCombo = obj.optInt("bestCombo", 1).coerceAtLeast(1),
                totalFlipsLanded = obj.optInt("totalFlipsLanded", 0).coerceAtLeast(0),
                runsCompleted = obj.optInt("runsCompleted", 0).coerceAtLeast(0),
                highScoresByWorld = highScores,
                bestDistanceByWorld = bestDistances,
                completedMissionIds = completedMissions,
                unlockedWorldIds = unlockedWorlds,
                unlockedAbilities = unlockedAbilities,
                selectedWorldId = if (selectedWorld in unlockedWorlds) selectedWorld else WorldId.GOLDEN_DUNES
            )
        }.getOrNull()

        fun serializeSettings(s: GameSettings): JSONObject = JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("language", s.language.key)
            put("graphicsQuality", s.graphicsQuality.key)
            put("masterVolume", s.masterVolume.toDouble())
            put("musicVolume", s.musicVolume.toDouble())
            put("ambienceVolume", s.ambienceVolume.toDouble())
            put("wildlifeVolume", s.wildlifeVolume.toDouble())
            put("weatherVolume", s.weatherVolume.toDouble())
            put("sfxVolume", s.sfxVolume.toDouble())
            put("muted", s.muted)
            put("controlMode", s.controlMode.key)
            put("reducedMotion", s.reducedMotion)
            put("highContrastHud", s.highContrastHud)
            put("showControlHints", s.showControlHints)
            put("tutorialCompleted", s.tutorialCompleted)
        }

        fun parseSettingsSafely(raw: String): GameSettings? = runCatching {
            val obj = JSONObject(raw)
            GameSettings(
                language = AppLanguage.fromKey(obj.optString("language", AppLanguage.ENGLISH.key)),
                graphicsQuality = GraphicsQuality.fromKey(obj.optString("graphicsQuality")),
                masterVolume = obj.optDouble("masterVolume", 0.85).toFloat().coerceIn(0f, 1f),
                musicVolume = obj.optDouble("musicVolume", 0.55).toFloat().coerceIn(0f, 1f),
                ambienceVolume = obj.optDouble("ambienceVolume", 0.60).toFloat().coerceIn(0f, 1f),
                wildlifeVolume = obj.optDouble("wildlifeVolume", 0.55).toFloat().coerceIn(0f, 1f),
                weatherVolume = obj.optDouble("weatherVolume", 0.50).toFloat().coerceIn(0f, 1f),
                sfxVolume = obj.optDouble("sfxVolume", 0.85).toFloat().coerceIn(0f, 1f),
                muted = obj.optBoolean("muted", false),
                controlMode = ControlMode.fromKey(obj.optString("controlMode")),
                reducedMotion = obj.optBoolean("reducedMotion", false),
                highContrastHud = obj.optBoolean("highContrastHud", false),
                showControlHints = obj.optBoolean("showControlHints", true),
                tutorialCompleted = obj.optBoolean("tutorialCompleted", false)
            )
        }.getOrNull()
    }
}
