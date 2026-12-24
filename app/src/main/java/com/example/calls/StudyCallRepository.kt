package com.example.calls

import android.content.Context
import com.example.R
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class StudyCallRepository(
    context: Context,
) {
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id),
    )

    private val roomsCol get() = db.collection("study_rooms")

    fun observeActiveRooms(): Flow<List<StudyRoomRecord>> {
        return roomsCol
            .whereEqualTo("status", "active")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(30)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(StudyRoomRecord::class.java)?.copy(id = doc.id)
                }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "study_rooms")
                emit(emptyList())
            }
    }

    fun observeActiveRoomsFallback(): Flow<List<StudyRoomRecord>> {
        // Query without composite index requirement (filters status in Firestore, sorts in memory)
        return roomsCol
            .whereEqualTo("status", "active")
            .limit(30)
            .snapshots()
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { doc -> doc.toObject(StudyRoomRecord::class.java)?.copy(id = doc.id) }
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "study_rooms")
                throw error
            }
    }

    fun observeParticipants(roomId: String): Flow<List<CallParticipantRecord>> {
        val path = "study_rooms/$roomId/participants"
        return roomsCol.document(roomId)
            .collection("participants")
            .snapshots()
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { doc -> doc.toObject(CallParticipantRecord::class.java)?.copy(id = doc.id) }
                    .sortedBy { it.joinedAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, path)
                throw error
            }
    }

    fun observeIncomingSignals(roomId: String, localUid: String): Flow<List<CallSignalRecord>> {
        val path = "study_rooms/$roomId/signals"
        return roomsCol.document(roomId)
            .collection("signals")
            .whereEqualTo("toUid", localUid)
            .snapshots()
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { doc -> doc.toObject(CallSignalRecord::class.java)?.copy(id = doc.id) }
                    .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, path)
                throw error
            }
    }

    suspend fun createRoom(
        hostUid: String,
        hostName: String,
        title: String,
        subject: CallSubject,
        mode: CallMode,
        maxParticipants: Int,
    ): Result<StudyRoomRecord> {
        val safeTitle = title.trim().ifBlank { "${subject.label} Study Call" }.take(80)
        val safeHostName = hostName.trim().ifBlank { "Student" }.take(80)
        val safeMax = if (mode == CallMode.DIRECT) 2 else maxParticipants.coerceIn(3, 6)
        val code = RoomCodeGenerator.generateCode(6)
        val roomId = RoomCodeGenerator.roomIdFromCode(code)
        val path = "study_rooms/$roomId"

        return try {
            val payload = hashMapOf<String, Any>(
                "roomCode" to code,
                "title" to safeTitle,
                "subjectId" to subject.id,
                "mode" to mode.id,
                "maxParticipants" to safeMax,
                "hostUid" to hostUid,
                "hostName" to safeHostName,
                "status" to "active",
                "participantCount" to 1,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            roomsCol.document(roomId).set(payload).await()
            val participant = hashMapOf<String, Any>(
                "uid" to hostUid,
                "displayName" to safeHostName,
                "muted" to false,
                "cameraEnabled" to true,
                "joinedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            roomsCol.document(roomId).collection("participants").document(hostUid).set(participant).await()
            val created = StudyRoomRecord(
                id = roomId,
                roomCode = code,
                title = safeTitle,
                subjectId = subject.id,
                mode = mode.id,
                maxParticipants = safeMax.toLong(),
                hostUid = hostUid,
                hostName = safeHostName,
                status = "active",
                participantCount = 1L,
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun findRoomByCode(rawCode: String): Result<StudyRoomRecord> {
        val code = RoomCodeGenerator.normalizeCode(rawCode)
        if (code.length < 4) {
            return Result.failure(IllegalArgumentException("Enter a valid room code (at least 4 letters/numbers)."))
        }
        val roomId = RoomCodeGenerator.roomIdFromCode(code)
        val path = "study_rooms/$roomId"
        return try {
            val doc = roomsCol.document(roomId).get().await()
            if (!doc.exists()) {
                return Result.failure(NoSuchElementException("No active study room found for code $code."))
            }
            val room = doc.toObject(StudyRoomRecord::class.java)?.copy(id = doc.id)
                ?: return Result.failure(IllegalStateException("Could not read room details."))
            if (room.status != "active") {
                return Result.failure(IllegalStateException("This study call has already ended."))
            }
            Result.success(room)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(
        room: StudyRoomRecord,
        uid: String,
        displayName: String,
        muted: Boolean,
        cameraEnabled: Boolean,
    ): Result<StudyRoomRecord> {
        val safeName = displayName.trim().ifBlank { "Student" }.take(80)
        val roomRef = roomsCol.document(room.id)
        val participantRef = roomRef.collection("participants").document(uid)
        val path = "study_rooms/${room.id}/participants/$uid"

        return try {
            val currentParticipants = roomRef.collection("participants").get().await()
            val alreadyInside = currentParticipants.documents.any { it.id == uid }
            if (!alreadyInside && currentParticipants.size() >= room.maxCount) {
                return Result.failure(
                    IllegalStateException("Room is full (${room.maxCount}/${room.maxCount} students)."),
                )
            }

            if (alreadyInside) {
                participantRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "muted" to muted,
                        "cameraEnabled" to cameraEnabled,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                val payload = hashMapOf<String, Any>(
                    "uid" to uid,
                    "displayName" to safeName,
                    "muted" to muted,
                    "cameraEnabled" to cameraEnabled,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                participantRef.set(payload).await()
            }

            val updatedCount = if (alreadyInside) currentParticipants.size() else (currentParticipants.size() + 1)
            runCatching {
                roomRef.update(
                    mapOf(
                        "participantCount" to updatedCount.coerceIn(0, room.maxCount),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(room.copy(participantCount = updatedCount.toLong().coerceAtMost(room.maxParticipants)))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLocalMediaState(
        roomId: String,
        uid: String,
        muted: Boolean,
        cameraEnabled: Boolean,
    ) {
        val path = "study_rooms/$roomId/participants/$uid"
        try {
            roomsCol.document(roomId).collection("participants").document(uid).update(
                mapOf(
                    "muted" to muted,
                    "cameraEnabled" to cameraEnabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    suspend fun sendSignal(
        roomId: String,
        fromUid: String,
        toUid: String,
        type: String,
        payloadJson: String,
    ): Result<Unit> {
        val signalId = "sig_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val path = "study_rooms/$roomId/signals/$signalId"
        return try {
            val data = hashMapOf<String, Any>(
                "fromUid" to fromUid,
                "toUid" to toUid,
                "type" to type,
                "payload" to payloadJson.take(15_900),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            roomsCol.document(roomId).collection("signals").document(signalId).set(data).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSignal(roomId: String, signalId: String) {
        val path = "study_rooms/$roomId/signals/$signalId"
        try {
            roomsCol.document(roomId).collection("signals").document(signalId).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
        }
    }

    suspend fun leaveRoom(
        room: StudyRoomRecord,
        uid: String,
    ) {
        val roomRef = roomsCol.document(room.id)
        try {
            roomRef.collection("participants").document(uid).delete().await()
            val remaining = roomRef.collection("participants").get().await().size()
            if (remaining == 0) {
                if (room.hostUid == uid) {
                    roomRef.update(
                        mapOf(
                            "status" to "ended",
                            "participantCount" to 0,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                } else {
                    roomRef.update(
                        mapOf(
                            "participantCount" to 0,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                }
            } else {
                roomRef.update(
                    mapOf(
                        "participantCount" to remaining.coerceIn(0, room.maxCount),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "study_rooms/${room.id}/participants/$uid")
        }
    }
}
