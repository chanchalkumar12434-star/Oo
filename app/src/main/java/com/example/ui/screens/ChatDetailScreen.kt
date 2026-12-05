package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ChatMessage
import com.example.data.model.ChatRoom
import com.example.data.model.UiState
import com.example.ui.components.FriendAvatar
import com.example.ui.components.dateKey
import com.example.ui.components.formatDateSeparator
import com.example.ui.components.formatMessageTime
import com.example.ui.theme.LocalChatPalette

private val QuickReactions = listOf("❤️", "👍", "😂", "🔥", "🙏")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
  currentUserId: String,
  myDisplayName: String,
  chatRoom: ChatRoom?,
  messagesState: UiState<List<ChatMessage>>,
  isSending: Boolean,
  replyingTo: ChatMessage?,
  editingMessage: ChatMessage?,
  errorBanner: String?,
  showBackButton: Boolean,
  onBack: () -> Unit,
  onSetReplyingTo: (ChatMessage?) -> Unit,
  onSetEditingMessage: (ChatMessage?) -> Unit,
  onSendOrEdit: (String, String, () -> Unit) -> Unit,
  onDeleteMessage: (ChatMessage) -> Unit,
  onReactToMessage: (ChatMessage, String) -> Unit,
  onClearError: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val clipboardManager = LocalClipboardManager.current
  val snackbarHostState = remember { SnackbarHostState() }
  val listState = rememberLazyListState()

  var messageInput by remember { mutableStateOf("") }
  var selectedMessage by remember { mutableStateOf<ChatMessage?>(null) }

  LaunchedEffect(editingMessage?.id) {
    if (editingMessage != null) {
      messageInput = editingMessage.text
    }
  }

  LaunchedEffect(errorBanner) {
    if (errorBanner != null) {
      snackbarHostState.showSnackbar(errorBanner)
      onClearError()
    }
  }

  val messagesList = (messagesState as? UiState.Success)?.data.orEmpty()
  LaunchedEffect(messagesList.size) {
    if (messagesList.isNotEmpty()) {
      listState.animateScrollToItem(messagesList.lastIndex)
    }
  }

  val friendName = chatRoom?.friendName(currentUserId)?.ifBlank { "Dost" } ?: "Dost"
  val friendPhoto = chatRoom?.friendPhoto(currentUserId).orEmpty()

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      TopAppBar(
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
          ),
        navigationIcon = {
          if (showBackButton) {
            IconButton(
              onClick = onBack,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.back_desc),
              )
            }
          }
        },
        title = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            FriendAvatar(photoUrl = friendPhoto, name = friendName, size = 40.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                text = friendName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Rounded.Lock,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(12.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text = stringResource(R.string.chat_private_subtitle),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .imePadding()
          .navigationBarsPadding()
    ) {
      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        when (messagesState) {
          is UiState.Loading -> {
            CircularProgressIndicator(
              modifier = Modifier.align(Alignment.Center),
              color = MaterialTheme.colorScheme.primary,
            )
          }
          is UiState.Error -> {
            Text(
              text = messagesState.message,
              color = MaterialTheme.colorScheme.error,
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.align(Alignment.Center).padding(24.dp),
              textAlign = TextAlign.Center,
            )
          }
          is UiState.Success -> {
            if (messagesList.isEmpty()) {
              EmptyConversationStarter(
                friendName = friendName,
                onQuickMessage = { greeting ->
                  onSendOrEdit(greeting, myDisplayName) {}
                },
              )
            } else {
              LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                items(
                  items = messagesList,
                  key = { it.id },
                ) { message ->
                  val idx = messagesList.indexOf(message)
                  val showDateHeader =
                    idx == 0 ||
                      dateKey(messagesList[idx - 1].createdAt) != dateKey(message.createdAt)

                  if (showDateHeader) {
                    DateSeparatorPill(label = formatDateSeparator(message.createdAt))
                  }

                  MessageBubbleItem(
                    message = message,
                    isMe = message.senderId == currentUserId,
                    onLongPressOrClick = {
                      if (!message.deleted) {
                        selectedMessage = message
                      }
                    },
                  )
                }
              }
            }
          }
        }
      }

      AnimatedVisibility(visible = replyingTo != null || editingMessage != null) {
        val label =
          if (editingMessage != null) "संदेश संपादित करें"
          else "${replyingTo?.senderName ?: ""} को जवाब"
        val preview = editingMessage?.text ?: replyingTo?.text.orEmpty()

        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier.width(4.dp)
                  .height(34.dp)
                  .clip(RoundedCornerShape(2.dp))
                  .background(MaterialTheme.colorScheme.secondary)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
              )
              Text(
                text = preview,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(
              onClick = {
                onSetReplyingTo(null)
                if (editingMessage != null) {
                  onSetEditingMessage(null)
                  messageInput = ""
                }
              }
            ) {
              Icon(imageVector = Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel))
            }
          }
        }
      }

      Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.Bottom,
        ) {
          TextField(
            value = messageInput,
            onValueChange = { messageInput = it.take(2000) },
            placeholder = { Text(stringResource(R.string.message_input_hint)) },
            maxLines = 4,
            shape = RoundedCornerShape(24.dp),
            colors =
              TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
              ),
            modifier = Modifier.weight(1f).testTag("message_input"),
          )

          Spacer(modifier = Modifier.width(8.dp))

          val canSend = messageInput.trim().isNotEmpty() && !isSending && chatRoom != null
          IconButton(
            onClick = {
              onSendOrEdit(messageInput, myDisplayName) { messageInput = "" }
            },
            enabled = canSend,
            modifier =
              Modifier.size(48.dp)
                .clip(CircleShape)
                .background(
                  if (canSend) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.surfaceVariant
                )
                .testTag("send_message_button"),
          ) {
            if (isSending) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp,
              )
            } else {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Send,
                contentDescription = stringResource(R.string.send_message_desc),
                tint =
                  if (canSend) MaterialTheme.colorScheme.onPrimary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }

  val activeMessage = selectedMessage
  if (activeMessage != null) {
    ModalBottomSheet(onDismissRequest = { selectedMessage = null }) {
      Column(
        modifier =
          Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          QuickReactions.forEach { emoji ->
            val isPicked = activeMessage.reaction == emoji
            Surface(
              shape = CircleShape,
              color =
                if (isPicked) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
              modifier =
                Modifier.size(48.dp)
                  .clip(CircleShape)
                  .clickable {
                    onReactToMessage(activeMessage, emoji)
                    selectedMessage = null
                  },
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(text = emoji, style = MaterialTheme.typography.titleLarge)
              }
            }
          }
        }

        ListItem(
          headlineContent = { Text(stringResource(R.string.reply_action)) },
          leadingContent = {
            Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null)
          },
          modifier =
            Modifier.clickable {
              onSetReplyingTo(activeMessage)
              selectedMessage = null
            },
        )

        ListItem(
          headlineContent = { Text(stringResource(R.string.copy_action)) },
          leadingContent = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
          modifier =
            Modifier.clickable {
              clipboardManager.setText(AnnotatedString(activeMessage.text))
              selectedMessage = null
            },
        )

        if (activeMessage.senderId == currentUserId) {
          ListItem(
            headlineContent = { Text(stringResource(R.string.edit_action)) },
            leadingContent = { Icon(Icons.Rounded.Edit, contentDescription = null) },
            modifier =
              Modifier.clickable {
                onSetEditingMessage(activeMessage)
                selectedMessage = null
              },
          )

          ListItem(
            headlineContent = {
              Text(
                text = stringResource(R.string.delete_action),
                color = MaterialTheme.colorScheme.error,
              )
            },
            leadingContent = {
              Icon(
                Icons.Rounded.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
              )
            },
            modifier =
              Modifier.clickable {
                onDeleteMessage(activeMessage)
                selectedMessage = null
              },
          )
        }
      }
    }
  }
}

