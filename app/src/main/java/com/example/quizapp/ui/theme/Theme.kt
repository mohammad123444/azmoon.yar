package com.example.quizapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = GreenPrimary,
    onPrimary = Color.White,
    primaryContainer = GreenLight,
    onPrimaryContainer = GreenDark,
    secondary = BlueSecondary,
    onSecondary = Color.Black,
    background = Color(0xFFF4F7F5),
    onBackground = Color(0xFF191C1A),
    surface = Color.White,
    onSurface = Color(0xFF191C1A),
    surfaceVariant = Color(0xFFE8EEEA),
    onSurfaceVariant = Color(0xFF444C47),
    outline = Color(0xFF86908A),
    outlineVariant = Color(0xFFD5DDD8)
)

private val DarkColors = darkColorScheme(
    primary = GreenPrimaryDarkMode,
    onPrimary = Color(0xFF00210B),
    primaryContainer = Color(0xFF1E3A27),
    onPrimaryContainer = Color(0xFFBFE8C8),
    secondary = BlueSecondary,
    onSecondary = Color.Black,
    background = Color(0xFF0F1412),
    onBackground = Color(0xFFE1E6E3),
    surface = Color(0xFF171D1A),
    onSurface = Color(0xFFE1E6E3),
    surfaceVariant = Color(0xFF242C28),
    onSurfaceVariant = Color(0xFFC0C9C3),
    outline = Color(0xFF7E8883),
    outlineVariant = Color(0xFF36403B)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun QuizAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
