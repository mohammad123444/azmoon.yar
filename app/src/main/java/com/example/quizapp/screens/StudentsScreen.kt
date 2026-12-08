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
import androidx.compose.runtime.key
import com.example.quizapp.ExamSearch
import com.example.quizapp.Insights
import com.example.quizapp.GMark
import com.example.quizapp.ReportCardPrint
import com.example.quizapp.ResultStore
import com.example.quizapp.StudentNames


// ======================================================================================
// «دانش‌آموزان» در منوی معلم: ثبت‌نامِ دانش‌آموز تازه، ویرایش مشخصات و حذف (برای کلاس انتخاب‌شده)
// ======================================================================================

@Composable
fun StudentsScreen(onBack: () -> Unit, onOpenSubject: (String) -> Unit = {}) {
    val context = LocalContext.current
    var classKey by remember { mutableStateOf(GradeStore.activeId(context)) }
    val classes = remember(classKey) { GradeStore.classes(context) }
    val h = rememberGrades()
    val data = h.data
    var newName by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var bulkOpen by remember { mutableStateOf(false) }
    var renameStudent by remember { mutableStateOf<GStudent?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteStudent by remember { mutableStateOf<GStudent?>(null) }
    val cls = classes.firstOrNull { it.id == classKey } ?: classes.first()
    var openStudentId by rememberSaveable { mutableStateOf("") }
    // درسِ «ثبت سریع»: مثبت و منفیِ دکمه‌های کنار نام برای همین درس ثبت می‌شود
    var quickSubject by rememberSaveable { mutableStateOf("") }
    val quickId = if (data.subjects.any { it.id == quickSubject }) quickSubject else data.subjects.firstOrNull()?.id ?: ""
    val quickUndo = LocalUndo.current
    fun quickMark(st: GStudent, positive: Boolean) {
        if (quickId.isEmpty()) return
        val before = data
        val m = GMark(GradeStore.newId(), st.id, quickId, positive, GradeFmt.today(), "")
        h.update(data.copy(marks = data.marks + m))
        val sj = data.subjects.firstOrNull { it.id == quickId }?.name.orEmpty()
        quickUndo.offer("${if (positive) "مثبت" else "منفی"} برای «${st.name}» (${sj}) ثبت شد") { h.update(before) }
    }

    // جای اسکرولِ فهرست: بعد از بستن پرونده، فهرست همان‌جا که بود می‌ماند (نه بالای صفحه)
    val listScroll = androidx.compose.foundation.rememberScrollState()

    // پروندهٔ دانش‌آموز (نمره‌ها، مثبت و منفی، کارنامه) همان صفحه‌ای است که در «دفتر نمرات ← 🔎 دانش‌آموز» باز می‌شود
    val openSt = data.students.firstOrNull { it.id == openStudentId }
    if (openSt != null) {
        androidx.activity.compose.BackHandler { openStudentId = "" }
        Column(
            modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Ds.spaceLg)
        ) {
            StudentFile(h = h, student = openSt, onClose = { openStudentId = "" }, onOpenSubject = onOpenSubject)
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(listScroll).padding(Ds.spaceLg)
    ) {
        ManageHeader(
            icon = "🧑‍🎓",
            title = "دانش‌آموزان",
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

        // ثبت‌نامِ دانش‌آموز تازه
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it.take(60) },
                label = { Text("نام دانش‌آموز تازه", fontSize = Ds.fsCaption) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    val name = newName.trim()
                    if (name.isNotEmpty()) {
                        if (data.students.any { GradeStore.nameKey(it.name) == GradeStore.nameKey(name) }) {
                            Toast.makeText(context, "این نام قبلاً هست", Toast.LENGTH_SHORT).show()
                        } else {
                            val before = data
                            h.update(data.copy(students = data.students + GStudent(GradeStore.newId(), StudentNames.cleanLine(name))))
                            quickUndo.offer("«${StudentNames.cleanLine(name)}» اضافه شد") { h.update(before) }
                            newName = ""
                        }
                    }
                },
                enabled = newName.isNotBlank(),
                modifier = Modifier.heightIn(min = 56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
            ) { AliveIcon("➕", size = 20) }
        }
        OutlinedButton(
            onClick = { bulkOpen = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
        ) { Text("وارد کردن گروهی") }
        Spacer(Modifier.height(Ds.spaceMd))

        if (data.students.isEmpty()) {
            EmptyHint("🧑‍🎓", "هنوز دانش‌آموزی ننوشته‌اید.\nنام را بنویسید یا چند نام را یکجا بچسبانید.")
        } else {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(60) },
                label = { Text("🔎 جست‌وجوی دانش‌آموز") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            val q = ExamSearch.normalize(query).trim()
            val shown = data.students.filter { q.isEmpty() || ExamSearch.normalize(it.name).contains(q) }
            if (data.subjects.isNotEmpty()) {
                Spacer(Modifier.height(Ds.spaceSm))
                Text("ثبت سریع مثبت و منفی برای درس:", fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                ) {
                    data.subjects.forEach { sj -> ChoicePill(sj.name, sj.id == quickId) { quickSubject = sj.id } }
                }
            }
            SectionLabel("دانش‌آموزان", shown.size)
            PagedForEach(shown, "students") { _, st ->
                val (pos, neg) = GradeStore.markCounts(data, st.id)
                ItemCard(
                    icon = "🧑‍🎓",
                    title = st.name,
                    subtitle = if (pos + neg == 0) null else "➕ ${faInt(pos)} مثبت · ➖ ${faInt(neg)} منفی",
                    showSubtitle = pos + neg > 0,
                    onClick = { openStudentId = st.id },
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (quickId.isNotEmpty()) {
                                IconAction("➕", "ثبت مثبت", { quickMark(st, true) }, size = 36.dp, iconSize = 16)
                                IconAction("➖", "ثبت منفی", { quickMark(st, false) }, size = 36.dp, iconSize = 16)
                            }
                        RowMenu(
                            listOf(
                                MenuAction("پروندهٔ دانش‌آموز", "📂") { openStudentId = st.id },
                                MenuAction("ویرایش نام", "✏️") { renameStudent = st; renameText = st.name },
                                MenuAction("حذف دانش‌آموز", "🗑", danger = true) { deleteStudent = st }
                            )
                        )
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
            }
            if (shown.isEmpty()) EmptyHint("🔎", "دانش‌آموزی پیدا نشد")
        }
        Spacer(Modifier.height(Ds.spaceXl))
    }

    if (bulkOpen) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { bulkOpen = false },
            title = { Text("افزودن چند دانش‌آموز") },
            text = {
                val parsed = remember(text, data.students) { StudentNames.parse(text, data.students) }
                Column {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("هر نام در یک خط (از اکسل یا واتساپ هم می‌شود چسباند)") },
                        minLines = 5,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (parsed.rows.isNotEmpty()) {
                        Spacer(Modifier.height(Ds.spaceSm))
                        Text(
                            "${faInt(parsed.fresh.size)} نام تازه" +
                                if (parsed.duplicates > 0) " · ${faInt(parsed.duplicates)} تکراری (اضافه نمی‌شود)" else "",
                            fontSize = Ds.fsSmall, fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Column(modifier = Modifier.fillMaxWidth().heightIn(max = 160.dp).verticalScroll(rememberScrollState())) {
                            parsed.rows.forEachIndexed { i, r ->
                                Text(
                                    (if (r.duplicate) "⚠ " else "✓ ") + faInt(i + 1) + ". " + r.name,
                                    fontSize = Ds.fsCaption,
                                    color = if (r.duplicate) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                val parsedNow = StudentNames.parse(text, data.students)
                TextButton(enabled = parsedNow.fresh.isNotEmpty(), onClick = {
                    val names = parsedNow.fresh
                    if (names.isNotEmpty()) {
                        val before = data
                        h.update(data.copy(students = data.students + names.map { GStudent(GradeStore.newId(), it) }))
                        quickUndo.offer("${faInt(names.size)} دانش‌آموز اضافه شد") { h.update(before) }
                    }
                    bulkOpen = false
                }) {
                    Text(
                        if (parsedNow.fresh.isEmpty()) "ثبت" else "ثبت ${faInt(parsedNow.fresh.size)} نفر",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = { TextButton(onClick = { bulkOpen = false }) { Text("لغو") } }
        )
    }

    renameStudent?.let { rs ->
        AlertDialog(
            onDismissRequest = { renameStudent = null },
            title = { Text("ویرایش نام دانش‌آموز") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it.take(60) },
                    label = { Text("نام و نام خانوادگی", fontSize = Ds.fsCaption) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = renameText.isNotBlank(),
                    onClick = {
                        val n = renameText.trim()
                        h.update(data.copy(students = data.students.map { if (it.id == rs.id) it.copy(name = n) else it }))
                        // نتیجه‌های تأییدشده با همان دانش‌آموز هم نام تازه را نشان بدهند
                        ResultStore.renameStudentInRefs(context, cls.id, rs.id, n)
                        renameStudent = null
                    }
                ) { Text("ثبت", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { renameStudent = null }) { Text("لغو") } }
        )
    }

    deleteStudent?.let { st ->
        val undo = LocalUndo.current
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "«${st.name}» و همهٔ نمره‌ها و مثبت و منفی‌هایش پاک می‌شود. چند ثانیه فرصت دارید برش گردانید.",
            onConfirm = {
                val before = data
                undo.offer("«${st.name}» حذف شد") { h.update(before) }
                h.update(
                    data.copy(
                        students = data.students.filter { it.id != st.id },
                        subjects = data.subjects.map { s ->
                            s.copy(exams = s.exams.map { e -> e.copy(scores = e.scores - st.id) })
                        },
                        marks = data.marks.filter { it.studentId != st.id }
                    )
                )
                deleteStudent = null
            },
            onDismiss = { deleteStudent = null }
        )
    }
}
