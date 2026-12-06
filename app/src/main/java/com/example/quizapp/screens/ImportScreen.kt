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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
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
import com.example.quizapp.NotesStore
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

private val ImportRed = com.example.quizapp.ui.theme.Danger
private val ImportRedLight = com.example.quizapp.ui.theme.DangerLight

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
    onOpenSearch: () -> Unit,
    onOpenLibrary: () -> Unit = {},
    onOpenPdfMaker: (mode: Int) -> Unit = {},
    onResumeAi: (book: String, chapter: String) -> Unit = { _, _ -> }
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
                Toast.makeText(context, e.userMessage, Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                onlineMsg = "دریافت انجام نشد. دوباره امتحان کنید."
                Toast.makeText(context, "دریافت انجام نشد. دوباره امتحان کنید.", Toast.LENGTH_LONG).show()
            }
            onlineBusy = false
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

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u: Uri? ->
        inspectPicked(u)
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
            Spacer(Modifier.height(12.dp))
        } else if (busy) {
            Text("در حال بررسی فایل...", color = Color.Gray)
            Spacer(Modifier.height(12.dp))
        }

        PendingAiBanner(onGo = onResumeAi)
        Spacer(Modifier.height(8.dp))

        // دو انتخابِ بزرگ: ساخت آزمون یا دریافت آزمون؛ فقط محتوای یکی دیده می‌شود
        var tab by rememberSaveable {
            mutableStateOf(if (initialText.isNotBlank() && presetBook.isBlank()) 1 else 0)
        }
        LaunchedEffect(inspection) { if (inspection != null) tab = 1 }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            MakerTab("✍️", "ساخت آزمون", tab == 0, Modifier.weight(1f)) { tab = 0 }
            MakerTab("📥", "دریافت آزمون", tab == 1, Modifier.weight(1f)) { tab = 1 }
        }
        Spacer(Modifier.height(6.dp))

        if (tab == 0) {
            val libPrefs = remember { context.getSharedPreferences("library", Context.MODE_PRIVATE) }
            CreateExamCard(
                books = books,
                onBooksChange = onBooksChange,
                presetBook = presetBook,
                presetChapter = presetChapter,
                onCreate = onCreate,
                onReviewWithAi = {
                    // کتابخانه با حالت «مرور درس» باز می‌شود (پنجرهٔ ارسال روی «فقط خلاصه» می‌ماند)
                    libPrefs.edit().putBoolean("p_summary", true).apply()
                    onOpenLibrary()
                }
            )

            Spacer(Modifier.height(8.dp))
            GroupFold("🤖", "ارسال به هوش مصنوعی", "فایل را بفرستید؛ سوال و پاسخ آماده می‌شود") {
                ChoiceCard(
                    "📖", "متن کتاب (از بخش کتاب‌ها)",
                    "صفحه‌های کتاب را بفرستید؛ هوش مصنوعی از روی آن‌ها آزمون می‌سازد (تستی، تشریحی، با پاسخ و تحلیل)",
                    onClick = {
                        libPrefs.edit().putBoolean("p_summary", false).apply()
                        onOpenLibrary()
                    }
                )
                ChoiceCard(
                    "📝", "PDF سوال و پاسخ",
                    "فایلی که سوال‌ها و پاسخ‌هایش داخل متن یا آخر فایل چاپ شده است",
                    onClick = { onOpenPdfMaker(0) }
                )
                ChoiceCard(
                    "✍️", "سوال تایپی + پاسخ دست‌نویس",
                    "سوال‌ها تایپ شده‌اند و پاسخ‌ها با خودکار روی برگه نوشته یا علامت زده شده است",
                    onClick = { onOpenPdfMaker(1) }
                )
            }
            Spacer(Modifier.height(16.dp))
        } else {
        val waysColor = com.example.quizapp.ui.theme.boxBlue()

        // فایل JSON آزمون‌یار (همهٔ کارت‌ها پیش‌فرض بسته‌اند و با دکمهٔ خانه دوباره بسته می‌شوند)
        FoldCard(
            icon = "📁",
            title = "فایل آزمون (JSON)",
            container = waysColor
        ) {
            Button(
                onClick = { filePicker.launch(arrayOf("*/*")) },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
            ) { Text("انتخاب فایل از حافظه", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        }

        if (OnlineApi.configured) {
            Spacer(Modifier.height(10.dp))
            FoldCard(
                icon = "🔢",
                title = "کد آزمون",
                container = waysColor
            ) {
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
                ) { Text(if (onlineBusy) "در حال دریافت..." else "دریافت آزمون", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            }
        }

        Spacer(Modifier.height(10.dp))
        SearchCard(enabled = !busy, onClick = onOpenSearch, container = waysColor)
        Spacer(Modifier.height(16.dp))
        }
    }
}

/** یکی از دو انتخابِ بزرگِ بالای صفحهٔ آزمون‌ساز */
@Composable
private fun MakerTab(icon: String, title: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    val bg = if (selected) GreenPrimary else MaterialTheme.colorScheme.surface
    val fg = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
    Card(
        modifier = modifier.clip(shape).clickable(onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = bg),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) GreenPrimary else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(icon, fontSize = 26.sp)
            Text(title, color = fg, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

/** عنوان یک دسته در صفحهٔ آزمون‌ساز: شکلک، نام و یک خط توضیح */
@Composable
private fun GroupHeader(icon: String, title: String, hint: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 22.sp)
            Spacer(Modifier.width(8.dp))
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Text(hint, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
    }
}

/** یک دستهٔ تاشو: شکلک، نام، یک خط توضیح و گزینه‌ها زیر هم */
@Composable
private fun GroupFold(icon: String, title: String, hint: String, content: @Composable () -> Unit) {
    FoldCard(icon = icon, title = title) {
        Text(hint, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
    Spacer(Modifier.height(10.dp))
}

/** گزینهٔ یکدستِ آزمون‌ساز: شکلک، عنوان و یک توضیح کوتاه (غیرفعال = کم‌رنگ و با پیام) */
@Composable
private fun ChoiceCard(
    icon: String, title: String, desc: String,
    enabled: Boolean = true, disabledHint: String = "", onClick: () -> Unit
) {
    val shape = MaterialTheme.shapes.medium
    val ctx = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth().clip(shape).clickable {
            if (enabled) onClick() else if (disabledHint.isNotEmpty()) Toast.makeText(ctx, disabledHint, Toast.LENGTH_SHORT).show()
        },
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp).then(if (enabled) Modifier else Modifier.alpha(0.5f)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(icon, fontSize = 26.sp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                if (desc.isNotEmpty()) Text(
                    desc, fontSize = 12.sp, lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Text("‹", fontSize = 26.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * ساخت آزمون و مرور درس با دست: دو دستهٔ جدا (مقصد هنگام انتخاب پرسیده می‌شود):
 * «مرور درس» (نوشتن یا ساخت با هوش مصنوعی) و «آزمون» (سوال، پاسخ و پاسخ تحلیلی؛ تستی یا تشریحی)
 */
@Composable
private fun CreateExamCard(
    books: List<Book>,
    onBooksChange: (List<Book>) -> Unit,
    presetBook: String,
    presetChapter: String,
    onCreate: (kind: Int, book: String, chapter: String) -> Unit,
    onReviewWithAi: () -> Unit
) {
    val context = LocalContext.current
    var selBook by rememberSaveable { mutableStateOf(presetBook) }
    var selChapter by rememberSaveable { mutableStateOf(presetChapter) }

    // کتاب یا فصلِ انتخاب‌شده اگر پاک شده باشد، انتخاب خالی حساب می‌شود
    val book = books.firstOrNull { it.name == selBook }
    val chapters = book?.allChapters.orEmpty()
    val curBook = book?.name.orEmpty()
    val curChapter = selChapter.takeIf { it in chapters }.orEmpty()
    var reviewOpen by rememberSaveable { mutableStateOf(false) }
    var reviewCount by remember(curBook, curChapter) {
        mutableStateOf(if (curChapter.isEmpty()) 0 else NotesStore.reviews(context, curBook, curChapter).size)
    }

    // مقصد (پوشه و زیرپوشه) فقط هنگام انتخاب یک گزینه پرسیده می‌شود؛ -1 = نوشتن مرور درس، ۰ تا ۲ = نوع آزمون
    var askFor by rememberSaveable { mutableStateOf<Int?>(null) }
    val action = askFor
    if (action != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { askFor = null },
            title = { Text("در کدام پوشه ذخیره شود؟") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    NamePicker(
                        label = "پوشه",
                        selected = curBook,
                        options = books.map { it.name },
                        newLabel = "نام پوشهٔ تازه (مثلاً عربی هفتم)",
                        onSelect = { selBook = it; selChapter = ""; reviewOpen = false },
                        onAdd = { name ->
                            if (books.any { it.name == name }) {
                                Toast.makeText(context, "این پوشه قبلاً ساخته شده", Toast.LENGTH_SHORT).show()
                            } else {
                                onBooksChange(ExamStore.addBook(books, name))
                                selBook = name
                                selChapter = ""
                                reviewOpen = false
                            }
                        }
                    )
                    if (curBook.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        NamePicker(
                            label = if (action == -1) "فصل" else "فصل (اختیاری)",
                            selected = curChapter,
                            options = chapters,
                            newLabel = "نام فصل تازه (مثلاً فصل ۱)",
                            onSelect = { selChapter = it; reviewOpen = false },
                            onAdd = { name ->
                                if (name in chapters) {
                                    Toast.makeText(context, "این فصل قبلاً ساخته شده", Toast.LENGTH_SHORT).show()
                                } else {
                                    onBooksChange(ExamStore.addChapter(books, curBook, name))
                                    selChapter = name
                                    reviewOpen = false
                                }
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = curBook.isNotEmpty() && (action != -1 || curChapter.isNotEmpty()),
                    onClick = {
                        askFor = null
                        if (action == -1) reviewOpen = true else onCreate(action, curBook, curChapter)
                    }
                ) { Text("ادامه") }
            },
            dismissButton = { TextButton(onClick = { askFor = null }) { Text("انصراف") } }
        )
    }

    // ۲) مرور درس
    GroupFold("📝", "مرور درس", "خلاصهٔ نکته‌های مهم درس برای مرور شب امتحان") {
        ChoiceCard(
            "✍️", "نوشتن یا چسباندن مرور درس",
            "خلاصه را خودتان بنویسید یا جواب هوش مصنوعی را بچسبانید",
            onClick = { if (reviewOpen) reviewOpen = false else askFor = -1 }
        )
        if (reviewOpen && curChapter.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    ReviewEditor(
                        initialTitle = "",
                        initialText = "",
                        defaultTitle = "مرور درس " + (reviewCount + 1).toString()
                            .map { if (it in '0'..'9') ('۰' + (it - '0')) else it }.joinToString(""),
                        saveLabel = "ذخیرهٔ مرور درس",
                        onSave = { t, x ->
                            NotesStore.addReview(context, curBook, curChapter, t, x)
                            reviewCount = NotesStore.reviews(context, curBook, curChapter).size
                            reviewOpen = false
                            Toast.makeText(context, "ذخیره شد", Toast.LENGTH_LONG).show()
                        },
                        onCancel = { reviewOpen = false }
                    )
                }
            }
        }
        ChoiceCard(
            "🤖", "مرور درس با هوش مصنوعی",
            "بخشی از PDF کتاب را بدهید تا خلاصه کند؛ می‌گویید چه چیزهایی در مرور درس نیاید (مثل مثال‌ها یا «بیشتر بدانیم»)",
            onClick = onReviewWithAi
        )
    }

    // ۳) آزمون با دست
    GroupFold("☑️", "ساخت آزمون", "سوال، پاسخ و پاسخ تحلیلی؛ هم تستی هم تشریحی") {
        ChoiceCard(
            "📝", "سوال، پاسخ و پاسخ تحلیلی",
            "سوال‌ها، پاسخ‌ها و تحلیل‌ها را در سه کادر بنویسید یا بچسبانید؛ پاسخ‌ها هم تستی باشد هم تشریحی",
            onClick = { askFor = 0 }
        )
        ChoiceCard(
            "☑️", "آزمون تستی گزینه‌به‌گزینه",
            "هر سوال را با چهار گزینه وارد کنید و گزینهٔ درست را مشخص کنید",
            onClick = { askFor = 1 }
        )
        ChoiceCard(
            "📎", "آزمون از PDF یا عکس",
            "فایل سوال‌ها را بگذارید و پاسخ‌ها (و پاسخ تحلیلی) را جداگانه وارد کنید",
            onClick = { askFor = 2 }
        )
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
    var open by rememberSaveable(label) { mutableStateOf(selected.isEmpty() && !label.startsWith("فصل")) }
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

/** جست‌وجو در اینترنت: کارت تاشوی یکدست (پیش‌فرض بسته) */
@Composable
private fun SearchCard(enabled: Boolean, onClick: () -> Unit, container: Color) {
    FoldCard(
        icon = "🔎",
        title = "جست‌وجو در اینترنت",
        container = container
    ) {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        ) { Text("جست‌وجوی آزمون", fontSize = 16.sp) }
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
