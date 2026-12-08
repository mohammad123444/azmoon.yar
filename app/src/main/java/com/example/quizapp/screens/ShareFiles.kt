package com.example.quizapp.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import com.example.quizapp.Book
import com.example.quizapp.GradeFmt
import com.example.quizapp.GradeStore
import com.example.quizapp.PersianSort
import com.example.quizapp.SentLogic
import com.example.quizapp.SentStore
import com.example.quizapp.ResultLogic
import com.example.quizapp.SessionLogic
import com.example.quizapp.Exam
import com.example.quizapp.ExamFiles
import com.example.quizapp.ExamPackage
import com.example.quizapp.ExamText
import com.example.quizapp.OnlineApi
import com.example.quizapp.OnlineException
import com.example.quizapp.ui.theme.GreenPrimary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.Alignment
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.example.quizapp.ui.theme.Tones
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("exam", text))
}

internal fun safeFileName(title: String): String =
    title.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").trim('_').ifEmpty { "azmoon-exam" }

/** فایل را با FileProvider در اختیار برنامهٔ انتخاب‌شده (واتساپ، تلگرام، ایتا، بله...) می‌گذارد */
internal fun launchShare(context: Context, file: File, mime: String, bookName: String, exam: Exam, sealed: Boolean = false) {
    val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(
            Intent.EXTRA_TEXT,
            if (sealed) "📝 آزمون «${exam.title}»\nبا «باز کردن با آزمون‌یار» باز کنید؛ نام خود را بنویسید، پاسخ دهید و در پایان «ارسال» را بزنید."
            else "📝 ${exam.title}\nبا «باز کردن با آزمون‌یار» دریافت کنید."
        )
        clipData = ClipData.newRawUri("", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "ارسال آزمون"))
}

/** ارسال یک فایل دلخواه (مثل فایل پشتیبان) از طریق منوی اشتراک‌گذاری */
fun shareFile(context: Context, file: File, mime: String, title: String, text: String) {
    val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, text)
        clipData = ClipData.newRawUri("", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, title))
}


internal fun mimeOf(f: File): String = when (f.extension.lowercase()) {
    "pdf" -> "application/pdf"
    "png" -> "image/png"
    "webp" -> "image/webp"
    else -> "image/jpeg"
}

/** یک یا چند فایل (PDF یا عکس) را با منوی اشتراک‌گذاری به برنامه‌های دیگر می‌فرستد */
fun shareFiles(context: Context, files: List<File>, title: String, text: String = "") {
    if (files.isEmpty()) return
    val uris = ArrayList<Uri>(files.map { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it) })
    val mimes = files.map { mimeOf(it) }.distinct()
    val mime = when {
        mimes.size == 1 -> mimes[0]
        mimes.all { it.startsWith("image/") } -> "image/*"
        else -> "*/*"
    }
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply { putExtra(Intent.EXTRA_STREAM, uris[0]) }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply { putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris) }
    }
    intent.apply {
        type = mime
        if (text.isNotBlank()) putExtra(Intent.EXTRA_TEXT, text)
        val clip = ClipData.newRawUri("", uris[0])
        uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        clipData = clip
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(intent, title))
    } catch (e: Exception) {
        Toast.makeText(context, "برنامه‌ای برای ارسال پیدا نشد", Toast.LENGTH_LONG).show()
    }
}

/** فایل‌های داخل حافظهٔ آزمون (PDF / عکس) را با نام خوانا کپی می‌کند و برای برنامه‌های دیگر می‌فرستد */
suspend fun shareExamFiles(context: Context, names: List<String>, baseName: String, title: String) {
    val files = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            val base = safeFileName(baseName)
            names.mapIndexedNotNull { i, n ->
                val src = ExamFiles.file(context, n)
                if (!src.exists()) null
                else File(dir, base + (if (names.size > 1) "-${i + 1}" else "") + "." + src.extension)
                    .also { src.copyTo(it, overwrite = true) }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
    if (files.isEmpty()) {
        Toast.makeText(context, "فایلی برای ارسال پیدا نشد", Toast.LENGTH_LONG).show()
    } else {
        shareFiles(context, files, title)
    }
}

/** ارسال یک فایل PDF موقت (مثلاً فایلی که از اینترنت یا گوشی گرفته شده) */
suspend fun shareLooseFile(context: Context, src: File, baseName: String, title: String) {
    val out = withContext(Dispatchers.IO) {
        try {
            if (!src.exists()) null
            else File(File(context.cacheDir, "shared").apply { mkdirs() }, safeFileName(baseName.ifBlank { "azmoon" }) + "." + src.extension)
                .also { src.copyTo(it, overwrite = true) }
        } catch (e: Exception) {
            null
        }
    }
    if (out == null) Toast.makeText(context, "فایلی برای ارسال پیدا نشد", Toast.LENGTH_LONG).show()
    else shareFiles(context, listOf(out), title)
}
