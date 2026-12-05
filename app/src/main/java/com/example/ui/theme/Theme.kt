package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class ChatPalette(
  val outgoingBubble: Color,
  val onOutgoingBubble: Color,
  val incomingBubble: Color,
  val onIncomingBubble: Color,
)

val LocalChatPalette = staticCompositionLocalOf {
  ChatPalette(
    outgoingBubble = OutgoingBubbleLight,
    onOutgoingBubble = Color.White,
    incomingBubble = IncomingBubbleLight,
    onIncomingBubble = CharcoalText,
  )
}

private val LightColorScheme =
  lightColorScheme(
    primary = DeepTealPrimary,
    onPrimary = Color.White,
    primaryContainer = TealContainerLight,
    onPrimaryContainer = OnTealContainerLight,
    secondary = WarmCoralSecondary,
    onSecondary = Color.White,
    secondaryContainer = CoralContainerLight,
    onSecondaryContainer = OnCoralContainerLight,
    background = IvoryBackground,
    onBackground = CharcoalText,
    surface = WarmWhiteSurface,
    onSurface = CharcoalText,
    surfaceVariant = WarmSandSurface,
    onSurfaceVariant = MutedSlateText,
    surfaceContainerHigh = WarmSandHigh,
    outline = SubtleOutlineLight,
    error = ErrorRedLight,
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = LuminousTealDark,
    onPrimary = OnTealDark,
    primaryContainer = TealContainerDark,
    onPrimaryContainer = OnTealContainerDark,
    secondary = SoftCoralDark,
    onSecondary = Color(0xFF3E1807),
    secondaryContainer = CoralContainerDark,
    onSecondaryContainer = OnCoralContainerDark,
    background = CharcoalBackground,
    onBackground = OffWhiteText,
    surface = SlateSurface,
    onSurface = OffWhiteText,
    surfaceVariant = SlateHighSurface,
    onSurfaceVariant = MutedGrayText,
    surfaceContainerHigh = SlateHighSurface,
    outline = SubtleOutlineDark,
    error = ErrorRedDark,
  )

val BaatCheetShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
  )

@Composable
fun BaatCheetTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val chatPalette =
    if (darkTheme) {
      ChatPalette(
        outgoingBubble = OutgoingBubbleDark,
        onOutgoingBubble = Color(0xFFEBF9FA),
        incomingBubble = IncomingBubbleDark,
        onIncomingBubble = OffWhiteText,
      )
    } else {
      ChatPalette(
        outgoingBubble = OutgoingBubbleLight,
        onOutgoingBubble = Color.White,
        incomingBubble = IncomingBubbleLight,
        onIncomingBubble = CharcoalText,
      )
    }

  CompositionLocalProvider(LocalChatPalette provides chatPalette) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = BaatCheetTypography,
      shapes = BaatCheetShapes,
      content = content,
    )
  }
}
