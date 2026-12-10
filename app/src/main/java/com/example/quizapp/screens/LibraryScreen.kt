package com.example.quizapp.screens

import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenLight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.LibSaved
import com.example.quizapp.linkStillWorks
import com.example.quizapp.shareableLink
import com.example.quizapp.LibraryStore
import com.example.quizapp.LibraryYears
import com.example.quizapp.PdfMeta
import com.example.quizapp.WebResult
import com.example.quizapp.WebSearch
import com.example.quizapp.PdfFiles
import com.example.quizapp.ui.theme.GreenPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** وضعیت جستجوی کتاب؛ بالاتر از صفحه نگه داشته می‌شود تا با باز کردن یک کتاب و برگشتن پاک نشود */
class LibrarySearchState {
    var open by mutableStateOf(false)
    var query by mutableStateOf("")
    var results by mutableStateOf<List<WebResult>?>(null)
    /** نشانی کتاب‌هایی که در همین جلسه دانلود و ذخیره شده‌اند */
    val done = mutableStateMapOf<String, Boolean>()
    /** تاریخ، تعداد برگ و حجم هر نتیجه (پشت صحنه پر می‌شود) */
    val metas = mutableStateMapOf<String, PdfMeta>()
    var page by mutableStateOf(0)
    var searchedQuery by mutableStateOf("")
    var sort by mutableStateOf(0)
}

/**
 * کتابخانه: کتاب‌های PDF خودتان. یا از حافظهٔ گوشی اضافه می‌کنید، یا در اینترنت جست‌وجو و دانلود می‌کنید.
 * کتاب تا وقتی خودتان حذف نکنید روی گوشی می‌ماند (بدون اینترنت هم باز می‌شود).
 */
