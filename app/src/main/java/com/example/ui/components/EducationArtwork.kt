package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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

/**
 * Soft organic peach wave backdrop spanning the upper-left and upper-right edge
 * behind the hero banner, echoing the airy warm school education aesthetic.
 */
@Composable
fun PeachWaveBackdrop(modifier: Modifier = Modifier) {
    val isDark = LocalIsDarkTheme.current
    val waveColor = if (isDark) PeachWaveDark else PeachWaveLight
    val subtleBlob = if (isDark) Color(0xFF1F2740) else Color(0xFFF3EFEF)

    Canvas(modifier = modifier.fillMaxWidth().height(250.dp)) {
        val w = size.width
        val h = size.height

        // Left sweeping organic peach wave
        val leftWave = Path().apply {
            moveTo(0f, 0f)
            lineTo(w * 0.62f, 0f)
            cubicTo(
                w * 0.48f, h * 0.32f,
                w * 0.24f, h * 0.72f,
                0f, h * 0.56f,
            )
            close()
        }
        drawPath(path = leftWave, color = waveColor)

        // Subtle right corner warm accent sweep
        val rightWave = Path().apply {
            moveTo(w * 0.72f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.66f)
            cubicTo(
                w * 0.90f, h * 0.42f,
                w * 0.78f, h * 0.20f,
                w * 0.72f, 0f,
            )
            close()
        }
        drawPath(path = rightWave, color = waveColor.copy(alpha = 0.78f))

        // Soft circular pale backing behind the isometric artwork
        drawCircle(
            color = subtleBlob,
            radius = h * 0.48f,
            center = Offset(w * 0.72f, h * 0.52f),
        )
    }
}

/**
 * Airy isometric-style education illustration drawn natively with Compose Canvas
 * (tablet screen, A+ badge, stacked books, open cyan textbook, check bubble, dots).
 */
