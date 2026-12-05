package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.authStateFlow
import com.example.data.ChatRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsHomeScreen
import com.example.ui.theme.BaatCheetTheme
import com.example.ui.viewmodel.ChatDetailViewModel
import com.example.ui.viewmodel.ChatsViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_CHATS = "chats"
private const val ROUTE_CHAT_DETAIL = "chat/{chatId}"

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      BaatCheetTheme {
        AppContent()
      }
    }
  }
}

@Composable
fun AppContent(auth: FirebaseAuth = Firebase.auth) {
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  val user = currentUser
  if (user == null) {
    AuthScreen(onAuthSuccess = {})
  } else {
    key(user.uid) {
      AuthenticatedChatRoot(currentUserId = user.uid, firebaseUser = user)
    }
  }
}

@Composable
private fun AuthenticatedChatRoot(
  currentUserId: String,
  firebaseUser: FirebaseUser,
) {
  val chatsViewModel: ChatsViewModel =
    viewModel(
      key = currentUserId,
      factory =
        viewModelFactory {
          initializer {
            val app = checkNotNull(this[APPLICATION_KEY])
            val dbId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(dbId)
            ChatsViewModel(ChatRepository(db), currentUserId)
          }
        },
    )

  LaunchedEffect(currentUserId) {
    chatsViewModel.syncCurrentUserProfile(firebaseUser)
  }

  val userProfile by chatsViewModel.userProfile.collectAsStateWithLifecycle()
  val chatsState by chatsViewModel.chatsState.collectAsStateWithLifecycle()
  val searchQuery by chatsViewModel.searchQuery.collectAsStateWithLifecycle()
  val friendLookupState by chatsViewModel.friendLookupState.collectAsStateWithLifecycle()
  val isCreatingChat by chatsViewModel.isCreatingChat.collectAsStateWithLifecycle()
  val isSavingProfile by chatsViewModel.isSavingProfile.collectAsStateWithLifecycle()
  val actionMessage by chatsViewModel.actionMessage.collectAsStateWithLifecycle()

  val myDisplayName =
    userProfile?.displayName?.ifBlank { firebaseUser.displayName ?: "Dost" }
      ?: firebaseUser.displayName
      ?: "Dost"

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val isExpanded = maxWidth >= 700.dp

    if (isExpanded) {
      var selectedChatId by remember { mutableStateOf<String?>(null) }

      Row(modifier = Modifier.fillMaxSize()) {
        ChatsHomeScreen(
          currentUserId = currentUserId,
          userProfile = userProfile,
          chatsState = chatsState,
          searchQuery = searchQuery,
          friendLookupState = friendLookupState,
          isCreatingChat = isCreatingChat,
          isSavingProfile = isSavingProfile,
          actionMessage = actionMessage,
          selectedChatId = selectedChatId,
          onSearchQueryChange = chatsViewModel::updateSearchQuery,
          onLookupFriend = chatsViewModel::lookupFriend,
          onResetFriendLookup = chatsViewModel::resetFriendLookup,
          onStartChatWithFriend = chatsViewModel::startChatWithFriend,
          onUpdateProfile = chatsViewModel::updateProfile,
          onClearActionMessage = chatsViewModel::clearActionMessage,
          onChatSelected = { chatId -> selectedChatId = chatId },
          modifier = Modifier.width(360.dp).fillMaxHeight(),
        )

        VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
          val activeChatId = selectedChatId
          if (activeChatId != null) {
            key(activeChatId) {
              ChatDetailRoute(
                chatId = activeChatId,
                currentUserId = currentUserId,
                myDisplayName = myDisplayName,
                showBackButton = false,
                onBack = { selectedChatId = null },
              )
            }
          } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              Text(
                text = stringResource(R.string.select_chat_placeholder),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(32.dp),
              )
            }
          }
        }
      }
    } else {
      val navController = rememberNavController()

      NavHost(navController = navController, startDestination = ROUTE_CHATS) {
        composable(ROUTE_CHATS) {
          ChatsHomeScreen(
            currentUserId = currentUserId,
            userProfile = userProfile,
            chatsState = chatsState,
            searchQuery = searchQuery,
            friendLookupState = friendLookupState,
            isCreatingChat = isCreatingChat,
            isSavingProfile = isSavingProfile,
            actionMessage = actionMessage,
            selectedChatId = null,
            onSearchQueryChange = chatsViewModel::updateSearchQuery,
            onLookupFriend = chatsViewModel::lookupFriend,
            onResetFriendLookup = chatsViewModel::resetFriendLookup,
            onStartChatWithFriend = chatsViewModel::startChatWithFriend,
            onUpdateProfile = chatsViewModel::updateProfile,
            onClearActionMessage = chatsViewModel::clearActionMessage,
            onChatSelected = { chatId ->
              navController.navigate("chat/$chatId")
            },
          )
        }

        composable(
          route = ROUTE_CHAT_DETAIL,
          arguments = listOf(navArgument("chatId") { type = NavType.StringType }),
        ) { backStackEntry ->
          val chatId = backStackEntry.arguments?.getString("chatId").orEmpty()
          if (chatId.isNotBlank()) {
            ChatDetailRoute(
              chatId = chatId,
              currentUserId = currentUserId,
              myDisplayName = myDisplayName,
              showBackButton = true,
              onBack = { navController.popBackStack() },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ChatDetailRoute(
  chatId: String,
  currentUserId: String,
  myDisplayName: String,
  showBackButton: Boolean,
  onBack: () -> Unit,
) {
  val detailViewModel: ChatDetailViewModel =
    viewModel(
      key = "${currentUserId}_$chatId",
      factory =
        viewModelFactory {
          initializer {
            val app = checkNotNull(this[APPLICATION_KEY])
            val dbId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(dbId)
            ChatDetailViewModel(ChatRepository(db), chatId, currentUserId)
          }
        },
    )

  val chatRoom by detailViewModel.chatRoom.collectAsStateWithLifecycle()
  val messagesState by detailViewModel.messagesState.collectAsStateWithLifecycle()
  val isSending by detailViewModel.isSending.collectAsStateWithLifecycle()
  val replyingTo by detailViewModel.replyingTo.collectAsStateWithLifecycle()
  val editingMessage by detailViewModel.editingMessage.collectAsStateWithLifecycle()
  val errorBanner by detailViewModel.errorBanner.collectAsStateWithLifecycle()

  ChatDetailScreen(
    currentUserId = currentUserId,
    myDisplayName = myDisplayName,
    chatRoom = chatRoom,
    messagesState = messagesState,
    isSending = isSending,
    replyingTo = replyingTo,
    editingMessage = editingMessage,
    errorBanner = errorBanner,
    showBackButton = showBackButton,
    onBack = onBack,
    onSetReplyingTo = detailViewModel::setReplyingTo,
    onSetEditingMessage = detailViewModel::setEditingMessage,
    onSendOrEdit = detailViewModel::sendOrEditMessage,
    onDeleteMessage = detailViewModel::deleteMessage,
    onReactToMessage = detailViewModel::reactToMessage,
    onClearError = detailViewModel::clearError,
  )
}
