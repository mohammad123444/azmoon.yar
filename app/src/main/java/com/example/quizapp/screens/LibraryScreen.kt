package com.example.quizapp.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.example.quizapp.LibBook
import com.example.quizapp.LibSaved
import com.example.quizapp.LibraryConfig
import com.example.quizapp.LibraryStore
import com.example.quizapp.LibraryYears
import com.example.quizapp.ui.theme.GreenPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun sizeText(bytes: Long): String = when {
    bytes <= 0L -> ""
    bytes >= 1024L * 1024 -> "%.1f مگابایت".format(bytes / 1024.0 / 1024.0)
    else -> "${bytes / 1024} کیلوبایت"
}

/**
 * کتابخانه: کتاب‌های PDF که شما در گیتهاب گذاشته‌اید. هر کاربر یک بار دانلود می‌کند
 * و کتاب تا وقتی خودش حذف نکند روی گوشی می‌ماند (بدون اینترنت هم باز می‌شود).
 */
@Composable
fun LibraryScreen(
    year: String?,
    onYearChange: (String?) -> Unit,
    onOpen: (id: String, title: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var saved by remember { mutableStateOf(LibraryStore.saved(context)) }
    var catalog by remember { mutableStateOf(LibraryStore.cachedCatalog(context)) }
    var loading by remember { mutableStateOf(false) }
    var offline by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableStateOf(0) }
    val progress = remember { mutableStateMapOf<String, Float>() }
    var toDelete by remember { mutableStateOf<LibSaved?>(null) }

    LaunchedEffect(reloadKey) {
        if (LibraryConfig.CATALOG_URL.isBlank()) return@LaunchedEffect
        loading = true
        val list = withContext(Dispatchers.IO) {
            try { LibraryStore.fetchCatalog(context) } catch (e: Throwable) { null }
        }
        loading = false
        offline = list == null
        if (list != null) catalog = list
    }

    fun download(book: LibBook) {
        if (progress.containsKey(book.id)) return
        progress[book.id] = 0f
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    LibraryStore.download(
                        context, book,
                        onProgress = { done, total -> if (total > 0) progress[book.id] = (done.toFloat() / total).coerceIn(0f, 1f) },
                        check = { ensureActive() }
                    )
                }
                saved = LibraryStore.saved(context)
                Toast.makeText(context, "«${book.title}» ذخیره شد", Toast.LENGTH_SHORT).show()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                Toast.makeText(context, "دانلود انجام نشد: ${e.message ?: "خطای شبکه"}", Toast.LENGTH_LONG).show()
            } finally {
                progress.remove(book.id)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        HelpTip(
            "کتاب را یک بار دانلود کنید؛ روی گوشی می‌ماند و بدون اینترنت هم باز می‌شود. " +
                "می‌توانید از صفحه تا صفحه ببینید و به برنامه‌های دیگر بفرستید."
        )
        Spacer(Modifier.height(6.dp))

        if (LibraryConfig.CATALOG_URL.isBlank() && saved.isEmpty()) {
            Text(
                "کتابخانه هنوز راه‌اندازی نشده است. آدرس library.json را در فایل Library.kt بنویسید (راهنما: LIBRARY-SETUP.md).",
                color = Color.Gray
            )
        }
        if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        if (offline && !loading) {
            Text("اینترنت در دسترس نیست؛ فقط کتاب‌های ذخیره‌شده و آخرین فهرست نشان داده می‌شود.", color = Color.Gray, fontSize = 13.sp)
            TextButton(onClick = { reloadKey += 1 }) { Text("🔄 تلاش دوباره") }
        }

        val savedById = saved.associateBy { it.id }
        val inCatalog = catalog.map { it.id }.toSet()
        // کتاب‌های ذخیره‌شده‌ای که دیگر در فهرست نیستند هم می‌مانند؛ پایه‌شان از روی نام حدس زده می‌شود
        val orphans = saved.filter { it.id !in inCatalog }
        val yearOfOrphan = { t: LibSaved -> LibraryYears.of("", t.title, "") }
        val years = LibraryYears.sorted(catalog.map { it.year } + orphans.map(yearOfOrphan))
        val chosen = year?.takeIf { it in years || years.isEmpty() }

        if (chosen == null && years.isNotEmpty()) {
            // اول سال تحصیلی پرسیده می‌شود؛ بعد کتاب‌های همان سال می‌آید (دسته‌بندی بر اساس دوره)
            Text("انتخاب پایهٔ تحصیلی", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text("کتاب‌های همان پایه نشان داده می‌شود.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            val levels = listOf(LibraryYears.LEVEL_PRIMARY, LibraryYears.LEVEL_MIDDLE, LibraryYears.LEVEL_HIGH, LibraryYears.OTHER)
            levels.forEach { level ->
                val inLevel = years.filter { LibraryYears.level(it) == level }
                if (inLevel.isNotEmpty()) {
                    SectionLabel(if (level == LibraryYears.OTHER) "سایر" else level, inLevel.sumOf { y ->
                        catalog.count { it.year == y } + orphans.count { yearOfOrphan(it) == y }
                    })
                    inLevel.forEach { y ->
                        val n = catalog.count { it.year == y } + orphans.count { yearOfOrphan(it) == y }
                        YearCard(
                            year = y,
                            count = n,
                            onClick = { onYearChange(y) }
                        )
                    }
                }
            }
        } else {
            if (chosen != null) {
                YearHeader(year = chosen, onChange = { onYearChange(null) })
                Spacer(Modifier.height(8.dp))
            }

            // کتاب‌های فهرست (+ وضعیت دانلود)
            catalog.filter { chosen == null || it.year == chosen }.forEach { b ->
                val s = savedById[b.id]
                val p = progress[b.id]
                BookCard(
                    title = b.title,
                    desc = b.desc,
                    info = sizeText(b.size),
                    saved = s != null,
                    hasUpdate = s != null && b.rev > s.rev,
                    progress = p,
                    onDownload = { download(b) },
                    onOpen = { onOpen(b.id, b.title) },
                    onDelete = { s?.let { toDelete = it } }
                )
            }

            orphans.filter { chosen == null || yearOfOrphan(it) == chosen }.forEach { s ->
                BookCard(
                    title = s.title, desc = "", info = "", saved = true, hasUpdate = false, progress = null,
                    onDownload = {}, onOpen = { onOpen(s.id, s.title) }, onDelete = { toDelete = s }
                )
            }
        }

        if (catalog.isEmpty() && saved.isEmpty() && LibraryConfig.CATALOG_URL.isNotBlank() && !loading && !offline) {
            Text("هنوز کتابی در فهرست نیست.", color = Color.Gray)
        }
    }

    toDelete?.let { s ->
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "کتاب «${s.title}» از گوشی پاک می‌شود. هر وقت بخواهید می‌توانید دوباره دانلودش کنید.",
            onConfirm = {
                LibraryStore.delete(context, s.id)
                saved = LibraryStore.saved(context)
                toDelete = null
            },
            onDismiss = { toDelete = null }
        )
    }
}