@Composable
fun SchoolHeroIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Floating pastel confetti dots
        val dotColors = listOf(
            Color(0xFF38BDF8),
            Color(0xFFEC4899),
            Color(0xFFFBBF24),
            Color(0xFF8B5CF6),
            Color(0xFF2DD4BF),
        )
        val dots = listOf(
            Offset(w * 0.14f, h * 0.38f) to 3.5f,
            Offset(w * 0.22f, h * 0.20f) to 4.5f,
            Offset(w * 0.52f, h * 0.08f) to 3.5f,
            Offset(w * 0.88f, h * 0.22f) to 4.5f,
            Offset(w * 0.93f, h * 0.46f) to 3.5f,
            Offset(w * 0.10f, h * 0.68f) to 4.0f,
            Offset(w * 0.72f, h * 0.84f) to 4.2f,
            Offset(w * 0.46f, h * 0.92f) to 3.2f,
        )
        dots.forEachIndexed { idx, (pos, r) ->
            drawCircle(color = dotColors[idx % dotColors.size], radius = r, center = pos)
        }

        // Open isometric cyan digital book (bottom-left base)
        val openBookShadow = Path().apply {
            moveTo(w * 0.08f, h * 0.76f)
            lineTo(w * 0.46f, h * 0.56f)
            lineTo(w * 0.74f, h * 0.74f)
            lineTo(w * 0.36f, h * 0.94f)
            close()
        }
        drawPath(openBookShadow, color = Color(0xFF22D3EE).copy(alpha = 0.25f))

        val bookCover = Path().apply {
            moveTo(w * 0.07f, h * 0.72f)
            lineTo(w * 0.45f, h * 0.52f)
            lineTo(w * 0.72f, h * 0.69f)
            lineTo(w * 0.34f, h * 0.90f)
            close()
        }
        drawPath(bookCover, color = Color(0xFF22B8E8))

        val leftPage = Path().apply {
            moveTo(w * 0.12f, h * 0.71f)
            lineTo(w * 0.42f, h * 0.55f)
            lineTo(w * 0.54f, h * 0.62f)
            lineTo(w * 0.24f, h * 0.78f)
            close()
        }
        drawPath(leftPage, color = Color.White)

        val rightPage = Path().apply {
            moveTo(w * 0.26f, h * 0.79f)
            lineTo(w * 0.56f, h * 0.63f)
            lineTo(w * 0.67f, h * 0.70f)
            lineTo(w * 0.37f, h * 0.86f)
            close()
        }
        drawPath(rightPage, color = Color(0xFFEFF6FF))

        // Main online lesson tablet display
        val tabletBase = Path().apply {
            moveTo(w * 0.18f, h * 0.19f)
            lineTo(w * 0.59f, h * 0.36f)
            lineTo(w * 0.59f, h * 0.60f)
            lineTo(w * 0.18f, h * 0.43f)
            close()
        }
        drawPath(tabletBase, color = Color(0xFF6366F1).copy(alpha = 0.22f))

        drawRoundRect(
            color = Color(0xFF6366F1),
            topLeft = Offset(w * 0.19f, h * 0.14f),
            size = Size(w * 0.40f, h * 0.33f),
            cornerRadius = CornerRadius(14f, 14f),
        )
        drawRoundRect(
            color = Color(0xFFF8FAFF),
            topLeft = Offset(w * 0.22f, h * 0.17f),
            size = Size(w * 0.34f, h * 0.27f),
            cornerRadius = CornerRadius(10f, 10f),
        )
        // Mini tutor portrait inside tablet
        drawCircle(
            color = Color(0xFFEDE9FE),
            radius = w * 0.085f,
            center = Offset(w * 0.42f, h * 0.29f),
        )
        drawCircle(
            color = Color(0xFFFDBA74),
            radius = w * 0.036f,
            center = Offset(w * 0.42f, h * 0.27f),
        )
        drawRoundRect(
            color = Color(0xFF4F46E5),
            topLeft = Offset(w * 0.37f, h * 0.305f),
            size = Size(w * 0.10f, h * 0.07f),
            cornerRadius = CornerRadius(8f, 8f),
        )
        // UI text bars on tablet screen
        drawRoundRect(
            color = Color(0xFF38BDF8),
            topLeft = Offset(w * 0.25f, h * 0.21f),
            size = Size(w * 0.07f, h * 0.025f),
            cornerRadius = CornerRadius(4f, 4f),
        )
        drawRoundRect(
            color = Color(0xFFCBD5E1),
            topLeft = Offset(w * 0.25f, h * 0.26f),
            size = Size(w * 0.08f, h * 0.018f),
            cornerRadius = CornerRadius(4f, 4f),
        )
        drawRoundRect(
            color = Color(0xFFCBD5E1),
            topLeft = Offset(w * 0.25f, h * 0.30f),
            size = Size(w * 0.06f, h * 0.018f),
            cornerRadius = CornerRadius(4f, 4f),
        )

        // Floating A+ badge card above tablet
        drawRoundRect(
            color = Color(0xFF60A5FA),
            topLeft = Offset(w * 0.28f, h * 0.03f),
            size = Size(w * 0.14f, h * 0.11f),
            cornerRadius = CornerRadius(8f, 8f),
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.30f, h * 0.05f),
            size = Size(w * 0.10f, h * 0.07f),
            cornerRadius = CornerRadius(5f, 5f),
        )
        // Stylized 'A' glyph mark
        val aPath = Path().apply {
            moveTo(w * 0.33f, h * 0.105f)
            lineTo(w * 0.348f, h * 0.065f)
            lineTo(w * 0.366f, h * 0.105f)
        }
        drawPath(aPath, color = Color(0xFF2563EB), style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(Color(0xFF2563EB), Offset(w * 0.336f, h * 0.092f), Offset(w * 0.360f, h * 0.092f), strokeWidth = 2.6f)

        // Right-side standing colored books stack
        drawIsometricBook(
            topLeft = Offset(w * 0.56f, h * 0.45f),
            width = w * 0.34f,
            height = h * 0.14f,
            cover = Color(0xFF06B6D4),
            spine = Color(0xFF0284C7),
        )
        drawIsometricBook(
            topLeft = Offset(w * 0.56f, h * 0.38f),
            width = w * 0.34f,
            height = h * 0.13f,
            cover = Color(0xFFF43F5E),
            spine = Color(0xFFBE123C),
        )
        drawIsometricBook(
            topLeft = Offset(w * 0.57f, h * 0.31f),
            width = w * 0.33f,
            height = h * 0.13f,
            cover = Color(0xFFA855F7),
            spine = Color(0xFF7E22CE),
        )

        // Floating vertical library books at top-right
        drawRoundRect(
            color = Color(0xFFEC4899),
            topLeft = Offset(w * 0.62f, h * 0.08f),
            size = Size(w * 0.06f, h * 0.21f),
            cornerRadius = CornerRadius(4f, 4f),
        )
        drawRoundRect(
            color = Color(0xFF6366F1),
            topLeft = Offset(w * 0.69f, h * 0.11f),
            size = Size(w * 0.065f, h * 0.18f),
            cornerRadius = CornerRadius(4f, 4f),
        )
        drawRoundRect(
            color = Color(0xFFFBBF24),
            topLeft = Offset(w * 0.765f, h * 0.14f),
            size = Size(w * 0.055f, h * 0.15f),
            cornerRadius = CornerRadius(4f, 4f),
        )

        // Floating checkmark bubble
        drawCircle(
            color = Color(0xFF38BDF8),
            radius = w * 0.065f,
            center = Offset(w * 0.85f, h * 0.27f),
        )
        val check = Path().apply {
            moveTo(w * 0.82f, h * 0.275f)
            lineTo(w * 0.842f, h * 0.296f)
            lineTo(w * 0.88f, h * 0.248f)
        }
        drawPath(check, color = Color.White, style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round))

        // Stylized learner silhouettes near base
        drawMiniLearner(Offset(w * 0.15f, h * 0.54f), shirt = Color(0xFF2563EB))
        drawMiniLearner(Offset(w * 0.30f, h * 0.62f), shirt = Color(0xFF0EA5E9))
        drawMiniLearner(Offset(w * 0.49f, h * 0.44f), shirt = Color(0xFFEC4899))
    }
}

