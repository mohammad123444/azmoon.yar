package com.example.quizapp.ui.theme

import androidx.compose.ui.graphics.Color

val GreenPrimary = Color(0xFF0F8B63)
val GreenDark = Color(0xFF0A4D38)
val GreenLight = Color(0xFFDDF3EA)
val BlueSecondary = Color(0xFF6EC3F4)
val LinkBlue = Color(0xFF0277BD)
val GreenPrimaryDarkMode = Color(0xFF4FD1A1)

// رنگ تأکید گرم (کهربایی): دکمهٔ اصلیِ هر صفحه. سبز همچنان رنگ برند و بقیهٔ دکمه‌هاست.
val AccentLight = Color(0xFFFFC857)
val OnAccentLight = Color(0xFF3B2600)
val AccentText = Color(0xFF8A5100)
val AccentDark = Color(0xFFF5A623)
val OnAccentDark = Color(0xFF2B1B00)
val AccentTextDark = Color(0xFFFFC266)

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
    fun success() = if (dark()) Tone(Color(0xFF17382C), Color(0xFFBDEBD6)) else Tone(Color(0xFFDDF3EA), Color(0xFF0A4D38))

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
