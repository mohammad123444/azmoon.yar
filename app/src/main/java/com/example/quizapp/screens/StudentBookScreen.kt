package com.example.quizapp.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.quizapp.Book

/** پنل دانش‌آموز — فصل‌های یک کتاب */
@Composable
fun StudentBookScreen(book: Book, onOpenChapter: (String) -> Unit, onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val chapters = com.example.quizapp.NotesStore.visibleChapters(context, book)
    val unsorted = book.unsortedExams
    val unsortedReview = com.example.quizapp.NotesStore.hasReviews(context, book.name, "")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Ds.spaceLg),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PageHeader(title = book.name, crumb = "آزمون‌ها", onBack = onBack)
        Spacer(Modifier.height(2.dp))

        if (chapters.isEmpty() && unsorted.isEmpty() && !unsortedReview) {
            Text("—", color = MaterialTheme.colorScheme.outline)
        }
        if (chapters.isNotEmpty()) SectionLabel("فصل‌ها", chapters.size)
        chapters.forEach { chapter ->
            val exams = book.examsIn(chapter)
            ItemCard(
                icon = "📖",
                title = chapter,
                subtitle = if (exams.isEmpty()) "مرور درس"
                else "${exams.size} آزمون  •  ${exams.sumOf { it.questions.size }} سوال",
                onClick = { onOpenChapter(chapter) }
            )
        }
        if (unsorted.isNotEmpty() || unsortedReview) {
            SectionLabel("سایر")
            ItemCard(
                icon = "📂",
                title = if (unsorted.isEmpty()) "مرور درس بدون فصل" else "آزمون‌های بدون فصل",
                subtitle = if (unsorted.isEmpty()) "مرور درس" else "${unsorted.size} آزمون",
                onClick = { onOpenChapter("") }
            )
        }
    }
}
