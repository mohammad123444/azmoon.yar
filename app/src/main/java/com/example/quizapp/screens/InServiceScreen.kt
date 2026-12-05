package com.example.quizapp.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.Book
import com.example.quizapp.ExamPrompts
import com.example.quizapp.PendingAi
import com.example.quizapp.ui.theme.GreenPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** نام کتابِ ثابتی که آزمون‌های ضمن خدمت در آن ساخته می‌شود */
const val IN_SERVICE_BOOK = "آزمون‌های ضمن خدمت"

/** پیشنهادهای «نوع نشان‌دادن پاسخ» در برگهٔ آزمون */
private val MARK_TYPES = listOf(
    "کادر رنگی دور گزینهٔ درست",
    "تیک (✓) کنار گزینهٔ درست",
    "نوشته: «جواب: گزینهٔ ...»",
    "رنگ یا پس‌زمینهٔ متفاوت گزینهٔ درست",
    "پررنگ یا زیرخط‌دار بودن گزینهٔ درست",
    "دایرهٔ پرشده کنار گزینهٔ درست",
    "پاسخ‌نامهٔ جدا (جدول یا فهرست) در انتهای فایل"
)

/** پیشنهادهای «نوع نشان‌دادن پاسخ» برای سوال‌های تشریحی */
private val ESSAY_TYPES = listOf(
    "پاسخ تشریحی با رنگ متفاوت (مثلاً قرمز یا آبی) زیر سوال",
    "پاسخ تشریحی داخل کادر زیر سوال",
    "پاسخ با عنوان «پاسخ:» یا «جواب:» زیر سوال",
    "پاسخ تشریحی پررنگ یا هایلایت‌شده زیر سوال",
    "پاسخ‌نامهٔ تشریحیِ جدا در انتهای فایل"
)

/** نوع علامت‌گذاری پاسخ با خودکار (حالت «سوال تایپی + پاسخ دست‌نویس») */
private val HAND_TYPES = listOf(
    "دور گزینهٔ درست با خودکار خط کشیده شده",
    "کنار گزینهٔ درست با خودکار تیک زده شده",
    "حرف یا شمارهٔ گزینهٔ درست با خودکار کنار سوال نوشته شده",
    "پاسخ تشریحی با خودکار زیر یا کنار سوال نوشته شده"
)

private val AI_MODES = listOf(
    "فقط از روی پاسخ‌های دست‌نویس",
    "هوش مصنوعی خودش پاسخ بدهد",
    "اول دست‌نویس؛ جاهای خالی را هوش مصنوعی پر کند"
)

private val KIND_LABELS = listOf("☑️ تستی", "✍️ تشریحی", "🔀 هر دو")

/**
 * «آزمون ضمن خدمت»: معلم فایل آزمونِ آماده (PDF یا عکس، سوال چهارگزینه‌ای با گزینهٔ درستِ مشخص‌شده) را همراه پیام آماده
 * برای هوش مصنوعی می‌فرستد؛ جواب (سوال‌ها، پاسخ‌ها) با همان مسیرِ «جوابِ هوش مصنوعی در راه است» در ویرایشگر آزمون جدا می‌شود.
 */
