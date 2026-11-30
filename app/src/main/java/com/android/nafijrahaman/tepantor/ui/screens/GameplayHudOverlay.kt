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
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.android.nafijrahaman.tepantor.game.powers.ActivePowerHud
import com.android.nafijrahaman.tepantor.ui.components.worldAccentColor
import com.android.nafijrahaman.tepantor.ui.theme.AntiqueBronze
import com.android.nafijrahaman.tepantor.ui.theme.BengaliFontFamily
import com.android.nafijrahaman.tepantor.ui.theme.DuskGlass
import com.android.nafijrahaman.tepantor.ui.theme.DuskGlassHighContrast
import com.android.nafijrahaman.tepantor.ui.theme.DuskObsidian
import com.android.nafijrahaman.tepantor.ui.theme.EmeraldCanopy
import com.android.nafijrahaman.tepantor.ui.theme.GlacialFrost
import com.android.nafijrahaman.tepantor.ui.theme.GoldenHorizon
import com.android.nafijrahaman.tepantor.ui.theme.HorizonMist
import com.android.nafijrahaman.tepantor.ui.theme.HorizonSand
import com.android.nafijrahaman.tepantor.ui.theme.JetBrainsMonoFont
import com.android.nafijrahaman.tepantor.ui.theme.WarmAmber