@Composable
private fun DateSeparatorPill(label: String) {
  Box(
    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubbleItem(
  message: ChatMessage,
  isMe: Boolean,
  onLongPressOrClick: () -> Unit,
) {
  val chatPalette = LocalChatPalette.current
  val bubbleColor =
    if (isMe) chatPalette.outgoingBubble else chatPalette.incomingBubble
  val contentColor =
    if (isMe) chatPalette.onOutgoingBubble else chatPalette.onIncomingBubble
  val bubbleShape =
    if (isMe) RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)
    else RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)

  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = if (isMe) Alignment.End else Alignment.Start,
  ) {
    Surface(
      color = bubbleColor,
      shape = bubbleShape,
      tonalElevation = if (isMe) 0.dp else 1.dp,
      modifier =
        Modifier.widthIn(max = 310.dp)
          .clip(bubbleShape)
          .combinedClickable(
            onClick = onLongPressOrClick,
            onLongClick = onLongPressOrClick,
          ),
    ) {
      Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
        if (message.replyToPreview.isNotBlank() && !message.deleted) {
          Surface(
            color =
              if (isMe) Color.White.copy(alpha = 0.16f)
              else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
          ) {
            Text(
              text = message.replyToPreview,
              style = MaterialTheme.typography.bodySmall,
              color = contentColor.copy(alpha = 0.85f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
          }
        }

        val displayText =
          if (message.deleted) stringResource(R.string.message_deleted_label) else message.text

        Text(
          text = displayText,
          style = MaterialTheme.typography.bodyLarge,
          fontStyle = if (message.deleted) FontStyle.Italic else FontStyle.Normal,
          color = if (message.deleted) contentColor.copy(alpha = 0.65f) else contentColor,
        )

        Spacer(modifier = Modifier.height(4.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.End,
          modifier = Modifier.align(Alignment.End),
        ) {
          if (message.edited && !message.deleted) {
            Text(
              text = "${stringResource(R.string.edited_label)} • ",
              style = MaterialTheme.typography.labelSmall,
              color = contentColor.copy(alpha = 0.72f),
            )
          }
          Text(
            text = formatMessageTime(message.createdAt),
            style = MaterialTheme.typography.labelSmall,
            color = contentColor.copy(alpha = 0.78f),
          )
          if (isMe && !message.deleted) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
              imageVector = Icons.Rounded.DoneAll,
              contentDescription = null,
              tint = contentColor.copy(alpha = 0.85f),
              modifier = Modifier.size(14.dp),
            )
          }
        }
      }
    }

    if (message.reaction.isNotBlank() && !message.deleted) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 1.dp,
        modifier = Modifier.padding(horizontal = 8.dp).padding(top = 2.dp),
      ) {
        Text(
          text = message.reaction,
          style = MaterialTheme.typography.bodySmall,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
      }
    }
  }
}

@Composable
private fun EmptyConversationStarter(
  friendName: String,
  onQuickMessage: (String) -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxSize().padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Text(
      text = "$friendName से ${stringResource(R.string.empty_conversation_title)}",
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onBackground,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = stringResource(R.string.empty_conversation_subtitle),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(18.dp))
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      listOf("नमस्ते! 👋", "कैसे हो?", "क्या हाल है?").forEach { quick ->
        SuggestionChip(
          onClick = { onQuickMessage(quick) },
          label = { Text(quick) },
        )
      }
    }
  }
}
