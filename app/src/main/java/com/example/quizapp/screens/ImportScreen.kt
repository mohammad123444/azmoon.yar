package com.example.quizapp.screens

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import com.example.quizapp.ExamStore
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.Book
import com.example.quizapp.ExamPackage
import com.example.quizapp.ExamText
import com.example.quizapp.FileInspection
import com.example.quizapp.FileInspector
import com.example.quizapp.FileKind
import com.example.quizapp.OnlineApi
import com.example.quizapp.OnlineException
import com.example.quizapp.ResultCodec
import com.example.quizapp.SharedExam
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenLight
import com.example.quizapp.ui.theme.GreenPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ImportRed = Color(0xFFC62828)
private val ImportRedLight = Color(0xFFFFEBEE)

private const val IMPORT_FAILED =
    "وارد کردن انجام نشد. فایل را دوباره انتخاب کنید؛ اگر باز هم نشد، از فرستنده بخواهید دوباره بفرستد. آزمون‌های شما بدون تغییر ماندند."

/**
 * دریافت آزمون: فقط فایل json ساخته‌شده در آزمون‌یار (+ کد آنلاین در صورت تنظیم، و جست‌وجو در اینترنت).
 * هر فایل ابتدا فقط بررسی می‌شود (نام، نوع، اندازه، سالم بودن) و بعد از تأیید دانش‌آموز وارد می‌شود؛
 * فایل نامعتبر هیچ چیزی را تغییر نمی‌دهد.
 */