/**
 * Minimal, unobtrusive fantasy gameplay HUD.
 * Displays Score, Distance, Pause seal, optional Story objective ribbon, optional Surge button,
 * and a gilded non-blocking World Unlocked crest when crossing 600m / 1,500m / 2,500m.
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
        DuskGlass.copy(alpha = 0.48f)
    }
    val borderStroke = BorderStroke(
        width = 1.dp,
        color = if (settings.highContrastHud) GoldenHorizon.copy(alpha = 0.72f) else AntiqueBronze.copy(alpha = 0.55f)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        // Top minimal strip: Score & Distance (left), Story Mission (center if active), Pause seal (right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    color = panelColor,
                    shape = RoundedCornerShape(16.dp),
                    border = borderStroke
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 7.dp),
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
                                color = WarmAmber,
                                modifier = Modifier.testTag("hud_distance_value")
                            )
                        }
                        if (hud.comboMultiplier > 1) {
                            Surface(
                                color = GoldenHorizon.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, GoldenHorizon.copy(alpha = 0.65f))
                            ) {
                                Text(
                                    text = "${hud.comboMultiplier}x",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    fontFamily = JetBrainsMonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = WarmAmber
                                )
                            }
                        }
                    }
                }

                // Minimal read-only active magical power pills (auto-activated on pickup; no manual button)
                if (hud.activePowers.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.testTag("hud_active_powers_row")
                    ) {
                        hud.activePowers.forEach { powerHud ->
                            ActiveMagicalPowerPill(
                                powerHud = powerHud,
                                language = settings.language,
                                panelColor = panelColor
                            )
                        }
                    }
                }
            }

            // Story Mission tracker (Story Mode only)
            if (hud.mode == GameMode.STORY_MISSION && hud.missionTarget > 0) {
                Surface(
                    color = panelColor,
                    shape = RoundedCornerShape(16.dp),
                    border = borderStroke
                ) {
                    Column(
                        modifier = Modifier
                            .width(220.dp)
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = hud.missionTitle,
                                style = if (isBn) {
                                    MaterialTheme.typography.bodyMedium.copy(fontFamily = BengaliFontFamily, fontSize = 11.sp)
                                } else {
                                    MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp)
                                },
                                color = HorizonSand,
                                maxLines = 1
                            )
                            Text(
                                text = "${hud.missionProgress}/${hud.missionTarget}",
                                fontFamily = JetBrainsMonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = EmeraldCanopy
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { (hud.missionProgress.toFloat() / hud.missionTarget.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = EmeraldCanopy,
                            trackColor = DuskObsidian.copy(alpha = 0.65f)
                        )
                    }
                }
            }

            // Clean circular Pause seal
            Surface(
                color = panelColor,
                shape = CircleShape,
                border = borderStroke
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

        // Live mid-run World Unlocked celebration crest or subtle World Transition banner (non-blocking)
        val unlockedWorldId = hud.unlockedWorldBannerId
        val transitionWorldId = hud.worldTransitionBannerId
        if (unlockedWorldId != null && hud.unlockedWorldBannerAlpha > 0.02f) {
            val worldName = WorldCatalog.byId(unlockedWorldId).displayName(settings.language)
            val accent = worldAccentColor(unlockedWorldId)
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 58.dp)
                    .alpha(hud.unlockedWorldBannerAlpha)
                    .testTag("hud_world_unlocked_banner"),
                color = DuskObsidian.copy(alpha = 0.84f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.3.dp, accent.copy(alpha = 0.90f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Explore,
                        contentDescription = worldName,
                        tint = accent,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = stringResource(R.string.hud_world_unlocked, worldName),
                        style = if (isBn) {
                            MaterialTheme.typography.labelLarge.copy(fontFamily = BengaliFontFamily, fontSize = 12.sp, letterSpacing = 0.sp)
                        } else {
                            MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp)
                        },
                        color = accent
                    )
                }
            }
        } else if (transitionWorldId != null && hud.worldTransitionBannerAlpha > 0.02f) {
            val worldName = WorldCatalog.byId(transitionWorldId).displayName(settings.language)
            val accent = worldAccentColor(transitionWorldId)
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 56.dp)
                    .alpha(hud.worldTransitionBannerAlpha)
                    .testTag("hud_world_transition_banner"),
                color = DuskObsidian.copy(alpha = 0.72f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.72f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Explore,
                        contentDescription = worldName,
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(R.string.hud_world_entering, worldName),
                        style = if (isBn) {
                            MaterialTheme.typography.labelLarge.copy(fontFamily = BengaliFontFamily, fontSize = 11.sp, letterSpacing = 0.sp)
                        } else {
                            MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp)
                        },
                        color = HorizonSand
                    )
                }
            }
        } else if (hud.trickBannerText.isNotEmpty() && hud.trickBannerAlpha > 0.02f) {
            // Brief fading trick/artifact notification (non-blocking)
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (hud.mode == GameMode.STORY_MISSION) 64.dp else 50.dp)
                    .alpha(hud.trickBannerAlpha),
                color = DuskObsidian.copy(alpha = 0.62f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, AntiqueBronze.copy(alpha = 0.50f))
            ) {
                Text(
                    text = hud.trickBannerText,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    fontFamily = JetBrainsMonoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = WarmAmber
                )
            }
        }

        // Non-blocking right-edge folklore firework rocket warning pill (identical across all graphics tiers)
        AnimatedVisibility(
            visible = hud.rocketWarningActive,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 6.dp)
        ) {
            Surface(
                color = DuskObsidian.copy(alpha = 0.82f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.3.dp, WarmAmber.copy(alpha = (0.65f + hud.rocketWarningUrgency * 0.35f).coerceIn(0.6f, 1f))),
                modifier = Modifier.testTag("hud_rocket_warning_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = stringResource(R.string.hud_rocket_warning),
                        tint = WarmAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.hud_rocket_warning),
                        style = if (isBn) {
                            MaterialTheme.typography.labelLarge.copy(fontFamily = BengaliFontFamily, fontSize = 11.sp, letterSpacing = 0.sp)
                        } else {
                            MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp)
                        },
                        color = WarmAmber
                    )
                }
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
                color = DuskObsidian.copy(alpha = 0.56f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, AntiqueBronze.copy(alpha = 0.45f))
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
                    color = if (hud.isBoosting) GlacialFrost else GoldenHorizon,
                    trackColor = DuskObsidian.copy(alpha = 0.55f)
                )
                Button(
                    onClick = onBoostTap,
                    enabled = hud.boostReady,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("hud_boost_button"),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.dp,
                        if (hud.boostReady) WarmAmber.copy(alpha = 0.85f) else AntiqueBronze.copy(alpha = 0.4f)
                    ),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoldenHorizon.copy(alpha = 0.92f),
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

@Composable
private fun ActiveMagicalPowerPill(
    powerHud: ActivePowerHud,
    language: AppLanguage,
    panelColor: Color
) {
    val isBn = language == AppLanguage.BENGALI
    val pCol = powerHud.type.primaryColor
    val accent = Color(pCol.r, pCol.g, pCol.b, 1f)
    Surface(
        color = panelColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.72f)),
        modifier = Modifier.testTag("hud_power_${powerHud.type.key}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = powerHud.type.displayName(language),
                    style = if (isBn) {
                        MaterialTheme.typography.bodyMedium.copy(fontFamily = BengaliFontFamily, fontSize = 10.sp)
                    } else {
                        MaterialTheme.typography.bodyMedium.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    },
                    color = HorizonSand,
                    maxLines = 1
                )
                if (!powerHud.type.isTimed && powerHud.charges > 0) {
                    Text(
                        text = "${powerHud.charges}x",
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = accent
                    )
                }
            }
            if (powerHud.type.isTimed) {
                LinearProgressIndicator(
                    progress = { powerHud.remainingRatio.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .width(74.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = accent,
                    trackColor = DuskObsidian.copy(alpha = 0.65f)
                )
            }
        }
    }
}

