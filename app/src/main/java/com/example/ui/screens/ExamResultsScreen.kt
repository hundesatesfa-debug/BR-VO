package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ExamPart
import com.example.data.ExamQuestion
import com.example.data.LocalAttemptResult
import com.example.data.SavedStudyPdf
import com.example.share.MotivationalCardData
import com.example.ui.ExplanationUiState
import com.example.ui.components.MotivationalCardSheet
import com.example.ui.components.RichStudyText
import com.example.ui.components.ShareAchievementBanner
import com.example.ui.components.TypingDotsIndicator
import com.example.ui.theme.LocalExamColors
import com.example.ui.theme.MonoFontFamily
import java.util.Locale
import kotlin.math.roundToInt

private enum class ReviewFilter(val label: String) {
    ALL("All"),
    WRONG("Wrong"),
    CORRECT("Correct"),
    SKIPPED("Skipped"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamResultsScreen(
    result: LocalAttemptResult,
    examPart: ExamPart?,
    nextExam: ExamPart?,
    isSignedIn: Boolean,
    isUnlocked: Boolean,
    syncSaving: Boolean,
    lastSyncSucceeded: Boolean?,
    explanations: Map<String, ExplanationUiState>,
    isGeneratingPdf: Boolean,
    savedPdfForPrompt: SavedStudyPdf?,
    existingExamPdf: SavedStudyPdf?,
    onRequestExplanation: (question: ExamQuestion, userPick: String?, forceRetry: Boolean) -> Unit,
    onAskTutor: (question: ExamQuestion, userPick: String?) -> Unit,
    onGeneratePdf: (missed: List<Pair<ExamQuestion, String?>>) -> Unit,
    onOpenPdf: (SavedStudyPdf) -> Unit,
    onExportPdf: (SavedStudyPdf) -> Unit,
    onSharePdf: (SavedStudyPdf) -> Unit,
    onDismissPdfPrompt: () -> Unit,
    onDeletePdf: (SavedStudyPdf) -> Unit,
    onBackToExams: () -> Unit,
    onRetry: () -> Unit,
    onOpenNextExam: (ExamPart) -> Unit,
    onOpenSignIn: () -> Unit,
    subjectLabel: String = "ESSLCE Exam",
    studentName: String? = null,
) {
    BackHandler(onBack = onBackToExams)
    var showShareCardSheet by remember { mutableStateOf(false) }

    val missedQuestions = remember(examPart, result) {
        examPart?.questions.orEmpty()
            .filter { q ->
                q.correctAnswer.isNotBlank() && run {
                    val pick = result.selectedAnswers[q.number]
                    pick.isNullOrBlank() || !pick.equals(q.correctAnswer, ignoreCase = true)
                }
            }
            .map { q -> q to result.selectedAnswers[q.number] }
    }

    val explainedTerminalCount = missedQuestions.count { (q, _) ->
        val st = explanations["${result.examId}_q${q.number}"]
        st is ExplanationUiState.Success || st is ExplanationUiState.Error
    }
    var autoPdfTriggered by remember(
        result.examId,
        result.durationSeconds,
        result.correctCount,
        result.wrongCount,
        result.skippedCount,
    ) { mutableStateOf(false) }
    LaunchedEffect(missedQuestions.size, explainedTerminalCount, isGeneratingPdf, autoPdfTriggered) {
        if (
            !autoPdfTriggered &&
            !isGeneratingPdf &&
            missedQuestions.isNotEmpty() &&
            explainedTerminalCount == missedQuestions.size
        ) {
            autoPdfTriggered = true
            onGeneratePdf(missedQuestions)
        }
    }

    var pdfPendingDelete by remember { mutableStateOf<SavedStudyPdf?>(null) }

    val percent = if (result.scoredQuestions > 0) {
        ((result.correctCount.toDouble() / result.scoredQuestions.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
    } else 0

    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val sweep by animateFloatAsState(
        targetValue = if (started) (percent / 100f) * 360f else 0f,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "score_arc",
    )

    var filter by remember { mutableStateOf(ReviewFilter.ALL) }
    val reviewItems = remember(examPart, result, filter) {
        val qs = examPart?.questions.orEmpty()
        qs.filter { q ->
            val picked = result.selectedAnswers[q.number]
            when (filter) {
                ReviewFilter.ALL -> true
                ReviewFilter.CORRECT -> !picked.isNullOrBlank() && picked.equals(q.correctAnswer, true)
                ReviewFilter.WRONG -> !picked.isNullOrBlank() && !picked.equals(q.correctAnswer, true)
                ReviewFilter.SKIPPED -> picked.isNullOrBlank()
            }
        }
    }

    val mins = result.durationSeconds / 60
    val secs = result.durationSeconds % 60
    val timeLabel = "${mins}m ${secs.toString().padStart(2, '0')}s"

    val gradeLabel = when {
        percent >= 85 -> "Outstanding Mastery"
        percent >= 70 -> "Strong Performance"
        percent >= 50 -> "Good Progress"
        else -> "Keep Practicing"
    }
    val examColors = LocalExamColors.current
    val gaugeColor = when {
        percent >= 70 -> examColors.correct
        percent >= 50 -> MaterialTheme.colorScheme.primary
        else -> examColors.wrong
    }

    Scaffold(
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Exam Results",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = result.examTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBackToExams, modifier = Modifier.testTag("results_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to exams")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Hero score card
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = gaugeColor.copy(alpha = 0.12f),
                            ) {
                                Text(
                                    text = gradeLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = gaugeColor,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }

                            Box(modifier = Modifier.size(144.dp), contentAlignment = Alignment.Center) {
                                val trackColor = MaterialTheme.colorScheme.surfaceVariant
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val stroke = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                                    drawArc(
                                        color = trackColor,
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = stroke,
                                    )
                                    drawArc(
                                        color = gaugeColor,
                                        startAngle = -90f,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        style = stroke,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$percent%",
                                        style = MaterialTheme.typography.displaySmall.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${result.correctCount} / ${result.scoredQuestions}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MetricPill("Correct", "${result.correctCount}", examColors.correct, examColors.correctBg, Modifier.weight(1f))
                                MetricPill("Wrong", "${result.wrongCount}", examColors.wrong, examColors.wrongBg, Modifier.weight(1f))
                                MetricPill("Skipped", "${result.skippedCount}", examColors.skipped, examColors.skippedBg, Modifier.weight(1f))
                            }

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            ) {
                                Text(
                                    text = "Completed in $timeLabel",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }

                            // Cloud sync status or registration prompt
                            if (isUnlocked) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = if (lastSyncSucceeded == true) Icons.Rounded.CloudDone else Icons.Rounded.CloudUpload,
                                        contentDescription = null,
                                        tint = if (lastSyncSucceeded == true) examColors.correct else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = when {
                                            isSignedIn && syncSaving -> "Saving score to your account..."
                                            isSignedIn && lastSyncSucceeded == true -> "Score & progress synced to cloud"
                                            isSignedIn -> "Saved on this device"
                                            else -> "Saved offline on this device"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(20.dp))
                                        Text(
                                            text = "Register to save your score and unlock all remaining exams.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(onClick = onOpenSignIn) {
                                            Text("Register")
                                        }
                                    }
                                }
                            }

                            // Primary CTAs
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onRetry,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("results_retry_button"),
                                ) {
                                    Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retry")
                                }
                                if (nextExam != null) {
                                    Button(
                                        onClick = { onOpenNextExam(nextExam) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("results_next_exam_button"),
                                    ) {
                                        Text(if (isUnlocked || nextExam.isFree) "Next Exam" else "Unlock Next")
                                        Spacer(Modifier.width(4.dp))
                                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                } else {
                                    Button(
                                        onClick = onBackToExams,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    ) {
                                        Text("All Exams")
                                    }
                                }
                            }
                        }
                    }
                }