private fun DrawScope.drawIsometricBook(
    topLeft: Offset,
    width: Float,
    height: Float,
    cover: Color,
    spine: Color,
) {
    val coverPath = Path().apply {
        moveTo(topLeft.x, topLeft.y + height * 0.5f)
        lineTo(topLeft.x + width * 0.52f, topLeft.y)
        lineTo(topLeft.x + width, topLeft.y + height * 0.46f)
        lineTo(topLeft.x + width * 0.48f, topLeft.y + height)
        close()
    }
    val edgePath = Path().apply {
        moveTo(topLeft.x, topLeft.y + height * 0.5f)
        lineTo(topLeft.x + width * 0.48f, topLeft.y + height)
        lineTo(topLeft.x + width * 0.48f, topLeft.y + height * 1.38f)
        lineTo(topLeft.x, topLeft.y + height * 0.88f)
        close()
    }
    val pagesPath = Path().apply {
        moveTo(topLeft.x + width * 0.48f, topLeft.y + height)
        lineTo(topLeft.x + width, topLeft.y + height * 0.46f)
        lineTo(topLeft.x + width, topLeft.y + height * 0.82f)
        lineTo(topLeft.x + width * 0.48f, topLeft.y + height * 1.38f)
        close()
    }
    drawPath(edgePath, color = spine)
    drawPath(pagesPath, color = Color(0xFFFFFBEB))
    drawPath(coverPath, color = cover)
}

private fun DrawScope.drawMiniLearner(headCenter: Offset, shirt: Color) {
    drawCircle(color = Color(0xFFFED7AA), radius = 8f, center = headCenter)
    drawRoundRect(
        color = shirt,
        topLeft = Offset(headCenter.x - 8f, headCenter.y + 8f),
        size = Size(16f, 22f),
        cornerRadius = CornerRadius(6f, 6f),
    )
    drawLine(
        color = Color(0xFF1E3A8A),
        start = Offset(headCenter.x - 4f, headCenter.y + 30f),
        end = Offset(headCenter.x - 5f, headCenter.y + 46f),
        strokeWidth = 4.5f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = Color(0xFF1E3A8A),
        start = Offset(headCenter.x + 4f, headCenter.y + 30f),
        end = Offset(headCenter.x + 5f, headCenter.y + 46f),
        strokeWidth = 4.5f,
        cap = StrokeCap.Round,
    )
}

