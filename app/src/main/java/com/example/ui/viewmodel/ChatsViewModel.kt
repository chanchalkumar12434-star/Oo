package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatRepository
import com.example.data.model.ChatRoom
import com.example.data.model.FriendCode
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.google.firebase.auth.FirebaseUser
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

sealed interface FriendLookupState {
  data object Idle : FriendLookupState
  data object Loading : FriendLookupState
  data class Found(val friend: FriendCode) : FriendLookupState
  data class Error(val errorCode: String) : FriendLookupState
}

class ChatsViewModel(
  private val repository: ChatRepository,
  private val currentUserId: String,
) : ViewModel() {

  val userProfile: StateFlow<UserProfile?> =
    repository
      .observeUserProfile(currentUserId)
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Error observing profile", firestoreError ?: error)
        emit(null)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = null,
      )

  val chatsState: StateFlow<UiState<List<ChatRoom>>> =
    repository
      .observeChats(currentUserId)
      .map<List<ChatRoom>, UiState<List<ChatRoom>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing chats", rootError)
        emit(UiState.Error(rootError.message ?: "चैट लोड नहीं हो सकीं"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _friendLookupState = MutableStateFlow<FriendLookupState>(FriendLookupState.Idle)
  val friendLookupState: StateFlow<FriendLookupState> = _friendLookupState.asStateFlow()

  private val _isCreatingChat = MutableStateFlow(false)
  val isCreatingChat: StateFlow<Boolean> = _isCreatingChat.asStateFlow()

  private val _isSavingProfile = MutableStateFlow(false)
  val isSavingProfile: StateFlow<Boolean> = _isSavingProfile.asStateFlow()

  private val _actionMessage = MutableStateFlow<String?>(null)
  val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

  fun syncCurrentUserProfile(user: FirebaseUser) {
    viewModelScope.launch {
      repository.ensureUserProfile(user).onFailure { err ->
        Log.w(TAG, "Failed to sync user profile", err)
      }
    }
  }

  fun updateSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun lookupFriend(code: String) {
    viewModelScope.launch {
      _friendLookupState.value = FriendLookupState.Loading
      repository
        .lookupFriendByCode(code)
        .onSuccess { friend -> _friendLookupState.value = FriendLookupState.Found(friend) }
        .onFailure { err ->
          val codeKey = err.message ?: "GENERIC"
          _friendLookupState.value = FriendLookupState.Error(codeKey)
        }
    }
  }

  fun resetFriendLookup() {
    _friendLookupState.value = FriendLookupState.Idle
  }

  fun startChatWithFriend(friend: FriendCode, onChatOpened: (String) -> Unit) {
    val profile =
      userProfile.value
        ?: UserProfile(
          id = currentUserId,
          userId = currentUserId,
          displayName = "Dost",
          friendCode = repository.generateFriendCode(currentUserId),
        )
    viewModelScope.launch {
      _isCreatingChat.value = true
      repository
        .openOrCreateChat(friend, profile)
        .onSuccess { chatId ->
          _isCreatingChat.value = false
          _friendLookupState.value = FriendLookupState.Idle
          onChatOpened(chatId)
        }
        .onFailure { err ->
          _isCreatingChat.value = false
          _friendLookupState.value = FriendLookupState.Error(err.localizedMessage ?: "GENERIC")
        }
    }
  }

  fun updateProfile(displayName: String, statusMessage: String, onSuccess: () -> Unit) {
    val friendCode =
      userProfile.value?.friendCode ?: repository.generateFriendCode(currentUserId)
    viewModelScope.launch {
      _isSavingProfile.value = true
      repository
        .updateProfile(friendCode, displayName, statusMessage)
        .onSuccess {
          _isSavingProfile.value = false
          _actionMessage.value = "प्रोफ़ाइल अपडेट हो गई"
          onSuccess()
        }
        .onFailure { err ->
          _isSavingProfile.value = false
          _actionMessage.value = err.localizedMessage ?: "प्रोफ़ाइल सेव नहीं हो सकी"
        }
    }
  }

  fun clearActionMessage() {
    _actionMessage.value = null
  }

  private companion object {
    const val TAG = "ChatsVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