@Composable
fun InServiceScreen(books: List<Book>, mode: Int = 0, onEnsureBook: (String) -> Unit, onBack: () -> Unit) {
    val handwritten = mode == 1
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("library", android.content.Context.MODE_PRIVATE) }
    val dir = remember { File(context.filesDir, "inservice").apply { mkdirs() } }

    var files by remember { mutableStateOf(dir.listFiles()?.filter { it.isFile }?.sortedBy { it.name }?.map { it.name }.orEmpty()) }
    var pages by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf(false) }
    // با هر انتخابِ فایل بالا می‌رود؛ چون نام فایل‌ها همیشه azmoon_1... است و بدون این، تعداد صفحه‌ها تازه نمی‌شد
    var filesVersion by remember { mutableIntStateOf(0) }
    var kind by remember { mutableIntStateOf(prefs.getInt("is_kind", 0).coerceIn(0, 2)) }
    var aiMode by remember { mutableIntStateOf(prefs.getInt("is_ai", 2).coerceIn(0, 2)) }
    var markTypes by remember {
        mutableStateOf(prefs.getString("is_types", "").orEmpty().split("|").filter { it in MARK_TYPES || it in ESSAY_TYPES || it in HAND_TYPES }.toSet())
    }
    var customType by remember { mutableStateOf(prefs.getString("is_custom", "").orEmpty()) }
    LaunchedEffect(files, filesVersion) { pages = if (files.isEmpty()) 0 else countExamPages(context, files, dir) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<android.net.Uri> ->
        if (uris.isNotEmpty()) scope.launch {
            val names = withContext(Dispatchers.IO) {
                dir.listFiles()?.forEach { it.delete() }
                val res = mutableListOf<String>()
                for ((i, u) in uris.withIndex()) {
                    try {
                        val mime = context.contentResolver.getType(u).orEmpty()
                        val name = "azmoon_${i + 1}." + (if (mime.contains("pdf")) "pdf" else "jpg")
                        val input = context.contentResolver.openInputStream(u) ?: continue
                        input.use { src -> File(dir, name).outputStream().use { dst -> src.copyTo(dst) } }
                        res.add(name)
                    } catch (e: Throwable) { }
                }
                res
            }
            if (names.isEmpty()) Toast.makeText(context, "فایل خوانده نشد", Toast.LENGTH_LONG).show()
            files = names
            filesVersion++
        }
    }

    fun send() {
        if (files.isEmpty() || pages == 0) {
            Toast.makeText(context, "اول فایل آزمون را انتخاب کنید", Toast.LENGTH_SHORT).show()
            return
        }
        prefs.edit().putString("is_types", markTypes.joinToString("|")).putString("is_custom", customType).putInt("is_kind", kind).putInt("is_ai", aiMode).apply()
        val shown = if (handwritten) HAND_TYPES
            else (if (kind != 1) MARK_TYPES else emptyList()) + (if (kind != 0) ESSAY_TYPES else emptyList())
        val msg = ExamPrompts.inService(shown.filter { it in markTypes }, customType, kind, handwritten, aiMode)
        scope.launch {
            busy = true
            try {
                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("prompt", msg))
                Toast.makeText(context, "پیام کپی شد", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) { }
            val err = shareExamFilesRange(context, files, 1, pages, "ارسال آزمون ضمن خدمت", msg, dir)
            busy = false
            if (err != null) {
                Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            } else {
                // آزمون در کتابِ ثابت «آزمون‌های ضمن خدمت» ساخته می‌شود (اگر نبود، ساخته می‌شود)
                onEnsureBook(IN_SERVICE_BOOK)
                PendingAi.set(context, IN_SERVICE_BOOK, "")
            }
        }
    }

    // نمایش فایل: بالای صفحه و تمام‌صفحه، مثل بقیهٔ برنامه
    if (viewing) {
        BackHandler { viewing = false }
        val viewerState = remember(filesVersion) { ViewerState() }
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                androidx.compose.material3.TextButton(onClick = { viewing = false }) { Text("→ بازگشت") }
                Text(
                    "فایل آزمون — ${GradeFmt_fa(pages)} صفحه",
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    fontSize = 15.sp, maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { viewing = false; send() },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                ) { Text(if (busy) "..." else "📤 ارسال") }
            }
            androidx.compose.runtime.key(filesVersion) {
                DocumentViewer(
                    fileNames = files,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    state = viewerState,
                    dir = dir
                )
            }
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        ManageHeader(
            icon = "🏫",
            title = if (handwritten) "سوال تایپی + پاسخ دست‌نویس" else "سوال و پاسخ در PDF",
            crumb = "آزمون‌ساز",
            subtitle = if (handwritten) "سوال‌ها تایپی و پاسخ‌ها با خودکار؛ سوال‌ها جدا و پاسخ‌ها از دست‌نویس یا هوش مصنوعی تهیه می‌شود"
                else "برگهٔ آزمونِ آماده را بفرستید؛ سوال‌ها و پاسخ‌ها جدا و به آزمون تبدیل می‌شوند",
            onBack = onBack
        )
        Spacer(Modifier.height(12.dp))

        Text("فایل آزمون (برگهٔ سوال همراه پاسخ)", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 14.sp)
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = { picker.launch(arrayOf("application/pdf", "image/*")) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text(
                if (files.isEmpty()) "📎 انتخاب PDF یا عکس آزمون"
                else "📎 ${GradeFmt_fa(pages)} صفحه انتخاب شده؛ تغییر فایل",
                fontSize = 14.sp
            )
        }
        Spacer(Modifier.height(16.dp))
        Text("نوع سوال‌های فایل", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 14.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            KIND_LABELS.forEachIndexed { i, label ->
                ModeChip(label, kind == i, Modifier.weight(1f)) { kind = i }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (handwritten) {
            Text("پاسخ‌ها از کجا تهیه شود؟", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            AI_MODES.forEachIndexed { i, label ->
                ModeChip((if (aiMode == i) "✓ " else "") + label, aiMode == i, Modifier.fillMaxWidth()) { aiMode = i }
                Spacer(Modifier.height(4.dp))
            }
            Spacer(Modifier.height(8.dp))
        }
        FoldCard(
            icon = "🎯",
            title = "نوع پاسخ درون PDF",
            desc = "پاسخ در فایل چطور مشخص شده؟ (اختیاری)"
        ) {
            Text("یک یا چند مورد را انتخاب کنید؛ اگر چیزی انتخاب نکنید، هوش مصنوعی خودش تشخیص می‌دهد.", color = Color.Gray, fontSize = 12.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(6.dp))
            val groups = buildList {
                if (handwritten) add("علامت یا نوشتهٔ خودکار" to HAND_TYPES)
                else {
                    if (kind != 1) add("سوال تستی" to MARK_TYPES)
                    if (kind != 0) add("سوال تشریحی" to ESSAY_TYPES)
                }
            }
            groups.forEach { (title, list) ->
                Text(title, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                list.forEach { t ->
                    ModeChip((if (t in markTypes) "✓ " else "") + t, t in markTypes, Modifier.fillMaxWidth()) {
                        markTypes = if (t in markTypes) markTypes - t else markTypes + t
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Spacer(Modifier.height(6.dp))
            }
            androidx.compose.material3.OutlinedTextField(
                value = customType, onValueChange = { customType = it.take(120) },
                label = { Text("نوع دیگر (اختیاری؛ مثلاً: حرف گزینه داخل پرانتز آخر سوال)", fontSize = 12.sp) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { viewing = true },
            enabled = !busy && files.isNotEmpty() && pages > 0,
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
        ) { Text(if (busy) "در حال آماده‌سازی..." else "👁 نمایش فایل و ارسال به هوش مصنوعی", fontSize = 16.sp) }
        Spacer(Modifier.height(8.dp))
        Text(
            "پیام همراه فایل خودکار کپی می‌شود. فایل را در برنامهٔ هوش مصنوعی بفرستید، جواب را کپی کنید و به آزمون‌یار برگردید؛ " +
                "سوال‌ها و پاسخ‌ها را در ویرایشگر آزمون (کتاب «آزمون‌های ضمن خدمت») بچسبانید.",
            color = Color.Gray, fontSize = 12.sp, lineHeight = 18.sp
        )
    }
}

private fun GradeFmt_fa(n: Int): String = com.example.quizapp.GradeFmt.fa(n.toString())

@Composable
private fun ModeChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    if (selected) {
        Button(
            onClick = onClick, modifier = modifier.heightIn(min = 44.dp),
            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
        ) { Text(label, fontSize = 13.sp) }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = 44.dp)) { Text(label, fontSize = 13.sp) }
    }
}
