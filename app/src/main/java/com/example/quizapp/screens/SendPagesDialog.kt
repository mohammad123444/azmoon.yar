package com.example.quizapp.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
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
    // بخش‌هایی که نباید از آن‌ها سوال یا نکته ساخته شود (مثل «بیشتر بدانیم»)؛ آخرین انتخاب یادآوری می‌شود
    // انتخاب‌های «بخش ممنوع» و نمونهٔ معلم برای هر کتاب جدا نگه داشته می‌شود
    val bookKey = remember(baseName) { baseName.hashCode().toString().replace("-", "m") }
    var skipChosen by remember {
        mutableStateOf(
            if (withPrompts) (prefs.getString("p_skip@$bookKey", prefs.getString("p_skip", "")) ?: "")
                .split("|").filter { it.isNotBlank() }.toSet()
            else emptySet()
        )
    }
    var skipCustom by remember {
        mutableStateOf(
            if (withPrompts) prefs.getString("p_skip_custom@$bookKey", prefs.getString("p_skip_custom", "")) ?: "" else ""
        )
    }

    // نمونه‌سوال معلم (PDF یا عکس): در انتهای همان فایل کتاب می‌آید تا هوش مصنوعی سبک او را یاد بگیرد
    // «تنظیمات بیشتر» تا وقتی چیزی انتخاب نشده بسته است تا پنجره شلوغ نباشد
    var moreOpen by remember { mutableStateOf(skipChosen.isNotEmpty() || skipCustom.isNotBlank() || tickSummary) }
    var sampleFiles by remember { mutableStateOf(if (withPrompts) savedTeacherSamples(context, bookKey) else emptyList()) }
    var samplePageCount by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { if (sampleFiles.isNotEmpty()) samplePageCount = countSamplePages(sampleFiles) }
    val samplePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<android.net.Uri> ->
        if (uris.isNotEmpty()) scope.launch {
            val fs = importTeacherSamples(context, bookKey, uris)
            val n = countSamplePages(fs)
            if (n == 0) {
                Toast.makeText(context, "فایل نمونه خوانده نشد", Toast.LENGTH_LONG).show()
            } else {
                sampleFiles = fs
                samplePageCount = n
                if (n >= 8) Toast.makeText(context, "حداکثر ۸ صفحه از نمونه‌ها فرستاده می‌شود", Toast.LENGTH_LONG).show()
            }
        }
    }

    // مقصد جواب هوش مصنوعی (کتاب و فصلِ آزمونی که بعداً ساخته می‌شود)؛ آخرین انتخاب یادآوری می‌شود
    val allBooks = remember { if (withPrompts) com.example.quizapp.ExamStore.load(context) else emptyList() }
    var targetBook by remember {
        mutableStateOf(
            prefs.getString("t_book", "").orEmpty().takeIf { b -> allBooks.any { it.name == b } }
                ?: allBooks.firstOrNull()?.name.orEmpty()
        )
    }
    var targetChapter by remember {
        mutableStateOf(
            allBooks.firstOrNull { it.name == targetBook }?.allChapters.orEmpty().let { chs ->
                prefs.getString("t_chapter", "").orEmpty().takeIf { it in chs } ?: chs.firstOrNull().orEmpty()
            }
        )
    }

    fun skipList(): List<String> =
        SKIP_SECTIONS.filter { it in skipChosen } + skipCustom.split(",", "،", "\n").map { it.trim() }.filter { it.isNotEmpty() }

    fun regen() {
        if (!withPrompts) return
        promptText = ExamPrompts.build(
            test = if (tickTest) (countTest.toIntOrNull() ?: 0) else 0,
            essay = if (tickEssay) (countEssay.toIntOrNull() ?: 0) else 0,
            answers = tickAnswers,
            analysis = tickAnalysis,
            summary = tickSummary,
            skip = skipList()
        )
        prefs.edit()
            .putString("p_skip@$bookKey", skipChosen.joinToString("|")).putString("p_skip_custom@$bookKey", skipCustom)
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

    // نمونهٔ معلم فقط وقتی همراه می‌شود که سوال انتخاب شده باشد (نه خلاصهٔ نکته‌ها)
    val samplesOn = withPrompts && sampleFiles.isNotEmpty() && samplePageCount > 0 && promptText.isNotBlank() && !tickSummary

    fun send() {
        if (!rangeOk || f == null || t == null) {
            Toast.makeText(context, "صفحه‌ها را درست بنویسید (۱ تا $total)", Toast.LENGTH_LONG).show()
            return
        }
        scope.launch {
            busy = true
            val baseMsg = if (withPrompts && promptText.isNotBlank()) promptText.trim() else baseName
            val msg = if (samplesOn) ExamPrompts.sampleRule(t - f + 1, samplePageCount) + baseMsg else baseMsg
            if (withPrompts && promptText.isNotBlank()) {
                try {
                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("prompt", msg))
                    Toast.makeText(context, "پیام کپی شد", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) { }
            }
            val err = shareExamFilesRange(
                context, files, f, t, "ارسال صفحه‌های $f تا $t", msg, dir,
                samples = if (samplesOn) sampleFiles else emptyList()
            )
            busy = false
            if (err != null) {
                Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            } else {
                if (withPrompts && promptText.isNotBlank() && targetBook.isNotBlank()) {
                    prefs.edit().putString("t_book", targetBook).putString("t_chapter", targetChapter).apply()
                    com.example.quizapp.PendingAi.set(context, targetBook, targetChapter)
                }
                onDismiss()
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 700.dp),
            shape = androidx.compose.material3.MaterialTheme.shapes.extraLarge,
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
                                    shape = androidx.compose.material3.MaterialTheme.shapes.medium,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = to,
                                    onValueChange = { to = it.filter { c -> c.isDigit() }.take(5) },
                                    label = { Text("تا صفحه") },
                                    singleLine = true,
                                    shape = androidx.compose.material3.MaterialTheme.shapes.medium,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            if (rangeOk && f != null && t != null) {
                                Text("✓ ${t - f + 1} صفحه ساخته و فرستاده می‌شود", color = GreenDark, fontSize = 12.sp)
                            } else {
                                Text("بازهٔ صفحه‌ها درست نیست (۱ تا $total)", color = com.example.quizapp.ui.theme.Danger, fontSize = 12.sp)
                            }
                        }

                        if (withPrompts) {
                            // پیام همراه فایل
                            SendCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.weight(1f)) { SendTitle("پیام همراه فایل برای هوش مصنوعی") }
                                    TextButton(
                                        onClick = {
                                            if (sampleFiles.isNotEmpty()) {
                                                clearTeacherSamples(context, bookKey); sampleFiles = emptyList(); samplePageCount = 0
                                            } else {
                                                samplePicker.launch(arrayOf("application/pdf", "image/*"))
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Text(
                                            if (sampleFiles.isNotEmpty()) "📎 نمونه معلم ($samplePageCount صفحه) ✕" else "📎 شبیه‌سازی آزمون با آزمون معلم",
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                                if (sampleFiles.isNotEmpty()) {
                                    Text(
                                        if (samplesOn) "نمونه معلم برای این کتاب ذخیره است؛ در انتهای همین فایل می‌آید و قانونش خودکار به پیام اضافه می‌شود."
                                        else "نمونه معلم فقط وقتی همراه می‌شود که سوال (تستی یا تشریحی) انتخاب کرده باشید.",
                                        color = Color.Gray, fontSize = 11.sp, lineHeight = 16.sp
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "برای شبیه‌سازی آزمون با آزمون معلم: نمونه سوال معلم را پیوست کنید؛ هر چه انتخاب کنید، همین‌ها از متن همین صفحه‌ها ساخته می‌شود.",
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
                                SelectChip("📚 مرور درس: فقط خلاصهٔ نکته‌ها (به‌جای سوال)", tickSummary, true, Modifier.fillMaxWidth()) {
                                    tickSummary = !tickSummary
                                    if (tickSummary) moreOpen = true
                                    regen()
                                }

                                Spacer(Modifier.height(6.dp))
                                TextButton(onClick = { moreOpen = !moreOpen }, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        (if (moreOpen) "▲ " else "▼ ") + (if (tickSummary) "چه چیزهایی در مرور درس نیاید؟" else "تنظیمات بیشتر: بخش‌هایی که سوال نشود") +
                                            (if (skipChosen.isNotEmpty() || skipCustom.isNotBlank()) " ✓" else ""),
                                        fontSize = 13.sp
                                    )
                                }
                                if (moreOpen) {
                                    SendLabel(if (tickSummary) "این بخش‌ها در مرور درس نیاید" else "بخش‌هایی که سوال و نکته از آن‌ها ساخته نشود")
                                    SKIP_SECTIONS.chunked(2).forEach { pair ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            pair.forEach { name ->
                                                SelectChip(name, name in skipChosen, true, Modifier.weight(1f)) {
                                                    skipChosen = if (name in skipChosen) skipChosen - name else skipChosen + name
                                                    regen()
                                                }
                                            }
                                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                        Spacer(Modifier.height(8.dp))
                                    }
                                    OutlinedTextField(
                                        value = skipCustom,
                                        onValueChange = { skipCustom = it; regen() },
                                        label = {
                                            Text(
                                                if (tickSummary) "موارد دیگری که در مرور درس نیاید (مثلاً مثال‌ها، شعرها، داستان‌ها؛ هر مورد در یک خط)"
                                                else "عنوان‌های دیگر (هر عنوان در یک خط؛ برای عنوان بعدی اینتر بزنید)",
                                                fontSize = 12.sp
                                            )
                                        },
                                        minLines = 2,
                                        maxLines = 6,
                                        shape = androidx.compose.material3.MaterialTheme.shapes.medium,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            // مقصد جواب: کتاب و فصلی که آزمون بعداً در آن ساخته می‌شود
                            if (promptText.isNotBlank() && allBooks.isNotEmpty()) {
                                SendCard {
                                    SendTitle("📍 جواب را در این فصل بسازم")
                                    Spacer(Modifier.height(8.dp))
                                    val chapters = allBooks.firstOrNull { it.name == targetBook }?.allChapters.orEmpty()
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        PickButton(targetBook, allBooks.map { it.name }, Modifier.weight(1f)) { b ->
                                            targetBook = b
                                            targetChapter = allBooks.firstOrNull { it.name == b }?.allChapters.orEmpty().firstOrNull().orEmpty()
                                        }
                                        PickButton(targetChapter.ifBlank { "بدون فصل" }, chapters.ifEmpty { listOf("") }, Modifier.weight(1f)) {
                                            targetChapter = it
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "بعد از گرفتن جواب و برگشتن به برنامه، با یک لمس به ساخت آزمونِ همین فصل می‌روید.",
                                        color = Color.Gray, fontSize = 11.sp, lineHeight = 16.sp
                                    )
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
                                            shape = androidx.compose.material3.MaterialTheme.shapes.medium,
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
                        shape = androidx.compose.material3.MaterialTheme.shapes.medium
                    ) { Text("بستن") }
                    Button(
                        onClick = { send() },
                        enabled = ready && !busy,
                        modifier = Modifier.weight(2f).height(46.dp),
                        shape = androidx.compose.material3.MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                    ) { Text(if (busy) "در حال آماده‌سازی..." else "📤 ارسال", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ اجزای کوچک

/** عنوان بخش‌های رایج کتاب‌های درسی که می‌شود از سوال‌سازی کنار گذاشت */
private val SKIP_SECTIONS = listOf(
    "بیشتر بدانیم", "فعالیت",
    "آزمایش", "خود را بیازمایید",
    "فکر کنید", "مطالعهٔ آزاد",
    "پرسش‌ها و تمرین‌ها", "کاربرگ"
)

/** دکمهٔ انتخابِ کوچک با فهرست بازشو (برای کتاب و فصل) */
@Composable
private fun PickButton(text: String, options: List<String>, modifier: Modifier, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
            shape = androidx.compose.material3.MaterialTheme.shapes.small,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
        ) {
            Text(text.ifBlank { "—" } + " ▾", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(o.ifBlank { "بدون فصل" }) },
                    onClick = { open = false; onPick(o) }
                )
            }
        }
    }
}

@Composable
private fun SendCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.material3.MaterialTheme.shapes.large,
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
            .clip(androidx.compose.material3.MaterialTheme.shapes.medium)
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
            .clip(androidx.compose.material3.MaterialTheme.shapes.medium)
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
                        .clip(androidx.compose.material3.MaterialTheme.shapes.small)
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
            .clip(androidx.compose.material3.MaterialTheme.shapes.small)
            .background(GreenLight)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, color = GreenDark, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}
