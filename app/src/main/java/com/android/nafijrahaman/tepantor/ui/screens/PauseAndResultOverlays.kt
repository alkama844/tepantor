package com.android.nafijrahaman.tepantor.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.android.nafijrahaman.tepantor.data.models.WorldCatalog
import com.android.nafijrahaman.tepantor.ui.theme.BengaliFontFamily
import com.android.nafijrahaman.tepantor.ui.theme.DuskObsidian
import com.android.nafijrahaman.tepantor.ui.theme.DuskSurface
import com.android.nafijrahaman.tepantor.ui.theme.DuskSurfaceVariant
import com.android.nafijrahaman.tepantor.ui.theme.EnchantedTeal
import com.android.nafijrahaman.tepantor.ui.theme.GoldenHorizon
import com.android.nafijrahaman.tepantor.ui.theme.HorizonMist
import com.android.nafijrahaman.tepantor.ui.theme.HorizonSand
import com.android.nafijrahaman.tepantor.ui.theme.JetBrainsMonoFont
import com.android.nafijrahaman.tepantor.ui.theme.MutedOutline
import com.android.nafijrahaman.tepantor.ui.viewmodel.LastRunBanner

@Composable
fun PauseOverlay(
    worldName: String,
    score: Int,
    distanceMeters: Int,
    language: AppLanguage,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onSettings: () -> Unit,
    onMainMenu: () -> Unit
) {
    val isBn = language == AppLanguage.BENGALI
    val titleStyle = if (isBn) {
        MaterialTheme.typography.headlineMedium.copy(fontFamily = BengaliFontFamily, letterSpacing = 0.sp)
    } else {
        MaterialTheme.typography.headlineMedium
    }
    val btnStyle = if (isBn) {
        MaterialTheme.typography.labelLarge.copy(fontFamily = BengaliFontFamily, fontSize = 13.sp, letterSpacing = 0.sp)
    } else {
        MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DuskObsidian.copy(alpha = 0.72f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 440.dp),
            color = DuskSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, GoldenHorizon.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.pause_title),
                    style = titleStyle,
                    color = GoldenHorizon
                )
                Text(
                    text = "$worldName  •  $score  •  ${distanceMeters}m",
                    fontFamily = if (isBn) BengaliFontFamily else JetBrainsMonoFont,
                    fontSize = 12.sp,
                    color = HorizonMist
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("pause_resume_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldenHorizon,
                        contentColor = DuskObsidian
                    )
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.pause_resume))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.pause_resume), style = btnStyle)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onRestart,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pause_restart_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MutedOutline)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.pause_restart), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.pause_restart), style = btnStyle)
                    }

                    OutlinedButton(
                        onClick = onSettings,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pause_settings_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MutedOutline)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.pause_settings), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.pause_settings), style = btnStyle)
                    }
                }

                OutlinedButton(
                    onClick = onMainMenu,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_main_menu_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MutedOutline)
                ) {
                    Icon(Icons.Rounded.Home, contentDescription = stringResource(R.string.pause_main_menu), modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.pause_main_menu), style = btnStyle)
                }
            }
        }
    }
}

