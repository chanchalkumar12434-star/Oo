package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.signOut
import com.example.data.model.ChatRoom
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.FriendAvatar
import com.example.ui.components.formatRelativeTime
import com.example.ui.viewmodel.ChatsViewModel
import com.example.ui.viewmodel.FriendLookupState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsHomeScreen(
  currentUserId: String,
  userProfile: UserProfile?,
  chatsState: UiState<List<ChatRoom>>,
  searchQuery: String,
  friendLookupState: FriendLookupState,
  isCreatingChat: Boolean,
  isSavingProfile: Boolean,
  actionMessage: String?,
  selectedChatId: String?,
  onSearchQueryChange: (String) -> Unit,
  onLookupFriend: (String) -> Unit,
  onResetFriendLookup: () -> Unit,
  onStartChatWithFriend: (com.example.data.model.FriendCode, (String) -> Unit) -> Unit,
  onUpdateProfile: (String, String, () -> Unit) -> Unit,
  onClearActionMessage: () -> Unit,
  onChatSelected: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var showSearch by remember { mutableStateOf(false) }
  var showAddFriendDialog by remember { mutableStateOf(false) }
  var showProfileSheet by remember { mutableStateOf(false) }

  val copiedMsg = stringResource(R.string.code_copied)

  LaunchedEffect(actionMessage) {
    if (actionMessage != null) {
      snackbarHostState.showSnackbar(actionMessage)
      onClearActionMessage()
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      TopAppBar(
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
          ),
        title = {
          Column {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.headlineSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
            )
            if (userProfile != null) {
              Text(
                text = userProfile.displayName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        },
        actions = {
          IconButton(
            onClick = {
              showSearch = !showSearch
              if (!showSearch) onSearchQueryChange("")
            },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("search_toggle_button"),
          ) {
            Icon(
              imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
              contentDescription = stringResource(R.string.search_chats_hint),
            )
          }

          IconButton(
            onClick = { showProfileSheet = true },
            modifier =
              Modifier.padding(end = 6.dp)
                .minimumInteractiveComponentSize()
                .testTag("profile_button"),
          ) {
            FriendAvatar(
              photoUrl = userProfile?.photoUrl.orEmpty(),
              name = userProfile?.displayName ?: "D",
              size = 36.dp,
            )
          }
        },
      )
    },
    floatingActionButton = {
      ExtendedFloatingActionButton(
        onClick = {
          onResetFriendLookup()
          showAddFriendDialog = true
        },
        containerColor = MaterialTheme.colorScheme.secondary,
        contentColor = MaterialTheme.colorScheme.onSecondary,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.navigationBarsPadding().testTag("add_friend_fab"),
        icon = {
          Icon(imageVector = Icons.Rounded.PersonAdd, contentDescription = null)
        },
        text = {
          Text(
            text = stringResource(R.string.add_friend),
            style = MaterialTheme.typography.labelLarge,
          )
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp)
    ) {
      AnimatedVisibility(visible = showSearch) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = onSearchQueryChange,
          placeholder = { Text(stringResource(R.string.search_chats_hint)) },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(onClick = { onSearchQueryChange("") }) {
                Icon(Icons.Rounded.Close, contentDescription = null)
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(18.dp),
          modifier =
            Modifier.fillMaxWidth().padding(bottom = 12.dp).testTag("search_chats_input"),
        )
      }

      if (userProfile != null && userProfile.friendCode.isNotBlank()) {
        FriendCodeBanner(
          friendCode = userProfile.friendCode,
          onCopy = {
            clipboardManager.setText(AnnotatedString(userProfile.friendCode))
            scope.launch { snackbarHostState.showSnackbar(copiedMsg) }
          },
          onShare = {
            val shareText = context.getString(R.string.share_invite_template, userProfile.friendCode)
            val intent =
              Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
              }
            context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_code)))
          },
        )
        Spacer(modifier = Modifier.height(14.dp))
      }

      when (chatsState) {
        is UiState.Loading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
          }
        }
        is UiState.Error -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Surface(
              color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier.padding(16.dp),
            ) {
              Text(
                text = chatsState.message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        }
        is UiState.Success -> {
          val filteredChats =
            remember(chatsState.data, searchQuery, currentUserId) {
              if (searchQuery.isBlank()) {
                chatsState.data
              } else {
                val q = searchQuery.trim().lowercase()
                chatsState.data.filter { room ->
                  room.friendName(currentUserId).lowercase().contains(q) ||
                    room.lastMessageText.lowercase().contains(q)
                }
              }
            }

          if (filteredChats.isEmpty()) {
            EmptyChatsState(
              isSearching = searchQuery.isNotBlank(),
              onAddFriendClick = {
                onResetFriendLookup()
                showAddFriendDialog = true
              },
            )
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(bottom = 96.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              items(filteredChats, key = { it.id }) { room ->
                ChatRoomRow(
                  room = room,
                  currentUserId = currentUserId,
                  isSelected = room.id == selectedChatId,
                  onClick = { onChatSelected(room.id) },
                )
              }
            }
          }
        }
      }
    }
  }

  if (showAddFriendDialog) {
    AddFriendDialog(
      lookupState = friendLookupState,
      isCreatingChat = isCreatingChat,
      onLookup = onLookupFriend,
      onStartChat = { friend ->
        onStartChatWithFriend(friend) { chatId ->
          showAddFriendDialog = false
          onChatSelected(chatId)
        }
      },
      onDismiss = {
        onResetFriendLookup()
        showAddFriendDialog = false
      },
    )
  }

  if (showProfileSheet && userProfile != null) {
    ProfileBottomSheet(
      profile = userProfile,
      isSaving = isSavingProfile,
      onSave = { name, status ->
        onUpdateProfile(name, status) { showProfileSheet = false }
      },
      onCopyCode = {
        clipboardManager.setText(AnnotatedString(userProfile.friendCode))
        scope.launch { snackbarHostState.showSnackbar(copiedMsg) }
      },
      onSignOut = {
        showProfileSheet = false
        signOut(credentialManager = credentialManager, scope = scope)
      },
      onDismiss = { showProfileSheet = false },
    )
  }
}

