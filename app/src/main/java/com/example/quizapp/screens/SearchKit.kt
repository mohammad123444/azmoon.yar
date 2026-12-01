package com.example.quizapp.screens

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.PdfMeta
import com.example.quizapp.PersianDate
import com.example.quizapp.WebResult
import com.example.quizapp.WebSearch
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenPrimary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.Locale

// ----------------------------------------------------------------------
// ابزارهای مشترکِ جستجوی کتاب و جستجوی آزمون در اینترنت
// ----------------------------------------------------------------------

fun fmtFaNum(n: Long): String {
    val sb = StringBuilder()
    for (ch in n.toString()) sb.append(if (ch in '0'..'9') '\u06F0' + (ch - '0') else ch)
    return sb.toString()
}

fun fmtSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    val raw = if (mb >= 1.0) String.format(Locale.US, "%.1f", mb) else String.format(Locale.US, "%d", maxOf(1L, bytes / 1024))
    val fa = StringBuilder()
    for (ch in raw) fa.append(if (ch in '0'..'9') '\u06F0' + (ch - '0') else if (ch == '.') '٫' else ch)
    return fa.toString() + (if (mb >= 1.0) " مگابایت" else " کیلوبایت")
}

/** خط مشخصات زیر هر نتیجه: تاریخ بارگذاری، تعداد برگه، حجم */
fun fmtMetaLine(m: PdfMeta?): String {
    if (m == null || !m.loaded) return "⏳ در حال بررسی تاریخ، تعداد برگه و حجم..."
    val parts = ArrayList<String>()
    when {
        m.lastModified > 0L -> parts.add("📅 بارگذاری: " + PersianDate.format(m.lastModified))
        m.createdMillis > 0L -> parts.add("📅 ساخت فایل: " + PersianDate.format(m.createdMillis))
        else -> parts.add("📅 تاریخ: نامشخص")
    }
    if (m.pages > 0) parts.add("📑 " + fmtFaNum(m.pages.toLong()) + " برگ") else parts.add("📑 برگ: نامشخص")
    val sz = fmtSize(m.sizeBytes)
    parts.add(if (sz.isNotEmpty()) "💾 $sz" else "💾 حجم: نامشخص")
    return parts.joinToString("   ")
}

/** سابقهٔ جستجو (۸ عبارت آخر) به تفکیک نوع جستجو */
object SearchHistory {
    private fun prefs(c: Context) = c.getSharedPreferences("search_history", Context.MODE_PRIVATE)
    fun get(c: Context, key: String): List<String> =
        prefs(c).getString(key, "").orEmpty().split('\n').filter { it.isNotBlank() }
    fun add(c: Context, key: String, q: String) {
        val t = q.trim()
        if (t.isEmpty()) return
        val list = listOf(t) + get(c, key).filter { it != t }
        prefs(c).edit().putString(key, list.take(8).joinToString("\n")).apply()
    }
    fun clear(c: Context, key: String) {
        prefs(c).edit().remove(key).apply()
    }
}

/** فایل‌هایی که وجود ندارند حذف می‌شوند؛ سپس بر اساس انتخاب کاربر فیلتر و مرتب می‌شوند */
fun arrangeResults(list: List<WebResult>, metas: Map<String, PdfMeta>, sort: Int, onlyAnswer: Boolean): List<WebResult> {
    var out = list.filter { r -> metas[r.url]?.let { !it.loaded || it.exists } != false }
    if (onlyAnswer) out = out.filter { WebSearch.hasAnswer(it) }
    fun dateOf(m: PdfMeta?): Long = if (m == null) 0L else if (m.lastModified > 0L) m.lastModified else m.createdMillis
    return when (sort) {
        1 -> out.sortedByDescending { dateOf(metas[it.url]) }
        2 -> out.sortedByDescending { metas[it.url]?.pages ?: 0 }
        else -> out
    }
}

/** نتیجه‌های تازه به انتهای فهرست اضافه می‌شوند (بدون تکرار) */
fun mergeResults(old: List<WebResult>, fresh: List<WebResult>): List<WebResult> {
    val seen = old.map { it.url.substringBefore('#') }.toHashSet()
    return old + fresh.filter { seen.add(it.url.substringBefore('#')) }
}

/** تاریخ، تعداد برگه و حجم فایل‌ها را پشت صحنه (۳ تا هم‌زمان) درمی‌آورد */
@Composable
fun LoadMetas(items: List<WebResult>?, metas: SnapshotStateMap<String, PdfMeta>) {
    val context = LocalContext.current
    LaunchedEffect(items) {
        val list = items ?: return@LaunchedEffect
        val gate = Semaphore(3)
        coroutineScope {
            for (r in list) {
                if (metas[r.url]?.loaded == true) continue
                launch {
                    gate.withPermit {
                        val m = withContext(Dispatchers.IO) {
                            val me = coroutineContext[Job]
                            try {
                                WebSearch.fetchMeta(context, r.url, WebSearch.cacheFile(context, r.url), check = { me?.ensureActive() })
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                PdfMeta(loaded = true)
                            }
                        }
                        metas[r.url] = m
                    }
                }
            }
        }
    }
}

