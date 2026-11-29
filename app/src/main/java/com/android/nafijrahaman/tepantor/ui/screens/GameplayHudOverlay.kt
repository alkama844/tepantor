package com.android.nafijrahaman.tepantor.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.nafijrahaman.tepantor.R
import com.android.nafijrahaman.tepantor.data.models.AppLanguage
import com.android.nafijrahaman.tepantor.data.models.GameMode
import com.android.nafijrahaman.tepantor.data.models.GameSettings
import com.android.nafijrahaman.tepantor.data.models.WorldCatalog
import com.android.nafijrahaman.tepantor.game.HudSnapshot
import com.android.nafijrahaman.tepantor.ui.theme.BengaliFontFamily
import com.android.nafijrahaman.tepantor.ui.theme.DuskGlass
import com.android.nafijrahaman.tepantor.ui.theme.DuskGlassHighContrast
import com.android.nafijrahaman.tepantor.ui.theme.DuskObsidian
import com.android.nafijrahaman.tepantor.ui.theme.EnchantedTeal
import com.android.nafijrahaman.tepantor.ui.theme.FrontierCyan
import com.android.nafijrahaman.tepantor.ui.theme.GoldenHorizon
import com.android.nafijrahaman.tepantor.ui.theme.HorizonMist
import com.android.nafijrahaman.tepantor.ui.theme.HorizonSand
import com.android.nafijrahaman.tepantor.ui.theme.JetBrainsMonoFont

/**
 * Minimal, unobstructed gameplay HUD.
 * Displays Score, Distance, Pause, optional Story objective, optional Surge button,
 * and a clean non-blocking World Unlocked celebration banner when crossing 600m / 1,500m / 2,500m.
 */
