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
        return Snap(streak, count, p.getInt("goal", 10))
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
        val goal = p.getInt("goal", 10)
        p.edit()
            .putLong("lastDay", today).putInt("streak", streak)
            .putLong("countDay", today).putInt("count", after)
            .apply()
        return Snap(streak, after, goal, goalJustReached = before < goal && after >= goal)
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

/** کارت کوچکِ صفحهٔ اصلی: رگهٔ روزانه + نوار هدف امروز (با لمس، هدف عوض می‌شود) */
@Composable
fun StudyStatsCard() {
    val context = LocalContext.current
    var snap by remember { mutableStateOf(StudyStats.read(context)) }
    var picking by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val frac = animatedFraction(if (snap.goal == 0) 0f else snap.today.toFloat() / snap.goal)
    val noGoal = snap.goal == 0
    val done = !noGoal && snap.today >= snap.goal
    val darkMode = cs.surface.luminance() < 0.5f
    val heroColors = if (darkMode) listOf(Color(0xFF0B3B2E), Color(0xFF136B4F)) else listOf(GreenDark, GreenPrimary)
    val hour = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    val greeting = when {
        hour < 5 -> "شب بخیر"
        hour < 12 -> "صبح بخیر"
        hour < 17 -> "روز بخیر"
        hour < 20 -> "عصر بخیر"
        else -> "شب بخیر"
    }
    val onHero = Color.White
    Card(
        modifier = Modifier.fillMaxWidth().bouncyClickable(MaterialTheme.shapes.large) { picking = true },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = Ds.elevRaised)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().background(Brush.linearGradient(heroColors)).padding(Ds.spaceLg),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(greeting, color = onHero, fontSize = Ds.fsTitle, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(
                    when {
                        noGoal -> "امروز هم یک آزمون بده"
                        done -> "هدف امروز انجام شد ✓"
                        else -> "امروز ${faInt(snap.today)} از ${faInt(snap.goal)} سؤال"
                    },
                    color = onHero.copy(alpha = 0.9f), fontSize = Ds.fsSmall
                )
                Spacer(Modifier.height(Ds.spaceSm))
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(onHero.copy(alpha = 0.18f))
                        .padding(horizontal = Ds.spaceSm, vertical = Ds.spaceXs)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AliveIcon("🔥", size = 16, color = onHero)
                        Spacer(Modifier.width(Ds.spaceXs))
                        Text(
                            if (snap.streak > 0) "${faInt(snap.streak)} روز پیاپی" else "رگهٔ روزانه را شروع کن",
                            fontSize = Ds.fsCaption, fontWeight = FontWeight.Bold, color = onHero
                        )
                    }
                }
            }
            Spacer(Modifier.width(Ds.spaceMd))
            Box(modifier = Modifier.size(66.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val sw = 8.dp.toPx()
                    val arcSize = Size(size.width - sw, size.height - sw)
                    val topLeft = Offset(sw / 2f, sw / 2f)
                    drawArc(
                        color = Color.White.copy(alpha = 0.25f), startAngle = -90f, sweepAngle = 360f, useCenter = false,
                        topLeft = topLeft, size = arcSize, style = Stroke(width = sw, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = Color.White, startAngle = -90f, sweepAngle = 360f * (if (noGoal) 0f else frac.coerceIn(0f, 1f)), useCenter = false,
                        topLeft = topLeft, size = arcSize, style = Stroke(width = sw, cap = StrokeCap.Round)
                    )
                }
                Text(
                    if (noGoal) faInt(snap.streak) else faInt((frac * 100).toInt().coerceIn(0, 100)) + "٪",
                    color = onHero, fontSize = Ds.fsSmall, fontWeight = FontWeight.Bold
                )
            }
        }
    }
    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("هدف روزانه (تعداد سؤال)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Ds.spaceSm)) {
                    StudyStats.GOALS.forEach { g ->
                        SelectRow(selected = snap.goal == g, title = if (g == 0) "بدون سؤال" else "${faInt(g)} سؤال در روز") {
                            StudyStats.setGoal(context, g)
                            snap = StudyStats.read(context)
                            picking = false
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picking = false }) { Text("بستن") } }
        )
    }
}
