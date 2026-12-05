package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatRepository
import com.example.data.model.ChatMessage
import com.example.data.model.ChatRoom
import com.example.data.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatDetailViewModel(
  private val repository: ChatRepository,
  private val chatId: String,
  private val currentUserId: String,
) : ViewModel() {

  val chatRoom: StateFlow<ChatRoom?> =
    repository
      .observeChatRoom(chatId, currentUserId)
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Error observing chat room", firestoreError ?: error)
        emit(null)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
      )

  val messagesState: StateFlow<UiState<List<ChatMessage>>> =
    repository
      .observeMessages(chatId, currentUserId)
      .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing messages", rootError)
        emit(UiState.Error(rootError.message ?: "संदेश लोड नहीं हो सके"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  private val _isSending = MutableStateFlow(false)
  val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

  private val _replyingTo = MutableStateFlow<ChatMessage?>(null)
  val replyingTo: StateFlow<ChatMessage?> = _replyingTo.asStateFlow()

  private val _editingMessage = MutableStateFlow<ChatMessage?>(null)
  val editingMessage: StateFlow<ChatMessage?> = _editingMessage.asStateFlow()

  private val _errorBanner = MutableStateFlow<String?>(null)
  val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

  fun setReplyingTo(message: ChatMessage?) {
    _editingMessage.value = null
    _replyingTo.value = message
  }

  fun setEditingMessage(message: ChatMessage?) {
    _replyingTo.value = null
    _editingMessage.value = message
  }

  fun clearError() {
    _errorBanner.value = null
  }

  fun sendOrEditMessage(rawText: String, myDisplayName: String, onCleared: () -> Unit) {
    val cleanText = rawText.trim()
    if (cleanText.isEmpty()) return
    val room = chatRoom.value ?: return
    if (room.participantUids.size != 2) return

    val editing = _editingMessage.value
    if (editing != null) {
      val currentMessages = (messagesState.value as? UiState.Success)?.data.orEmpty()
      val isLast = currentMessages.lastOrNull()?.id == editing.id
      viewModelScope.launch {
        _isSending.value = true
        repository
          .editMessage(chatId, editing.id, cleanText, isLast)
          .onSuccess {
            _isSending.value = false
            _editingMessage.value = null
            onCleared()
          }
          .onFailure { err ->
            _isSending.value = false
            _errorBanner.value = err.localizedMessage ?: "संदेश संपादित नहीं हो सका"
          }
      }
      return
    }

    val reply = _replyingTo.value
    viewModelScope.launch {
      _isSending.value = true
      repository
        .sendMessage(
          chatId = chatId,
          participantUids = room.participantUids,
          senderName = myDisplayName.ifBlank { "Dost" },
          text = cleanText,
          replyToMessageId = reply?.id ?: "",
          replyToPreview = reply?.text?.take(100) ?: "",
        )
        .onSuccess {
          _isSending.value = false
          _replyingTo.value = null
          onCleared()
        }
        .onFailure { err ->
          _isSending.value = false
          _errorBanner.value = err.localizedMessage ?: "संदेश भेजा नहीं जा सका"
        }
    }
  }

  fun deleteMessage(message: ChatMessage) {
    val currentMessages = (messagesState.value as? UiState.Success)?.data.orEmpty()
    val isLast = currentMessages.lastOrNull()?.id == message.id
    viewModelScope.launch {
      repository.deleteMessage(chatId, message.id, isLast).onFailure { err ->
        _errorBanner.value = err.localizedMessage ?: "संदेश हटाया नहीं जा सका"
      }
    }
  }

  fun reactToMessage(message: ChatMessage, emoji: String) {
    viewModelScope.launch {
      repository.reactToMessage(chatId, message.id, message.reaction, emoji).onFailure { err ->
        _errorBanner.value = err.localizedMessage ?: "रिएक्शन सेव नहीं हो सका"
      }
    }
  }

  private companion object {
    const val TAG = "ChatDetailVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
