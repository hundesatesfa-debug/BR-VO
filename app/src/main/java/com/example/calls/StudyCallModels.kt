package com.example.calls

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.SecureRandom

enum class CallMode(val id: String, val label: String, val defaultMax: Int) {
    DIRECT("direct", "1-on-1 Call", 2),
    GROUP("group", "Group Call", 6);

    companion object {
        fun fromId(raw: String?): CallMode =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: GROUP
    }
}

enum class CallSubject(val id: String, val label: String) {
    GENERAL("general", "All Subjects"),
    PHYSICS("physics", "Physics"),
    CHEMISTRY("chemistry", "Chemistry"),
    BIOLOGY("biology", "Biology"),
    GEOGRAPHY("geography", "Geography"),
    ECONOMICS("economics", "Economics"),
    HISTORY("history", "History");

    companion object {
        fun fromId(raw: String?): CallSubject =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: GENERAL
    }
}

@Keep
@IgnoreExtraProperties
data class StudyRoomRecord(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val title: String = "",
    val subjectId: String = CallSubject.GENERAL.id,
    val mode: String = CallMode.GROUP.id,
    val maxParticipants: Long = 6L,
    val hostUid: String = "",
    val hostName: String = "",
    val status: String = "active",
    val participantCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val callMode: CallMode get() = CallMode.fromId(mode)
    val callSubject: CallSubject get() = CallSubject.fromId(subjectId)
    val maxCount: Int get() = maxParticipants.toInt().coerceIn(2, 6)
    val isFull: Boolean get() = participantCount >= maxCount
}

@Keep
@IgnoreExtraProperties
data class CallParticipantRecord(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val muted: Boolean = false,
    val cameraEnabled: Boolean = true,
    @ServerTimestamp val joinedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CallSignalRecord(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val type: String = "", // "offer" | "answer" | "candidate"
    val payload: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class StudyCallUiState(
    val activeRoom: StudyRoomRecord? = null,
    val participants: List<CallParticipantRecord> = emptyList(),
    val rooms: List<StudyRoomRecord> = emptyList(),
    val isLoadingRooms: Boolean = false,
    val isBusyJoining: Boolean = false,
    val isMuted: Boolean = false,
    val isCameraEnabled: Boolean = true,
    val isSpeakerOn: Boolean = true,
    val isFrontCamera: Boolean = true,
    val callElapsedSeconds: Int = 0,
    val connectionMessage: String? = null,
    val errorMessage: String? = null,
    val permissionsGranted: Boolean = false,
) {
    val isInCall: Boolean get() = activeRoom != null
}

object RoomCodeGenerator {
    // Easy-to-read alphanumeric alphabet (omits confusing 0/O, 1/I)
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val random = SecureRandom()

    fun generateCode(length: Int = 6): String {
        val sb = StringBuilder(length)
        repeat(length) {
            sb.append(ALPHABET[random.nextInt(ALPHABET.length)])
        }
        return sb.toString()
    }

    fun normalizeCode(raw: String): String {
        return raw.uppercase().replace(Regex("[^A-Z0-9]"), "").take(12)
    }

    fun roomIdFromCode(code: String): String {
        val clean = normalizeCode(code).lowercase()
        return "room_$clean"
    }

    fun shouldInitiateOffer(localUid: String, remoteUid: String): Boolean {
        return localUid < remoteUid
    }

    fun formatCallDuration(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val h = safe / 3600
        val m = (safe % 3600) / 60
        val s = safe % 60
        return if (h > 0) {
            "${h}:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
        } else {
            "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
        }
    }
}
