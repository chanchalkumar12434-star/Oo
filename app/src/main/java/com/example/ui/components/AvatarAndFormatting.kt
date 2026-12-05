package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val AvatarColors =
  listOf(
    Color(0xFF096572),
    Color(0xFFD65B2B),
    Color(0xFF2B6CB0),
    Color(0xFF6B46C1),
    Color(0xFF2F855A),
    Color(0xFFB7791F),
  )

@Composable
fun FriendAvatar(
  photoUrl: String,
  name: String,
  size: Dp = 48.dp,
  modifier: Modifier = Modifier,
) {
  val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "D"
  val bgColor = AvatarColors[abs(name.hashCode()) % AvatarColors.size]

  Box(
    modifier = modifier.size(size).clip(CircleShape).background(bgColor),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = initial,
      color = Color.White,
      fontSize = (size.value * 0.42f).sp,
      fontWeight = FontWeight.Bold,
    )
    if (photoUrl.isNotBlank()) {
      AsyncImage(
        model = photoUrl,
        contentDescription = "$name avatar",
        modifier = Modifier.size(size).clip(CircleShape),
        contentScale = ContentScale.Crop,
      )
    }
  }
}

fun formatRelativeTime(timestamp: Timestamp?): String {
  val date = timestamp?.toDate() ?: return "अभी"
  val now = System.currentTimeMillis()
  val diffMinutes = (now - date.time) / 60_000L
  return when {
    diffMinutes < 1 -> "अभी"
    diffMinutes < 60 -> "$diffMinutes मि."
    isSameDay(date, Date(now)) ->
      SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
    isYesterday(date, Date(now)) -> "कल"
    else -> SimpleDateFormat("dd MMM", Locale.getDefault()).format(date)
  }
}

fun formatMessageTime(timestamp: Timestamp?): String {
  val date = timestamp?.toDate() ?: Date()
  return SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
}

fun formatDateSeparator(timestamp: Timestamp?): String {
  val date = timestamp?.toDate() ?: Date()
  val now = Date()
  return when {
    isSameDay(date, now) -> "आज"
    isYesterday(date, now) -> "कल"
    else -> SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(date)
  }
}

fun dateKey(timestamp: Timestamp?): String {
  val date = timestamp?.toDate() ?: Date()
  return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)
}

private fun isSameDay(a: Date, b: Date): Boolean {
  val calA = Calendar.getInstance().apply { time = a }
  val calB = Calendar.getInstance().apply { time = b }
  return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
    calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
}

private fun isYesterday(date: Date, now: Date): Boolean {
  val calYesterday =
    Calendar.getInstance().apply {
      time = now
      add(Calendar.DAY_OF_YEAR, -1)
    }
  val calDate = Calendar.getInstance().apply { time = date }
  return calDate.get(Calendar.YEAR) == calYesterday.get(Calendar.YEAR) &&
    calDate.get(Calendar.DAY_OF_YEAR) == calYesterday.get(Calendar.DAY_OF_YEAR)
}
