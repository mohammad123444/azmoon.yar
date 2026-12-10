package com.example.quizapp.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.quizapp.ui.theme.Tones
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenPrimary

/**
 * رگهٔ روزانه و هدف روزانه. فقط روی خود گوشی (SharedPreferences) ذخیره می‌شود.
 * رگه: چند روزِ پشت‌سرهم حداقل یک آزمون تمام شده. هدف: تعداد سؤال در هر روز.
 */
object StudyStats {
    class Snap(val streak: Int, val today: Int, val goal: Int, val goalJustReached: Boolean = false)

    private const val PREFS = "study_stats"
    /** ۰ = «بدون سؤال»: فقط رگهٔ روزانه، بدون هدفِ تعداد سؤال */
    val GOALS = listOf(0, 5, 10, 20, 30)

    private fun dayNumber(): Long {
        val now = System.currentTimeMillis()
        return (now + java.util.TimeZone.getDefault().getOffset(now)) / 86_400_000L
    }

    fun read(context: Context): Snap {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val today = dayNumber()
        val last = p.getLong("lastDay", -10L)
        val streak = if (last >= today - 1) p.getInt("streak", 0) else 0
        val count = if (p.getLong("countDay", -10L) == today) p.getInt("count", 0) else 0
        return Snap(streak, count, 0)
    }

    /** پایان یک آزمون را ثبت می‌کند و وضعیتِ تازه را برمی‌گرداند */
    fun record(context: Context, answered: Int): Snap {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val today = dayNumber()
        val last = p.getLong("lastDay", -10L)
        val oldStreak = p.getInt("streak", 0)
        val streak = when {
            last == today -> maxOf(oldStreak, 1)
            last == today - 1 -> oldStreak + 1
            else -> 1
        }
        val before = if (p.getLong("countDay", -10L) == today) p.getInt("count", 0) else 0
        val after = before + answered.coerceAtLeast(0)
        p.edit()
            .putLong("lastDay", today).putInt("streak", streak)
            .putLong("countDay", today).putInt("count", after)
            .apply()
        return Snap(streak, after, 0)
    }

    /** رگه و هدف برای پشتیبان‌گیری (JSON) */
    fun exportRaw(context: Context): String {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return org.json.JSONObject()
            .put("streak", p.getInt("streak", 0)).put("lastDay", p.getLong("lastDay", -10L))
            .put("count", p.getInt("count", 0)).put("countDay", p.getLong("countDay", -10L))
            .put("goal", p.getInt("goal", 10)).put("hasGoal", p.contains("goal"))
            .toString()
    }

    /** ادغام: رگهٔ تازه‌تر می‌ماند؛ هدفِ پشتیبان فقط اگر این گوشی هدفی انتخاب نکرده باشد گرفته می‌شود */
    fun importRaw(context: Context, raw: String) {
        val o = try { org.json.JSONObject(raw) } catch (e: Exception) { return }
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val e = p.edit()
        if (o.optLong("lastDay", -10L) > p.getLong("lastDay", -10L)) {
            e.putInt("streak", o.optInt("streak", 0)).putLong("lastDay", o.optLong("lastDay", -10L))
        }
        if (o.optLong("countDay", -10L) > p.getLong("countDay", -10L)) {
            e.putInt("count", o.optInt("count", 0)).putLong("countDay", o.optLong("countDay", -10L))
        }
        if (o.optBoolean("hasGoal", false) && !p.contains("goal")) e.putInt("goal", o.optInt("goal", 10).coerceIn(0, 500))
        e.apply()
    }

    fun setGoal(context: Context, goal: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("goal", goal).apply()
    }
}

