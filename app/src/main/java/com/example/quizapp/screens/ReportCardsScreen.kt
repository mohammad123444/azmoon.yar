package com.example.quizapp.screens

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.quizapp.ExamSearch
import com.example.quizapp.GradeFmt
import com.example.quizapp.GradeStore
import com.example.quizapp.Insights
import com.example.quizapp.ReportCardPrint
import com.example.quizapp.ReportCards
import com.example.quizapp.ResultLogic
import com.example.quizapp.ResultStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * «کارنامهٔ دانش‌آموز»: کلاس را انتخاب می‌کنید و با لمسِ نام هر دانش‌آموز، کارنامهٔ PDFِ او ساخته و برای ارسال یا چاپ باز می‌شود.
 * «همهٔ کلاس» کارنامهٔ همه را در یک فایل (یک صفحه برای هر نفر) می‌سازد.
 */
@Composable
fun ReportCardsScreen(presetClassId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val classes = remember { GradeStore.classes(context) }
    val results = remember { ResultStore.loadAll(context) }

    var classId by rememberSaveable {
        mutableStateOf(presetClassId.takeIf { id -> classes.any { it.id == id } } ?: GradeStore.activeId(context))
    }
    var showRank by rememberSaveable { mutableStateOf(false) }
    var note by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    val cls = classes.firstOrNull { it.id == classId } ?: classes.first()
    val overall = remember(cls) { cls.data.students.associate { it.id to GradeStore.overall(cls.data, it.id) } }
    val scored = cls.data.students.filter { overall[it.id] != null }
    val q = ExamSearch.normalize(query).trim()
    val shown = cls.data.students.filter { q.isEmpty() || ExamSearch.normalize(it.name).contains(q) }

    fun build(ids: List<String>) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val f = withContext(Dispatchers.IO) { ReportCardPrint.render(context, cls, ids, results, showRank, note) }
                if (f == null) Toast.makeText(context, "نمره‌ای برای ساخت کارنامه نیست", Toast.LENGTH_SHORT).show()
                else shareFile(context, f, "application/pdf", "کارنامه", "کارنامهٔ پیشرفت تحصیلی")
            } catch (e: Exception) {
                Toast.makeText(context, "ساخت کارنامه انجام نشد", Toast.LENGTH_SHORT).show()
            }
            busy = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Ds.spaceLg)
    ) {
        ManageHeader(title = "کارنامهٔ دانش‌آموز", crumb = "معلم", onBack = onBack)
        Spacer(Modifier.height(Ds.spaceMd))

        if (classes.size > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            ) {
                classes.forEach { c ->
                    ChoicePill(Insights.classLabel(c) + if (c.year.isNotBlank()) " (${GradeFmt.fa(c.year)})" else "", c.id == cls.id) {
                        if (c.id != classId) { classId = c.id; query = "" }
                    }
                }
            }
            Spacer(Modifier.height(Ds.spaceMd))
        }

        InfoBanner(
            com.example.quizapp.ui.theme.Tones.info(),
            "یک صفحهٔ A4 برای هر دانش‌آموز: میانگین و وضعیت، نمرهٔ درس‌ها در برابر کلاس، نمودار پیشرفت ترم، نقاط قوت و ضعف و پیام برای والدین. نمره‌ها از دفتر نمرات می‌آید."
        )
        Spacer(Modifier.height(Ds.spaceMd))

        Row(horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm)) {
            ChoicePill("نمایش رتبه در کلاس: " + if (showRank) "بله" else "نه", showRank) { showRank = !showRank }
        }
        Spacer(Modifier.height(Ds.spaceSm))
        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(300) },
            label = { Text("یادداشت شما برای والدین (اختیاری، به آخر پیام اضافه می‌شود)") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(Ds.spaceMd))

        if (cls.data.students.isEmpty()) {
            EmptyHint("🧾", "این کلاس هنوز دانش‌آموزی ندارد\nاز «دفتر نمرات» دانش‌آموزان و نمره‌ها را وارد کنید.")
            return@Column
        }

        TextAction(
            if (busy) "صبر کنید..." else "همهٔ کلاس در یک PDF (${GradeFmt.fa(scored.size.toString())} کارنامه)",
            { build(scored.map { it.id }) },
            tone = IconTone.PRIMARY, enabled = !busy && scored.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(), height = 48.dp
        )
        Spacer(Modifier.height(Ds.spaceMd))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it.take(60) },
            label = { Text("🔎 جست‌وجوی دانش‌آموز") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        SectionLabel("دانش‌آموزان")
        shown.forEachIndexed { i, st ->
            val avg = overall[st.id]
            StaggerIn(i) {
                Column {
                    ItemCard(
                        icon = "🧾",
                        title = st.name,
                        subtitle = if (avg == null) "نمره‌ای ندارد" else "میانگین ${GradeFmt.fa(ResultLogic.scoreText(avg))} از ۲۰ · " + ReportCards.levelWord(avg),
                        showSubtitle = true,
                        onClick = if (avg != null && !busy) ({ build(listOf(st.id)) }) else null
                    )
                    Spacer(Modifier.height(Ds.spaceSm))
                }
            }
        }
        if (shown.isEmpty()) EmptyHint("🔎", "دانش‌آموزی پیدا نشد")
        Spacer(Modifier.height(Ds.spaceXl))
    }
}
