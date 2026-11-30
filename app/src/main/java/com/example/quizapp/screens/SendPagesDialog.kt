package com.example.quizapp.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.quizapp.ExamPrompts
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenLight
import com.example.quizapp.ui.theme.GreenPrimary
import kotlinx.coroutines.launch

/**
 * ارسال بخشی از فایل‌های آزمون / کتاب: از صفحهٔ … تا صفحهٔ … به هر برنامه‌ای (تلگرام، ایتا، واتساپ و ...).
 * در کتابخانه (withPrompts) پیام همراه فایل برای هوش مصنوعی هم با چند انتخاب ساده ساخته می‌شود.
 */
@Composable
fun SendPagesDialog(
    files: List<String>, currentPage: Int, baseName: String, onDismiss: () -> Unit, dir: java.io.File? = null,
    withPrompts: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var total by remember { mutableStateOf(0) }
    var loaded by remember { mutableStateOf(false) }
    var from by remember { mutableStateOf("") }
    var to by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    // پیام همراه فایل (فقط در کتابخانه): با انتخاب‌ها ساخته می‌شود و آخرین انتخاب‌ها یادآوری می‌شود
    val prefs = remember { context.getSharedPreferences("library", android.content.Context.MODE_PRIVATE) }
    var tickTest by remember { mutableStateOf(withPrompts && prefs.getBoolean("p_test", false)) }
    var tickEssay by remember { mutableStateOf(withPrompts && prefs.getBoolean("p_essay", false)) }
    var tickAnswers by remember { mutableStateOf(withPrompts && prefs.getBoolean("p_answers", false)) }
    var tickAnalysis by remember { mutableStateOf(withPrompts && prefs.getBoolean("p_analysis", false)) }
    var tickSummary by remember { mutableStateOf(withPrompts && prefs.getBoolean("p_summary", false)) }
    var countTest by remember { mutableStateOf(prefs.getString("p_ntest", "20") ?: "20") }
    var countEssay by remember { mutableStateOf(prefs.getString("p_nessay", "10") ?: "10") }
    var promptText by remember { mutableStateOf("") }

    fun regen() {
        if (!withPrompts) return
        promptText = ExamPrompts.build(
            test = if (tickTest) (countTest.toIntOrNull() ?: 0) else 0,
            essay = if (tickEssay) (countEssay.toIntOrNull() ?: 0) else 0,
            answers = tickAnswers,
            analysis = tickAnalysis,
            summary = tickSummary
        )
        prefs.edit()
            .putBoolean("p_test", tickTest).putBoolean("p_essay", tickEssay)
            .putBoolean("p_answers", tickAnswers).putBoolean("p_analysis", tickAnalysis)
            .putBoolean("p_summary", tickSummary)
            .putString("p_ntest", countTest).putString("p_nessay", countEssay)
            .apply()
    }
    LaunchedEffect(Unit) { regen() }

    LaunchedEffect(files) {
        total = countExamPages(context, files, dir)
        if (total > 0) {
            from = "1"
            to = total.toString()
        }
        loaded = true
    }

    val f = from.toIntOrNull()
    val t = to.toIntOrNull()
    val rangeOk = total > 0 && f != null && t != null && f >= 1 && t <= total && f <= t
    val ready = loaded && total > 0

    fun send() {
        if (!rangeOk || f == null || t == null) {
            Toast.makeText(context, "صفحه‌ها را درست بنویسید (۱ تا $total)", Toast.LENGTH_LONG).show()
            return
        }
        scope.launch {
            busy = true
            val msg = if (withPrompts && promptText.isNotBlank()) promptText.trim() else baseName
            if (withPrompts && promptText.isNotBlank()) {
                try {
                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("prompt", msg))
                    Toast.makeText(context, "پیام کپی شد", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) { }
            }
            val err = shareExamFilesRange(context, files, f, t, "ارسال صفحه‌های $f تا $t", msg, dir)
            busy = false
            if (err != null) Toast.makeText(context, err, Toast.LENGTH_LONG).show() else onDismiss()
        }
    }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 700.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column {
                // ---- سربرگ ----
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(GreenDark, GreenPrimary)))
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Column {
                        Text("📤 ارسال صفحه‌ها", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        if (baseName.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                baseName,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // ---- بدنه (قابل اسکرول) ----
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!loaded) {
                        Text("در حال خواندن فایل...", color = Color.Gray)
                    } else if (total == 0) {
                        Text("فایلی برای ارسال پیدا نشد.", color = Color.Gray)
                    } else {
                        // بازهٔ صفحه‌ها
                        SendCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SendTitle("بازهٔ صفحه‌ها")
                                Surface(shape = RoundedCornerShape(50), color = GreenLight) {
                                    Text(
                                        "کل: $total صفحه",
                                        color = GreenDark,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = from,
                                    onValueChange = { from = it.filter { c -> c.isDigit() }.take(5) },
                                    label = { Text("از صفحه") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = to,
                                    onValueChange = { to = it.filter { c -> c.isDigit() }.take(5) },
                                    label = { Text("تا صفحه") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            if (rangeOk && f != null && t != null) {
                                Text("✓ ${t - f + 1} صفحه ساخته و فرستاده می‌شود", color = GreenDark, fontSize = 12.sp)
                            } else {
                                Text("بازهٔ صفحه‌ها درست نیست (۱ تا $total)", color = Color(0xFFC62828), fontSize = 12.sp)
                            }
                        }

                        if (withPrompts) {
                            // پیام همراه فایل
                            SendCard {
                                SendTitle("پیام همراه فایل برای هوش مصنوعی")
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "هر چه انتخاب کنید، همین‌ها از متن همین صفحه‌ها ساخته می‌شود.",
                                    color = Color.Gray, fontSize = 12.sp, lineHeight = 18.sp
                                )

                                Spacer(Modifier.height(12.dp))
                                SendLabel("سوال‌ها")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SelectChip("تستی ۴گزینه‌ای", tickTest, !tickSummary, Modifier.weight(1f)) {
                                        tickTest = !tickTest; regen()
                                    }
                                    SelectChip("تشریحی", tickEssay, !tickSummary, Modifier.weight(1f)) {
                                        tickEssay = !tickEssay; regen()
                                    }
                                }
                                if (tickTest && !tickSummary) {
                                    Spacer(Modifier.height(8.dp))
                                    CountRow("تعداد سوال تستی", countTest) { countTest = it; regen() }
                                }
                                if (tickEssay && !tickSummary) {
                                    Spacer(Modifier.height(8.dp))
                                    CountRow("تعداد سوال تشریحی", countEssay) { countEssay = it; regen() }
                                }

                                Spacer(Modifier.height(12.dp))
                                SendLabel("پاسخ‌ها")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SelectChip("پاسخ", tickAnswers, !tickSummary, Modifier.weight(1f)) {
                                        tickAnswers = !tickAnswers
                                        if (!tickAnswers) tickAnalysis = false
                                        regen()
                                    }
                                    SelectChip("پاسخ تحلیلی", tickAnalysis, tickAnswers && !tickSummary, Modifier.weight(1f)) {
                                        tickAnalysis = !tickAnalysis; regen()
                                    }
                                }

                                Spacer(Modifier.height(12.dp))
                                SendLabel("یا")
                                SelectChip("📚 فقط خلاصهٔ نکته‌ها (به‌جای سوال)", tickSummary, true, Modifier.fillMaxWidth()) {
                                    tickSummary = !tickSummary; regen()
                                }
                            }

                            // متن پیام
                            if (promptText.isNotBlank()) {
                                SendCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SendTitle("متن پیام")
                                        TextButton(onClick = { editing = !editing }) {
                                            Text(if (editing) "بستن ویرایش ▲" else "ویرایش ▼", fontSize = 13.sp)
                                        }
                                    }
                                    if (editing) {
                                        OutlinedTextField(
                                            value = promptText,
                                            onValueChange = { promptText = it },
                                            minLines = 4,
                                            maxLines = 8,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    } else {
                                        Text(
                                            promptText,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                            color = Color.Gray,
                                            fontSize = 12.sp,
                                            lineHeight = 18.sp
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        "این متن همراه فایل فرستاده و هم‌زمان کپی می‌شود؛ اگر برنامهٔ مقصد آن را نیاورد، در کادر پیام Paste کنید.\n" +
                                            "بعد از آمدن جواب، آن را کپی کنید و در «مدیریت ← آزمون ← افزودن آزمون» دکمهٔ «📥 چسباندن جواب هوش مصنوعی» را بزنید.",
                                        color = Color.Gray, fontSize = 11.sp, lineHeight = 17.sp
                                    )
                                }
                            } else {
                                Text(
                                    "هیچ‌چیز انتخاب نشده؛ فقط فایل فرستاده می‌شود.",
                                    color = Color.Gray, fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                // ---- پایین: دو دکمهٔ کوچک ----
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { if (!busy) onDismiss() },
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("بستن") }
                    Button(
                        onClick = { send() },
                        enabled = ready && !busy,
                        modifier = Modifier.weight(2f).height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                    ) { Text(if (busy) "در حال آماده‌سازی..." else "📤 ارسال", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ اجزای کوچک

@Composable
private fun SendCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Column(modifier = Modifier.padding(14.dp)) { content() }
    }
}

@Composable
private fun SendTitle(text: String) {
    Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
}

@Composable
private fun SendLabel(text: String) {
    Text(
        text,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

/** گزینهٔ انتخابی گرد (به‌جای چک‌باکس): انتخاب‌شده سبز می‌شود */
@Composable
private fun SelectChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (selected && enabled) GreenPrimary else MaterialTheme.colorScheme.surface
    val fg = when {
        !enabled -> Color.Gray
        selected -> Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            (if (selected && enabled) "✓ " else "") + label,
            color = fg,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

/** تعداد سوال: دکمهٔ − و +، عدد دلخواه در وسط، و انتخاب سریع ۵ تا ۵۰ */
@Composable
private fun CountRow(title: String, value: String, onChange: (String) -> Unit) {
    val n = value.toIntOrNull() ?: 0
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, fontSize = 13.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StepBox("−") { onChange((n - 1).coerceAtLeast(1).toString()) }
                BasicTextField(
                    value = value,
                    onValueChange = { onChange(it.filter { c -> c.isDigit() }.take(3)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = TextStyle(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(GreenPrimary),
                    modifier = Modifier.width(48.dp)
                )
                StepBox("+") { onChange((n + 1).coerceAtMost(200).toString()) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(5, 10, 15, 20, 25, 30, 40, 50).forEach { k ->
                val sel = value == k.toString()
                Box(
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) GreenPrimary else GreenLight)
                        .clickable { onChange(k.toString()) }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "$k",
                        color = if (sel) Color.White else GreenDark,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun StepBox(symbol: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(GreenLight)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, color = GreenDark, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}