@Composable
private fun FriendCodeBanner(
  friendCode: String,
  onCopy: () -> Unit,
  onShare: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(22.dp),
    colors =
      CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
      ),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.your_friend_code),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = friendCode,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        IconButton(
          onClick = onCopy,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("copy_friend_code_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.ContentCopy,
            contentDescription = stringResource(R.string.copy_code),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
        IconButton(
          onClick = onShare,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("share_friend_code_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Share,
            contentDescription = stringResource(R.string.share_code),
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
      }
    }
  }
}

@Composable
private fun ChatRoomRow(
  room: ChatRoom,
  currentUserId: String,
  isSelected: Boolean,
  onClick: () -> Unit,
) {
  val friendName = room.friendName(currentUserId).ifBlank { "Dost" }
  val friendPhoto = room.friendPhoto(currentUserId)
  val previewText =
    when {
      room.lastMessageText.isBlank() -> "नई चैट — नमस्ते कहें!"
      room.lastMessageText == "Message deleted" -> stringResource(R.string.message_deleted_label)
      room.lastMessageSenderId == currentUserId -> "आप: ${room.lastMessageText}"
      else -> room.lastMessageText
    }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color =
      if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
      else MaterialTheme.colorScheme.surface,
    tonalElevation = if (isSelected) 2.dp else 1.dp,
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .clickable(onClick = onClick)
        .testTag("chat_item_${room.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      FriendAvatar(photoUrl = friendPhoto, name = friendName, size = 52.dp)
      Spacer(modifier = Modifier.width(14.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = friendName,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
          )
          Text(
            text = formatRelativeTime(room.lastMessageAt ?: room.createdAt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = previewText,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun EmptyChatsState(
  isSearching: Boolean,
  onAddFriendClick: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_empty_chat),
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = Modifier.size(168.dp).clip(RoundedCornerShape(28.dp)),
    )
    Spacer(modifier = Modifier.height(20.dp))
    Text(
      text =
        if (isSearching) "कोई मिलती हुई चैट नहीं मिली"
        else stringResource(R.string.no_chats_title),
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onBackground,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text =
        if (isSearching) "दूसरा नाम या शब्द लिखकर खोजें।"
        else stringResource(R.string.no_chats_subtitle),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    if (!isSearching) {
      Spacer(modifier = Modifier.height(20.dp))
      FilledTonalButton(
        onClick = onAddFriendClick,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.height(48.dp),
      ) {
        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.add_friend))
      }
    }
  }
}

@Composable
private fun AddFriendDialog(
  lookupState: FriendLookupState,
  isCreatingChat: Boolean,
  onLookup: (String) -> Unit,
  onStartChat: (com.example.data.model.FriendCode) -> Unit,
  onDismiss: () -> Unit,
) {
  var codeInput by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(24.dp),
    title = {
      Text(
        text = stringResource(R.string.enter_friend_code_title),
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column {
        OutlinedTextField(
          value = codeInput,
          onValueChange = { codeInput = it.uppercase().take(20) },
          placeholder = { Text(stringResource(R.string.enter_friend_code_hint)) },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().testTag("friend_code_input"),
        )

        Spacer(modifier = Modifier.height(14.dp))

        when (lookupState) {
          is FriendLookupState.Idle -> Unit
          is FriendLookupState.Loading -> {
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
              horizontalArrangement = Arrangement.Center,
            ) {
              CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
            }
          }
          is FriendLookupState.Error -> {
            val message =
              when (lookupState.errorCode) {
                "INVALID_CODE_FORMAT" -> stringResource(R.string.err_invalid_code)
                "FRIEND_NOT_FOUND" -> stringResource(R.string.err_friend_not_found)
                "SELF_CODE" -> stringResource(R.string.err_self_code)
                else -> stringResource(R.string.err_generic)
              }
            Text(
              text = message,
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodySmall,
            )
          }
          is FriendLookupState.Found -> {
            val friend = lookupState.friend
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                FriendAvatar(
                  photoUrl = friend.photoUrl,
                  name = friend.displayName,
                  size = 44.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = friend.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  if (friend.statusMessage.isNotBlank()) {
                    Text(
                      text = friend.statusMessage,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      if (lookupState is FriendLookupState.Found) {
        Button(
          onClick = { onStartChat(lookupState.friend) },
          enabled = !isCreatingChat,
          modifier = Modifier.testTag("start_chat_button"),
        ) {
          if (isCreatingChat) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              color = MaterialTheme.colorScheme.onPrimary,
              strokeWidth = 2.dp,
            )
          } else {
            Text(stringResource(R.string.start_chat))
          }
        }
      } else {
        Button(
          onClick = { onLookup(codeInput) },
          enabled = codeInput.trim().length >= 6 && lookupState !is FriendLookupState.Loading,
          modifier = Modifier.testTag("lookup_friend_button"),
        ) {
          Text(stringResource(R.string.lookup_friend))
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.cancel))
      }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileBottomSheet(
  profile: UserProfile,
  isSaving: Boolean,
  onSave: (String, String) -> Unit,
  onCopyCode: () -> Unit,
  onSignOut: () -> Unit,
  onDismiss: () -> Unit,
) {
  var nameInput by remember(profile.displayName) { mutableStateOf(profile.displayName) }
  var statusInput by remember(profile.statusMessage) { mutableStateOf(profile.statusMessage) }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        FriendAvatar(photoUrl = profile.photoUrl, name = profile.displayName, size = 56.dp)
        Spacer(modifier = Modifier.width(14.dp))
        Column {
          Text(
            text = stringResource(R.string.profile_title),
            style = MaterialTheme.typography.titleLarge,
          )
          if (profile.email.isNotBlank()) {
            Text(
              text = profile.email,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onCopyCode),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = stringResource(R.string.your_friend_code),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = profile.friendCode,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
          }
          Icon(
            imageVector = Icons.Rounded.ContentCopy,
            contentDescription = stringResource(R.string.copy_code),
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      OutlinedTextField(
        value = nameInput,
        onValueChange = { nameInput = it.take(60) },
        label = { Text(stringResource(R.string.display_name_label)) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      )

      Spacer(modifier = Modifier.height(12.dp))

      OutlinedTextField(
        value = statusInput,
        onValueChange = { statusInput = it.take(140) },
        label = { Text(stringResource(R.string.status_label)) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
      )

      Spacer(modifier = Modifier.height(18.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        OutlinedButton(
          onClick = onSignOut,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.weight(1f).height(48.dp).testTag("sign_out_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.Logout,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.sign_out))
        }

        Button(
          onClick = { onSave(nameInput, statusInput) },
          enabled = nameInput.trim().isNotEmpty() && !isSaving,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.weight(1f).height(48.dp).testTag("save_profile_button"),
        ) {
          if (isSaving) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              color = MaterialTheme.colorScheme.onPrimary,
              strokeWidth = 2.dp,
            )
          } else {
            Text(stringResource(R.string.save))
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}
