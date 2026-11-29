package com.android.nafijrahaman.tepantor.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.TrackChanges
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
import com.android.nafijrahaman.tepantor.data.models.AbilityType
import com.android.nafijrahaman.tepantor.data.models.AppLanguage
import com.android.nafijrahaman.tepantor.data.models.PlayerProgress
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

@Composable
fun ProgressScreen(
    progress: PlayerProgress,
    language: AppLanguage,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isBn = language == AppLanguage.BENGALI
    val sectionStyle = if (isBn) {
        MaterialTheme.typography.labelLarge.copy(fontFamily = BengaliFontFamily, letterSpacing = 0.sp)
    } else {
        MaterialTheme.typography.labelLarge
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DuskObsidian.copy(alpha = 0.92f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 14.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("progress_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back_cd),
                    tint = HorizonSand
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.progress_title),
                style = if (isBn) {
                    MaterialTheme.typography.headlineMedium.copy(fontFamily = BengaliFontFamily, letterSpacing = 0.sp)
                } else {
                    MaterialTheme.typography.headlineMedium
                },
                color = GoldenHorizon
            )
        }

        // Clear separation: Best Single Run (unlocks worlds) vs Lifetime stats
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ProgressMetricCard(stringResource(R.string.progress_best_run), "${progress.bestSingleRunDistanceMeters}m", isBn, Modifier.weight(1f), highlight = true)
            ProgressMetricCard(stringResource(R.string.progress_total_distance), "${progress.totalDistanceMeters}m", isBn, Modifier.weight(1f))
            ProgressMetricCard(stringResource(R.string.progress_fragments), progress.totalFragments.toString(), isBn, Modifier.weight(1f))
            ProgressMetricCard(stringResource(R.string.progress_artifacts), progress.totalArtifacts.toString(), isBn, Modifier.weight(1f))
            ProgressMetricCard(stringResource(R.string.progress_flips), progress.totalFlipsLanded.toString(), isBn, Modifier.weight(1f))
            ProgressMetricCard(stringResource(R.string.progress_best_combo), "${progress.bestCombo}x", isBn, Modifier.weight(1f))
        }

        // Special abilities
        Text(
            text = stringResource(R.string.progress_abilities_title),
            style = sectionStyle,
            color = GoldenHorizon
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AbilityType.entries.forEach { ability ->
                val unlocked = progress.isAbilityUnlocked(ability)
                val icon = when (ability) {
                    AbilityType.GLIDE -> Icons.Rounded.Air
                    AbilityType.ENERGY_BOOST -> Icons.Rounded.Bolt
                    AbilityType.MAGNET -> Icons.Rounded.TrackChanges
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    color = DuskSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (unlocked) EnchantedTeal.copy(alpha = 0.65f) else MutedOutline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(icon, contentDescription = ability.localizedTitle(language), tint = if (unlocked) EnchantedTeal else HorizonMist, modifier = Modifier.size(22.dp))
                            Icon(
                                imageVector = if (unlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (unlocked) EnchantedTeal else HorizonMist.copy(alpha = 0.6f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = ability.localizedTitle(language),
                            style = if (isBn) MaterialTheme.typography.titleMedium.copy(fontFamily = BengaliFontFamily) else MaterialTheme.typography.titleMedium,
                            color = HorizonSand
                        )
                        Text(
                            text = ability.localizedDescription(language),
                            style = if (isBn) MaterialTheme.typography.bodyMedium.copy(fontFamily = BengaliFontFamily, lineHeight = 18.sp) else MaterialTheme.typography.bodyMedium,
                            color = HorizonMist
                        )
                    }
                }
            }
        }

        // World records
        Text(
            text = stringResource(R.string.progress_worlds_title),
            style = sectionStyle,
            color = GoldenHorizon
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WorldCatalog.worlds.forEach { world ->
                val unlocked = progress.isWorldUnlocked(world.id)
                Surface(
                    modifier = Modifier.weight(1f),
                    color = DuskSurfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (unlocked) MutedOutline else MutedOutline.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = world.displayName(language),
                            style = if (isBn) MaterialTheme.typography.titleMedium.copy(fontFamily = BengaliFontFamily) else MaterialTheme.typography.titleMedium,
                            color = HorizonSand
                        )
                        if (unlocked) {
                            Text(
                                text = stringResource(R.string.progress_high_score, progress.highScore(world.id)),
                                fontFamily = if (isBn) BengaliFontFamily else JetBrainsMonoFont,
                                fontSize = 11.sp,
                                color = GoldenHorizon
                            )
                            Text(
                                text = stringResource(R.string.progress_world_best_run, progress.bestDistance(world.id)),
                                fontFamily = if (isBn) BengaliFontFamily else JetBrainsMonoFont,
                                fontSize = 11.sp,
                                color = EnchantedTeal
                            )
                        } else {
                            Text(
                                text = world.unlockRequirement.localizedSummary(language),
                                fontFamily = if (isBn) BengaliFontFamily else JetBrainsMonoFont,
                                fontSize = 10.sp,
                                color = HorizonMist
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressMetricCard(
    label: String,
    value: String,
    isBn: Boolean,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    Surface(
        modifier = modifier,
        color = DuskSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (highlight) GoldenHorizon.copy(alpha = 0.65f) else MutedOutline.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = if (isBn) {
                    MaterialTheme.typography.bodyMedium.copy(fontFamily = BengaliFontFamily, fontSize = 10.sp)
                } else {
                    MaterialTheme.typography.bodyMedium.copy(fontSize = 9.sp)
                },
                color = if (highlight) GoldenHorizon else HorizonMist
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = if (highlight) GoldenHorizon else HorizonSand
            )
        }
    }
}