/**
 * Returns the semantic vibrant gradient color pair matching each subject/stream ID.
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

/**
 * Vibrant rounded gradient subject/stream card matching the reference screenshot:
 * bold white title top-left, crisp flat-3D artwork tucked bottom-right,
 * subtle status pill bottom-left, soft colored shadow elevation.
 */
@Composable
fun SubjectGradientCard(
    title: String,
    artworkKey: String,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    subtitle: String? = null,
    cardHeight: Dp = 128.dp,
    enabled: Boolean = true,
    testTag: String? = null,
    onClick: () -> Unit,
) {
    val (startColor, endColor) = subjectGradientColors(artworkKey)
    val shape = RoundedCornerShape(22.dp)

    Box(
        modifier = modifier
            .height(cardHeight)
            .alpha(if (enabled) 1f else 0.88f)
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = startColor.copy(alpha = 0.35f),
                spotColor = endColor.copy(alpha = 0.40f),
            )
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(startColor, endColor),
                    start = Offset.Zero,
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                ),
            )
            .clickable(onClick = onClick)
            .let { if (testTag != null) it.testTag(testTag) else it },
    ) {
        // Subtle glossy radial highlight in top-left corner
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
                radius = size.minDimension * 0.72f,
                center = Offset(size.width * 0.14f, size.height * 0.12f),
            )
        }

        // Crisp flat-3D illustration positioned in the bottom-right corner
        SubjectArtwork(
            artworkKey = artworkKey,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(width = 112.dp, height = 96.dp)
                .offset(x = 6.dp, y = 4.dp),
        )

        // Left-aligned typography & optional badge
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        lineHeight = 20.sp,
                    ),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.90f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!badgeText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.24f),
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

/**
 * Multi-layer flat-3D Canvas artwork tailored per subject/stream.
 */
@Composable
fun SubjectArtwork(
    artworkKey: String,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Ground shadow ellipse
        drawOval(
            color = Color.Black.copy(alpha = 0.16f),
            topLeft = Offset(w * 0.12f, h * 0.78f),
            size = Size(w * 0.80f, h * 0.16f),
        )

        when (artworkKey) {
            "physics", "natural" -> drawPhysicsArt(w, h)
            "mathematics", "mathematics_natural", "mathematics_social" -> drawMathsArt(w, h)
            "chemistry" -> drawChemistryArt(w, h)
            "biology" -> drawBiologyArt(w, h)
            "geography", "social" -> drawGeographyArt(w, h)
            "history" -> drawHistoryArt(w, h)
            "economics" -> drawEconomicsArt(w, h)
            else -> drawPhysicsArt(w, h)
        }
    }
}

