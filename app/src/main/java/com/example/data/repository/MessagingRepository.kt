package com.example.data.repository

import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.ConversationMember
import com.example.data.model.UserProfile
import com.example.data.model.VideoItem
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

class MessagingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    companion object {
        const val MAX_GROUP_MEMBERS = 2000
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun observeMyConversations(userId: String): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        val path = "members"
        emitAll(
            db.collectionGroup("members")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { memberSnap ->
                    val memberships = memberSnap.toObjects(
                        ConversationMember::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    memberships.mapNotNull { member ->
                        try {
                            val convSnap = db.collection("conversations")
                                .document(member.conversationId)
                                .get()
                                .await()
                            if (convSnap.exists()) {
                                convSnap.toObject(
                                    Conversation::class.java,
                                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                )
                            } else null
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            handleFirestoreError(e, OperationType.GET, "conversations/${member.conversationId}")
                            null
                        }
                    }.sortedByDescending { it.updatedAt?.seconds ?: 0L }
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

    fun observeMessages(conversationId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId)
                .collection("messages")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    fun observeMembers(conversationId: String): Flow<List<ConversationMember>> = flow {
        val uid = requireUserId()
        val path = "conversations/$conversationId/members"
        emitAll(
            db.collection("conversations").document(conversationId)
                .collection("members")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ConversationMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun createConversation(
        creatorUsername: String,
        groupChat: Boolean,
        name: String,
        selectedUsers: List<UserProfile>
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val uniqueInvitees = selectedUsers.distinctBy { it.id }.filter { it.id != uid }
        val totalMembers = 1 + uniqueInvitees.size
        if (totalMembers > MAX_GROUP_MEMBERS) {
            return Result.failure(IllegalArgumentException("Maximum $MAX_GROUP_MEMBERS members allowed"))
        }
        val maxLimit = if (groupChat) MAX_GROUP_MEMBERS else 2
        val convName = if (groupChat) {
            name.trim().ifBlank { "Groupe MALDE" }.take(80)
        } else {
            uniqueInvitees.firstOrNull()?.username ?: creatorUsername
        }
        val convRef = db.collection("conversations").document()

        return try {
            val batch = db.batch()
            batch.set(
                convRef,
                mapOf(
                    "groupChat" to groupChat,
                    "name" to convName,
                    "maxMembers" to maxLimit.toLong(),
                    "memberCount" to totalMembers.toLong(),
                    "lastMessageText" to "",
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                convRef.collection("members").document(uid),
                mapOf(
                    "conversationId" to convRef.id,
                    "userId" to uid,
                    "username" to creatorUsername,
                    "adminRole" to true,
                    "joinedAt" to FieldValue.serverTimestamp()
                )
            )
            uniqueInvitees.forEach { member ->
                batch.set(
                    convRef.collection("members").document(member.id),
                    mapOf(
                        "conversationId" to convRef.id,
                        "userId" to member.id,
                        "username" to member.username,
                        "adminRole" to false,
                        "joinedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(convRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun addGroupMember(conversationId: String, newUser: UserProfile): Result<Unit> {
        val convRef = db.collection("conversations").document(conversationId)
        val memberRef = convRef.collection("members").document(newUser.id)
        return try {
            requireUserId()
            db.runTransaction { tx ->
                if (tx.get(memberRef).exists()) return@runTransaction null
                val convSnap = tx.get(convRef)
                val currentCount = convSnap.getLong("memberCount") ?: 1L
                val maxMembers = (convSnap.getLong("maxMembers") ?: MAX_GROUP_MEMBERS.toLong()).coerceAtMost(MAX_GROUP_MEMBERS.toLong())
                if (currentCount >= maxMembers) {
                    throw IllegalStateException("Group limit of $maxMembers members reached")
                }
                tx.set(
                    memberRef,
                    mapOf(
                        "conversationId" to conversationId,
                        "userId" to newUser.id,
                        "username" to newUser.username,
                        "adminRole" to false,
                        "joinedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    convRef,
                    mapOf(
                        "memberCount" to currentCount + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, memberRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversationId: String,
        senderUsername: String,
        content: String,
        sharedVideo: VideoItem? = null,
        recipientIds: List<String> = emptyList()
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanContent = content.trim().take(1000)
        if (cleanContent.isEmpty() && sharedVideo == null) {
            return Result.failure(IllegalArgumentException("Empty message"))
        }
        val convRef = db.collection("conversations").document(conversationId)
        val msgRef = convRef.collection("messages").document()

        return try {
            val batch = db.batch()
            val payload = mutableMapOf<String, Any?>(
                "conversationId" to conversationId,
                "senderId" to uid,
                "senderUsername" to senderUsername,
                "content" to cleanContent,
                "sharedVideoId" to sharedVideo?.id,
                "sharedVideoCaption" to sharedVideo?.caption?.take(300),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            batch.set(msgRef, payload)
            val previewText = when {
                sharedVideo != null && cleanContent.isNotEmpty() -> "🎬 $cleanContent"
                sharedVideo != null -> "🎬 ${sharedVideo.caption.ifBlank { sharedVideo.authorUsername }}"
                else -> cleanContent
            }.take(300)

            batch.update(
                convRef,
                mapOf(
                    "lastMessageText" to previewText,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (sharedVideo != null) {
                val videoRef = db.collection("videos").document(sharedVideo.id)
                batch.update(
                    videoRef,
                    mapOf(
                        "sharesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            recipientIds.filter { it != uid }.take(10).forEach { recipientId ->
                val notifRef = db.collection("notifications").document()
                batch.set(
                    notifRef,
                    mapOf(
                        "recipientId" to recipientId,
                        "senderId" to uid,
                        "senderUsername" to senderUsername,
                        "type" to "message",
                        "videoId" to sharedVideo?.id,
                        "readFlag" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }
}