@Composable
fun LibraryScreen(
    year: String?,
    onYearChange: (String?) -> Unit,
    onOpen: (id: String, title: String) -> Unit,
    search: LibrarySearchState = remember { LibrarySearchState() }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var saved by remember { mutableStateOf(LibraryStore.saved(context)) }
    val progress = remember { mutableStateMapOf<String, Float>() }
    var toDelete by remember { mutableStateOf<LibSaved?>(null) }
    var addOpen by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var previewing by remember { mutableStateOf<WebResult?>(null) }
    var loadingMore by remember { mutableStateOf(false) }
    var pendingDownload by remember { mutableStateOf<WebResult?>(null) }
    var toEdit by remember { mutableStateOf<LibSaved?>(null) }

    LoadMetas(search.results, search.metas)

    val yearOf = { t: LibSaved -> if (t.year.isNotEmpty()) t.year else LibraryYears.of("", t.title, "") }
    // فقط پایه‌هایی که کتاب دارند دیده می‌شوند، به ترتیب پایه (سوم، پنجم، هفتم، ...)
    val years = LibraryYears.sorted(saved.map(yearOf))
    val chosen = year?.takeIf { it in years }

    fun doSearch() {
        val q = search.query.trim()
        if (q.isEmpty() || searching) return
        scope.launch {
            searching = true
            search.results = null
            search.metas.clear()
            withContext(Dispatchers.IO) { PdfFiles.clearCache(context) }
            val found = withContext(Dispatchers.IO) {
                try { WebSearch.searchPdfs(q, 0) } catch (e: Exception) { null }
            }
            searching = false
            if (found == null) {
                Toast.makeText(context, "جستجو انجام نشد؛ اینترنت را بررسی کنید. اگر فیلترشکن روشن است خاموش یا عوض کنید", Toast.LENGTH_LONG).show()
            } else {
                search.page = 0
                search.searchedQuery = q
                search.results = found
            }
        }
    }

    fun loadMore() {
        val q = search.searchedQuery
        val old = search.results ?: return
        if (loadingMore || searching || q.isBlank()) return
        scope.launch {
            loadingMore = true
            val next = search.page + 1
            val more = withContext(Dispatchers.IO) {
                try { WebSearch.searchPdfs(q, next) } catch (e: Exception) { null }
            }
            loadingMore = false
            if (more == null) {
                Toast.makeText(context, "نتیجهٔ بیشتری گرفته نشد؛ اینترنت را بررسی کنید", Toast.LENGTH_LONG).show()
            } else {
                val merged = mergeResults(old, more)
                if (merged.size == old.size) {
                    Toast.makeText(context, "نتیجهٔ تازه‌ای پیدا نشد", Toast.LENGTH_SHORT).show()
                } else {
                    search.page = next
                    search.results = merged
                }
            }
        }
    }

    fun download(r: WebResult) {
        if (progress.containsKey(r.url)) return
        pendingDownload = r
    }

    fun startDownload(r: WebResult, title: String, y: String) {
        if (progress.containsKey(r.url)) return
        progress[r.url] = 0f
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    LibraryStore.addDownloaded(
                        context, r.url, title, y,
                        onProgress = { done, total ->
                            progress[r.url] = if (total > 0) {
                                (done.toFloat() / total).coerceIn(0f, 0.99f)
                            } else {
                                // وقتی سرور حجم کل را اعلام نمی‌کند، نوار همچنان حرکت کند و روی ۰٪ نماند.
                                ((progress[r.url] ?: 0f) + 0.01f).coerceAtMost(0.95f)
                            }
                        },
                        check = { ensureActive() }
                    )
                }
                saved = LibraryStore.saved(context)
                search.done[r.url] = true
                Toast.makeText(context, "«$title» در کتابخانه ذخیره شد", Toast.LENGTH_SHORT).show()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                val m = e.message
                val msg = if (m != null && m.startsWith("HTTP")) "این فایل اجازهٔ دانلود نداد؛ فایل دیگری را امتحان کنید" else (m ?: "خطای شبکه")
                Toast.makeText(context, "دانلود انجام نشد: $msg", Toast.LENGTH_LONG).show()
            } finally {
                progress.remove(r.url)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(Ds.spaceLg)
    ) {
        if (chosen == null) {
            ManageHeader(title = "مدیریت")
        } else {
            ManageHeader(
                title = yearLabel(chosen),
                crumb = "کتاب‌ها",
                onBack = { onYearChange(null) }
            )
        }
        Spacer(Modifier.height(10.dp))
        if (!search.open) {
            SearchBarButton("جست‌وجوی کتاب در اینترنت", container = libraryBoxColor()) { search.open = true }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🔎 جست‌وجوی کتاب", fontWeight = FontWeight.Bold, fontSize = Ds.fsBody, modifier = Modifier.weight(1f))
                TextButton(onClick = { search.open = false }) { AliveIcon("✕", size = 18) }
            }
        }

        // «افزودن کتاب از حافظه» درست زیر جستجوی اینترنتی
        Spacer(Modifier.height(Ds.spaceSm))
        AddBookBox(onClick = { addOpen = true })

        if (search.open) {
            Spacer(Modifier.height(10.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(Ds.spaceMd)) {
                    SmartSearchBox(
                        query = search.query,
                        onQueryChange = { search.query = it },
                        label = "نام کتاب",
                        historyKey = "book",
                        busy = searching,
                        onSearch = { doSearch() }
                    )
                    if (searching) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            if (searching && (search.results?.isEmpty() ?: true)) {
                Spacer(Modifier.height(10.dp))
                SkeletonList(3)
            }
            val all = search.results
            if (all != null) {
                val shown = arrangeResults(all, search.metas, search.sort, false)
                val stillChecking = all.any { r -> search.metas[r.url]?.loaded != true }
                Spacer(Modifier.height(10.dp))
                if (all.isNotEmpty()) {
                    ResultFilterBar(
                        sort = search.sort, onSort = { search.sort = it },
                        onlyAnswer = false, onOnlyAnswer = { },
                        showAnswerFilter = false
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${fmtFaNum(shown.size.toLong())} فایل" + (if (stillChecking) " (در حال بررسی بقیه...)" else ""),
                        color = Color.Gray, fontSize = Ds.fsCaption
                    )
                    Spacer(Modifier.height(6.dp))
                }
                if (shown.isEmpty() && !stillChecking) {
                    Text(
                        "فایل PDF قابل دانلود پیدا نشد. عبارت ساده‌تری بنویسید.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = Ds.fsBody
                    )
                }
                shown.forEach { r ->
                    SearchResultCard(
                        r = r,
                        meta = search.metas[r.url],
                        query = search.searchedQuery,
                        enabled = progress[r.url] == null,
                        onPreview = { previewing = r },
                        actionLabel = "⬇️ دانلود و ذخیره",
                        onAction = { download(r) },
                        progress = progress[r.url],
                        doneText = if (search.done[r.url] == true) "✅ در کتابخانه ذخیره شد" else null
                    )
                }
                if (all.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { loadMore() },
                        enabled = !loadingMore && !searching,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text(if (loadingMore) "در حال گرفتن نتیجه‌های بیشتر..." else "نتایج بیشتر") }
                }
            }
        }
        Spacer(Modifier.height(4.dp))

        if (chosen == null && years.isEmpty()) {
            EmptyHint("📚", "کتابی نیست")
        } else if (chosen == null) {
            SectionLabel("پایه‌های تحصیلی", years.size)
            years.forEach { y ->
                YearCard(year = y, count = saved.count { yearOf(it) == y }, onClick = { onYearChange(y) })
            }
        } else {
            val books = saved.filter { yearOf(it) == chosen }
            SectionLabel("کتاب‌ها", books.size)
            if (books.isEmpty()) {
                EmptyHint("📖", "کتابی نیست")
            }
            PagedForEach(books, "books") { _, b ->
                BookCard(
                    title = b.title,
                    onShareFile = { shareBookFile(context, b) },
                    onOpen = { onOpen(b.id, b.title) },
                    onEdit = { toEdit = b },
                    onDelete = { toDelete = b }
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    val pv = previewing
    if (pv != null) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            PdfPreviewPanel(
                title = pv.title,
                url = pv.url,
                meta = search.metas[pv.url],
                downloadLabel = "⬇️ دانلود کامل و ذخیره در کتابخانه",
                onDownload = {
                    previewing = null
                    download(pv)
                },
                onClose = { previewing = null }
            )
        }
    }
    }

    if (addOpen) {
        AddOwnBookDialog(
            defaultYear = year,
            onDismiss = { addOpen = false },
            onAdded = { added ->
                saved = LibraryStore.saved(context)
                addOpen = false
                onYearChange(added.year.ifEmpty { LibraryYears.OTHER })
            }
        )
    }

    pendingDownload?.let { r ->
        val defTitle = r.title.removeSuffix(".pdf").removeSuffix(".PDF").trim().ifEmpty { "کتاب" }.take(80)
        BookNameYearDialog(
            heading = "ذخیرهٔ کتاب در کتابخانه",
            confirmText = "دانلود و ذخیره",
            initialTitle = defTitle,
            // پایه: همان پایهٔ بازشده؛ وگرنه از روی عبارت جستجو یا نام کتاب حدس زده می‌شود
            initialYear = chosen ?: LibraryYears.of("", search.query, defTitle),
            onDismiss = { pendingDownload = null },
            onConfirm = { t, y ->
                pendingDownload = null
                startDownload(r, t, y)
            }
        )
    }

    toEdit?.let { b ->
        BookNameYearDialog(
            heading = "ویرایش کتاب",
            confirmText = "ذخیره",
            initialTitle = b.title,
            initialYear = yearOf(b),
            onDismiss = { toEdit = null },
            onConfirm = { t, y ->
                LibraryStore.rename(context, b.id, t, y)
                saved = LibraryStore.saved(context)
                toEdit = null
                Toast.makeText(context, "ویرایش شد", Toast.LENGTH_SHORT).show()
            }
        )
    }

    toDelete?.let { s ->
        val undo = LocalUndo.current
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "کتاب «${s.title}» از گوشی پاک می‌شود. چند ثانیه فرصت دارید برش گردانید.",
            onConfirm = {
                val item = LibraryStore.softDelete(context, s.id)
                saved = LibraryStore.saved(context)
                if (item != null) {
                    undo.offer("کتاب «${s.title}» حذف شد") {
                        LibraryStore.restoreDeleted(context, item)
                        saved = LibraryStore.saved(context)
                    }
                }
                toDelete = null
            },
            onDismiss = { toDelete = null }
        )
    }
}