@Composable
fun ImportScreen(
    initialText: String = "",
    books: List<Book> = emptyList(),
    onBooksChange: (List<Book>) -> Unit = {},
    presetBook: String = "",
    presetChapter: String = "",
    onCreate: (kind: Int, book: String, chapter: String) -> Unit = { _, _, _ -> },
    onImported: (SharedExam) -> Unit,
    onOpenSearch: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()

    var busy by remember { mutableStateOf(false) }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var inspection by remember { mutableStateOf<FileInspection?>(null) }
    var importError by remember { mutableStateOf<String?>(null) }
    var onlineCode by remember { mutableStateOf("") }
    var onlineMsg by remember { mutableStateOf<String?>(null) }
    var onlineBusy by remember { mutableStateOf(false) }
    var linkText by remember { mutableStateOf("") }
    var linkMsg by remember { mutableStateOf<String?>(null) }
    var linkOpen by rememberSaveable { mutableStateOf(false) }

    // دریافت آزمون آنلاین با کد (دانش‌آموز بدون ورود)
    fun fetchOnline(raw: String) {
        scope.launch {
            onlineBusy = true
            onlineMsg = null
            try {
                val shared = withContext(Dispatchers.IO) { OnlineApi.fetchExam(context, raw) }
                onlineCode = ""
                onImported(shared)
            } catch (e: OnlineException) {
                onlineMsg = e.userMessage
                linkMsg = e.userMessage
            } catch (e: Exception) {
                onlineMsg = "دریافت انجام نشد. دوباره امتحان کنید."
            }
            onlineBusy = false
        }
    }

    // دریافت آزمون از لینک (کپی‌شده از پیام): لینک کامل، لینک کوتاه با کد، یا کد
    fun importFromLink(raw: String) {
        val t = raw.trim()
        val offline = ExamText.fromShareText(t)
        when {
            offline != null -> { linkText = ""; linkMsg = null; onImported(offline) }
            OnlineApi.configured && OnlineApi.codeFromText(t) != null -> { linkMsg = null; fetchOnline(t) }
            else -> linkMsg = "لینک معتبر نیست. کل لینک را همان‌طور که دریافت کرده‌اید بچسبانید."
        }
    }

    // اگر لینک azmoon://exam?c=کد باز شده باشد، خودکار دریافت می‌شود
    LaunchedEffect(initialText) {
        if (initialText.startsWith("azmoon://exam?c=") && OnlineApi.configured && OnlineApi.codeFromText(initialText) != null) {
            onlineCode = OnlineApi.codeFromText(initialText).orEmpty()
            fetchOnline(initialText)
        }
    }

    // بررسی فایل انتخاب‌شده (بدون ذخیره یا کپی)
    fun inspectPicked(uri: Uri?) {
        if (uri == null) return
        scope.launch {
            busy = true
            importError = null
            val result = withContext(Dispatchers.IO) { FileInspector.inspect(context, uri) }
            pickedUri = uri
            inspection = result
            busy = false
        }
    }

    fun clearPicked() {
        pickedUri = null
        inspection = null
        importError = null
    }

    // وارد کردن فایلِ بررسی‌شده
    fun importPicked() {
        val uri = pickedUri ?: return
        scope.launch {
            busy = true
            importError = null
            val incoming = withContext(Dispatchers.IO) {
                try {
                    ExamPackage.readIncomingFromUri(context, uri)
                } catch (e: Exception) {
                    null
                }
            }
            busy = false
            val shared = incoming?.exam
            if (shared != null) {
                clearPicked()
                onImported(shared)
            } else {
                importError = IMPORT_FAILED
            }
        }
    }

    // بعد از انتخاب فایل، نتیجهٔ بررسی بالای صفحه دیده می‌شود
    LaunchedEffect(inspection) {
        if (inspection != null) scroll.animateScrollTo(0)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(scroll)
            .padding(16.dp)
    ) {
        val info = inspection
        if (info != null) {
            InspectionCard(
                info = info,
                busy = busy,
                error = importError,
                onImport = { importPicked() },
                onCancel = { clearPicked() }
            )
            Spacer(Modifier.height(14.dp))
        } else if (busy) {
            Text("در حال بررسی فایل...", color = Color.Gray)
            Spacer(Modifier.height(14.dp))
        }

        // اولین گزینه: ساخت آزمون جدید (کتاب و فصل را انتخاب می‌کنید و نوع آزمون را)
        CreateExamCard(
            books = books,
            onBooksChange = onBooksChange,
            presetBook = presetBook,
            presetChapter = presetChapter,
            onCreate = onCreate
        )
        Spacer(Modifier.height(10.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { linkOpen = !linkOpen },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🔗 لینک آزمون", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(if (linkOpen) "⌃" else "⌄", fontSize = 22.sp)
                }
                if (linkOpen) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "اگر با لمس لینک، آزمون در برنامه باز نشد، لینک را کپی کنید و اینجا بچسبانید.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 20.sp
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = linkText,
                    onValueChange = { linkText = it; linkMsg = null },
                    label = { Text("لینک آزمون") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                val lm = linkMsg
                if (lm != null) {
                    Spacer(Modifier.height(6.dp))
                    Text("❌ $lm", color = ImportRed, fontSize = 14.sp, lineHeight = 21.sp)
                }
                if (onlineBusy) {
                    Spacer(Modifier.height(6.dp))
                    Text("در حال دریافت...", fontSize = 13.sp, color = Color.Gray)
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { importFromLink(linkText) },
                    enabled = !onlineBusy && linkText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                ) { Text("دریافت آزمون از لینک", fontSize = 16.sp) }
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        if (OnlineApi.configured) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("🔢 کد آزمون", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = onlineCode,
                        onValueChange = { onlineCode = it.take(40) },
                        label = { Text("کد آزمون (مثلاً K7M2QX)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val om = onlineMsg
                    if (om != null) {
                        Spacer(Modifier.height(6.dp))
                        Text("❌ $om", color = ImportRed, fontSize = 14.sp, lineHeight = 21.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { fetchOnline(onlineCode) },
                        enabled = !onlineBusy && onlineCode.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                    ) { Text(if (onlineBusy) "در حال دریافت..." else "دریافت آزمون", fontSize = 16.sp) }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        SearchCard(enabled = !busy, onClick = onOpenSearch)
        Spacer(Modifier.height(16.dp))
    }
}

/** ساخت آزمون جدید: انتخاب (یا ساختن) کتاب و فصل، بعد نوع آزمون */
@Composable
private fun CreateExamCard(
    books: List<Book>,
    onBooksChange: (List<Book>) -> Unit,
    presetBook: String,
    presetChapter: String,
    onCreate: (kind: Int, book: String, chapter: String) -> Unit
) {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(presetBook.isNotBlank()) }
    var selBook by rememberSaveable { mutableStateOf(presetBook) }
    var selChapter by rememberSaveable { mutableStateOf(presetChapter) }

    // کتاب یا فصلِ انتخاب‌شده اگر پاک شده باشد، انتخاب خالی حساب می‌شود
    val book = books.firstOrNull { it.name == selBook }
    val chapters = book?.allChapters.orEmpty()
    val curBook = book?.name.orEmpty()
    val curChapter = selChapter.takeIf { it in chapters }.orEmpty()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { open = !open },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("✍️ ساخت آزمون جدید", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(if (open) "⌃" else "⌄", fontSize = 22.sp)
            }
            if (open) {
                Spacer(Modifier.height(10.dp))
                NamePicker(
                    label = "کتاب",
                    selected = curBook,
                    options = books.map { it.name },
                    newLabel = "نام کتاب تازه (مثلاً عربی هفتم)",
                    onSelect = { selBook = it; selChapter = "" },
                    onAdd = { name ->
                        if (books.any { it.name == name }) {
                            Toast.makeText(context, "این کتاب قبلاً ساخته شده", Toast.LENGTH_SHORT).show()
                        } else {
                            onBooksChange(ExamStore.addBook(books, name))
                            selBook = name
                            selChapter = ""
                        }
                    }
                )
                if (curBook.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    NamePicker(
                        label = "فصل",
                        selected = curChapter,
                        options = chapters,
                        newLabel = "نام فصل تازه (مثلاً فصل ۱)",
                        onSelect = { selChapter = it },
                        onAdd = { name ->
                            if (name in chapters) {
                                Toast.makeText(context, "این فصل قبلاً ساخته شده", Toast.LENGTH_SHORT).show()
                            } else {
                                onBooksChange(ExamStore.addChapter(books, curBook, name))
                                selChapter = name
                            }
                        }
                    )
                }
                Spacer(Modifier.height(12.dp))
                if (curBook.isEmpty() || curChapter.isEmpty()) {
                    Text("اول کتاب و فصل را انتخاب کنید (یا تازه بسازید).", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionCard("📝", "سوال‌ها و پاسخ‌ها یکجا", "سوال‌ها، پاسخ‌ها و تحلیل را بچسبانید", { onCreate(0, curBook, curChapter) })
                        ActionCard("☑️", "آزمون تستی (گزینه‌به‌گزینه)", "سوال با چهار گزینه و گزینهٔ درست", { onCreate(1, curBook, curChapter) })
                        ActionCard("📎", "آزمون از PDF یا عکس", "سوال‌ها را از فایل بگیرید", { onCreate(2, curBook, curChapter) })
                    }
                }
            }
        }
    }
}

/** انتخابگر ساده: دکمه‌ای که فهرست گزینه‌ها را باز می‌کند + افزودن نام تازه */
@Composable
private fun NamePicker(
    label: String,
    selected: String,
    options: List<String>,
    newLabel: String,
    onSelect: (String) -> Unit,
    onAdd: (String) -> Unit
) {
    var open by rememberSaveable(label) { mutableStateOf(selected.isEmpty()) }
    var newText by rememberSaveable(label) { mutableStateOf("") }
    OutlinedButton(
        onClick = { open = !open },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Text(
            if (selected.isEmpty()) "انتخاب $label" else "$label: $selected",
            modifier = Modifier.weight(1f),
            maxLines = 1
        )
        Text(if (open) "⌃" else "⌄")
    }
    if (open) {
        Spacer(Modifier.height(6.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                options.forEach { opt ->
                    val on = opt == selected
                    TextButton(
                        onClick = { onSelect(opt); open = false },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            (if (on) "✓ " else "") + opt,
                            modifier = Modifier.weight(1f),
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newText,
                        onValueChange = { newText = it },
                        label = { Text(newLabel, fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val n = newText.trim()
                            if (n.isNotEmpty()) { onAdd(n); newText = ""; open = false }
                        },
                        enabled = newText.isNotBlank()
                    ) { Text("افزودن") }
                }
            }
        }
    }
}

/** جست‌وجو در اینترنت: مثل «ساخت آزمون جدید» تاشو است (پیش‌فرض بسته) */
@Composable
private fun SearchCard(enabled: Boolean, onClick: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { open = !open },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "🔎 جست‌وجو در اینترنت",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(if (open) "⌃" else "⌄", fontSize = 22.sp)
            }
            if (open) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "PDF آزمون را پیدا و دریافت کنید. فقط این راه اینترنت می‌خواهد.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onClick,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) { Text("جست‌وجوی آزمون", fontSize = 16.sp) }
            }
        }
    }
}