                // Shareable motivational achievement card trigger
                item {
                    ShareAchievementBanner(
                        onClick = { showShareCardSheet = true },
                    )
                }

                // Review PDF card (auto-generated after AI explanations complete, or manually triggered)
                if (missedQuestions.isNotEmpty()) {
                    item {
                        ReviewPdfActionCard(
                            isGenerating = isGeneratingPdf,
                            existingPdf = existingExamPdf,
                            explainedCount = explainedTerminalCount,
                            totalMissed = missedQuestions.size,
                            onGenerateClick = {
                                autoPdfTriggered = true
                                onGeneratePdf(missedQuestions)
                            },
                            onOpenPdf = onOpenPdf,
                            onExportPdf = onExportPdf,
                            onSharePdf = onSharePdf,
                            onRequestDelete = { pdfPendingDelete = it },
                        )
                    }
                }

                // Review section header
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Answer Review & Explanations",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Wrong and skipped items are explained automatically. Tap Explain on any correct item to review further.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ReviewFilter.entries) { f ->
                                val count = when (f) {
                                    ReviewFilter.ALL -> examPart?.questions?.size ?: 0
                                    ReviewFilter.WRONG -> result.wrongCount
                                    ReviewFilter.CORRECT -> result.correctCount
                                    ReviewFilter.SKIPPED -> result.skippedCount
                                }
                                FilterChip(
                                    selected = filter == f,
                                    onClick = { filter = f },
                                    shape = RoundedCornerShape(999.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = filter == f,
                                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                                    ),
                                    label = { Text("${f.label} ($count)") },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("results_filter_${f.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }

                if (reviewItems.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "No questions in this category.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    }
                } else {
                    items(reviewItems, key = { it.number }) { q ->
                        val userPick = result.selectedAnswers[q.number]
                        val expKey = "${result.examId}_q${q.number}"
                        ReviewQuestionCard(
                            examId = result.examId,
                            question = q,
                            userPick = userPick,
                            explanationState = explanations[expKey] ?: ExplanationUiState.Idle,
                            onRequestExplanation = { forceRetry ->
                                onRequestExplanation(q, userPick, forceRetry)
                            },
                            onAskTutor = { onAskTutor(q, userPick) },
                        )
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (savedPdfForPrompt != null && savedPdfForPrompt.examId == result.examId) {
        AlertDialog(
            onDismissRequest = onDismissPdfPrompt,
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            },
            title = { Text("Your Review PDF Is Ready") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "All missed and skipped questions (${savedPdfForPrompt.wrongCount} wrong, ${savedPdfForPrompt.skippedCount} skipped) with their AI explanations have been compiled into a printable study PDF.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "It stays safely inside your Saved → PDFs library and will only be deleted if you choose to delete it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onExportPdf(savedPdfForPrompt)
                        onDismissPdfPrompt()
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("pdf_prompt_save_button"),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Copy")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            onOpenPdf(savedPdfForPrompt)
                            onDismissPdfPrompt()
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("pdf_prompt_open_button"),
                    ) {
                        Text("Open")
                    }
                    TextButton(
                        onClick = onDismissPdfPrompt,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("pdf_prompt_keep_button"),
                    ) {
                        Text("Keep in App")
                    }
                }
            },
        )
    }

    pdfPendingDelete?.let { pdf ->
        AlertDialog(
            onDismissRequest = { pdfPendingDelete = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Delete Review PDF?") },
            text = {
                Text("This will permanently remove \"${pdf.examTitle}\" review PDF from your device.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pdfPendingDelete = null
                        onDeletePdf(pdf)
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_delete_pdf_button"),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pdfPendingDelete = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showShareCardSheet) {
        val cardData = remember(result, subjectLabel, studentName) {
            MotivationalCardData.fromLocalResult(
                result = result,
                subjectLabel = subjectLabel,
                studentName = studentName,
            )
        }
        MotivationalCardSheet(
            data = cardData,
            onDismiss = { showShareCardSheet = false },
        )
    }
}

@Composable
private fun ReviewPdfActionCard(
    isGenerating: Boolean,
    existingPdf: SavedStudyPdf?,
    explainedCount: Int,
    totalMissed: Int,
    onGenerateClick: () -> Unit,
    onOpenPdf: (SavedStudyPdf) -> Unit,
    onExportPdf: (SavedStudyPdf) -> Unit,
    onSharePdf: (SavedStudyPdf) -> Unit,
    onRequestDelete: (SavedStudyPdf) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            isGenerating -> "Building Review PDF..."
                            existingPdf != null -> "Wrong-Answer Review PDF Saved"
                            else -> "Review PDF Study Sheet"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = when {
                            isGenerating -> "Compiling $totalMissed missed questions & AI explanations."
                            existingPdf != null -> "${existingPdf.wrongCount} wrong • ${existingPdf.skippedCount} skipped • ${formatFileSize(existingPdf.fileSizeBytes)} • Kept until you delete it"
                            else -> "$explainedCount/$totalMissed explanations ready — PDF builds automatically when done."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (isGenerating) {
                    CircularProgressIndicator(strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                }
            }

            if (!isGenerating && existingPdf != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = { onExportPdf(existingPdf) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("results_save_pdf_button"),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Save Copy")
                    }
                    OutlinedButton(
                        onClick = { onOpenPdf(existingPdf) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("results_open_pdf_button"),
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = "Open PDF", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Open")
                    }
                    IconButton(
                        onClick = { onSharePdf(existingPdf) },
                        modifier = Modifier.testTag("results_share_pdf_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share PDF")
                    }
                    IconButton(
                        onClick = { onRequestDelete(existingPdf) },
                        modifier = Modifier.testTag("results_delete_pdf_button"),
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete PDF")
                    }
                }
            } else if (!isGenerating) {
                OutlinedButton(
                    onClick = onGenerateClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("results_create_pdf_button"),
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Create Review PDF Now")
                }
            }
        }
    }
}

private fun formatFileSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "${kb.roundToInt()} KB"
    return String.format(Locale.US, "%.1f MB", kb / 1024.0)
}

@Composable
private fun MetricPill(
    label: String,
    value: String,
    fg: Color,
    bg: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.16f)),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                color = fg,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = 0.9f),
            )
        }
    }
}

