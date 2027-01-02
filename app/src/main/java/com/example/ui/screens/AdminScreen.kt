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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.FALLBACK_MODEL_NAME
import com.example.ai.PRIMARY_MODEL_NAME
import com.example.data.AdminDashboardSnapshot
import com.example.data.AnalyticsReleaseRecord
import com.example.data.StreamType
import com.example.data.StudentProfileRecord
import com.example.data.UiState
import com.example.ui.components.PeachWaveBackdrop
import com.example.ui.theme.LocalExamColors
import com.example.ui.theme.MonoFontFamily
import kotlin.math.roundToInt

private enum class AdminTab(val label: String) {
    OVERVIEW("Overview"),
    RANKINGS("Rankings"),
    STUDENTS("Students"),
}

private enum class StudentRoleFilter(val label: String) {
    ALL("All"),
    AGENTS("Agents"),
    STUDENTS("Students"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    adminState: UiState<AdminDashboardSnapshot>,
    totalQuestionsCount: Int,
    adminEmail: String?,
    isReleasing: Boolean = false,
    updatingAgentUserId: String? = null,
    onReleaseAnalysis: (String) -> Unit = {},
    onUnreleaseAnalysis: () -> Unit = {},
    onSetStudentAgentRole: (student: StudentProfileRecord, promote: Boolean) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    onRefresh: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableStateOf(AdminTab.OVERVIEW) }
    var subjectFilter by remember { mutableStateOf("all") }
    var roleFilter by remember { mutableStateOf(StudentRoleFilter.ALL) }
    var studentSearchQuery by remember { mutableStateOf("") }
    var pendingRoleChange by remember { mutableStateOf<Pair<StudentProfileRecord, Boolean>?>(null) }
    var expandedUserId by remember { mutableStateOf<String?>(null) }
    var showReleaseDialog by remember { mutableStateOf(false) }
    var releaseTitleInput by remember { mutableStateOf("Week 1 Performance Release") }

