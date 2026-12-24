package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.MonoFontFamily

private val LEADING_GREETING_REGEX = Regex(
    """^(?:hello|hi(?:\s+there)?|hey(?:\s+there)?|greetings|sure|certainly|absolutely|of course|great question|good question|no problem|happy to help)[!,.—\-:]+\s*""",
    RegexOption.IGNORE_CASE,
)

private val LEADING_SELF_INTRO_REGEX = Regex(
    """^(?:(?:i\s+am|i['’]m)\b[^.!?\n]{0,120}\b(?:tutor|assistant|ai|br@?vo|help\s+you)\b[^.!?\n]*[.!?]\s+|as\s+(?:an?\s+)?(?:ai|br@?vo)(?:\s+(?:tutor|assistant|language\s+model))?\b,\s*(?:i\s+(?:can|am|will|would|don['’]t|cannot|['’]m)\b[^.!?\n]*[.!?]\s+)?|as\s+(?:an?\s+)?(?:ai|br@?vo)(?:\s+(?:tutor|assistant|language\s+model))?\b[^.,!?\n]{0,80}[.!?]\s+)""",
    RegexOption.IGNORE_CASE,
)

private val LEADING_HERE_IS_REGEX = Regex(
    """^here(?:['’]s|\s+is)\s+(?:a\s+|the\s+)?(?:clear\s+|quick\s+|simple\s+|step-by-step\s+)?(?:explanation|breakdown|answer)[^:\n]*:\s*""",
    RegexOption.IGNORE_CASE,
)

private val NUMBERED_STEP_REGEX = Regex("""^(\d{1,2})[.)]\s+(.+)$""")
private val BULLET_REGEX = Regex("""^(?:[-*•])\s+(.+)$""")
private val CALLOUT_REGEX = Regex(
    """^\*{0,2}(tip|memory\s+tip|quick\s+tip|study\s+tip|key\s+takeaway|takeaway|shortcut|watch\s+out|common\s+trap|note)\*{0,2}\s*[:\-—]\s*\*{0,2}\s*(.+)$""",
    RegexOption.IGNORE_CASE,
)
private val INLINE_TOKEN_REGEX = Regex("""\*\*(.+?)\*\*|`([^`]+)`""")

/**
 * Removes repetitive AI self-introductions and canned opener lines while preserving
 * all educational content intact.
 */
fun stripAiBoilerplate(raw: String): String {
    var text = raw.replace("\r\n", "\n").trim()
    if (text.isEmpty()) return text

    // Iteratively peel unmistakable filler openers (max 3 passes to stay safe & bounded).
    repeat(3) {
        val before = text
        val withoutGreeting = LEADING_GREETING_REGEX.replaceFirst(text, "").trimStart()
        // Only apply greeting strip when real text remains so standalone "Sure." stays readable.
        if (withoutGreeting.isNotEmpty() && withoutGreeting.length != text.length) {
            text = withoutGreeting
        }
        val withoutIntro = LEADING_SELF_INTRO_REGEX.replaceFirst(text, "").trimStart()
        if (withoutIntro.isNotEmpty() && withoutIntro.length != text.length) {
            text = withoutIntro
        }
        val withoutHereIs = LEADING_HERE_IS_REGEX.replaceFirst(text, "").trimStart()
        if (withoutHereIs.isNotEmpty() && withoutHereIs.length != text.length) {
            text = withoutHereIs
        }
        if (text == before) return@repeat
    }

    return text.replace(Regex("\n{3,}"), "\n\n").trim()
}

private sealed interface StudyBlock {
    data class Paragraph(val text: String) : StudyBlock
    data class Bullet(val text: String) : StudyBlock
    data class NumberedStep(val number: String, val text: String) : StudyBlock
    data class Callout(val label: String, val text: String, val isWarning: Boolean) : StudyBlock
}

private fun parseStudyBlocks(raw: String): List<StudyBlock> {
    val cleaned = stripAiBoilerplate(raw)
    if (cleaned.isEmpty()) return emptyList()

    val blocks = mutableListOf<StudyBlock>()
    val paragraphBuffer = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraphBuffer.isNotEmpty()) {
            blocks.add(StudyBlock.Paragraph(paragraphBuffer.joinToString(" ")))
            paragraphBuffer.clear()
        }
    }

    for (rawLine in cleaned.lineSequence()) {
        val line = rawLine.trim()
        if (line.isEmpty()) {
            flushParagraph()
            continue
        }

        val calloutMatch = CALLOUT_REGEX.matchEntire(line)
        if (calloutMatch != null) {
            flushParagraph()
            val rawLabel = calloutMatch.groupValues[1].trim()
            val body = calloutMatch.groupValues[2].trim().trimEnd('*').trim()
            val isWarning = rawLabel.contains("watch", ignoreCase = true) ||
                rawLabel.contains("trap", ignoreCase = true)
            val displayLabel = rawLabel.replaceFirstChar { it.uppercase() }
            if (body.isNotEmpty()) {
                blocks.add(StudyBlock.Callout(displayLabel, body, isWarning))
            }
            continue
        }

        val stepMatch = NUMBERED_STEP_REGEX.matchEntire(line)
        if (stepMatch != null) {
            flushParagraph()
            blocks.add(StudyBlock.NumberedStep(stepMatch.groupValues[1], stepMatch.groupValues[2].trim()))
            continue
        }

        val bulletMatch = BULLET_REGEX.matchEntire(line)
        if (bulletMatch != null) {
            flushParagraph()
            blocks.add(StudyBlock.Bullet(bulletMatch.groupValues[1].trim()))
            continue
        }

        paragraphBuffer.add(line)
    }

    flushParagraph()
    return blocks
}

