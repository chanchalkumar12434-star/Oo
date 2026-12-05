package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.ChatRoom
import com.example.data.model.FriendCode
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ChatRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(
    context: Context
  ) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

  fun generateFriendCode(uid: String): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray())
    val suffix = buildString {
      for (i in 0 until 6) {
        val idx = (digest[i].toInt() and 0xFF) % alphabet.length
        append(alphabet[idx])
      }
    }
    return "BC-$suffix"
  }

  fun deterministicChatId(uidA: String, uidB: String): String {
    require(uidA != uidB) { "Cannot create a chat with yourself." }
    return if (uidA < uidB) "${uidA}_${uidB}" else "${uidB}_${uidA}"
  }

  suspend fun ensureUserProfile(user: FirebaseUser): Result<UserProfile> {
    val userPath = "users/${user.uid}"
    return try {
      val uid = requireUserId()
      check(uid == user.uid) { "Signed-in user mismatch." }
      val userRef = db.collection("users").document(uid)
      val existingSnap = userRef.get().await()
      val safeName =
        (user.displayName?.trim()?.takeIf { it.isNotEmpty() }
          ?: user.email?.substringBefore("@")?.takeIf { it.isNotEmpty() }
          ?: "Dost")
          .take(60)
      val safeEmail = (user.email ?: "").take(120)
      val safePhoto = (user.photoUrl?.toString() ?: "").take(500)
      val code =
        existingSnap.getString("friendCode")?.takeIf { it.length in 6..20 }
          ?: generateFriendCode(uid)

      if (!existingSnap.exists()) {
        val defaultStatus = "BaatCheet par uplabdh"
        val profilePayload =
          mapOf(
            "userId" to uid,
            "displayName" to safeName,
            "email" to safeEmail,
            "photoUrl" to safePhoto,
            "friendCode" to code,
            "statusMessage" to defaultStatus,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        val friendCodePayload =
          mapOf(
            "uid" to uid,
            "code" to code,
            "displayName" to safeName,
            "photoUrl" to safePhoto,
            "statusMessage" to defaultStatus,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        val batch = db.batch()
        batch.set(userRef, profilePayload)
        batch.set(db.collection("friend_codes").document(code), friendCodePayload)
        batch.commit().await()
      } else {
        val codeRef = db.collection("friend_codes").document(code)
        val codeSnap = codeRef.get().await()
        if (!codeSnap.exists()) {
          val existingName =
            existingSnap.getString("displayName")?.takeIf { it.isNotBlank() } ?: safeName
          val existingPhoto = existingSnap.getString("photoUrl") ?: safePhoto
          val existingStatus = existingSnap.getString("statusMessage") ?: "BaatCheet par uplabdh"
          codeRef
            .set(
              mapOf(
                "uid" to uid,
                "code" to code,
                "displayName" to existingName.take(60),
                "photoUrl" to existingPhoto.take(500),
                "statusMessage" to existingStatus.take(140),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            )
            .await()
        }
      }

      val finalSnap = userRef.get().await()
      val profile =
        finalSnap.toObject(
          UserProfile::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        ) ?: UserProfile(
          id = uid,
          userId = uid,
          displayName = safeName,
          email = safeEmail,
          photoUrl = safePhoto,
          friendCode = code,
          statusMessage = "BaatCheet par uplabdh",
        )
      Result.success(profile)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, userPath)
      Result.failure(e)
    }
  }

  fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
    if (userId.isBlank()) {
      emit(null)
      return@flow
    }
    val path = "users/$userId"
    emitAll(
      db.collection("users")
        .document(userId)
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(
              UserProfile::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          } else {
            null
          }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.GET, path)
          }
          throw error
        }
    )
  }

  suspend fun updateProfile(
    friendCode: String,
    displayName: String,
    statusMessage: String,
  ): Result<Unit> {
    val cleanName = displayName.trim()
    val cleanStatus = statusMessage.trim()
    if (cleanName.isEmpty() || cleanName.length > 60) {
      return Result.failure(IllegalArgumentException("Name must be between 1 and 60 characters"))
    }
    if (cleanStatus.length > 140) {
      return Result.failure(IllegalArgumentException("Status must be 140 characters or fewer"))
    }
    var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
    return try {
      val uid = requireUserId()
      val userRef = db.collection("users").document(uid)
      currentPath = userRef.path
      val batch = db.batch()
      batch.update(
        userRef,
        mapOf(
          "displayName" to cleanName,
          "statusMessage" to cleanStatus,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      if (friendCode.isNotBlank()) {
        val codeRef = db.collection("friend_codes").document(friendCode)
        batch.update(
          codeRef,
          mapOf(
            "displayName" to cleanName,
            "statusMessage" to cleanStatus,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()

      // Best-effort sync of display name in existing chat headers
      val chatsSnap = db.collection("chats").whereArrayContains("participantUids", uid).get().await()
      if (!chatsSnap.isEmpty) {
        val chatBatch = db.batch()
        for (doc in chatsSnap.documents) {
          val u1 = doc.getString("user1Uid")
          val field = if (u1 == uid) "user1Name" else "user2Name"
          chatBatch.update(
            doc.reference,
            mapOf(field to cleanName, "updatedAt" to FieldValue.serverTimestamp()),
          )
        }
        chatBatch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, currentPath)
      Result.failure(e)
    }
  }

  suspend fun lookupFriendByCode(rawCode: String): Result<FriendCode> {
    val cleanCode = rawCode.trim().uppercase()
    if (cleanCode.length !in 6..20 || !cleanCode.matches(Regex("^[A-Z0-9\\-]+$"))) {
      return Result.failure(IllegalArgumentException("INVALID_CODE_FORMAT"))
    }
    val path = "friend_codes/$cleanCode"
    return try {
      val uid = requireUserId()
      val snap = db.collection("friend_codes").document(cleanCode).get().await()
      if (!snap.exists()) {
        return Result.failure(NoSuchElementException("FRIEND_NOT_FOUND"))
      }
      val friend =
        snap.toObject(FriendCode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: return Result.failure(NoSuchElementException("FRIEND_NOT_FOUND"))
      if (friend.uid == uid) {
        return Result.failure(IllegalArgumentException("SELF_CODE"))
      }
      Result.success(friend)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  suspend fun openOrCreateChat(friend: FriendCode, currentProfile: UserProfile): Result<String> {
    var path = "chats"
    return try {
      val uid = requireUserId()
      require(friend.uid.isNotBlank() && friend.uid != uid) { "Invalid friend UID" }
      val chatId = deterministicChatId(uid, friend.uid)
      val chatRef = db.collection("chats").document(chatId)
      path = chatRef.path
      val existing = chatRef.get().await()
      if (!existing.exists()) {
        val isMeFirst = uid < friend.uid
        val u1Uid = if (isMeFirst) uid else friend.uid
        val u1Name =
          (if (isMeFirst) currentProfile.displayName else friend.displayName)
            .ifBlank { "Dost" }
            .take(60)
        val u1Photo = (if (isMeFirst) currentProfile.photoUrl else friend.photoUrl).take(500)
        val u2Uid = if (isMeFirst) friend.uid else uid
        val u2Name =
          (if (isMeFirst) friend.displayName else currentProfile.displayName)
            .ifBlank { "Dost" }
            .take(60)
        val u2Photo = (if (isMeFirst) friend.photoUrl else currentProfile.photoUrl).take(500)

        val payload =
          mapOf(
            "participantUids" to listOf(u1Uid, u2Uid),
            "user1Uid" to u1Uid,
            "user1Name" to u1Name,
            "user1Photo" to u1Photo,
            "user2Uid" to u2Uid,
            "user2Name" to u2Name,
            "user2Photo" to u2Photo,
            "lastMessageText" to "",
            "lastMessageSenderId" to "",
            "lastMessageAt" to FieldValue.serverTimestamp(),
            "createdBy" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        chatRef.set(payload).await()
      }
      Result.success(chatId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  fun observeChats(userId: String): Flow<List<ChatRoom>> = flow {
    if (userId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    val path = "chats"
    emitAll(
      db.collection(path)
        .whereArrayContains("participantUids", userId)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.lastMessageAt ?: it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeChatRoom(chatId: String, userId: String): Flow<ChatRoom?> = flow {
    if (chatId.isBlank() || userId.isBlank()) {
      emit(null)
      return@flow
    }
    val path = "chats/$chatId"
    emitAll(
      db.collection("chats")
        .document(chatId)
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.GET, path)
          }
          throw error
        }
    )
  }

  fun observeMessages(chatId: String, userId: String): Flow<List<ChatMessage>> = flow {
    if (chatId.isBlank() || userId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    val path = "chats/$chatId/messages"
    emitAll(
      db.collection("chats")
        .document(chatId)
        .collection("messages")
        .whereArrayContains("participantUids", userId)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedWith(
              compareBy<ChatMessage> { it.createdAt?.seconds ?: Long.MAX_VALUE }
                .thenBy { it.createdAt?.nanoseconds ?: Int.MAX_VALUE }
            )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun sendMessage(
    chatId: String,
    participantUids: List<String>,
    senderName: String,
    text: String,
    replyToMessageId: String = "",
    replyToPreview: String = "",
  ): Result<Unit> {
    val cleanText = text.trim()
    if (cleanText.isEmpty() || cleanText.length > 2000) {
      return Result.failure(IllegalArgumentException("Message must be between 1 and 2000 chars"))
    }
    if (participantUids.size != 2 || participantUids[0] >= participantUids[1]) {
      return Result.failure(IllegalArgumentException("Invalid chat participants"))
    }
    var path = "chats/$chatId/messages"
    return try {
      val uid = requireUserId()
      require(uid in participantUids) { "User is not a participant in this chat" }
      val chatRef = db.collection("chats").document(chatId)
      val msgRef = chatRef.collection("messages").document()
      path = msgRef.path

      val safeSenderName = senderName.trim().ifEmpty { "Dost" }.take(60)
      val safeReplyId = replyToMessageId.take(128)
      val safeReplyPreview = replyToPreview.trim().take(120)

      val msgPayload =
        mapOf(
          "chatId" to chatId,
          "senderId" to uid,
          "senderName" to safeSenderName,
          "participantUids" to participantUids,
          "text" to cleanText,
          "replyToMessageId" to safeReplyId,
          "replyToPreview" to safeReplyPreview,
          "reaction" to "",
          "edited" to false,
          "deleted" to false,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      val chatUpdatePayload =
        mapOf(
          "lastMessageText" to cleanText.take(500),
          "lastMessageSenderId" to uid,
          "lastMessageAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )

      val batch = db.batch()
      batch.set(msgRef, msgPayload)
      batch.update(chatRef, chatUpdatePayload)
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun editMessage(
    chatId: String,
    messageId: String,
    newText: String,
    isLastMessage: Boolean,
  ): Result<Unit> {
    val cleanText = newText.trim()
    if (cleanText.isEmpty() || cleanText.length > 2000) {
      return Result.failure(IllegalArgumentException("Message must be between 1 and 2000 chars"))
    }
    var path = "chats/$chatId/messages/$messageId"
    return try {
      requireUserId()
      require(chatId.isNotBlank() && messageId.isNotBlank())
      val chatRef = db.collection("chats").document(chatId)
      val msgRef = chatRef.collection("messages").document(messageId)
      path = msgRef.path
      val batch = db.batch()
      batch.update(
        msgRef,
        mapOf(
          "text" to cleanText,
          "edited" to true,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      if (isLastMessage) {
        batch.update(
          chatRef,
          mapOf(
            "lastMessageText" to cleanText.take(500),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteMessage(
    chatId: String,
    messageId: String,
    isLastMessage: Boolean,
  ): Result<Unit> {
    var path = "chats/$chatId/messages/$messageId"
    return try {
      requireUserId()
      require(chatId.isNotBlank() && messageId.isNotBlank())
      val chatRef = db.collection("chats").document(chatId)
      val msgRef = chatRef.collection("messages").document(messageId)
      path = msgRef.path
      val batch = db.batch()
      batch.update(
        msgRef,
        mapOf(
          "text" to "Message deleted",
          "deleted" to true,
          "reaction" to "",
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      if (isLastMessage) {
        batch.update(
          chatRef,
          mapOf(
            "lastMessageText" to "Message deleted",
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun reactToMessage(
    chatId: String,
    messageId: String,
    currentReaction: String,
    emoji: String,
  ): Result<Unit> {
    val nextReaction = if (currentReaction == emoji) "" else emoji.take(16)
    val path = "chats/$chatId/messages/$messageId"
    return try {
      requireUserId()
      require(chatId.isNotBlank() && messageId.isNotBlank())
      db.collection("chats")
        .document(chatId)
        .collection("messages")
        .document(messageId)
        .update(mapOf("reaction" to nextReaction, "updatedAt" to FieldValue.serverTimestamp()))
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }
}
