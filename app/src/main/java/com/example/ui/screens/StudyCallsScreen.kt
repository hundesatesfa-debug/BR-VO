package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.calls.CallMode
import com.example.calls.CallParticipantRecord
import com.example.calls.CallSubject
import com.example.calls.RoomCodeGenerator
import com.example.calls.StudyCallUiState
import com.example.calls.StudyRoomRecord
import com.example.ui.theme.GradNaturalEnd
import com.example.ui.theme.GradNaturalStart
import com.example.ui.theme.GradSocialEnd
import com.example.ui.theme.GradSocialStart
import com.example.ui.theme.MonoFontFamily
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

@Composable
fun StudyCallsLobbyScreen(
    callState: StudyCallUiState,
    isSignedIn: Boolean,
    contentPadding: PaddingValues,
    onOpenSignIn: () -> Unit,
    onRefreshRooms: () -> Unit,
    onCreateRoom: (title: String, subject: CallSubject, mode: CallMode, maxParticipants: Int, hasCam: Boolean, hasMic: Boolean) -> Unit,
    onJoinByCode: (code: String, hasCam: Boolean, hasMic: Boolean) -> Unit,
    onJoinRoom: (room: StudyRoomRecord, hasCam: Boolean, hasMic: Boolean) -> Unit,
    onClearError: () -> Unit,
) {
    val context = LocalContext.current
    var showCreateSheet by remember { mutableStateOf<CallMode?>(null) }
    var roomCodeInput by remember { mutableStateOf("") }
    var pendingAction by remember { mutableStateOf<((Boolean, Boolean) -> Unit)?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val cam = grants[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val mic = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val action = pendingAction
        pendingAction = null
        action?.invoke(cam, mic)
    }

    fun runWithMediaPermissions(block: (hasCam: Boolean, hasMic: Boolean) -> Unit) {
        val camGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val micGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (camGranted && micGranted) {
            block(true, true)
        } else {
            pendingAction = block
            permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Study Video Calls",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Revise live with classmates — 1-on-1 or up to 6 students",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (isSignedIn) {
                        IconButton(onClick = onRefreshRooms, modifier = Modifier.testTag("calls_refresh_button")) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh study rooms")
                        }
                    }
                }
            }

            if (!isSignedIn) {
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
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.VideoCall,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                            }
                            Text(
                                text = "Sign in to Start Video Study Rooms",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "Connect with Google so classmates can see your name and join your secure 1-on-1 or group call rooms.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Button(
                                onClick = onOpenSignIn,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("calls_signin_button"),
                            ) {
                                Text("Sign in with Google")
                            }
                        }
                    }
                }
            } else {
                // Quick start mode cards: 1-on-1 and Group
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CallModeHeroCard(
                            title = "1-on-1 Call",
                            subtitle = "Pair revision\n2 students max",
                            icon = Icons.Rounded.Person,
                            gradientColors = listOf(GradNaturalStart, GradNaturalEnd),
                            testTag = "calls_start_direct_card",
                            onClick = { showCreateSheet = CallMode.DIRECT },
                            modifier = Modifier.weight(1f),
                        )
                        CallModeHeroCard(
                            title = "Group Call",
                            subtitle = "Study circle\nUp to 6 students",
                            icon = Icons.Rounded.Groups,
                            gradientColors = listOf(GradSocialStart, GradSocialEnd),
                            testTag = "calls_start_group_card",
                            onClick = { showCreateSheet = CallMode.GROUP },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Join by room code card
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Join with a Room Code",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = roomCodeInput,
                                    onValueChange = { roomCodeInput = RoomCodeGenerator.normalizeCode(it).take(6) },
                                    placeholder = { Text("e.g. BRV7K4") },
                                    leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("calls_room_code_input"),
                                )
                                Button(
                                    onClick = {
                                        val code = roomCodeInput.trim()
                                        if (code.length >= 4) {
                                            runWithMediaPermissions { cam, mic ->
                                                onJoinByCode(code, cam, mic)
                                            }
                                        }
                                    },
                                    enabled = roomCodeInput.length >= 4 && !callState.isBusyJoining,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .heightIn(min = 52.dp)
                                        .testTag("calls_join_code_button"),
                                ) {
                                    if (callState.isBusyJoining) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    } else {
                                        Text("Join")
                                    }
                                }
                            }
                        }
                    }
                }

                if (!callState.errorMessage.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = callState.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onClearError) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }
                }

                // Active public study rooms
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Live Study Rooms",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "${callState.rooms.size} active",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                when {
                    callState.isLoadingRooms -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    callState.rooms.isEmpty() -> {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Groups,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(36.dp),
                                    )
                                    Text(
                                        text = "No active study calls right now",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Start a 1-on-1 or Group Call above and share the 6-character code with your friends.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        items(callState.rooms, key = { it.id }) { room ->
                            StudyRoomListCard(
                                room = room,
                                onJoin = {
                                    runWithMediaPermissions { cam, mic ->
                                        onJoinRoom(room, cam, mic)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    showCreateSheet?.let { initialMode ->
        CreateStudyRoomSheet(
            initialMode = initialMode,
            isBusy = callState.isBusyJoining,
            onDismiss = { showCreateSheet = null },
            onCreate = { title, subject, mode, maxCount ->
                showCreateSheet = null
                runWithMediaPermissions { cam, mic ->
                    onCreateRoom(title, subject, mode, maxCount, cam, mic)
                }
            },
        )
    }
}

@Composable
private fun CallModeHeroCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    gradientColors: List<Color>,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 2.dp,
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(gradientColors))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White.copy(alpha = 0.2f),
            ) {
                Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.88f),
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
private fun StudyRoomListCard(
    room: StudyRoomRecord,
    onJoin: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (room.callMode == CallMode.DIRECT) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
            ) {
                Box(modifier = Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (room.callMode == CallMode.DIRECT) Icons.Rounded.Person else Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = if (room.callMode == CallMode.DIRECT) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.secondary
                        },
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = room.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${room.callSubject.label} • Host: ${room.hostName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Code ${room.roomCode} • ${room.participantCount}/${room.maxCount} joined",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Button(
                onClick = onJoin,
                enabled = !room.isFull,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(if (room.isFull) "Full" else "Join")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateStudyRoomSheet(
    initialMode: CallMode,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (title: String, subject: CallSubject, mode: CallMode, maxParticipants: Int) -> Unit,
) {
    var mode by remember { mutableStateOf(initialMode) }
    var subject by remember { mutableStateOf(CallSubject.PHYSICS) }
    var title by remember { mutableStateOf("") }
    var maxGroup by remember { mutableIntStateOf(6) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Start Study Video Call",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CallMode.entries.forEach { m ->
                    FilterChip(
                        selected = mode == m,
                        onClick = { mode = m },
                        label = { Text(m.label) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (m == CallMode.DIRECT) Icons.Rounded.Person else Icons.Rounded.Groups,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(80) },
                label = { Text("Room topic") },
                placeholder = { Text("e.g. Physics 2016 Exam Review") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_room_title_input"),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Subject",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CallSubject.entries) { s ->
                        FilterChip(
                            selected = subject == s,
                            onClick = { subject = s },
                            label = { Text(s.label) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }

            if (mode == CallMode.GROUP) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Max students: $maxGroup",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3, 4, 5, 6).forEach { count ->
                            FilterChip(
                                selected = maxGroup == count,
                                onClick = { maxGroup = count },
                                label = { Text("$count") },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val effectiveMax = if (mode == CallMode.DIRECT) 2 else maxGroup
                    onCreate(title, subject, mode, effectiveMax)
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("create_room_confirm_button"),
            ) {
                Icon(Icons.Rounded.VideoCall, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (mode == CallMode.DIRECT) "Start 1-on-1 Call" else "Start Group Call")
            }
        }
    }
}

@Composable
fun ActiveStudyCallScreen(
    callState: StudyCallUiState,
    localUid: String?,
    localTrack: VideoTrack?,
    remoteTracks: Map<String, VideoTrack>,
    eglBase: EglBase?,
    onToggleMute: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onLeaveCall: () -> Unit,
) {
    val context = LocalContext.current
    var showLeaveDialog by remember { mutableStateOf(false) }

    BackHandler { showLeaveDialog = true }

    val room = callState.activeRoom ?: return
    val remoteParticipants = callState.participants.filter { it.uid != localUid }

    val shareRoomCode: () -> Unit = {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "Join my BR@VO ${room.callMode.label} (${room.title})! Room code: ${room.roomCode}",
            )
        }
        runCatching {
            context.startActivity(Intent.createChooser(shareIntent, "Invite Classmates"))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0F1D)),
    ) {
        // Video grid area
        if (remoteParticipants.size <= 1 && room.callMode == CallMode.DIRECT) {
            // 1-on-1 full-screen remote view + PiP self preview
            val remote = remoteParticipants.firstOrNull()
            if (remote != null) {
                ParticipantVideoTile(
                    displayName = remote.displayName,
                    videoTrack = remoteTracks[remote.uid],
                    eglBase = eglBase,
                    isCameraEnabled = remote.cameraEnabled,
                    isMuted = remote.muted,
                    isMirror = false,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 86.dp, bottom = 112.dp, start = 12.dp, end = 12.dp),
                )
            } else {
                // Waiting for classmate
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        CircularProgressIndicator(color = Color(0xFF7AA7FF))
                        Text(
                            text = "Waiting for classmate to join...",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                        )
                        Text(
                            text = "Share code ${room.roomCode} on Telegram or WhatsApp",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f),
                        )
                        OutlinedButton(
                            onClick = shareRoomCode,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share Code", color = Color.White)
                        }
                    }
                }
            }

            // Self PiP preview
            ParticipantVideoTile(
                displayName = "You",
                videoTrack = localTrack,
                eglBase = eglBase,
                isCameraEnabled = callState.isCameraEnabled,
                isMuted = callState.isMuted,
                isMirror = callState.isFrontCamera,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 74.dp, end = 16.dp)
                    .size(width = 112.dp, height = 154.dp),
            )
        } else {
            // Group call responsive 2-column grid (self + up to 5 remote peers)
            val allTiles = buildList {
                add(
                    CallParticipantRecord(
                        uid = localUid.orEmpty(),
                        displayName = "You",
                        muted = callState.isMuted,
                        cameraEnabled = callState.isCameraEnabled,
                    ),
                )
                addAll(remoteParticipants)
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(if (allTiles.size <= 2) 1 else 2),
                contentPadding = PaddingValues(top = 86.dp, bottom = 112.dp, start = 12.dp, end = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(allTiles, key = { it.uid.ifBlank { "self" } }) { p ->
                    val isSelf = p.uid == localUid
                    ParticipantVideoTile(
                        displayName = if (isSelf) "You" else p.displayName,
                        videoTrack = if (isSelf) localTrack else remoteTracks[p.uid],
                        eglBase = eglBase,
                        isCameraEnabled = p.cameraEnabled,
                        isMuted = p.muted,
                        isMirror = isSelf && callState.isFrontCamera,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(if (allTiles.size <= 2) 0.9f else 0.78f),
                    )
                }
            }
        }

        // Top translucent status header
        Surface(
            color = Color.Black.copy(alpha = 0.55f),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = room.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${room.callMode.label} • ${RoomCodeGenerator.formatCallDuration(callState.callElapsedSeconds)} • ${callState.participants.size.coerceAtLeast(1)}/${room.maxCount}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = Color.White.copy(alpha = 0.78f),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = shareRoomCode)
                        .testTag("call_share_code_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = room.roomCode,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = Color.White,
                        )
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share room code",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }

        if (!callState.connectionMessage.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 96.dp),
            ) {
                Text(
                    text = callState.connectionMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }

        // Bottom floating call control bar
        Surface(
            color = Color(0xFF131B2E).copy(alpha = 0.92f),
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CallControlIconButton(
                    icon = if (callState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = if (callState.isMuted) "Unmute microphone" else "Mute microphone",
                    active = !callState.isMuted,
                    onClick = onToggleMute,
                    testTag = "call_mute_button",
                )
                CallControlIconButton(
                    icon = if (callState.isCameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                    contentDescription = if (callState.isCameraEnabled) "Turn camera off" else "Turn camera on",
                    active = callState.isCameraEnabled,
                    onClick = onToggleCamera,
                    testTag = "call_camera_button",
                )
                CallControlIconButton(
                    icon = Icons.Rounded.Cameraswitch,
                    contentDescription = "Flip camera",
                    active = true,
                    onClick = onSwitchCamera,
                    testTag = "call_flip_button",
                )
                CallControlIconButton(
                    icon = if (callState.isSpeakerOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = if (callState.isSpeakerOn) "Switch to earpiece" else "Switch to speaker",
                    active = callState.isSpeakerOn,
                    onClick = onToggleSpeaker,
                    testTag = "call_speaker_button",
                )
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFDC2626),
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .clickable { onLeaveCall() }
                        .testTag("call_end_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.CallEnd,
                            contentDescription = "End call",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }

    if (showLeaveDialog) {
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            title = { Text("Leave study call?") },
            text = { Text("You can rejoin later with room code ${room.roomCode} while it is active.") },
            confirmButton = {
                Button(
                    onClick = {
                        showLeaveDialog = false
                        onLeaveCall()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                ) {
                    Text("Leave")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveDialog = false }) {
                    Text("Stay")
                }
            },
        )
    }
}

@Composable
private fun CallControlIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = CircleShape,
        color = if (active) Color.White.copy(alpha = 0.16f) else Color(0xFF3B161B),
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) Color.White else Color(0xFFFCA5A5),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun ParticipantVideoTile(
    displayName: String,
    videoTrack: VideoTrack?,
    eglBase: EglBase?,
    isCameraEnabled: Boolean,
    isMuted: Boolean,
    isMirror: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF162038))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp)),
    ) {
        if (videoTrack != null && isCameraEnabled && eglBase != null) {
            var boundRenderer by remember { mutableStateOf<SurfaceViewRenderer?>(null) }
            AndroidView(
                factory = { ctx ->
                    SurfaceViewRenderer(ctx).apply {
                        init(eglBase.eglBaseContext, null)
                        setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                        setEnableHardwareScaler(true)
                        setMirror(isMirror)
                        videoTrack.addSink(this)
                        boundRenderer = this
                    }
                },
                update = { view ->
                    view.setMirror(isMirror)
                },
                modifier = Modifier.fillMaxSize(),
            )
            DisposableEffect(videoTrack) {
                onDispose {
                    boundRenderer?.let { renderer ->
                        runCatching { videoTrack.removeSink(renderer) }
                        runCatching { renderer.release() }
                    }
                    boundRenderer = null
                }
            }
        } else {
            val initial = displayName.trim().firstOrNull()?.uppercase() ?: "S"
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF1E3A8A),
                ) {
                    Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                    }
                }
            }
        }

        // Bottom-left name & mute pill
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color.Black.copy(alpha = 0.55f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (isMuted) {
                    Icon(
                        imageVector = Icons.Rounded.MicOff,
                        contentDescription = "Muted",
                        tint = Color(0xFFFCA5A5),
                        modifier = Modifier.size(12.dp),
                    )
                }
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
