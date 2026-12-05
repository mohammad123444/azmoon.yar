package com.example.quizapp.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.ExamPrompts
import com.example.quizapp.NoteLine
import com.example.quizapp.NotesStore
import com.example.quizapp.Review
import com.example.quizapp.ui.theme.GreenPrimary

private fun faNum(n: Int): String =
    n.toString().map { if (it in '0'..'9') ('۰' + (it - '0')) else it }.joinToString("")

private fun readClipboard(context: Context): String =
    try {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
    } catch (e: Exception) { "" }

/** عنوان نمایشی یک مرور درس؛ اگر عنوان ندارد «مرور درس ۱»، «مرور درس ۲»، ... */
private fun reviewTitle(r: Review, index: Int): String =
    r.title.ifBlank { "مرور درس " + faNum(index + 1) }

/**
 * فرم نوشتن یا ویرایش یک مرور درس: عنوان (اختیاری) + متن خلاصهٔ نکته‌ها (چسباندن یا نوشتن)
 * + کپی پیام خلاصه‌سازی. هم در «ساخت آزمون جدید» و هم در صفحهٔ فصل (مدیریت) استفاده می‌شود.
 */
@Composable
fun ReviewEditor(
    initialTitle: String,
    initialText: String,
    defaultTitle: String,
    saveLabel: String,
    onSave: (title: String, text: String) -> Unit,
    onCancel: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var title by remember(initialTitle, initialText) { mutableStateOf(initialTitle) }
    var text by remember(initialTitle, initialText) { mutableStateOf(initialText) }
    Text(
        "متنی که از «پیام خلاصهٔ نکته‌ها» گرفته‌اید را اینجا بچسبانید. عنوان‌ها با «#» و نکته‌ها شماره‌دار نشان داده می‌شوند.",
        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 20.sp
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text("عنوان مرور درس (اختیاری؛ مثلاً $defaultTitle)", fontSize = 12.sp) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text("# عنوان\n1. نکته", fontSize = 12.sp) },
        minLines = 6,
        maxLines = 14,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = {
                val t = readClipboard(context)
                if (t.isBlank()) Toast.makeText(context, "چیزی کپی نشده است", Toast.LENGTH_SHORT).show() else text = t
            },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
        ) { Text("📋 چسباندن", fontSize = 14.sp) }
        Button(
            onClick = { onSave(title.trim().ifBlank { defaultTitle }, text.trim()) },
            enabled = text.isNotBlank(),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
        ) { Text(saveLabel, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
    }
    Spacer(Modifier.height(8.dp))
    OutlinedButton(
        onClick = {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("summary", ExamPrompts.buildSummary()))
            Toast.makeText(context, "پیام خلاصه‌سازی کپی شد؛ همراه صفحه‌های کتاب بفرستید", Toast.LENGTH_LONG).show()
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    ) { Text("📝 کپی پیام خلاصه‌سازی", fontSize = 14.sp) }
    if (onCancel != null) {
        Spacer(Modifier.height(4.dp))
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("انصراف") }
    }
}

/** عنوان‌ها و نکته‌های شمارهٔ یک مرور درس */
@Composable
private fun ReviewLines(text: String) {
    var n = 0
    NotesStore.parse(text).forEach { l ->
        if (l.heading) {
            n = 0
            Spacer(Modifier.height(8.dp))
            Text(l.text, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(4.dp))
        } else {
            n++
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) { Text(faNum(n), fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(10.dp))
                Text(l.text, fontSize = 15.sp, lineHeight = 24.sp, modifier = Modifier.weight(1f))
            }
        }
    }
}

/**
 * کارت «مرور درس» برای یک فصل؛ هر فصل می‌تواند یک یا چند مرور درس داشته باشد.
 * editable (مدیریت): افزودن، ویرایش، پاک کردن و ارسال هر مرور درس + کپی پیام خلاصه‌سازی.
 * فقط‌خواندنی (دانش‌آموز): اگر مرور درسی هست نشان داده می‌شود؛ وگرنه کارت دیده نمی‌شود.
 */
