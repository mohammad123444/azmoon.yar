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

internal fun sizeText(bytes: Long): String = when {
    bytes <= 0L -> ""
    bytes >= 1024L * 1024 -> "%.1f مگابایت".format(bytes / 1024.0 / 1024.0)
    else -> "${bytes / 1024} کیلوبایت"
}

/** پرسیدن «با چه نامی» و «در کدام پایه» ذخیره شود (برای دانلود و ویرایش) */
@Composable
internal fun BookNameYearDialog(
    heading: String,
    confirmText: String,
    initialTitle: String,
    initialYear: String,
    onDismiss: () -> Unit,
    onConfirm: (title: String, year: String) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var pickedYear by remember { mutableStateOf(initialYear) }
    val allYears = remember(initialYear) {
        (LibraryYears.ORDER + LibraryYears.OTHER).let { if (initialYear in it) it else it + initialYear }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(heading) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("به چه نامی ذخیره شود؟") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Text("در کدام پایه ذخیره شود؟", fontWeight = FontWeight.Bold, fontSize = Ds.fsBody)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allYears.forEach { y ->
                        val on = y == pickedYear
                        Box(
                            modifier = Modifier
                                .clip(androidx.compose.material3.MaterialTheme.shapes.small)
                                .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { pickedYear = y }
                                .padding(horizontal = Ds.spaceMd, vertical = Ds.spaceSm)
                        ) {
                            Text(
                                y,
                                fontSize = Ds.fsSmall,
                                color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = { onConfirm(title.trim(), pickedYear) }) { Text(confirmText) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { AliveIcon("✕", size = 18) } }
    )
}

/** افزودن کتاب شخصی: انتخاب PDF، نام کتاب و پایه */
@Composable
internal fun AddOwnBookDialog(defaultYear: String?, onDismiss: () -> Unit, onAdded: (LibSaved) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uri by remember { mutableStateOf<Uri?>(null) }
    var title by remember { mutableStateOf("") }
    var pickedYear by remember { mutableStateOf(defaultYear ?: LibraryYears.OTHER) }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u: Uri? ->
        if (u != null) {
            uri = u
            if (title.isBlank()) {
                val name = try {
                    context.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    }
                } catch (e: Exception) { null }
                title = name.orEmpty().removeSuffix(".pdf").removeSuffix(".PDF").trim()
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("افزودن کتاب از حافظه") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedButton(
                    onClick = { picker.launch(arrayOf("application/pdf")) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text(if (uri == null) "📎 انتخاب فایل PDF" else "📎 فایل انتخاب شد (تغییر)") }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("نام کتاب") },
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Text("پایه", fontWeight = FontWeight.Bold, fontSize = Ds.fsBody)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (LibraryYears.ORDER + LibraryYears.OTHER).forEach { y ->
                        val on = y == pickedYear
                        Box(
                            modifier = Modifier
                                .clip(androidx.compose.material3.MaterialTheme.shapes.small)
                                .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable(enabled = !busy) { pickedYear = y }
                                .padding(horizontal = Ds.spaceMd, vertical = Ds.spaceSm)
                        ) {
                            Text(
                                y,
                                fontSize = Ds.fsSmall,
                                color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (busy) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = uri != null && title.isNotBlank() && !busy,
                onClick = {
                    val u = uri ?: return@TextButton
                    busy = true
                    scope.launch {
                        try {
                            val item = withContext(Dispatchers.IO) { LibraryStore.addOwn(context, u, title.trim(), pickedYear) }
                            Toast.makeText(context, "«${item.title}» اضافه شد", Toast.LENGTH_SHORT).show()
                            onAdded(item)
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Throwable) {
                            busy = false
                            Toast.makeText(context, "اضافه نشد: ${e.message ?: "خطا"}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            ) { AliveIcon("➕", size = 20) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { AliveIcon("✕", size = 18) } }
    )
}

/** کارت پایه: نشان شمارهٔ پایه، نام پایه و تعداد کتاب */
@Composable
internal fun YearCard(year: String, count: Int, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(shape).clickable(onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = Ds.elevCard),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Ds.spaceMd, vertical = Ds.spaceMd),
            verticalAlignment = Alignment.CenterVertically
        ) {
            YearBadge(year)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(yearLabel(year), style = MaterialTheme.typography.titleMedium)
                Text("$count کتاب", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = Ds.fsSmall)
            }
            Text("‹", fontSize = Ds.fsHero, color = MaterialTheme.colorScheme.outline)
        }
    }
}

/** نشان گرد با شمارهٔ پایه (برای «سایر» شکلک کتاب) */
@Composable
internal fun YearBadge(year: String, size: Int = 44) {
    val n = LibraryYears.number(year)
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(androidx.compose.material3.MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (n != null) faDigits(n) else if (year == LibraryYears.LEVEL_UNI) "🎓" else "📚",
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.Bold,
            fontSize = if (n != null) (size * 0.42f).sp else (size * 0.5f).sp
        )
    }
}

internal fun yearLabel(y: String): String =
    if (y == LibraryYears.OTHER || y == LibraryYears.LEVEL_UNI) y else "پایهٔ $y"

internal fun faDigits(n: Int): String =
    n.toString().map { if (it in '0'..'9') ('۰' + (it - '0')) else it }.joinToString("")

internal fun yearIcon(y: String): String {
    val n = LibraryYears.number(y)
    return if (n != null) faDigits(n) else if (y == LibraryYears.LEVEL_UNI) "🎓" else "📚"
}

/** ارسال لینک دانلود اصلیِ کتاب: اول بررسی می‌شود که لینک هنوز PDF می‌دهد؛ آدرس هم درست کدگذاری می‌شود */
internal fun shareBookLink(context: android.content.Context, scope: kotlinx.coroutines.CoroutineScope, b: LibSaved) {
    scope.launch {
        Toast.makeText(context, "در حال بررسی لینک...", Toast.LENGTH_SHORT).show()
        val link = shareableLink(b.src)
        val ok = withContext(Dispatchers.IO) { linkStillWorks(link) }
        if (!ok) {
            Toast.makeText(
                context,
                "این لینک الان فایل PDF نمی‌دهد (منقضی شده یا دانلود مستقیم را نمی‌پذیرد). «ارسال فایل کتاب» را بزنید.",
                Toast.LENGTH_LONG
            ).show()
            return@launch
        }
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_TEXT, b.title + "\n" + link)
        }
        try {
            context.startActivity(android.content.Intent.createChooser(send, "ارسال لینک دانلود").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            Toast.makeText(context, "ارسال انجام نشد", Toast.LENGTH_SHORT).show()
        }
    }
}

/** ارسال خود فایل PDF کتاب (از حافظهٔ برنامه) با پیام‌رسان‌ها */
internal fun shareBookFile(context: android.content.Context, b: LibSaved) {
    try {
        val src = LibraryStore.file(context, b.id)
        val dir = java.io.File(context.cacheDir, "shared").apply { mkdirs() }
        val safe = b.title.replace(Regex("[\\\\/:*?\"<>|\\n]"), " ").trim().take(60).ifEmpty { "book" }
        val out = java.io.File(dir, "$safe.pdf")
        src.copyTo(out, overwrite = true)
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", out)
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            putExtra(android.content.Intent.EXTRA_TEXT, b.title)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(android.content.Intent.createChooser(send, "ارسال فایل کتاب").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Throwable) {
        Toast.makeText(context, "ارسال فایل انجام نشد", Toast.LENGTH_SHORT).show()
    }
}

/** کارت کتاب: همان قالب کارت‌های مدیریت؛ زدن روی کارت کتاب را باز می‌کند و کارهای کم‌کاربرد در «⋮» است */
@Composable
internal fun BookCard(
    title: String,
    onShareFile: () -> Unit,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Box(modifier = Modifier.padding(vertical = 5.dp)) {
        ItemCard(
            icon = "📖",
            title = title,
            onClick = onOpen,
            trailing = {
                RowMenu(
                    buildList {
                        add(MenuAction("ارسال فایل کتاب", "📤") { onShareFile() })
                        add(MenuAction("ویرایش نام و پایه", "✏️") { onEdit() })
                        add(MenuAction("حذف کتاب", "🗑", danger = true) { onDelete() })
                    }
                )
            }
        )
    }
}

/** دکمهٔ کوچک و گرد در سربرگ کتاب */
@Composable
internal fun HeaderPill(
    text: String,
    enabled: Boolean,
    container: Color,
    content: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(androidx.compose.material3.MaterialTheme.shapes.small)
            .background(if (enabled) container else com.example.quizapp.ui.theme.NeutralBg)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = Ds.spaceMd),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (enabled) content else com.example.quizapp.ui.theme.NeutralDisabled,
            fontSize = Ds.fsSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}


/** رنگ مشترک نوار جست‌وجو و کادر افزودن کتاب؛ جدا از رنگ کارت پایه‌های تحصیلی */
@Composable
internal fun libraryBoxColor(): Color =
    com.example.quizapp.ui.theme.boxBlue()

/** کادر «افزودن کتاب» انتهای صفحهٔ کتابخانه (هم‌رنگ نوار جست‌وجو) */
@Composable
internal fun AddBookBox(onClick: () -> Unit) {
    val shape = androidx.compose.material3.MaterialTheme.shapes.medium
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(libraryBoxColor())
            .clickable(onClick = onClick)
            .padding(horizontal = Ds.spaceMd),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AliveIcon("➕", size = 20)
        Spacer(Modifier.width(10.dp))
        Text("افزودن کتاب از حافظه", fontSize = Ds.fsBody, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text("‹", fontSize = Ds.fsXl, color = MaterialTheme.colorScheme.outline)
    }
}
