package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Biotech
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.GradBiologyEnd
import com.example.ui.theme.GradBiologyStart
import com.example.ui.theme.GradChemistryEnd
import com.example.ui.theme.GradChemistryStart
import com.example.ui.theme.GradEconomicsEnd
import com.example.ui.theme.GradEconomicsStart
import com.example.ui.theme.GradGeographyEnd
import com.example.ui.theme.GradGeographyStart
import com.example.ui.theme.GradHistoryEnd
import com.example.ui.theme.GradHistoryStart
import com.example.ui.theme.GradMathsEnd
import com.example.ui.theme.GradMathsStart
import com.example.ui.theme.GradNaturalEnd
import com.example.ui.theme.GradNaturalStart
import com.example.ui.theme.GradPhysicsEnd
import com.example.ui.theme.GradPhysicsStart
import com.example.ui.theme.GradSocialEnd
import com.example.ui.theme.GradSocialStart
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.PeachWaveDark
import com.example.ui.theme.PeachWaveLight
import com.example.ui.theme.SubtleHeroGlowDark
import com.example.ui.theme.SubtleHeroGlowLight

/**
 * Whisper-soft architectural header wash replacing loud cartoony peach waves.
 * Gives subtle depth behind top bars without visual clutter.
 */
@Composable
fun PeachWaveBackdrop(modifier: Modifier = Modifier) {
    val isDark = LocalIsDarkTheme.current
    val washTop = if (isDark) PeachWaveDark else PeachWaveLight
    val glow = if (isDark) SubtleHeroGlowDark else SubtleHeroGlowLight
    val lineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.28f else 0.45f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp),
    ) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(washTop.copy(alpha = 0.85f), Color.Transparent),
                startY = 0f,
                endY = h,
            ),
        )

        drawCircle(
            color = glow.copy(alpha = 0.55f),
            radius = h * 0.68f,
            center = Offset(w * 0.88f, h * 0.08f),
        )

        // Subtle architectural arc hairlines
        drawCircle(
            color = lineColor,
            radius = h * 0.54f,
            center = Offset(w * 0.88f, h * 0.08f),
            style = Stroke(width = 1.2f),
        )
        drawCircle(
            color = lineColor.copy(alpha = lineColor.alpha * 0.6f),
            radius = h * 0.86f,
            center = Offset(w * 0.88f, h * 0.08f),
            style = Stroke(width = 1f),
        )
    }
}

/**
 * Minimal, refined geometric academic emblem used softly alongside headers.
 */
@Composable
fun SchoolHeroIllustration(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val surface = MaterialTheme.colorScheme.surface
    val outline = MaterialTheme.colorScheme.outlineVariant

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Subtle concentric grid disc
        val center = Offset(w * 0.56f, h * 0.50f)
        drawCircle(
            color = primary.copy(alpha = 0.06f),
            radius = minOf(w, h) * 0.44f,
            center = center,
        )
        drawCircle(
            color = outline.copy(alpha = 0.6f),
            radius = minOf(w, h) * 0.44f,
            center = center,
            style = Stroke(width = 1.2f),
        )

        // Minimal stylized progress card
        val cardW = w * 0.58f
        val cardH = h * 0.56f
        val cardLeft = w * 0.24f
        val cardTop = h * 0.22f
        drawRoundRect(
            color = surface,
            topLeft = Offset(cardLeft, cardTop),
            size = androidx.compose.ui.geometry.Size(cardW, cardH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(18f, 18f),
        )
        drawRoundRect(
            color = outline,
            topLeft = Offset(cardLeft, cardTop),
            size = androidx.compose.ui.geometry.Size(cardW, cardH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(18f, 18f),
            style = Stroke(width = 1.5f),
        )

        // Calm rising progress bars inside card
        val barBaseY = cardTop + cardH * 0.78f
        val barW = cardW * 0.13f
        val heights = listOf(0.24f, 0.38f, 0.52f, 0.68f)
        heights.forEachIndexed { idx, frac ->
            val bh = cardH * frac * 0.72f
            val bx = cardLeft + cardW * (0.14f + idx * 0.20f)
            drawRoundRect(
                color = if (idx == 3) secondary else primary.copy(alpha = 0.28f + idx * 0.20f),
                topLeft = Offset(bx, barBaseY - bh),
                size = androidx.compose.ui.geometry.Size(barW, bh),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f),
            )
        }

        // Checkmark badge anchored cleanly top-right of card
        val badgeCenter = Offset(cardLeft + cardW - 6f, cardTop + 8f)
        drawCircle(color = secondary, radius = minOf(w, h) * 0.12f, center = badgeCenter)
        val r = minOf(w, h) * 0.055f
        val check = Path().apply {
            moveTo(badgeCenter.x - r, badgeCenter.y + r * 0.05f)
            lineTo(badgeCenter.x - r * 0.2f, badgeCenter.y + r * 0.75f)
            lineTo(badgeCenter.x + r * 1.05f, badgeCenter.y - r * 0.65f)
        }
        drawPath(check, color = Color.White, style = Stroke(width = 3.5f))
    }
}

