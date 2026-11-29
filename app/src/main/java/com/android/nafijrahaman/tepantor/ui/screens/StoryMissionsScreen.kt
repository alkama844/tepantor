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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.android.nafijrahaman.tepantor.ui.theme.BengaliFontFamily
import com.android.nafijrahaman.tepantor.ui.theme.DuskObsidian
import com.android.nafijrahaman.tepantor.ui.theme.DuskSurface
import com.android.nafijrahaman.tepantor.ui.theme.EnchantedTeal
import com.android.nafijrahaman.tepantor.ui.theme.GoldenHorizon
import com.android.nafijrahaman.tepantor.ui.theme.HorizonMist
import com.android.nafijrahaman.tepantor.ui.theme.HorizonSand
import com.android.nafijrahaman.tepantor.ui.theme.JetBrainsMonoFont
import com.android.nafijrahaman.tepantor.ui.theme.MutedOutline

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
            .background(DuskObsidian.copy(alpha = 0.92f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("story_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back_cd),
                        tint = HorizonSand
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.story_title),
                    style = if (isBn) {
                        MaterialTheme.typography.headlineMedium.copy(fontFamily = BengaliFontFamily, letterSpacing = 0.sp)
                    } else {
                        MaterialTheme.typography.headlineMedium
                    },
                    color = GoldenHorizon
                )
            }
            Text(
                text = stringResource(
                    R.string.story_completed_count,
                    progress.completedMissionIds.size,
                    MissionCatalog.missions.size
                ),
                fontFamily = if (isBn) BengaliFontFamily else JetBrainsMonoFont,
                fontSize = 12.sp,
                color = EnchantedTeal
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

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
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mission_card_${mission.id}"),
        color = DuskSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            when {
                completed -> EnchantedTeal.copy(alpha = 0.6f)
                worldUnlocked -> MutedOutline
                else -> MutedOutline.copy(alpha = 0.35f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                        color = GoldenHorizon
                    )
                    if (completed) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = EnchantedTeal,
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
                    color = EnchantedTeal
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            if (worldUnlocked) {
                Button(
                    onClick = onStart,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("start_mission_${mission.id}"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (completed) DuskObsidian else GoldenHorizon,
                        contentColor = if (completed) HorizonSand else DuskObsidian
                    )
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.story_start), modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(if (completed) R.string.story_replay else R.string.story_start),
                        style = if (isBn) {
                            MaterialTheme.typography.labelLarge.copy(fontFamily = BengaliFontFamily, fontSize = 12.sp, letterSpacing = 0.sp)
                        } else {
                            MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp)
                        }
                    )
                }
            } else {
                Surface(
                    color = DuskObsidian.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp)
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