private fun DrawScope.drawPhysicsArt(w: Float, h: Float) {
    // Classic brass electrostatic generator wheel behind
    drawCircle(
        color = Color(0xFFD6B999),
        radius = w * 0.24f,
        center = Offset(w * 0.68f, h * 0.38f),
    )
    drawCircle(
        color = Color(0xFF9C7A54),
        radius = w * 0.21f,
        center = Offset(w * 0.68f, h * 0.38f),
        style = Stroke(width = 4f),
    )
    for (angle in 0 until 180 step 45) {
        rotate(angle.toFloat(), Offset(w * 0.68f, h * 0.38f)) {
            drawLine(
                color = Color(0xFF785A3A),
                start = Offset(w * 0.68f, h * 0.18f),
                end = Offset(w * 0.68f, h * 0.58f),
                strokeWidth = 2.5f,
            )
        }
    }
    // Two glowing blue Leyden jars / capacitor cylinders
    drawRoundRect(
        color = Color(0xFF93C5FD),
        topLeft = Offset(w * 0.50f, h * 0.38f),
        size = Size(w * 0.13f, h * 0.36f),
        cornerRadius = CornerRadius(10f, 10f),
    )
    drawRoundRect(
        color = Color(0xFF60A5FA),
        topLeft = Offset(w * 0.69f, h * 0.38f),
        size = Size(w * 0.13f, h * 0.36f),
        cornerRadius = CornerRadius(10f, 10f),
    )
    drawCircle(Color(0xFFE2E8F0), radius = 7f, center = Offset(w * 0.565f, h * 0.33f))
    drawCircle(Color(0xFFE2E8F0), radius = 7f, center = Offset(w * 0.755f, h * 0.33f))

    // Copper coil transformer box on left
    drawRoundRect(
        color = Color(0xFFB45309),
        topLeft = Offset(w * 0.22f, h * 0.54f),
        size = Size(w * 0.22f, h * 0.22f),
        cornerRadius = CornerRadius(6f, 6f),
    )
    drawRoundRect(
        color = Color(0xFFFDE68A),
        topLeft = Offset(w * 0.26f, h * 0.58f),
        size = Size(w * 0.14f, h * 0.08f),
        cornerRadius = CornerRadius(3f, 3f),
    )

    // Red notebook + tablet resting in foreground
    val bookPath = Path().apply {
        moveTo(w * 0.44f, h * 0.78f)
        lineTo(w * 0.70f, h * 0.68f)
        lineTo(w * 0.80f, h * 0.79f)
        lineTo(w * 0.54f, h * 0.90f)
        close()
    }
    drawPath(bookPath, color = Color(0xFFEF4444))
    drawRoundRect(
        color = Color(0xFF334155),
        topLeft = Offset(w * 0.16f, h * 0.74f),
        size = Size(w * 0.26f, h * 0.14f),
        cornerRadius = CornerRadius(5f, 5f),
    )
    drawRoundRect(
        color = Color(0xFF93C5FD),
        topLeft = Offset(w * 0.19f, h * 0.76f),
        size = Size(w * 0.20f, h * 0.10f),
        cornerRadius = CornerRadius(3f, 3f),
    )
}

private fun DrawScope.drawMathsArt(w: Float, h: Float) {
    // Yellow pencil cup at back-right
    drawRoundRect(
        color = Color(0xFFF59E0B),
        topLeft = Offset(w * 0.66f, h * 0.34f),
        size = Size(w * 0.18f, h * 0.30f),
        cornerRadius = CornerRadius(6f, 6f),
    )
    // Pencils & ruler sticking up
    drawLine(Color(0xFF2563EB), Offset(w * 0.71f, h * 0.35f), Offset(w * 0.67f, h * 0.12f), strokeWidth = 6f, cap = StrokeCap.Round)
    drawLine(Color(0xFFFDE047), Offset(w * 0.76f, h * 0.35f), Offset(w * 0.77f, h * 0.10f), strokeWidth = 6f, cap = StrokeCap.Round)
    drawLine(Color(0xFFEC4899), Offset(w * 0.80f, h * 0.35f), Offset(w * 0.86f, h * 0.16f), strokeWidth = 6f, cap = StrokeCap.Round)

    // Notepad sheet
    val sheet = Path().apply {
        moveTo(w * 0.20f, h * 0.64f)
        lineTo(w * 0.68f, h * 0.50f)
        lineTo(w * 0.86f, h * 0.72f)
        lineTo(w * 0.38f, h * 0.88f)
        close()
    }
    drawPath(sheet, color = Color(0xFFF8FAFC))

    // Tilted calculator body
    rotate(-14f, Offset(w * 0.42f, h * 0.58f)) {
        drawRoundRect(
            color = Color(0xFF334155),
            topLeft = Offset(w * 0.26f, h * 0.42f),
            size = Size(w * 0.30f, h * 0.34f),
            cornerRadius = CornerRadius(8f, 8f),
        )
        drawRoundRect(
            color = Color(0xFFA7F3D0),
            topLeft = Offset(w * 0.30f, h * 0.46f),
            size = Size(w * 0.22f, h * 0.08f),
            cornerRadius = CornerRadius(3f, 3f),
        )
        // Keys grid
        for (r in 0..2) {
            for (c in 0..2) {
                drawRoundRect(
                    color = if (c == 2 && r == 2) Color(0xFFFB923C) else Color(0xFFCBD5E1),
                    topLeft = Offset(w * (0.30f + c * 0.075f), h * (0.57f + r * 0.055f)),
                    size = Size(w * 0.055f, h * 0.038f),
                    cornerRadius = CornerRadius(2f, 2f),
                )
            }
        }
    }

    // Orange set-square triangle
    val tri = Path().apply {
        moveTo(w * 0.62f, h * 0.80f)
        lineTo(w * 0.88f, h * 0.58f)
        lineTo(w * 0.90f, h * 0.82f)
        close()
    }
    drawPath(tri, color = Color(0xFFFB923C))
}

