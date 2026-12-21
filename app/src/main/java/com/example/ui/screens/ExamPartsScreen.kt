package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ExamPart
import com.example.data.ExamProgressRecord
import com.example.ui.components.BestScoreBadge
import com.example.ui.components.FreeBadge
import com.example.ui.components.LockedBadge
import com.example.ui.components.PeachWaveBackdrop
import com.example.ui.theme.GradBiologyEnd
import com.example.ui.theme.GradBiologyStart
import com.example.ui.theme.GradGeographyEnd
import com.example.ui.theme.GradGeographyStart
import com.example.ui.theme.GradPhysicsEnd
import com.example.ui.theme.GradPhysicsStart
import com.example.ui.theme.MonoFontFamily

private enum class ExamFilter(val label: String) {
    ALL("All"),
    FREE("Free"),
    FULL_EXAMS("Full Exams"),
    COMPLETED("Completed"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamPartsScreen(
    subjectId: String,
    subjectTitle: String,
    examParts: List<ExamPart>,
    isLoading: Boolean,
    loadError: String?,
    isSignedIn: Boolean,
    progressMap: Map<String, ExamProgressRecord>,
    onBack: () -> Unit,
    onSelectExam: (ExamPart) -> Unit,
    onOpenConstants: () -> Unit,
    onOpenSignIn: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val isPhysics = subjectId == "physics"
    val accentStart = when (subjectId) {
        "geography" -> GradGeographyStart
        "biology" -> GradBiologyStart
        else -> GradPhysicsStart
    }
    val accentEnd = when (subjectId) {
        "geography" -> GradGeographyEnd
        "biology" -> GradBiologyEnd
        else -> GradPhysicsEnd
    }

    var selectedFilter by remember(subjectId) { mutableStateOf(ExamFilter.ALL) }
    val filteredParts = remember(examParts, selectedFilter, progressMap) {
        when (selectedFilter) {
            ExamFilter.ALL -> examParts
            ExamFilter.FREE -> examParts.filter { it.isFree }
            ExamFilter.FULL_EXAMS -> examParts.filter { !it.isWorksheet }
            ExamFilter.COMPLETED -> examParts.filter { progressMap.containsKey(it.id) }
        }
    }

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
                            Text(subjectTitle, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                            Text(
                                text = "${examParts.size} parts • ${examParts.sumOf { it.questions.size }} digital questions",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("exam_parts_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        if (isPhysics) {
                            IconButton(
                                onClick = onOpenConstants,
                                modifier = Modifier.testTag("exam_parts_constants_button"),
                            ) {
                                Icon(Icons.Rounded.Functions, contentDescription = "Constants reference")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                    ),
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
                isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                loadError != null -> {
                    Text(
                        text = loadError,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(24.dp).align(Alignment.Center),
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 600.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (!isSignedIn) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onOpenSignIn)
                                        .testTag("unlock_all_banner"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Part 1 is free without registering",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            )
                                            Text(
                                                text = if (isPhysics) {
                                                    "Tap to register your student info (or sign in with Google) to unlock Exams 2–14 & Worksheet."
                                                } else {
                                                    "Tap to register your student info (or sign in with Google) to unlock Exams 2–${examParts.size}."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ExamFilter.entries) { filter ->
                                    FilterChip(
                                        selected = selectedFilter == filter,
                                        onClick = { selectedFilter = filter },
                                        label = { Text(filter.label, style = MaterialTheme.typography.labelLarge) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    )
                                }
                            }
                        }

                        if (filteredParts.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Assignment,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(32.dp),
                                        )
                                        Text(
                                            text = "No exams match this filter yet",
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Text(
                                            text = "Complete an exam while signed in to track it here.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        } else {
                            items(filteredParts, key = { it.id }) { part ->
                                val isUnlocked = part.isFree || isSignedIn
                                val progress = progressMap[part.id]
                                ExamPartCard(
                                    part = part,
                                    isUnlocked = isUnlocked,
                                    progress = progress,
                                    accentStart = accentStart,
                                    accentEnd = accentEnd,
                                    onClick = { onSelectExam(part) },
                                )
                            }
                        }

                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}
}

@Composable
private fun ExamPartCard(
    part: ExamPart,
    isUnlocked: Boolean,
    progress: ExamProgressRecord?,
    accentStart: Color,
    accentEnd: Color,
    onClick: () -> Unit,
) {
    val numberBrush = when {
        part.isFree -> androidx.compose.ui.graphics.Brush.linearGradient(listOf(accentStart, accentEnd))
        isUnlocked -> androidx.compose.ui.graphics.Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary))
        else -> androidx.compose.ui.graphics.Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant))
    }
    val badgeFg = when {
        part.isFree -> Color.White
        isUnlocked -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("exam_part_card_${part.partNumber}"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (part.isFree) 1.5.dp else 1.dp,
            color = if (part.isFree) accentStart.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        shadowElevation = if (isUnlocked) 3.dp else 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(numberBrush),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (part.isWorksheet) "WS" else part.partNumber.toString().padStart(2, '0'),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                        color = badgeFg,
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = part.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = part.topicSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Icon(
                    imageVector = when {
                        !isUnlocked -> Icons.Rounded.Lock
                        part.isFree -> Icons.Rounded.PlayCircle
                        else -> Icons.Rounded.LockOpen
                    },
                    contentDescription = if (isUnlocked) "Start ${part.title}" else "Sign in to unlock ${part.title}",
                    tint = when {
                        !isUnlocked -> MaterialTheme.colorScheme.tertiary
                        part.isFree -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(26.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${part.questions.size} Qs",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(
                            Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "${part.durationMinutes} min",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = if (part.pageRange.startsWith("Page", ignoreCase = true)) {
                            part.pageRange
                        } else {
                            "p.${part.pageRange}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (progress != null) {
                        BestScoreBadge(percent = progress.bestPercent.toInt())
                    }
                    if (part.isFree) {
                        FreeBadge()
                    } else if (!isUnlocked) {
                        LockedBadge()
                    }
                }
            }
        }
    }
}
