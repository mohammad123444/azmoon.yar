package com.example.quizapp.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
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
    onOpenSent: () -> Unit = {},
    onOpenInService: () -> Unit = {}
) {
    val context = LocalContext.current
    val grades = GradeStore.load(context)
    val resultCount = ResultStore.loadAll(context).size
    val testCount = books.sumOf { b -> b.exams.count { it.isTest } }
    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        ManageHeader(title = "معلم")
        Spacer(Modifier.height(14.dp))
        ActionCard("🎓", "دفتر نمرات", onClick = onOpenGradebook)
        Spacer(Modifier.height(10.dp))
        ActionCard("📨", "آزمون‌های ارسال‌شده", onClick = onOpenSent)
        Spacer(Modifier.height(10.dp))
        ActionCard("📊", "نتایج آزمون‌ها", onClick = onOpenResults)
    }
}

/**
 * «نتایج آزمون‌ها»: دو بخش تاشو.
 * ۱) افزودن نتیجهٔ دانش‌آموز: لینک/متنی که دانش‌آموز فرستاده را اینجا می‌چسبانید.
 * ۲) آزمون‌هایی که تاکنون گرفته شده: هر کدام را بزنید تا نتیجه‌هایش باز شود.
 */
@Composable
fun ResultsListScreen(
    books: List<Book>,
    onBack: () -> Unit,
    onOpen: (bookName: String, chapter: String, examKey: String) -> Unit
) {
    val context = LocalContext.current
    var tick by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val all = androidx.compose.runtime.remember(tick) { ResultStore.loadAll(context) }
    val sentList = androidx.compose.runtime.remember(tick) { com.example.quizapp.SentStore.loadAll(context) }
    // فقط آزمون‌هایی که دانش‌آموزان نتیجه‌شان را فرستاده‌اند (نه همهٔ آزمون‌های ثبت‌شده)
    val withTests = books.map { b ->
        b to b.exams.filter { !it.isFileExam && ResultStore.forExam(all, b.name, it, sentList).isNotEmpty() }
    }.filter { it.second.isNotEmpty() }
    var pasteText by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var pasteMessage by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    var pasteOk by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(true) }
    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        ManageHeader(
            title = "نتایج آزمون‌ها",
            crumb = "معلم",
            onBack = onBack
        )
        Spacer(Modifier.height(10.dp))

        FoldCard(icon = "📥", title = "افزودن نتیجهٔ دانش‌آموز", startOpen = withTests.isEmpty()) {
            Text(
                "پیام یا لینکی که دانش‌آموز فرستاده را کپی کنید و اینجا بچسبانید. ارسال دوباره‌اش نتیجهٔ تکراری نمی‌سازد.",
                fontSize = 13.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.OutlinedButton(
                onClick = {
                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    val clip = cm.primaryClip
                    val pasted = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(context)?.toString().orEmpty() else ""
                    if (pasted.isBlank()) android.widget.Toast.makeText(context, "چیزی کپی نشده است", android.widget.Toast.LENGTH_SHORT).show()
                    else pasteText = pasted
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("📋 چسباندن از کلیپ‌بورد") }
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.OutlinedTextField(
                value = pasteText,
                onValueChange = { pasteText = it },
                label = { Text("لینک یا متن نتیجه") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            val msg = pasteMessage
            if (msg != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    (if (pasteOk) "✅ " else "❌ ") + msg,
                    color = if (pasteOk) com.example.quizapp.ui.theme.GreenDark else com.example.quizapp.ui.theme.Danger,
                    fontSize = 14.sp, lineHeight = 21.sp
                )
            }
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.Button(
                onClick = {
                    val r = com.example.quizapp.ResultCodec.fromText(pasteText)
                    if (r == null) {
                        pasteOk = false
                        pasteMessage = "این متن، نتیجهٔ آزمون‌یار نیست یا ناقص کپی شده. از دانش‌آموز بخواهید دوباره بفرستد."
                    } else {
                        val isNew = ResultStore.add(context, r)
                        pasteOk = true
                        pasteMessage = if (isNew) "نتیجهٔ ${r.studentName} برای «${r.examTitle}» اضافه شد."
                        else "نتیجهٔ ${r.studentName} قبلاً وارد شده بود؛ تکراری ثبت نشد."
                        pasteText = ""
                        tick++
                    }
                },
                enabled = pasteText.isNotBlank(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = com.example.quizapp.ui.theme.GreenPrimary, contentColor = androidx.compose.ui.graphics.Color.White
                )
            ) { Text("افزودن نتیجه", fontSize = 16.sp) }
        }
        Spacer(Modifier.height(10.dp))

        FoldCard(icon = "📝", title = "آزمون‌هایی که تاکنون گرفته شده", startOpen = withTests.isNotEmpty()) {
            if (withTests.isEmpty()) {
                Text("هنوز نتیجه‌ای نیست. از بخش بالا نتیجهٔ دانش‌آموز را اضافه کنید.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            withTests.forEach { (book, tests) ->
                Text(
                    "📁 ${book.name}", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
                )
                tests.forEach { exam ->
                    val n = ResultStore.forExam(all, book.name, exam, sentList).size
                    ItemCard(
                        icon = "📝",
                        title = exam.title,
                        subtitle = (if (exam.chapter.isNotBlank()) "${exam.chapter} · " else "") +
                            "${GradeFmt.fa(n.toString())} نتیجه",
                        showSubtitle = true,
                        onClick = { onOpen(book.name, exam.chapter, exam.key) }
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
