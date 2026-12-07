package com.example.quizapp.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.PdfInbox
import com.example.quizapp.PdfMeta
import com.example.quizapp.WebResult
import com.example.quizapp.WebSearch
import com.example.quizapp.PdfFiles
import com.example.quizapp.PdfPages
import com.example.quizapp.ui.theme.GreenPrimary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * وضعیت صفحهٔ جستجو. این شیء بالاتر از صفحه (در AppRoot) نگه داشته می‌شود تا با رفتن به صفحهٔ دیگر
 * و برگشتن (مثلاً با دکمهٔ برگشت گوشی)، عبارت جستجو، نتیجه‌ها و جای اسکرول پاک نشوند.
 */
class PdfSearchState {
    var query by mutableStateOf("")
    var results by mutableStateOf<List<WebResult>?>(null)
    val metas = mutableStateMapOf<String, PdfMeta>()
    val scroll = ScrollState(0)
    /** صفحهٔ آخری که از موتورهای جستجو گرفته شده (برای «نتایج بیشتر») */
    var page by mutableStateOf(0)
    /** عبارتی که نتیجه‌های فعلی برای آن است (برای پررنگ کردن کلمه‌ها) */
    var searchedQuery by mutableStateOf("")
    var sort by mutableStateOf(0)
    var onlyAnswer by mutableStateOf(false)
}

/**
 * جستجوی آزمون در اینترنت: فهرست فایل‌های PDF (با چکیده، تاریخ، تعداد برگ و حجم) با دو دکمه:
 * «پیش‌نمایش» (فقط ۵ صفحهٔ اول، بدون دانلود کل فایل) و «دانلود» (دانلود کامل و رفتن به مرحلهٔ مشخص کردن صفحه‌ها).
 */