@Composable
private fun ReviewQuestionCard(
    examId: String,
    question: ExamQuestion,
    userPick: String?,
    explanationState: ExplanationUiState,
    onRequestExplanation: (forceRetry: Boolean) -> Unit,
    onAskTutor: () -> Unit,
) {
    val examColors = LocalExamColors.current
    val isCorrect = !userPick.isNullOrBlank() && userPick.equals(question.correctAnswer, true)
    val isSkipped = userPick.isNullOrBlank()
    val statusColor = when {
        isCorrect -> examColors.correct
        isSkipped -> examColors.skipped
        else -> examColors.wrong
    }
    val statusBg = when {
        isCorrect -> examColors.correctBg
        isSkipped -> examColors.skippedBg
        else -> examColors.wrongBg
    }
    val statusIcon = when {
        isCorrect -> Icons.Rounded.CheckCircle
        isSkipped -> Icons.Rounded.RemoveCircleOutline
        else -> Icons.Rounded.Cancel
    }
    val statusWord = when {
        isCorrect -> "Correct"
        isSkipped -> "Skipped"
        else -> "Wrong"
    }
    val explainerHeading = when {
        isCorrect -> "Quick breakdown"
        isSkipped -> "Solution guide"
        else -> "Why this is right"
    }
    val correctOptionText = question.options.firstOrNull { it.label.equals(question.correctAnswer, true) }?.text.orEmpty()
    val userOptionText = question.options.firstOrNull { it.label.equals(userPick, true) }?.text.orEmpty()

    // Automatically generate AI explanation ONLY for wrong or skipped answers after exam completion
    LaunchedEffect(examId, question.number, isCorrect) {
        if (!isCorrect && question.correctAnswer.isNotBlank() && explanationState is ExplanationUiState.Idle) {
            onRequestExplanation(false)
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Question number pill + status chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = "Q${question.number}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusBg,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(statusIcon, contentDescription = null, tint = statusColor, modifier = Modifier.size(15.dp))
                        Text(
                            text = statusWord,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = statusColor,
                        )
                    }
                }
            }

            Text(
                text = question.prompt,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Option comparison chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!isSkipped && !isCorrect && userPick != null) {
                    ReviewOptionStrip(
                        badgeLetter = userPick,
                        label = "Your pick",
                        optionText = userOptionText,
                        fg = examColors.wrong,
                        bg = examColors.wrongBg,
                        isCorrect = false,
                    )
                }
                ReviewOptionStrip(
                    badgeLetter = question.correctAnswer,
                    label = if (isCorrect) "Your answer" else "Correct answer",
                    optionText = correctOptionText,
                    fg = examColors.correct,
                    bg = examColors.correctBg,
                    isCorrect = true,
                )
            }

            // Explanation Card (auto for wrong/skipped, on-demand for correct)
            when (explanationState) {
                ExplanationUiState.Idle -> {
                    if (isCorrect) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = { onRequestExplanation(false) },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("explain_button_q${question.number}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lightbulb,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Explain", color = MaterialTheme.colorScheme.secondary)
                            }
                            TextButton(
                                onClick = onAskTutor,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("ask_tutor_q${question.number}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChatBubbleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Ask Tutor")
                            }
                        }
                    }
                }

                ExplanationUiState.Loading -> {
                    AiExplanationContainer(heading = explainerHeading, isError = false) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 4.dp),
                        ) {
                            TypingDotsIndicator(color = MaterialTheme.colorScheme.secondary)
                            Text(
                                text = "Breaking down the answer...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                is ExplanationUiState.Streaming -> {
                    AiExplanationContainer(heading = explainerHeading, isError = false) {
                        RichStudyText(
                            text = explanationState.text,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp,
                            ),
                            textColor = MaterialTheme.colorScheme.onSurface,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            accentContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        )
                    }
                }

                is ExplanationUiState.Success -> {
                    AiExplanationContainer(
                        heading = explainerHeading,
                        isError = false,
                        fromCache = explanationState.fromCache,
                    ) {
                        RichStudyText(
                            text = explanationState.text,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp,
                            ),
                            textColor = MaterialTheme.colorScheme.onSurface,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            accentContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                TextButton(
                                    onClick = onAskTutor,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("ask_tutor_q${question.number}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChatBubbleOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Ask follow-up",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }

                is ExplanationUiState.Error -> {
                    AiExplanationContainer(heading = "Explanation unavailable", isError = true) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = explanationState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = examColors.wrong,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(
                                onClick = { onRequestExplanation(true) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, examColors.wrong.copy(alpha = 0.45f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("retry_explain_q${question.number}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Retry explanation",
                                    tint = examColors.wrong,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Retry", color = examColors.wrong, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewOptionStrip(
    badgeLetter: String,
    label: String,
    optionText: String,
    fg: Color,
    bg: Color,
    isCorrect: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .background(fg.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = badgeLetter.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = fg,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                    ),
                    color = fg.copy(alpha = 0.85f),
                )
                Text(
                    text = optionText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (isCorrect) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = fg,
                )
            }
            Icon(
                imageVector = if (isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                contentDescription = null,
                tint = fg.copy(alpha = 0.85f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun AiExplanationContainer(
    heading: String,
    isError: Boolean,
    fromCache: Boolean = false,
    content: @Composable () -> Unit,
) {
    val examColors = LocalExamColors.current
    val accent = if (isError) examColors.wrong else MaterialTheme.colorScheme.secondary
    val surfaceBg = if (isError) {
        examColors.wrongBg
    } else {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.28f)
    }
    val borderColor = if (isError) {
        examColors.wrong.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = surfaceBg,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            // Crisp vertical accent stripe gives every takeaway visual focus without heavy clutter
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accent),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 13.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .background(accent.copy(alpha = 0.14f), RoundedCornerShape(7.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isError) Icons.Rounded.ErrorOutline else Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        text = heading,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        modifier = Modifier.weight(1f),
                    )
                    if (fromCache && !isError) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = examColors.correctBg,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = examColors.correct,
                                    modifier = Modifier.size(11.dp),
                                )
                                Text(
                                    text = "Instant",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                    ),
                                    color = examColors.correct,
                                )
                            }
                        }
                    }
                }
                content()
            }
        }
    }
}
