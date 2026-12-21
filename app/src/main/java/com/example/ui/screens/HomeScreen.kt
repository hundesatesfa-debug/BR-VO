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
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.GradPhysicsEnd
import com.example.ui.theme.GradPhysicsStart
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OrangeMenuButton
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
    onOpenGeographyExams: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenMyAnalysis: () -> Unit = {},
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
    val totalGeoParts = uiState.geographyExamParts.size.coerceAtLeast(10)
    val totalParts = totalPhysicsParts + totalBioParts + totalGeoParts
    val totalQuestions = uiState.allExamParts.sumOf { it.questions.size }.let { if (it > 0) it else 2604 }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        // Organic curved peach wave anchored behind the status bar and hero
        PeachWaveBackdrop(
            modifier = Modifier.align(Alignment.TopCenter),
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = contentPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 18.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top bar with signature circular orange menu button + account pill
            item {
                HomeTopBar(
                    isUnlocked = uiState.isUnlocked,
                    isSignedIn = uiState.isSignedIn,
                    isAdmin = uiState.isAdmin,
                    isDarkTheme = isDarkTheme,
                    displayName = uiState.displayStudentName,
                    subtitle = uiState.localProfile?.let { "${it.gradeLabel} • ${it.stream.label}" } ?: uiState.userEmail,
                    onToggleTheme = onToggleTheme,
                    onOpenSignIn = onOpenSignIn,
                    onOpenEditProfile = onOpenEditProfile,
                    onOpenPhysicsExams = onOpenPhysicsExams,
                    onOpenBiologyExams = onOpenBiologyExams,
                    onOpenGeographyExams = onOpenGeographyExams,
                    onOpenAdmin = onOpenAdmin,
                    onOpenMyAnalysis = onOpenMyAnalysis,
                    availableUpdateVersion = availableUpdateVersion,
                    onCheckForUpdates = onCheckForUpdates,
                    onSignOut = onSignOut,
                )
            }

            // Asymmetric Hero: Bold stacked title on left, isometric education artwork on right
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.46f)
                            .padding(start = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_bravo_foreground),
                            contentDescription = "BR@VO logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .shadow(6.dp, RoundedCornerShape(14.dp))
                                .clip(RoundedCornerShape(14.dp)),
                        )
                        Text(
                            text = "BR@VO",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 36.sp,
                                lineHeight = 38.sp,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Grade 12 Digital\nESSLCE Prep",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Medium,
                                lineHeight = 16.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    SchoolHeroIllustration(
                        modifier = Modifier
                            .weight(0.54f)
                            .height(176.dp),
                    )
                }
            }

            // Stream selector (Natural Science & Social Science) — subjects come AFTER choosing a stream
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Choose Your Stream",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        SubjectGradientCard(
                            title = "Natural\nScience",
                            subtitle = "Physics & Biology",
                            artworkKey = "natural",
                            badgeText = "2 SUBJECTS LIVE",
                            cardHeight = 158.dp,
                            testTag = "stream_natural_card",
                            onClick = { onSelectStream(StreamType.NATURAL) },
                            modifier = Modifier.weight(1f),
                        )
                        SubjectGradientCard(
                            title = "Social\nScience",
                            subtitle = "Geography • $totalGeoParts Parts",
                            artworkKey = "social",
                            badgeText = "1 SUBJECT LIVE",
                            cardHeight = 158.dp,
                            testTag = "stream_social_card",
                            onClick = { onSelectStream(StreamType.SOCIAL) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Quick Start Free Physics Exam 1 card
            if (freeExam != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onStartFreeExam(freeExam) }
                            .testTag("quick_start_free_exam_card"),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(GradPhysicsStart, GradPhysicsEnd),
                                        ),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = freeExam.title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    FreeBadge()
                                }
                                Text(
                                    text = "${freeExam.questions.size} questions • ${freeExam.durationMinutes} min • No signup needed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Start Exam 1",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            // Progress stats row (only when registered/signed in) or compact unlock banner
            item {
                if (uiState.isUnlocked) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatChipCard(
                            label = "EXAMS DONE",
                            value = "$completedParts/$totalParts",
                            icon = Icons.Rounded.CheckCircle,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f),
                        )
                        StatChipCard(
                            label = "AVG SCORE",
                            value = if (attempts.isNotEmpty()) "$avgPercent%" else "—",
                            icon = Icons.AutoMirrored.Rounded.TrendingUp,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        StatChipCard(
                            label = "ATTEMPTS",
                            value = "${attempts.size}",
                            icon = Icons.Rounded.Bolt,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenSignIn),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Unlock all $totalParts exams ($totalQuestions Qs)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "Part 1 of each subject is free — register once for full offline access.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Register",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            // Released Analysis Banner (shown to signed-in students once admin publishes)
            val releasedMeta = uiState.releasedAnalyticsMeta
            if (uiState.isSignedIn && releasedMeta?.isReleased == true) {
                item {
                    val report = (uiState.studentReportState as? UiState.Success)?.data
                    val teaserText = if (report != null) {
                        "Rank #${report.overallRank} of ${report.totalRankedStudents} • ${report.overallAveragePercent}% Avg • Tap for study plan"
                    } else {
                        "\"${releasedMeta.releaseTitle}\" is live — view your rank & study advice"
                    }
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenMyAnalysis)
                            .testTag("home_my_analysis_card"),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.secondary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "My Released Analysis",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = teaserText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Open My Analysis",
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }
            }

            if (!availableUpdateVersion.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenUpdateDialog)
                            .testTag("home_update_available_card"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Update Available • v$availableUpdateVersion",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "A new version of BR@VO is available. Tap to update safely.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "View update",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTopBar(
    isUnlocked: Boolean,
    isSignedIn: Boolean,
    isAdmin: Boolean,
    isDarkTheme: Boolean,
    displayName: String?,
    subtitle: String?,
    onToggleTheme: () -> Unit,
    onOpenSignIn: () -> Unit,
    onOpenEditProfile: () -> Unit,
    onOpenPhysicsExams: () -> Unit,
    onOpenBiologyExams: () -> Unit,
    onOpenGeographyExams: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenMyAnalysis: () -> Unit,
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
        // Signature circular orange menu button (mirrors top-left of reference image)
        Box {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable(onClick = { menuExpanded = true })
                    .testTag("header_menu_button"),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .shadow(6.dp, CircleShape, ambientColor = OrangeMenuButton.copy(alpha = 0.45f))
                        .clip(CircleShape)
                        .background(OrangeMenuButton),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White),
                        )
                        Box(
                            modifier = Modifier
                                .width(12.dp)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White),
                        )
                    }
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
                    text = { Text("All Geography Exams (1–10)") },
                    onClick = {
                        menuExpanded = false
                        onOpenGeographyExams()
                    },
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            when {
                                !isUnlocked -> "Register Student Info"
                                isSignedIn -> "Edit Profile"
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

        // Right-side controls: quick Light/Dark toggle + account pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp,
            ) {
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("theme_toggle_button"),
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (isDarkTheme) "Switch to light mode" else "Switch to dark mode",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable { if (isUnlocked) onOpenEditProfile() else onOpenSignIn() }
                    .testTag("header_account_button"),
            ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (isUnlocked) {
                    val initial = displayName?.firstOrNull()?.uppercaseChar() ?: 'S'
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(OrangeMenuButton),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = initial.toString(),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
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
                        tint = OrangeMenuButton,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Register",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun StatChipCard(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
