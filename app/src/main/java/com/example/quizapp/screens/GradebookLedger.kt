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
    var tab by rememberSaveable { mutableStateOf(0) } // ۰ دروس، ۱ دانش‌آموزان
    var newName by rememberSaveable { mutableStateOf("") }
    var bulkOpen by remember { mutableStateOf(false) }
    var pdfOpen by remember { mutableStateOf(false) }
    var renameStudent by remember { mutableStateOf<GStudent?>(null) }
    var renameSubject by remember { mutableStateOf<GSubject?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteStudent by remember { mutableStateOf<GStudent?>(null) }
    var deleteSubject by remember { mutableStateOf<GSubject?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Ds.spaceLg)
    ) {
        ManageHeader(
            icon = "🎓",
            title = "دفتر نمرات",
            crumb = "$classTitle · ${faInt(data.students.size)} دانش‌آموز · ${faInt(data.subjects.size)} درس",
            onBack = onBack
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(0 to "📝 نمرات", 1 to "🧑‍🎓 دانش‌آموزان").forEach { (t, label) ->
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

        // افزودن
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it.take(60) },
                label = { Text(if (tab == 0) "نام درس (مثلاً ریاضی)" else "نام دانش‌آموز", fontSize = Ds.fsCaption) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    val name = newName.trim()
                    if (name.isNotEmpty()) {
                        if (tab == 0) {
                            if (data.subjects.any { it.name == name }) {
                                Toast.makeText(context, "این درس قبلاً هست", Toast.LENGTH_SHORT).show()
                            } else {
                                h.update(data.copy(subjects = data.subjects + GSubject(GradeStore.newId(), name, emptyList())))
                                newName = ""
                            }
                        } else {
                            if (data.students.any { it.name == name }) {
                                Toast.makeText(context, "این نام قبلاً هست", Toast.LENGTH_SHORT).show()
                            } else {
                                h.update(data.copy(students = data.students + GStudent(GradeStore.newId(), name)))
                                newName = ""
                            }
                        }
                    }
                },
                enabled = newName.isNotBlank(),
                modifier = Modifier.heightIn(min = 56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
            ) { AliveIcon("➕", size = 20) }
        }
        if (tab == 1) {
            OutlinedButton(
                onClick = { bulkOpen = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
            ) { Text("وارد کردن گروهی") }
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
            SectionLabel("دانش‌آموزان", data.students.size)
            if (data.students.isEmpty()) EmptyHint("🧑‍🎓", "هنوز دانش‌آموزی ننوشته‌اید.\nنام را بنویسید یا چند نام را یکجا بچسبانید.")
            data.students.forEach { st ->
                val ov = GradeStore.overall(data, st.id)
                ItemCard(
                    icon = "🧑‍🎓",
                    title = st.name,
                    subtitle = if (ov != null) "میانگین همهٔ درس‌ها: ${GradeFmt.score(ov)}" else "نمره‌ای ثبت نشده",
                    showSubtitle = true,
                    onClick = { renameStudent = st; renameText = st.name },
                    trailing = {
                        RowMenu(
                            listOf(
                                MenuAction("ویرایش نام", "✏️") { renameStudent = st; renameText = st.name },
                                MenuAction("حذف دانش‌آموز", "🗑", danger = true) { deleteStudent = st }
                            )
                        )
                    }
                )
            }
        }
    }

    if (pdfOpen) GradePdfDialog(data = data, onlySubjectId = null, onDismiss = { pdfOpen = false })

    // ---- افزودن گروهی ----
    if (bulkOpen) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { bulkOpen = false },
            title = { Text("افزودن چند دانش‌آموز") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("هر نام در یک خط") },
                    minLines = 6,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val names = text.lines().map { it.trim().take(60) }.filter { it.isNotEmpty() }.distinct()
                        .filter { n -> data.students.none { it.name == n } }
                    if (names.isNotEmpty()) {
                        h.update(data.copy(students = data.students + names.map { GStudent(GradeStore.newId(), it) }))
                        Toast.makeText(context, "${faInt(names.size)} دانش‌آموز اضافه شد", Toast.LENGTH_SHORT).show()
                    }
                    bulkOpen = false
                }) { AliveIcon("➕", size = 20) }
            },
            dismissButton = { TextButton(onClick = { bulkOpen = false }) { AliveIcon("✕", size = 18) } }
        )
    }

    // ---- ویرایش نام ----
    val rs = renameStudent
    val rj = renameSubject
    if (rs != null || rj != null) {
        AlertDialog(
            onDismissRequest = { renameStudent = null; renameSubject = null },
            title = { Text(if (rs != null) "ویرایش نام دانش‌آموز" else "ویرایش نام درس") },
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
                        if (rs != null) h.update(data.copy(students = data.students.map { if (it.id == rs.id) it.copy(name = n) else it }))
                        if (rj != null) h.update(data.copy(subjects = data.subjects.map { if (it.id == rj.id) it.copy(name = n) else it }))
                        renameStudent = null
                        renameSubject = null
                    }
                ) { AliveIcon("💾", size = 22) }
            },
            dismissButton = { TextButton(onClick = { renameStudent = null; renameSubject = null }) { AliveIcon("✕", size = 18) } }
        )
    }

    // ---- حذف ----
    deleteStudent?.let { st ->
        val undo = LocalUndo.current
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "«${st.name}» و همهٔ نمره‌هایش پاک می‌شود. چند ثانیه فرصت دارید برش گردانید.",
            onConfirm = {
                val before = data
                undo.offer("«${st.name}» حذف شد") { h.update(before) }
                h.update(
                    data.copy(
                        students = data.students.filter { it.id != st.id },
                        subjects = data.subjects.map { s ->
                            s.copy(exams = s.exams.map { e -> e.copy(scores = e.scores - st.id) })
                        }
                    )
                )
                deleteStudent = null
            },
            onDismiss = { deleteStudent = null }
        )
    }
    deleteSubject?.let { su ->
        val undo = LocalUndo.current
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "درس «${su.name}» با ${faInt(su.exams.size)} آزمون و همهٔ نمره‌هایش پاک می‌شود. چند ثانیه فرصت دارید برش گردانید.",
            onConfirm = {
                val before = data
                undo.offer("درس «${su.name}» حذف شد") { h.update(before) }
                h.update(data.copy(subjects = data.subjects.filter { it.id != su.id }))
                deleteSubject = null
            },
            onDismiss = { deleteSubject = null }
        )
    }
}
