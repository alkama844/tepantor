package com.android.nafijrahaman.tepantor.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.nafijrahaman.tepantor.R
import com.android.nafijrahaman.tepantor.data.models.AppLanguage
import com.android.nafijrahaman.tepantor.data.models.PlayerProgress
import com.android.nafijrahaman.tepantor.data.models.WorldCatalog
import com.android.nafijrahaman.tepantor.data.models.WorldConfig
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.ui.components.FantasyHeaderBar
import com.android.nafijrahaman.tepantor.ui.components.FantasyPrimaryButton
import com.android.nafijrahaman.tepantor.ui.components.FantasySecondaryButton
import com.android.nafijrahaman.tepantor.ui.components.FantasyStatPill
import com.android.nafijrahaman.tepantor.ui.components.worldAccentColor
import com.android.nafijrahaman.tepantor.ui.theme.AntiqueBronze
import com.android.nafijrahaman.tepantor.ui.theme.BengaliFontFamily
import com.android.nafijrahaman.tepantor.ui.theme.DuskObsidian
import com.android.nafijrahaman.tepantor.ui.theme.DuskSurface
import com.android.nafijrahaman.tepantor.ui.theme.DuskSurfaceVariant
import com.android.nafijrahaman.tepantor.ui.theme.EmeraldCanopy
import com.android.nafijrahaman.tepantor.ui.theme.GoldenHorizon
import com.android.nafijrahaman.tepantor.ui.theme.HorizonMist
import com.android.nafijrahaman.tepantor.ui.theme.HorizonSand
import com.android.nafijrahaman.tepantor.ui.theme.JetBrainsMonoFont

