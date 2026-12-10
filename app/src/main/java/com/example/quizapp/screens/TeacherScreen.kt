package com.example.quizapp.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.Book
import com.example.quizapp.ExamStore
import com.example.quizapp.ui.theme.GreenPrimary

/** مدیریت — مرحلهٔ ۱: کتاب‌ها */
@Composable
fun TeacherScreen(
    books: List<Book>,
    onBooksChange: (List<Book>) -> Unit,
    onOpenBook: (String) -> Unit
) {
    val context = LocalContext.current
    var renameTarget by remember { mutableStateOf<Book?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<Book?>(null) }

    var addOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(Ds.spaceLg)
    ) {
        ManageHeader(title = "مدیریت")
        Spacer(Modifier.height(12.dp))
        TeacherAccountCard()

        // «کتاب‌های شما» و دکمهٔ افزودن در یک خط
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.weight(1f)) { SectionLabel("کتاب‌های شما", books.size) }
            if (!addOpen) CompactAddButton("افزودن کتاب") { addOpen = true }
        }
        if (addOpen) {
            CompactAddForm(
                fieldLabel = "نام کتاب (مثلاً عربی هفتم)",
                onSubmit = { name ->
                    if (books.any { it.name == name }) {
                        Toast.makeText(context, "این کتاب قبلاً ساخته شده", Toast.LENGTH_SHORT).show()
                        false
                    } else {
                        onBooksChange(ExamStore.addBook(books, name))
                        true
                    }
                },
                onClose = { addOpen = false }
            )
            Spacer(Modifier.height(10.dp))
        }
        if (books.isEmpty()) {
            EmptyHint("📚", "کتابی نیست")
        }
        books.forEach { book ->
            val chapterCount = book.allChapters.size
            ItemCard(
                icon = "📚",
                title = book.name,
                subtitle = (if (chapterCount > 0) "$chapterCount فصل · " else "") + "${book.exams.size} آزمون",
                onClick = { onOpenBook(book.name) },
                trailing = {
                    RowMenu(
                        listOf(
                            MenuAction("ویرایش نام", "✏️") {
                                renameTarget = book
                                renameText = book.name
                            },
                            MenuAction("حذف کتاب", "🗑", danger = true) { deleteTarget = book }
                        )
                    )
                }
            )
            Spacer(Modifier.height(10.dp))
        }
    }

    val renaming = renameTarget
    if (renaming != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("ویرایش نام کتاب") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = renameText.trim()
                    if (name.isEmpty() || (name != renaming.name && books.any { it.name == name })) {
                        Toast.makeText(context, "نام معتبر نیست یا تکراری است", Toast.LENGTH_SHORT).show()
                    } else {
                        onBooksChange(ExamStore.renameBook(context, books, renaming.name, name))
                        renameTarget = null
                    }
                }) { AliveIcon("💾", size = 22) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { AliveIcon("✕", size = 18) }
            }
        )
    }

    val deleting = deleteTarget
    if (deleting != null) {
        val undo = LocalUndo.current
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "کتاب «${deleting.name}» با همهٔ ${deleting.exams.size} آزمون، مرور درس‌ها و «اشتباهات من»ِ آن حذف می‌شود. چند ثانیه فرصت دارید برش گردانید.",
            onConfirm = {
                val before = books
                // عکس از مرور و اشتباهات پیش از حذف، تا «برگردان» آن‌ها را هم برگرداند
                val extras = ExamStore.snapshotExtras(context)
                undo.offer("کتاب «${deleting.name}» حذف شد", before) {
                    onBooksChange(before)
                    ExamStore.restoreExtras(context, extras)
                }
                onBooksChange(ExamStore.deleteBook(context, books, deleting.name))
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}