/** نتیجهٔ بررسی فایل پیش از وارد کردن: نام، نوع، اندازه و سالم بودن */
@Composable
private fun InspectionCard(
    info: FileInspection,
    busy: Boolean,
    error: String?,
    onImport: () -> Unit,
    onCancel: () -> Unit
) {
    val ok = info.valid
    val bg = if (ok) GreenLight else ImportRedLight
    val fg = if (ok) GreenDark else ImportRed
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = bg)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("فایل انتخاب‌شده", color = fg, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(6.dp))
            Text("نام: ${info.name}", color = Color.Black, fontSize = 14.sp)
            Text("نوع: ${info.kindLabel}", color = Color.Black, fontSize = 14.sp)
            Text("اندازه: ${FileInspector.sizeText(info.sizeBytes)}", color = Color.Black, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            if (ok) {
                Text("✅ " + info.detail, color = fg, fontSize = 14.sp, lineHeight = 21.sp)
            } else {
                Text("❌ " + info.problem, color = fg, fontSize = 14.sp, lineHeight = 21.sp)
            }
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text("❌ $error", color = ImportRed, fontSize = 14.sp, lineHeight = 21.sp)
            }
            Spacer(Modifier.height(12.dp))
            if (ok) {
                Button(
                    onClick = onImport,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                ) {
                    Text(
                        when {
                            busy -> "در حال وارد کردن..."
                            else -> "ذخیرهٔ آزمون"
                        },
                        fontSize = 16.sp
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            OutlinedButton(
                onClick = onCancel,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text(if (ok) "انصراف" else "بستن") }
        }
    }
}