@Composable
fun RunResultOverlay(
    banner: LastRunBanner,
    language: AppLanguage,
    canContinueNextMission: Boolean,
    onRetry: () -> Unit,
    onContinue: () -> Unit,
    onMainMenu: () -> Unit
) {
    val isBn = language == AppLanguage.BENGALI
    val result = banner.result
    val unlocks = banner.unlocks
    val world = WorldCatalog.byId(result.worldId)
    val accent = if (result.missionCompleted) EnchantedTeal else GoldenHorizon

    val titleStyle = if (isBn) {
        MaterialTheme.typography.headlineMedium.copy(fontFamily = BengaliFontFamily, letterSpacing = 0.sp)
    } else {
        MaterialTheme.typography.headlineMedium
    }
    val btnStyle = if (isBn) {
        MaterialTheme.typography.labelLarge.copy(fontFamily = BengaliFontFamily, fontSize = 13.sp, letterSpacing = 0.sp)
    } else {
        MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DuskObsidian.copy(alpha = 0.78f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 560.dp),
            color = DuskSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.2.dp, accent.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (result.missionCompleted) {
                                stringResource(R.string.result_mission_complete)
                            } else {
                                stringResource(R.string.result_journey_ended)
                            },
                            style = titleStyle,
                            color = accent
                        )
                        Text(
                            text = world.displayName(language),
                            style = if (isBn) {
                                MaterialTheme.typography.bodyMedium.copy(fontFamily = BengaliFontFamily)
                            } else {
                                MaterialTheme.typography.bodyMedium
                            },
                            color = HorizonMist
                        )
                    }
                    if (unlocks.isNewHighScore) {
                        Surface(
                            color = GoldenHorizon.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, GoldenHorizon)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.EmojiEvents,
                                    contentDescription = stringResource(R.string.result_new_record),
                                    tint = GoldenHorizon,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    stringResource(R.string.result_new_record),
                                    style = if (isBn) {
                                        MaterialTheme.typography.labelMedium.copy(fontFamily = BengaliFontFamily, fontSize = 11.sp)
                                    } else {
                                        MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp)
                                    },
                                    color = GoldenHorizon
                                )
                            }
                        }
                    }
                }

                // Single-run result metrics
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ResultStatChip(stringResource(R.string.hud_score), result.score.toString(), isBn, Modifier.weight(1f))
                    ResultStatChip(stringResource(R.string.hud_distance), "${result.distanceMeters}m", isBn, Modifier.weight(1f))
                    ResultStatChip(stringResource(R.string.result_fragments), result.fragmentsCollected.toString(), isBn, Modifier.weight(1f))
                    ResultStatChip(stringResource(R.string.result_flips), "${result.flipsLanded} (${result.bestCombo}x)", isBn, Modifier.weight(1f))
                }

                // Newly unlocked worlds or abilities callout
                if (unlocks.newlyUnlockedAbilities.isNotEmpty() || unlocks.newlyUnlockedWorlds.isNotEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = DuskSurfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, EnchantedTeal.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Stars, contentDescription = null, tint = EnchantedTeal, modifier = Modifier.size(22.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                unlocks.newlyUnlockedWorlds.forEach { worldId ->
                                    val wName = WorldCatalog.byId(worldId).displayName(language)
                                    Text(
                                        text = stringResource(R.string.result_world_unlocked, wName),
                                        style = if (isBn) {
                                            MaterialTheme.typography.titleMedium.copy(fontFamily = BengaliFontFamily)
                                        } else {
                                            MaterialTheme.typography.titleMedium
                                        },
                                        color = GoldenHorizon
                                    )
                                }
                                unlocks.newlyUnlockedAbilities.forEach { ability ->
                                    Text(
                                        text = stringResource(R.string.result_ability_unlocked, ability.localizedTitle(language)),
                                        style = if (isBn) {
                                            MaterialTheme.typography.titleMedium.copy(fontFamily = BengaliFontFamily)
                                        } else {
                                            MaterialTheme.typography.titleMedium
                                        },
                                        color = EnchantedTeal
                                    )
                                }
                            }
                        }
                    }
                }

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onMainMenu,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("result_main_menu_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MutedOutline)
                    ) {
                        Icon(Icons.Rounded.Home, contentDescription = stringResource(R.string.result_main_menu), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.result_main_menu), style = btnStyle)
                    }

                    Button(
                        onClick = onRetry,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("result_retry_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldenHorizon,
                            contentColor = DuskObsidian
                        )
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.result_retry), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.result_retry), style = btnStyle)
                    }

                    if (result.missionCompleted && canContinueNextMission) {
                        Button(
                            onClick = onContinue,
                            modifier = Modifier
                                .weight(1.1f)
                                .height(48.dp)
                                .testTag("result_continue_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EnchantedTeal,
                                contentColor = DuskObsidian
                            )
                        ) {
                            Text(stringResource(R.string.result_continue), style = btnStyle)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = stringResource(R.string.result_continue), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultStatChip(label: String, value: String, isBn: Boolean, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = DuskSurfaceVariant,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = if (isBn) {
                    MaterialTheme.typography.bodyMedium.copy(fontFamily = BengaliFontFamily, fontSize = 10.sp)
                } else {
                    MaterialTheme.typography.bodyMedium.copy(fontSize = 10.sp)
                },
                color = HorizonMist
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = HorizonSand
            )
        }
    }
}