    LaunchedEffect(Unit) {
        onRefresh()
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
                            Text(
                                text = "Admin Dashboard",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = adminEmail ?: "Verified admin",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = onRefresh, modifier = Modifier.testTag("admin_refresh_button")) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh analytics")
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
                when (adminState) {
                    is UiState.Loading -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "Loading student analytics & rankings...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    is UiState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .padding(24.dp)
                                .widthIn(max = 460.dp)
                                .align(Alignment.Center),
                        ) {
                            Column(
                                modifier = Modifier.padding(26.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .background(MaterialTheme.colorScheme.errorContainer, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                                Text(
                                    text = "Admin Access Required",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = adminState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedButton(
                                    onClick = onRefresh,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("admin_retry_button"),
                                ) {
                                    Text("Retry")
                                }
                            }
                        }
                    }

                    is UiState.Success -> {
                        val snapshot = adminState.data
                        val students = snapshot.students
                        val cohort = snapshot.cohortAnalytics
                        val totalStudents = students.size
                        val agentsCount = students.count { it.isAgent }
                        val gradeCounts = listOf(9, 10, 11, 12).associateWith { g ->
                            students.count { it.grade.toInt() == g }
                        }
                        val naturalCount = students.count { it.stream == StreamType.NATURAL.id }
                        val socialCount = students.count { it.stream == StreamType.SOCIAL.id }
                        val cacheCount = snapshot.cachedExplanationsCount
                        val safeTotalQs = totalQuestionsCount.coerceAtLeast(1)
                        val cachePercent = ((cacheCount.toDouble() / safeTotalQs.toDouble()) * 100.0)
                            .roundToInt().coerceIn(0, 100)

                        val filteredRanked = if (subjectFilter == "all") {
                            cohort.rankedStudents
                        } else {
                            cohort.rankedStudents
                                .filter { st -> st.subjectSummaries.any { it.subjectId == subjectFilter } }
                                .sortedBy { st ->
                                    st.subjectSummaries.first { it.subjectId == subjectFilter }.subjectRank
                                }
                        }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 640.dp),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            item {
                                ReleaseControlCard(
                                    currentRelease = snapshot.currentRelease,
                                    rankedCount = cohort.rankedStudents.size,
                                    isReleasing = isReleasing,
                                    onOpenReleaseDialog = {
                                        releaseTitleInput = snapshot.currentRelease?.releaseTitle
                                            ?.takeIf { it.isNotBlank() }
                                            ?: "Week 1 Performance Release"
                                        showReleaseDialog = true
                                    },
                                    onUnrelease = onUnreleaseAnalysis,
                                )
                            }

                            item {
                                AdminTabBar(
                                    selectedTab = selectedTab,
                                    rankedCount = cohort.rankedStudents.size,
                                    studentCount = totalStudents,
                                    onSelectTab = { selectedTab = it },
                                )
                            }

                            when (selectedTab) {
                                AdminTab.OVERVIEW -> {
                                    item {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            AdminSummaryCard(
                                                icon = Icons.Rounded.Groups,
                                                label = "REGISTERED",
                                                value = "$totalStudents",
                                                sublabel = "${cohort.rankedStudents.size} with attempts • $agentsCount agents",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.weight(1f),
                                            )
                                            AdminSummaryCard(
                                                icon = Icons.Rounded.Storage,
                                                label = "SHARED CACHE",
                                                value = "$cacheCount",
                                                sublabel = "$cachePercent% of $safeTotalQs Qs",
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }

                                    item {
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    selectedTab = AdminTab.STUDENTS
                                                    roleFilter = StudentRoleFilter.AGENTS
                                                }
                                                .testTag("admin_manage_agents_card"),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(16.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.SupportAgent,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "BR@VO Agents ($agentsCount)",
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                    )
                                                    Text(
                                                        text = "Promote any registered student to Agent for automatic Agent Mode access.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                TextButton(
                                                    onClick = {
                                                        selectedTab = AdminTab.STUDENTS
                                                        roleFilter = StudentRoleFilter.ALL
                                                    },
                                                    modifier = Modifier.heightIn(min = 48.dp),
                                                ) {
                                                    Text("Manage")
                                                }
                                            }
                                        }
                                    }

                                    item {
                                        GradeBreakdownCard(
                                            gradeCounts = gradeCounts,
                                            totalStudents = totalStudents,
                                            naturalCount = naturalCount,
                                            socialCount = socialCount,
                                        )
                                    }

                                    item {
                                        AiPlanCacheCard(
                                            snapshot = snapshot,
                                            cacheCount = cacheCount,
                                            safeTotalQs = safeTotalQs,
                                            cachePercent = cachePercent,
                                        )
                                    }
                                }

                                AdminTab.RANKINGS -> {
                                    item { CohortKpiStrip(cohort) }
                                    item {
                                        SubjectFilterRow(
                                            selectedSubject = subjectFilter,
                                            onSelectSubject = { subjectFilter = it },
                                        )
                                    }
                                    if (filteredRanked.isEmpty()) {
                                        item { AdminEmptyRankingsCard() }
                                    } else {
                                        items(
                                            items = filteredRanked,
                                            key = { "rank_${subjectFilter}_${it.userId}" },
                                        ) { student ->
                                            StudentRankingCard(
                                                student = student,
                                                subjectFilter = subjectFilter,
                                                expanded = expandedUserId == student.userId,
                                                onToggleExpand = {
                                                    expandedUserId = if (expandedUserId == student.userId) {
                                                        null
                                                    } else {
                                                        student.userId
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }

                                AdminTab.STUDENTS -> {
                                    val query = studentSearchQuery.trim().lowercase()
                                    val filteredStudents = students.filter { st ->
                                        val matchesRole = when (roleFilter) {
                                            StudentRoleFilter.ALL -> true
                                            StudentRoleFilter.AGENTS -> st.isAgent
                                            StudentRoleFilter.STUDENTS -> !st.isAgent
                                        }
                                        val matchesQuery = query.isEmpty() ||
                                            st.fullName.lowercase().contains(query) ||
                                            st.phoneNumber.lowercase().contains(query) ||
                                            st.agentCode.lowercase().contains(query)
                                        matchesRole && matchesQuery
                                    }

                                    item {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text(
                                                text = "Registered Students ($totalStudents) • Agents ($agentsCount)",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onBackground,
                                            )
                                            OutlinedTextField(
                                                value = studentSearchQuery,
                                                onValueChange = { studentSearchQuery = it.take(60) },
                                                placeholder = { Text("Search name, phone, or agent code") },
                                                leadingIcon = {
                                                    Icon(Icons.Rounded.Search, contentDescription = null)
                                                },
                                                trailingIcon = if (studentSearchQuery.isNotEmpty()) {
                                                    {
                                                        IconButton(onClick = { studentSearchQuery = "" }) {
                                                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                                        }
                                                    }
                                                } else null,
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("admin_student_search_input"),
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                StudentRoleFilter.entries.forEach { filter ->
                                                    val count = when (filter) {
                                                        StudentRoleFilter.ALL -> totalStudents
                                                        StudentRoleFilter.AGENTS -> agentsCount
                                                        StudentRoleFilter.STUDENTS -> totalStudents - agentsCount
                                                    }
                                                    FilterChip(
                                                        selected = roleFilter == filter,
                                                        onClick = { roleFilter = filter },
                                                        label = { Text("${filter.label} ($count)") },
                                                        modifier = Modifier
                                                            .heightIn(min = 48.dp)
                                                            .testTag("admin_filter_${filter.name.lowercase()}"),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (filteredStudents.isEmpty()) {
                                        item {
                                            Surface(
                                                shape = RoundedCornerShape(18.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Text(
                                                    text = if (students.isEmpty()) {
                                                        "No cloud-synced student profiles registered yet. Students who sign in with Google and save their profile appear here automatically."
                                                    } else {
                                                        "No matching students found for this filter."
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(18.dp),
                                                )
                                            }
                                        }
                                    } else {
                                        items(filteredStudents, key = { it.id.ifBlank { it.userId } }) { student ->
                                            val rowId = student.userId.ifBlank { student.id }
                                            StudentDirectoryRow(
                                                student = student,
                                                isUpdating = updatingAgentUserId == rowId,
                                                isAnyUpdating = updatingAgentUserId != null,
                                                onPromoteClick = { pendingRoleChange = student to true },
                                                onDemoteClick = { pendingRoleChange = student to false },
                                            )
                                        }
                                    }
                                }
                            }

                            item { Spacer(Modifier.height(16.dp)) }
                        }

                        if (showReleaseDialog) {
                            AlertDialog(
                                onDismissRequest = { showReleaseDialog = false },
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
                                            imageVector = Icons.Rounded.Publish,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                },
                                title = { Text("Release Analysis to Students") },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            text = "Each of the ${cohort.rankedStudents.size} ranked students will receive only their own overall & subject rank, attempt improvement, and study advice. Other students' scores stay private.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        OutlinedTextField(
                                            value = releaseTitleInput,
                                            onValueChange = { releaseTitleInput = it.take(120) },
                                            label = { Text("Release Title") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("admin_release_title_input"),
                                        )
                                    }
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            showReleaseDialog = false
                                            onReleaseAnalysis(releaseTitleInput)
                                        },
                                        enabled = cohort.rankedStudents.isNotEmpty() && !isReleasing,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("admin_confirm_release_button"),
                                    ) {
                                        Text("Release Now")
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showReleaseDialog = false }) {
                                        Text("Cancel")
                                    }
                                },
                            )
                        }

                        pendingRoleChange?.let { (student, promote) ->
                            val studentName = student.fullName.ifBlank { "this student" }
                            AlertDialog(
                                onDismissRequest = { pendingRoleChange = null },
                                shape = RoundedCornerShape(24.dp),
                                containerColor = MaterialTheme.colorScheme.surface,
                                icon = {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .background(
                                                if (promote) MaterialTheme.colorScheme.primaryContainer
                                                else MaterialTheme.colorScheme.errorContainer,
                                                CircleShape,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (promote) Icons.Rounded.SupportAgent else Icons.Rounded.PersonRemove,
                                            contentDescription = null,
                                            tint = if (promote) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                },
                                title = {
                                    Text(if (promote) "Promote to Agent?" else "Remove Agent Role?")
                                },
                                text = {
                                    Text(
                                        if (promote) {
                                            "$studentName will automatically unlock the Agent Hub with a unique Agent Code and can switch between Agent Mode and User Mode with one tap."
                                        } else {
                                            "$studentName will lose Agent Hub access and be returned to normal User Mode immediately."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            pendingRoleChange = null
                                            onSetStudentAgentRole(student, promote)
                                        },
                                        colors = if (promote) ButtonDefaults.buttonColors() else ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError,
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("admin_confirm_agent_role_button"),
                                    ) {
                                        Text(if (promote) "Make Agent" else "Remove Agent")
                                    }
                                },
                                dismissButton = {
                                    TextButton(
                                        onClick = { pendingRoleChange = null },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("Cancel")
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleaseControlCard(
    currentRelease: AnalyticsReleaseRecord?,
    rankedCount: Int,
    isReleasing: Boolean,
    onOpenReleaseDialog: () -> Unit,
    onUnrelease: () -> Unit,
) {
    val examColors = LocalExamColors.current
    val isLive = currentRelease?.isReleased == true
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isLive) examColors.correctBorder else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = if (isLive) examColors.correct else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = "Student Analysis Release",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isLive) examColors.correctBg else MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = if (isLive) "RELEASED" else "DRAFT",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isLive) examColors.correct else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Text(
                text = if (isLive) {
                    "Live: \"${currentRelease?.releaseTitle}\" • Published to ${currentRelease?.totalRankedStudents ?: 0} ranked students."
                } else {
                    "Not released yet. Review student rankings & improvement first, then publish on the day you choose."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onOpenReleaseDialog,
                    enabled = rankedCount > 0 && !isReleasing,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_release_analysis_button"),
                ) {
                    if (isReleasing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Publish,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(if (isLive) "Update Release" else "Release Analysis")
                    }
                }
                if (isLive) {
                    OutlinedButton(
                        onClick = onUnrelease,
                        enabled = !isReleasing,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.testTag("admin_hide_release_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(6.dp))
                        Text("Hide")
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminTabBar(
    selectedTab: AdminTab,
    rankedCount: Int,
    studentCount: Int,
    onSelectTab: (AdminTab) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AdminTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val countBadge = when (tab) {
                    AdminTab.RANKINGS -> " ($rankedCount)"
                    AdminTab.STUDENTS -> " ($studentCount)"
                    AdminTab.OVERVIEW -> ""
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shadowElevation = if (selected) 2.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { onSelectTab(tab) }
                        .testTag("admin_tab_${tab.name.lowercase()}"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "${tab.label}$countBadge",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GradeBreakdownCard(
    gradeCounts: Map<Int, Int>,
    totalStudents: Int,
    naturalCount: Int,
    socialCount: Int,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.School,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Students by Grade",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
            listOf(9, 10, 11, 12).forEach { grade ->
                val count = gradeCounts[grade] ?: 0
                val pct = pctOf(count, totalStudents)
                val fraction = if (totalStudents > 0) count.toFloat() / totalStudents.toFloat() else 0f
                BreakdownBarRow(
                    label = "Grade $grade",
                    count = count,
                    percent = pct,
                    fraction = fraction,
                )
            }
            Text(
                text = "Stream Split:  Natural Science $naturalCount (${pctOf(naturalCount, totalStudents)}%)  •  Social Science $socialCount (${pctOf(socialCount, totalStudents)}%)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AiPlanCacheCard(
    snapshot: AdminDashboardSnapshot,
    cacheCount: Int,
    safeTotalQs: Int,
    cachePercent: Int,
) {
    val examColors = LocalExamColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = "AI Plan & Shared Cache",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
            InfoLine("Primary Model", "$PRIMARY_MODEL_NAME (Fast)")
            InfoLine("Backup Model", "$FALLBACK_MODEL_NAME (Reasoning)")
            InfoLine("Billing Plan", "Firebase Blaze • $0 base fee / pay-as-you-go")
            InfoLine("Token Rates", "$0.30 / 1M input • $2.50 / 1M output")
            InfoLine("Cache Coverage", "$cacheCount / $safeTotalQs questions ($cachePercent%)")
            LinearProgressIndicator(
                progress = { cachePercent / 100f },
                color = examColors.correct,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp)),
            )
            Text(
                text = "Cached by Subject: Physics ${snapshot.cachedBySubject["physics"] ?: 0}  •  Biology ${snapshot.cachedBySubject["biology"] ?: 0}  •  Chemistry ${snapshot.cachedBySubject["chemistry"] ?: 0}  •  Geography ${snapshot.cachedBySubject["geography"] ?: 0}  •  Economics ${snapshot.cachedBySubject["economics"] ?: 0}  •  History ${snapshot.cachedBySubject["history"] ?: 0}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun pctOf(part: Int, total: Int): Int =
    if (total > 0) ((part.toDouble() / total.toDouble()) * 100.0).roundToInt() else 0

@Composable
private fun AdminSummaryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    sublabel: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(tint.copy(alpha = 0.12f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = tint,
                )
                Text(
                    text = sublabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun BreakdownBarRow(
    label: String,
    count: Int,
    percent: Int,
    fraction: Float,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "$count students ($percent%)",
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.primary,
            )
        }
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp)),
        )
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun StudentDirectoryRow(
    student: StudentProfileRecord,
    isUpdating: Boolean,
    isAnyUpdating: Boolean,
    onPromoteClick: () -> Unit,
    onDemoteClick: () -> Unit,
) {
    val initial = student.fullName.firstOrNull()?.uppercaseChar() ?: 'S'
    val streamLabel = if (student.stream == StreamType.SOCIAL.id) "Social" else "Natural"
    val rowId = student.userId.ifBlank { student.id }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (student.isAgent) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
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
                        .size(42.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (student.isAgent) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.primaryContainer,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = initial.toString(),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (student.isAgent) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = student.fullName.ifBlank { "Unnamed Student" },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (student.isAgent) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Verified,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = "AGENT",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "Grade ${student.grade} • $streamLabel Science" +
                            if (student.phoneNumber.isNotBlank()) " • ${student.phoneNumber}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (student.isAgent && student.agentCode.isNotBlank()) {
                        Text(
                            text = "Code: ${student.agentCode}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                if (student.isAgent) {
                    OutlinedButton(
                        onClick = onDemoteClick,
                        enabled = !isAnyUpdating,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_demote_agent_$rowId"),
                    ) {
                        if (isUpdating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.PersonRemove,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Remove Agent")
                    }
                } else {
                    Button(
                        onClick = onPromoteClick,
                        enabled = !isAnyUpdating,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_promote_agent_$rowId"),
                    ) {
                        if (isUpdating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.SupportAgent,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Make Agent")
                    }
                }
            }
        }
    }
}
