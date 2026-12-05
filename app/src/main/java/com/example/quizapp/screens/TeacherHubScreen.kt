package com.example.quizapp.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.quizapp.Book
import com.example.quizapp.GradeFmt
import com.example.quizapp.GradeStore
import com.example.quizapp.ResultStore

/** منوی «معلم»: دفتر نمرات و نتایج آزمون‌ها */
@Composable
fun TeacherHubScreen(
    books: List<Book>,
    onOpenGradebook: () -> Unit,
    onOpenResults: () -> Unit,
    onOpenInService: () -> Unit = {}
) {
    val context = LocalContext.current
    val grades = GradeStore.load(context)
    val resultCount = ResultStore.loadAll(context).size
    val testCount = books.sumOf { b -> b.exams.count { it.isTest } }
    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        ManageHeader(
            icon = "👩‍🏫",
            title = "معلم",
            subtitle = "دفتر نمرات، نتایج و آزمون ضمن خدمت"
        )
        Spacer(Modifier.height(14.dp))
        ActionCard(
            "🎓", "دفتر نمرات",
            "${GradeFmt.fa(grades.students.size.toString())} دانش‌آموز · ${GradeFmt.fa(grades.subjects.size.toString())} درس؛ جمع، میانگین و خروجی PDF",
            onOpenGradebook
        )
        Spacer(Modifier.height(10.dp))
        ActionCard(
            "📊", "نتایج آزمون‌ها",
            "${GradeFmt.fa(testCount.toString())} آزمون تستی · ${GradeFmt.fa(resultCount.toString())} نتیجهٔ دریافت‌شده؛ ثبت نمره در دفتر",
            onOpenResults
        )
        Spacer(Modifier.height(10.dp))
        ActionCard(
            "🏫", "آزمون ضمن خدمت",
            "برگهٔ آزمونِ آماده (سوال و پاسخ) را بفرستید تا سوال‌ها و پاسخ‌ها جدا و به آزمون تبدیل شوند",
            onOpenInService
        )
    }
}

/** فهرست آزمون‌های تستی (از همهٔ کتاب‌ها) با تعداد نتیجه‌های هر کدام؛ زدن روی هر آزمون صفحهٔ نتایج آن را باز می‌کند */
@Composable
fun ResultsListScreen(
    books: List<Book>,
    onBack: () -> Unit,
    onOpen: (bookName: String, chapter: String, examKey: String) -> Unit
) {
    val context = LocalContext.current
    val all = ResultStore.loadAll(context)
    // فقط آزمون‌هایی که دانش‌آموزان نتیجه‌شان را فرستاده‌اند (نه همهٔ آزمون‌های ثبت‌شده)
    val withTests = books.map { b ->
        b to b.exams.filter { it.isTest && ResultStore.forExam(all, b.name, it).isNotEmpty() }
    }.filter { it.second.isNotEmpty() }
    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        ManageHeader(
            icon = "📊",
            title = "نتایج آزمون‌ها",
            crumb = "معلم",
            subtitle = "آزمونی را باز کنید تا نتیجهٔ دانش‌آموزان را ببینید و در دفتر نمرات ثبت کنید",
            onBack = onBack
        )
        if (withTests.isEmpty()) {
            Spacer(Modifier.height(12.dp))
            EmptyHint("📊", "هنوز نتیجه‌ای از دانش‌آموزان نرسیده.\nفقط آزمون‌هایی که دانش‌آموزان نتیجه‌شان را می‌فرستند اینجا نمایش داده می‌شوند.")
        }
        withTests.forEach { (book, tests) ->
            SectionLabel(book.name, tests.size)
            tests.forEach { exam ->
                val n = com.example.quizapp.ResultStore.forExam(all, book.name, exam).size
                ItemCard(
                    icon = "📝",
                    title = exam.title,
                    subtitle = (if (exam.chapter.isNotBlank()) "${exam.chapter} · " else "") +
                        (if (n == 0) "هنوز نتیجه‌ای نیست" else "${GradeFmt.fa(n.toString())} نتیجه"),
                    onClick = { onOpen(book.name, exam.chapter, exam.key) }
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
