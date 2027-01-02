package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AnalyticsEngine
import com.example.data.CohortAnalyticsResult
import com.example.data.ExamAttemptTimeline
import com.example.data.StreamType
import com.example.data.StudentAnalyticsDetail
import com.example.data.SubjectAnalysisSummary
import com.example.ui.theme.LocalExamColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RankBronze
import com.example.ui.theme.RankSilver

@Composable
internal fun CohortKpiStrip(cohort: CohortAnalyticsResult) {
    val examColors = LocalExamColors.current
    val impPrefix = if (cohort.cohortAverageImprovement > 0) "+" else ""
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CompactKpiCard(
            label = "COHORT AVG",
            value = "${cohort.cohortAveragePercent}%",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        CompactKpiCard(
            label = "AVG IMPROVE",
            value = "$impPrefix${cohort.cohortAverageImprovement}%",
            tint = when {
                cohort.cohortAverageImprovement > 0 -> examColors.correct
                cohort.cohortAverageImprovement < 0 -> examColors.wrong
                else -> examColors.skipped
            },
            modifier = Modifier.weight(1f),
        )
        CompactKpiCard(
            label = "RANKED",
            value = "${cohort.rankedStudents.size}",
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f),
        )
        CompactKpiCard(
            label = "ATTEMPTS",
            value = "${cohort.totalAttempts}",
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CompactKpiCard(
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = tint,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun SubjectFilterRow(
    selectedSubject: String,
    onSelectSubject: (String) -> Unit,
) {
    val options = listOf(
        "all" to "All Subjects",
        "physics" to "Physics",
        "biology" to "Biology",
        "chemistry" to "Chemistry",
        "geography" to "Geography",
        "economics" to "Economics",
        "history" to "History",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (id, label) ->
            FilterChip(
                selected = selectedSubject == id,
                onClick = { onSelectSubject(id) },
                shape = RoundedCornerShape(999.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedSubject == id,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                label = { Text(label) },
                modifier = Modifier.testTag("admin_filter_$id"),
            )
        }
    }
}

@Composable
internal fun StudentRankingCard(
    student: StudentAnalyticsDetail,
    subjectFilter: String,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
) {
    val examColors = LocalExamColors.current
    val subjectSummary = if (subjectFilter == "all") {
        null
    } else {
        student.subjectSummaries.firstOrNull { it.subjectId == subjectFilter }
    }
    val displayRank = subjectSummary?.subjectRank ?: student.overallRank
    val displayTotal = subjectSummary?.totalRankedInSubject ?: student.totalRankedStudents
    val displayAvg = subjectSummary?.averagePercent ?: student.overallAveragePercent
    val displayHasRetakes = subjectSummary?.hasRetakes ?: student.hasRetakes
    val displayDelta = when {
        subjectSummary != null && subjectSummary.hasRetakes -> subjectSummary.retakeImprovementDelta
        subjectSummary != null -> subjectSummary.trendDelta
        student.hasRetakes -> student.overallImprovementDelta
        else -> student.chronologicalTrendDelta
    }
    val displayAttempts = subjectSummary?.attemptsCount ?: student.totalAttempts
    val streamLabel = if (student.stream == StreamType.SOCIAL.id) "Social" else "Natural"
    val filteredTimelines = if (subjectFilter == "all") {
        student.examTimelines
    } else {
        student.examTimelines.filter { it.subjectId == subjectFilter }
    }
    val filteredAdvice = if (subjectFilter == "all") {
        student.studyAdvice
    } else {
        student.studyAdvice.filter { it.subjectId == subjectFilter }
    }

    val badgeColor = when (displayRank) {
        1 -> MaterialTheme.colorScheme.tertiary
        2 -> RankSilver
        3 -> RankBronze
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val badgeTextColor = if (displayRank in 1..3) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (expanded) 1.5.dp else 1.dp,
            color = if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_rank_card_${student.userId}"),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(badgeColor),
                    contentAlignment = Alignment.Center,
                ) {
                    if (displayRank == 1) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = "Rank 1",
                                tint = badgeTextColor,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "#1",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = badgeTextColor,
                            )
                        }
                    } else {
                        Text(
                            text = "#$displayRank",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = badgeTextColor,
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = student.fullName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "G${student.grade} $streamLabel • $displayAttempts attempt${if (displayAttempts == 1) "" else "s"} • Rank $displayRank/$displayTotal",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ImprovementPill(
                            delta = displayDelta,
                            labelSuffix = if (displayHasRetakes) " retake" else " trend",
                        )
                        if (displayRank <= 3) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "Top ${student.topPercentile}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "$displayAvg%",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = when {
                            displayAvg >= 80 -> examColors.correct
                            displayAvg >= 60 -> MaterialTheme.colorScheme.primary
                            else -> examColors.wrong
                        },
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Collapse details" else "Expand details",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (student.subjectSummaries.isNotEmpty()) {
                        Text(
                            text = "Subject Breakdown",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        student.subjectSummaries.forEach { subj ->
                            AdminSubjectBar(subj)
                        }
                    }

                    if (filteredTimelines.isNotEmpty()) {
                        Text(
                            text = "Attempt-by-Attempt Progress",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        filteredTimelines.forEach { timeline ->
                            AdminExamTimelineRow(timeline)
                        }
                    }

                    if (filteredAdvice.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lightbulb,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Generated Study Advice Preview",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                filteredAdvice.take(3).forEach { item ->
                                    Text(
                                        text = "• [${item.priorityLabel}] ${item.topic} (${item.currentPercent}% → ${item.targetPercent}%)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSubjectBar(summary: SubjectAnalysisSummary) {
    val examColors = LocalExamColors.current
    val delta = if (summary.hasRetakes) summary.retakeImprovementDelta else summary.trendDelta
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${summary.subjectName} • Rank #${summary.subjectRank}/${summary.totalRankedInSubject}",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "${summary.averagePercent}% (${if (delta > 0) "+" else ""}$delta% • ${summary.attemptsCount}x)",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { summary.averagePercent / 100f },
            color = when {
                summary.averagePercent >= 80 -> examColors.correct
                summary.averagePercent >= 60 -> MaterialTheme.colorScheme.primary
                else -> examColors.wrong
            },
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp)),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminExamTimelineRow(timeline: ExamAttemptTimeline) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = timeline.examTitle,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${AnalyticsEngine.subjectDisplayName(timeline.subjectId)} • ${timeline.attempts.size} attempt${if (timeline.attempts.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (timeline.isRetaken) {
                    ImprovementPill(delta = timeline.improvementDelta, labelSuffix = "")
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                timeline.attempts.forEachIndexed { idx, pt ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = if (idx == 0) {
                                "#${pt.attemptNumber}: ${pt.percent}%"
                            } else {
                                "→ #${pt.attemptNumber}: ${pt.percent}%"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ImprovementPill(
    delta: Int,
    labelSuffix: String = "",
) {
    val examColors = LocalExamColors.current
    val (bg, fg, icon) = when {
        delta > 0 -> Triple(examColors.correctBg, examColors.correct, Icons.AutoMirrored.Rounded.TrendingUp)
        delta < 0 -> Triple(examColors.wrongBg, examColors.wrong, Icons.AutoMirrored.Rounded.TrendingDown)
        else -> Triple(examColors.skippedBg, examColors.skipped, Icons.AutoMirrored.Rounded.TrendingFlat)
    }
    val prefix = if (delta > 0) "+" else ""
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = "$prefix$delta%$labelSuffix",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = fg,
            )
        }
    }
}

@Composable
internal fun AdminEmptyRankingsCard() {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = "No Exam Attempts Yet",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "When students sign in and complete exams, their scores, retake improvement, rankings, and study advice appear here automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