/**
 * Refined, restrained tonal gradient pairs per subject/stream ID.
 */
fun subjectGradientColors(key: String): Pair<Color, Color> = when (key) {
    "physics" -> GradPhysicsStart to GradPhysicsEnd
    "mathematics", "mathematics_natural", "mathematics_social" -> GradMathsStart to GradMathsEnd
    "chemistry" -> GradChemistryStart to GradChemistryEnd
    "biology" -> GradBiologyStart to GradBiologyEnd
    "geography" -> GradGeographyStart to GradGeographyEnd
    "history" -> GradHistoryStart to GradHistoryEnd
    "economics" -> GradEconomicsStart to GradEconomicsEnd
    "natural" -> GradNaturalStart to GradNaturalEnd
    "social" -> GradSocialStart to GradSocialEnd
    else -> GradPhysicsStart to GradPhysicsEnd
}

private fun subjectIconFor(key: String): ImageVector = when (key) {
    "physics", "natural" -> Icons.Rounded.Speed
    "mathematics", "mathematics_natural", "mathematics_social" -> Icons.Rounded.Calculate
    "chemistry" -> Icons.Rounded.Science
    "biology" -> Icons.Rounded.Biotech
    "geography", "social" -> Icons.Rounded.Public
    "history" -> Icons.Rounded.AccountBalance
    "economics" -> Icons.Rounded.QueryStats
    else -> Icons.Rounded.MenuBook
}

/**
 * Crisp modern academic card for streams and subjects:
 * clean elevated surface with hairline border, restrained tonal icon badge,
 * clear title/subtitle hierarchy, and subtle status pill.
 */
@Composable
fun SubjectGradientCard(
    title: String,
    artworkKey: String,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    subtitle: String? = null,
    cardHeight: Dp = 148.dp,
    enabled: Boolean = true,
    testTag: String? = null,
    onClick: () -> Unit,
) {
    val (accentStart, accentEnd) = subjectGradientColors(artworkKey)
    val icon = subjectIconFor(artworkKey)
    val shape = RoundedCornerShape(18.dp)

    Surface(
        modifier = modifier
            .height(cardHeight)
            .alpha(if (enabled) 1f else 0.72f)
            .clip(shape)
            .clickable(onClick = onClick)
            .let { if (testTag != null) it.testTag(testTag) else it },
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
        ),
        shadowElevation = if (enabled) 1.dp else 0.dp,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Subtle top accent hairline bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.horizontalGradient(
                            colors = if (enabled) {
                                listOf(accentStart, accentEnd)
                            } else {
                                listOf(MaterialTheme.colorScheme.outline, MaterialTheme.colorScheme.outlineVariant)
                            },
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (enabled) {
                                    accentStart.copy(alpha = 0.12f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (enabled) icon else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (enabled) accentStart else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp),
                        )
                    }

                    if (enabled) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = title.replace("\n", " "),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp,
                            lineHeight = 19.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!badgeText.isNullOrBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (enabled) accentEnd else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    ),
                            )
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.3.sp,
                                ),
                                color = if (enabled) accentStart else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
