package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BookmarkRecord
import com.example.data.ExamAttemptRecord
import com.example.data.SavedStudyPdf
import com.example.data.StudentProfile
import com.example.data.UiState
import com.example.share.MotivationalCardData
import com.example.ui.MainUiState
import com.example.ui.components.MotivationalCardSheet
import com.example.ui.components.StudentRegistrationForm
import com.example.ui.theme.LocalExamColors
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun BookmarksScreen(
    uiState: MainUiState,
    savedPdfs: List<SavedStudyPdf>,
    onJumpToBookmark: (BookmarkRecord) -> Unit,
    onRemoveBookmark: (BookmarkRecord) -> Unit,
    onOpenPdf: (SavedStudyPdf) -> Unit,
    onExportPdf: (SavedStudyPdf) -> Unit,
    onSharePdf: (SavedStudyPdf) -> Unit,
    onDeletePdf: (SavedStudyPdf) -> Unit,
    onRegisterSubmit: (StudentProfile) -> Unit,
    onOpenCloudBackup: () -> Unit,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    contentPadding: PaddingValues,
    studentName: String? = null,
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Bookmarks, 1 = History, 2 = PDFs
    var shareCardAttempt by remember { mutableStateOf<ExamAttemptRecord?>(null) }
    var pdfPendingDelete by remember { mutableStateOf<SavedStudyPdf?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (!uiState.isUnlocked) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(bottom = 22.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(126.dp)
                                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_auth_banner),
                                contentDescription = "Register for bookmarks and history",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                                        ),
                                    ),
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(16.dp),
                            ) {
                                Text(
                                    text = "Saved & Exam History",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                )
                                Text(
                                    text = "Register your info first, or continue with Google below",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.9f),
                                )
                            }
                        }

                        StudentRegistrationForm(
                            initialProfile = uiState.localProfile,
                            submitLabel = "Register & Unlock All Exams",
                            showGoogleOption = true,
                            googleErrorMessage = uiState.authErrorMessage,
                            onRegisterSubmit = onRegisterSubmit,
                            onAuthSuccess = onAuthSuccess,
                            onAuthError = onAuthError,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Saved & History",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = if (uiState.isSignedIn) "Synced with your Google account" else "Saved offline on this device",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (!uiState.isSignedIn) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "Connect Google to back up & sync across devices.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onOpenCloudBackup) {
                                    Text("Connect")
                                }
                            }
                        }
                    }
                }

                item {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("tab_bookmarks"),
                        ) {
                            Text("Bookmarks", maxLines = 1)
                        }
                        SegmentedButton(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("tab_history"),
                        ) {
                            Text("History", maxLines = 1)
                        }
                        SegmentedButton(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("tab_pdfs"),
                        ) {
                            Text(if (savedPdfs.isNotEmpty()) "PDFs (${savedPdfs.size})" else "PDFs", maxLines = 1)
                        }
                    }
                }

                when (selectedTab) {
                    0 -> when (val state = uiState.bookmarksState) {
                        is UiState.Loading -> item {
                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        is UiState.Error -> item {
                            Text(state.message, color = MaterialTheme.colorScheme.error)
                        }
                        is UiState.Success -> {
                            if (state.data.isEmpty()) {
                                item {
                                    EmptySavedCard(
                                        icon = Icons.Rounded.BookmarkBorder,
                                        title = "No bookmarked questions yet",
                                        subtitle = "Tap the bookmark icon during any exam to save tricky questions for quick review.",
                                    )
                                }
                            } else {
                                items(state.data, key = { it.id.ifBlank { "${it.examId}_${it.questionNumber}" } }) { bm ->
                                    BookmarkItemCard(
                                        bookmark = bm,
                                        onClick = { onJumpToBookmark(bm) },
                                        onRemove = { onRemoveBookmark(bm) },
                                    )
                                }
                            }
                        }
                    }

                    1 -> when (val state = uiState.attemptsState) {
                        is UiState.Loading -> item {
                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        is UiState.Error -> item {
                            Text(state.message, color = MaterialTheme.colorScheme.error)
                        }
                        is UiState.Success -> {
                            if (state.data.isEmpty()) {
                                item {
                                    EmptySavedCard(
                                        icon = Icons.Rounded.History,
                                        title = "No completed attempts yet",
                                        subtitle = "Finish any Physics, Biology, or Geography exam to log your score, accuracy, and timing here.",
                                    )
                                }
                            } else {
                                itemsIndexed(
                                    items = state.data,
                                    key = { idx, it -> it.id.ifBlank { "${it.examId}_${it.durationSeconds}_$idx" } },
                                ) { _, attempt ->
                                    AttemptHistoryCard(
                                        attempt = attempt,
                                        onShare = { shareCardAttempt = attempt },
                                    )
                                }
                            }
                        }
                    }

                    else -> if (savedPdfs.isEmpty()) {
                        item {
                            EmptySavedCard(
                                icon = Icons.Rounded.PictureAsPdf,
                                title = "No review PDFs yet",
                                subtitle = "After finishing an exam and generating AI explanations for wrong answers, your printable PDF study sheet is automatically kept here until you delete it.",
                            )
                        }
                    } else {
                        items(savedPdfs, key = { it.id }) { pdf ->
                            SavedPdfCard(
                                pdf = pdf,
                                onOpen = { onOpenPdf(pdf) },
                                onExport = { onExportPdf(pdf) },
                                onShare = { onSharePdf(pdf) },
                                onRequestDelete = { pdfPendingDelete = pdf },
                            )
                        }
                    }
                }

                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }

    pdfPendingDelete?.let { pdf ->
        AlertDialog(
            onDismissRequest = { pdfPendingDelete = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Delete Review PDF?") },
            text = {
                Text("This permanently removes the \"${pdf.examTitle}\" review PDF from your device. Other saved PDFs are unaffected.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pdfPendingDelete = null
                        onDeletePdf(pdf)
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("saved_confirm_delete_pdf"),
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

    shareCardAttempt?.let { attempt ->
        val cardData = remember(attempt, studentName) {
            MotivationalCardData.fromAttemptRecord(
                attempt = attempt,
                studentName = studentName,
            )
        }
        MotivationalCardSheet(
            data = cardData,
            onDismiss = { shareCardAttempt = null },
        )
    }
}

@Composable
private fun EmptySavedCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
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
                    modifier = Modifier.size(26.dp),
                )
            }
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BookmarkItemCard(
    bookmark: BookmarkRecord,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bookmark,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "${bookmark.examTitle} • Q${bookmark.questionNumber}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = bookmark.questionPreview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove bookmark",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AttemptHistoryCard(
    attempt: ExamAttemptRecord,
    onShare: () -> Unit,
) {
    val percent = if (attempt.totalQuestions > 0) {
        ((attempt.score.toDouble() / attempt.totalQuestions.toDouble()) * 100.0).roundToInt()
    } else 0
    val mins = attempt.durationSeconds / 60
    val secs = attempt.durationSeconds % 60
    val timeText = "${mins}m ${secs.toString().padStart(2, '0')}s"

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val examColors = LocalExamColors.current
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (percent >= 70) examColors.correctBg else MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                    color = if (percent >= 70) examColors.correct else MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = attempt.examTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${attempt.correctCount} correct  •  ${attempt.wrongCount} wrong  •  ${attempt.skippedCount} skipped",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "${attempt.score}/${attempt.totalQuestions}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.primary,
                )
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("history_share_card_${attempt.examId}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share motivational card",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedPdfCard(
    pdf: SavedStudyPdf,
    onOpen: () -> Unit,
    onExport: () -> Unit,
    onShare: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val dateLabel = remember(pdf.createdAtMillis) {
        SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault()).format(Date(pdf.createdAtMillis))
    }
    val sizeLabel = remember(pdf.fileSizeBytes) {
        if (pdf.fileSizeBytes < 1024L) "${pdf.fileSizeBytes} B"
        else {
            val kb = pdf.fileSizeBytes / 1024.0
            if (kb < 1024.0) "${kb.roundToInt()} KB" else String.format(Locale.US, "%.1f MB", kb / 1024.0)
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("saved_pdf_card_${pdf.examId}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${pdf.subjectName} • ${pdf.examTitle}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Score ${pdf.scorePercent}%  •  ${pdf.wrongCount} wrong  •  ${pdf.skippedCount} skipped",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "$dateLabel  •  $sizeLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onOpen,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("saved_pdf_open_${pdf.examId}"),
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Open")
                }
                OutlinedButton(
                    onClick = onExport,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("saved_pdf_save_${pdf.examId}"),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Save Copy")
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("saved_pdf_share_${pdf.examId}"),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share review PDF")
                }
                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier.testTag("saved_pdf_delete_${pdf.examId}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete review PDF",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