private fun DrawScope.drawChemistryArt(w: Float, h: Float) {
    // Tripod burner stand
    drawLine(Color(0xFF475569), Offset(w * 0.30f, h * 0.56f), Offset(w * 0.24f, h * 0.82f), strokeWidth = 4.5f, cap = StrokeCap.Round)
    drawLine(Color(0xFF475569), Offset(w * 0.52f, h * 0.56f), Offset(w * 0.58f, h * 0.82f), strokeWidth = 4.5f, cap = StrokeCap.Round)
    drawLine(Color(0xFF334155), Offset(w * 0.28f, h * 0.56f), Offset(w * 0.54f, h * 0.56f), strokeWidth = 5f, cap = StrokeCap.Round)

    // Large glass boiling flask
    drawRoundRect(
        color = Color.White.copy(alpha = 0.80f),
        topLeft = Offset(w * 0.37f, h * 0.14f),
        size = Size(w * 0.09f, h * 0.18f),
        cornerRadius = CornerRadius(4f, 4f),
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.72f),
        radius = w * 0.13f,
        center = Offset(w * 0.415f, h * 0.42f),
    )
    drawCircle(
        color = Color(0xFF38BDF8).copy(alpha = 0.85f),
        radius = w * 0.105f,
        center = Offset(w * 0.415f, h * 0.44f),
    )

    // Glowing orange flame under flask
    drawCircle(Color(0xFFFFF3C4), radius = 8f, center = Offset(w * 0.415f, h * 0.68f))
    drawCircle(Color(0xFFEA580C), radius = 5f, center = Offset(w * 0.415f, h * 0.70f))

    // Conical flask right side
    val cone = Path().apply {
        moveTo(w * 0.64f, h * 0.30f)
        lineTo(w * 0.72f, h * 0.30f)
        lineTo(w * 0.80f, h * 0.76f)
        lineTo(w * 0.56f, h * 0.76f)
        close()
    }
    drawPath(cone, color = Color.White.copy(alpha = 0.78f))
    val liquid = Path().apply {
        moveTo(w * 0.60f, h * 0.54f)
        lineTo(w * 0.76f, h * 0.54f)
        lineTo(w * 0.80f, h * 0.76f)
        lineTo(w * 0.56f, h * 0.76f)
        close()
    }
    drawPath(liquid, color = Color(0xFF34D399))

    // Test tubes rack
    drawRoundRect(
        color = Color(0xFFF1F5F9),
        topLeft = Offset(w * 0.72f, h * 0.64f),
        size = Size(w * 0.22f, h * 0.16f),
        cornerRadius = CornerRadius(4f, 4f),
    )
    listOf(Color(0xFFEC4899), Color(0xFF60A5FA), Color(0xFFFACC15)).forEachIndexed { idx, col ->
        drawRoundRect(
            color = col,
            topLeft = Offset(w * (0.74f + idx * 0.065f), h * 0.50f),
            size = Size(w * 0.042f, h * 0.26f),
            cornerRadius = CornerRadius(8f, 8f),
        )
    }
}

