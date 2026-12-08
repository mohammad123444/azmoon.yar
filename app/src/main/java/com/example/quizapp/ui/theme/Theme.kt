package com.example.quizapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private fun lightScheme(p: Palette) = lightColorScheme(
    primary = p.primary,
    onPrimary = Color.White,
    primaryContainer = p.light,
    onPrimaryContainer = p.dark,
    secondary = BlueSecondary,
    onSecondary = Color.Black,
    // رنگ تأکید گرم: فقط برای اقدام‌های اصلی (tertiaryContainer) و متن‌های برجسته (tertiary)
    tertiary = AccentText,
    onTertiary = Color.White,
    tertiaryContainer = AccentLight,
    onTertiaryContainer = OnAccentLight,
    background = Color(0xFFF7F6F3),
    onBackground = Color(0xFF191C1A),
    surface = Color.White,
    onSurface = Color(0xFF191C1A),
    surfaceVariant = p.surfaceVariant,
    onSurfaceVariant = Color(0xFF444C47),
    outline = Color(0xFF86908A),
    outlineVariant = p.outlineVariant
)

private fun darkScheme(p: Palette) = darkColorScheme(
    primary = p.primaryDarkMode,
    onPrimary = p.onPrimaryDark,
    primaryContainer = p.containerDark,
    onPrimaryContainer = p.onContainerDark,
    secondary = BlueSecondary,
    onSecondary = Color.Black,
    tertiary = AccentTextDark,
    onTertiary = Color(0xFF3B2600),
    tertiaryContainer = AccentDark,
    onTertiaryContainer = OnAccentDark,
    background = p.backgroundDark,
    onBackground = Color(0xFFE1E6E3),
    surface = p.surfaceDark,
    onSurface = Color(0xFFE1E6E3),
    surfaceVariant = p.surfaceVariantDark,
    onSurfaceVariant = Color(0xFFC0C9C3),
    outline = Color(0xFF7E8883),
    outlineVariant = p.outlineVariantDark
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/**
 * فونت وزیرمتن از assets/fonts (هنگام بیلد توسط downloadFonts دانلود می‌شود).
 * اگر فایل‌ها نبودند یا خراب بودند، فونت سیستم می‌ماند و برنامه خراب نمی‌شود.
 */
private fun loadFaFamily(ctx: Context): FontFamily? = try {
    val names = ctx.assets.list("fonts")?.toSet() ?: emptySet()
    fun f(file: String, w: FontWeight): Font? =
        if (file in names) Font(path = "fonts/$file", assetManager = ctx.assets, weight = w) else null
    val list = listOfNotNull(
        f("Vazirmatn-Regular.ttf", FontWeight.Normal),
        f("Vazirmatn-Medium.ttf", FontWeight.Medium),
        f("Vazirmatn-SemiBold.ttf", FontWeight.SemiBold),
        f("Vazirmatn-Bold.ttf", FontWeight.Bold)
    )
    if (list.isEmpty()) null else FontFamily(list)
} catch (e: Throwable) {
    null
}

@Composable
fun QuizAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val ctx = LocalContext.current
    val typography = remember(ctx) { appTypography(loadFaFamily(ctx)) }
    val palette = Brand.palette
    val scheme = remember(darkTheme, palette) { if (darkTheme) darkScheme(palette) else lightScheme(palette) }
    MaterialTheme(
        colorScheme = scheme,
        typography = typography,
        shapes = AppShapes,
        content = content
    )
}
