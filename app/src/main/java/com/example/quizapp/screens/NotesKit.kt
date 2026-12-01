package com.example.quizapp.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import com.example.quizapp.ui.theme.GreenPrimary

private fun faNum(n: Int): String =
    n.toString().map { if (it in '0'..'9') ('۰' + (it - '0')) else it }.joinToString("")

/**
 * کارت «خلاصهٔ نکته‌ها» برای یک فصل.
 * editable (مدیریت): چسباندن/نوشتن متن، ذخیره، ویرایش، پاک کردن و کپی پیام خلاصه‌سازی.
 * فقط‌خواندنی (دانش‌آموز): اگر خلاصه‌ای هست نشان داده می‌شود؛ وگرنه کارت دیده نمی‌شود.
 */
@Composable
fun NotesCard(bookName: String, chapter: String, editable: Boolean) {
    val context = LocalContext.current
    var saved by remember(bookName, chapter) { mutableStateOf(NotesStore.get(context, bookName, chapter)) }
    var draft by remember(bookName, chapter) { mutableStateOf(saved) }
    var editing by remember(bookName, chapter) { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val lines: List<NoteLine> = remember(saved) { NotesStore.parse(saved) }
    val count = lines.count { !it.heading }
    if (!editable && count == 0) return

    FoldCard(
        icon = "📚",
        title = "خلاصهٔ نکته‌ها",
        desc = if (count > 0) "${faNum(count)} نکته برای مرور" else "نکته‌های مهم این فصل را اینجا بگذارید"
    ) {
        if (editable && (editing || count == 0)) {
            Text(
                "متنی که از «پیام خلاصهٔ نکته‌ها» گرفته‌اید را اینجا بچسبانید. عنوان‌ها با «#» و نکته‌ها شماره‌دار نشان داده می‌شوند.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 20.sp
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text("# عنوان\n1. نکته", fontSize = 12.sp) },
                minLines = 6,
                maxLines = 14,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val t = try { cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty() } catch (e: Exception) { "" }
                        if (t.isBlank()) Toast.makeText(context, "چیزی کپی نشده است", Toast.LENGTH_SHORT).show() else draft = t
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp)
                ) { Text("📋 چسباندن", fontSize = 14.sp) }
                Button(
                    onClick = {
                        NotesStore.set(context, bookName, chapter, draft)
                        saved = draft.trim()
                        draft = saved
                        editing = false
                        Toast.makeText(context, "ذخیره شد", Toast.LENGTH_SHORT).show()
                    },
                    enabled = draft.isNotBlank() && draft.trim() != saved,
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                ) { Text("ذخیره", fontSize = 14.sp, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("summary", ExamPrompts.buildSummary()))
                    Toast.makeText(context, "پیام خلاصه‌سازی کپی شد؛ همراه صفحه‌های کتاب بفرستید", Toast.LENGTH_LONG).show()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp)
            ) { Text("📝 کپی پیام خلاصه‌سازی", fontSize = 14.sp) }
            if (editing) {
                Spacer(Modifier.height(4.dp))
                androidx.compose.material3.TextButton(
                    onClick = { draft = saved; editing = false },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("انصراف") }
            }
        } else {
            var n = 0
            lines.forEach { l ->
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
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        val text = bookName + (if (chapter.isNotBlank()) " ‹ $chapter" else "") + "\n\n" + saved
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        try {
                            context.startActivity(Intent.createChooser(send, "ارسال خلاصه").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (e: Exception) {
                            Toast.makeText(context, "ارسال انجام نشد", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                ) { Text("📤 ارسال", fontSize = 14.sp) }
                if (editable) {
                    OutlinedButton(
                        onClick = { draft = saved; editing = true },
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                    ) { Text("✏️ ویرایش", fontSize = 14.sp) }
                    OutlinedButton(
                        onClick = { confirmClear = true },
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                    ) { Text("🗑 پاک", fontSize = 14.sp, color = Color(0xFFC62828)) }
                }
            }
        }
    }

    if (confirmClear) {
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "خلاصهٔ نکته‌های این فصل پاک می‌شود.",
            onConfirm = {
                NotesStore.set(context, bookName, chapter, "")
                saved = ""
                draft = ""
                confirmClear = false
            },
            onDismiss = { confirmClear = false }
        )
    }
}
