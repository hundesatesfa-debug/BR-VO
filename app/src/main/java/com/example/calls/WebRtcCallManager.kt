package com.example.calls

import android.content.Context
import android.media.AudioManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule

/**
 * Real peer-to-peer WebRTC mesh engine supporting 1-on-1 and small group study calls (up to 6).
 * Uses Firestore as the signaling transport via callbacks provided by StudyCallViewModel.
 */
class WebRtcCallManager(
    private val context: Context,
    private val onLocalSignal: (toUid: String, type: String, payloadJson: String) -> Unit,
    private val onPeerConnectionEvent: (message: String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    val eglBase: EglBase = EglBase.create()

    private var factory: PeerConnectionFactory? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrackInternal: VideoTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null

    private val peers = mutableMapOf<String, PeerConnection>()
    private val remoteDescriptionsSet = mutableSetOf<String>()
    private val pendingIceCandidates = mutableMapOf<String, MutableList<IceCandidate>>()
    private val peerLock = Any()

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTracks = MutableStateFlow<Map<String, VideoTrack>>(emptyMap())
    val remoteVideoTracks: StateFlow<Map<String, VideoTrack>> = _remoteVideoTracks.asStateFlow()

    private var previousAudioMode: Int = AudioManager.MODE_NORMAL
    private var previousSpeakerOn: Boolean = false
    private var initialized = false
    private var localHasVideo = false

    private val iceServers: List<PeerConnection.IceServer> = listOf(
        PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
    )

    fun startLocalMedia(enableVideo: Boolean, enableAudio: Boolean): Boolean {
        if (!initialized) {
            try {
                PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(appContext)
                        .setEnableInternalTracer(false)
                        .createInitializationOptions(),
                )
                val audioDeviceModule = JavaAudioDeviceModule.builder(appContext).createAudioDeviceModule()
                val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
                val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)
                factory = PeerConnectionFactory.builder()
                    .setAudioDeviceModule(audioDeviceModule)
                    .setVideoEncoderFactory(encoderFactory)
                    .setVideoDecoderFactory(decoderFactory)
                    .createPeerConnectionFactory()
                audioDeviceModule.release()
                initialized = true
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize WebRTC factory", e)
                onPeerConnectionEvent("Could not start video engine on this device.")
                return false
            }
        }

        val pcFactory = factory ?: return false

        // Configure audio routing for study call
        audioManager?.let { am ->
            previousAudioMode = am.mode
            @Suppress("DEPRECATION")
            previousSpeakerOn = am.isSpeakerphoneOn
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = true
        }

        if (enableAudio && localAudioTrack == null) {
            val audioConstraints = MediaConstraints()
            audioSource = pcFactory.createAudioSource(audioConstraints)
            localAudioTrack = pcFactory.createAudioTrack("brvo_audio", audioSource).apply {
                setEnabled(true)
            }
        }

        if (enableVideo && localVideoTrackInternal == null) {
            val capturer = createCameraCapturer(preferFront = true)
            if (capturer != null) {
                videoCapturer = capturer
                surfaceTextureHelper = SurfaceTextureHelper.create("BRVOCaptureThread", eglBase.eglBaseContext)
                videoSource = pcFactory.createVideoSource(capturer.isScreencast)
                capturer.initialize(surfaceTextureHelper, appContext, videoSource?.capturerObserver)
                try {
                    capturer.startCapture(640, 480, 24)
                    localVideoTrackInternal = pcFactory.createVideoTrack("brvo_video", videoSource).apply {
                        setEnabled(true)
                    }
                    _localVideoTrack.value = localVideoTrackInternal
                    localHasVideo = true
                } catch (e: Exception) {
                    Log.w(TAG, "Camera capture failed", e)
                    onPeerConnectionEvent("Camera unavailable. Joining with audio only.")
                }
            } else {
                onPeerConnectionEvent("No camera found. Joining with audio only.")
            }
        }

        return true
    }

    fun setMicMuted(muted: Boolean) {
        localAudioTrack?.setEnabled(!muted)
    }

    fun setCameraEnabled(enabled: Boolean) {
        localVideoTrackInternal?.setEnabled(enabled)
        if (!enabled) {
            runCatching { videoCapturer?.stopCapture() }
        } else if (localHasVideo) {
            runCatching { videoCapturer?.startCapture(640, 480, 24) }
        }
    }

    fun switchCamera(onDone: (Boolean) -> Unit = {}) {
        val capturer = videoCapturer ?: run {
            onDone(true)
            return
        }
        capturer.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
            override fun onCameraSwitchDone(isFrontCamera: Boolean) {
                onDone(isFrontCamera)
            }

            override fun onCameraSwitchError(errorDescription: String?) {
                Log.w(TAG, "Switch camera error: $errorDescription")
            }
        })
    }

    fun setSpeakerOn(enabled: Boolean) {
        audioManager?.let { am ->
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = enabled
        }
    }

    fun syncPeers(localUid: String, remoteParticipantUids: Set<String>) {
        // Drop peers who left the room
        val toRemove = synchronized(peerLock) {
            peers.keys.filter { it !in remoteParticipantUids }
        }
        toRemove.forEach { removePeer(it) }

        // Ensure PeerConnection exists for every active remote participant
        remoteParticipantUids.forEach { remoteUid ->
            if (remoteUid == localUid) return@forEach
            val created = ensurePeerConnection(remoteUid)
            if (created && RoomCodeGenerator.shouldInitiateOffer(localUid, remoteUid)) {
                createAndSendOffer(remoteUid)
            }
        }
    }

    fun handleIncomingSignal(signal: CallSignalRecord) {
        val remoteUid = signal.fromUid
        ensurePeerConnection(remoteUid)
        when (signal.type) {
            "offer" -> handleOffer(remoteUid, signal.payload)
            "answer" -> handleAnswer(remoteUid, signal.payload)
            "candidate" -> handleCandidate(remoteUid, signal.payload)
        }
    }

    private fun ensurePeerConnection(remoteUid: String): Boolean {
        synchronized(peerLock) {
            if (peers.containsKey(remoteUid)) return false
        }
        val pcFactory = factory ?: return false
        val config = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        val pc = pcFactory.createPeerConnection(config, object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState?) = Unit

            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                when (state) {
                    PeerConnection.IceConnectionState.FAILED ->
                        onPeerConnectionEvent("Connection interrupted with a peer. Trying to reconnect...")
                    else -> Unit
                }
            }

            override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) = Unit

            override fun onIceCandidate(candidate: IceCandidate?) {
                candidate ?: return
                val payload = JSONObject().apply {
                    put("sdpMid", candidate.sdpMid ?: "")
                    put("sdpMLineIndex", candidate.sdpMLineIndex)
                    put("sdp", candidate.sdp)
                }.toString()
                onLocalSignal(remoteUid, "candidate", payload)
            }

            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
            override fun onAddStream(stream: MediaStream?) = Unit
            override fun onRemoveStream(stream: MediaStream?) = Unit
            override fun onDataChannel(dc: DataChannel?) = Unit
            override fun onRenegotiationNeeded() = Unit

            override fun onTrack(transceiver: RtpTransceiver?) {
                val track = transceiver?.receiver?.track()
                if (track is VideoTrack) {
                    _remoteVideoTracks.update { current -> current + (remoteUid to track) }
                }
            }

            override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
                val track = receiver?.track()
                if (track is VideoTrack) {
                    _remoteVideoTracks.update { current -> current + (remoteUid to track) }
                }
            }
        }) ?: return false

        localAudioTrack?.let { pc.addTrack(it, listOf("brvo_stream")) }
        localVideoTrackInternal?.let { pc.addTrack(it, listOf("brvo_stream")) }

        synchronized(peerLock) {
            peers[remoteUid] = pc
        }
        return true
    }

    private fun createAndSendOffer(remoteUid: String) {
        val pc = synchronized(peerLock) { peers[remoteUid] } ?: return
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                sdp ?: return
                pc.setLocalDescription(object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        val payload = JSONObject().apply {
                            put("type", sdp.type.canonicalForm())
                            put("sdp", sdp.description)
                        }.toString()
                        onLocalSignal(remoteUid, "offer", payload)
                    }
                }, sdp)
            }
        }, constraints)
    }

    private fun handleOffer(remoteUid: String, payloadJson: String) {
        val pc = synchronized(peerLock) { peers[remoteUid] } ?: return
        val sdp = parseSdp(payloadJson, SessionDescription.Type.OFFER) ?: return
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                markRemoteDescriptionReady(remoteUid, pc)
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
                }
                pc.createAnswer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(answer: SessionDescription?) {
                        answer ?: return
                        pc.setLocalDescription(object : SimpleSdpObserver() {
                            override fun onSetSuccess() {
                                val answerPayload = JSONObject().apply {
                                    put("type", answer.type.canonicalForm())
                                    put("sdp", answer.description)
                                }.toString()
                                onLocalSignal(remoteUid, "answer", answerPayload)
                            }
                        }, answer)
                    }
                }, constraints)
            }
        }, sdp)
    }

    private fun handleAnswer(remoteUid: String, payloadJson: String) {
        val pc = synchronized(peerLock) { peers[remoteUid] } ?: return
        val sdp = parseSdp(payloadJson, SessionDescription.Type.ANSWER) ?: return
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                markRemoteDescriptionReady(remoteUid, pc)
            }
        }, sdp)
    }

    private fun handleCandidate(remoteUid: String, payloadJson: String) {
        val candidate = try {
            val json = JSONObject(payloadJson)
            IceCandidate(
                json.optString("sdpMid", ""),
                json.optInt("sdpMLineIndex", 0),
                json.optString("sdp", ""),
            )
        } catch (_: Exception) {
            return
        }
        val pc: PeerConnection?
        val shouldBuffer: Boolean
        synchronized(peerLock) {
            pc = peers[remoteUid]
            shouldBuffer = pc == null || remoteUid !in remoteDescriptionsSet
            if (shouldBuffer) {
                pendingIceCandidates.getOrPut(remoteUid) { mutableListOf() }.add(candidate)
            }
        }
        if (!shouldBuffer && pc != null) {
            pc.addIceCandidate(candidate)
        }
    }

    private fun markRemoteDescriptionReady(remoteUid: String, pc: PeerConnection) {
        val queued = synchronized(peerLock) {
            remoteDescriptionsSet.add(remoteUid)
            pendingIceCandidates.remove(remoteUid).orEmpty()
        }
        queued.forEach { pc.addIceCandidate(it) }
    }

    private fun parseSdp(payloadJson: String, fallbackType: SessionDescription.Type): SessionDescription? {
        return try {
            val json = JSONObject(payloadJson)
            val sdpText = json.optString("sdp", "")
            if (sdpText.isBlank()) return null
            val typeStr = json.optString("type", "").lowercase()
            val type = when (typeStr) {
                "offer" -> SessionDescription.Type.OFFER
                "answer" -> SessionDescription.Type.ANSWER
                else -> fallbackType
            }
            SessionDescription(type, sdpText)
        } catch (_: Exception) {
            null
        }
    }

    private fun removePeer(remoteUid: String) {
        val pc = synchronized(peerLock) {
            remoteDescriptionsSet.remove(remoteUid)
            pendingIceCandidates.remove(remoteUid)
            peers.remove(remoteUid)
        }
        runCatching { pc?.close() }
        runCatching { pc?.dispose() }
        _remoteVideoTracks.update { it - remoteUid }
    }

    private fun createCameraCapturer(preferFront: Boolean): CameraVideoCapturer? {
        val enumerator = Camera2Enumerator(appContext)
        val devices = enumerator.deviceNames
        val preferred = devices.firstOrNull { if (preferFront) enumerator.isFrontFacing(it) else enumerator.isBackFacing(it) }
        if (preferred != null) {
            enumerator.createCapturer(preferred, null)?.let { return it }
        }
        for (name in devices) {
            enumerator.createCapturer(name, null)?.let { return it }
        }
        return null
    }

    fun release() {
        val allPeerIds = synchronized(peerLock) { peers.keys.toList() }
        allPeerIds.forEach { removePeer(it) }

        _localVideoTrack.value = null
        _remoteVideoTracks.value = emptyMap()

        runCatching { videoCapturer?.stopCapture() }
        runCatching { videoCapturer?.dispose() }
        videoCapturer = null

        runCatching { localVideoTrackInternal?.dispose() }
        localVideoTrackInternal = null
        runCatching { videoSource?.dispose() }
        videoSource = null

        runCatching { localAudioTrack?.dispose() }
        localAudioTrack = null
        runCatching { audioSource?.dispose() }
        audioSource = null

        runCatching { surfaceTextureHelper?.dispose() }
        surfaceTextureHelper = null

        runCatching { factory?.dispose() }
        factory = null

        runCatching { eglBase.release() }

        audioManager?.let { am ->
            am.mode = previousAudioMode
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = previousSpeakerOn
        }
        initialized = false
        localHasVideo = false
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription?) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(error: String?) {
            Log.w(TAG, "SDP create failure: $error")
        }
        override fun onSetFailure(error: String?) {
            Log.w(TAG, "SDP set failure: $error")
        }
    }

    companion object {
        private const val TAG = "WebRtcCallManager"
    }
}
