package com.example.quizapp.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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

/**
 * «آزمون ضمن خدمت»: معلم فایل آزمونِ آماده (PDF یا عکس، سوال چهارگزینه‌ای با گزینهٔ درستِ مشخص‌شده) را همراه پیام آماده
 * برای هوش مصنوعی می‌فرستد؛ جواب (سوال‌ها، پاسخ‌ها) با همان مسیرِ «جوابِ هوش مصنوعی در راه است» در ویرایشگر آزمون جدا می‌شود.
 */
@Composable
fun InServiceScreen(books: List<Book>, onEnsureBook: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("library", android.content.Context.MODE_PRIVATE) }
    val dir = remember { File(context.filesDir, "inservice").apply { mkdirs() } }

    var files by remember { mutableStateOf(dir.listFiles()?.filter { it.isFile }?.sortedBy { it.name }?.map { it.name }.orEmpty()) }
    var pages by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var previewOpen by remember { mutableStateOf(false) }
    var markTypes by remember {
        mutableStateOf(prefs.getString("is_types", "").orEmpty().split("|").filter { it in MARK_TYPES }.toSet())
    }
    var customType by remember { mutableStateOf(prefs.getString("is_custom", "").orEmpty()) }
    LaunchedEffect(files) { pages = if (files.isEmpty()) 0 else countExamPages(context, files, dir) }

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
        }
    }

    fun send() {
        if (files.isEmpty() || pages == 0) {
            Toast.makeText(context, "اول فایل آزمون را انتخاب کنید", Toast.LENGTH_SHORT).show()
            return
        }
        prefs.edit().putString("is_types", markTypes.joinToString("|")).putString("is_custom", customType).apply()
        val msg = ExamPrompts.inService(MARK_TYPES.filter { it in markTypes }, customType)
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

    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        ManageHeader(
            icon = "🏫",
            title = "آزمون ضمن خدمت",
            crumb = "معلم",
            subtitle = "برگهٔ آزمون را بفرستید؛ سوال‌ها و پاسخ‌ها جدا و به آزمون تبدیل می‌شوند",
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
        Text("نوع پاسخ‌ها در برگه چگونه است؟", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 14.sp)
        Text("یک یا چند مورد را انتخاب کنید؛ اگر چیزی انتخاب نکنید، هوش مصنوعی خودش تشخیص می‌دهد.", color = Color.Gray, fontSize = 12.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(6.dp))
        MARK_TYPES.forEach { t ->
            ModeChip((if (t in markTypes) "✓ " else "") + t, t in markTypes, Modifier.fillMaxWidth()) {
                markTypes = if (t in markTypes) markTypes - t else markTypes + t
            }
            Spacer(Modifier.height(4.dp))
        }
        Spacer(Modifier.height(4.dp))
        androidx.compose.material3.OutlinedTextField(
            value = customType, onValueChange = { customType = it.take(120) },
            label = { Text("نوع دیگر (اختیاری؛ مثلاً: حرف گزینه داخل پرانتز آخر سوال)", fontSize = 12.sp) },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { previewOpen = true },
            enabled = !busy && files.isNotEmpty() && pages > 0,
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
        ) { Text(if (busy) "در حال آماده‌سازی..." else "👁 نمایش فایل و ارسال به هوش مصنوعی", fontSize = 16.sp) }
        Spacer(Modifier.height(8.dp))
        Text(
            "پیام همراه فایل خودکار کپی می‌شود. فایل را در برنامهٔ هوش مصنوعی بفرستید، جواب را کپی کنید و به آزمون‌یار برگردید؛ " +
                "برنامه پیشنهاد می‌دهد و سوال‌ها و پاسخ‌ها را در ویرایشگر آزمون (کتاب «آزمون‌های ضمن خدمت») جدا می‌چیند.",
            color = Color.Gray, fontSize = 12.sp, lineHeight = 18.sp
        )
    }

    // پیش‌نمایش فایل قبل از ارسال
    if (previewOpen) {
        InServicePreview(
            files = files, dir = dir, total = pages,
            onSend = { previewOpen = false; send() },
            onDismiss = { previewOpen = false }
        )
    }
}

/** صفحه‌های فایل را یکی‌یکی نشان می‌دهد؛ «ارسال» فقط بعد از دیدن فایل */
@Composable
private fun InServicePreview(files: List<String>, dir: File, total: Int, onSend: () -> Unit, onDismiss: () -> Unit) {
    var page by remember { mutableStateOf(1) }
    var bmp by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(page, files) {
        bmp = withContext(Dispatchers.IO) {
            try {
                var left = page
                var out: android.graphics.Bitmap? = null
                for (n in files) {
                    val f = File(dir, n)
                    if (!f.exists()) continue
                    if (com.example.quizapp.ExamFiles.isPdf(n)) {
                        val c = try { com.example.quizapp.WebSearch.pageCount(f) } catch (e: Throwable) { 0 }
                        if (left <= c) { out = com.example.quizapp.WebSearch.preview(f, left, 1100); break }
                        left -= c
                    } else {
                        if (left == 1) { out = android.graphics.BitmapFactory.decodeFile(f.absolutePath, android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }); break }
                        left -= 1
                    }
                }
                out
            } catch (e: Throwable) { null }
        }
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("فایل آزمون — صفحهٔ ${GradeFmt_fa(page)} از ${GradeFmt_fa(total)}", fontSize = 16.sp) },
        text = {
            Column {
                Box(modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp, max = 420.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    val b = bmp
                    if (b == null) Text("در حال بارگذاری...", color = Color.Gray)
                    else androidx.compose.foundation.Image(
                        bitmap = b.asImageBitmap(), contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { if (page > 1) page-- }, enabled = page > 1, modifier = Modifier.weight(1f)) { Text("صفحهٔ قبل") }
                    OutlinedButton(onClick = { if (page < total) page++ }, enabled = page < total, modifier = Modifier.weight(1f)) { Text("صفحهٔ بعد") }
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onSend) { Text("📤 ارسال") }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("بستن") } }
    )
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
