package com.android.nafijrahaman.tepantor.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.nafijrahaman.tepantor.R
import com.android.nafijrahaman.tepantor.data.models.AbilityType
import com.android.nafijrahaman.tepantor.data.models.AppLanguage
import com.android.nafijrahaman.tepantor.data.models.PlayerProgress
import com.android.nafijrahaman.tepantor.data.models.WorldCatalog
import com.android.nafijrahaman.tepantor.ui.components.FantasyHeaderBar
import com.android.nafijrahaman.tepantor.ui.components.FantasyPanel
import com.android.nafijrahaman.tepantor.ui.components.worldAccentColor
import com.android.nafijrahaman.tepantor.ui.theme.AntiqueBronze
import com.android.nafijrahaman.tepantor.ui.theme.BengaliFontFamily
import com.android.nafijrahaman.tepantor.ui.theme.DuskObsidian
import com.android.nafijrahaman.tepantor.ui.theme.EmeraldCanopy
import com.android.nafijrahaman.tepantor.ui.theme.GoldenHorizon
import com.android.nafijrahaman.tepantor.ui.theme.HorizonMist
import com.android.nafijrahaman.tepantor.ui.theme.HorizonSand
import com.android.nafijrahaman.tepantor.ui.theme.JetBrainsMonoFont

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
            .background(
                Brush.verticalGradient(
                    0f to DuskObsidian.copy(alpha = 0.90f),
                    1f to DuskObsidian.copy(alpha = 0.97f)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 14.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        FantasyHeaderBar(
            title = stringResource(R.string.progress_title),
            isBn = isBn,
            backTestTag = "progress_back_button",
            onBack = onBack
        )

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
                FantasyPanel(
                    modifier = Modifier.weight(1f),
                    borderColor = if (unlocked) EmeraldCanopy.copy(alpha = 0.68f) else AntiqueBronze.copy(alpha = 0.45f),
                    cornerRadius = 16.dp,
                    showCornerAccents = false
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
                            Icon(icon, contentDescription = ability.localizedTitle(language), tint = if (unlocked) EmeraldCanopy else HorizonMist, modifier = Modifier.size(22.dp))
                            Icon(
                                imageVector = if (unlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (unlocked) EmeraldCanopy else HorizonMist.copy(alpha = 0.6f),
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

        // World records with mini hand-painted vista banners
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
                val accent = worldAccentColor(world.id)
                FantasyPanel(
                    modifier = Modifier.weight(1f),
                    borderColor = if (unlocked) accent.copy(alpha = 0.55f) else AntiqueBronze.copy(alpha = 0.30f),
                    cornerRadius = 14.dp,
                    showCornerAccents = false
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                        ) {
                            Image(
                                painter = painterResource(id = world.artworkResId),
                                contentDescription = world.displayName(language),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(if (unlocked) 0.92f else 0.42f)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0f to Color.Transparent,
                                            1f to DuskObsidian.copy(alpha = 0.85f)
                                        )
                                    )
                            )
                        }
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = world.displayName(language),
                                style = if (isBn) MaterialTheme.typography.titleMedium.copy(fontFamily = BengaliFontFamily, fontSize = 13.sp) else MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp),
                                color = HorizonSand,
                                maxLines = 1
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
                                    color = accent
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
}

@Composable
private fun ProgressMetricCard(
    label: String,
    value: String,
    isBn: Boolean,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    FantasyPanel(
        modifier = modifier,
        borderColor = if (highlight) GoldenHorizon.copy(alpha = 0.72f) else AntiqueBronze.copy(alpha = 0.48f),
        cornerRadius = 14.dp,
        showCornerAccents = false
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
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