@Composable
fun WorldSelectionScreen(
    progress: PlayerProgress,
    language: AppLanguage,
    onSelectWorld: (WorldId) -> Unit,
    onPlayWorld: (WorldId) -> Unit,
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
                    1f to DuskObsidian.copy(alpha = 0.96f)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        FantasyHeaderBar(
            title = stringResource(R.string.worlds_title),
            isBn = isBn,
            backTestTag = "worlds_back_button",
            onBack = onBack
        ) {
            FantasyStatPill(
                text = stringResource(R.string.worlds_best_run, progress.bestSingleRunDistanceMeters),
                accentColor = GoldenHorizon,
                isBn = isBn
            )
            FantasyStatPill(
                text = stringResource(R.string.worlds_unlocked_count, progress.unlockedWorldIds.size),
                accentColor = EmeraldCanopy,
                isBn = isBn
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        LazyRow(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(end = 16.dp)
        ) {
            items(WorldCatalog.worlds, key = { it.id.key }) { world ->
                WorldCard(
                    world = world,
                    language = language,
                    unlocked = progress.isWorldUnlocked(world.id),
                    selected = progress.selectedWorldId == world.id,
                    highScore = progress.highScore(world.id),
                    bestDistance = progress.bestDistance(world.id),
                    bestSingleRun = progress.bestSingleRunDistanceMeters,
                    onSelect = { onSelectWorld(world.id) },
                    onPlay = { onPlayWorld(world.id) }
                )
            }
        }
    }
}

@Composable
private fun WorldCard(
    world: WorldConfig,
    language: AppLanguage,
    unlocked: Boolean,
    selected: Boolean,
    highScore: Int,
    bestDistance: Int,
    bestSingleRun: Int,
    onSelect: () -> Unit,
    onPlay: () -> Unit
) {
    val isBn = language == AppLanguage.BENGALI
    val accent = worldAccentColor(world.id)
    val borderColor = when {
        selected -> accent
        unlocked -> AntiqueBronze.copy(alpha = 0.72f)
        else -> AntiqueBronze.copy(alpha = 0.36f)
    }

    Surface(
        modifier = Modifier
            .width(314.dp)
            .fillMaxHeight()
            .testTag("world_card_${world.id.key}"),
        color = DuskSurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to DuskSurfaceVariant.copy(alpha = 0.90f),
                        1f to DuskSurface
                    )
                )
        ) {
            // Illustrated hand-painted vista banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                Image(
                    painter = painterResource(id = world.artworkResId),
                    contentDescription = world.displayName(language),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (unlocked) 1f else 0.62f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to DuskObsidian.copy(alpha = 0.14f),
                                0.62f to Color.Transparent,
                                1f to DuskSurface
                            )
                        )
                )
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    color = DuskObsidian.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = stringResource(
                            R.string.worlds_card_badge,
                            world.index + 1,
                            world.phase.localizedLabel(language)
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        fontFamily = if (isBn) BengaliFontFamily else JetBrainsMonoFont,
                        fontSize = 10.sp,
                        color = accent
                    )
                }
                if (!unlocked) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                        color = DuskObsidian.copy(alpha = 0.80f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, AntiqueBronze.copy(alpha = 0.65f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = stringResource(R.string.worlds_locked_cd),
                            tint = GoldenHorizon,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(16.dp)
                        )
                    }
                } else if (selected) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                        color = DuskObsidian.copy(alpha = 0.80f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, accent)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = stringResource(R.string.worlds_active),
                            tint = accent,
                            modifier = Modifier
                                .padding(5.dp)
                                .size(18.dp)
                        )
                    }
                }
            }

            // World details & actions
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 15.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = world.displayName(language),
                        style = if (isBn) {
                            MaterialTheme.typography.titleLarge.copy(fontFamily = BengaliFontFamily, lineHeight = 26.sp)
                        } else {
                            MaterialTheme.typography.titleLarge
                        },
                        color = HorizonSand,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = world.displaySubtitle(language),
                        style = if (isBn) {
                            MaterialTheme.typography.bodyMedium.copy(fontFamily = BengaliFontFamily, fontSize = 12.sp, lineHeight = 18.sp)
                        } else {
                            MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
                        },
                        color = HorizonMist,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (unlocked) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.worlds_best_score, highScore),
                                fontFamily = if (isBn) BengaliFontFamily else JetBrainsMonoFont,
                                fontSize = 11.sp,
                                color = HorizonSand
                            )
                            Text(
                                text = stringResource(R.string.worlds_best_dist, bestDistance),
                                fontFamily = if (isBn) BengaliFontFamily else JetBrainsMonoFont,
                                fontSize = 11.sp,
                                color = accent
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FantasySecondaryButton(
                                text = stringResource(if (selected) R.string.worlds_active else R.string.worlds_preview),
                                icon = null,
                                onClick = onSelect,
                                isBn = isBn,
                                borderColor = if (selected) accent.copy(alpha = 0.8f) else AntiqueBronze.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("select_world_${world.id.key}"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            )
                            FantasyPrimaryButton(
                                text = stringResource(R.string.worlds_play),
                                icon = Icons.Rounded.PlayArrow,
                                onClick = onPlay,
                                isBn = isBn,
                                modifier = Modifier
                                    .weight(1.15f)
                                    .testTag("play_world_${world.id.key}"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    } else {
                        val reqDist = world.unlockRequirement.minSingleRunDistanceMeters.coerceAtLeast(1)
                        val progressFraction = (bestSingleRun.toFloat() / reqDist.toFloat()).coerceIn(0f, 1f)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp)),
                            color = DuskObsidian.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, AntiqueBronze.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Lock,
                                        contentDescription = stringResource(R.string.worlds_locked_cd),
                                        tint = accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = world.unlockRequirement.localizedSummary(language),
                                        style = if (isBn) {
                                            MaterialTheme.typography.bodyMedium.copy(fontFamily = BengaliFontFamily, fontSize = 12.sp, lineHeight = 17.sp)
                                        } else {
                                            MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp)
                                        },
                                        color = HorizonSand,
                                        maxLines = 2
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { progressFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = accent,
                                    trackColor = DuskSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