private fun buildFormattedSpan(
    text: String,
    strongColor: Color,
    codeBgColor: Color,
): AnnotatedString {
    return buildAnnotatedString {
        var cursor = 0
        for (match in INLINE_TOKEN_REGEX.findAll(text)) {
            if (match.range.first > cursor) {
                append(text.substring(cursor, match.range.first))
            }
            val boldText = match.groups[1]?.value
            val codeText = match.groups[2]?.value
            if (boldText != null) {
                val start = length
                append(boldText)
                addStyle(
                    SpanStyle(fontWeight = FontWeight.SemiBold, color = strongColor),
                    start = start,
                    end = length,
                )
            } else if (codeText != null) {
                val start = length
                append(" $codeText ")
                addStyle(
                    SpanStyle(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        color = strongColor,
                        background = codeBgColor,
                        fontSize = 12.5.sp,
                    ),
                    start = start,
                    end = length,
                )
            }
            cursor = match.range.last + 1
        }
        if (cursor < text.length) {
            append(text.substring(cursor))
        }
    }
}

/**
 * Renders AI tutor replies and wrong-answer explanations with clean visual structure:
 * bold highlights, monospace formula chips, numbered step badges, bullet points,
 * and tinted Tip / Watch-out callout boxes.
 */
@Composable
fun RichStudyText(
    text: String,
    modifier: Modifier = Modifier,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    accentColor: Color = MaterialTheme.colorScheme.secondary,
    accentContainerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
) {
    val blocks = remember(text) { parseStudyBlocks(text) }
    val codeBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)

    if (blocks.isEmpty()) {
        val fallback = remember(text) { text.trim() }
        if (fallback.isNotEmpty()) {
            Text(text = fallback, style = textStyle, color = textColor, modifier = modifier)
        }
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        blocks.forEach { block ->
            when (block) {
                is StudyBlock.Paragraph -> {
                    Text(
                        text = buildFormattedSpan(block.text, strongColor = textColor, codeBgColor = codeBg),
                        style = textStyle,
                        color = textColor,
                    )
                }

                is StudyBlock.Bullet -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .size(6.dp)
                                .background(accentColor, CircleShape),
                        )
                        Text(
                            text = buildFormattedSpan(block.text, strongColor = textColor, codeBgColor = codeBg),
                            style = textStyle,
                            color = textColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                is StudyBlock.NumberedStep -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(22.dp)
                                .background(accentContainerColor, RoundedCornerShape(7.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = block.number,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = accentColor,
                            )
                        }
                        Text(
                            text = buildFormattedSpan(block.text, strongColor = textColor, codeBgColor = codeBg),
                            style = textStyle,
                            color = textColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                is StudyBlock.Callout -> {
                    val container = if (block.isWarning) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                    }
                    val border = if (block.isWarning) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.25f)
                    } else {
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f)
                    }
                    val tint = if (block.isWarning) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.tertiary
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = container,
                        border = BorderStroke(1.dp, border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (block.isWarning) Icons.Rounded.WarningAmber else Icons.Rounded.Lightbulb,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier
                                    .padding(top = 1.dp)
                                    .size(16.dp),
                            )
                            Text(
                                text = buildAnnotatedString {
                                    val start = length
                                    append("${block.label}: ")
                                    addStyle(
                                        SpanStyle(fontWeight = FontWeight.Bold, color = tint),
                                        start = start,
                                        end = length,
                                    )
                                    append(buildFormattedSpan(block.text, strongColor = textColor, codeBgColor = codeBg))
                                },
                                style = textStyle.copy(lineHeight = 20.sp),
                                color = textColor,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Calm, modern 3-dot animated thinking indicator for streaming tutor and explanation states.
 */
@Composable
fun TypingDotsIndicator(
    color: Color = MaterialTheme.colorScheme.secondary,
    dotSize: Dp = 7.dp,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "typing_dots")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "typing_phase",
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        repeat(3) { index ->
            val offsetPhase = (phase + index * 0.22f) % 1f
            val wave = kotlin.math.sin(offsetPhase * Math.PI).toFloat().coerceAtLeast(0f)
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .offset(y = (-3f * wave).dp)
                    .alpha(0.35f + 0.65f * wave)
                    .background(color, CircleShape),
            )
        }
        Spacer(Modifier.width(2.dp))
    }
}
