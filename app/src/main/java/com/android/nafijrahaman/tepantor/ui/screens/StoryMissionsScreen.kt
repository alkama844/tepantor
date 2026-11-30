package com.android.nafijrahaman.tepantor.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.nafijrahaman.tepantor.R
import com.android.nafijrahaman.tepantor.data.models.AppLanguage
import com.android.nafijrahaman.tepantor.data.models.MissionCatalog
import com.android.nafijrahaman.tepantor.data.models.PlayerProgress
import com.android.nafijrahaman.tepantor.data.models.StoryMission
import com.android.nafijrahaman.tepantor.data.models.WorldCatalog
import com.android.nafijrahaman.tepantor.ui.components.FantasyHeaderBar
import com.android.nafijrahaman.tepantor.ui.components.FantasyPanel
import com.android.nafijrahaman.tepantor.ui.components.FantasyPrimaryButton
import com.android.nafijrahaman.tepantor.ui.components.FantasySecondaryButton
import com.android.nafijrahaman.tepantor.ui.components.FantasyStatPill
import com.android.nafijrahaman.tepantor.ui.components.worldAccentColor
import com.android.nafijrahaman.tepantor.ui.theme.AntiqueBronze
import com.android.nafijrahaman.tepantor.ui.theme.BengaliFontFamily
import com.android.nafijrahaman.tepantor.ui.theme.DuskObsidian
import com.android.nafijrahaman.tepantor.ui.theme.EmeraldCanopy
import com.android.nafijrahaman.tepantor.ui.theme.HorizonMist
import com.android.nafijrahaman.tepantor.ui.theme.HorizonSand
import com.android.nafijrahaman.tepantor.ui.theme.JetBrainsMonoFont

@Composable
fun StoryMissionsScreen(
    progress: PlayerProgress,
    language: AppLanguage,
    onStartMission: (StoryMission) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isBn = language == AppLanguage.BENGALI

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to DuskObsidian.copy(alpha = 0.90f),
                    1f to DuskObsidian.copy(alpha = 0.97f)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        FantasyHeaderBar(
            title = stringResource(R.string.story_title),
            isBn = isBn,
            backTestTag = "story_back_button",
            onBack = onBack
        ) {
            FantasyStatPill(
                text = stringResource(
                    R.string.story_completed_count,
                    progress.completedMissionIds.size,
                    MissionCatalog.missions.size
                ),
                accentColor = EmeraldCanopy,
                isBn = isBn
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(MissionCatalog.missions, key = { it.id }) { mission ->
                val worldUnlocked = progress.isWorldUnlocked(mission.worldId)
                val completed = mission.id in progress.completedMissionIds
                StoryMissionRow(
                    mission = mission,
                    language = language,
                    worldUnlocked = worldUnlocked,
                    completed = completed,
                    onStart = { onStartMission(mission) }
                )
            }
        }
    }
}

@Composable
private fun StoryMissionRow(
    mission: StoryMission,
    language: AppLanguage,
    worldUnlocked: Boolean,
    completed: Boolean,
    onStart: () -> Unit
) {
    val isBn = language == AppLanguage.BENGALI
    val world = WorldCatalog.byId(mission.worldId)
    val accent = worldAccentColor(mission.worldId)

    FantasyPanel(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mission_card_${mission.id}"),
        borderColor = when {
            completed -> EmeraldCanopy.copy(alpha = 0.65f)
            worldUnlocked -> accent.copy(alpha = 0.55f)
            else -> AntiqueBronze.copy(alpha = 0.30f)
        },
        cornerRadius = 16.dp,
        showCornerAccents = false
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(
                            R.string.story_chapter_prefix,
                            mission.chapterNumber,
                            world.displayName(language)
                        ),
                        fontFamily = if (isBn) BengaliFontFamily else JetBrainsMonoFont,
                        fontSize = 10.sp,
                        color = accent
                    )
                    if (completed) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = EmeraldCanopy,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = mission.displayTitle(language),
                    style = if (isBn) {
                        MaterialTheme.typography.titleMedium.copy(fontFamily = BengaliFontFamily, lineHeight = 22.sp)
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                    color = HorizonSand
                )
                Text(
                    text = mission.objectiveLabel(language),
                    style = if (isBn) {
                        MaterialTheme.typography.bodyMedium.copy(fontFamily = BengaliFontFamily, lineHeight = 20.sp)
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    color = HorizonMist
                )
                Text(
                    text = stringResource(R.string.story_reward_prefix, mission.rewardLabel(language)),
                    style = if (isBn) {
                        MaterialTheme.typography.bodyMedium.copy(fontFamily = BengaliFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    } else {
                        MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    },
                    color = EmeraldCanopy
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            if (worldUnlocked) {
                if (completed) {
                    FantasySecondaryButton(
                        text = stringResource(R.string.story_replay),
                        icon = Icons.Rounded.PlayArrow,
                        onClick = onStart,
                        isBn = isBn,
                        borderColor = EmeraldCanopy.copy(alpha = 0.65f),
                        iconTint = EmeraldCanopy,
                        modifier = Modifier.testTag("start_mission_${mission.id}"),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    )
                } else {
                    FantasyPrimaryButton(
                        text = stringResource(R.string.story_start),
                        icon = Icons.Rounded.PlayArrow,
                        onClick = onStart,
                        isBn = isBn,
                        modifier = Modifier.testTag("start_mission_${mission.id}"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            } else {
                Surface(
                    color = DuskObsidian.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AntiqueBronze.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = stringResource(R.string.story_locked), tint = HorizonMist, modifier = Modifier.size(16.dp))
                        Text(
                            text = stringResource(R.string.story_locked),
                            style = if (isBn) {
                                MaterialTheme.typography.labelMedium.copy(fontFamily = BengaliFontFamily, fontSize = 11.sp)
                            } else {
                                MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp)
                            },
                            color = HorizonMist
                        )
                    }
                }
            }
        }
    }
}
