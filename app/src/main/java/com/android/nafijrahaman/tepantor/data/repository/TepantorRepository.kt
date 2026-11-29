package com.android.nafijrahaman.tepantor.data.repository

import com.android.nafijrahaman.tepantor.data.local.AtomicJsonStore
import com.android.nafijrahaman.tepantor.data.models.AbilityType
import com.android.nafijrahaman.tepantor.data.models.GameSettings
import com.android.nafijrahaman.tepantor.data.models.MissionCatalog
import com.android.nafijrahaman.tepantor.data.models.PlayerProgress
import com.android.nafijrahaman.tepantor.data.models.RunUnlockSummary
import com.android.nafijrahaman.tepantor.data.models.WorldCatalog
import com.android.nafijrahaman.tepantor.data.models.WorldId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class TepantorRepository(
    private val store: AtomicJsonStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val stateLock = Any()

    private val _progress = MutableStateFlow(store.loadProgress())
    val progress: StateFlow<PlayerProgress> = _progress.asStateFlow()

    private val _settings = MutableStateFlow(store.loadSettings())
    val settings: StateFlow<GameSettings> = _settings.asStateFlow()

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        val updated = synchronized(stateLock) {
            val next = transform(_settings.value)
            _settings.value = next
            next
        }
        scope.launch { store.saveSettings(updated) }
    }

    fun selectWorld(worldId: WorldId) {
        val updated = synchronized(stateLock) {
            val current = _progress.value
            if (!current.isWorldUnlocked(worldId)) return
            val next = current.copy(selectedWorldId = worldId)
            _progress.value = next
            next
        }
        scope.launch { store.saveProgress(updated) }
    }

    /**
     * Evaluates single-run world unlock thresholds live during an active run:
     *  - World 1 (Golden Dunes): 0m (always unlocked)
     *  - World 2 (Enchanted Wilds): 600m in a single uninterrupted run
     *  - World 3 (Neon Frontier): 1,500m in a single uninterrupted run
     *  - World 4 (Beyond the Horizon): 2,500m in a single uninterrupted run
     *
     * Unlocks persist immediately and permanently across Game Over and app restarts.
     * Cumulative lifetime distance NEVER unlocks worlds.
     */
    fun unlockWorldsForSingleRunDistance(runDistanceMeters: Int): List<WorldId> {
        val clampedRunDistance = runDistanceMeters.coerceAtLeast(0)
        val result: Pair<PlayerProgress, List<WorldId>> = synchronized(stateLock) {
            val current = _progress.value
            val unlocked = current.unlockedWorldIds.toMutableSet()
            val newlyUnlocked = mutableListOf<WorldId>()

            for (world in WorldCatalog.worlds) {
                if (world.id in unlocked) continue
                val threshold = world.unlockRequirement.minSingleRunDistanceMeters
                if (clampedRunDistance >= threshold) {
                    unlocked.add(world.id)
                    newlyUnlocked.add(world.id)
                }
            }

            if (newlyUnlocked.isEmpty()) {
                return emptyList()
            }

            val updated = current.copy(
                bestSingleRunDistanceMeters = maxOf(current.bestSingleRunDistanceMeters, clampedRunDistance),
                unlockedWorldIds = unlocked
            )
            _progress.value = updated
            updated to newlyUnlocked.sortedBy { it.ordinal }
        }
        scope.launch { store.saveProgress(result.first) }
        return result.second
    }

    fun recordRunResult(
        worldId: WorldId,
        score: Int,
        distanceMeters: Int,
        fragmentsCollected: Int,
        artifactsCollected: Int,
        flipsLanded: Int,
        bestCombo: Int,
        completedMissionId: String? = null,
        alreadyUnlockedWorldsThisRun: Collection<WorldId> = emptyList()
    ): RunUnlockSummary {
        val clampedDistance = distanceMeters.coerceAtLeast(0)
        val (updated, summary) = synchronized(stateLock) {
            val current = _progress.value
            val previousHigh = current.highScore(worldId)
            val isNewHigh = score > previousHigh && score > 0

            val mission = MissionCatalog.byId(completedMissionId)
            val missionNewlyCompleted = mission != null && mission.id !in current.completedMissionIds
            val bonusFragments = if (missionNewlyCompleted) mission.reward.bonusFragments else 0

            val updatedHighScores = current.highScoresByWorld.toMutableMap().apply {
                this[worldId] = maxOf(previousHigh, score)
            }
            val updatedBestDistances = current.bestDistanceByWorld.toMutableMap().apply {
                this[worldId] = maxOf(current.bestDistance(worldId), clampedDistance)
            }
            val updatedCompletedMissions = current.completedMissionIds.toMutableSet().apply {
                if (mission != null) add(mission.id)
            }

            // Lifetime statistics (strictly separated from single-run world unlock logic)
            val newTotalDistance = current.totalDistanceMeters + clampedDistance
            val newTotalFragments = current.totalFragments + fragmentsCollected.coerceAtLeast(0) + bonusFragments
            val newTotalArtifacts = current.totalArtifacts + artifactsCollected.coerceAtLeast(0)
            val newTotalFlips = current.totalFlipsLanded + flipsLanded.coerceAtLeast(0)
            val newBestSingleRun = maxOf(current.bestSingleRunDistanceMeters, clampedDistance)

            val unlockedAbilities = current.unlockedAbilities.toMutableSet()
            mission?.reward?.abilityUnlock?.let { unlockedAbilities.add(it) }

            // Ability progression from play milestones
            if (newTotalDistance >= 300 || newTotalFragments >= 12) {
                unlockedAbilities.add(AbilityType.GLIDE)
            }
            if (newTotalDistance >= 700 || newTotalFlips >= 4) {
                unlockedAbilities.add(AbilityType.ENERGY_BOOST)
            }
            if (newTotalDistance >= 1400 || newTotalFragments >= 40) {
                unlockedAbilities.add(AbilityType.MAGNET)
            }

            // World unlock rule: STRICTLY single-run distance (never cumulative totalDistanceMeters)
            val unlockedWorlds = current.unlockedWorldIds.toMutableSet()
            for (world in WorldCatalog.worlds) {
                if (world.id in unlockedWorlds) continue
                if (clampedDistance >= world.unlockRequirement.minSingleRunDistanceMeters) {
                    unlockedWorlds.add(world.id)
                }
            }

            val unlockedAtFinish = unlockedWorlds - current.unlockedWorldIds
            val allNewlyUnlockedThisRun = (unlockedAtFinish + alreadyUnlockedWorldsThisRun)
                .distinct()
                .sortedBy { it.ordinal }
            val newlyUnlockedAbilities = (unlockedAbilities - current.unlockedAbilities)
                .sortedBy { it.ordinal }

            val nextProgress = current.copy(
                bestSingleRunDistanceMeters = newBestSingleRun,
                totalDistanceMeters = newTotalDistance,
                totalFragments = newTotalFragments,
                totalArtifacts = newTotalArtifacts,
                bestCombo = maxOf(current.bestCombo, bestCombo),
                totalFlipsLanded = newTotalFlips,
                runsCompleted = current.runsCompleted + 1,
                highScoresByWorld = updatedHighScores,
                bestDistanceByWorld = updatedBestDistances,
                completedMissionIds = updatedCompletedMissions,
                unlockedWorldIds = unlockedWorlds,
                unlockedAbilities = unlockedAbilities
            )
            _progress.value = nextProgress
            nextProgress to RunUnlockSummary(
                newlyUnlockedWorlds = allNewlyUnlockedThisRun,
                newlyUnlockedAbilities = newlyUnlockedAbilities,
                isNewHighScore = isNewHigh,
                missionNewlyCompleted = missionNewlyCompleted
            )
        }
        scope.launch { store.saveProgress(updated) }
        return summary
    }

    fun resetProgress() {
        val fresh = synchronized(stateLock) {
            val next = PlayerProgress()
            _progress.value = next
            next
        }
        scope.launch { store.saveProgress(fresh) }
    }

    fun persistNowBlocking() {
        val (p, s) = synchronized(stateLock) { _progress.value to _settings.value }
        store.saveProgress(p)
        store.saveSettings(s)
    }
}