/** جمله‌های انگیزشیِ کوتاه؛ هر بار که صفحهٔ «آزمون‌ها» باز می‌شود یکی به‌صورت تصادفی نشان داده می‌شود */
object Motivation {
    val lines = listOf(
        "هر روز یک قدم کوچک، آخرش یک مسیر بزرگ.",
        "امروز کمی بیشتر از دیروز بلد باش.",
        "تلاش امروزت، نمرهٔ فرداست.",
        "شروع کردن نصف راه است؛ همین الان شروع کن.",
        "اشتباه، یعنی داری یاد می‌گیری.",
        "کسی که تمرین می‌کند، عقب نمی‌ماند.",
        "آرام ولی پیوسته؛ پیروز همیشه مداومت است.",
        "هر سؤالی که حل می‌کنی، تو را قوی‌تر می‌کند.",
        "به خودت باور داشته باش؛ تو از پسش برمی‌آیی.",
        "موفقیت، مجموعهٔ تلاش‌های کوچکِ هر روز است.",
        "امروز را از دست نده؛ فردا به آن نیاز داری.",
        "سخت است؟ یعنی داری رشد می‌کنی.",
        "یک آزمون دیگر، یک گام نزدیک‌تر به هدف.",
        "دانایی، بهترین سرمایه‌ای است که هیچ‌وقت کم نمی‌شود.",
        "هیچ‌کس یک‌شبه استاد نشده؛ ادامه بده.",
        "تمرکز کن؛ ده دقیقهٔ خوب از یک ساعت بی‌حواسی بهتر است.",
        "از اشتباه‌هایت نترس؛ از آن‌ها بیاموز.",
        "هدفت را بنویس و قدم‌به‌قدم برو.",
        "امروز بهترین زمان برای شروع است.",
        "یادگیری مسابقه نیست؛ فقط از دیروزِ خودت جلو بیفت.",
        "پشتکار، کلید هر دری است.",
        "کم‌کم هم که باشد، هر روز بخوان.",
        "مرور امروز، آرامشِ شبِ امتحان.",
        "تو توانایی‌ات از چیزی که فکر می‌کنی بیشتر است.",
        "هر پاسخ درست، نتیجهٔ ساعت‌ها تلاشِ دیده‌نشده است.",
        "خسته شدی؟ استراحت کن، ولی تسلیم نشو.",
        "امروز یک سؤال سخت را انتخاب کن و حلش کن.",
        "آینده را همین امروز می‌سازند.",
        "هرچه بیشتر تمرین کنی، آسان‌تر می‌شود.",
        "با انگیزه شروع کن، با عادت ادامه بده.",
        "برنده کسی است که یک بار بیشتر از بقیه تلاش کند.",
        "علم را با صبر می‌آموزند، نه با عجله.",
        "امروز هم فرصتی است برای بهتر شدن.",
        "نمرهٔ خوب، دوستِ کسی است که مرور می‌کند.",
        "قدم اول را بردار؛ بقیه‌اش راه می‌افتد.",
    )
}

/**
 * کارت اولِ صفحهٔ «آزمون‌ها»: سلام، «روز هفته  تاریخ شمسی» در یک خط و یک جملهٔ انگیزشیِ تصادفی.
 * کادر جستجو دیگر اینجا نیست؛ روبه‌روی عنوان «آزمون‌های من» است (HomeScreen).
 */
@Composable
fun StudyStatsCard() {
    val hour = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    val date = remember { com.example.quizapp.PersianDate.parts(System.currentTimeMillis()) }
    val numericDate = remember { com.example.quizapp.PersianDate.format(System.currentTimeMillis()) }
    val cs = MaterialTheme.colorScheme
    val darkMode = cs.surface.luminance() < 0.5f
    val heroColors = if (darkMode) listOf(Color(0xFF0B3B2E), Color(0xFF136B4F)) else listOf(GreenDark, GreenPrimary)
    val greeting = when {
        hour < 5 -> "شب بخیر"
        hour < 12 -> "صبح بخیر"
        hour < 16 -> "ظهر بخیر"
        hour < 20 -> "عصر بخیر"
        else -> "شب بخیر"
    }
    // با چرخاندن گوشی عوض نشود؛ با هر بار آمدن به صفحه یک جملهٔ تازه
    val quoteIndex = androidx.compose.runtime.saveable.rememberSaveable { Motivation.lines.indices.random() }
    val quote = Motivation.lines[quoteIndex.coerceIn(0, Motivation.lines.lastIndex)]
    val onHero = Color.White
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = Ds.elevRaised)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().background(Brush.linearGradient(heroColors)).padding(Ds.spaceLg)
        ) {
            Text(greeting, color = onHero, fontSize = Ds.fsTitle, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(
                date.weekday + "\u00A0\u00A0\u00A0\u00A0\u00A0" + numericDate,
                color = onHero.copy(alpha = 0.9f), fontSize = Ds.fsSmall, maxLines = 1
            )
            Spacer(Modifier.height(Ds.spaceSm))
            Text(
                "✨ " + quote,
                color = onHero, fontSize = Ds.fsBody, fontWeight = FontWeight.Medium,
                maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
    }
}
