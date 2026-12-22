package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ExamOption
import com.example.data.ExamQuestion
import com.example.ui.ActiveExamState
import com.example.ui.components.PhysicsDiagram
import com.example.ui.components.QuestionNavigatorSheet
import com.example.ui.theme.LocalExamColors
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DigitalExamScreen(
    activeState: ActiveExamState,
    bookmarkedKeys: Set<String>,
    onSelectAnswer: (questionNumber: Int, label: String) -> Unit,
    onGoToQuestion: (index: Int) -> Unit,
    onToggleBookmark: (ExamQuestion) -> Unit,
    onOpenConstants: () -> Unit,
    onSubmit: () -> Unit,
    onExit: () -> Unit,
) {
    var showExitDialog by remember { mutableStateOf(false) }
    var showSubmitDialog by remember { mutableStateOf(false) }
    var showNavigator by remember { mutableStateOf(false) }

    val examColors = LocalExamColors.current
    BackHandler { showExitDialog = true }

    val exam = activeState.exam
    val total = exam.questions.size
    val safeIndex = activeState.currentQuestionIndex.coerceIn(0, (total - 1).coerceAtLeast(0))
    val question = exam.questions.getOrNull(safeIndex)
    val selectedLabel = question?.let { activeState.selectedAnswers[it.number] }
    val isBookmarked = question != null && bookmarkedKeys.contains("${exam.id}_q${question.number}")
    val answeredCount = activeState.selectedAnswers.size
    val bookmarkedNumbers = remember(bookmarkedKeys, exam.id) {
        bookmarkedKeys
            .filter { it.startsWith("${exam.id}_q") }
            .mapNotNull { it.removePrefix("${exam.id}_q").toIntOrNull() }
            .toSet()
    }

    val timerSeconds = if (activeState.practiceMode) activeState.elapsedSeconds else activeState.remainingSeconds
    val isUrgent = !activeState.practiceMode && timerSeconds <= 120
    val timerText = formatTimer(timerSeconds)
    val progress = if (total > 0) (safeIndex + 1).toFloat() / total.toFloat() else 0f

    Scaffold(
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                TopAppBar(
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = exam.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (activeState.practiceMode) {
                                    "Practice • Question ${safeIndex + 1} of $total"
                                } else {
                                    "Question ${safeIndex + 1} of $total"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = { showExitDialog = true },
                            modifier = Modifier.testTag("exam_exit_button"),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Exit exam")
                        }
                    },
                    actions = {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isUrgent) examColors.wrongBg else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isUrgent) examColors.wrongBorder else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier.padding(end = 4.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = "Timer",
                                    tint = if (isUrgent) examColors.wrong else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = timerText,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = if (isUrgent) examColors.wrong else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        if (exam.subjectId == "physics") {
                            IconButton(
                                onClick = onOpenConstants,
                                modifier = Modifier.testTag("exam_constants_button"),
                            ) {
                                Icon(
                                    Icons.Rounded.Functions,
                                    contentDescription = "Constants reference",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (question != null) {
                            IconButton(
                                onClick = { onToggleBookmark(question) },
                                modifier = Modifier.testTag("exam_bookmark_button"),
                            ) {
                                Icon(
                                    imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark question",
                                    tint = if (isBookmarked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                )
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = if (activeState.practiceMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface),
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = { onGoToQuestion(safeIndex - 1) },
                        enabled = safeIndex > 0,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("exam_prev_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Previous",
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    FilledTonalButton(
                        onClick = { showNavigator = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("exam_navigator_button"),
                    ) {
                        Icon(Icons.Rounded.GridView, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "$answeredCount / $total answered",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                            maxLines = 1,
                        )
                    }

                    if (safeIndex < total - 1) {
                        Button(
                            onClick = { onGoToQuestion(safeIndex + 1) },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("exam_next_button"),
                        ) {
                            Text("Next")
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        Button(
                            onClick = { showSubmitDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("exam_submit_button"),
                        ) {
                            Text("Submit")
                        }
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        if (question == null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "No questions available in this exam.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter,
            ) {
                AnimatedContent(
                    targetState = question,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                    label = "question_transition",
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp),
                ) { q ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        // Calm, high-readability question surface
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                    ) {
                                        Text(
                                            text = "Question ${q.number}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                    if (!q.sectionLabel.isNullOrBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                        ) {
                                            Text(
                                                text = q.sectionLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = q.prompt,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 16.sp,
                                        lineHeight = 25.sp,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )

                                if (!q.diagramType.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Box(modifier = Modifier.padding(10.dp)) {
                                            PhysicsDiagram(diagramType = q.diagramType)
                                        }
                                    }
                                }
                            }
                        }

                        // Calm, tactile option cards
                        val revealFeedback = activeState.practiceMode && !selectedLabel.isNullOrBlank() && q.correctAnswer.isNotBlank()
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            q.options.forEach { option ->
                                ExamOptionCard(
                                    option = option,
                                    isSelected = selectedLabel.equals(option.label, ignoreCase = true),
                                    revealFeedback = revealFeedback,
                                    isCorrectAnswer = option.label.equals(q.correctAnswer, ignoreCase = true),
                                    onClick = { onSelectAnswer(q.number, option.label) },
                                )
                            }
                        }

                        if (revealFeedback) {
                            val gotItRight = selectedLabel.equals(q.correctAnswer, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (gotItRight) examColors.correctBg else examColors.wrongBg,
                                border = BorderStroke(1.dp, if (gotItRight) examColors.correctBorder else examColors.wrongBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = if (gotItRight) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                                        contentDescription = null,
                                        tint = if (gotItRight) examColors.correct else examColors.wrong,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (gotItRight) "Correct answer" else "Official answer: ${q.correctAnswer}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (gotItRight) examColors.correct else examColors.wrong,
                                        )
                                        Text(
                                            text = "Full AI explanations are generated after submitting.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        if (answeredCount == total && safeIndex < total - 1) {
                            OutlinedButton(
                                onClick = { showSubmitDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Rounded.TaskAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Finish & Grade Exam ($answeredCount/$total)")
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }
    }

    if (showNavigator) {
        QuestionNavigatorSheet(
            totalQuestions = total,
            currentIndex = safeIndex,
            selectedAnswers = activeState.selectedAnswers,
            bookmarkedNumbers = bookmarkedNumbers,
            questionNumbers = exam.questions.map { it.number },
            onSelectIndex = onGoToQuestion,
            onDismiss = { showNavigator = false },
        )
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(26.dp),
                )
            },
            title = { Text("Leave Exam?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Your current answers for ${exam.title} will be discarded if you leave before submitting.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExitDialog = false
                        onExit()
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Exit", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                Button(
                    onClick = { showExitDialog = false },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Keep Going")
                }
            },
        )
    }

    if (showSubmitDialog) {
        val unanswered = (total - answeredCount).coerceAtLeast(0)
        AlertDialog(
            onDismissRequest = { showSubmitDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.TaskAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(26.dp),
                )
            },
            title = { Text("Submit Exam?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    if (unanswered > 0) {
                        "You have $unanswered unanswered question${if (unanswered == 1) "" else "s"}. Submit now to see your score and official answer key?"
                    } else {
                        "All $total questions are answered. Ready to grade your exam?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitDialog = false
                        onSubmit()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Submit & Grade")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSubmitDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Review")
                }
            },
        )
    }
}

@Composable
private fun ExamOptionCard(
    option: ExamOption,
    isSelected: Boolean,
    revealFeedback: Boolean,
    isCorrectAnswer: Boolean,
    onClick: () -> Unit,
) {
    val examColors = LocalExamColors.current
    val targetBg = when {
        revealFeedback && isCorrectAnswer -> examColors.correctBg
        revealFeedback && isSelected && !isCorrectAnswer -> examColors.wrongBg
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.surface
    }
    val targetBorder = when {
        revealFeedback && isCorrectAnswer -> examColors.correctBorder
        revealFeedback && isSelected && !isCorrectAnswer -> examColors.wrongBorder
        isSelected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val targetPillBg = when {
        revealFeedback && isCorrectAnswer -> examColors.correct
        revealFeedback && isSelected && !isCorrectAnswer -> examColors.wrong
        isSelected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val targetPillFg = when {
        revealFeedback && (isCorrectAnswer || isSelected) -> MaterialTheme.colorScheme.surface
        isSelected -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }

    val bgColor by animateColorAsState(targetBg, tween(160), label = "option_bg")
    val borderColor by animateColorAsState(targetBorder, tween(160), label = "option_border")
    val pillBg by animateColorAsState(targetPillBg, tween(160), label = "option_pill_bg")

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(
            width = if (isSelected || (revealFeedback && isCorrectAnswer)) 1.75.dp else 1.dp,
            color = borderColor,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("option_${option.label}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(pillBg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = targetPillFg,
                )
            }
            Text(
                text = option.text,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (revealFeedback && isCorrectAnswer) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = "Correct option",
                    tint = examColors.correct,
                    modifier = Modifier.size(20.dp),
                )
            } else if (revealFeedback && isSelected && !isCorrectAnswer) {
                Icon(
                    Icons.Rounded.Cancel,
                    contentDescription = "Incorrect option",
                    tint = examColors.wrong,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private fun formatTimer(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
}
