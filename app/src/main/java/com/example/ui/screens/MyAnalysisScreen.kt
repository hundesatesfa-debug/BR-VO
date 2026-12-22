package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AnalyticsEngine
import com.example.data.AnalyticsReleaseRecord
import com.example.data.ExamAttemptTimeline
import com.example.data.StudentAnalyticsDetail
import com.example.data.StudentReportRecord
import com.example.data.SubjectAnalysisSummary
import com.example.data.TopicAdviceItem
import com.example.data.UiState
import com.example.ui.components.PeachWaveBackdrop
import com.example.ui.theme.GradNaturalEnd
import com.example.ui.theme.GradNaturalStart
import com.example.ui.theme.LocalExamColors
import com.example.ui.theme.MonoFontFamily
import java.text.DateFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyAnalysisScreen(
    releaseMeta: AnalyticsReleaseRecord?,
    reportState: UiState<StudentReportRecord?>,
    isSignedIn: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onPracticeExam: (String) -> Unit,
    onOpenSignIn: () -> Unit,
) {
    BackHandler(onBack = onBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        PeachWaveBackdrop(modifier = Modifier.align(Alignment.TopCenter))

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "My Performance Analysis",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "Private ranking, improvement & study plan",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("my_analysis_back_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        if (isSignedIn) {
                            IconButton(
                                onClick = onRefresh,
                                modifier = Modifier.testTag("my_analysis_refresh_button"),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh analysis")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                )
            },
            containerColor = Color.Transparent,
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter,
            ) {
                when {
                    !isSignedIn -> {
                        AnalysisStateCard(
                            icon = Icons.Rounded.AccountCircle,
                            title = "Sign In to View Your Rank",
                            body = "When your instructor releases performance analysis, sign in with Google to view your private ranking, retake improvement, and topic-by-topic study advice.",
                            actionLabel = "Sign In with Google",
                            actionTag = "my_analysis_signin_button",
                            onAction = onOpenSignIn,
                        )
                    }

                    releaseMeta == null || !releaseMeta.isReleased -> {
                        AnalysisStateCard(
                            icon = Icons.Rounded.Schedule,
                            title = "Analysis Not Released Yet",
                            body = "Every exam attempt you finish is saved securely. Once your instructor publishes the analysis, your personal rank, improvement curve, and study advice will appear right here.",
                            actionLabel = "Check Again",
                            actionTag = "my_analysis_check_button",
                            onAction = onRefresh,
                        )
                    }

                    reportState is UiState.Loading -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "Loading your released analysis...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    reportState is UiState.Error -> {
                        AnalysisStateCard(
                            icon = Icons.Rounded.Schedule,
                            title = "Could Not Load Analysis",
                            body = reportState.message,
                            actionLabel = "Retry",
                            actionTag = "my_analysis_retry_button",
                            onAction = onRefresh,
                        )
                    }

                    reportState is UiState.Success && reportState.data == null -> {
                        AnalysisStateCard(
                            icon = Icons.Rounded.School,
                            title = "Not Ranked in This Release Yet",
                            body = "Complete at least one cloud-synced exam attempt before the next release date to receive your personal rank, subject breakdown, and study advice.",
                            actionLabel = "Refresh",
                            actionTag = "my_analysis_unranked_refresh_button",
                            onAction = onRefresh,
                        )
                    }

                    reportState is UiState.Success && reportState.data != null -> {
                        val report = reportState.data
                        val detail = remember(report.releaseId, report.reportJson, report.overallRank) {
                            AnalyticsEngine.deserializeReportRecord(report)
                        }
                        val releasedDate = remember(report.releasedAt) {
                            val date = report.releasedAt?.toDate() ?: releaseMeta.releasedAt?.toDate()
                            if (date != null) DateFormat.getDateInstance(DateFormat.MEDIUM).format(date) else null
                        }
                        ReleasedAnalysisContent(
                            releaseTitle = report.releaseTitle.ifBlank { releaseMeta.releaseTitle },
                            releasedDate = releasedDate,
                            detail = detail,
                            onPracticeExam = onPracticeExam,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleasedAnalysisContent(
    releaseTitle: String,
    releasedDate: String?,
    detail: StudentAnalyticsDetail,
    onPracticeExam: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            HeroRankCard(
                releaseTitle = releaseTitle,
                releasedDate = releasedDate,
                detail = detail,
            )
        }

        if (detail.subjectSummaries.isNotEmpty()) {
            item {
                Text(
                    text = "Subject Rankings & Improvement",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            items(detail.subjectSummaries, key = { "subj_${it.subjectId}" }) { summary ->
                StudentSubjectSummaryCard(summary)
            }
        }

        if (detail.studyAdvice.isNotEmpty()) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "What to Study Next",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
            items(detail.studyAdvice, key = { "advice_${it.examId}" }) { item ->
                StudyAdviceCard(
                    item = item,
                    onPracticeExam = { onPracticeExam(item.examId) },
                )
            }
        }

        if (detail.examTimelines.isNotEmpty()) {
            item {
                Text(
                    text = "Attempt-by-Attempt History",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            items(detail.examTimelines, key = { "hist_${it.examId}" }) { timeline ->
                StudentExamTimelineCard(timeline)
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun HeroRankCard(
    releaseTitle: String,
    releasedDate: String?,
    detail: StudentAnalyticsDetail,
) {
    val delta = if (detail.hasRetakes) detail.overallImprovementDelta else detail.chronologicalTrendDelta
    val deltaPrefix = if (delta > 0) "+" else ""
    val deltaLabel = if (detail.hasRetakes) "Retake Gain" else "Score Trend"

    Surface(
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("my_analysis_hero_card"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(GradNaturalStart, GradNaturalEnd)))
                .padding(22.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = releaseTitle.ifBlank { "Performance Analysis" },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (releasedDate != null) {
                            Text(
                                text = "Released $releasedDate",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f),
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.22f),
                    ) {
                        Text(
                            text = "Top ${detail.topPercentile}%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = MonoFontFamily,
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.2f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = "Overall Rank",
                            tint = Color.White,
                            modifier = Modifier
                                .padding(12.dp)
                                .size(34.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Rank #${detail.overallRank}",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                            ),
                            color = Color.White,
                        )
                        Text(
                            text = "out of ${detail.totalRankedStudents} ranked student${if (detail.totalRankedStudents == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HeroMetricPill(
                        label = "AVG SCORE",
                        value = "${detail.overallAveragePercent}%",
                        modifier = Modifier.weight(1f),
                    )
                    HeroMetricPill(
                        label = deltaLabel.uppercase(),
                        value = "$deltaPrefix$delta%",
                        modifier = Modifier.weight(1f),
                    )
                    HeroMetricPill(
                        label = "ATTEMPTS",
                        value = "${detail.totalAttempts} (${detail.uniqueExamsCount} ex)",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = Color.White,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StudentSubjectSummaryCard(summary: SubjectAnalysisSummary) {
    val examColors = LocalExamColors.current
    val delta = if (summary.hasRetakes) summary.retakeImprovementDelta else summary.trendDelta
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.subjectName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Rank #${summary.subjectRank} of ${summary.totalRankedInSubject} • ${summary.attemptsCount} attempt${if (summary.attemptsCount == 1) "" else "s"} across ${summary.uniqueExamsCount} exam${if (summary.uniqueExamsCount == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = "${summary.averagePercent}%",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = when {
                        summary.averagePercent >= 80 -> examColors.correct
                        summary.averagePercent >= 60 -> MaterialTheme.colorScheme.primary
                        else -> examColors.wrong
                    },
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ImprovementPill(
                    delta = delta,
                    labelSuffix = if (summary.hasRetakes) " retake improvement" else " score trend",
                )
                Text(
                    text = "Best avg: ${summary.bestScoreAveragePercent}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StudyAdviceCard(
    item: TopicAdviceItem,
    onPracticeExam: () -> Unit,
) {
    val examColors = LocalExamColors.current
    val (badgeBg, badgeFg, borderColor) = when (item.priorityLabel) {
        "HIGH" -> Triple(examColors.wrongBg, examColors.wrong, examColors.wrongBorder.copy(alpha = 0.55f))
        "MEDIUM" -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        else -> Triple(examColors.correctBg, examColors.correct, examColors.correctBorder.copy(alpha = 0.45f))
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeBg,
                ) {
                    Text(
                        text = "${item.priorityLabel} PRIORITY",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Text(
                    text = "${item.currentPercent}% → ${item.targetPercent}% target",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = item.topic,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "${item.subjectName} • ${item.examTitle}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = item.advice,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = onPracticeExam,
                    modifier = Modifier.testTag("practice_advice_${item.examId}"),
                ) {
                    Text("Practice Now")
                    Spacer(Modifier.size(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentExamTimelineCard(timeline: ExamAttemptTimeline) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = timeline.examTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${AnalyticsEngine.subjectDisplayName(timeline.subjectId)} • Avg ${timeline.averagePercent}% • Best ${timeline.bestPercent}%",
                        style = MaterialTheme.typography.bodySmall,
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
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = if (idx == 0) {
                                "#${pt.attemptNumber}: ${pt.score}/${pt.totalQuestions} (${pt.percent}%)"
                            } else {
                                "→ #${pt.attemptNumber}: ${pt.score}/${pt.totalQuestions} (${pt.percent}%)"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalysisStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    actionLabel: String,
    actionTag: String,
    onAction: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .padding(24.dp)
            .widthIn(max = 440.dp),
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.testTag(actionTag),
            ) {
                Text(actionLabel)
            }
        }
    }
}
