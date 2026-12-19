package com.example.data.repository

import com.example.data.model.CommentLikeRecord
import com.example.data.model.FavoriteRecord
import com.example.data.model.LiveStream
import com.example.data.model.VideoComment
import com.example.data.model.VideoItem
import com.example.data.model.VideoLikeRecord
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

class VideoRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun observePublicFeed(): Flow<List<VideoItem>> = flow {
        val uid = requireUserId()
        val path = "videos"
        emitAll(
            db.collection("videos")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VideoItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    fun observeMyVideos(userId: String): Flow<List<VideoItem>> = flow {
        val uid = requireUserId()
        val path = "videos"
        emitAll(
            db.collection("videos")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VideoItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    fun observeMyVideoLikes(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "video_likes"
        emitAll(
            db.collection("video_likes")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VideoLikeRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.videoId }
                        .toSet()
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

    fun observeMyFavorites(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "favorites"
        emitAll(
            db.collection("favorites")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FavoriteRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.videoId }
                        .toSet()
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

    fun observeComments(videoId: String): Flow<List<VideoComment>> = flow {
        val uid = requireUserId()
        val path = "videos/$videoId/comments"
        emitAll(
            db.collection("videos").document(videoId).collection("comments")
                .whereEqualTo("status", "active")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VideoComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: 0L }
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

    fun observeMyCommentLikes(userId: String): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "comment_likes"
        emitAll(
            db.collection("comment_likes")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CommentLikeRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.commentId }
                        .toSet()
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

    fun observeActiveLives(): Flow<List<LiveStream>> = flow {
        val uid = requireUserId()
        val path = "live_streams"
        emitAll(
            db.collection("live_streams")
                .whereEqualTo("streamStatus", "live")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LiveStream::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun publishVideo(
        authorUsername: String,
        authorAvatarUrl: String?,
        videoUrl: String,
        thumbnailKey: String,
        caption: String,
        hasSound: Boolean,
        visibility: String
    ): Result<String> {
        val docRef = db.collection("videos").document()
        return try {
            val uid = requireUserId()
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "authorUsername" to authorUsername,
                "authorAvatarUrl" to authorAvatarUrl,
                "videoUrl" to videoUrl.take(1000),
                "thumbnailKey" to thumbnailKey.take(500),
                "caption" to caption.trim().take(300),
                "hasSound" to hasSound,
                "visibility" to if (visibility == "followers_only") "followers_only" else "public",
                "viewsCount" to 0L,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "sharesCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun seedStarterClips(
        packageName: String,
        authorUsername: String,
        authorAvatarUrl: String?
    ): Result<Unit> {
        val clip1 = publishVideo(
            authorUsername = authorUsername,
            authorAvatarUrl = authorAvatarUrl,
            videoUrl = "android.resource://$packageName/raw/clip_neon_dance",
            thumbnailKey = "neon_dance",
            caption = "Neon Street Flow ✨ #dance #malde",
            hasSound = true,
            visibility = "public"
        )
        if (clip1.isFailure) return Result.failure(clip1.exceptionOrNull()!!)
        val clip2 = publishVideo(
            authorUsername = authorUsername,
            authorAvatarUrl = authorAvatarUrl,
            videoUrl = "android.resource://$packageName/raw/clip_urban_night",
            thumbnailKey = "urban_night",
            caption = "Twilight Skyline (Silencieux) 🌆",
            hasSound = false,
            visibility = "public"
        )
        return clip2.map { Unit }
    }

    suspend fun incrementVideoView(videoId: String): Result<Unit> {
        val videoRef = db.collection("videos").document(videoId)
        return try {
            requireUserId()
            db.runTransaction { tx ->
                val snap = tx.get(videoRef)
                if (!snap.exists()) return@runTransaction null
                val current = snap.getLong("viewsCount") ?: 0L
                tx.update(
                    videoRef,
                    mapOf(
                        "viewsCount" to current + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, videoRef.path)
            Result.failure(e)
        }
    }

    suspend fun likeVideoUnique(senderUsername: String, video: VideoItem): Result<Boolean> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val likeRef = db.collection("video_likes").document("${uid}_${video.id}")
        val videoRef = db.collection("videos").document(video.id)
        val creatorRef = db.collection("users").document(video.userId)
        val notifRef = db.collection("notifications").document()

        return try {
            val likedNow = db.runTransaction { tx ->
                if (tx.get(likeRef).exists()) {
                    return@runTransaction false
                }
                val videoSnap = tx.get(videoRef)
                val creatorSnap = tx.get(creatorRef)
                val currentLikes = videoSnap.getLong("likesCount") ?: 0L
                val creatorTotalLikes = creatorSnap.getLong("totalLikesCount") ?: 0L

                tx.set(
                    likeRef,
                    mapOf(
                        "userId" to uid,
                        "videoId" to video.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    videoRef,
                    mapOf(
                        "likesCount" to currentLikes + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (creatorSnap.exists()) {
                    tx.update(
                        creatorRef,
                        mapOf(
                            "totalLikesCount" to creatorTotalLikes + 1L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                if (video.userId != uid) {
                    tx.set(
                        notifRef,
                        mapOf(
                            "recipientId" to video.userId,
                            "senderId" to uid,
                            "senderUsername" to senderUsername,
                            "type" to "like",
                            "videoId" to video.id,
                            "readFlag" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                true
            }.await()
            Result.success(likedNow)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, likeRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleFavorite(videoId: String, currentlyFavorited: Boolean): Result<Boolean> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val favRef = db.collection("favorites").document("${uid}_${videoId}")
        return try {
            if (currentlyFavorited) {
                favRef.delete().await()
                Result.success(false)
            } else {
                favRef.set(
                    mapOf(
                        "userId" to uid,
                        "videoId" to videoId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, favRef.path)
            Result.failure(e)
        }
    }

    suspend fun addComment(
        authorUsername: String,
        authorAvatarUrl: String?,
        video: VideoItem,
        content: String
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val clean = content.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Empty comment"))
        val videoRef = db.collection("videos").document(video.id)
        val commentRef = videoRef.collection("comments").document()
        val notifRef = db.collection("notifications").document()

        return try {
            db.runTransaction { tx ->
                val videoSnap = tx.get(videoRef)
                val currentComments = videoSnap.getLong("commentsCount") ?: 0L
                val payload = mutableMapOf<String, Any?>(
                    "videoId" to video.id,
                    "userId" to uid,
                    "authorUsername" to authorUsername,
                    "authorAvatarUrl" to authorAvatarUrl,
                    "content" to clean.take(500),
                    "likesCount" to 0L,
                    "status" to "active",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>

                tx.set(commentRef, payload)
                tx.update(
                    videoRef,
                    mapOf(
                        "commentsCount" to currentComments + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (video.userId != uid) {
                    tx.set(
                        notifRef,
                        mapOf(
                            "recipientId" to video.userId,
                            "senderId" to uid,
                            "senderUsername" to authorUsername,
                            "type" to "comment",
                            "videoId" to video.id,
                            "commentId" to commentRef.id,
                            "readFlag" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, commentRef.path)
            Result.failure(e)
        }
    }

    suspend fun likeCommentUnique(
        senderUsername: String,
        comment: VideoComment
    ): Result<Boolean> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val likeRef = db.collection("comment_likes").document("${uid}_${comment.id}")
        val commentRef = db.collection("videos").document(comment.videoId)
            .collection("comments").document(comment.id)
        val notifRef = db.collection("notifications").document()

        return try {
            val likedNow = db.runTransaction { tx ->
                if (tx.get(likeRef).exists()) return@runTransaction false
                val snap = tx.get(commentRef)
                val current = snap.getLong("likesCount") ?: 0L
                tx.set(
                    likeRef,
                    mapOf(
                        "userId" to uid,
                        "videoId" to comment.videoId,
                        "commentId" to comment.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    commentRef,
                    mapOf(
                        "likesCount" to current + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (comment.userId != uid) {
                    tx.set(
                        notifRef,
                        mapOf(
                            "recipientId" to comment.userId,
                            "senderId" to uid,
                            "senderUsername" to senderUsername,
                            "type" to "comment_like",
                            "videoId" to comment.videoId,
                            "commentId" to comment.id,
                            "readFlag" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                true
            }.await()
            Result.success(likedNow)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, likeRef.path)
            Result.failure(e)
        }
    }

    suspend fun incrementShareCount(videoId: String): Result<Unit> {
        val videoRef = db.collection("videos").document(videoId)
        return try {
            requireUserId()
            db.runTransaction { tx ->
                val snap = tx.get(videoRef)
                if (!snap.exists()) return@runTransaction null
                val current = snap.getLong("sharesCount") ?: 0L
                tx.update(
                    videoRef,
                    mapOf(
                        "sharesCount" to current + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, videoRef.path)
            Result.failure(e)
        }
    }

    suspend fun startLiveStream(hostUsername: String, title: String): Result<String> {
        val streamRef = db.collection("live_streams").document()
        return try {
            val uid = requireUserId()
            streamRef.set(
                mapOf(
                    "hostId" to uid,
                    "hostUsername" to hostUsername,
                    "title" to title.trim().ifBlank { "Live MALDE" }.take(120),
                    "streamStatus" to "live",
                    "viewerCount" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(streamRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, streamRef.path)
            Result.failure(e)
        }
    }

    suspend fun endLiveStream(streamId: String): Result<Unit> {
        val ref = db.collection("live_streams").document(streamId)
        return try {
            requireUserId()
            ref.update(
                mapOf(
                    "streamStatus" to "ended",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }
}
