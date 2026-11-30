package com.android.nafijrahaman.tepantor.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.nafijrahaman.tepantor.R
import com.android.nafijrahaman.tepantor.data.models.AppLanguage
import com.android.nafijrahaman.tepantor.data.models.WorldCatalog
import com.android.nafijrahaman.tepantor.ui.components.FantasyOrnamentalDivider
import com.android.nafijrahaman.tepantor.ui.components.FantasyPanel
import com.android.nafijrahaman.tepantor.ui.components.FantasyPrimaryButton
import com.android.nafijrahaman.tepantor.ui.components.FantasySecondaryButton
import com.android.nafijrahaman.tepantor.ui.theme.AntiqueBronze
import com.android.nafijrahaman.tepantor.ui.theme.BengaliFontFamily
import com.android.nafijrahaman.tepantor.ui.theme.DuskObsidian
import com.android.nafijrahaman.tepantor.ui.theme.DuskSurfaceVariant
import com.android.nafijrahaman.tepantor.ui.theme.EmeraldCanopy
import com.android.nafijrahaman.tepantor.ui.theme.GoldenHorizon
import com.android.nafijrahaman.tepantor.ui.theme.HorizonMist
import com.android.nafijrahaman.tepantor.ui.theme.HorizonSand
import com.android.nafijrahaman.tepantor.ui.theme.JetBrainsMonoFont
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DuskObsidian.copy(alpha = 0.74f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        FantasyPanel(
            modifier = Modifier.widthIn(max = 440.dp),
            borderColor = GoldenHorizon.copy(alpha = 0.65f),
            borderWidth = 1.2.dp,
            cornerRadius = 22.dp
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
                FantasyOrnamentalDivider()

                FantasyPrimaryButton(
                    text = stringResource(R.string.pause_resume),
                    icon = Icons.Rounded.PlayArrow,
                    onClick = onResume,
                    isBn = isBn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("pause_resume_button")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FantasySecondaryButton(
                        text = stringResource(R.string.pause_restart),
                        icon = Icons.Rounded.Refresh,
                        onClick = onRestart,
                        isBn = isBn,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pause_restart_button"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    )

                    FantasySecondaryButton(
                        text = stringResource(R.string.pause_settings),
                        icon = Icons.Rounded.Settings,
                        onClick = onSettings,
                        isBn = isBn,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pause_settings_button"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    )
                }

                FantasySecondaryButton(
                    text = stringResource(R.string.pause_main_menu),
                    icon = Icons.Rounded.Home,
                    onClick = onMainMenu,
                    isBn = isBn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pause_main_menu_button")
                )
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
    val accent = if (result.missionCompleted) EmeraldCanopy else GoldenHorizon

    val titleStyle = if (isBn) {
        MaterialTheme.typography.headlineMedium.copy(fontFamily = BengaliFontFamily, letterSpacing = 0.sp)
    } else {
        MaterialTheme.typography.headlineMedium
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DuskObsidian.copy(alpha = 0.80f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        FantasyPanel(
            modifier = Modifier.widthIn(max = 580.dp),
            borderColor = accent.copy(alpha = 0.72f),
            borderWidth = 1.3.dp,
            cornerRadius = 22.dp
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

                FantasyOrnamentalDivider(color = accent.copy(alpha = 0.5f))

                // Single-run result metrics (2 clean compact rows for landscape clarity)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ResultStatChip(stringResource(R.string.hud_score), result.score.toString(), isBn, Modifier.weight(1f))
                    ResultStatChip(stringResource(R.string.hud_distance), "${result.distanceMeters}m", isBn, Modifier.weight(1f))
                    ResultStatChip(
                        stringResource(R.string.result_worlds_visited),
                        result.worldsVisited.size.coerceAtLeast(1).toString(),
                        isBn,
                        Modifier.weight(1f).testTag("result_worlds_visited_value")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ResultStatChip(stringResource(R.string.result_fragments), result.fragmentsCollected.toString(), isBn, Modifier.weight(1f))
                    ResultStatChip(
                        stringResource(R.string.result_powers_collected),
                        result.powersCollected.toString(),
                        isBn,
                        Modifier.weight(1f).testTag("result_powers_collected_value")
                    )
                    ResultStatChip(stringResource(R.string.result_flips), "${result.flipsLanded} (${result.bestCombo}x)", isBn, Modifier.weight(1f))
                }

                // Newly unlocked worlds or abilities callout
                if (unlocks.newlyUnlockedAbilities.isNotEmpty() || unlocks.newlyUnlockedWorlds.isNotEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = DuskObsidian.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, EmeraldCanopy.copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Stars, contentDescription = null, tint = EmeraldCanopy, modifier = Modifier.size(22.dp))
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
                                        color = EmeraldCanopy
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
                    FantasySecondaryButton(
                        text = stringResource(R.string.result_main_menu),
                        icon = Icons.Rounded.Home,
                        onClick = onMainMenu,
                        isBn = isBn,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("result_main_menu_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    )

                    FantasyPrimaryButton(
                        text = stringResource(R.string.result_retry),
                        icon = Icons.Rounded.Refresh,
                        onClick = onRetry,
                        isBn = isBn,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("result_retry_button"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    )

                    if (result.missionCompleted && canContinueNextMission) {
                        FantasyPrimaryButton(
                            text = stringResource(R.string.result_continue),
                            icon = Icons.AutoMirrored.Rounded.ArrowForward,
                            onClick = onContinue,
                            isBn = isBn,
                            accentGradient = listOf(Color(0xFF7BE8B4), EmeraldCanopy, Color(0xFF2D9C6C)),
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("result_continue_button"),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        )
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
        color = DuskSurfaceVariant.copy(alpha = 0.85f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, AntiqueBronze.copy(alpha = 0.45f))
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
