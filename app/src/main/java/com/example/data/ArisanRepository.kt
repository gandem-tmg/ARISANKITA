package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ArisanRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        provideFirestoreInstance(context.applicationContext)
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Silakan masuk dengan Google terlebih dahulu.")

    private fun currentDateLabel(): String =
        SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date())

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)

    private fun <T> Flow<List<T>>.guardListErrors(uid: String, path: String): Flow<List<T>> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, OperationType.LIST, path)
            }
            throw error
        }

    // --- USER PROFILE ---
    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, "users/$uid")
                }
                throw error
            }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String,
        googlePhotoUrl: String = "",
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Belum login"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val cleanGooglePhoto = googlePhotoUrl.trim().take(1000)
            val isBootstrapped = email.equals("sigandem@gmail.com", ignoreCase = true) &&
                auth.currentUser?.isEmailVerified == true
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName.trim().ifBlank { "Anggota" }.take(80),
                    "email" to email.trim().take(120),
                    "photoUrl" to cleanGooglePhoto,
                    "role" to if (isBootstrapped) "pengurus" else "anggota",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null && (it !is String || it.isNotEmpty()) }
                docRef.set(payload).await()
            } else if (snap.getString("photoUrl").isNullOrBlank() && cleanGooglePhoto.isNotEmpty()) {
                docRef.update(
                    mapOf(
                        "photoUrl" to cleanGooglePhoto,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            if (isBootstrapped) {
                try {
                    db.collection("admins").document(uid).set(
                        mapOf(
                            "userId" to uid,
                            "email" to email.trim().take(120),
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Already exists or immutable
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        displayName: String,
        phone: String,
        photoUrl: String,
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanName = displayName.trim().ifBlank {
            return Result.failure(IllegalArgumentException("Nama tampilan tidak boleh kosong."))
        }.take(80)
        val path = "users/$uid"
        return try {
            db.document(path).update(
                mapOf(
                    "displayName" to cleanName,
                    "phone" to phone.trim().take(30),
                    "photoUrl" to photoUrl.trim().take(1000),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- WORKSPACES ---
    fun observeWorkspaces(uid: String): Flow<List<Workspace>> = flow {
        val path = "workspaces"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Workspace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .guardListErrors(uid, path)
        )
    }

    suspend fun createWorkspace(
        name: String,
        description: String,
        inviteCodeRaw: String,
        meetingSchedule: String,
        meetingLocation: String,
        meetingFrequency: String = "bulanan",
        meetingInterval: Long = 1L,
        meetingIntervalUnit: String = "bulan",
        nextMeetingDateMillis: Long = 0L,
        nextMeetingTime: String = "",
        nextMeetingHost: String = "",
        nextMeetingNotes: String = "",
        arisanAmount: Long,
        ownerName: String,
        seedStarterData: Boolean,
        iconUrl: String = "",
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanCode = inviteCodeRaw.uppercase(Locale.ROOT)
            .replace(Regex("[^A-Z0-9_\\-]"), "")
            .take(20)
            .ifBlank { "ARS${(1000..9999).random()}" }
        val safeFreq = when (meetingFrequency) {
            "harian", "mingguan", "bulanan", "kustom" -> meetingFrequency
            else -> "bulanan"
        }
        val safeUnit = when (meetingIntervalUnit) {
            "hari", "minggu", "bulan" -> meetingIntervalUnit
            else -> "bulan"
        }
        val wsRef = db.collection("workspaces").document()
        val wsId = wsRef.id
        return try {
            val payload = mapOf(
                "name" to name.trim().take(100),
                "description" to description.trim().take(300).ifBlank { null },
                "iconUrl" to iconUrl.trim().take(1000).ifBlank { null },
                "inviteCode" to if (cleanCode.length >= 4) cleanCode else "${cleanCode}01",
                "meetingSchedule" to meetingSchedule.trim().ifBlank { "Setiap bulan" }.take(120),
                "meetingLocation" to meetingLocation.trim().take(160),
                "meetingFrequency" to safeFreq,
                "meetingInterval" to meetingInterval.coerceIn(1L, 36L),
                "meetingIntervalUnit" to safeUnit,
                "nextMeetingDateMillis" to nextMeetingDateMillis.coerceIn(0L, 4_102_444_800_000L),
                "nextMeetingTime" to nextMeetingTime.trim().take(40),
                "nextMeetingHost" to nextMeetingHost.trim().take(100),
                "nextMeetingNotes" to nextMeetingNotes.trim().take(300),
                "arisanAmount" to arisanAmount.coerceIn(0L, 100_000_000L),
                "currentRound" to 1L,
                "ownerId" to uid,
                "ownerName" to ownerName.trim().ifBlank { "Pengurus" }.take(80),
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            wsRef.set(payload).await()

            val finalCode = (payload["inviteCode"] as String)
            db.collection("invite_codes").document(finalCode).set(
                mapOf(
                    "workspaceId" to wsId,
                    "workspaceName" to name.trim().take(100),
                    "ownerId" to uid,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            if (seedStarterData) {
                ArisanSeedHelper.seedStarterContent(
                    db = db,
                    workspaceId = wsId,
                    ownerId = uid,
                    ownerName = ownerName.trim().ifBlank { "Pengurus" }.take(80),
                    arisanAmount = arisanAmount.coerceAtLeast(100_000L),
                )
            }
            Result.success(wsId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, wsRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkspaceSettings(
        workspaceId: String,
        name: String,
        description: String,
        meetingSchedule: String,
        meetingLocation: String,
        meetingFrequency: String,
        meetingInterval: Long,
        meetingIntervalUnit: String,
        nextMeetingDateMillis: Long,
        nextMeetingTime: String,
        nextMeetingHost: String,
        nextMeetingNotes: String,
        arisanAmount: Long,
        iconUrl: String? = null,
    ): Result<Unit> {
        val path = "workspaces/$workspaceId"
        return try {
            requireUserId()
            val safeFreq = when (meetingFrequency) {
                "harian", "mingguan", "bulanan", "kustom" -> meetingFrequency
                else -> "bulanan"
            }
            val safeUnit = when (meetingIntervalUnit) {
                "hari", "minggu", "bulan" -> meetingIntervalUnit
                else -> "bulan"
            }
            val updates = mutableMapOf<String, Any>(
                "name" to name.trim().take(100),
                "meetingSchedule" to meetingSchedule.trim().ifBlank { "Setiap bulan" }.take(120),
                "meetingLocation" to meetingLocation.trim().take(160),
                "meetingFrequency" to safeFreq,
                "meetingInterval" to meetingInterval.coerceIn(1L, 36L),
                "meetingIntervalUnit" to safeUnit,
                "nextMeetingDateMillis" to nextMeetingDateMillis.coerceIn(0L, 4_102_444_800_000L),
                "nextMeetingTime" to nextMeetingTime.trim().take(40),
                "nextMeetingHost" to nextMeetingHost.trim().take(100),
                "nextMeetingNotes" to nextMeetingNotes.trim().take(300),
                "arisanAmount" to arisanAmount.coerceIn(0L, 100_000_000L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (description.isNotBlank()) {
                updates["description"] = description.trim().take(300)
            }
            if (iconUrl != null) {
                updates["iconUrl"] = iconUrl.trim().take(1000)
            }
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateNextMeetingDate(
        workspaceId: String,
        nextMeetingDateMillis: Long,
    ): Result<Unit> {
        val path = "workspaces/$workspaceId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "nextMeetingDateMillis" to nextMeetingDateMillis.coerceIn(0L, 4_102_444_800_000L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkspace(workspace: Workspace): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (workspace.ownerId != uid) {
            return Result.failure(IllegalAccessException("Hanya pembuat grup yang dapat menghapus grup ini."))
        }
        val wsRef = db.collection("workspaces").document(workspace.id)
        return try {
            // 1. Delete chat threads and nested messages
            val threadSnap = wsRef.collection("chat_threads")
                .whereEqualTo("ownerId", uid)
                .get()
                .await()
            val chatRefs = mutableListOf<com.google.firebase.firestore.DocumentReference>()
            for (threadDoc in threadSnap.documents) {
                val msgSnap = threadDoc.reference.collection("messages")
                    .whereEqualTo("ownerId", uid)
                    .get()
                    .await()
                msgSnap.documents.forEach { chatRefs.add(it.reference) }
                chatRefs.add(threadDoc.reference)
            }
            for (chunk in chatRefs.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }

            // 2. Delete direct workspace subcollections
            val subcollections = listOf(
                "join_requests",
                "members",
                "dues_categories",
                "dues_payments",
                "transactions",
                "draws",
                "announcements",
                "gallery_items",
                "custom_menus",
                "notifications",
                "loans",
            )
            val subRefs = mutableListOf<com.google.firebase.firestore.DocumentReference>()
            for (col in subcollections) {
                val snap = wsRef.collection(col)
                    .whereEqualTo("ownerId", uid)
                    .get()
                    .await()
                snap.documents.forEach { subRefs.add(it.reference) }
            }
            for (chunk in subRefs.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }

            // 3. Delete invite code record if owned by this workspace & creator
            val code = workspace.inviteCode.trim()
            if (code.isNotEmpty()) {
                val codeRef = db.collection("invite_codes").document(code)
                val codeSnap = codeRef.get().await()
                if (codeSnap.exists() &&
                    codeSnap.getString("workspaceId") == workspace.id &&
                    codeSnap.getString("ownerId") == uid
                ) {
                    codeRef.delete().await()
                }
            }

            // 4. Delete the workspace document itself
            wsRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, wsRef.path)
            Result.failure(e)
        }
    }

    suspend fun joinWorkspaceDirectly(
        inviteCodeRaw: String,
    ): Result<Pair<String, String>> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanCode = inviteCodeRaw.uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9_\\-]"), "").take(20)
        if (cleanCode.length < 4) return Result.failure(IllegalArgumentException("Kode undangan minimal 4 karakter."))
        return try {
            val codeSnap = db.collection("invite_codes").document(cleanCode).get().await()
            if (!codeSnap.exists() || codeSnap.getBoolean("active") != true) {
                return Result.failure(IllegalArgumentException("Kode grup tidak ditemukan atau sudah tidak aktif."))
            }
            val wsId = codeSnap.getString("workspaceId")
                ?: return Result.failure(IllegalStateException("Data grup tidak lengkap."))
            val wsOwnerId = codeSnap.getString("ownerId")
                ?: return Result.failure(IllegalStateException("Data pengurus grup tidak lengkap."))
            val wsName = codeSnap.getString("workspaceName") ?: "Grup Arisan"
            val wsRef = db.collection("workspaces").document(wsId)

            val existingWsSnap = try {
                wsRef.get().await()
            } catch (_: Exception) {
                null
            }
            if (existingWsSnap == null || !existingWsSnap.exists()) {
                wsRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            syncSelfIntoWorkspaceSubcollections(wsId, wsOwnerId)
            Result.success(wsId to wsName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "invite_codes/$cleanCode")
            Result.failure(e)
        }
    }

    suspend fun syncSelfIntoWorkspaceSubcollections(
        workspaceId: String,
        ownerId: String,
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (ownerId.isBlank() || ownerId == uid) return Result.success(Unit)
        val wsRef = db.collection("workspaces").document(workspaceId)
        return try {
            val collections = listOf(
                "members", "dues_categories", "dues_payments",
                "transactions", "draws", "announcements", "custom_menus", "notifications", "loans"
            )
            for (col in collections) {
                val snap = wsRef.collection(col).whereEqualTo("ownerId", ownerId).get().await()
                val docsToUpdate = snap.documents.filter { doc ->
                    val current = (doc.get("memberUids") as? List<*>)
                        ?.filterIsInstance<String>()
                        .orEmpty()
                    uid !in current
                }
                for (chunk in docsToUpdate.chunked(400)) {
                    val batch = db.batch()
                    for (doc in chunk) {
                        val current = (doc.get("memberUids") as? List<*>)
                            ?.filterIsInstance<String>()
                            .orEmpty()
                        val updated = (current + uid).distinct().take(100)
                        batch.update(
                            doc.reference,
                            mapOf(
                                "memberUids" to updated,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                    batch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, wsRef.path)
            Result.failure(e)
        }
    }

    suspend fun syncMemberUidsAcrossSubcollections(workspace: Workspace): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (workspace.ownerId != uid || workspace.memberUids.isEmpty()) return Result.success(Unit)
        val wsRef = db.collection("workspaces").document(workspace.id)
        val targetUids = workspace.memberUids.distinct().take(100)
        return try {
            val collections = listOf(
                "members", "dues_categories", "dues_payments",
                "transactions", "draws", "announcements", "custom_menus", "notifications", "loans"
            )
            for (col in collections) {
                val snap = wsRef.collection(col).whereEqualTo("ownerId", uid).get().await()
                val docsToUpdate = snap.documents.filter { doc ->
                    val current = (doc.get("memberUids") as? List<*>)
                        ?.filterIsInstance<String>()
                        ?.toSet()
                        .orEmpty()
                    !current.containsAll(targetUids)
                }
                for (chunk in docsToUpdate.chunked(400)) {
                    val batch = db.batch()
                    for (doc in chunk) {
                        batch.update(
                            doc.reference,
                            mapOf(
                                "memberUids" to targetUids,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                    batch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, wsRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitJoinRequest(inviteCodeRaw: String, displayName: String, note: String): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanCode = inviteCodeRaw.uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9_\\-]"), "").take(20)
        if (cleanCode.length < 4) return Result.failure(IllegalArgumentException("Kode undangan minimal 4 karakter."))
        return try {
            val codeSnap = db.collection("invite_codes").document(cleanCode).get().await()
            if (!codeSnap.exists() || codeSnap.getBoolean("active") != true) {
                return Result.failure(IllegalArgumentException("Kode grup tidak ditemukan atau sudah tidak aktif."))
            }
            val wsId = codeSnap.getString("workspaceId")
                ?: return Result.failure(IllegalStateException("Data grup tidak lengkap."))
            val wsOwnerId = codeSnap.getString("ownerId")
                ?: return Result.failure(IllegalStateException("Data pengurus grup tidak lengkap."))
            val wsName = codeSnap.getString("workspaceName") ?: "Grup Arisan"
            val reqRef = db.collection("workspaces").document(wsId).collection("join_requests").document(uid)
            val payload = mapOf(
                "userId" to uid,
                "ownerId" to wsOwnerId,
                "displayName" to displayName.trim().ifBlank { "Anggota Baru" }.take(80),
                "note" to note.trim().take(200).ifBlank { null },
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            reqRef.set(payload).await()
            Result.success(wsName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "invite_codes/$cleanCode")
            Result.failure(e)
        }
    }

    fun observeJoinRequests(workspaceId: String, uid: String): Flow<List<JoinRequest>> = flow {
        val path = "workspaces/$workspaceId/join_requests"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(JoinRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "pending" }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .guardListErrors(uid, path)
        )
    }

    suspend fun approveJoinRequest(workspace: Workspace, request: JoinRequest): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val wsId = workspace.id
        return try {
            val newMemberUids = (workspace.memberUids + request.userId).distinct().take(100)
            val wsRef = db.collection("workspaces").document(wsId)
            wsRef.update(
                mapOf(
                    "memberUids" to newMemberUids,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            wsRef.collection("join_requests").document(request.userId).update(
                mapOf(
                    "status" to "approved",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            // Propagate memberUids across shared subcollections so member queries succeed offline & online
            val collections = listOf(
                "members", "dues_categories", "dues_payments",
                "transactions", "draws", "announcements", "custom_menus", "notifications", "loans"
            )
            for (col in collections) {
                val snap = wsRef.collection(col).whereEqualTo("ownerId", uid).get().await()
                if (!snap.isEmpty) {
                    val chunks = snap.documents.chunked(400)
                    for (chunk in chunks) {
                        val batch = db.batch()
                        for (doc in chunk) {
                            batch.update(
                                doc.reference,
                                mapOf(
                                    "memberUids" to newMemberUids,
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                )
                            )
                        }
                        batch.commit().await()
                    }
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "workspaces/$wsId/join_requests/${request.userId}")
            Result.failure(e)
        }
    }

    suspend fun rejectJoinRequest(workspaceId: String, reqUid: String): Result<Unit> =
        try {
            requireUserId()
            db.collection("workspaces").document(workspaceId)
                .collection("join_requests").document(reqUid)
                .update(mapOf("status" to "rejected", "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "workspaces/$workspaceId/join_requests/$reqUid")
            Result.failure(e)
        }

    // --- SHARED OBSERVERS (query matches firestore.rules allow list 1:1) ---
    private fun <T> observeSharedCollection(
        workspaceId: String,
        collectionName: String,
        uid: String,
        clazz: Class<T>,
    ): Flow<List<T>> = flow {
        val path = "workspaces/$workspaceId/$collectionName"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap -> snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .guardListErrors(uid, path)
        )
    }

    fun observeMembers(workspaceId: String, uid: String): Flow<List<ArisanMember>> =
        observeSharedCollection(workspaceId, "members", uid, ArisanMember::class.java)
            .map { list -> list.sortedBy { it.slotNumber } }

    fun observeDuesCategories(workspaceId: String, uid: String): Flow<List<DuesCategory>> =
        observeSharedCollection(workspaceId, "dues_categories", uid, DuesCategory::class.java)
            .map { list -> list.sortedBy { it.name.lowercase(Locale.ROOT) } }

    fun observeDuesPayments(workspaceId: String, uid: String): Flow<List<DuesPayment>> =
        observeSharedCollection(workspaceId, "dues_payments", uid, DuesPayment::class.java)
            .map { list -> list.sortedByDescending { it.updatedAt?.seconds ?: 0L } }

    fun observeTransactions(workspaceId: String, uid: String): Flow<List<FinanceTransaction>> =
        observeSharedCollection(workspaceId, "transactions", uid, FinanceTransaction::class.java)
            .map { list -> list.sortedByDescending { it.createdAt?.seconds ?: 0L } }

    fun observeDraws(workspaceId: String, uid: String): Flow<List<DrawRecord>> =
        observeSharedCollection(workspaceId, "draws", uid, DrawRecord::class.java)
            .map { list -> list.sortedByDescending { it.roundNumber } }

    fun observeAnnouncements(workspaceId: String, uid: String): Flow<List<Announcement>> =
        observeSharedCollection(workspaceId, "announcements", uid, Announcement::class.java)
            .map { list -> list.sortedByDescending { it.createdAt?.seconds ?: 0L } }

    fun observeCustomMenus(workspaceId: String, uid: String): Flow<List<CustomMenu>> =
        observeSharedCollection(workspaceId, "custom_menus", uid, CustomMenu::class.java)
            .map { list -> list.sortedBy { it.createdAt?.seconds ?: 0L } }

    fun observeNotifications(workspaceId: String, uid: String): Flow<List<ActivityNotification>> =
        observeSharedCollection(workspaceId, "notifications", uid, ActivityNotification::class.java)
            .map { list -> list.sortedByDescending { it.createdAt?.seconds ?: 0L } }

    fun observeLoans(workspaceId: String, uid: String): Flow<List<MemberLoan>> =
        observeSharedCollection(workspaceId, "loans", uid, MemberLoan::class.java)
            .map { list ->
                list.sortedWith(
                    compareBy<MemberLoan> { it.status == "lunas" }
                        .thenByDescending { it.updatedAt?.seconds ?: 0L }
                )
            }

    private fun buildNotificationPayload(
        workspace: Workspace,
        notifType: String,
        title: String,
        body: String,
        targetMemberId: String = "",
        targetMemberName: String = "",
        targetUid: String = "",
        amount: Long = 0L,
    ): Map<String, Any> = buildMap {
        put("ownerId", workspace.ownerId)
        put("memberUids", workspace.memberUids.ifEmpty { listOf(workspace.ownerId) })
        put("notifType", notifType)
        put("title", title.trim().take(120))
        put("body", body.trim().take(400))
        if (targetMemberId.isNotBlank()) put("targetMemberId", targetMemberId.take(128))
        if (targetMemberName.isNotBlank()) put("targetMemberName", targetMemberName.take(80))
        if (targetUid.isNotBlank()) put("targetUid", targetUid.take(128))
        if (amount > 0L) put("amount", amount.coerceIn(0L, 1_000_000_000L))
        put("dateLabel", currentDateLabel())
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    suspend fun setMemberClaim(
        workspaceId: String,
        memberId: String,
        claim: Boolean,
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "workspaces/$workspaceId/members/$memberId"
        return try {
            db.document(path).update(
                mapOf(
                    "linkedUid" to if (claim) uid else "",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- MUTATIONS: MEMBERS ---
    suspend fun addMember(
        workspace: Workspace,
        name: String,
        contactLabel: String,
        role: String,
        slotNumber: Long,
        joinArisan: Boolean = true,
        committeeRole: String = "",
        treasurerCategoryIds: List<String> = emptyList(),
    ): Result<Unit> {
        val docRef = db.collection("workspaces").document(workspace.id).collection("members").document()
        val safeCommitteeRole = when (committeeRole) {
            "ketua", "sekretaris", "bendahara" -> committeeRole
            else -> ""
        }
        val safeRole = if (safeCommitteeRole.isNotEmpty() || role == "pengurus") "pengurus" else "anggota"
        val safeCatIds = if (safeCommitteeRole == "bendahara") {
            treasurerCategoryIds.distinct().filter { it.isNotBlank() }.take(30)
        } else {
            emptyList()
        }
        return try {
            requireUserId()
            val payload = mapOf(
                "ownerId" to workspace.ownerId,
                "memberUids" to workspace.memberUids.ifEmpty { listOf(workspace.ownerId) },
                "name" to name.trim().take(80),
                "contactLabel" to contactLabel.trim().take(40).ifBlank { null },
                "role" to safeRole,
                "committeeRole" to safeCommitteeRole,
                "treasurerCategoryIds" to safeCatIds,
                "slotNumber" to slotNumber.coerceIn(1L, 500L),
                "winCount" to 0L,
                "wonCurrentCycle" to false,
                "joinArisan" to joinArisan,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateMemberSettings(
        workspaceId: String,
        memberId: String,
        joinArisan: Boolean,
        role: String,
        committeeRole: String,
        treasurerCategoryIds: List<String>,
    ): Result<Unit> {
        val path = "workspaces/$workspaceId/members/$memberId"
        val safeCommitteeRole = when (committeeRole) {
            "ketua", "sekretaris", "bendahara" -> committeeRole
            else -> ""
        }
        val safeRole = if (safeCommitteeRole.isNotEmpty() || role == "pengurus") "pengurus" else "anggota"
        val safeCatIds = if (safeCommitteeRole == "bendahara") {
            treasurerCategoryIds.distinct().filter { it.isNotBlank() }.take(30)
        } else {
            emptyList()
        }
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "joinArisan" to joinArisan,
                    "role" to safeRole,
                    "committeeRole" to safeCommitteeRole,
                    "treasurerCategoryIds" to safeCatIds,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDoc(workspaceId: String, collection: String, docId: String): Result<Unit> {
        val path = "workspaces/$workspaceId/$collection/$docId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTransactionsByIds(workspaceId: String, txIds: List<String>): Result<Unit> {
        val cleanIds = txIds.distinct().filter { it.isNotBlank() }
        if (cleanIds.isEmpty()) return Result.success(Unit)
        val wsRef = db.collection("workspaces").document(workspaceId)
        return try {
            requireUserId()
            for (chunk in cleanIds.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { txId ->
                    batch.delete(wsRef.collection("transactions").document(txId))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "${wsRef.path}/transactions")
            Result.failure(e)
        }
    }

    suspend fun deleteDuesCategoryAndMatchingData(
        workspaceId: String,
        category: DuesCategory,
        currentTransactions: List<FinanceTransaction>,
        currentPayments: List<DuesPayment>,
    ): Result<Unit> {
        val wsRef = db.collection("workspaces").document(workspaceId)
        val catNameKey = category.name.trim().lowercase(Locale.ROOT)
        val refs = buildList {
            add(wsRef.collection("dues_categories").document(category.id))
            currentTransactions
                .filter { it.categoryName.trim().lowercase(Locale.ROOT) == catNameKey }
                .forEach { add(wsRef.collection("transactions").document(it.id)) }
            currentPayments
                .filter { it.categoryId == category.id || it.categoryName.trim().lowercase(Locale.ROOT) == catNameKey }
                .forEach { add(wsRef.collection("dues_payments").document(it.id)) }
        }
        return try {
            requireUserId()
            for (chunk in refs.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "${wsRef.path}/dues_categories/${category.id}")
            Result.failure(e)
        }
    }

    suspend fun recordDrawWinner(
        workspace: Workspace,
        winner: ArisanMember,
        prizeAmount: Long,
        notes: String,
    ): Result<Unit> {
        val wsRef = db.collection("workspaces").document(workspace.id)
        val drawRef = wsRef.collection("draws").document()
        return try {
            requireUserId()
            val round = workspace.currentRound.coerceAtLeast(1L)
            val batch = db.batch()
            val drawPayload = mapOf(
                "ownerId" to workspace.ownerId,
                "memberUids" to workspace.memberUids.ifEmpty { listOf(workspace.ownerId) },
                "roundNumber" to round,
                "winnerMemberId" to winner.id,
                "winnerName" to winner.name.take(80),
                "prizeAmount" to prizeAmount.coerceIn(0L, 1_000_000_000L),
                "dateLabel" to currentDateLabel(),
                "notes" to notes.trim().take(200).ifBlank { null },
                "receivedByWinner" to false,
                "receivedAmount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            batch.set(drawRef, drawPayload)
            batch.update(
                wsRef.collection("members").document(winner.id),
                mapOf(
                    "wonCurrentCycle" to true,
                    "winCount" to (winner.winCount + 1L).coerceAtMost(500L),
                    "lastWonRound" to round.coerceAtMost(1000L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                wsRef,
                mapOf(
                    "currentRound" to (round + 1L).coerceAtMost(1000L),
                    "nextMeetingHost" to winner.name.trim().take(100),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                wsRef.collection("notifications").document(),
                buildNotificationPayload(
                    workspace = workspace,
                    notifType = "undian",
                    title = "Pemenang Arisan Putaran #$round",
                    body = "Selamat! ${winner.name} terpilih sebagai pemenang & tuan rumah pertemuan berikutnya.",
                    targetMemberId = winner.id,
                    targetMemberName = winner.name,
                    targetUid = winner.linkedUid,
                    amount = prizeAmount,
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, drawRef.path)
            Result.failure(e)
        }
    }

    suspend fun resetArisanCycle(workspace: Workspace, members: List<ArisanMember>): Result<Unit> {
        val wsRef = db.collection("workspaces").document(workspace.id)
        return try {
            requireUserId()
            val batch = db.batch()
            members.forEach { member ->
                batch.update(
                    wsRef.collection("members").document(member.id),
                    mapOf("wonCurrentCycle" to false, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, wsRef.path)
            Result.failure(e)
        }
    }

    suspend fun markDrawReceived(
        workspace: Workspace,
        draw: DrawRecord,
        received: Boolean,
        receivedAmount: Long,
        note: String,
        winnerLinkedUid: String = "",
    ): Result<Unit> {
        val wsRef = db.collection("workspaces").document(workspace.id)
        val drawRef = wsRef.collection("draws").document(draw.id)
        return try {
            requireUserId()
            val batch = db.batch()
            val updates = mutableMapOf<String, Any>(
                "receivedByWinner" to received,
                "receivedAmount" to if (received) receivedAmount.coerceIn(0L, 1_000_000_000L) else 0L,
                "receivedDateLabel" to if (received) currentDateLabel() else "",
                "receivedNote" to note.trim().take(200),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            batch.update(drawRef, updates)
            if (received) {
                val amtLabel = "Rp %,d".format(java.util.Locale.forLanguageTag("id-ID"), receivedAmount.coerceAtLeast(0L))
                batch.set(
                    wsRef.collection("notifications").document(),
                    buildNotificationPayload(
                        workspace = workspace,
                        notifType = "info",
                        title = "Uang Arisan Diterima • Putaran #${draw.roundNumber}",
                        body = "Uang arisan sebesar $amtLabel telah diterima oleh ${draw.winnerName}." +
                            if (note.isNotBlank()) " ($note)" else "",
                        targetMemberId = draw.winnerMemberId,
                        targetMemberName = draw.winnerName,
                        targetUid = winnerLinkedUid,
                        amount = receivedAmount,
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, drawRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateArisanAmount(
        workspaceId: String,
        newAmount: Long,
        arisanCategoryId: String?,
    ): Result<Unit> {
        val wsRef = db.collection("workspaces").document(workspaceId)
        val safeAmount = newAmount.coerceIn(0L, 100_000_000L)
        return try {
            requireUserId()
            val batch = db.batch()
            batch.update(
                wsRef,
                mapOf(
                    "arisanAmount" to safeAmount,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (!arisanCategoryId.isNullOrBlank()) {
                batch.update(
                    wsRef.collection("dues_categories").document(arisanCategoryId),
                    mapOf(
                        "defaultAmount" to safeAmount,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, wsRef.path)
            Result.failure(e)
        }
    }

    // --- MUTATIONS: DUES & FINANCE ---
    suspend fun addDuesCategory(
        workspace: Workspace,
        name: String,
        defaultAmount: Long,
        customAmount: Boolean = false,
        mandatory: Boolean,
        categoryType: String,
        description: String,
    ): Result<Unit> {
        val docRef = db.collection("workspaces").document(workspace.id).collection("dues_categories").document()
        return try {
            requireUserId()
            val payload = mapOf(
                "ownerId" to workspace.ownerId,
                "memberUids" to workspace.memberUids.ifEmpty { listOf(workspace.ownerId) },
                "name" to name.trim().take(60),
                "defaultAmount" to if (customAmount) 0L else defaultAmount.coerceIn(0L, 100_000_000L),
                "customAmount" to customAmount,
                "mandatory" to mandatory,
                "categoryType" to categoryType,
                "description" to description.trim().take(200).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun recordDuesPayment(
        workspace: Workspace,
        member: ArisanMember,
        category: DuesCategory,
        period: String,
        amount: Long,
        status: String,
        note: String,
        existingPaymentId: String? = null,
        recorderName: String,
        currentTransactions: List<FinanceTransaction> = emptyList(),
    ): Result<Unit> {
        val wsRef = db.collection("workspaces").document(workspace.id)
        val payId = (existingPaymentId ?: sanitizeId("${member.id}_${category.id}_${period}")).take(110)
        val payRef = wsRef.collection("dues_payments").document(payId)
        val linkedTxId = sanitizeId("dues_$payId")
        val txDescription = "Iuran ${member.name} ($period)".take(200)
        val txCategory = category.name.take(60)
        val hasLinkedTx = currentTransactions.any { it.id == linkedTxId }
        val legacyTxIds = currentTransactions
            .filter {
                it.id != linkedTxId &&
                    it.txType == "pemasukan" &&
                    it.categoryName == txCategory &&
                    it.description == txDescription
            }
            .map { it.id }

        return try {
            requireUserId()
            val batch = db.batch()
            if (existingPaymentId != null) {
                val updates = mutableMapOf<String, Any>(
                    "status" to status,
                    "amount" to amount.coerceIn(0L, 100_000_000L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (note.isNotBlank()) updates["note"] = note.trim().take(200)
                batch.update(payRef, updates)
            } else {
                val payload = mapOf(
                    "ownerId" to workspace.ownerId,
                    "memberUids" to workspace.memberUids.ifEmpty { listOf(workspace.ownerId) },
                    "memberId" to member.id,
                    "memberName" to member.name.take(80),
                    "categoryId" to category.id,
                    "categoryName" to txCategory,
                    "period" to period.trim().take(40),
                    "amount" to amount.coerceIn(0L, 100_000_000L),
                    "status" to status,
                    "note" to note.trim().take(200).ifBlank { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                batch.set(payRef, payload)
            }

            val isArisanCategory = category.categoryType == "arisan"
            val linkedTxRef = wsRef.collection("transactions").document(linkedTxId)
            if (!isArisanCategory && status == "lunas" && amount > 0L) {
                if (hasLinkedTx) {
                    batch.update(
                        linkedTxRef,
                        mapOf(
                            "memberUids" to workspace.memberUids.ifEmpty { listOf(workspace.ownerId) },
                            "txType" to "pemasukan",
                            "categoryName" to txCategory,
                            "description" to txDescription,
                            "amount" to amount.coerceIn(1L, 1_000_000_000L),
                            "recordedByName" to recorderName.trim().ifBlank { "Pengurus" }.take(80),
                            "dateLabel" to currentDateLabel(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                } else {
                    batch.set(
                        linkedTxRef,
                        mapOf(
                            "ownerId" to workspace.ownerId,
                            "memberUids" to workspace.memberUids.ifEmpty { listOf(workspace.ownerId) },
                            "txType" to "pemasukan",
                            "categoryName" to txCategory,
                            "description" to txDescription,
                            "amount" to amount.coerceIn(1L, 1_000_000_000L),
                            "recordedByName" to recorderName.trim().ifBlank { "Pengurus" }.take(80),
                            "dateLabel" to currentDateLabel(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                // Remove any duplicate legacy random-ID entries for this exact dues item
                legacyTxIds.forEach { legacyId ->
                    batch.delete(wsRef.collection("transactions").document(legacyId))
                }
            } else {
                // Status is "belum", amount == 0, or category is "arisan": keep out of transparent report
                if (hasLinkedTx) {
                    batch.delete(linkedTxRef)
                }
                legacyTxIds.forEach { legacyId ->
                    batch.delete(wsRef.collection("transactions").document(legacyId))
                }
            }
            val amtLabel = "Rp %,d".format(java.util.Locale.forLanguageTag("id-ID"), amount.coerceAtLeast(0L))
            val notifType = when {
                isArisanCategory && status == "lunas" -> "arisan_lunas"
                isArisanCategory -> "arisan_belum"
                status == "lunas" -> "iuran_lunas"
                else -> "iuran_belum"
            }
            val notifTitle = when (notifType) {
                "arisan_lunas" -> "Arisan Lunas • ${member.name}"
                "arisan_belum" -> "Arisan Belum Lunas • ${member.name}"
                "iuran_lunas" -> "${category.name} Lunas • ${member.name}"
                else -> "${category.name} Belum Lunas • ${member.name}"
            }
            val notifBody = when (status) {
                "lunas" -> "Setoran ${category.name} ($period) sebesar $amtLabel untuk ${member.name} telah tercatat lunas oleh $recorderName."
                else -> "Status ${category.name} ($period) untuk ${member.name} diubah menjadi belum lunas."
            }
            batch.set(
                wsRef.collection("notifications").document(),
                buildNotificationPayload(
                    workspace = workspace,
                    notifType = notifType,
                    title = notifTitle,
                    body = notifBody,
                    targetMemberId = member.id,
                    targetMemberName = member.name,
                    targetUid = member.linkedUid,
                    amount = amount,
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, payRef.path)
            Result.failure(e)
        }
    }

    suspend fun addTransaction(
        workspace: Workspace,
        txType: String,
        categoryName: String,
        description: String,
        amount: Long,
        recordedByName: String,
        isLoan: Boolean = false,
    ): Result<Unit> {
        val wsRef = db.collection("workspaces").document(workspace.id)
        val docRef = wsRef.collection("transactions").document()
        return try {
            requireUserId()
            val cleanDesc = description.trim().take(200)
            val cleanCat = categoryName.trim().take(60)
            val cleanAmount = amount.coerceIn(1L, 1_000_000_000L)
            val looksLikeLoan = isLoan ||
                cleanDesc.contains("pinjam", ignoreCase = true) ||
                cleanDesc.contains("bon", ignoreCase = true)
            val batch = db.batch()
            batch.set(
                docRef,
                mapOf(
                    "ownerId" to workspace.ownerId,
                    "memberUids" to workspace.memberUids.ifEmpty { listOf(workspace.ownerId) },
                    "txType" to if (txType == "pengeluaran") "pengeluaran" else "pemasukan",
                    "categoryName" to cleanCat,
                    "description" to cleanDesc,
                    "amount" to cleanAmount,
                    "recordedByName" to recordedByName.trim().ifBlank { "Pengurus" }.take(80),
                    "dateLabel" to currentDateLabel(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (txType == "pengeluaran") {
                val amtLabel = "Rp %,d".format(java.util.Locale.forLanguageTag("id-ID"), cleanAmount)
                batch.set(
                    wsRef.collection("notifications").document(),
                    buildNotificationPayload(
                        workspace = workspace,
                        notifType = if (looksLikeLoan) "peminjaman" else "pengeluaran",
                        title = if (looksLikeLoan) "Peminjaman Dana • $cleanCat" else "Penggunaan Dana • $cleanCat",
                        body = "$cleanDesc ($amtLabel) dicatat oleh $recordedByName.",
                        amount = cleanAmount,
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun recordMemberLoan(
        workspace: Workspace,
        member: ArisanMember,
        categoryName: String,
        amount: Long,
        note: String,
        recordedByName: String,
    ): Result<Unit> {
        val wsRef = db.collection("workspaces").document(workspace.id)
        val loanRef = wsRef.collection("loans").document()
        val txRef = wsRef.collection("transactions").document()
        val cleanAmount = amount.coerceIn(1L, 1_000_000_000L)
        val cleanCat = categoryName.trim().take(60)
        val cleanNote = note.trim().take(200)
        val cleanRecorder = recordedByName.trim().ifBlank { "Pengurus" }.take(80)
        val dateLbl = currentDateLabel()
        val memberUidsList = workspace.memberUids.ifEmpty { listOf(workspace.ownerId) }
        val amtLabel = "Rp %,d".format(Locale.forLanguageTag("id-ID"), cleanAmount)

        return try {
            requireUserId()
            val batch = db.batch()
            val loanPayload = mapOf(
                "ownerId" to workspace.ownerId,
                "memberUids" to memberUidsList,
                "memberId" to member.id,
                "memberName" to member.name.trim().take(80),
                "categoryName" to cleanCat,
                "principalAmount" to cleanAmount,
                "returnedAmount" to 0L,
                "remainingAmount" to cleanAmount,
                "status" to "aktif",
                "note" to cleanNote.ifBlank { null },
                "dateLabel" to dateLbl,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            batch.set(loanRef, loanPayload)

            val txDesc = buildString {
                append("Pinjaman ${member.name}")
                if (cleanNote.isNotBlank()) append(" ($cleanNote)")
            }.take(200)
            batch.set(
                txRef,
                mapOf(
                    "ownerId" to workspace.ownerId,
                    "memberUids" to memberUidsList,
                    "txType" to "pengeluaran",
                    "categoryName" to cleanCat,
                    "description" to txDesc,
                    "amount" to cleanAmount,
                    "recordedByName" to cleanRecorder,
                    "dateLabel" to dateLbl,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            val notifBody = buildString {
                append("${member.name} meminjam $amtLabel dari $cleanCat")
                if (cleanNote.isNotBlank()) append(" ($cleanNote)")
                append(". Kekurangan yang harus dilunasi: $amtLabel.")
            }
            batch.set(
                wsRef.collection("notifications").document(),
                buildNotificationPayload(
                    workspace = workspace,
                    notifType = "peminjaman",
                    title = "Peminjaman Dana • ${member.name}",
                    body = notifBody,
                    targetMemberId = member.id,
                    targetMemberName = member.name,
                    targetUid = member.linkedUid,
                    amount = cleanAmount,
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, loanRef.path)
            Result.failure(e)
        }
    }

    suspend fun recordLoanRepayment(
        workspace: Workspace,
        loan: MemberLoan,
        repayAmount: Long,
        note: String,
        recordedByName: String,
        borrowerLinkedUid: String,
    ): Result<Unit> {
        val wsRef = db.collection("workspaces").document(workspace.id)
        val loanRef = wsRef.collection("loans").document(loan.id)
        val txRef = wsRef.collection("transactions").document()
        val maxPayable = loan.remainingAmount.coerceAtLeast(0L)
        if (maxPayable <= 0L) {
            return Result.failure(IllegalStateException("Pinjaman ini sudah lunas (nihil)."))
        }
        val cleanPay = repayAmount.coerceIn(1L, maxPayable)
        val newReturned = (loan.returnedAmount + cleanPay).coerceAtMost(loan.principalAmount)
        val newRemaining = (loan.principalAmount - newReturned).coerceAtLeast(0L)
        val newStatus = if (newRemaining == 0L) "lunas" else "aktif"
        val cleanNote = note.trim().take(200)
        val cleanRecorder = recordedByName.trim().ifBlank { "Pengurus" }.take(80)
        val dateLbl = currentDateLabel()
        val memberUidsList = workspace.memberUids.ifEmpty { listOf(workspace.ownerId) }
        val payLabel = "Rp %,d".format(Locale.forLanguageTag("id-ID"), cleanPay)
        val remLabel = "Rp %,d".format(Locale.forLanguageTag("id-ID"), newRemaining)

        return try {
            requireUserId()
            val batch = db.batch()
            val updates = mutableMapOf<String, Any>(
                "memberUids" to memberUidsList,
                "returnedAmount" to newReturned,
                "remainingAmount" to newRemaining,
                "status" to newStatus,
                "lastReturnDateLabel" to dateLbl,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanNote.isNotBlank()) updates["note"] = cleanNote
            batch.update(loanRef, updates)

            val txDesc = buildString {
                append("Pengembalian pinjaman ${loan.memberName}")
                if (cleanNote.isNotBlank()) append(" ($cleanNote)")
            }.take(200)
            batch.set(
                txRef,
                mapOf(
                    "ownerId" to workspace.ownerId,
                    "memberUids" to memberUidsList,
                    "txType" to "pemasukan",
                    "categoryName" to loan.categoryName,
                    "description" to txDesc,
                    "amount" to cleanPay,
                    "recordedByName" to cleanRecorder,
                    "dateLabel" to dateLbl,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            val notifTitle = if (newRemaining == 0L) {
                "Pinjaman Lunas (Nihil) • ${loan.memberName}"
            } else {
                "Pengembalian Pinjaman • ${loan.memberName}"
            }
            val notifBody = if (newRemaining == 0L) {
                "Pengembalian $payLabel untuk ${loan.memberName} (${loan.categoryName}) diterima oleh $cleanRecorder. Kekurangan: Nihil (Lunas)."
            } else {
                "Pengembalian $payLabel untuk ${loan.memberName} (${loan.categoryName}) diterima. Kekurangan yang harus dilunasi: $remLabel."
            }
            batch.set(
                wsRef.collection("notifications").document(),
                buildNotificationPayload(
                    workspace = workspace,
                    notifType = "pengembalian",
                    title = notifTitle,
                    body = notifBody,
                    targetMemberId = loan.memberId,
                    targetMemberName = loan.memberName,
                    targetUid = borrowerLinkedUid,
                    amount = newRemaining,
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, loanRef.path)
            Result.failure(e)
        }
    }

    // --- MUTATIONS: ANNOUNCEMENTS, GALLERY, CUSTOM MENUS ---
    suspend fun addAnnouncement(
        workspace: Workspace,
        title: String,
        body: String,
        priority: String,
        authorName: String,
    ): Result<Unit> {
        val docRef = db.collection("workspaces").document(workspace.id).collection("announcements").document()
        return try {
            requireUserId()
            docRef.set(
                mapOf(
                    "ownerId" to workspace.ownerId,
                    "memberUids" to workspace.memberUids.ifEmpty { listOf(workspace.ownerId) },
                    "title" to title.trim().take(120),
                    "body" to body.trim().take(1000),
                    "priority" to if (priority == "penting") "penting" else "info",
                    "authorName" to authorName.trim().ifBlank { "Pengurus" }.take(80),
                    "dateLabel" to currentDateLabel(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun addCustomMenu(
        workspace: Workspace,
        title: String,
        subtitle: String,
        content: String,
        iconKey: String,
        menuType: String,
    ): Result<Unit> {
        val docRef = db.collection("workspaces").document(workspace.id).collection("custom_menus").document()
        return try {
            requireUserId()
            docRef.set(
                mapOf(
                    "ownerId" to workspace.ownerId,
                    "memberUids" to workspace.memberUids.ifEmpty { listOf(workspace.ownerId) },
                    "title" to title.trim().take(60),
                    "subtitle" to subtitle.trim().take(140),
                    "content" to content.trim().take(1500),
                    "iconKey" to iconKey.trim().take(40),
                    "menuType" to menuType,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- DIRECT CHAT (Member <-> Pengurus) ---
    fun observeChatThreads(workspaceId: String, uid: String, isOwner: Boolean): Flow<List<ChatThread>> = flow {
        val path = "workspaces/$workspaceId/chat_threads"
        val filterField = if (isOwner) "ownerId" else "memberUid"
        emitAll(
            db.collection(path)
                .whereEqualTo(filterField, uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .guardListErrors(uid, path)
        )
    }

    fun observeChatMessages(
        workspaceId: String,
        threadId: String,
        uid: String,
        isOwner: Boolean,
    ): Flow<List<ChatMessage>> = flow {
        val path = "workspaces/$workspaceId/chat_threads/$threadId/messages"
        val filterField = if (isOwner) "ownerId" else "memberUid"
        emitAll(
            db.collection(path)
                .whereEqualTo(filterField, uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: 0L }
                }
                .guardListErrors(uid, path)
        )
    }

    suspend fun sendChatMessage(
        workspace: Workspace,
        threadMemberUid: String,
        threadMemberName: String,
        senderName: String,
        senderRole: String,
        text: String,
        existingThread: ChatThread? = null,
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanText = text.trim().take(1000)
        if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Pesan tidak boleh kosong."))
        val threadRef = db.collection("workspaces").document(workspace.id)
            .collection("chat_threads").document(threadMemberUid)
        val msgRef = threadRef.collection("messages").document()
        return try {
            val preview = cleanText.take(300)
            if (existingThread != null) {
                threadRef.update(
                    mapOf(
                        "memberName" to threadMemberName.trim().ifBlank { "Anggota" }.take(80),
                        "lastMessage" to preview,
                        "unreadForAdmin" to if (senderRole == "anggota") (existingThread.unreadForAdmin + 1L).coerceAtMost(9999L) else 0L,
                        "unreadForMember" to if (senderRole == "pengurus") (existingThread.unreadForMember + 1L).coerceAtMost(9999L) else 0L,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                threadRef.set(
                    mapOf(
                        "memberUid" to threadMemberUid,
                        "ownerId" to workspace.ownerId,
                        "memberName" to threadMemberName.trim().ifBlank { "Anggota" }.take(80),
                        "lastMessage" to preview,
                        "unreadForAdmin" to if (senderRole == "anggota") 1L else 0L,
                        "unreadForMember" to if (senderRole == "pengurus") 1L else 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            msgRef.set(
                mapOf(
                    "memberUid" to threadMemberUid,
                    "ownerId" to workspace.ownerId,
                    "senderUid" to uid,
                    "senderName" to senderName.trim().ifBlank { "Pengguna" }.take(80),
                    "senderRole" to if (senderRole == "pengurus") "pengurus" else "anggota",
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, msgRef.path)
            Result.failure(e)
        }
    }

    companion object {
        @Volatile
        private var configured = false

        fun provideFirestoreInstance(context: Context): FirebaseFirestore {
            val dbId = context.getString(R.string.firestore_database_id)
            val instance = FirebaseFirestore.getInstance(dbId)
            if (!configured) {
                synchronized(this) {
                    if (!configured) {
                        try {
                            instance.firestoreSettings = FirebaseFirestoreSettings.Builder()
                                .setLocalCacheSettings(
                                    PersistentCacheSettings.newBuilder().build()
                                )
                                .build()
                        } catch (_: Exception) {
                            // Already initialized before settings call
                        }
                        configured = true
                    }
                }
            }
            return instance
        }
    }
}