private fun DrawScope.drawBiologyArt(w: Float, h: Float) {
    // Wooden slide tray / rack left
    drawRoundRect(
        color = Color(0xFFF1F5F9),
        topLeft = Offset(w * 0.18f, h * 0.50f),
        size = Size(w * 0.26f, h * 0.28f),
        cornerRadius = CornerRadius(6f, 6f),
    )
    listOf(Color(0xFF34D399), Color(0xFFFBBF24), Color(0xFF60A5FA)).forEachIndexed { i, c ->
        drawRoundRect(
            color = c,
            topLeft = Offset(w * (0.21f + i * 0.075f), h * 0.38f),
            size = Size(w * 0.05f, h * 0.22f),
            cornerRadius = CornerRadius(5f, 5f),
        )
    }

    // Petri dish with green leaf specimen
    drawOval(
        color = Color.White,
        topLeft = Offset(w * 0.36f, h * 0.68f),
        size = Size(w * 0.28f, h * 0.18f),
    )
    drawOval(
        color = Color(0xFF4ADE80),
        topLeft = Offset(w * 0.41f, h * 0.71f),
        size = Size(w * 0.16f, h * 0.10f),
    )

    // Classic modern microscope right side
    drawRoundRect(
        color = Color(0xFF334155),
        topLeft = Offset(w * 0.52f, h * 0.74f),
        size = Size(w * 0.34f, h * 0.10f),
        cornerRadius = CornerRadius(8f, 8f),
    )
    // Microscope arm arc
    val arm = Path().apply {
        moveTo(w * 0.74f, h * 0.75f)
        cubicTo(
            w * 0.88f, h * 0.52f,
            w * 0.82f, h * 0.26f,
            w * 0.68f, h * 0.22f,
        )
    }
    drawPath(arm, color = Color(0xFFE2E8F0), style = Stroke(width = 11f, cap = StrokeCap.Round))
    // Eyepiece barrel
    rotate(-26f, Offset(w * 0.66f, h * 0.28f)) {
        drawRoundRect(
            color = Color(0xFF475569),
            topLeft = Offset(w * 0.61f, h * 0.10f),
            size = Size(w * 0.10f, h * 0.40f),
            cornerRadius = CornerRadius(6f, 6f),
        )
        drawRoundRect(
            color = Color(0xFF38BDF8),
            topLeft = Offset(w * 0.625f, h * 0.44f),
            size = Size(w * 0.07f, h * 0.09f),
            cornerRadius = CornerRadius(4f, 4f),
        )
    }
    // Stage plate
    drawRoundRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(w * 0.52f, h * 0.58f),
        size = Size(w * 0.24f, h * 0.05f),
        cornerRadius = CornerRadius(4f, 4f),
    )
}

