package com.example.quizapp.ui.theme

import androidx.compose.ui.graphics.Color

val GreenPrimary = Color(0xFF2E7D32)
val GreenDark = Color(0xFF1B5E20)
val GreenLight = Color(0xFFE8F5E9)
val BlueSecondary = Color(0xFF4FC3F7)
val LinkBlue = Color(0xFF0277BD)
val GreenPrimaryDarkMode = Color(0xFF66BB6A)

// ---------------------------------------------------------------------------
// پالت معنایی یکدست: خطا، هشدار، اطلاعات، موفقیت، و خاکستری‌های خنثی.
// هر صفحه باید از همین‌ها استفاده کند، نه رنگ مستقیم.
// ---------------------------------------------------------------------------

/** قرمز اصلی برای خطا، دکمهٔ «اشتباه» و حذف */
val Danger = Color(0xFFC62828)
val DangerLight = Color(0xFFFFEBEE)
val InfoText = Color(0xFF0D47A1)
val InfoLight = Color(0xFFE3F2FD)
val WarnLight = Color(0xFFFFF8E1)
val NeutralBg = Color(0xFFE0E0E0)
val NeutralText = Color(0xFF757575)
val NeutralDisabled = Color(0xFF9E9E9E)

/** رنگ زمینه و متنِ یک پیام معنایی؛ در حالت شب خودکار تیره می‌شود */
class Tone(val container: Color, val content: Color)

object Tones {
    @androidx.compose.runtime.Composable
    private fun dark() = androidx.compose.foundation.isSystemInDarkTheme()

    @androidx.compose.runtime.Composable
    fun success() = if (dark()) Tone(Color(0xFF1E3A27), Color(0xFFBFE8C8)) else Tone(Color(0xFFE8F5E9), Color(0xFF1B5E20))

    @androidx.compose.runtime.Composable
    fun warn() = if (dark()) Tone(Color(0xFF3E3418), Color(0xFFFFE082)) else Tone(Color(0xFFFFF3CD), Color(0xFF5D4300))

    @androidx.compose.runtime.Composable
    fun error() = if (dark()) Tone(Color(0xFF4A1F1F), Color(0xFFFFB4AB)) else Tone(Color(0xFFFDE7E7), Color(0xFF8B1A1A))

    @androidx.compose.runtime.Composable
    fun info() = if (dark()) Tone(Color(0xFF16324A), Color(0xFF90CAF9)) else Tone(InfoLight, InfoText)
}

/** رنگ مشترک کادرهای آبی‌کمرنگ (نوار جست‌وجو، راه‌های دریافت) */
@androidx.compose.runtime.Composable
fun boxBlue(): Color =
    if (androidx.compose.foundation.isSystemInDarkTheme()) Color(0xFF1B3040) else Color(0xFFE1F2FB)