/** یک دورهٔ تحصیلی تاشو (پیش‌فرض بسته): با زدن سرِ کادر، پایه‌های همان دوره باز می‌شود */
@Composable
private fun LevelSection(title: String, count: Int, content: @Composable () -> Unit) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    val shape = MaterialTheme.shapes.medium
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = Ds.spaceXs),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = Ds.spaceMd, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clip(shape).clickable { open = !open }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("$count کتاب", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = Ds.fsSmall)
                Spacer(Modifier.width(8.dp))
                Text(if (open) "⌃" else "⌄", fontSize = Ds.fsXl)
            }
            if (open) {
                content()
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

/** خواندن کتاب: ورق زدن، رفتن به صفحه، و ارسال از صفحه تا صفحه. آخرین صفحه یادآوری می‌شود. */
@Composable
fun LibraryBookScreen(
    id: String, title: String, onBack: () -> Unit,
    onGoExam: (book: String, chapter: String) -> Unit = { _, _ -> },
    teacherSim: Boolean = false,
    onOpenAnalysis: () -> Unit = {}
) {
    val context = LocalContext.current
    val dir = remember { LibraryStore.dir(context) }
    val files = remember(id) { listOf(LibraryStore.fileName(id)) }
    val state = remember(id) { ViewerState().also { it.goTo(LibraryStore.lastPage(context, id)) } }
    var total by remember { mutableStateOf(0) }
    var sendDialog by remember { mutableStateOf(false) }
    var gotoDialog by remember { mutableStateOf(false) }
    var gotoText by remember { mutableStateOf("") }
    // بعد از ارسال به هوش مصنوعی: میان‌بُر «ساخت آزمون» همین‌جا می‌ماند تا لازم نباشد به عقب برگردید
    var pendingTarget by remember { mutableStateOf(com.example.quizapp.PendingAi.target(context)) }

    LaunchedEffect(id) { total = countExamPages(context, files, dir) }
    LaunchedEffect(state.pageNo) { LibraryStore.saveLastPage(context, id, state.pageNo) }

    Column(modifier = Modifier.fillMaxSize()) {
        // سربرگ کتاب: بازگشت، نام کتاب و صفحهٔ فعلی، و دو دکمهٔ کوچک (رفتن به صفحه / ارسال)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            shadowElevation = Ds.headerElevation
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = Ds.spaceSm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(GreenLight)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) { Text("→", color = GreenDark, fontSize = Ds.fsHeading, fontWeight = FontWeight.Bold) }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        fontWeight = FontWeight.Bold,
                        fontSize = Ds.fsBody,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (total > 0) {
                        Text("صفحهٔ ${state.pageNo + 1} از $total", fontSize = Ds.fsCaption, color = Color.Gray)
                    }
                }
                HeaderPill(
                    "🔢 صفحه", enabled = total > 0,
                    container = GreenLight, content = GreenDark
                ) { gotoText = ""; gotoDialog = true }
                HeaderPill(
                    if (teacherSim) "🎯 شبیه‌سازی" else "📤 ارسال", enabled = total > 0,
                    container = GreenPrimary, content = Color.White
                ) { sendDialog = true }
            }
        }
        DocumentViewer(
            fileNames = files,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = state,
            dir = dir
        )
        val pt = pendingTarget
        if (pt != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GreenLight)
                    .padding(horizontal = Ds.spaceMd, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "جواب هوش مصنوعی را گرفتید؟",
                    color = GreenDark, fontSize = Ds.fsSmall, fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        com.example.quizapp.PendingAi.clear(context)
                        pendingTarget = null
                        onGoExam(pt.first, pt.second)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.height(38.dp)
                ) { AliveIcon("📥", size = 20) }
                TextButton(
                    onClick = { com.example.quizapp.PendingAi.clear(context); pendingTarget = null },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) { AliveIcon("✕", size = 16) }
            }
        }
    }

    if (gotoDialog) {
        AlertDialog(
            onDismissRequest = { gotoDialog = false },
            title = { Text("رفتن به صفحه") },
            text = {
                OutlinedTextField(
                    value = gotoText,
                    onValueChange = { gotoText = it.filter { c -> c.isDigit() }.take(5) },
                    label = { Text("شمارهٔ صفحه (۱ تا $total)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val n = gotoText.toIntOrNull()
                    if (n == null || n < 1 || n > total) {
                        Toast.makeText(context, "عددی بین ۱ تا $total بنویسید", Toast.LENGTH_SHORT).show()
                    } else {
                        state.goTo(n - 1)
                        gotoDialog = false
                    }
                }) { Text("برو") }
            },
            dismissButton = { TextButton(onClick = { gotoDialog = false }) { AliveIcon("✕", size = 18) } }
        )
    }
    if (sendDialog) {
        SendPagesDialog(
            files = files,
            currentPage = state.pageNo + 1,
            baseName = title,
            onDismiss = { sendDialog = false; pendingTarget = com.example.quizapp.PendingAi.target(context) },
            dir = dir,
            withPrompts = true,
            teacherSim = teacherSim,
            onOpenAnalysis = { sendDialog = false; onOpenAnalysis() },
            libId = id
        )
    }
}
