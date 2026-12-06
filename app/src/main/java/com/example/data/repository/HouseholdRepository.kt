package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.HouseholdFs
import com.example.data.firebase.HouseholdMemberFs
import com.example.data.firebase.OperationType
import com.example.data.firebase.UserProfileFs
import com.example.data.firebase.handleFirestoreError
import com.example.data.firebase.toDomain
import com.example.data.firebase.unwrapFirestoreException
import com.example.data.local.BaytiDatabase
import com.example.data.local.HouseholdEntity
import com.example.data.local.HouseholdMemberEntity
import com.example.domain.model.Household
import com.example.domain.model.HouseholdMember
import com.example.domain.model.HouseholdRole
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.UUID

class HouseholdRepository(
    private val db: FirebaseFirestore,
    private val localDb: BaytiDatabase,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context, localDb: BaytiDatabase) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localDb = localDb,
    )

    private val dao = localDb.dao()

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun currentDisplayName(): String =
        auth.currentUser?.displayName?.takeIf { it.isNotBlank() }?.take(100)
            ?: auth.currentUser?.email?.substringBefore("@")?.take(100)
            ?: "Member"

    private fun generateInviteCode(): String {
        val raw = UUID.randomUUID().toString().replace("-", "").uppercase(Locale.ROOT)
        return "BT${raw.take(6)}"
    }

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)

    fun observeLocalHouseholds(): Flow<List<Household>> =
        dao.observeHouseholds().map { list -> list.map { it.toDomain() } }

    fun observeLocalMembers(householdId: String): Flow<List<HouseholdMember>> =
        dao.observeMembers(householdId).map { list -> list.map { it.toDomain() } }

    fun observeCloudHouseholds(userId: String): Flow<List<Household>> {
        val path = "households"
        return db.collection(path)
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(HouseholdFs::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .onEach { fsList ->
                dao.upsertHouseholds(fsList.map { it.toEntity() })
            }
            .map { fsList -> fsList.map { it.toEntity().toDomain() } }
            .catch { error ->
                val fsErr = error.unwrapFirestoreException()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    fun observeCloudMembers(householdId: String, userId: String): Flow<List<HouseholdMember>> {
        val path = "households/$householdId/members"
        return db.collection("households").document(householdId).collection("members")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(HouseholdMemberFs::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .onEach { fsList ->
                dao.upsertMembers(fsList.map { it.toEntity() })
            }
            .map { fsList -> fsList.map { it.toEntity().toDomain() } }
            .catch { error ->
                val fsErr = error.unwrapFirestoreException()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    /**
     * Ensures the authenticated user has a profile document and at least one personal household.
     * Always creates a deterministic ID `hh_<uid>` on first login to prevent duplicates.
     */
    suspend fun ensureUserAndDefaultHousehold(
        defaultName: String,
        language: String,
        themeMode: String,
        currency: String,
        safetyDays: Int,
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val personalHhId = sanitizeId("hh_$uid")
        val now = System.currentTimeMillis()
        val displayName = currentDisplayName()
        val email = auth.currentUser?.email?.take(160)

        return try {
            val userRef = db.collection("users").document(uid)
            val existingUserSnap = userRef.get().await()
            val existingProfile = if (existingUserSnap.exists()) {
                existingUserSnap.toObject(UserProfileFs::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null

            val targetHhId = existingProfile?.activeHouseholdId?.takeIf { it.isNotBlank() } ?: personalHhId

            // Ensure personal household exists if targeting it
            val hhRef = db.collection("households").document(targetHhId)
            val hhSnap = try { hhRef.get().await() } catch (_: Exception) { null }
            val resolvedHhId = if (hhSnap != null && hhSnap.exists()) {
                val fs = hhSnap.toObject(HouseholdFs::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (fs != null) dao.upsertHousehold(fs.toEntity())
                targetHhId
            } else {
                createHouseholdInternal(
                    householdId = personalHhId,
                    name = defaultName.ifBlank { "بيتي" }.take(100),
                    currency = currency.ifBlank { "SAR" }.take(8),
                    uid = uid,
                    displayName = displayName,
                    now = now,
                )
                personalHhId
            }

            if (existingProfile == null) {
                val profilePayload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "activeHouseholdId" to resolvedHhId,
                    "language" to if (language == "en") "en" else "ar",
                    "themeMode" to themeMode,
                    "currency" to currency.ifBlank { "SAR" }.take(8),
                    "defaultSafetyDays" to safetyDays.coerceIn(0, 365).toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                userRef.set(profilePayload).await()
            } else if (existingProfile.activeHouseholdId != resolvedHhId) {
                userRef.update(
                    mapOf(
                        "activeHouseholdId" to resolvedHhId,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            Result.success(resolvedHhId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            // Still ensure local offline personal household row exists so user can work offline
            dao.upsertHousehold(
                HouseholdEntity(
                    id = personalHhId,
                    ownerId = uid,
                    name = defaultName.ifBlank { "بيتي" },
                    inviteCode = generateInviteCode(),
                    memberUidsCsv = uid,
                    currency = currency.ifBlank { "SAR" },
                    createdEpochMs = now,
                    updatedEpochMs = now,
                )
            )
            Result.failure(e)
        }
    }

    private suspend fun createHouseholdInternal(
        householdId: String,
        name: String,
        currency: String,
        uid: String,
        displayName: String,
        now: Long,
    ): Household {
        val code = generateInviteCode()
        val hhRef = db.collection("households").document(householdId)
        val hhPayload = mapOf(
            "ownerId" to uid,
            "name" to name.trim().take(120),
            "inviteCode" to code,
            "memberUids" to listOf(uid),
            "currency" to currency.trim().take(8),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        hhRef.set(hhPayload).await()

        // Create exact-match invite lookup doc (no PII)
        val invitePayload = mapOf(
            "householdId" to householdId,
            "ownerId" to uid,
            "householdName" to name.trim().take(120),
            "active" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        db.collection("invite_codes").document(code).set(invitePayload).await()

        // Create owner membership doc
        val memberPayload = mapOf(
            "householdId" to householdId,
            "userId" to uid,
            "displayName" to displayName.take(120),
            "role" to HouseholdRole.OWNER.name,
            "memberUids" to listOf(uid),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        hhRef.collection("members").document(uid).set(memberPayload).await()

        val entity = HouseholdEntity(
            id = householdId,
            ownerId = uid,
            name = name.trim().take(120),
            inviteCode = code,
            memberUidsCsv = uid,
            currency = currency.trim().take(8),
            createdEpochMs = now,
            updatedEpochMs = now,
        )
        dao.upsertHousehold(entity)
        dao.upsertMembers(
            listOf(
                HouseholdMemberEntity(
                    id = "${householdId}_$uid",
                    householdId = householdId,
                    userId = uid,
                    displayName = displayName,
                    role = HouseholdRole.OWNER.name,
                    joinedEpochMs = now,
                )
            )
        )
        return entity.toDomain()
    }

    suspend fun createHousehold(name: String, currency: String): Result<Household> {
        val cleanName = name.trim().take(120)
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Household name is required."))
        val hhId = "hh_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        return try {
            val uid = requireUserId()
            val hh = createHouseholdInternal(hhId, cleanName, currency.ifBlank { "SAR" }, uid, currentDisplayName(), System.currentTimeMillis())
            updateActiveHouseholdOnProfile(uid, hh.id)
            Result.success(hh)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "households/$hhId")
            Result.failure(e)
        }
    }

    suspend fun renameHousehold(household: Household, newName: String): Result<Unit> {
        val clean = newName.trim().take(120)
        if (clean.isBlank()) return Result.failure(IllegalArgumentException("Name is required."))
        val path = "households/${household.id}"
        return try {
            val uid = requireUserId()
            check(household.ownerId == uid) { "Only household owner can rename." }
            db.collection("households").document(household.id).update(
                mapOf("name" to clean, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            if (household.inviteCode.isNotBlank()) {
                try {
                    db.collection("invite_codes").document(household.inviteCode).update(
                        mapOf("householdName" to clean, "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                } catch (_: Exception) { /* invite doc optional if old */ }
            }
            dao.upsertHousehold(
                HouseholdEntity(
                    id = household.id,
                    ownerId = household.ownerId,
                    name = clean,
                    inviteCode = household.inviteCode,
                    memberUidsCsv = household.memberUids.joinToString(","),
                    currency = household.currency,
                    createdEpochMs = household.createdEpochMs,
                    updatedEpochMs = System.currentTimeMillis(),
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinHouseholdByCode(rawCode: String): Result<String> {
        val code = rawCode.trim().uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9_\\-]"), "")
        if (code.length < 4 || code.length > 24) {
            return Result.failure(IllegalArgumentException("Invalid invite code."))
        }
        return try {
            val uid = requireUserId()
            val inviteSnap = db.collection("invite_codes").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalStateException("Invite code not found or inactive."))
            }
            val householdId = inviteSnap.getString("householdId")
                ?: return Result.failure(IllegalStateException("Malformed invite code."))
            val active = inviteSnap.getBoolean("active") ?: false
            if (!active) return Result.failure(IllegalStateException("This invite code is disabled."))

            val hhRef = db.collection("households").document(householdId)
            // Append current user via arrayUnion (enforced by Firestore Join Action rule)
            hhRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            val updatedHh = hhRef.get().await()
                .toObject(HouseholdFs::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val allMembers = (updatedHh?.memberUids ?: listOf(uid)).distinct()

            // Create self membership document with MEMBER role (prevents privilege escalation)
            val memberPayload = mapOf(
                "householdId" to householdId,
                "userId" to uid,
                "displayName" to currentDisplayName(),
                "role" to HouseholdRole.MEMBER.name,
                "memberUids" to allMembers,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            hhRef.collection("members").document(uid).set(memberPayload).await()
            if (updatedHh != null) dao.upsertHousehold(updatedHh.toEntity())
            updateActiveHouseholdOnProfile(uid, householdId)
            Result.success(householdId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "invite_codes/$code")
            Result.failure(e)
        }
    }

    /**
     * Owner calls this after a new member joins to propagate updated memberUids to existing subcollection documents
     * so flat, get()-free allow list security rules immediately reveal the full shared household history.
     */
    suspend fun syncMemberAccessAcrossHousehold(household: Household): Result<Int> {
        return try {
            val uid = requireUserId()
            check(household.ownerId == uid) { "Only the owner can propagate member access." }
            val hhRef = db.collection("households").document(household.id)
            val subCollections = listOf("members", "products", "packages", "batches", "transactions", "shopping", "meta", "messages")
            var updatedCount = 0
            for (sub in subCollections) {
                val snap = hhRef.collection(sub)
                    .whereArrayContains("memberUids", uid)
                    .get()
                    .await()
                val chunks = snap.documents.chunked(400)
                for (chunk in chunks) {
                    val batch = db.batch()
                    chunk.forEach { doc ->
                        batch.update(
                            doc.reference,
                            mapOf(
                                "memberUids" to household.memberUids,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                        updatedCount++
                    }
                    batch.commit().await()
                }
            }
            Result.success(updatedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "households/${household.id}")
            Result.failure(e)
        }
    }

    suspend fun updateMemberRole(household: Household, memberUserId: String, newRole: HouseholdRole): Result<Unit> {
        val path = "households/${household.id}/members/$memberUserId"
        return try {
            val uid = requireUserId()
            check(household.ownerId == uid) { "Only owner can update member roles." }
            db.collection("households").document(household.id)
                .collection("members").document(memberUserId)
                .update(
                    mapOf(
                        "role" to newRole.name,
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

    suspend fun updateUserPreferencesInCloud(
        language: String,
        themeMode: String,
        currency: String,
        safetyDays: Int,
        activeHouseholdId: String,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "language" to if (language == "en") "en" else "ar",
                    "themeMode" to themeMode,
                    "currency" to currency.take(8),
                    "defaultSafetyDays" to safetyDays.coerceIn(0, 365).toLong(),
                    "activeHouseholdId" to activeHouseholdId,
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

    private suspend fun updateActiveHouseholdOnProfile(uid: String, householdId: String) {
        try {
            db.collection("users").document(uid).update(
                mapOf(
                    "activeHouseholdId" to householdId,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
        }
    }

    suspend fun deleteHousehold(household: Household): Result<Unit> {
        val path = "households/${household.id}"
        return try {
            val uid = requireUserId()
            check(household.ownerId == uid) { "Only household owner can delete the household." }
            val hhRef = db.collection("households").document(household.id)
            val subs = listOf("products", "packages", "batches", "transactions", "shopping", "meta", "messages", "members")
            for (sub in subs) {
                val docs = hhRef.collection(sub).whereArrayContains("memberUids", uid).get().await().documents
                docs.chunked(400).forEach { chunk ->
                    val b = db.batch()
                    chunk.forEach { b.delete(it.reference) }
                    b.commit().await()
                }
            }
            if (household.inviteCode.isNotBlank()) {
                try { db.collection("invite_codes").document(household.inviteCode).delete().await() } catch (_: Exception) {}
            }
            hhRef.delete().await()
            dao.clearProducts(household.id)
            dao.clearPackages(household.id)
            dao.clearBatches(household.id)
            dao.clearTransactions(household.id)
            dao.clearShoppingItems(household.id)
            dao.clearMeta(household.id)
            dao.clearMessages(household.id)
            dao.clearMembers(household.id)
            dao.deleteHousehold(household.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteUserProfileAndData(ownedHouseholds: List<Household>): Result<Unit> {
        return try {
            val uid = requireUserId()
            ownedHouseholds.filter { it.ownerId == uid }.forEach { hh ->
                deleteHousehold(hh)
            }
            db.collection("users").document(uid).delete().await()
            localDb.clearAllUserData()
            auth.currentUser?.delete()?.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }
}
