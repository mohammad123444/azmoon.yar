package com.example.quizapp.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import com.example.quizapp.TeacherAnalysisStore
import com.example.quizapp.TeacherSpec
import com.example.quizapp.ui.theme.Danger
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenPrimary
import kotlinx.coroutines.launch
import java.io.File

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
                items.sortedWith(compareByDescending<TeacherAnalysis> { it.year }.thenByDescending { it.createdAt }).forEach { a ->
                    val sp = TeacherAnalysisStore.specOf(a)
                    val samples = savedTeacherSamples(context, a.id).size
                    val lines = ArrayList<String>()
                    lines.add(if (sp == null) "⏳ هنوز تحلیل نشده" else "✓ تحلیل ثبت شد • ${GradeFmt.fa(sp.total.toString())} سوال")
                    if (samples > 0) lines.add("📎 ${GradeFmt.fa(samples.toString())} نمونه بارگذاری شده")
                    if (a.note.isNotBlank()) lines.add(a.note)
                    ItemCard(
                        icon = if (sp == null) "⏳" else "✅",
                        title = "سال ${a.yearLabel}",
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
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it.take(60) },
                        label = { Text("توضیح اختیاری (نام معلم، مدرسه، ...)") },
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
                            val a = TeacherAnalysisStore.create(context, b.id, b.title, yearText, noteText)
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
        TeacherAnalysisStore.update(context, a.copy(year = yearText.trim(), note = noteText.trim()))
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

    fun pasteSpec() {
        val raw = try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        } catch (e: Exception) { "" }
        val parsed = if (raw.isBlank()) null else TeacherSpec.parse(raw)
        if (parsed == null) {
            Toast.makeText(
                context,
                if (raw.isBlank()) "چیزی کپی نشده است؛ جواب هوش مصنوعی را کپی کنید و دوباره بزنید"
                else "مشخصات آزمون در متن کپی‌شده پیدا نشد؛ کل بلاک جواب را کپی کنید",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        TeacherAnalysisStore.update(context, a.copy(raw = raw, parts = ""))
        tick++
        Toast.makeText(context, "تحلیل ثبت شد: ${parsed.total} سوال", Toast.LENGTH_LONG).show()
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
            OutlinedTextField(
                value = noteText, onValueChange = { noteText = it.take(60) },
                label = { Text("توضیح اختیاری (نام معلم، مدرسه، ...)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            if (yearText.trim() != a.year || noteText.trim() != a.note) {
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { saveInfo() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                ) { Text("ذخیرهٔ سال و توضیح") }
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