@Composable
fun GameplayHudOverlay(
    hud: HudSnapshot,
    settings: GameSettings,
    onPause: () -> Unit,
    onBoostTap: () -> Unit
) {
    val isBn = settings.language == AppLanguage.BENGALI
    val panelColor = if (settings.highContrastHud) {
        DuskGlassHighContrast
    } else {
        DuskGlass.copy(alpha = 0.42f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        // Top minimal strip: Score & Distance (left), Story Mission (center if active), Pause (right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                color = panelColor,
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.hud_score),
                            style = if (isBn) {
                                MaterialTheme.typography.bodyMedium.copy(fontFamily = BengaliFontFamily, fontSize = 10.sp)
                            } else {
                                MaterialTheme.typography.bodyMedium.copy(fontSize = 9.sp)
                            },
                            color = HorizonMist
                        )
                        Text(
                            text = hud.score.toString(),
                            fontFamily = JetBrainsMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = HorizonSand,
                            modifier = Modifier.testTag("hud_score_value")
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.hud_distance),
                            style = if (isBn) {
                                MaterialTheme.typography.bodyMedium.copy(fontFamily = BengaliFontFamily, fontSize = 10.sp)
                            } else {
                                MaterialTheme.typography.bodyMedium.copy(fontSize = 9.sp)
                            },
                            color = HorizonMist
                        )
                        Text(
                            text = "${hud.distanceMeters}m",
                            fontFamily = JetBrainsMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = GoldenHorizon,
                            modifier = Modifier.testTag("hud_distance_value")
                        )
                    }
                    if (hud.comboMultiplier > 1) {
                        Text(
                            text = "${hud.comboMultiplier}x",
                            fontFamily = JetBrainsMonoFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = GoldenHorizon
                        )
                    }
                }
            }

            // Story Mission tracker (Story Mode only)
            if (hud.mode == GameMode.STORY_MISSION && hud.missionTarget > 0) {
                Surface(
                    color = panelColor,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .width(210.dp)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = hud.missionTitle,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                                color = HorizonSand,
                                maxLines = 1
                            )
                            Text(
                                text = "${hud.missionProgress}/${hud.missionTarget}",
                                fontFamily = JetBrainsMonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = EnchantedTeal
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { (hud.missionProgress.toFloat() / hud.missionTarget.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = EnchantedTeal,
                            trackColor = DuskObsidian.copy(alpha = 0.65f)
                        )
                    }
                }
            }

            // Clean Pause IconButton
            Surface(
                color = panelColor,
                shape = CircleShape
            ) {
                IconButton(
                    onClick = onPause,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("hud_pause_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = stringResource(R.string.hud_pause_cd),
                        tint = HorizonSand
                    )
                }
            }
        }

        // Live mid-run World Unlocked celebration banner (non-blocking)
        val unlockedWorldId = hud.unlockedWorldBannerId
        if (unlockedWorldId != null && hud.unlockedWorldBannerAlpha > 0.02f) {
            val worldName = WorldCatalog.byId(unlockedWorldId).displayName(settings.language)
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 56.dp)
                    .alpha(hud.unlockedWorldBannerAlpha)
                    .testTag("hud_world_unlocked_banner"),
                color = DuskObsidian.copy(alpha = 0.78f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.2.dp, GoldenHorizon.copy(alpha = 0.85f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Explore,
                        contentDescription = worldName,
                        tint = GoldenHorizon,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.hud_world_unlocked, worldName),
                        style = if (isBn) {
                            MaterialTheme.typography.labelLarge.copy(fontFamily = BengaliFontFamily, fontSize = 12.sp, letterSpacing = 0.sp)
                        } else {
                            MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp)
                        },
                        color = GoldenHorizon
                    )
                }
            }
        } else if (hud.trickBannerText.isNotEmpty() && hud.trickBannerAlpha > 0.02f) {
            // Brief fading trick/artifact notification (non-blocking)
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (hud.mode == GameMode.STORY_MISSION) 62.dp else 48.dp)
                    .alpha(hud.trickBannerAlpha),
                color = DuskObsidian.copy(alpha = 0.56f),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = hud.trickBannerText,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    fontFamily = JetBrainsMonoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = GoldenHorizon
                )
            }
        }

        // Gentle first-time jump prompt: hides immediately and permanently after first jump
        AnimatedVisibility(
            visible = settings.showControlHints &&
                !settings.tutorialCompleted &&
                !hud.hasJumpedOnce &&
                hud.elapsedPlaySeconds < 4.5f,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp)
        ) {
            Surface(
                color = DuskObsidian.copy(alpha = 0.45f),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = stringResource(R.string.hud_first_jump_hint),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    style = if (isBn) {
                        MaterialTheme.typography.bodyMedium.copy(fontFamily = BengaliFontFamily, fontSize = 13.sp)
                    } else {
                        MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
                    },
                    color = HorizonSand
                )
            }
        }

        // Boost button & slim energy bar shown ONLY after Solar Surge is unlocked
        if (hud.boostUnlocked) {
            Column(
                modifier = Modifier.align(Alignment.BottomEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LinearProgressIndicator(
                    progress = { hud.energyRatio },
                    modifier = Modifier
                        .width(96.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (hud.isBoosting) FrontierCyan else GoldenHorizon,
                    trackColor = DuskObsidian.copy(alpha = 0.5f)
                )
                Button(
                    onClick = onBoostTap,
                    enabled = hud.boostReady,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("hud_boost_button"),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FrontierCyan.copy(alpha = 0.88f),
                        contentColor = DuskObsidian,
                        disabledContainerColor = panelColor,
                        disabledContentColor = HorizonMist.copy(alpha = 0.55f)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = stringResource(R.string.hud_boost_cd),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(if (hud.isBoosting) R.string.hud_surging else R.string.hud_surge),
                        style = if (isBn) {
                            MaterialTheme.typography.labelLarge.copy(fontFamily = BengaliFontFamily, fontSize = 12.sp, letterSpacing = 0.sp)
                        } else {
                            MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp)
                        }
                    )
                }
            }
        }
    }
}
