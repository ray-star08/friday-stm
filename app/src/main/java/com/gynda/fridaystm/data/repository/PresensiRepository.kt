package com.gynda.fridaystm.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.gynda.fridaystm.data.model.PresensiRecord
import com.gynda.fridaystm.util.FirestoreCollections
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Persists presensi records after watermark + Storage upload.
 * Collection: `presensi_records` (also supports `larkam_runs` alias via same payload).
 */
interface PresensiRepository {
    suspend fun savePresensi(
        userId: String,
        timestamp: LocalDateTime,
        imageUrl: String,
        lat: Double?,
        lng: Double?,
        studentName: String,
        studentClass: String,
    ): Result<Unit>

    /**
     * Streams history for [userId] ordered by timestamp descending.
     * Emits [Result.success] with list or [Result.failure] on error.
     */
    fun getPresensiHistory(userId: String): Flow<Result<List<PresensiRecord>>>
}

class FirebasePresensiRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : PresensiRepository {

    private val isoFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME

    override suspend fun savePresensi(
        userId: String,
        timestamp: LocalDateTime,
        imageUrl: String,
        lat: Double?,
        lng: Double?,
        studentName: String,
        studentClass: String,
    ): Result<Unit> = runCatching {
        val payload = mutableMapOf<String, Any?>(
            "userId" to userId,
            "timestamp" to timestamp.format(isoFormatter),
            "imageUrl" to imageUrl,
            "studentName" to studentName,
            "studentClass" to studentClass,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        if (lat != null && lng != null) {
            payload["lat"] = lat
            payload["lng"] = lng
        }
        firestore.collection(FirestoreCollections.PRESENSI_RECORDS)
            .add(payload)
            .await()
        Unit
    }

    /**
     * Streams the merged selfie evidence of [userId]: preset photos
     * (`presensi_records`) plus Larkam end-of-run selfies (`larkam_records`),
     * newest first. Both collections share [PresensiRecord]'s shape; the merge
     * sorts client-side so no (userId, timestamp) composite index is needed.
     */
    override fun getPresensiHistory(userId: String): Flow<Result<List<PresensiRecord>>> = callbackFlow {
        val byCollection = MutableStateFlow<Map<String, List<PresensiRecord>>>(emptyMap())

        val registrations = listOf(
            FirestoreCollections.PRESENSI_RECORDS,
            FirestoreCollections.LARKAM_RECORDS,
        ).map { collection ->
            firestore.collection(collection)
                .whereEqualTo("userId", userId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(Result.failure(error))
                        return@addSnapshotListener
                    }
                    byCollection.update { current ->
                        current + (collection to snapshot?.toObjects(PresensiRecord::class.java).orEmpty())
                    }
                }
        }

        val merger = launch {
            byCollection
                .map { lists -> lists.values.flatten().sortedByDescending { record -> record.timestamp } }
                .distinctUntilChanged()
                .collect { merged -> trySend(Result.success(merged)) }
        }

        awaitClose {
            registrations.forEach { it.remove() }
            merger.cancel()
        }
    }
}
