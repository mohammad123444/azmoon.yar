package com.example.quizapp.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.ExamPrompts
import com.example.quizapp.GradeFmt
import com.example.quizapp.LibraryStore
import com.example.quizapp.PersianDate
import com.example.quizapp.TeacherAnalysis
import com.example.quizapp.TeacherAnalysisExchange
import com.example.quizapp.TeacherAnalysisStore
import com.example.quizapp.TeacherSpec
import com.example.quizapp.ui.theme.Danger
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenPrimary
import kotlinx.coroutines.launch
import java.io.File

/** سقف اندازهٔ متن یا فایلِ ورودی تحلیل‌ها (نویسه / بایت) */
private const val MAX_IMPORT_CHARS = 4_000_000

/**
 * «تحلیل آزمون‌های معلم»: برای هر کتاب و هر سال، نمونه‌آزمون‌های معلم را بارگذاری و تحلیل می‌کنیم.
 * «شبیه‌سازی آزمون معلم» فقط نام کتاب و سال را می‌گیرد و مشخصات را از همین‌جا برمی‌دارد.
 */
@Composable
fun TeacherAnalysisScreen(
    onBack: () -> Unit,
    onOpen: (id: String) -> Unit
) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val libBooks = remember(tick) { LibraryStore.saved(context) }
    val all = remember(tick, libBooks) {
        TeacherAnalysisStore.migrateLegacy(context, libBooks.map { it.id to it.title })
        TeacherAnalysisStore.loadAll(context)
    }
    var newOpen by remember { mutableStateOf(false) }
    var pickBookId by remember { mutableStateOf("") }
    var yearText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var teacherText by remember { mutableStateOf("") }
    // خروجی/ورودی متنی: انتقال تحلیل‌ها بین گوشی‌ها و همکارها
    var exportOpen by remember { mutableStateOf(false) }
    var exportBook by remember { mutableStateOf<String?>(null) }
    var importOpen by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    val textPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u: Uri? ->
        if (u != null) {
            try {
                val bytes = context.contentResolver.openInputStream(u)?.use { it.readBytes() }
                if (bytes == null || bytes.size > MAX_IMPORT_CHARS) {
                    Toast.makeText(context, "فایل خالی یا خیلی بزرگ است", Toast.LENGTH_LONG).show()
                } else {
                    importText = String(bytes, Charsets.UTF_8)
                }
            } catch (e: Exception) {
                Toast.makeText(context, "خواندن فایل ناموفق بود", Toast.LENGTH_LONG).show()
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Ds.spaceLg)
    ) {
        ManageHeader(title = "تحلیل آزمون‌های معلم", crumb = "آزمون‌ساز", onBack = onBack)
        Spacer(Modifier.height(10.dp))
        Text(
            "برای هر کتاب و هر سال، آزمون‌های معلم را بارگذاری کنید و تحلیل بگیرید. «شبیه‌سازی آزمون معلم» فقط نام کتاب و سال را می‌گیرد و همین تحلیل‌ها را خودکار می‌خواند؛ دیگر لازم نیست نمونه را دوباره بفرستید.",
            fontSize = Ds.fsCaption, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                pickBookId = libBooks.firstOrNull()?.id.orEmpty()
                yearText = PersianDate.parts(System.currentTimeMillis()).year
                noteText = ""
                teacherText = ""
                newOpen = true
            },
            enabled = libBooks.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
        ) { Text("＋ تحلیل تازه (کتاب و سال)", fontWeight = FontWeight.Bold) }
        if (libBooks.isEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                "هنوز کتابی در کتابخانه نیست. از «مدیریت ← کتاب‌ها» یک کتاب اضافه کنید.",
                fontSize = Ds.fsCaption, color = Danger
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    if (all.none { it.analyzed }) {
                        Toast.makeText(context, "هنوز تحلیلِ آماده‌ای برای خروجی نیست", Toast.LENGTH_LONG).show()
                    } else {
                        exportBook = null
                        exportOpen = true
                    }
                },
                modifier = Modifier.weight(1f).heightIn(min = 46.dp)
            ) { Text("📤 خروجی متنی", fontSize = Ds.fsSmall) }
            OutlinedButton(
                onClick = { importText = ""; importOpen = true },
                modifier = Modifier.weight(1f).heightIn(min = 46.dp)
            ) { Text("📥 ورودی متنی", fontSize = Ds.fsSmall) }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "تحلیل‌ها در فایل پشتیبان هم می‌روند. با «خروجی متنی» می‌توانید آن‌ها را به گوشی دیگر یا همکار بفرستید (فایل‌های نمونهٔ PDF همراهش نمی‌رود).",
            fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))

        if (all.isEmpty()) {
            EmptyHint("📚", "هنوز تحلیلی ثبت نشده است\nیک کتاب و سال انتخاب کنید، نمونه‌آزمون‌های معلم را بدهید و تحلیل بگیرید.")
            return@Column
        }

        val groups = all.groupBy { it.bookTitle }
        groups.forEach { (title, items) ->
            val done = items.count { it.analyzed }
            FoldCard(
                icon = "📚",
                title = "$title (${GradeFmt.fa(items.size.toString())})",
                startOpen = groups.size == 1,
                stateKey = "ta|$title"
            ) {
                Text(
                    "${GradeFmt.fa(done.toString())} تحلیل آماده برای شبیه‌سازی",
                    fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = Ds.spaceSm)
                )
                // فیلتر معلم و سال (فقط وقتی بیش از یک گزینه هست)
                var fTeacher by remember(title) { mutableStateOf("") }
                var fYear by remember(title) { mutableStateOf("") }
                val teachers = items.map { it.teacher.trim() }.filter { it.isNotEmpty() }.distinct()
                val years = items.map { it.yearLabel }.distinct()
                if (teachers.size > 1) {
                    FilterRow("معلم", teachers, fTeacher) { fTeacher = it }
                }
                if (years.size > 1) {
                    FilterRow("سال", years, fYear) { fYear = it }
                }
                val shownItems = items.filter {
                    (fTeacher.isEmpty() || it.teacher.trim() == fTeacher) && (fYear.isEmpty() || it.yearLabel == fYear)
                }
                if (shownItems.isEmpty()) {
                    Text("موردی با این فیلتر نیست.", fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                shownItems.sortedWith(compareByDescending<TeacherAnalysis> { it.year }.thenByDescending { it.createdAt }).forEach { a ->
                    val sp = TeacherAnalysisStore.specOf(a)
                    val samples = savedTeacherSamples(context, a.id).size
                    val lines = ArrayList<String>()
                    lines.add(if (sp == null) "⏳ هنوز تحلیل نشده" else "✓ تحلیل ثبت شد • ${GradeFmt.fa(sp.total.toString())} سوال")
                    if (samples > 0) lines.add("📎 ${GradeFmt.fa(samples.toString())} نمونه بارگذاری شده")
                    if (a.note.isNotBlank()) lines.add(a.note)
                    ItemCard(
                        icon = if (sp == null) "⏳" else "✅",
                        title = "سال ${a.yearLabel}" + if (a.teacher.isNotBlank()) " • ${a.teacher}" else "",
                        subtitle = lines.joinToString("\n"),
                        showSubtitle = true,
                        onClick = { onOpen(a.id) }
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
            Spacer(Modifier.height(Ds.spaceSm))
        }
        Spacer(Modifier.height(16.dp))
    }

    if (exportOpen) {
        val readyBooks = all.filter { it.analyzed }.map { it.bookTitle }.distinct()
        val shown = all.count { it.analyzed && (exportBook == null || it.bookTitle == exportBook) }
        fun text() = TeacherAnalysisStore.exportText(context, exportBook)
        AlertDialog(
            onDismissRequest = { exportOpen = false },
            title = { Text("خروجی متنی تحلیل‌ها", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "فایل متنی تحلیل‌ها را برای گوشی دیگر یا همکار بفرستید؛ آن‌جا با «ورودی متنی» اضافه می‌شود. فقط تحلیل‌های آماده می‌آیند.",
                        fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val allLabel = "همهٔ کتاب‌ها (${GradeFmt.fa(all.count { it.analyzed }.toString())} تحلیل)"
                    if (exportBook == null) {
                        Button(
                            onClick = { exportBook = null }, modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                        ) { Text("✓ $allLabel", maxLines = 1) }
                    } else {
                        OutlinedButton(onClick = { exportBook = null }, modifier = Modifier.fillMaxWidth()) { Text(allLabel, maxLines = 1) }
                    }
                    readyBooks.forEach { t ->
                        if (exportBook == t) {
                            Button(
                                onClick = { exportBook = t }, modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                            ) { Text("✓ $t", maxLines = 1) }
                        } else {
                            OutlinedButton(onClick = { exportBook = t }, modifier = Modifier.fillMaxWidth()) { Text(t, maxLines = 1) }
                        }
                    }
                    Text("${GradeFmt.fa(shown.toString())} تحلیل در خروجی می‌آید", fontSize = Ds.fsCaption, color = GreenDark)
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        copyToClipboard(context, text())
                        Toast.makeText(context, "متن کپی شد", Toast.LENGTH_SHORT).show()
                    }) { Text("📋 کپی") }
                    TextButton(onClick = {
                        try {
                            val dir = File(context.cacheDir, "shared").also { it.mkdirs() }
                            val f = File(dir, "azmoonyar-analyses.txt")
                            f.writeText(text(), Charsets.UTF_8)
                            shareFile(context, f, "text/plain", "ارسال تحلیل‌ها", "تحلیل آزمون‌های معلم (آزمون‌یار)")
                            exportOpen = false
                        } catch (e: Exception) {
                            Toast.makeText(context, "ساخت فایل ناموفق بود", Toast.LENGTH_LONG).show()
                        }
                    }) { Text("📤 ارسال فایل") }
                }
            },
            dismissButton = { TextButton(onClick = { exportOpen = false }) { Text("✕") } }
        )
    }

    if (importOpen) {
        val parsed = remember(importText) { if (importText.isBlank()) null else TeacherAnalysisExchange.parseText(importText) }
        val preview = remember(parsed, tick) {
            parsed?.let { p -> TeacherAnalysisStore.previewImport(context, p.items) { t -> libBooks.firstOrNull { b -> b.title == t }?.id } }
        }
        val missing = parsed?.items?.map { it.bookTitle }?.distinct()?.filter { t -> libBooks.none { it.title == t } }.orEmpty()
        AlertDialog(
            onDismissRequest = { importOpen = false },
            title = { Text("ورودی متنی تحلیل‌ها", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "متنی را که از «خروجی متنی» گرفته‌اید بچسبانید یا فایلش را انتخاب کنید. چیزی از تحلیل‌های فعلی پاک یا عوض نمی‌شود؛ فقط تحلیل تازه اضافه می‌شود.",
                        fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it.take(MAX_IMPORT_CHARS) },
                        label = { Text("متن تحلیل‌ها", fontSize = Ds.fsCaption) },
                        minLines = 3, maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            try {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val t = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                if (t.isBlank()) Toast.makeText(context, "کلیپ‌بورد خالی است", Toast.LENGTH_SHORT).show()
                                else importText = t.take(MAX_IMPORT_CHARS)
                            } catch (e: Exception) { }
                        }) { Text("📋 چسباندن", fontSize = Ds.fsSmall) }
                        TextButton(onClick = { textPicker.launch(arrayOf("text/plain", "application/octet-stream", "*/*")) }) {
                            Text("📁 انتخاب فایل", fontSize = Ds.fsSmall)
                        }
                    }
                    if (importText.isNotBlank()) {
                        if (parsed == null || preview == null) {
                            Text(
                                "⚠️ این متن، خروجی تحلیل آزمون‌یار نیست یا ناقص کپی شده است (باید با «AZMOONYAR-ANALYSES» شروع شود و تا آخر کپی شده باشد).",
                                fontSize = Ds.fsCaption, lineHeight = 18.sp, color = Danger
                            )
                        } else {
                            val books = parsed.items.map { it.bookTitle }.distinct().size
                            Text(
                                "✓ ${GradeFmt.fa(parsed.items.size.toString())} تحلیل از ${GradeFmt.fa(books.toString())} کتاب: " +
                                    "${GradeFmt.fa(preview.added.toString())} جدید، ${GradeFmt.fa(preview.filled.toString())} تکمیل، " +
                                    "${GradeFmt.fa(preview.same.toString())} از قبل بود" +
                                    (if (parsed.skipped > 0) "؛ ${GradeFmt.fa(parsed.skipped.toString())} مورد نامعتبر نادیده شد" else ""),
                                fontSize = Ds.fsCaption, lineHeight = 18.sp, color = GreenDark
                            )
                            if (missing.isNotEmpty()) {
                                Text(
                                    "ℹ️ کتاب " + missing.joinToString("، ") { "«$it»" } +
                                        " در کتابخانهٔ این گوشی نیست؛ تحلیل ذخیره می‌شود و بعد از اضافه شدن کتابی با همان نام، در شبیه‌سازی دیده می‌شود.",
                                    fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = preview != null && (preview.added + preview.filled) > 0,
                    onClick = {
                        if (preview != null) {
                            TeacherAnalysisStore.commitImport(context, preview)
                            Toast.makeText(
                                context,
                                "${GradeFmt.fa(preview.added.toString())} تحلیل اضافه و ${GradeFmt.fa(preview.filled.toString())} تکمیل شد",
                                Toast.LENGTH_LONG
                            ).show()
                            importOpen = false
                            importText = ""
                            tick++
                        }
                    }
                ) { Text("افزودن") }
            },
            dismissButton = { TextButton(onClick = { importOpen = false }) { Text("✕") } }
        )
    }

    if (newOpen) {
        AlertDialog(
            onDismissRequest = { newOpen = false },
            title = { Text("تحلیل تازه", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("کدام کتاب؟", fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    libBooks.forEach { b ->
                        val sel = b.id == pickBookId
                        if (sel) {
                            Button(
                                onClick = { pickBookId = b.id },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                            ) { Text("✓ " + b.title, maxLines = 1) }
                        } else {
                            OutlinedButton(onClick = { pickBookId = b.id }, modifier = Modifier.fillMaxWidth()) {
                                Text(b.title, maxLines = 1)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { yearText = it.take(20) },
                        label = { Text("سال (مثلاً ۱۴۰۴)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TeacherField(teacherText, { teacherText = it }, TeacherAnalysisStore.knownTeachers(all))
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it.take(60) },
                        label = { Text("توضیح اختیاری (مدرسه، ...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = pickBookId.isNotBlank(),
                    onClick = {
                        val b = libBooks.firstOrNull { it.id == pickBookId }
                        if (b != null) {
                            val a = TeacherAnalysisStore.create(context, b.id, b.title, yearText, noteText, teacherText)
                            newOpen = false
                            tick++
                            onOpen(a.id)
                        }
                    }
                ) { Text("ساخت") }
            },
            dismissButton = { TextButton(onClick = { newOpen = false }) { Text("✕") } }
        )
    }
}

/** یک تحلیل: بارگذاری نمونه‌آزمون‌ها، ارسال برای تحلیل، چسباندن مشخصات و ویرایش بخش‌های کتاب */
@Composable
fun TeacherAnalysisEditScreen(
    analysisId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }
    val a = remember(tick, analysisId) { TeacherAnalysisStore.get(context, analysisId) }
    if (a == null) {
        Column(modifier = Modifier.fillMaxSize().padding(Ds.spaceLg)) {
            ManageHeader(title = "تحلیل آزمون‌های معلم", crumb = "آزمون‌ساز", onBack = onBack)
            EmptyHint("🔎", "این تحلیل پیدا نشد\nشاید حذف شده باشد.", "بازگشت", onBack)
        }
        return
    }

    val book = remember(a.bookId, a.bookTitle) {
        val saved = LibraryStore.saved(context)
        saved.firstOrNull { it.id == a.bookId } ?: saved.firstOrNull { it.title == a.bookTitle }
    }
    val bookFiles = remember(book) { book?.let { listOf(LibraryStore.fileName(it.id)) }.orEmpty() }
    val bookDir = remember { LibraryStore.dir(context) }

    var yearText by remember(a.id) { mutableStateOf(a.year) }
    var noteText by remember(a.id) { mutableStateOf(a.note) }
    var teacherText by remember(a.id) { mutableStateOf(a.teacher) }
    val knownTeachers = remember(a.id, tick) { TeacherAnalysisStore.knownTeachers(TeacherAnalysisStore.loadAll(context)) }
    var total by remember { mutableIntStateOf(0) }
    var from by remember { mutableStateOf("") }
    var to by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var sampleFiles by remember(a.id) { mutableStateOf<List<File>>(savedTeacherSamples(context, a.id)) }
    var sampleCounts by remember { mutableStateOf<List<Int>>(emptyList()) }
    var sampleAppend by remember { mutableStateOf(false) }
    var partsOpen by remember { mutableStateOf(false) }
    var partsText by remember { mutableStateOf("") }
    var deleteAsk by remember { mutableStateOf(false) }
    // نتیجهٔ اعتبارسنجیِ متن چسبانده‌شده؛ اگر هشدار مهم دارد تا تأیید معلم ثبت نمی‌شود
    var pending by remember { mutableStateOf<Pair<String, com.example.quizapp.SpecCheck.Result>?>(null) }
    var problemInfo by remember { mutableStateOf<List<String>?>(null) }
    var viewOpen by remember { mutableStateOf(false) }

    suspend fun reloadSamples(fs: List<File>) {
        sampleFiles = fs
        sampleCounts = samplePageCounts(fs)
    }
    LaunchedEffect(a.id) { if (sampleFiles.isNotEmpty()) reloadSamples(sampleFiles) }
    LaunchedEffect(bookFiles) {
        if (bookFiles.isNotEmpty()) {
            total = countExamPages(context, bookFiles, bookDir)
            if (total > 0) {
                from = "1"
                to = total.toString()
            }
        }
    }

    val samplePageCount = sampleCounts.sum()
    val f = from.toIntOrNull()
    val t = to.toIntOrNull()
    val rangeOk = total > 0 && f != null && t != null && f >= 1 && t <= total && f <= t
    val spec = TeacherAnalysisStore.specOf(a)

    val samplePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<android.net.Uri> ->
        if (uris.isNotEmpty()) scope.launch {
            val room = if (sampleAppend) MAX_SAMPLE_FILES - sampleFiles.size else MAX_SAMPLE_FILES
            if (uris.size > room) {
                Toast.makeText(context, "حداکثر $MAX_SAMPLE_FILES نمونه؛ فقط $room مورد اول گرفته شد", Toast.LENGTH_LONG).show()
            }
            val fs = importTeacherSamples(context, a.id, uris, sampleAppend)
            reloadSamples(fs)
            if (sampleCounts.sum() == 0) Toast.makeText(context, "فایل نمونه خوانده نشد", Toast.LENGTH_LONG).show()
            tick++
        }
    }

    fun saveInfo() {
        TeacherAnalysisStore.update(context, a.copy(year = yearText.trim(), note = noteText.trim(), teacher = teacherText.trim()))
        tick++
    }

    fun analyze() {
        val book0 = book
        if (book0 == null) {
            Toast.makeText(context, "کتابِ این تحلیل دیگر در کتابخانه نیست", Toast.LENGTH_LONG).show()
            return
        }
        if (!rangeOk || f == null || t == null) {
            Toast.makeText(context, "صفحه‌ها را درست بنویسید (۱ تا $total)", Toast.LENGTH_LONG).show()
            return
        }
        if (sampleFiles.isEmpty() || samplePageCount == 0) {
            Toast.makeText(context, "اول نمونه‌آزمون معلم را بارگذاری کنید", Toast.LENGTH_LONG).show()
            return
        }
        scope.launch {
            busy = true
            val msg = ExamPrompts.analyzeSample(t - f + 1, samplePageCount, f, sampleCounts)
            try {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("prompt", msg))
                Toast.makeText(context, "پیام تحلیل کپی شد", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) { }
            val err = shareExamFilesRange(
                context, bookFiles, f, t, "ارسال برای تحلیل نمونه", msg, bookDir, samples = sampleFiles
            )
            busy = false
            if (err != null) Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            else Toast.makeText(context, "جواب هوش مصنوعی را کپی کنید و به اینجا برگردید؛ «چسباندن مشخصات» را بزنید", Toast.LENGTH_LONG).show()
        }
    }

    fun saveSpec(raw: String, parsed: TeacherSpec) {
        TeacherAnalysisStore.update(context, a.copy(raw = raw, parts = ""))
        tick++
        Toast.makeText(context, "تحلیل ثبت شد: ${parsed.total} سوال", Toast.LENGTH_LONG).show()
    }

    fun copyFixMessage(problems: List<String>) {
        try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("fix", com.example.quizapp.SpecCheck.fixMessage(problems)))
            Toast.makeText(context, "پیام اصلاح کپی شد؛ برای هوش مصنوعی بفرستید", Toast.LENGTH_LONG).show()
        } catch (e: Exception) { }
    }

    fun pasteSpec() {
        val raw = try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        } catch (e: Exception) { "" }
        if (raw.isBlank()) {
            Toast.makeText(context, "چیزی کپی نشده است؛ جواب هوش مصنوعی را کپی کنید و دوباره بزنید", Toast.LENGTH_LONG).show()
            return
        }
        val res = com.example.quizapp.SpecCheck.check(raw)
        val parsed = res.spec
        when {
            parsed == null -> problemInfo = res.errors
            res.serious.isNotEmpty() -> pending = raw to res
            else -> {
                saveSpec(raw, parsed)
                if (res.minor.isNotEmpty()) Toast.makeText(context, "نکته: " + res.minor.first(), Toast.LENGTH_LONG).show()
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Ds.spaceLg),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ManageHeader(title = "تحلیل آزمون‌های معلم", crumb = a.bookTitle, onBack = onBack)

        // ۱) کتاب و سال
        FoldCard(icon = "📚", title = "کتاب و سال", startOpen = true) {
            Text("کتاب: ${a.bookTitle}", fontWeight = FontWeight.Bold, fontSize = Ds.fsBody)
            if (book == null) {
                Text(
                    "⚠️ این کتاب دیگر در کتابخانه نیست؛ تحلیل ثبت‌شده هنوز برای شبیه‌سازی قابل استفاده است ولی ارسال برای تحلیل جدید ممکن نیست.",
                    fontSize = Ds.fsCaption, color = Danger, lineHeight = 18.sp
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = yearText, onValueChange = { yearText = it.take(20) },
                label = { Text("سال") }, singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Spacer(Modifier.height(8.dp))
            TeacherField(teacherText, { teacherText = it }, knownTeachers)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = noteText, onValueChange = { noteText = it.take(60) },
                label = { Text("توضیح اختیاری (مدرسه، ...)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            if (yearText.trim() != a.year || noteText.trim() != a.note || teacherText.trim() != a.teacher) {
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { saveInfo() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                ) { Text("ذخیرهٔ سال، معلم و توضیح") }
            }
        }

        // ۲) نمونه‌آزمون‌ها
        FoldCard(
            icon = "📎",
            title = "نمونه‌آزمون‌های معلم" + if (sampleFiles.isNotEmpty()) " (${GradeFmt.fa(sampleFiles.size.toString())})" else "",
            startOpen = sampleFiles.isEmpty(),
            stateKey = a.id
        ) {
            Text(
                "از یک تا $MAX_SAMPLE_FILES آزمونِ این معلم در همین سال بدهید؛ هر فایل یک آزمون حساب می‌شود (آزمونی که چند عکس دارد را در یک PDF بگذارید). هر چه نمونه بیشتر باشد، تحلیلِ عادت معلم دقیق‌تر است.",
                fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            if (sampleFiles.isEmpty()) {
                Button(
                    onClick = { sampleAppend = false; samplePicker.launch(arrayOf("application/pdf", "image/*")) },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                ) { Text("انتخاب نمونه (PDF یا عکس)", fontWeight = FontWeight.Bold) }
            } else {
                sampleFiles.forEachIndexed { i, file ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "✓ نمونهٔ ${i + 1} • ${sampleCounts.getOrElse(i) { 0 }} صفحه",
                            color = GreenDark, fontWeight = FontWeight.Bold, fontSize = Ds.fsSmall
                        )
                        TextButton(onClick = {
                            file.delete()
                            scope.launch { reloadSamples(savedTeacherSamples(context, a.id)); tick++ }
                        }) { Text("حذف", fontSize = Ds.fsSmall) }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (sampleFiles.size < MAX_SAMPLE_FILES) {
                        TextButton(onClick = { sampleAppend = true; samplePicker.launch(arrayOf("application/pdf", "image/*")) }) {
                            Text("＋ افزودن نمونه", fontSize = Ds.fsSmall)
                        }
                    }
                    TextButton(onClick = { sampleAppend = false; samplePicker.launch(arrayOf("application/pdf", "image/*")) }) {
                        Text("تغییر همه", fontSize = Ds.fsSmall)
                    }
                    TextButton(onClick = {
                        clearTeacherSamples(context, a.id)
                        sampleFiles = emptyList(); sampleCounts = emptyList(); tick++
                    }) { Text("حذف همه", fontSize = Ds.fsSmall) }
                }
            }
        }

        // ۳) تحلیل
        FoldCard(
            icon = "🔍",
            title = "تحلیل" + if (spec != null) " ✓" else "",
            startOpen = true,
            stateKey = a.id + "|an"
        ) {
            if (spec == null) {
                Text(
                    "بازهٔ صفحه‌های کتاب را مشخص کنید و نمونه‌ها را همراه کتاب برای هوش مصنوعی بفرستید. جوابش را کپی کنید و اینجا بچسبانید؛ فقط یک بار تحلیل کافی است.",
                    fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                if (book != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = from, onValueChange = { from = it.filter { c -> c.isDigit() }.take(5) },
                            label = { Text("از صفحه") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = to, onValueChange = { to = it.filter { c -> c.isDigit() }.take(5) },
                            label = { Text("تا صفحه") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (rangeOk) "✓ ${t!! - f!! + 1} صفحه از کتاب (کل: $total)" else "بازهٔ صفحه‌ها درست نیست (۱ تا $total)",
                        fontSize = Ds.fsCaption, color = if (rangeOk) GreenDark else Danger
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { viewOpen = true },
                        enabled = total > 0,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp)
                    ) { Text("📖 دیدن صفحه‌های کتاب و انتخاب بازه", fontSize = Ds.fsSmall) }
                    Spacer(Modifier.height(8.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { analyze() },
                        enabled = !busy && book != null && sampleFiles.isNotEmpty() && samplePageCount > 0 && rangeOk,
                        modifier = Modifier.weight(1f).height(46.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                    ) { Text(if (busy) "صبر کنید..." else "📤 ارسال برای تحلیل", fontSize = Ds.fsSmall, fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = { pasteSpec() },
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) { Text("📋 چسباندن مشخصات", fontSize = Ds.fsSmall) }
                }
            } else {
                Text(
                    "✓ تحلیل ثبت شد و در «شبیه‌سازی آزمون معلم» برای کتاب «${a.bookTitle}» (سال ${a.yearLabel}) در دسترس است.",
                    color = GreenDark, fontWeight = FontWeight.Bold, fontSize = Ds.fsCaption, lineHeight = 18.sp
                )
                Spacer(Modifier.height(6.dp))
                spec.summaryLines().forEach { line ->
                    Text(line, fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurface)
                }
                TextButton(onClick = {
                    partsText = TeacherSpec.partsToText(spec.effectiveParts())
                    partsOpen = true
                }) { Text("✏️ ویرایش بخش‌های کتاب", fontSize = Ds.fsSmall) }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { pasteSpec() }) { Text("📋 چسباندن دوباره", fontSize = Ds.fsSmall) }
                    TextButton(onClick = {
                        TeacherAnalysisStore.update(context, a.copy(raw = "", parts = ""))
                        tick++
                    }) { Text("حذف مشخصات", fontSize = Ds.fsSmall) }
                }
            }
        }

        OutlinedButton(
            onClick = { deleteAsk = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp)
        ) { Text("🗑 حذف این تحلیل", color = Danger) }
        Spacer(Modifier.height(16.dp))
    }

    if (viewOpen && book != null) {
        BookPageViewerDialog(
            fileNames = bookFiles, dir = bookDir, total = total, from = from, to = to,
            onApply = { a1, b1 -> from = a1; to = b1 },
            onClose = { viewOpen = false }
        )
    }

    if (partsOpen) {
        AlertDialog(
            onDismissRequest = { partsOpen = false },
            title = { Text("بخش‌های کتاب", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        "هر بخش در یک خط، به شکل «نام بخش: تعداد». نسبت‌ها مهم‌اند، نه عدد دقیق. خط را پاک کنید تا بخش حذف شود یا بخش تازه اضافه کنید. اگر همه را پاک کنید به نتیجهٔ تحلیل برمی‌گردد.",
                        fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = partsText, onValueChange = { partsText = it },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 260.dp),
                        placeholder = { Text("واژه‌آموزی: 3\nسوال‌های پایان درس: 4\nنام شاعر: 1", fontSize = Ds.fsSmall) }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val parts = TeacherSpec.parseParts(partsText)
                    TeacherAnalysisStore.update(
                        context, a.copy(parts = if (parts.isEmpty()) "" else TeacherSpec.partsToText(parts))
                    )
                    tick++
                    partsOpen = false
                }) { Text("ذخیره") }
            },
            dismissButton = { TextButton(onClick = { partsOpen = false }) { Text("انصراف") } }
        )
    }

    problemInfo?.let { errs ->
        AlertDialog(
            onDismissRequest = { problemInfo = null },
            title = { Text("مشخصات خوانده نشد", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    errs.forEach { Text("• $it", fontSize = Ds.fsBody, lineHeight = 20.sp) }
                    Text(
                        "کل جواب هوش مصنوعی را از «مشخصات آزمون معلم» تا آخرین خط کپی کنید. یا پیام اصلاح را برایش بفرستید تا دوباره بنویسد.",
                        fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = { TextButton(onClick = { copyFixMessage(errs); problemInfo = null }) { Text("کپی پیام اصلاح") } },
            dismissButton = { TextButton(onClick = { problemInfo = null }) { Text("بستن") } }
        )
    }

    pending?.let { (raw, res) ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("این متن ناقص یا ناهماهنگ است", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    res.serious.forEach { Text("⚠️ $it", fontSize = Ds.fsBody, lineHeight = 20.sp) }
                    res.minor.forEach {
                        Text("• $it", fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        "بهتر است پیام اصلاح را برای هوش مصنوعی بفرستید و جواب درست را دوباره بچسبانید. اگر مطمئنید، می‌توانید همین را ثبت کنید.",
                        fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { copyFixMessage(res.problems); pending = null }) { Text("کپی پیام اصلاح") }
            },
            dismissButton = {
                TextButton(onClick = {
                    res.spec?.let { saveSpec(raw, it) }
                    pending = null
                }) { Text("ثبت با همین حال", color = Danger) }
            }
        )
    }

    if (deleteAsk) {
        AlertDialog(
            onDismissRequest = { deleteAsk = false },
            title = { Text("حذف این تحلیل؟") },
            text = { Text("تحلیل و نمونه‌های بارگذاری‌شدهٔ «${a.bookTitle}» (سال ${a.yearLabel}) پاک می‌شود و دیگر در شبیه‌سازی دیده نمی‌شود.") },
            confirmButton = {
                TextButton(onClick = {
                    TeacherAnalysisStore.delete(context, a.id)
                    deleteAsk = false
                    onBack()
                }) { Text("حذف", color = Danger) }
            },
            dismissButton = { TextButton(onClick = { deleteAsk = false }) { Text("انصراف") } }
        )
    }
}

/** فیلد «معلم» با پیشنهادِ نام‌های ثبت‌شده (تا یک نام به چند شکل نوشته نشود) */
@Composable
private fun TeacherField(value: String, onChange: (String) -> Unit, known: List<String>) {
    Column {
        OutlinedTextField(
            value = value, onValueChange = { onChange(it.take(40)) },
            label = { Text("معلم (اختیاری)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        val sugg = known.filter { it != value.trim() }.take(8)
        if (sugg.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                sugg.forEach { n -> OutlinedButton(onClick = { onChange(n) }) { Text(n, maxLines = 1, fontSize = Ds.fsSmall) } }
            }
        }
    }
}

/** ردیف فیلتر: «همه» و هر گزینه؛ گزینهٔ انتخاب‌شده سبز است. انتخاب دوباره‌اش فیلتر را برمی‌دارد */
@Composable
private fun FilterRow(label: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label + ":", fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        (listOf("") + options).forEach { o ->
            val on = o == selected
            val text = if (o.isEmpty()) "همه" else o
            if (on) {
                Button(
                    onClick = { onSelect("") },
                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                ) { Text(text, maxLines = 1, fontSize = Ds.fsSmall) }
            } else {
                OutlinedButton(onClick = { onSelect(o) }) { Text(text, maxLines = 1, fontSize = Ds.fsSmall) }
            }
        }
    }
}
