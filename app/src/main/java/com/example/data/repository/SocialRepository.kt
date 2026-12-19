package com.example.data.repository

import com.example.data.model.AppNotification
import com.example.data.model.BlockedUserRecord
import com.example.data.model.FollowRecord
import com.example.data.model.UserProfile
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
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SocialRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val root = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid && root is Exception) {
                        handleFirestoreError(root, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeActiveUsers(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            db.collection("users")
                .whereEqualTo("accountBlocked", false)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val root = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid && root is Exception) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyFollows(userId: String): Flow<List<FollowRecord>> = flow {
        val uid = requireUserId()
        val path = "follows"
        emitAll(
            db.collection("follows")
                .whereEqualTo("followerId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FollowRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val root = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid && root is Exception) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBlockedUsers(userId: String): Flow<List<BlockedUserRecord>> = flow {
        val uid = requireUserId()
        val path = "blocked_users"
        emitAll(
            db.collection("blocked_users")
                .whereEqualTo("blockerId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(BlockedUserRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val root = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid && root is Exception) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        val path = "notifications"
        emitAll(
            db.collection("notifications")
                .whereEqualTo("recipientId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val root = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid && root is Exception) {
                        handleFirestoreError(root, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun registerUserProfile(
        email: String,
        username: String,
        preferredLanguage: String,
        avatarUrl: String? = null
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val trimmed = username.trim()
        val lower = trimmed.lowercase()
        if (!lower.matches(Regex("^[a-z0-9_]{3,30}$"))) {
            return Result.failure(IllegalArgumentException("INVALID_USERNAME"))
        }

        val userRef = db.collection("users").document(uid)
        val privateRef = userRef.collection("private").document("info")
        val usernameRef = db.collection("usernames").document(lower)

        return try {
            db.runTransaction { tx ->
                val existingUsername = tx.get(usernameRef)
                if (existingUsername.exists()) {
                    throw IllegalStateException("USERNAME_TAKEN")
                }
                tx.set(
                    usernameRef,
                    mapOf(
                        "userId" to uid,
                        "username" to trimmed,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                val profilePayload = mutableMapOf<String, Any?>(
                    "username" to trimmed,
                    "usernameLower" to lower,
                    "avatarUrl" to avatarUrl,
                    "preferredLanguage" to preferredLanguage,
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "totalLikesCount" to 0L,
                    "reportsCount" to 0L,
                    "accountBlocked" to false,
                    "publicAccount" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                tx.set(userRef, profilePayload)

                tx.set(
                    privateRef,
                    mapOf(
                        "email" to email.ifBlank { "$lower@malde.app" },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateLanguage(languageCode: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "preferredLanguage" to languageCode,
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun updateAvatar(avatarUrl: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "avatarUrl" to avatarUrl.take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun updateStatusVideo(statusVideoUrl: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "statusVideoUrl" to statusVideoUrl.take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun updatePublicAccount(publicAccount: Boolean): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "publicAccount" to publicAccount,
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun followUserUnique(
        followerUsername: String,
        targetUser: UserProfile
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (uid == targetUser.id || targetUser.id.isBlank()) {
            return Result.failure(IllegalArgumentException("Cannot follow self"))
        }
        val followId = "${uid}_${targetUser.id}"
        val followRef = db.collection("follows").document(followId)
        val followerRef = db.collection("users").document(uid)
        val targetRef = db.collection("users").document(targetUser.id)
        val notifRef = db.collection("notifications").document()

        return try {
            db.runTransaction { tx ->
                val existingFollow = tx.get(followRef)
                if (existingFollow.exists()) {
                    // Uniqueness guaranteed: already following
                    return@runTransaction null
                }
                val followerSnap = tx.get(followerRef)
                val targetSnap = tx.get(targetRef)
                val currentFollowing = followerSnap.getLong("followingCount") ?: 0L
                val currentFollowers = targetSnap.getLong("followersCount") ?: 0L

                tx.set(
                    followRef,
                    mapOf(
                        "followerId" to uid,
                        "followingId" to targetUser.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    followerRef,
                    mapOf(
                        "followingCount" to currentFollowing + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    targetRef,
                    mapOf(
                        "followersCount" to currentFollowers + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    notifRef,
                    mapOf(
                        "recipientId" to targetUser.id,
                        "senderId" to uid,
                        "senderUsername" to followerUsername,
                        "type" to "follow",
                        "readFlag" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, followRef.path)
            Result.failure(e)
        }
    }

    suspend fun unfollowUser(targetUserId: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val followRef = db.collection("follows").document("${uid}_${targetUserId}")
        val followerRef = db.collection("users").document(uid)
        val targetRef = db.collection("users").document(targetUserId)

        return try {
            db.runTransaction { tx ->
                val existingFollow = tx.get(followRef)
                if (!existingFollow.exists()) return@runTransaction null
                val followerSnap = tx.get(followerRef)
                val targetSnap = tx.get(targetRef)
                val currentFollowing = (followerSnap.getLong("followingCount") ?: 0L).coerceAtLeast(1L)
                val currentFollowers = (targetSnap.getLong("followersCount") ?: 0L).coerceAtLeast(1L)

                tx.delete(followRef)
                tx.update(
                    followerRef,
                    mapOf(
                        "followingCount" to currentFollowing - 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    targetRef,
                    mapOf(
                        "followersCount" to currentFollowers - 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, followRef.path)
            Result.failure(e)
        }
    }

    suspend fun blockUser(targetUser: UserProfile): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (uid == targetUser.id) return Result.failure(IllegalArgumentException("Cannot block self"))
        val blockRef = db.collection("blocked_users").document("${uid}_${targetUser.id}")
        return try {
            blockRef.set(
                mapOf(
                    "blockerId" to uid,
                    "blockedId" to targetUser.id,
                    "blockedUsername" to targetUser.username,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, blockRef.path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(blockedId: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val blockRef = db.collection("blocked_users").document("${uid}_${blockedId}")
        return try {
            blockRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, blockRef.path)
            Result.failure(e)
        }
    }

    suspend fun reportUser(targetUser: UserProfile, reason: String): Result<Boolean> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (uid == targetUser.id) return Result.failure(IllegalArgumentException("Cannot report self"))
        val cleanReason = reason.trim().ifBlank { "Inappropriate behavior" }.take(300)
        val reportRef = db.collection("reports").document("${uid}_${targetUser.id}")
        val targetRef = db.collection("users").document(targetUser.id)

        return try {
            val autoBlocked = db.runTransaction { tx ->
                val existingReport = tx.get(reportRef)
                if (existingReport.exists()) {
                    return@runTransaction targetUser.accountBlocked
                }
                val targetSnap = tx.get(targetRef)
                val currentReports = targetSnap.getLong("reportsCount") ?: 0L
                val alreadyBlocked = targetSnap.getBoolean("accountBlocked") ?: false
                val newReports = currentReports + 1L
                val nowBlocked = alreadyBlocked || newReports >= 100L

                tx.set(
                    reportRef,
                    mapOf(
                        "reporterId" to uid,
                        "reportedUserId" to targetUser.id,
                        "reason" to cleanReason,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    targetRef,
                    mapOf(
                        "reportsCount" to newReports,
                        "accountBlocked" to nowBlocked,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                nowBlocked
            }.await()
            Result.success(autoBlocked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, reportRef.path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        val ref = db.collection("notifications").document(notifId)
        return try {
            requireUserId()
            ref.update(mapOf("readFlag" to true)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }
}
