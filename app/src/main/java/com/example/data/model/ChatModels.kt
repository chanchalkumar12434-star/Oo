package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val email: String = "",
  val photoUrl: String = "",
  val friendCode: String = "",
  val statusMessage: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FriendCode(
  @DocumentId val id: String = "",
  val uid: String = "",
  val code: String = "",
  val displayName: String = "",
  val photoUrl: String = "",
  val statusMessage: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatRoom(
  @DocumentId val id: String = "",
  val participantUids: List<String> = emptyList(),
  val user1Uid: String = "",
  val user1Name: String = "",
  val user1Photo: String = "",
  val user2Uid: String = "",
  val user2Name: String = "",
  val user2Photo: String = "",
  val lastMessageText: String = "",
  val lastMessageSenderId: String = "",
  @ServerTimestamp val lastMessageAt: Timestamp? = null,
  val createdBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun friendUid(currentUserId: String): String =
    if (user1Uid == currentUserId) user2Uid else user1Uid

  fun friendName(currentUserId: String): String =
    if (user1Uid == currentUserId) user2Name else user1Name

  fun friendPhoto(currentUserId: String): String =
    if (user1Uid == currentUserId) user2Photo else user1Photo
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
  @DocumentId val id: String = "",
  val chatId: String = "",
  val senderId: String = "",
  val senderName: String = "",
  val participantUids: List<String> = emptyList(),
  val text: String = "",
  val replyToMessageId: String = "",
  val replyToPreview: String = "",
  val reaction: String = "",
  val edited: Boolean = false,
  val deleted: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)