/** کارت پایه: نشان شمارهٔ پایه، نام پایه و تعداد کتاب */
@Composable
private fun YearCard(year: String, count: Int, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(shape).clickable(onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            YearBadge(year)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (year == LibraryYears.OTHER) year else "پایهٔ $year",
                    style = MaterialTheme.typography.titleMedium
                )
                Text("$count کتاب", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
            Text("‹", fontSize = 26.sp, color = MaterialTheme.colorScheme.outline)
        }
    }
}

/** نشان گرد با شمارهٔ پایه (برای «سایر» شکلک کتاب) */
@Composable
private fun YearBadge(year: String, size: Int = 44) {
    val n = LibraryYears.number(year)
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (n != null) faDigits(n) else "📚",
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.Bold,
            fontSize = if (n != null) (size * 0.42f).sp else (size * 0.5f).sp
        )
    }
}

private fun faDigits(n: Int): String =
    n.toString().map { if (it in '0'..'9') ('۰' + (it - '0')) else it }.joinToString("")

/** سرتیتر پایهٔ انتخاب‌شده با دکمهٔ تغییر پایه */
@Composable
private fun YearHeader(year: String, onChange: () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            YearBadge(year, size = 40)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (year == LibraryYears.OTHER) "سایر" else "پایهٔ $year",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                if (year != LibraryYears.OTHER) {
                    Text(
                        LibraryYears.level(year),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
            OutlinedButton(onClick = onChange) { Text("تغییر پایه") }
        }
    }
}

