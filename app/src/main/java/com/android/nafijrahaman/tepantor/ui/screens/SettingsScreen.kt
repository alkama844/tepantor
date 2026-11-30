package com.android.nafijrahaman.tepantor.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.nafijrahaman.tepantor.R
import com.android.nafijrahaman.tepantor.data.models.AppLanguage
import com.android.nafijrahaman.tepantor.data.models.ControlMode
import com.android.nafijrahaman.tepantor.data.models.GameSettings
import com.android.nafijrahaman.tepantor.data.models.GraphicsQuality
import com.android.nafijrahaman.tepantor.ui.components.FantasyHeaderBar
import com.android.nafijrahaman.tepantor.ui.components.FantasyPanel
import com.android.nafijrahaman.tepantor.ui.components.FantasySecondaryButton
import com.android.nafijrahaman.tepantor.ui.theme.AntiqueBronze
import com.android.nafijrahaman.tepantor.ui.theme.BengaliFontFamily
import com.android.nafijrahaman.tepantor.ui.theme.CrimsonScarf
import com.android.nafijrahaman.tepantor.ui.theme.DuskObsidian
import com.android.nafijrahaman.tepantor.ui.theme.DuskSurface
import com.android.nafijrahaman.tepantor.ui.theme.EmeraldCanopy
import com.android.nafijrahaman.tepantor.ui.theme.GoldenHorizon
import com.android.nafijrahaman.tepantor.ui.theme.HorizonMist
import com.android.nafijrahaman.tepantor.ui.theme.HorizonSand
import com.android.nafijrahaman.tepantor.ui.theme.JetBrainsMonoFont
import com.android.nafijrahaman.tepantor.ui.theme.MutedOutline

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: GameSettings,
    onLanguageChange: (AppLanguage) -> Unit,
    onQualityChange: (GraphicsQuality) -> Unit,
    onControlModeChange: (ControlMode) -> Unit,
    onMasterVolumeChange: (Float) -> Unit,
    onMusicVolumeChange: (Float) -> Unit,
    onAmbienceVolumeChange: (Float) -> Unit,
    onWildlifeVolumeChange: (Float) -> Unit,
    onWeatherVolumeChange: (Float) -> Unit,
    onSfxVolumeChange: (Float) -> Unit,
    onMuteChange: (Boolean) -> Unit,
    onReducedMotionChange: (Boolean) -> Unit,
    onHighContrastHudChange: (Boolean) -> Unit,
    onControlHintsChange: (Boolean) -> Unit,
    onResetProgress: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isBn = settings.language == AppLanguage.BENGALI
    var showResetConfirm by remember { mutableStateOf(false) }
    var showControlsGuide by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to DuskObsidian.copy(alpha = 0.92f),
                    1f to DuskObsidian.copy(alpha = 0.98f)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 14.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        FantasyHeaderBar(
            title = stringResource(R.string.settings_title),
            isBn = isBn,
            backTestTag = "settings_back_button",
            onBack = onBack
        ) {
            FantasySecondaryButton(
                text = stringResource(R.string.controls_guide_title),
                icon = Icons.Rounded.TouchApp,
                onClick = { showControlsGuide = true },
                isBn = isBn,
                borderColor = GoldenHorizon.copy(alpha = 0.65f),
                iconTint = GoldenHorizon,
                modifier = Modifier.testTag("settings_controls_guide_button"),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            )

            FantasySecondaryButton(
                text = stringResource(R.string.settings_reset_save),
                icon = Icons.Rounded.DeleteForever,
                onClick = { showResetConfirm = true },
                isBn = isBn,
                borderColor = CrimsonScarf.copy(alpha = 0.72f),
                iconTint = CrimsonScarf,
                contentColor = CrimsonScarf,
                modifier = Modifier.testTag("settings_reset_button"),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            )
        }

        // Two-column landscape settings layout
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left column: Language, Adaptive Graphics, Controls & Accessibility
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingsCard(title = stringResource(R.string.settings_language), isBn = isBn) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = settings.language == lang
                            FilterChip(
                                selected = selected,
                                onClick = { onLanguageChange(lang) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("language_${lang.key}"),
                                label = {
                                    Text(
                                        text = lang.nativeLabel,
                                        fontFamily = if (lang == AppLanguage.BENGALI) BengaliFontFamily else MaterialTheme.typography.labelLarge.fontFamily,
                                        fontSize = 13.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldenHorizon,
                                    selectedLabelColor = DuskObsidian
                                )
                            )
                        }
                    }
                }

                SettingsCard(title = stringResource(R.string.settings_graphics), isBn = isBn) {
                    val orderedQualities = listOf(
                        GraphicsQuality.AUTO,
                        GraphicsQuality.LOW,
                        GraphicsQuality.MEDIUM,
                        GraphicsQuality.HIGH
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        orderedQualities.forEach { q ->
                            val selected = settings.graphicsQuality == q
                            val qLabel = when (q) {
                                GraphicsQuality.AUTO -> stringResource(R.string.settings_quality_auto)
                                GraphicsQuality.LOW -> stringResource(R.string.settings_quality_low)
                                GraphicsQuality.MEDIUM -> stringResource(R.string.settings_quality_medium)
                                GraphicsQuality.HIGH -> stringResource(R.string.settings_quality_high)
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { onQualityChange(q) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("quality_${q.key}"),
                                label = {
                                    Text(
                                        text = qLabel,
                                        style = if (isBn) MaterialTheme.typography.labelMedium.copy(fontFamily = BengaliFontFamily)
                                        else MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldenHorizon,
                                    selectedLabelColor = DuskObsidian
                                )
                            )
                        }
                    }
                    if (settings.graphicsQuality == GraphicsQuality.AUTO) {
                        Text(
                            text = stringResource(R.string.settings_graphics_auto_desc),
                            style = if (isBn) MaterialTheme.typography.bodyMedium.copy(fontFamily = BengaliFontFamily, fontSize = 11.sp, lineHeight = 17.sp)
                            else MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                            color = HorizonMist
                        )
                    }
                }

                SettingsCard(title = stringResource(R.string.settings_controls), isBn = isBn) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ControlMode.entries.forEach { mode ->
                            val selected = settings.controlMode == mode
                            val mLabel = when (mode) {
                                ControlMode.HYBRID_ONE_TOUCH -> stringResource(R.string.settings_control_one_touch)
                                ControlMode.PRO_DUAL_ZONE -> stringResource(R.string.settings_control_dual_zone)
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { onControlModeChange(mode) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("control_${mode.key}"),
                                label = {
                                    Text(
                                        text = mLabel,
                                        style = if (isBn) MaterialTheme.typography.labelLarge.copy(fontFamily = BengaliFontFamily, fontSize = 12.sp, letterSpacing = 0.sp)
                                        else MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldCanopy,
                                    selectedLabelColor = DuskObsidian
                                )
                            )
                        }
                    }
                    Text(
                        text = stringResource(
                            if (settings.controlMode == ControlMode.HYBRID_ONE_TOUCH) {
                                R.string.settings_control_one_touch_desc
                            } else {
                                R.string.settings_control_dual_zone_desc
                            }
                        ),
                        style = if (isBn) MaterialTheme.typography.bodyMedium.copy(fontFamily = BengaliFontFamily, lineHeight = 19.sp)
                        else MaterialTheme.typography.bodyMedium,
                        color = HorizonMist
                    )
                }

                SettingsCard(title = stringResource(R.string.settings_accessibility), isBn = isBn) {
                    SettingsToggleRow(
                        label = stringResource(R.string.settings_reduced_motion),
                        subtitle = stringResource(R.string.settings_reduced_motion_desc),
                        checked = settings.reducedMotion,
                        tag = "toggle_reduced_motion",
                        isBn = isBn,
                        onCheckedChange = onReducedMotionChange
                    )
                    SettingsToggleRow(
                        label = stringResource(R.string.settings_high_contrast),
                        subtitle = stringResource(R.string.settings_high_contrast_desc),
                        checked = settings.highContrastHud,
                        tag = "toggle_high_contrast",
                        isBn = isBn,
                        onCheckedChange = onHighContrastHudChange
                    )
                    SettingsToggleRow(
                        label = stringResource(R.string.settings_jump_hint),
                        subtitle = stringResource(R.string.settings_jump_hint_desc),
                        checked = settings.showControlHints,
                        tag = "toggle_control_hints",
                        isBn = isBn,
                        onCheckedChange = onControlHintsChange
                    )
                }
            }

            // Right column: Independent 6-channel Audio Mixer
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingsCard(title = stringResource(R.string.settings_audio), isBn = isBn) {
                    SettingsToggleRow(
                        label = stringResource(R.string.settings_mute_all),
                        subtitle = stringResource(R.string.settings_mute_all_desc),
                        checked = settings.muted,
                        tag = "toggle_mute",
                        isBn = isBn,
                        onCheckedChange = onMuteChange
                    )
                    VolumeSliderRow(stringResource(R.string.settings_vol_master), settings.masterVolume, !settings.muted, "slider_master", isBn, onMasterVolumeChange)
                    VolumeSliderRow(stringResource(R.string.settings_vol_music), settings.musicVolume, !settings.muted, "slider_music", isBn, onMusicVolumeChange)
                    VolumeSliderRow(stringResource(R.string.settings_vol_ambience), settings.ambienceVolume, !settings.muted, "slider_ambience", isBn, onAmbienceVolumeChange)
                    VolumeSliderRow(stringResource(R.string.settings_vol_wildlife), settings.wildlifeVolume, !settings.muted, "slider_wildlife", isBn, onWildlifeVolumeChange)
                    VolumeSliderRow(stringResource(R.string.settings_vol_weather), settings.weatherVolume, !settings.muted, "slider_weather", isBn, onWeatherVolumeChange)
                    VolumeSliderRow(stringResource(R.string.settings_vol_sfx), settings.sfxVolume, !settings.muted, "slider_sfx", isBn, onSfxVolumeChange)
                }
            }
        }
    }

    if (showControlsGuide) {
        val bodyStyle = if (isBn) MaterialTheme.typography.bodyMedium.copy(fontFamily = BengaliFontFamily, lineHeight = 20.sp)
        else MaterialTheme.typography.bodyMedium
        AlertDialog(
            onDismissRequest = { showControlsGuide = false },
            containerColor = DuskSurface,
            title = {
                Text(
                    stringResource(R.string.controls_guide_title),
                    fontFamily = if (isBn) BengaliFontFamily else null,
                    color = GoldenHorizon
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.controls_guide_line_1), color = HorizonSand, style = bodyStyle)
                    Text(stringResource(R.string.controls_guide_line_2), color = HorizonSand, style = bodyStyle)
                    Text(stringResource(R.string.controls_guide_line_3), color = HorizonSand, style = bodyStyle)
                    Text(stringResource(R.string.controls_guide_line_4), color = HorizonMist, style = bodyStyle)
                }
            },
            confirmButton = {
                TextButton(onClick = { showControlsGuide = false }) {
                    Text(
                        stringResource(R.string.dialog_done),
                        fontFamily = if (isBn) BengaliFontFamily else null,
                        color = GoldenHorizon
                    )
                }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = DuskSurface,
            title = {
                Text(
                    stringResource(R.string.dialog_reset_title),
                    fontFamily = if (isBn) BengaliFontFamily else null,
                    color = HorizonSand
                )
            },
            text = {
                Text(
                    stringResource(R.string.dialog_reset_body),
                    fontFamily = if (isBn) BengaliFontFamily else null,
                    color = HorizonMist
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetProgress()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonScarf)
                ) {
                    Text(stringResource(R.string.dialog_reset_confirm), fontFamily = if (isBn) BengaliFontFamily else null)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(
                        stringResource(R.string.dialog_cancel),
                        fontFamily = if (isBn) BengaliFontFamily else null,
                        color = GoldenHorizon
                    )
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(title: String, isBn: Boolean, content: @Composable () -> Unit) {
    FantasyPanel(
        modifier = Modifier.fillMaxWidth(),
        borderColor = AntiqueBronze.copy(alpha = 0.52f),
        cornerRadius = 16.dp,
        showCornerAccents = false
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = if (isBn) {
                    MaterialTheme.typography.labelLarge.copy(fontFamily = BengaliFontFamily, fontSize = 12.sp, letterSpacing = 0.sp)
                } else {
                    MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp)
                },
                color = GoldenHorizon
            )
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    isBn: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = if (isBn) MaterialTheme.typography.titleMedium.copy(fontFamily = BengaliFontFamily) else MaterialTheme.typography.titleMedium,
                color = HorizonSand
            )
            Text(
                text = subtitle,
                style = if (isBn) MaterialTheme.typography.bodyMedium.copy(fontFamily = BengaliFontFamily, fontSize = 11.sp, lineHeight = 16.sp)
                else MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                color = HorizonMist
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = DuskObsidian,
                checkedTrackColor = EmeraldCanopy
            )
        )
    }
}

@Composable
private fun VolumeSliderRow(
    label: String,
    value: Float,
    enabled: Boolean,
    tag: String,
    isBn: Boolean,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = if (isBn) MaterialTheme.typography.bodyMedium.copy(fontFamily = BengaliFontFamily) else MaterialTheme.typography.bodyMedium,
                color = if (enabled) HorizonSand else HorizonMist
            )
            Text(
                text = "${(value * 100).toInt()}%",
                fontFamily = JetBrainsMonoFont,
                fontSize = 11.sp,
                color = GoldenHorizon
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            modifier = Modifier
                .height(34.dp)
                .testTag(tag),
            colors = SliderDefaults.colors(
                thumbColor = GoldenHorizon,
                activeTrackColor = GoldenHorizon,
                inactiveTrackColor = MutedOutline
            )
        )
    }
}
