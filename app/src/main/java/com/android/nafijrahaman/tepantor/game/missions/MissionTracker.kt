package com.android.nafijrahaman.tepantor.game.missions

import com.android.nafijrahaman.tepantor.data.models.MissionObjectiveType
import com.android.nafijrahaman.tepantor.data.models.StoryMission

/**
 * Tracks real gameplay events against an active StoryMission objective.
 */
class MissionTracker {
    var activeMission: StoryMission? = null
        private set
    var currentProgress: Int = 0
        private set
    var isCompleted: Boolean = false
        private set

    fun start(mission: StoryMission?) {
        activeMission = mission
        currentProgress = 0
        isCompleted = false
    }

    fun updateFromGameplay(
        distanceMeters: Int,
        fragmentsCollected: Int,
        artifactsCollected: Int,
        flipsLanded: Int,
        glideSeconds: Float,
        bestCombo: Int
    ): Boolean {
        val mission = activeMission ?: return false
        val value = when (mission.objectiveType) {
            MissionObjectiveType.DISTANCE_METERS -> distanceMeters
            MissionObjectiveType.COLLECT_FRAGMENTS -> fragmentsCollected
            MissionObjectiveType.LAND_FLIPS -> flipsLanded
            MissionObjectiveType.GLIDE_SECONDS -> glideSeconds.toInt()
            MissionObjectiveType.TRICK_COMBO -> bestCombo
            MissionObjectiveType.COLLECT_ARTIFACTS -> artifactsCollected
        }
        currentProgress = value.coerceAtMost(mission.targetValue)
        if (!isCompleted && value >= mission.targetValue) {
            isCompleted = true
            return true // Newly completed on this frame!
        }
        return false
    }
}