@Composable
private fun BookCard(
    title: String, desc: String, info: String,
    saved: Boolean, hasUpdate: Boolean, progress: Float?,
    onDownload: () -> Unit, onOpen: () -> Unit, onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            if (desc.isNotBlank()) Text(desc, color = Color.Gray, fontSize = 13.sp, lineHeight = 19.sp)
            if (info.isNotBlank()) Text(info, color = Color.Gray, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            if (progress != null) {
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Text("در حال دانلود... ${(progress * 100).toInt()}٪", fontSize = 12.sp, color = Color.Gray)
            } else if (saved) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = onOpen,
                        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                    ) { Text("📖 باز کردن") }
                    if (hasUpdate) OutlinedButton(onClick = onDownload) { Text("🔄 نسخهٔ جدید") }
                    TextButton(onClick = onDelete) { Text("🗑 حذف", color = Color(0xFFC62828)) }
                }
            } else {
                Button(
                    onClick = onDownload,
                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                ) { Text("⬇ دانلود") }
            }
        }
    }
}

/** خواندن کتاب: ورق زدن، رفتن به صفحه، و ارسال از صفحه تا صفحه. آخرین صفحه یادآوری می‌شود. */
@Composable
fun LibraryBookScreen(id: String, title: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val dir = remember { LibraryStore.dir(context) }
    val files = remember(id) { listOf(LibraryStore.fileName(id)) }
    val state = remember(id) { ViewerState().also { it.goTo(LibraryStore.lastPage(context, id)) } }
    var total by remember { mutableStateOf(0) }
    var sendDialog by remember { mutableStateOf(false) }
    var gotoDialog by remember { mutableStateOf(false) }
    var gotoText by remember { mutableStateOf("") }

    LaunchedEffect(id) { total = countExamPages(context, files, dir) }
    LaunchedEffect(state.pageNo) { LibraryStore.saveLastPage(context, id, state.pageNo) }

    Column(modifier = Modifier.fillMaxSize()) {
        // سربرگ کتاب: بازگشت، نام کتاب و صفحهٔ فعلی، و دو دکمهٔ کوچک (رفتن به صفحه / ارسال)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            shadowElevation = 3.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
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
                ) { Text("→", color = GreenDark, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (total > 0) {
                        Text("صفحهٔ ${state.pageNo + 1} از $total", fontSize = 11.sp, color = Color.Gray)
                    }
                }
                HeaderPill(
                    "🔢 صفحه", enabled = total > 0,
                    container = GreenLight, content = GreenDark
                ) { gotoText = ""; gotoDialog = true }
                HeaderPill(
                    "📤 ارسال", enabled = total > 0,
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
            dismissButton = { TextButton(onClick = { gotoDialog = false }) { Text("بستن") } }
        )
    }
    if (sendDialog) {
        SendPagesDialog(
            files = files,
            currentPage = state.pageNo + 1,
            baseName = title,
            onDismiss = { sendDialog = false },
            dir = dir,
            withPrompts = true
        )
    }
}

/** دکمهٔ کوچک و گرد در سربرگ کتاب */
@Composable
private fun HeaderPill(
    text: String,
    enabled: Boolean,
    container: Color,
    content: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (enabled) container else Color(0xFFE0E0E0))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (enabled) content else Color(0xFF9E9E9E),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
