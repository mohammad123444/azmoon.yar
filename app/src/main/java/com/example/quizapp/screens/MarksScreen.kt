package com.example.quizapp.screens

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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.quizapp.ExamSearch
import com.example.quizapp.GMark
import com.example.quizapp.GStudent
import com.example.quizapp.GradeFmt
import com.example.quizapp.GradeStore

/**
 * «مثبت و منفی» در منوی اصلی معلم: کلاس و درس را انتخاب می‌کنید و با دکمه‌های ➕ و ➖ کنار نام هر دانش‌آموز
 * مثبت یا منفی ثبت می‌کنید. با لمس نام، پروندهٔ دانش‌آموز باز می‌شود.
 */
@Composable
fun MarksScreen(onBack: () -> Unit, onOpenSubject: (String) -> Unit = {}) {
    val context = LocalContext.current
    var classKey by remember { mutableStateOf(GradeStore.activeId(context)) }
    val classes = remember(classKey) { GradeStore.classes(context) }
    val h = rememberGrades()
    val data = h.data
    var query by rememberSaveable { mutableStateOf("") }
    val cls = classes.firstOrNull { it.id == classKey } ?: classes.first()
    var openStudentId by rememberSaveable { mutableStateOf("") }
    var quickSubject by rememberSaveable { mutableStateOf("") }
    val quickId = if (data.subjects.any { it.id == quickSubject }) quickSubject else data.subjects.firstOrNull()?.id ?: ""
    val undo = LocalUndo.current

    fun quickMark(st: GStudent, positive: Boolean) {
        if (quickId.isEmpty()) return
        val before = data
        val m = GMark(GradeStore.newId(), st.id, quickId, positive, GradeFmt.today(), "")
        h.update(data.copy(marks = data.marks + m))
        val sj = data.subjects.firstOrNull { it.id == quickId }?.name.orEmpty()
        undo.offer("${if (positive) "مثبت" else "منفی"} برای «${st.name}» (${sj}) ثبت شد") { h.update(before) }
    }

    val openSt = data.students.firstOrNull { it.id == openStudentId }
    if (openSt != null) {
        androidx.activity.compose.BackHandler { openStudentId = "" }
        Column(modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Ds.spaceLg)) {
            StudentFile(h = h, student = openSt, onClose = { openStudentId = "" }, onOpenSubject = onOpenSubject)
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Ds.spaceLg)) {
        ManageHeader(
            icon = "➕",
            title = "مثبت و منفی",
            crumb = "معلم · ${cls.title()} · ${faInt(data.students.size)} دانش‌آموز",
            onBack = onBack
        )
        Spacer(Modifier.height(12.dp))

        if (classes.size > 1) {
            ClassPicker(classes = classes, selectedId = cls.id, onSelect = { id ->
                if (id != classKey) {
                    GradeStore.setActive(context, id)
                    classKey = id
                    query = ""
                }
            })
            Spacer(Modifier.height(Ds.spaceMd))
        }

        if (data.students.isEmpty()) {
            EmptyHint("🧑‍🎓", "هنوز دانش‌آموزی ننوشته‌اید.\nاز منوی معلم ← دانش‌آموزان نام‌ها را وارد کنید.")
        } else if (data.subjects.isEmpty()) {
            EmptyHint("📚", "هنوز درسی تعریف نشده.\nاز منوی معلم ← دفتر نمرات یک درس بسازید.")
        } else {
            Text("ثبت مثبت و منفی برای درس:", fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            ) {
                data.subjects.forEach { sj -> ChoicePill(sj.name, sj.id == quickId) { quickSubject = sj.id } }
            }
            Spacer(Modifier.height(Ds.spaceSm))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(60) },
                label = { Text("🔎 جست‌وجوی دانش‌آموز") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            val q = ExamSearch.normalize(query).trim()
            val shown = data.students.filter { q.isEmpty() || ExamSearch.normalize(it.name).contains(q) }
            SectionLabel("دانش‌آموزان", shown.size)
            PagedForEach(shown, "marks") { _, st ->
                val (pos, neg) = GradeStore.markCounts(data, st.id)
                ItemCard(
                    icon = "🧑‍🎓",
                    title = st.name,
                    subtitle = if (pos + neg == 0) null else "➕ ${faInt(pos)} مثبت · ➖ ${faInt(neg)} منفی",
                    showSubtitle = pos + neg > 0,
                    onClick = { openStudentId = st.id },
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconAction("➕", "ثبت مثبت", { quickMark(st, true) }, size = 36.dp, iconSize = 16)
                            IconAction("➖", "ثبت منفی", { quickMark(st, false) }, size = 36.dp, iconSize = 16)
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
            }
            if (shown.isEmpty()) EmptyHint("🔎", "دانش‌آموزی پیدا نشد")
        }
        Spacer(Modifier.height(Ds.spaceXl))
    }
}