/**
 * کادر جستجوی پیشرفته: پیشنهاد حین نوشتن (مثل گوگل)، سابقهٔ جستجو، پاک‌کردن سریع و راهنمای عملگرها.
 * onSearch وقتی صدا زده می‌شود که query همین‌الان مقدار نهایی را دارد.
 */
@Composable
fun SmartSearchBox(
    query: String,
    onQueryChange: (String) -> Unit,
    label: String,
    historyKey: String,
    busy: Boolean,
    onSearch: () -> Unit
) {
    val context = LocalContext.current
    var showSug by remember { mutableStateOf(false) }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var history by remember { mutableStateOf(SearchHistory.get(context, historyKey)) }

    LaunchedEffect(query, showSug) {
        if (!showSug || query.trim().length < 2) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(350)
        suggestions = withContext(Dispatchers.IO) { WebSearch.suggest(query) }
    }

    fun go() {
        if (query.isBlank() || busy) return
        showSug = false
        suggestions = emptyList()
        SearchHistory.add(context, historyKey, query)
        history = SearchHistory.get(context, historyKey)
        onSearch()
    }

    OutlinedTextField(
        value = query,
        onValueChange = { onQueryChange(it); showSug = true },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { go() }),
        trailingIcon = if (query.isNotEmpty()) {
            {
                Text(
                    "✕",
                    fontSize = 18.sp,
                    modifier = Modifier.clip(RoundedCornerShape(20.dp)).clickable {
                        onQueryChange("")
                        showSug = false
                    }.padding(10.dp)
                )
            }
        } else null,
        modifier = Modifier.fillMaxWidth()
    )

    if (showSug && suggestions.isNotEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column {
                suggestions.forEach { s ->
                    Text(
                        s,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onQueryChange(s)
                                go()
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp)
                    )
                }
            }
        }
    }

    if (query.isBlank() && history.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            history.forEach { h ->
                ChoicePill("🕘 $h", false) {
                    onQueryChange(h)
                    go()
                }
            }
            ChoicePill("پاک کردن سابقه", false) {
                SearchHistory.clear(context, historyKey)
                history = emptyList()
            }
        }
    }

    Spacer(Modifier.height(8.dp))
    Button(
        onClick = { go() },
        enabled = query.isNotBlank() && !busy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
    ) { Text(if (busy) "در حال جستجو..." else "جستجو", fontSize = 16.sp) }

    if (query.isBlank()) {
        Spacer(Modifier.height(6.dp))
        Text(
            "نکته: عبارت دقیق را بین «\"\"» بگذارید، کلمهٔ ناخواسته را با «-» حذف کنید و سایت را با «site:» مشخص کنید. مثال: ریاضی هفتم \"فصل ۲\" -دانشگاه",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            lineHeight = 18.sp
        )
    }
}

/** گزینهٔ کوچک و گرد (مرتب‌سازی، فیلتر، سابقه) */
@Composable
fun ChoicePill(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text,
            fontSize = 13.sp,
            maxLines = 1,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** نوار مرتب‌سازی و فیلتر نتیجه‌ها */
@Composable
fun ResultFilterBar(
    sort: Int, onSort: (Int) -> Unit,
    onlyAnswer: Boolean, onOnlyAnswer: (Boolean) -> Unit,
    showAnswerFilter: Boolean = true
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf("مرتبط‌ترین", "جدیدترین", "بیشترین برگ").forEachIndexed { i, label ->
            ChoicePill(label, sort == i) { onSort(i) }
        }
        if (showAnswerFilter) ChoicePill("فقط با پاسخ", onlyAnswer) { onOnlyAnswer(!onlyAnswer) }
    }
}

private fun highlight(text: String, query: String): AnnotatedString {
    val words = query.replace("\"", " ").split(' ')
        .map { it.trim().trimStart('-') }
        .filter { it.length >= 2 && !it.startsWith("site:", ignoreCase = true) }
        .distinct()
    return buildAnnotatedString {
        append(text)
        for (w in words) {
            var i = text.indexOf(w, ignoreCase = true)
            while (i >= 0) {
                addStyle(SpanStyle(fontWeight = FontWeight.Bold), i, i + w.length)
                i = text.indexOf(w, i + w.length, ignoreCase = true)
            }
        }
    }
}

private fun fileNameOf(url: String): String {
    val last = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
    return try { java.net.URLDecoder.decode(last, "UTF-8") } catch (e: Exception) { last }
}

