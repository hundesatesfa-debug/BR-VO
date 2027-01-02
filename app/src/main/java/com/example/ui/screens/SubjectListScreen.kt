package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.PhysicsConstantsData
import com.example.data.StreamType
import com.example.ui.components.PeachWaveBackdrop
import com.example.ui.components.SubjectGradientCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectListScreen(
    stream: StreamType,
    physicsPartCount: Int,
    physicsQuestionCount: Int,
    biologyPartCount: Int,
    biologyQuestionCount: Int,
    chemistryPartCount: Int,
    chemistryQuestionCount: Int,
    geographyPartCount: Int,
    geographyQuestionCount: Int,
    economicsPartCount: Int,
    economicsQuestionCount: Int,
    historyPartCount: Int,
    historyQuestionCount: Int,
    onBack: () -> Unit,
    onOpenSubject: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    val subjects = if (stream == StreamType.NATURAL) {
        PhysicsConstantsData.naturalSubjects.map {
            when (it.id) {
                "physics" -> it.copy(
                    examCount = if (physicsPartCount > 0) physicsPartCount else it.examCount,
                    questionCount = if (physicsQuestionCount > 0) physicsQuestionCount else it.questionCount,
                )
                "biology" -> it.copy(
                    examCount = if (biologyPartCount > 0) biologyPartCount else it.examCount,
                    questionCount = if (biologyQuestionCount > 0) biologyQuestionCount else it.questionCount,
                )
                "chemistry" -> it.copy(
                    examCount = if (chemistryPartCount > 0) chemistryPartCount else it.examCount,
                    questionCount = if (chemistryQuestionCount > 0) chemistryQuestionCount else it.questionCount,
                )
                else -> it
            }
        }
    } else {
        PhysicsConstantsData.socialSubjects.map {
            when (it.id) {
                "geography" -> it.copy(
                    examCount = if (geographyPartCount > 0) geographyPartCount else it.examCount,
                    questionCount = if (geographyQuestionCount > 0) geographyQuestionCount else it.questionCount,
                )
                "economics" -> it.copy(
                    examCount = if (economicsPartCount > 0) economicsPartCount else it.examCount,
                    questionCount = if (economicsQuestionCount > 0) economicsQuestionCount else it.questionCount,
                )
                "history" -> it.copy(
                    examCount = if (historyPartCount > 0) historyPartCount else it.examCount,
                    questionCount = if (historyQuestionCount > 0) historyQuestionCount else it.questionCount,
                )
                else -> it
            }
        }
    }

    val liveCount = subjects.count { it.isAvailable }
    val rows = subjects.chunked(2)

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
                                text = stream.label,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = "$liveCount live subject${if (liveCount == 1) "" else "s"} • Part 1 free",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("subjects_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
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
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 620.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Box(
                                        modifier = Modifier.size(40.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.School,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = if (stream == StreamType.NATURAL) "Natural Science Subjects" else "Social Science Subjects",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = if (stream == StreamType.NATURAL) {
                                            "Physics, Biology, and Chemistry include timed digital exams and AI explanations."
                                        } else {
                                            "Geography includes 600 model questions with instant feedback and AI explanations."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    if (subjects.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.School,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(34.dp),
                                    )
                                    Text(
                                        text = "No subjects added yet",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Subjects under ${stream.label} will appear here as soon as exam sets are published.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    } else {
                        items(rows.size) { rowIndex ->
                            val pair = rows[rowIndex]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                pair.forEach { subject ->
                                    val enabled = subject.isAvailable
                                    SubjectGradientCard(
                                        title = subject.name,
                                        subtitle = if (enabled) "${subject.examCount} parts • ${subject.questionCount} Qs" else null,
                                        artworkKey = subject.id,
                                        badgeText = if (enabled) "LIVE • PART 1 FREE" else "COMING SOON",
                                        cardHeight = 148.dp,
                                        enabled = enabled,
                                        testTag = "subject_card_${subject.id}",
                                        onClick = {
                                            if (enabled) onOpenSubject(subject.id)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }

                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Additional ${stream.label} subjects will unlock here as new exam sets are added.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}