@Composable
fun NotesCard(bookName: String, chapter: String, editable: Boolean) {
    val context = LocalContext.current
    var reviews by remember(bookName, chapter) { mutableStateOf(NotesStore.reviews(context, bookName, chapter)) }
    // -1: هیچ‌کدام، -2: مرور درس تازه در حال نوشتن، ۰ و بیشتر: ویرایش همان مرور درس
    var editIndex by remember(bookName, chapter) { mutableStateOf(-1) }
    var openIndex by remember(bookName, chapter) { mutableStateOf(if (reviews.size == 1) 0 else -1) }
    var deleteIndex by remember { mutableStateOf(-1) }
    if (!editable && reviews.isEmpty()) return

    fun commit(list: List<Review>) {
        NotesStore.saveReviews(context, bookName, chapter, list)
        reviews = NotesStore.reviews(context, bookName, chapter)
    }

    val total = reviews.sumOf { r -> NotesStore.parse(r.text).count { !it.heading } }
    FoldCard(
        icon = "📚",
        title = "مرور درس",
        desc = when {
            reviews.isEmpty() -> "خلاصهٔ نکته‌های مهم این فصل را اینجا بگذارید"
            reviews.size == 1 -> "${faNum(total)} نکته برای مرور"
            else -> "${faNum(reviews.size)} مرور درس · ${faNum(total)} نکته"
        }
    ) {
        if (editable && reviews.isEmpty()) {
            ReviewEditor(
                initialTitle = "",
                initialText = "",
                defaultTitle = "مرور درس ۱",
                saveLabel = "ذخیره",
                onSave = { t, x ->
                    commit(listOf(Review(t, x)))
                    openIndex = 0
                    Toast.makeText(context, "ذخیره شد", Toast.LENGTH_SHORT).show()
                }
            )
        } else {
            reviews.forEachIndexed { i, r ->
                if (editIndex == i) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            ReviewEditor(
                                initialTitle = r.title,
                                initialText = r.text,
                                defaultTitle = reviewTitle(r, i),
                                saveLabel = "ذخیره",
                                onSave = { t, x ->
                                    commit(reviews.toMutableList().also { it[i] = Review(t, x) })
                                    editIndex = -1
                                    Toast.makeText(context, "ذخیره شد", Toast.LENGTH_SHORT).show()
                                },
                                onCancel = { editIndex = -1 }
                            )
                        }
                    }
                } else {
                    val open = openIndex == i
                    val count = NotesStore.parse(r.text).count { !it.heading }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                                    .clickable { openIndex = if (open) -1 else i },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(reviewTitle(r, i), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Text("${faNum(count)} نکته", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(if (open) "⌃" else "⌄", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (open) {
                                ReviewLines(r.text)
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = {
                                            val text = bookName + (if (chapter.isNotBlank()) " ‹ $chapter" else "") +
                                                "\n" + reviewTitle(r, i) + "\n\n" + r.text
                                            val send = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, text)
                                            }
                                            try {
                                                context.startActivity(Intent.createChooser(send, "ارسال مرور درس").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                            } catch (e: Exception) {
                                                Toast.makeText(context, "ارسال انجام نشد", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                                    ) { Text("📤 ارسال", fontSize = 14.sp) }
                                    if (editable) {
                                        OutlinedButton(
                                            onClick = { editIndex = i },
                                            modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                                        ) { Text("✏️ ویرایش", fontSize = 14.sp) }
                                        OutlinedButton(
                                            onClick = { deleteIndex = i },
                                            modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                                        ) { Text("🗑 پاک", fontSize = 14.sp, color = com.example.quizapp.ui.theme.Danger) }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            if (editable) {
                if (editIndex == -2) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            ReviewEditor(
                                initialTitle = "",
                                initialText = "",
                                defaultTitle = "مرور درس " + faNum(reviews.size + 1),
                                saveLabel = "ذخیره",
                                onSave = { t, x ->
                                    commit(reviews + Review(t, x))
                                    openIndex = reviews.size - 1
                                    editIndex = -1
                                    Toast.makeText(context, "ذخیره شد", Toast.LENGTH_SHORT).show()
                                },
                                onCancel = { editIndex = -1 }
                            )
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = { editIndex = -2 },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("➕ افزودن مرور درس", fontSize = 14.sp) }
                }
            }
        }
    }

    if (deleteIndex in reviews.indices) {
        val r = reviews[deleteIndex]
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "«${reviewTitle(r, deleteIndex)}» پاک می‌شود.",
            onConfirm = {
                commit(reviews.toMutableList().also { it.removeAt(deleteIndex) })
                openIndex = -1
                editIndex = -1
                deleteIndex = -1
            },
            onDismiss = { deleteIndex = -1 }
        )
    }
}