/**
 * کارت یک نتیجه (مثل گوگل): نشانی، عنوان، چکیده با کلمه‌های پررنگ، مشخصات (تاریخ، برگ، حجم) و دکمه‌ها.
 * progress (نوار پیشرفت دانلود) یا doneText (مثلاً «ذخیره شد») اگر داده شود جای دکمه‌ها می‌نشیند.
 */
@Composable
fun SearchResultCard(
    r: WebResult,
    meta: PdfMeta?,
    query: String,
    enabled: Boolean,
    onPreview: () -> Unit,
    actionLabel: String,
    onAction: () -> Unit,
    progress: Float? = null,
    doneText: String? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                r.host + "  ›  " + fileNameOf(r.url),
                color = GreenDark,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                r.title,
                color = MaterialTheme.colorScheme.primary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (r.snippet.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    highlight(r.snippet, query),
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(fmtMetaLine(meta), color = Color.Gray, fontSize = 12.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(8.dp))
            if (progress != null) {
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Text("در حال دانلود... ${fmtFaNum((progress * 100).toLong())}٪", fontSize = 12.sp, color = Color.Gray)
            } else if (doneText != null) {
                Text(doneText, color = GreenDark, fontSize = 14.sp)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onPreview,
                        enabled = enabled,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("👁 پیش‌نمایش") }
                    Button(
                        onClick = onAction,
                        enabled = enabled,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                    ) { Text(actionLabel) }
                }
            }
        }
    }
}

/**
 * پیش‌نمایش فایل: فقط ۳ صفحهٔ اول از اینترنت گرفته و نشان داده می‌شود (نه کل فایل).
 * برای داشتن همهٔ صفحه‌ها باید «دانلود کامل» را بزنید.
 */
@Composable
fun PdfPreviewPanel(
    title: String,
    url: String,
    meta: PdfMeta?,
    downloadLabel: String,
    onDownload: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val holder = remember { arrayOfNulls<WebSearch.PdfPreview>(1) }
    var ready by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var total by remember { mutableStateOf(0) }
    var shown by remember { mutableStateOf(0) }
    var page by remember { mutableStateOf(1) }
    var bmp by remember { mutableStateOf<Bitmap?>(null) }

    BackHandler { onClose() }

    LaunchedEffect(url) {
        val pv = withContext(Dispatchers.IO) {
            val me = coroutineContext[Job]
            val opened = try {
                WebSearch.openPreview(context, url, WebSearch.cacheFile(context, url), check = { me?.ensureActive() })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                null
            }
            if (me?.isActive == false) { opened?.close(); null } else opened
        }
        if (pv == null || pv.pageCount <= 0) {
            pv?.close()
            failed = true
        } else {
            holder[0] = pv
            total = pv.pageCount
            shown = minOf(WebSearch.PREVIEW_PAGES, pv.pageCount)
            ready = true
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            holder[0]?.close()
            holder[0] = null
        }
    }
    LaunchedEffect(ready, page) {
        val pv = holder[0]
        if (ready && pv != null) {
            bmp = null
            bmp = withContext(Dispatchers.IO) { pv.render(page, 1100) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("👁 پیش‌نمایش", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(4.dp))
        Text(title, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(fmtMetaLine(meta), color = Color.Gray, fontSize = 12.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(10.dp))

        when {
            failed -> {
                Text(
                    "پیش‌نمایش این فایل باز نشد (ممکن است فایل رمزدار باشد یا سرور اجازه ندهد). می‌توانید فایل را کامل دانلود کنید.",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 14.sp,
                    lineHeight = 21.sp
                )
            }
            !ready -> {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(10.dp))
                        Text("در حال گرفتن ۳ صفحهٔ اول...", fontSize = 14.sp)
                    }
                }
            }
            else -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { if (page > 1) page -= 1 }, enabled = page > 1) { Text("▶ قبلی") }
                    Text("صفحهٔ ${fmtFaNum(page.toLong())} از ${fmtFaNum(shown.toLong())}", fontSize = 14.sp)
                    TextButton(onClick = { if (page < shown) page += 1 }, enabled = page < shown) { Text("بعدی ◀") }
                }
                val b = bmp
                if (b != null) {
                    Image(
                        bitmap = b.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                if (total > shown) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "فقط ${fmtFaNum(shown.toLong())} صفحهٔ اول از ${fmtFaNum(total.toLong())} صفحه نمایش داده شد. برای دیدن و استفاده از همهٔ صفحه‌ها، فایل را کامل دانلود کنید.",
                        color = Color.Gray,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onDownload,
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
        ) { Text(downloadLabel, fontSize = 16.sp) }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) { Text("↩️ بستن پیش‌نمایش") }
    }
}
