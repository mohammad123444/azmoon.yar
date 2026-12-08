package com.example.quizapp.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue

/**
 * رنگ برند برنامه: کاربر در تنظیمات یکی از چند پالت را انتخاب می‌کند.
 * نام‌های Green* برای سازگاری با کدهای قبلی مانده‌اند، ولی حالا از پالت فعال خوانده می‌شوند.
 */
class Palette(
    val id: Int,
    val label: String,
    val primary: Color,
    val dark: Color,
    val light: Color,
    val surfaceVariant: Color,
    val outlineVariant: Color,
    val primaryDarkMode: Color,
    val onPrimaryDark: Color,
    val containerDark: Color,
    val onContainerDark: Color,
    val backgroundDark: Color,
    val surfaceDark: Color,
    val surfaceVariantDark: Color,
    val outlineVariantDark: Color
) {
    companion object {
        val Emerald = Palette(
            0, "زمردی", Color(0xFF0F8B63), Color(0xFF0A4D38), Color(0xFFDDF3EA), Color(0xFFE9EFEC), Color(0xFFDCE4E0),
            Color(0xFF4FD1A1), Color(0xFF00281A), Color(0xFF17382C), Color(0xFFBDEBD6),
            Color(0xFF0E1311), Color(0xFF151B18), Color(0xFF212925), Color(0xFF36403B)
        )
        val Blue = Palette(
            1, "آبی", Color(0xFF1565C0), Color(0xFF0D3B73), Color(0xFFDCE9F9), Color(0xFFE8EEF5), Color(0xFFDAE3EE),
            Color(0xFF7DB4F5), Color(0xFF00294F), Color(0xFF16314F), Color(0xFFC9DDF7),
            Color(0xFF0E1216), Color(0xFF151A20), Color(0xFF202A35), Color(0xFF35404D)
        )
        val Purple = Palette(
            2, "بنفش", Color(0xFF6A4BC4), Color(0xFF3F2A82), Color(0xFFE8E1F8), Color(0xFFEEEBF4), Color(0xFFE0DCEA),
            Color(0xFFB7A2F2), Color(0xFF2A1566), Color(0xFF2D2450), Color(0xFFDDD3F7),
            Color(0xFF130F18), Color(0xFF1A1620), Color(0xFF28232F), Color(0xFF403A4A)
        )
        val Orange = Palette(
            3, "نارنجی", Color(0xFFC2541A), Color(0xFF7A3208), Color(0xFFFBE6D8), Color(0xFFF3ECE7), Color(0xFFE7DDD5),
            Color(0xFFF5A66B), Color(0xFF4A1F00), Color(0xFF4A2A14), Color(0xFFFAD9C2),
            Color(0xFF15110E), Color(0xFF1C1713), Color(0xFF2E2620), Color(0xFF4A3F37)
        )
        val all: List<Palette> = listOf(Emerald, Blue, Purple, Orange)
        fun of(id: Int): Palette = all.firstOrNull { it.id == id } ?: Emerald
    }
}

/** پالت فعال؛ با تغییرش همهٔ صفحه‌هایی که رنگ را می‌خوانند دوباره ساخته می‌شوند */
object Brand {
    var palette: Palette by androidx.compose.runtime.mutableStateOf(Palette.Emerald)
}

val GreenPrimary: Color get() = Brand.palette.primary
val GreenDark: Color get() = Brand.palette.dark
val GreenLight: Color get() = Brand.palette.light
val BlueSecondary = Color(0xFF6EC3F4)
val LinkBlue = Color(0xFF0277BD)
val GreenPrimaryDarkMode: Color get() = Brand.palette.primaryDarkMode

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
