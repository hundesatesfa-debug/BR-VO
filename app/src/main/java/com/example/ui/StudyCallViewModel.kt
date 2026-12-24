package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.calls.CallMode
import com.example.calls.CallSubject
import com.example.calls.StudyCallRepository
import com.example.calls.StudyCallUiState
import com.example.calls.StudyRoomRecord
import com.example.calls.WebRtcCallManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.webrtc.EglBase
import org.webrtc.VideoTrack

class StudyCallViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = StudyCallRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(StudyCallUiState())
    val uiState: StateFlow<StudyCallUiState> = _uiState.asStateFlow()

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTracks = MutableStateFlow<Map<String, VideoTrack>>(emptyMap())
    val remoteVideoTracks: StateFlow<Map<String, VideoTrack>> = _remoteVideoTracks.asStateFlow()

    private var webRtcManager: WebRtcCallManager? = null
    private var roomsJob: Job? = null
    private var participantsJob: Job? = null
    private var signalsJob: Job? = null
    private var localTrackJob: Job? = null
    private var remoteTracksJob: Job? = null
    private var timerJob: Job? = null

    private val handledSignalIds = mutableSetOf<String>()
    private var activeUserUid: String? = null
    private var activeDisplayName: String = "Student"

    val eglBase: EglBase?
        get() = webRtcManager?.eglBase

    fun attachUser(uid: String?, displayName: String?) {
        activeDisplayName = displayName?.trim()?.takeIf { it.isNotBlank() } ?: "Student"
        if (uid.isNullOrBlank()) {
            leaveCurrentCall()
            activeUserUid = null
            roomsJob?.cancel()
            roomsJob = null
            _uiState.update { it.copy(rooms = emptyList(), isLoadingRooms = false) }
            return
        }
        if (activeUserUid == uid && roomsJob?.isActive == true) return
        activeUserUid = uid
        observeLobbyRooms()
    }

    fun observeLobbyRooms() {
        val uid = activeUserUid ?: return
        if (uid.isBlank()) return
        roomsJob?.cancel()
        _uiState.update { it.copy(isLoadingRooms = true, errorMessage = null) }
        roomsJob = viewModelScope.launch {
            repository.observeActiveRoomsFallback()
                .catch { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            isLoadingRooms = false,
                            errorMessage = error.localizedMessage ?: "Could not load active study rooms.",
                        )
                    }
                }
                .collect { rooms ->
                    _uiState.update {
                        it.copy(
                            rooms = rooms,
                            isLoadingRooms = false,
                        )
                    }
                }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, connectionMessage = null) }
    }

    fun createAndJoinRoom(
        title: String,
        subject: CallSubject,
        mode: CallMode,
        maxParticipants: Int,
        hasCameraPermission: Boolean,
        hasMicPermission: Boolean,
        onEnteredCall: () -> Unit,
    ) {
        val uid = activeUserUid ?: run {
            _uiState.update { it.copy(errorMessage = "Sign in with Google to start a video study call.") }
            return
        }
        if (_uiState.value.isBusyJoining) return
        _uiState.update { it.copy(isBusyJoining = true, errorMessage = null) }

        viewModelScope.launch {
            val res = repository.createRoom(
                hostUid = uid,
                hostName = activeDisplayName,
                title = title,
                subject = subject,
                mode = mode,
                maxParticipants = maxParticipants,
            )
            res.onSuccess { room ->
                enterCallSession(
                    room = room,
                    uid = uid,
                    hasCameraPermission = hasCameraPermission,
                    hasMicPermission = hasMicPermission,
                )
                onEnteredCall()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusyJoining = false,
                        errorMessage = err.localizedMessage ?: "Could not create study room.",
                    )
                }
            }
        }
    }

    fun joinRoomByCode(
        code: String,
        hasCameraPermission: Boolean,
        hasMicPermission: Boolean,
        onEnteredCall: () -> Unit,
    ) {
        val uid = activeUserUid ?: run {
            _uiState.update { it.copy(errorMessage = "Sign in with Google to join a study call.") }
            return
        }
        if (_uiState.value.isBusyJoining) return
        _uiState.update { it.copy(isBusyJoining = true, errorMessage = null) }

        viewModelScope.launch {
            val roomRes = repository.findRoomByCode(code)
            val room = roomRes.getOrElse { err ->
                _uiState.update {
                    it.copy(
                        isBusyJoining = false,
                        errorMessage = err.localizedMessage ?: "Room not found.",
                    )
                }
                return@launch
            }
            joinExistingRoom(
                room = room,
                hasCameraPermission = hasCameraPermission,
                hasMicPermission = hasMicPermission,
                onEnteredCall = onEnteredCall,
            )
        }
    }

    fun joinExistingRoom(
        room: StudyRoomRecord,
        hasCameraPermission: Boolean,
        hasMicPermission: Boolean,
        onEnteredCall: () -> Unit,
    ) {
        val uid = activeUserUid ?: run {
            _uiState.update { it.copy(errorMessage = "Sign in with Google to join a study call.") }
            return
        }
        _uiState.update { it.copy(isBusyJoining = true, errorMessage = null) }

        viewModelScope.launch {
            val joinRes = repository.joinRoom(
                room = room,
                uid = uid,
                displayName = activeDisplayName,
                muted = !hasMicPermission,
                cameraEnabled = hasCameraPermission,
            )
            joinRes.onSuccess { joined ->
                enterCallSession(
                    room = joined,
                    uid = uid,
                    hasCameraPermission = hasCameraPermission,
                    hasMicPermission = hasMicPermission,
                )
                onEnteredCall()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBusyJoining = false,
                        errorMessage = err.localizedMessage ?: "Could not join room.",
                    )
                }
            }
        }
    }

    private fun enterCallSession(
        room: StudyRoomRecord,
        uid: String,
        hasCameraPermission: Boolean,
        hasMicPermission: Boolean,
    ) {
        tearDownMediaAndListeners()
        handledSignalIds.clear()

        val manager = WebRtcCallManager(
            context = getApplication<Application>().applicationContext,
            onLocalSignal = { toUid, type, payloadJson ->
                viewModelScope.launch {
                    repository.sendSignal(
                        roomId = room.id,
                        fromUid = uid,
                        toUid = toUid,
                        type = type,
                        payloadJson = payloadJson,
                    )
                }
            },
            onPeerConnectionEvent = { msg ->
                _uiState.update { it.copy(connectionMessage = msg) }
            },
        )
        webRtcManager = manager

        val started = manager.startLocalMedia(
            enableVideo = hasCameraPermission,
            enableAudio = hasMicPermission,
        )

        localTrackJob = viewModelScope.launch {
            manager.localVideoTrack.collect { track -> _localVideoTrack.value = track }
        }
        remoteTracksJob = viewModelScope.launch {
            manager.remoteVideoTracks.collect { tracks -> _remoteVideoTracks.value = tracks }
        }

        _uiState.update {
            it.copy(
                activeRoom = room,
                isBusyJoining = false,
                isMuted = !hasMicPermission,
                isCameraEnabled = hasCameraPermission && started,
                isSpeakerOn = true,
                isFrontCamera = true,
                callElapsedSeconds = 0,
                permissionsGranted = hasCameraPermission || hasMicPermission,
                connectionMessage = if (!started) "Media unavailable on this device." else "Waiting for classmates to join...",
                errorMessage = null,
            )
        }

        // Observe participants in real time and maintain mesh connections
        participantsJob = viewModelScope.launch {
            repository.observeParticipants(room.id)
                .catch { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(connectionMessage = "Lost participant sync. Reconnecting...")
                    }
                }
                .collect { participants ->
                    _uiState.update { st ->
                        st.copy(
                            participants = participants,
                            connectionMessage = if (participants.size > 1) null else "Share code ${room.roomCode} to invite classmates",
                        )
                    }
                    val remoteUids = participants.map { it.uid }.filter { it.isNotBlank() && it != uid }.toSet()
                    manager.syncPeers(localUid = uid, remoteParticipantUids = remoteUids)
                }
        }

        // Observe targeted incoming WebRTC signals
        signalsJob = viewModelScope.launch {
            repository.observeIncomingSignals(room.id, uid)
                .catch { error ->
                    if (error is CancellationException) throw error
                }
                .collect { signals ->
                    signals.forEach { signal ->
                        if (handledSignalIds.add(signal.id)) {
                            manager.handleIncomingSignal(signal)
                            launch { repository.deleteSignal(room.id, signal.id) }
                        }
                    }
                }
        }

        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _uiState.update { it.copy(callElapsedSeconds = it.callElapsedSeconds + 1) }
            }
        }
    }

    fun toggleMute() {
        val next = !_uiState.value.isMuted
        webRtcManager?.setMicMuted(next)
        _uiState.update { it.copy(isMuted = next) }
        syncLocalMediaToRoom()
    }

    fun toggleCamera() {
        val next = !_uiState.value.isCameraEnabled
        webRtcManager?.setCameraEnabled(next)
        _uiState.update { it.copy(isCameraEnabled = next) }
        syncLocalMediaToRoom()
    }

    fun switchCamera() {
        webRtcManager?.switchCamera { isFront ->
            _uiState.update { it.copy(isFrontCamera = isFront) }
        }
    }

    fun toggleSpeaker() {
        val next = !_uiState.value.isSpeakerOn
        webRtcManager?.setSpeakerOn(next)
        _uiState.update { it.copy(isSpeakerOn = next) }
    }

    private fun syncLocalMediaToRoom() {
        val room = _uiState.value.activeRoom ?: return
        val uid = activeUserUid ?: return
        val muted = _uiState.value.isMuted
        val cam = _uiState.value.isCameraEnabled
        viewModelScope.launch {
            repository.updateLocalMediaState(room.id, uid, muted = muted, cameraEnabled = cam)
        }
    }

    fun leaveCurrentCall(onDone: (() -> Unit)? = null) {
        val room = _uiState.value.activeRoom
        val uid = activeUserUid
        tearDownMediaAndListeners()
        _uiState.update {
            it.copy(
                activeRoom = null,
                participants = emptyList(),
                isBusyJoining = false,
                callElapsedSeconds = 0,
                connectionMessage = null,
            )
        }
        if (room != null && !uid.isNullOrBlank()) {
            viewModelScope.launch {
                repository.leaveRoom(room, uid)
                onDone?.invoke()
            }
        } else {
            onDone?.invoke()
        }
    }

    private fun tearDownMediaAndListeners() {
        participantsJob?.cancel()
        participantsJob = null
        signalsJob?.cancel()
        signalsJob = null
        localTrackJob?.cancel()
        localTrackJob = null
        remoteTracksJob?.cancel()
        remoteTracksJob = null
        timerJob?.cancel()
        timerJob = null
        handledSignalIds.clear()

        webRtcManager?.release()
        webRtcManager = null
        _localVideoTrack.value = null
        _remoteVideoTracks.value = emptyMap()
    }

    override fun onCleared() {
        leaveCurrentCall()
        roomsJob?.cancel()
        super.onCleared()
    }
}
