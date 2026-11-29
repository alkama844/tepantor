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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.nafijrahaman.tepantor.R
import com.android.nafijrahaman.tepantor.data.models.AppLanguage
import com.android.nafijrahaman.tepantor.data.models.PlayerProgress
import com.android.nafijrahaman.tepantor.ui.theme.BengaliFontFamily
import com.android.nafijrahaman.tepantor.ui.theme.DuskGlass
import com.android.nafijrahaman.tepantor.ui.theme.DuskObsidian
import com.android.nafijrahaman.tepantor.ui.theme.GoldenHorizon
import com.android.nafijrahaman.tepantor.ui.theme.HorizonMist
import com.android.nafijrahaman.tepantor.ui.theme.HorizonSand
import com.android.nafijrahaman.tepantor.ui.theme.MutedOutline

/**
 * Serene, minimal landscape main menu framing the live OpenGL ES 2.0 horizon
 * with clean bilingual branding and uncluttered action buttons.
 */
@Composable
fun MainMenuScreen(
    @Suppress("UNUSED_PARAMETER") progress: PlayerProgress,
    language: AppLanguage,
    onPlayEndless: () -> Unit,
    onOpenStory: () -> Unit,
    onOpenWorlds: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val isBn = language == AppLanguage.BENGALI
    val labelStyle = if (isBn) {
        MaterialTheme.typography.labelLarge.copy(fontFamily = BengaliFontFamily, letterSpacing = 0.sp, lineHeight = 20.sp)
    } else {
        MaterialTheme.typography.labelLarge
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    0.0f to DuskObsidian.copy(alpha = 0.72f),
                    0.42f to DuskObsidian.copy(alpha = 0.30f),
                    1.0f to Color.Transparent
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 32.dp, vertical = 24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Minimal dual-script game title
            Column {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.app_english_name),
                    style = MaterialTheme.typography.displayLarge,
                    color = HorizonSand
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.app_bengali_name),
                    fontFamily = BengaliFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 21.sp,
                    lineHeight = 28.sp,
                    color = GoldenHorizon
                )
            }

            // Clean uncluttered action dock
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onPlayEndless,
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("play_endless_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldenHorizon,
                            contentColor = DuskObsidian
                        ),
                        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.menu_play_endless),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.menu_play_endless),
                            style = labelStyle
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenStory,
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("story_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, GoldenHorizon.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = DuskGlass.copy(alpha = 0.50f),
                            contentColor = HorizonSand
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoStories,
                            contentDescription = stringResource(R.string.menu_story_missions),
                            tint = GoldenHorizon,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.menu_story_missions),
                            style = labelStyle
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SecondaryMenuPill(
                        label = stringResource(R.string.menu_worlds),
                        icon = Icons.Rounded.Explore,
                        tag = "worlds_button",
                        isBn = isBn,
                        onClick = onOpenWorlds
                    )
                    SecondaryMenuPill(
                        label = stringResource(R.string.menu_progress),
                        icon = Icons.Rounded.BarChart,
                        tag = "progress_button",
                        isBn = isBn,
                        onClick = onOpenProgress
                    )
                    SecondaryMenuPill(
                        label = stringResource(R.string.menu_settings),
                        icon = Icons.Rounded.Settings,
                        tag = "settings_button",
                        isBn = isBn,
                        onClick = onOpenSettings
                    )
                }
            }
        }
    }
}

@Composable
private fun SecondaryMenuPill(
    label: String,
    icon: ImageVector,
    tag: String,
    isBn: Boolean,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .height(48.dp)
            .testTag(tag),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MutedOutline.copy(alpha = 0.72f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = DuskGlass.copy(alpha = 0.44f),
            contentColor = HorizonSand
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = HorizonMist,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = if (isBn) {
                MaterialTheme.typography.labelLarge.copy(fontFamily = BengaliFontFamily, fontSize = 13.sp, letterSpacing = 0.sp)
            } else {
                MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp)
            }
        )
    }
}
