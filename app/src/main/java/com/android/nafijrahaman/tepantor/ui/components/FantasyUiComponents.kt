package com.android.nafijrahaman.tepantor.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.nafijrahaman.tepantor.R
import com.android.nafijrahaman.tepantor.data.models.WorldId
import com.android.nafijrahaman.tepantor.ui.theme.AntiqueBronze
import com.android.nafijrahaman.tepantor.ui.theme.BengaliFontFamily
import com.android.nafijrahaman.tepantor.ui.theme.DuskGlass
import com.android.nafijrahaman.tepantor.ui.theme.DuskObsidian
import com.android.nafijrahaman.tepantor.ui.theme.DuskSurface
import com.android.nafijrahaman.tepantor.ui.theme.DuskSurfaceVariant
import com.android.nafijrahaman.tepantor.ui.theme.EmeraldCanopy
import com.android.nafijrahaman.tepantor.ui.theme.GlacialFrost
import com.android.nafijrahaman.tepantor.ui.theme.GoldenHorizon
import com.android.nafijrahaman.tepantor.ui.theme.HorizonSand
import com.android.nafijrahaman.tepantor.ui.theme.RuinBronzeGold
import com.android.nafijrahaman.tepantor.ui.theme.SunsetBronze
import com.android.nafijrahaman.tepantor.ui.theme.WarmAmber

/**
 * Returns the signature accent tint for each of the 4 hand-painted worlds.
 */
fun worldAccentColor(worldId: WorldId): Color = when (worldId) {
    WorldId.GOLDEN_DUNES -> GoldenHorizon
    WorldId.ENCHANTED_WILDS -> EmeraldCanopy
    WorldId.NEON_FRONTIER -> GlacialFrost
    WorldId.BEYOND_HORIZON -> RuinBronzeGold
}

/**
 * Warm obsidian-bronze fantasy surface with gilded hairline border and subtle corner diamond filigree.
 */
@Composable
fun FantasyPanel(
    modifier: Modifier = Modifier,
    borderColor: Color = AntiqueBronze.copy(alpha = 0.62f),
    borderWidth: Dp = 1.dp,
    cornerRadius: Dp = 18.dp,
    showCornerAccents: Boolean = true,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier,
        color = Color.Transparent,
        shape = shape,
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        0f to DuskSurfaceVariant.copy(alpha = 0.92f),
                        1f to DuskSurface.copy(alpha = 0.96f)
                    )
                )
                .drawBehind {
                    if (showCornerAccents) {
                        val inset = 9.dp.toPx()
                        val d = 3.dp.toPx()
                        val accent = borderColor.copy(alpha = 0.70f)
                        val corners = listOf(
                            Offset(inset, inset),
                            Offset(size.width - inset, inset),
                            Offset(inset, size.height - inset),
                            Offset(size.width - inset, size.height - inset)
                        )
                        corners.forEach { c ->
                            val diamond = Path().apply {
                                moveTo(c.x, c.y - d)
                                lineTo(c.x + d, c.y)
                                lineTo(c.x, c.y + d)
                                lineTo(c.x - d, c.y)
                                close()
                            }
                            drawPath(diamond, color = accent)
                        }
                    }
                }
        ) {
            content()
        }
    }
}

/**
 * Primary gilded adventure CTA button with a warm sunset-gold gradient and crisp obsidian label.
 */
@Composable
fun FantasyPrimaryButton(
    text: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isBn: Boolean = false,
    accentGradient: List<Color> = listOf(WarmAmber, GoldenHorizon, Color(0xFFD99330)),
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
) {
    val shape = RoundedCornerShape(14.dp)
    val labelStyle = if (isBn) {
        MaterialTheme.typography.labelLarge.copy(
            fontFamily = BengaliFontFamily,
            fontSize = 14.sp,
            letterSpacing = 0.sp,
            lineHeight = 20.sp
        )
    } else {
        MaterialTheme.typography.labelLarge
    }

    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = androidx.compose.material3.ripple(color = DuskObsidian.copy(alpha = 0.25f)),
                role = Role.Button,
                onClick = onClick
            ),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.2.dp, WarmAmber.copy(alpha = 0.85f))
    ) {
        Row(
            modifier = Modifier
                .background(Brush.verticalGradient(accentGradient))
                .padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = text,
                    tint = DuskObsidian,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(7.dp))
            }
            Text(
                text = text,
                style = labelStyle,
                color = DuskObsidian,
                maxLines = 1
            )
        }
    }
}

/**
 * Translucent obsidian-glass secondary button framed in antique bronze.
 */
@Composable
fun FantasySecondaryButton(
    text: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isBn: Boolean = false,
    borderColor: Color = AntiqueBronze.copy(alpha = 0.72f),
    iconTint: Color = GoldenHorizon,
    contentColor: Color = HorizonSand,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = DuskGlass.copy(alpha = 0.58f),
            contentColor = contentColor
        ),
        contentPadding = contentPadding
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = if (isBn) {
                MaterialTheme.typography.labelLarge.copy(
                    fontFamily = BengaliFontFamily,
                    fontSize = 13.sp,
                    letterSpacing = 0.sp,
                    lineHeight = 19.sp
                )
            } else {
                MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp)
            },
            maxLines = 1
        )
    }
}

/**
 * Ornamental gilded hairline divider separating header and content panes.
 */
@Composable
fun FantasyOrnamentalDivider(
    modifier: Modifier = Modifier,
    color: Color = AntiqueBronze.copy(alpha = 0.55f)
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(
                Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.18f to color,
                    0.5f to GoldenHorizon.copy(alpha = 0.75f),
                    0.82f to color,
                    1f to Color.Transparent
                )
            )
    )
}

/**
 * Shared top navigation bar for Worlds, Story, Progress, and Settings screens.
 */
@Composable
fun FantasyHeaderBar(
    title: String,
    isBn: Boolean,
    backTestTag: String,
    onBack: () -> Unit,
    trailingContent: @Composable RowScope.() -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = DuskSurfaceVariant.copy(alpha = 0.78f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, AntiqueBronze.copy(alpha = 0.65f))
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag(backTestTag)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd),
                            tint = HorizonSand
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    style = if (isBn) {
                        MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = BengaliFontFamily,
                            letterSpacing = 0.sp,
                            lineHeight = 32.sp
                        )
                    } else {
                        MaterialTheme.typography.headlineMedium
                    },
                    color = GoldenHorizon
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                content = trailingContent
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        FantasyOrnamentalDivider(color = SunsetBronze.copy(alpha = 0.6f))
    }
}

/**
 * Compact gilded pill badge for stats, unlocked counts, or chapter markers.
 */
@Composable
fun FantasyStatPill(
    text: String,
    accentColor: Color = GoldenHorizon,
    isBn: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = DuskObsidian.copy(alpha = 0.72f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            fontFamily = if (isBn) BengaliFontFamily else com.android.nafijrahaman.tepantor.ui.theme.JetBrainsMonoFont,
            fontSize = 11.sp,
            color = accentColor
        )
    }
}
