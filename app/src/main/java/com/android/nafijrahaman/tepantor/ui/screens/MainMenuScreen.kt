package com.android.nafijrahaman.tepantor.ui.screens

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.nafijrahaman.tepantor.R
import com.android.nafijrahaman.tepantor.data.models.AppLanguage
import com.android.nafijrahaman.tepantor.data.models.PlayerProgress
import com.android.nafijrahaman.tepantor.data.models.WorldCatalog
import com.android.nafijrahaman.tepantor.ui.components.FantasyPrimaryButton
import com.android.nafijrahaman.tepantor.ui.components.FantasySecondaryButton
import com.android.nafijrahaman.tepantor.ui.components.FantasyStatPill
import com.android.nafijrahaman.tepantor.ui.components.worldAccentColor
import com.android.nafijrahaman.tepantor.ui.theme.AntiqueBronze
import com.android.nafijrahaman.tepantor.ui.theme.BengaliFontFamily
import com.android.nafijrahaman.tepantor.ui.theme.DuskObsidian
import com.android.nafijrahaman.tepantor.ui.theme.GoldenHorizon
import com.android.nafijrahaman.tepantor.ui.theme.HorizonMist
import com.android.nafijrahaman.tepantor.ui.theme.HorizonSand
import com.android.nafijrahaman.tepantor.ui.theme.WarmAmber

/**
 * Atmospheric landscape main menu framing the live OpenGL ES 2.0 hand-painted horizon,
 * Traveler, and Eagle companion with gilded adventure branding and uncluttered controls.
 */
@Composable
fun MainMenuScreen(
    progress: PlayerProgress,
    language: AppLanguage,
    onPlayEndless: () -> Unit,
    onOpenStory: () -> Unit,
    onOpenWorlds: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val isBn = language == AppLanguage.BENGALI
    val activeWorld = WorldCatalog.byId(progress.selectedWorldId)
    val worldAccent = worldAccentColor(activeWorld.id)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    0.0f to DuskObsidian.copy(alpha = 0.78f),
                    0.38f to DuskObsidian.copy(alpha = 0.42f),
                    0.68f to DuskObsidian.copy(alpha = 0.10f),
                    1.0f to Color.Transparent
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 30.dp, vertical = 22.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top-left gilded adventure crest + dual-script title
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val res = LocalContext.current.resources
                    val emblemBitmap = remember(res) {
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeResource(res, R.drawable.ic_tepantor_logo, bounds)
                        var sample = 1
                        while (bounds.outWidth > 0 && (bounds.outWidth / sample) > 256) {
                            sample *= 2
                        }
                        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                        BitmapFactory.decodeResource(res, R.drawable.ic_tepantor_logo, opts)?.asImageBitmap()
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = DuskObsidian.copy(alpha = 0.85f),
                        border = BorderStroke(1.5.dp, GoldenHorizon.copy(alpha = 0.85f)),
                        shadowElevation = 6.dp
                    ) {
                        if (emblemBitmap != null) {
                            Image(
                                bitmap = emblemBitmap,
                                contentDescription = stringResource(R.string.app_english_name),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(RoundedCornerShape(15.dp))
                            )
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.app_english_name),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 31.sp,
                                letterSpacing = 1.6.sp
                            ),
                            color = HorizonSand
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = stringResource(R.string.app_bengali_name),
                            fontFamily = BengaliFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 20.sp,
                            lineHeight = 28.sp,
                            color = WarmAmber
                        )
                    }
                }

                // Subtle gilded underline & active realm pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(2.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(GoldenHorizon, Color.Transparent)
                                )
                            )
                    )
                    FantasyStatPill(
                        text = activeWorld.displayName(language),
                        accentColor = worldAccent,
                        isBn = isBn
                    )
                    if (progress.bestSingleRunDistanceMeters > 0) {
                        FantasyStatPill(
                            text = "${progress.bestSingleRunDistanceMeters}m",
                            accentColor = GoldenHorizon,
                            isBn = false
                        )
                    }
                }
            }

            // Bottom-left uncluttered fantasy action dock
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FantasyPrimaryButton(
                        text = stringResource(R.string.menu_play_endless),
                        icon = Icons.Rounded.PlayArrow,
                        onClick = onPlayEndless,
                        isBn = isBn,
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("play_endless_button"),
                        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp)
                    )

                    FantasySecondaryButton(
                        text = stringResource(R.string.menu_story_missions),
                        icon = Icons.Rounded.AutoStories,
                        onClick = onOpenStory,
                        isBn = isBn,
                        borderColor = GoldenHorizon.copy(alpha = 0.68f),
                        iconTint = GoldenHorizon,
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("story_button"),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FantasySecondaryButton(
                        text = stringResource(R.string.menu_worlds),
                        icon = Icons.Rounded.Explore,
                        onClick = onOpenWorlds,
                        isBn = isBn,
                        borderColor = AntiqueBronze.copy(alpha = 0.65f),
                        iconTint = HorizonMist,
                        modifier = Modifier.testTag("worlds_button"),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    )
                    FantasySecondaryButton(
                        text = stringResource(R.string.menu_progress),
                        icon = Icons.Rounded.BarChart,
                        onClick = onOpenProgress,
                        isBn = isBn,
                        borderColor = AntiqueBronze.copy(alpha = 0.65f),
                        iconTint = HorizonMist,
                        modifier = Modifier.testTag("progress_button"),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    )
                    FantasySecondaryButton(
                        text = stringResource(R.string.menu_settings),
                        icon = Icons.Rounded.Settings,
                        onClick = onOpenSettings,
                        isBn = isBn,
                        borderColor = AntiqueBronze.copy(alpha = 0.65f),
                        iconTint = HorizonMist,
                        modifier = Modifier.testTag("settings_button"),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}
