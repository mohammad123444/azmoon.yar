package com.example.quizapp.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.ui.theme.Tones

/** پیامِ تشویقیِ هر سطح نمره (برای نمرهٔ پایین هم مهربان و سازنده) */
private fun praise(percent: Int): Pair<String, String> = when {
    percent >= 90 -> "عالی بود! 🏆" to "نتیجهٔ درخشانی گرفتید؛ همین مسیر را ادامه دهید."
    percent >= 70 -> "آفرین! 👏" to "نتیجهٔ خیلی خوبی بود؛ کمی مرور، کامل‌ترش می‌کند."
    percent >= 50 -> "راه خوبی در پیش دارید 🌱" to "با مرور اشتباه‌ها، دفعهٔ بعد نمره‌تان بالاتر می‌رود."
    else -> "ناامید نشوید 💪" to "اشتباه‌ها بهترین معلم‌اند؛ مرورشان کنید و دوباره امتحان بدهید."
}

/** حلقهٔ نمره: با انیمیشن پر می‌شود و درصد از صفر شمرده می‌شود */
@Composable
fun ScoreCelebration(correct: Int, total: Int, wrong: Int) {
    val cs = MaterialTheme.colorScheme
    val percent = if (total == 0) 0 else correct * 100 / total
    val tone = when {
        percent >= 70 -> cs.primary
        percent >= 50 -> Tones.warn().content
        else -> Tones.error().content
    }
    val track = cs.surfaceVariant
    val frac = animatedFraction(percent / 100f)
    val shown = animatedCount(percent)
    val (title, sub) = praise(percent)

    PopIn {
        Box(modifier = Modifier.size(184.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                val stroke = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                drawArc(color = track, startAngle = -90f, sweepAngle = 360f, useCenter = false, style = stroke)
                if (frac > 0f) {
                    drawArc(color = tone, startAngle = -90f, sweepAngle = 360f * frac, useCenter = false, style = stroke)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${faInt(shown)}٪", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = tone)
                Text("${faInt(correct)} از ${faInt(total)}", fontSize = Ds.fsBody, color = cs.onSurfaceVariant)
            }
        }
    }
    Spacer(Modifier.height(Ds.spaceLg))
    StaggerIn(1) {
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    }
    Spacer(Modifier.height(Ds.spaceXs))
    StaggerIn(2) {
        Text(sub, fontSize = Ds.fsBody, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
    }
    Spacer(Modifier.height(Ds.spaceMd))
    StaggerIn(3) {
        Row(horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm)) {
            val ok = Tones.success()
            val bad = Tones.error()
            Pill("✅ صحیح: ${faInt(correct)}", container = ok.container, content = ok.content)
            Pill("❌ اشتباه: ${faInt(wrong)}", container = bad.container, content = bad.content)
        }
    }
}

/** خلاصهٔ رگه و هدف امروز، زیر نمرهٔ پایان آزمون */
@Composable
fun StreakResultChip(stats: StudyStats.Snap) {
    val warn = Tones.warn()
    val msg = buildString {
        append("🔥 ${faInt(stats.streak)} روز پیاپی")
        if (stats.goal > 0) append(if (stats.goalJustReached) "  ·  هدف امروز انجام شد ✓" else "  ·  امروز ${faInt(stats.today)} از ${faInt(stats.goal)} سؤال")
    }
    StaggerIn(4) { Pill(msg, container = warn.container, content = warn.content) }
}
