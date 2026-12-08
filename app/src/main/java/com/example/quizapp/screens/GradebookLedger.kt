package com.example.quizapp.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.quizapp.GExam
import com.example.quizapp.GStudent
import com.example.quizapp.GMark
import com.example.quizapp.ExamSearch
import com.example.quizapp.ReportCardPrint
import com.example.quizapp.ResultStore
import com.example.quizapp.GSubject
import com.example.quizapp.GradeData
import com.example.quizapp.GradeFmt
import com.example.quizapp.GradeStore
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenLight
import com.example.quizapp.ui.theme.GreenPrimary

// ======================================================================================
// صفحهٔ اصلی دفتر نمرات: دروس و دانش‌آموزان
// ======================================================================================

@Composable
internal fun GradebookLedger(classTitle: String, onBack: () -> Unit, onOpenSubject: (String) -> Unit) {
    val context = LocalContext.current
    val h = rememberGrades()
    val data = h.data
    var tab by rememberSaveable { mutableStateOf(0) } // ۰ دروس، ۱ جست‌وجوی دانش‌آموز
    var newName by rememberSaveable { mutableStateOf("") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var openStudentId by rememberSaveable { mutableStateOf<String?>(null) }
    var pdfOpen by remember { mutableStateOf(false) }
    var renameSubject by remember { mutableStateOf<GSubject?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteSubject by remember { mutableStateOf<GSubject?>(null) }

    val ledgerScroll = rememberScrollState()
    androidx.compose.runtime.LaunchedEffect(openStudentId) {
        if (openStudentId != null) ledgerScroll.scrollTo(0)
    }
    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(ledgerScroll).padding(Ds.spaceLg)
    ) {
        ManageHeader(
            icon = "🎓",
            title = "دفتر نمرات",
            crumb = "$classTitle · ${faInt(data.students.size)} دانش‌آموز · ${faInt(data.subjects.size)} درس",
            onBack = onBack
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(0 to "📝 نمرات", 1 to "🔎 دانش‌آموز").forEach { (t, label) ->
                if (tab == t) {
                    Button(
                        onClick = { tab = t },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                    ) { Text(label, fontSize = Ds.fsBody) }
                } else {
                    OutlinedButton(onClick = { tab = t }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text(label, fontSize = Ds.fsBody)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { pdfOpen = true },
            enabled = data.subjects.any { it.exams.isNotEmpty() } && data.students.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
        ) { Text("📄 خروجی PDF دفتر نمرات") }
        Spacer(Modifier.height(12.dp))

        // افزودن درس (ثبت و ویرایش دانش‌آموزان در منوی «معلم ← دانش‌آموزان» است)
        if (tab == 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it.take(60) },
                    label = { Text("نام درس (مثلاً ریاضی)", fontSize = Ds.fsCaption) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val name = newName.trim()
                        if (name.isNotEmpty()) {
                            if (data.subjects.any { it.name == name }) {
                                Toast.makeText(context, "این درس قبلاً هست", Toast.LENGTH_SHORT).show()
                            } else {
                                h.update(data.copy(subjects = data.subjects + GSubject(GradeStore.newId(), name, emptyList())))
                                newName = ""
                            }
                        }
                    },
                    enabled = newName.isNotBlank(),
                    modifier = Modifier.heightIn(min = 56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                ) { AliveIcon("➕", size = 20) }
            }
        }
        Spacer(Modifier.height(8.dp))

        if (tab == 0) {
            SectionLabel("نمرات", data.subjects.size)
            if (data.subjects.isEmpty()) EmptyHint("📘", "هنوز درسی ننوشته‌اید.\nنام درس را بنویسید و «افزودن» را بزنید.")
            data.subjects.forEach { s ->
                val classAvg = data.students.mapNotNull { GradeStore.average(s, it.id) }.let { if (it.isEmpty()) null else GradeStore.round2(it.average()) }
                ItemCard(
                    icon = "📘",
                    title = s.name,
                    subtitle = "${faInt(s.exams.size)} آزمون" + (if (classAvg != null) " · میانگین کلاس ${GradeFmt.score(classAvg)}" else ""),
                    showSubtitle = true,
                    onClick = { onOpenSubject(s.id) },
                    trailing = {
                        RowMenu(
                            listOf(
                                MenuAction("ویرایش نام", "✏️") { renameSubject = s; renameText = s.name },
                                MenuAction("حذف درس", "🗑", danger = true) { deleteSubject = s }
                            )
                        )
                    }
                )
            }
        } else {
            val openSt = data.students.firstOrNull { it.id == openStudentId }
            if (openSt != null) {
                androidx.activity.compose.BackHandler { openStudentId = null }
                StudentFile(h = h, student = openSt, onClose = { openStudentId = null }, onOpenSubject = onOpenSubject)
            } else {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it.take(60) },
                    label = { Text("🔎 نام دانش‌آموز را بنویسید") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val q = ExamSearch.normalize(searchQuery).trim()
                if (data.students.isEmpty()) {
                    EmptyHint("🧑‍🎓", "هنوز دانش‌آموزی در این کلاس نیست.\nاز «معلم ← دانش‌آموزان» ثبت‌نام کنید.")
                } else if (q.isEmpty()) {
                    EmptyHint("🔎", "نام دانش‌آموز را بنویسید تا پروندهٔ او باز شود:\nگزارش‌ها و ثبت مثبت و منفی.")
                } else {
                    val found = data.students.filter { ExamSearch.normalize(it.name).contains(q) }
                    SectionLabel("نتیجه", found.size)
                    found.forEach { st ->
                        val ov = GradeStore.overall(data, st.id)
                        val (pos, neg) = GradeStore.markCounts(data, st.id)
                        ItemCard(
                            icon = "🧑‍🎓",
                            title = st.name,
                            subtitle = (if (ov != null) "میانگین ${GradeFmt.score(ov)}" else "نمره‌ای ثبت نشده") +
                                " · ➕ ${faInt(pos)} · ➖ ${faInt(neg)}",
                            showSubtitle = true,
                            onClick = { openStudentId = st.id }
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    if (found.isEmpty()) EmptyHint("🔎", "دانش‌آموزی با این نام پیدا نشد")
                }
            }
        }
    }

    if (pdfOpen) GradePdfDialog(data = data, onlySubjectId = null, onDismiss = { pdfOpen = false })

    // ---- ویرایش نام ----
    val rj = renameSubject
    if (rj != null) {
        AlertDialog(
            onDismissRequest = { renameSubject = null },
            title = { Text("ویرایش نام درس") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it.take(60) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = renameText.isNotBlank(),
                    onClick = {
                        val n = renameText.trim()
                        h.update(data.copy(subjects = data.subjects.map { if (it.id == rj.id) it.copy(name = n) else it }))
                        renameSubject = null
                    }
                ) { AliveIcon("💾", size = 22) }
            },
            dismissButton = { TextButton(onClick = { renameSubject = null }) { AliveIcon("✕", size = 18) } }
        )
    }

    // ---- حذف ----
    deleteSubject?.let { su ->
        val undo = LocalUndo.current
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "درس «${su.name}» با ${faInt(su.exams.size)} آزمون و همهٔ نمره‌هایش پاک می‌شود. چند ثانیه فرصت دارید برش گردانید.",
            onConfirm = {
                val before = data
                undo.offer("درس «${su.name}» حذف شد") { h.update(before) }
                h.update(data.copy(subjects = data.subjects.filter { it.id != su.id }, marks = data.marks.filter { it.subjectId != su.id }))
                deleteSubject = null
            },
            onDismiss = { deleteSubject = null }
        )
    }
}