private fun DrawScope.drawGeographyArt(w: Float, h: Float) {
    // Open map scroll on bottom
    val map = Path().apply {
        moveTo(w * 0.28f, h * 0.74f)
        lineTo(w * 0.68f, h * 0.60f)
        lineTo(w * 0.86f, h * 0.76f)
        lineTo(w * 0.46f, h * 0.90f)
        close()
    }
    drawPath(map, color = Color(0xFFFEF3C7))
    // Rolled golden telescope left
    rotate(-22f, Offset(w * 0.34f, h * 0.66f)) {
        drawRoundRect(
            color = Color(0xFFF59E0B),
            topLeft = Offset(w * 0.18f, h * 0.58f),
            size = Size(w * 0.28f, h * 0.14f),
            cornerRadius = CornerRadius(12f, 12f),
        )
        drawCircle(Color(0xFFFEF08A), radius = 8f, center = Offset(w * 0.20f, h * 0.65f))
    }

    // Brass stand + Earth globe right
    drawRoundRect(
        color = Color(0xFFB45309),
        topLeft = Offset(w * 0.56f, h * 0.72f),
        size = Size(w * 0.22f, h * 0.09f),
        cornerRadius = CornerRadius(8f, 8f),
    )
    drawLine(Color(0xFFF59E0B), Offset(w * 0.67f, h * 0.62f), Offset(w * 0.67f, h * 0.73f), strokeWidth = 6f)
    drawCircle(
        color = Color(0xFF38BDF8),
        radius = w * 0.21f,
        center = Offset(w * 0.67f, h * 0.40f),
    )
    // Green continent patches
    drawOval(
        color = Color(0xFF4ADE80),
        topLeft = Offset(w * 0.55f, h * 0.26f),
        size = Size(w * 0.14f, h * 0.18f),
    )
    drawOval(
        color = Color(0xFF22C55E),
        topLeft = Offset(w * 0.68f, h * 0.36f),
        size = Size(w * 0.12f, h * 0.14f),
    )
    drawArc(
        color = Color(0xFFFDE68A),
        startAngle = -75f,
        sweepAngle = 210f,
        useCenter = false,
        topLeft = Offset(w * 0.43f, h * 0.16f),
        size = Size(w * 0.48f, h * 0.48f),
        style = Stroke(width = 5f, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawHistoryArt(w: Float, h: Float) {
    // Classic marble temple columns
    drawRoundRect(Color(0xFFF1F5F9), Offset(w * 0.38f, h * 0.22f), Size(w * 0.46f, h * 0.09f), CornerRadius(4f, 4f))
    val pediment = Path().apply {
        moveTo(w * 0.34f, h * 0.23f)
        lineTo(w * 0.61f, h * 0.08f)
        lineTo(w * 0.88f, h * 0.23f)
        close()
    }
    drawPath(pediment, color = Color(0xFFE2E8F0))
    listOf(0.42f, 0.56f, 0.70f).forEach { x ->
        drawRoundRect(Color.White, Offset(w * x, h * 0.31f), Size(w * 0.09f, h * 0.34f), CornerRadius(3f, 3f))
    }
    drawRoundRect(Color(0xFFCBD5E1), Offset(w * 0.36f, h * 0.65f), Size(w * 0.50f, h * 0.09f), CornerRadius(4f, 4f))

    // Rolled parchment scroll foreground
    drawRoundRect(Color(0xFFFEF3C7), Offset(w * 0.18f, h * 0.58f), Size(w * 0.36f, h * 0.22f), CornerRadius(10f, 10f))
    drawRoundRect(Color(0xFFF59E0B), Offset(w * 0.16f, h * 0.56f), Size(w * 0.07f, h * 0.26f), CornerRadius(8f, 8f))
    drawLine(Color(0xFF92400E), Offset(w * 0.28f, h * 0.66f), Offset(w * 0.47f, h * 0.66f), strokeWidth = 3f, cap = StrokeCap.Round)
    drawLine(Color(0xFF92400E), Offset(w * 0.28f, h * 0.73f), Offset(w * 0.43f, h * 0.73f), strokeWidth = 3f, cap = StrokeCap.Round)
}

private fun DrawScope.drawEconomicsArt(w: Float, h: Float) {
    // Rising bar chart card
    drawRoundRect(Color.White, Offset(w * 0.30f, h * 0.24f), Size(w * 0.54f, h * 0.52f), CornerRadius(10f, 10f))
    drawRoundRect(Color(0xFF38BDF8), Offset(w * 0.38f, h * 0.52f), Size(w * 0.08f, h * 0.18f), CornerRadius(4f, 4f))
    drawRoundRect(Color(0xFFA78BFA), Offset(w * 0.52f, h * 0.42f), Size(w * 0.08f, h * 0.28f), CornerRadius(4f, 4f))
    drawRoundRect(Color(0xFF34D399), Offset(w * 0.66f, h * 0.32f), Size(w * 0.08f, h * 0.38f), CornerRadius(4f, 4f))
    // Golden coins stack left
    for (i in 0..2) {
        drawOval(
            color = if (i == 2) Color(0xFFFDE047) else Color(0xFFF59E0B),
            topLeft = Offset(w * 0.14f, h * (0.68f - i * 0.07f)),
            size = Size(w * 0.24f, h * 0.11f),
        )
    }
}
