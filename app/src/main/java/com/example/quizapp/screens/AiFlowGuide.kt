package com.example.quizapp.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.PendingAi
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenLight
import com.example.quizapp.ui.theme.GreenPrimary

private val FLOW_STEPS = listOf(
    "فایل را بفرستید" to "دکمهٔ «ارسال» را بزنید؛ پیام آمادهٔ همراه فایل خودکار کپی می‌شود.",
    "در برنامهٔ هوش مصنوعی" to "فایل را انتخاب کنید، پیام کپی‌شده را بچسبانید و بفرستید.",
    "جواب را کپی کنید" to "بلاک‌های کد (سوال‌ها و پاسخ‌ها) را کپی کنید.",
    "به آزمون‌یار برگردید" to "«جواب را گرفتید؟» را بزنید یا در ویرایشگر آزمون «دریافت سوال/پاسخ» را بزنید؛ پیش از ذخیره یک بار بررسی کنید."
)

/**
 * راهنمای چهار مرحله‌ایِ «ارسال به هوش مصنوعی ← ساخت آزمون».
 * current: مرحلهٔ فعلی (۱ تا ۴) برای پررنگ‌کردن؛ ۰ یعنی همه یکسان.
 */
@Composable
fun AiFlowGuide(current: Int = 0, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FLOW_STEPS.forEachIndexed { i, (title, desc) ->
            val n = i + 1
            val active = current == 0 || current == n
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier.size(26.dp).clip(CircleShape)
                        .background(if (current == n) GreenPrimary else if (n < current) GreenDark else MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        (if (n < current) "✓" else com.example.quizapp.GradeFmt.fa(n.toString())),
                        color = if (current == n || n < current) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp, fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.padding(horizontal = 5.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, fontSize = 14.sp)
                    Text(desc, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
        }
    }
}

/**
 * نوار «جواب هوش مصنوعی را گرفتید؟» وقتی فایلی ارسال شده و مقصدش (کتاب و فصل) نگه داشته شده است.
 * نمایش داده نمی‌شود مگر بعد از یک ارسال؛ پیامِ خودکار و بی‌اجازه‌ای در کار نیست.
 */
@Composable
fun PendingAiBanner(onGo: (book: String, chapter: String) -> Unit) {
    val context = LocalContext.current
    var target by remember { mutableStateOf(PendingAi.target(context)) }
    val t = target ?: return
    Row(
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(GreenLight)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            "جواب هوش مصنوعی را گرفتید؟",
            color = GreenDark, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Button(
            onClick = { PendingAi.clear(context); target = null; onGo(t.first, t.second) },
            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            modifier = Modifier.height(38.dp)
        ) { Text("📥 ساخت آزمون", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        TextButton(
            onClick = { PendingAi.clear(context); target = null },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
        ) { Text("✕", color = GreenDark) }
    }
}