@Composable
fun PdfSearchScreen(
    state: PdfSearchState,
    onPdfReady: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pdf = remember { PdfInbox.file(context) }

    var busyText by remember { mutableStateOf<String?>(null) }
    // پیشرفت دانلود: ‎-۱ یعنی اندازه نامعلوم
    var progress by remember { mutableStateOf(-1f) }
    var progressNote by remember { mutableStateOf("") }
    val job = remember { arrayOfNulls<Job>(1) }
    var previewing by remember { mutableStateOf<WebResult?>(null) }
    var loadingMore by remember { mutableStateOf(false) }

    LoadMetas(state.results, state.metas)

    fun friendly(msg: String?): String = when {
        msg == null -> "فایل گرفته نشد"
        msg.startsWith("HTTP") -> "این فایل اجازهٔ دانلود نداد؛ فایل دیگری را امتحان کنید"
        else -> msg
    }

    fun cancelBusy() {
        job[0]?.cancel()
        job[0] = null
        busyText = null
        pdf.delete()
    }

    // فایل را کامل می‌گیرد و به مرحلهٔ بعد (انتخاب صفحه‌های سوال و پاسخ) می‌رود
    fun fetch(r: WebResult) {
        if (busyText != null) return
        previewing = null
        job[0] = scope.launch {
            busyText = "در حال دانلود کامل فایل..."
            progress = -1f
            progressNote = ""
            val error = withContext(Dispatchers.IO) {
                val me = coroutineContext[Job]
                try {
                    val cached = PdfFiles.cacheFile(context, r.url)
                    if (cached.exists() && cached.length() > 0L) {
                        // همین فایل کامل پیش‌تر گرفته شده؛ دوباره دانلود نمی‌شود
                        pdf.parentFile?.mkdirs()
                        cached.copyTo(pdf, overwrite = true)
                    } else {
                        PdfFiles.downloadPdf(
                            r.url, pdf,
                            onProgress = { done, total ->
                                if (total > 0L) {
                                    val f = done.toFloat() / total.toFloat()
                                    if (f - progress >= 0.01f) {
                                        progress = f
                                        progressNote = fmtFaNum((f * 100).toLong()) + "٪"
                                    }
                                } else {
                                    progressNote = fmtSize(done)
                                }
                            },
                            check = { me?.ensureActive() }
                        )
                    }
                    PdfPages.pageCount(pdf)
                    null
                } catch (e: CancellationException) {
                    pdf.delete()
                    throw e
                } catch (e: Exception) {
                    pdf.delete()
                    friendly(e.message)
                }
            }
            busyText = null
            job[0] = null
            if (error != null) {
                Toast.makeText(context, error, Toast.LENGTH_LONG).show()
            } else {
                PdfInbox.suggestedName = PdfInbox.nameFrom(r.url.substringBefore('?'))
                onPdfReady()
            }
        }
    }

    fun doSearch() {
        if (state.query.isBlank() || busyText != null) return
        val q = state.query
        job[0] = scope.launch {
            busyText = "در حال جستجو..."
            progress = -1f
            progressNote = ""
            state.results = null
            state.metas.clear()
            withContext(Dispatchers.IO) { PdfFiles.clearCache(context) }
            val found = withContext(Dispatchers.IO) {
                try { WebSearch.searchPdfs(q, 0) } catch (e: Exception) { null }
            }
            busyText = null
            job[0] = null
            if (found == null) {
                Toast.makeText(context, "جستجو انجام نشد؛ اینترنت را بررسی کنید", Toast.LENGTH_LONG).show()
            } else {
                state.page = 0
                state.searchedQuery = q
                state.results = found
                state.scroll.scrollTo(0)
            }
        }
    }

    fun loadMore() {
        val q = state.searchedQuery
        val old = state.results ?: return
        if (loadingMore || busyText != null || q.isBlank()) return
        scope.launch {
            loadingMore = true
            val next = state.page + 1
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
                    state.page = next
                    state.results = merged
                }
            }
        }
    }

    // دکمهٔ برگشت گوشی: در حال کار ← لغو
    BackHandler(enabled = busyText != null) { cancelBusy() }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(state.scroll)
                .padding(Ds.spaceLg)
        ) {
            IconAction("→", "بازگشت", onBack, tone = IconTone.PLAIN, size = 40.dp, iconSize = 20)
            Text("جستجوی آزمون در اینترنت", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(10.dp))
            SmartSearchBox(
                query = state.query,
                onQueryChange = { state.query = it },
                label = "چه آزمونی؟ (مثلاً ریاضی هشتم فصل ۲ با پاسخ)",
                historyKey = "exam",
                busy = busyText != null,
                onSearch = { doSearch() }
            )
            Spacer(Modifier.height(14.dp))

            val all = state.results
            if (all != null) {
                // فایل‌هایی که بررسی شدند و وجود ندارند (یا PDF نیستند) از فهرست حذف می‌شوند
                val shown = arrangeResults(all, state.metas, state.sort, state.onlyAnswer)
                val stillChecking = all.any { r -> state.metas[r.url]?.loaded != true }
                if (all.isNotEmpty()) {
                    ResultFilterBar(
                        sort = state.sort, onSort = { state.sort = it },
                        onlyAnswer = state.onlyAnswer, onOnlyAnswer = { state.onlyAnswer = it }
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
                        "فایل PDF قابل دانلود پیدا نشد. عبارت ساده‌تری بنویسید (مثلاً «ریاضی هشتم نمونه سوال») یا فیلتر «فقط با پاسخ» را بردارید.",
                        color = Color.Gray,
                        fontSize = Ds.fsBody
                    )
                }
                shown.forEach { r ->
                    SearchResultCard(
                        r = r,
                        meta = state.metas[r.url],
                        query = state.searchedQuery,
                        enabled = busyText == null,
                        onPreview = { previewing = r },
                        actionLabel = "⬇️ دانلود",
                        onAction = { fetch(r) }
                    )
                }
                if (all.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { loadMore() },
                        enabled = !loadingMore && busyText == null,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text(if (loadingMore) "در حال گرفتن نتیجه‌های بیشتر..." else "نتایج بیشتر") }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }

        // پیش‌نمایش ۵ صفحهٔ اول (روی همین صفحه باز می‌شود تا جای فهرست و اسکرول به هم نخورد)
        val pv = previewing
        if (pv != null) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                PdfPreviewPanel(
                    title = pv.title,
                    url = pv.url,
                    meta = state.metas[pv.url],
                    downloadLabel = "⬇️ دانلود کامل و انتخاب صفحه‌ها",
                    onDownload = { fetch(pv) },
                    onClose = { previewing = null }
                )
            }
        }

        // پنجرهٔ «صبر کنید»: وسط صفحه دیده می‌شود و تا تمام شدن کار، لمس صفحه را می‌گیرد
        val busy = busyText
        if (busy != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000))
                    .pointerInput(Unit) { detectTapGestures { } },
                contentAlignment = Alignment.Center
            ) {
                Card(modifier = Modifier.padding(32.dp)) {
                    Column(
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = Ds.spaceXl),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (progress in 0f..1f) CircularProgressIndicator(progress = progress) else CircularProgressIndicator()
                        Spacer(Modifier.height(14.dp))
                        Text(busy, fontSize = Ds.fsTitle)
                        if (progressNote.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(progressNote, color = Color.Gray, fontSize = Ds.fsSmall)
                        }
                        Spacer(Modifier.height(4.dp))
                        TextButton(onClick = { cancelBusy() }) { AliveIcon("✕", size = 18) }
                    }
                }
            }
        }
    }
}
