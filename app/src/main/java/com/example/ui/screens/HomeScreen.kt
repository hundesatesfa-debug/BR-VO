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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ExamAttemptRecord
import com.example.data.ExamPart
import com.example.data.StreamType
import com.example.data.UiState
import com.example.ui.MainUiState
import com.example.ui.components.FreeBadge
import com.example.ui.components.PeachWaveBackdrop
import com.example.ui.components.SchoolHeroIllustration
import com.example.ui.components.SubjectGradientCard
import com.example.ui.theme.GradNaturalEnd
import com.example.ui.theme.GradNaturalStart
import com.example.ui.theme.MonoFontFamily
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    uiState: MainUiState,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSelectStream: (StreamType) -> Unit,
    onStartFreeExam: (ExamPart) -> Unit,
    onOpenSignIn: () -> Unit,
    onOpenEditProfile: () -> Unit,
    onSignOut: () -> Unit,
    onOpenPhysicsExams: () -> Unit,
    onOpenBiologyExams: () -> Unit,
    onOpenChemistryExams: () -> Unit,
    onOpenGeographyExams: () -> Unit,
    onOpenEconomicsExams: () -> Unit = {},
    onOpenHistoryExams: () -> Unit = {},
    onOpenAdmin: () -> Unit,
    onOpenMyAnalysis: () -> Unit = {},
    onOpenAgentMode: () -> Unit = {},
    availableUpdateVersion: String? = null,
    onCheckForUpdates: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {},
    contentPadding: PaddingValues,
) {
    val freeExam = uiState.examParts.firstOrNull { it.isFree }
    val attempts = (uiState.attemptsState as? UiState.Success<List<ExamAttemptRecord>>)?.data.orEmpty()
    val avgPercent = if (attempts.isNotEmpty()) {
        attempts.map { a ->
            if (a.totalQuestions > 0) (a.score.toDouble() / a.totalQuestions.toDouble()) * 100.0 else 0.0
        }.average().roundToInt()
    } else 0
    val completedParts = uiState.progressMap.size
    val totalPhysicsParts = uiState.examParts.size.coerceAtLeast(15)
    val totalBioParts = uiState.biologyExamParts.size.coerceAtLeast(14)
    val totalChemParts = uiState.chemistryExamParts.size.coerceAtLeast(1)
    val totalGeoParts = uiState.geographyExamParts.size.coerceAtLeast(10)
    val totalEconParts = uiState.economicsExamParts.size.coerceAtLeast(8)
    val totalHistParts = uiState.historyExamParts.size.coerceAtLeast(1)
    val totalParts = totalPhysicsParts + totalBioParts + totalChemParts + totalGeoParts + totalEconParts + totalHistParts
    val totalQuestions = uiState.allExamParts.sumOf { it.questions.size }.let { if (it > 0) it else 3227 }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        PeachWaveBackdrop(modifier = Modifier.align(Alignment.TopCenter))

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 20.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                HomeTopBar(
                    isUnlocked = uiState.isUnlocked,
                    isSignedIn = uiState.isSignedIn,
                    isAdmin = uiState.isAdmin,
                    isAgent = uiState.isAgent,
                    isDarkTheme = isDarkTheme,
                    displayName = uiState.displayStudentName,
                    subtitle = uiState.localProfile?.let { "${it.gradeLabel} • ${it.stream.label}" } ?: uiState.userEmail,
                    onToggleTheme = onToggleTheme,
                    onOpenSignIn = onOpenSignIn,
                    onOpenEditProfile = onOpenEditProfile,
                    onOpenPhysicsExams = onOpenPhysicsExams,
                    onOpenBiologyExams = onOpenBiologyExams,
                    onOpenChemistryExams = onOpenChemistryExams,
                    onOpenGeographyExams = onOpenGeographyExams,
                    onOpenEconomicsExams = onOpenEconomicsExams,
                    onOpenHistoryExams = onOpenHistoryExams,
                    onOpenAdmin = onOpenAdmin,
                    onOpenMyAnalysis = onOpenMyAnalysis,
                    onOpenAgentMode = onOpenAgentMode,
                    availableUpdateVersion = availableUpdateVersion,
                    onCheckForUpdates = onCheckForUpdates,
                    onSignOut = onSignOut,
                )
            }

            // Compact, trustworthy brand hero
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(0.62f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shadowElevation = 1.dp,
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_bravo_foreground),
                                    contentDescription = "BR@VO logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(38.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = "BR@VO",
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.3).sp,
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = "Grade 12 ESSLCE Prep",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        val greeting = if (uiState.isUnlocked && !uiState.displayStudentName.isNullOrBlank()) {
                            "Welcome back, ${uiState.displayStudentName!!.substringBefore(" ")}. Ready for your next exam?"
                        } else {
                            "Timed mock exams, instant feedback, and AI-explained review across $totalQuestions questions."
                        }
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    SchoolHeroIllustration(
                        modifier = Modifier
                            .weight(0.38f)
                            .height(112.dp),
                    )
                }
            }

            // Update available banner (high visibility but calm)
            if (!availableUpdateVersion.isNullOrBlank()) {
                item {
                    BannerActionCard(
                        icon = Icons.Rounded.SystemUpdate,
                        title = "Update available • v$availableUpdateVersion",
                        subtitle = "A new version of BR@VO is available. Tap to update safely.",
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        accentColor = MaterialTheme.colorScheme.primary,
                        onAccentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        testTag = "home_update_available_card",
                        onClick = onOpenUpdateDialog,
                    )
                }
            }

            // Primary action: Quick Start Free Exam
            if (freeExam != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onStartFreeExam(freeExam) }
                            .testTag("quick_start_free_exam_card"),
                        shadowElevation = 2.dp,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(GradNaturalStart, GradNaturalEnd),
                                    ),
                                )
                                .padding(18.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White.copy(alpha = 0.18f),
                                ) {
                                    Box(
                                        modifier = Modifier.size(48.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "QUICK START",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.8.sp,
                                            ),
                                            color = Color.White.copy(alpha = 0.85f),
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = Color.White.copy(alpha = 0.22f),
                                        ) {
                                            Text(
                                                text = "FREE",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp,
                                                ),
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = freeExam.title,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${freeExam.questions.size} questions • ${freeExam.durationMinutes} min • No signup needed",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.88f),
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.18f),
                                ) {
                                    Box(
                                        modifier = Modifier.size(36.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = "Start Exam 1",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Progress stats (fintech summary strip) or crisp unlock prompt
            item {
                if (uiState.isUnlocked) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CompactStatColumn(
                                label = "Exams Done",
                                value = "$completedParts/$totalParts",
                                icon = Icons.Rounded.CheckCircle,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.weight(1f),
                            )
                            StatVerticalDivider()
                            CompactStatColumn(
                                label = "Avg Score",
                                value = if (attempts.isNotEmpty()) "$avgPercent%" else "—",
                                icon = Icons.AutoMirrored.Rounded.TrendingUp,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f),
                            )
                            StatVerticalDivider()
                            CompactStatColumn(
                                label = "Attempts",
                                value = "${attempts.size}",
                                icon = Icons.Rounded.Bolt,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                } else {
                    BannerActionCard(
                        icon = Icons.Rounded.AccountCircle,
                        title = "Unlock all $totalParts exams ($totalQuestions Qs)",
                        subtitle = "Part 1 of each subject is free. Register once for full offline access.",
                        containerColor = MaterialTheme.colorScheme.surface,
                        accentColor = MaterialTheme.colorScheme.primary,
                        onAccentColor = MaterialTheme.colorScheme.onSurface,
                        onClick = onOpenSignIn,
                    )
                }
            }

            // Academic Streams Section
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Choose Your Stream",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "$totalParts exams total",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SubjectGradientCard(
                            title = "Natural Science",
                            subtitle = "Physics, Biology & Chemistry",
                            artworkKey = "natural",
                            badgeText = "${totalPhysicsParts + totalBioParts + totalChemParts} EXAMS LIVE",
                            cardHeight = 152.dp,
                            testTag = "stream_natural_card",
                            onClick = { onSelectStream(StreamType.NATURAL) },
                            modifier = Modifier.weight(1f),
                        )
                        SubjectGradientCard(
                            title = "Social Science",
                            subtitle = "Geography, Economics & History",
                            artworkKey = "social",
                            badgeText = "${totalGeoParts + totalEconParts + totalHistParts} EXAMS LIVE",
                            cardHeight = 152.dp,
                            testTag = "stream_social_card",
                            onClick = { onSelectStream(StreamType.SOCIAL) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Released Analysis Banner (shown to signed-in students once admin publishes)
            val releasedMeta = uiState.releasedAnalyticsMeta
            if (uiState.isSignedIn && releasedMeta?.isReleased == true) {
                item {
                    val report = (uiState.studentReportState as? UiState.Success)?.data
                    val teaserText = if (report != null) {
                        "Rank #${report.overallRank} of ${report.totalRankedStudents} • ${report.overallAveragePercent}% avg • Tap for study plan"
                    } else {
                        "\"${releasedMeta.releaseTitle}\" is live — view your rank & study advice."
                    }
                    BannerActionCard(
                        icon = Icons.Rounded.EmojiEvents,
                        title = "My Released Analysis",
                        subtitle = teaserText,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                        accentColor = MaterialTheme.colorScheme.secondary,
                        onAccentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        testTag = "home_my_analysis_card",
                        onClick = onOpenMyAnalysis,
                    )
                }
            }

            // Quiet trust footer summarizing quick exam specs
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FreeBadge()
                            Text(
                                text = "Part 1 of every subject requires no signup",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
private fun BannerActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    containerColor: Color,
    accentColor: Color,
    onAccentColor: Color,
    testTag: String? = null,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.22f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .let { if (testTag != null) it.testTag(testTag) else it },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(21.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = onAccentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = onAccentColor.copy(alpha = 0.78f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = title,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun CompactStatColumn(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StatVerticalDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(38.dp)
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
}

@Composable
private fun HomeTopBar(
    isUnlocked: Boolean,
    isSignedIn: Boolean,
    isAdmin: Boolean,
    isAgent: Boolean,
    isDarkTheme: Boolean,
    displayName: String?,
    subtitle: String?,
    onToggleTheme: () -> Unit,
    onOpenSignIn: () -> Unit,
    onOpenEditProfile: () -> Unit,
    onOpenPhysicsExams: () -> Unit,
    onOpenBiologyExams: () -> Unit,
    onOpenChemistryExams: () -> Unit,
    onOpenGeographyExams: () -> Unit,
    onOpenEconomicsExams: () -> Unit,
    onOpenHistoryExams: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenMyAnalysis: () -> Unit,
    onOpenAgentMode: () -> Unit,
    availableUpdateVersion: String?,
    onCheckForUpdates: () -> Unit,
    onSignOut: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("header_menu_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = "Open menu",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
            ) {
                if (isUnlocked) {
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(displayName ?: "Student", style = MaterialTheme.typography.titleSmall)
                                if (!subtitle.isNullOrBlank()) {
                                    Text(
                                        subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        },
                        onClick = { menuExpanded = false },
                        enabled = false,
                    )
                    HorizontalDivider()
                }
                DropdownMenuItem(
                    text = { Text("All Physics Exams (1–15)") },
                    onClick = {
                        menuExpanded = false
                        onOpenPhysicsExams()
                    },
                )
                DropdownMenuItem(
                    text = { Text("All Biology Exams (1–14)") },
                    onClick = {
                        menuExpanded = false
                        onOpenBiologyExams()
                    },
                )
                DropdownMenuItem(
                    text = { Text("All Chemistry Exams (2016 Model)") },
                    onClick = {
                        menuExpanded = false
                        onOpenChemistryExams()
                    },
                )
                DropdownMenuItem(
                    text = { Text("All Geography Exams (1–10)") },
                    onClick = {
                        menuExpanded = false
                        onOpenGeographyExams()
                    },
                )
                DropdownMenuItem(
                    text = { Text("All Economics Exams (Units 1–8)") },
                    onClick = {
                        menuExpanded = false
                        onOpenEconomicsExams()
                    },
                )
                DropdownMenuItem(
                    text = { Text("History Exam (2019 Model)") },
                    onClick = {
                        menuExpanded = false
                        onOpenHistoryExams()
                    },
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = {
                        Text(
                            when {
                                !isUnlocked -> "Register Student Info"
                                isSignedIn -> "Profile & Settings"
                                else -> "Profile & Cloud Backup"
                            },
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.AccountCircle, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        if (isUnlocked) onOpenEditProfile() else onOpenSignIn()
                    },
                )
                DropdownMenuItem(
                    text = { Text(if (isDarkTheme) "Switch to Light Mode" else "Switch to Dark Mode") },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = null,
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onToggleTheme()
                    },
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            if (!availableUpdateVersion.isNullOrBlank()) {
                                "Update Available (v$availableUpdateVersion)"
                            } else {
                                "Check for Updates"
                            },
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.SystemUpdate, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onCheckForUpdates()
                    },
                    modifier = Modifier.testTag("menu_check_updates"),
                )
                if (isSignedIn) {
                    DropdownMenuItem(
                        text = { Text("My Analysis & Rank") },
                        leadingIcon = { Icon(Icons.Rounded.EmojiEvents, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenMyAnalysis()
                        },
                        modifier = Modifier.testTag("menu_my_analysis"),
                    )
                }
                if (isAgent) {
                    DropdownMenuItem(
                        text = { Text("Switch to Agent Mode") },
                        leadingIcon = { Icon(Icons.Rounded.SupportAgent, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenAgentMode()
                        },
                        modifier = Modifier.testTag("menu_agent_mode"),
                    )
                }
                if (isAdmin) {
                    DropdownMenuItem(
                        text = { Text("Admin Dashboard") },
                        leadingIcon = { Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpenAdmin()
                        },
                        modifier = Modifier.testTag("menu_admin_dashboard"),
                    )
                }
                if (isUnlocked) {
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Sign Out") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onSignOut()
                        },
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isAgent) {
                Surface(
                    onClick = onOpenAgentMode,
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("home_switch_to_agent_mode"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SupportAgent,
                            contentDescription = "Switch to Agent Mode",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Agent",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("theme_toggle_button"),
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (isDarkTheme) "Switch to light mode" else "Switch to dark mode",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { if (isUnlocked) onOpenEditProfile() else onOpenSignIn() }
                    .testTag("header_account_button"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isUnlocked) {
                        val initial = displayName?.firstOrNull()?.uppercaseChar() ?: 'S'
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = initial.toString(),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                        Text(
                            text = displayName?.substringBefore(" ") ?: "Account",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = "Register",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Register",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}
