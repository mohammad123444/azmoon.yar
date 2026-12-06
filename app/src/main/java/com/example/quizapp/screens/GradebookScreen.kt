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

/** دادهٔ دفتر نمرات + ذخیرهٔ خودکار بعد از هر تغییر */
private class GradeHolder(val context: android.content.Context, initial: GradeData) {
    var data by mutableStateOf(initial)
    fun update(d: GradeData) {
        data = d
        GradeStore.save(context, d)
    }
}

@Composable
private fun rememberGrades(): GradeHolder {
    val context = LocalContext.current
    return remember(GradeStore.activeId(context)) { GradeHolder(context, GradeStore.load(context)) }
}

private fun faInt(n: Int): String = GradeFmt.fa(n.toString())

// ======================================================================================
// دفتر نمرات: اول فهرست کلاس‌ها (سال › مدرسه › پایه و شعبه؛ همه اختیاری)، بعد دفتر همان کلاس
// ======================================================================================

@Composable
fun GradebookScreen(onBack: () -> Unit, onOpenSubject: (String) -> Unit) {
    val context = LocalContext.current
    // برگشت از صفحهٔ یک درس: همان کلاس باز می‌ماند؛ ورود تازه از منوی معلم: فهرست کلاس‌ها
    var openId by remember { mutableStateOf<String?>(if (GradeStore.takeReturning(context)) GradeStore.activeId(context) else null) }
    val id = openId
    if (id == null) {
        ClassListPane(onBack = onBack, onOpen = { GradeStore.setActive(context, it); openId = it })
    } else {
        androidx.activity.compose.BackHandler { openId = null }
        val title = GradeStore.classes(context).firstOrNull { it.id == id }?.title() ?: "دفتر نمرات من"
        GradebookLedger(
            classTitle = title,
            onBack = { openId = null },
            onOpenSubject = { GradeStore.setReturning(context, true); onOpenSubject(it) }
        )
    }
}

@Composable
private fun ClassListPane(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    val classes = remember(tick) { GradeStore.classes(context) }
    var addOpen by remember { mutableStateOf(false) }
    var editFor by remember { mutableStateOf<com.example.quizapp.GClass?>(null) }
    var deleteFor by remember { mutableStateOf<com.example.quizapp.GClass?>(null) }
    val years = classes.map { it.year }.distinct().let { l -> l.filter { it.isNotBlank() }.sortedDescending() + l.filter { it.isBlank() } }

    Column(modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        ManageHeader(
            icon = "🎓",
            title = "دفتر نمرات",
            subtitle = "${faInt(classes.size)} کلاس",
            onBack = onBack,
            action = { HeaderActionButton("➕ کلاس") { addOpen = true } }
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "هر کلاس دفتر جدا دارد. سال، مدرسه، پایه و شعبه اختیاری‌اند؛ اگر لازم ندارید همان «دفتر نمرات من» را باز کنید.",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp
        )
        Spacer(Modifier.height(10.dp))
        years.forEach { y ->
            val inYear = classes.filter { it.year == y }
            FoldCard(
                icon = "📅",
                title = if (y.isBlank()) "بدون سال تحصیلی" else "سال تحصیلی ${GradeFmt.fa(y)}",
                startOpen = true
            ) {
                // مدرسه‌ها زیر هم؛ کلاس‌های بدون مدرسه آخر
                val schools = inYear.map { it.school }.distinct().let { l -> l.filter { it.isNotBlank() } + l.filter { it.isBlank() } }
                schools.forEach { sc ->
                    if (schools.size > 1 || sc.isNotBlank()) {
                        Text(
                            if (sc.isBlank()) "بدون مدرسه" else "🏫 $sc",
                            fontWeight = FontWeight.Bold, fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
                        )
                    }
                    inYear.filter { it.school == sc }.forEach { c ->
                        ItemCard(
                            icon = "🏷️",
                            title = c.title(),
                            subtitle = "${faInt(c.data.students.size)} دانش‌آموز · ${faInt(c.data.subjects.size)} درس",
                            showSubtitle = true,
                            onClick = { onOpen(c.id) },
                            trailing = {
                                RowMenu(
                                    listOf(
                                        MenuAction("ویرایش مشخصات", "✏️") { editFor = c },
                                        MenuAction("ساخت کلاس سال بعد (با همین دانش‌آموزان)", "📋") {
                                            val ny = GradeFmt.normalizeDate(c.year + "/01/01")
                                                ?.let { (it.substring(0, 4).toInt() + 1).toString() } ?: ""
                                            val copy = c.data.copy(
                                                students = c.data.students.map { it.copy(id = GradeStore.newId()) },
                                                subjects = c.data.subjects.map { GSubject(GradeStore.newId(), it.name, emptyList()) }
                                            )
                                            GradeStore.addClass(context, ny, c.school, c.grade, c.branch, copy)
                                            tick++
                                            Toast.makeText(context, "کلاس تازه ساخته شد", Toast.LENGTH_SHORT).show()
                                        },
                                        MenuAction("حذف کلاس", "🗑", danger = true) { deleteFor = c }
                                    )
                                )
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }

    if (addOpen) ClassInfoDialog(initial = null, onSave = { y, sc, g, b ->
        GradeStore.addClass(context, y, sc, g, b); tick++; addOpen = false
    }, onDismiss = { addOpen = false })
    editFor?.let { c ->
        ClassInfoDialog(initial = c, onSave = { y, sc, g, b ->
            GradeStore.updateClassInfo(context, c.id, y, sc, g, b); tick++; editFor = null
        }, onDismiss = { editFor = null })
    }
    deleteFor?.let { c ->
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "«${c.title()}» با ${faInt(c.data.students.size)} دانش‌آموز و همهٔ نمره‌هایش پاک می‌شود.",
            onConfirm = { GradeStore.deleteClass(context, c.id); tick++; deleteFor = null },
            onDismiss = { deleteFor = null }
        )
    }
}

/** مشخصات کلاس: همه اختیاری */
@Composable
private fun ClassInfoDialog(
    initial: com.example.quizapp.GClass?,
    onSave: (year: String, school: String, grade: String, branch: String) -> Unit,
    onDismiss: () -> Unit
) {
    var year by remember { mutableStateOf(initial?.year ?: "") }
    var school by remember { mutableStateOf(initial?.school ?: "") }
    var grade by remember { mutableStateOf(initial?.grade ?: "") }
    var branch by remember { mutableStateOf(initial?.branch ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "کلاس تازه" else "ویرایش مشخصات کلاس") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("همهٔ این موارد اختیاری است.", fontSize = 12.sp, color = Color.Gray)
                OutlinedTextField(
                    value = year, onValueChange = { year = it.take(9) },
                    label = { Text("سال تحصیلی (مثل ۱۴۰۵)", fontSize = 12.sp) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = school, onValueChange = { school = it.take(60) },
                    label = { Text("مدرسه", fontSize = 12.sp) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = grade, onValueChange = { grade = it.take(40) },
                    label = { Text("پایه / کلاس (مثل هفتم)", fontSize = 12.sp) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = branch, onValueChange = { branch = it.take(20) },
                    label = { Text("شعبه (مثل ۲ یا ب)", fontSize = 12.sp) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(ExamSearchNormalize(year), school, grade, branch) }) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

private fun ExamSearchNormalize(t: String): String = com.example.quizapp.ExamSearch.normalize(t).trim()

// ======================================================================================
// صفحهٔ اصلی دفتر نمرات: دروس و دانش‌آموزان
// ======================================================================================

@Composable
private fun GradebookLedger(classTitle: String, onBack: () -> Unit, onOpenSubject: (String) -> Unit) {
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
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp)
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
                    ) { Text(label, fontSize = 15.sp) }
                } else {
                    OutlinedButton(onClick = { tab = t }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text(label, fontSize = 15.sp)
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
                label = { Text(if (tab == 0) "نام درس (مثلاً ریاضی)" else "نام دانش‌آموز", fontSize = 12.sp) },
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
            ) { Text("افزودن", fontSize = 14.sp) }
        }
        if (tab == 1) {
            TextButton(onClick = { bulkOpen = true }) { Text("📋 افزودن چند نام یکجا", fontSize = 13.sp) }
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
                }) { Text("افزودن") }
            },
            dismissButton = { TextButton(onClick = { bulkOpen = false }) { Text("انصراف") } }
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
                ) { Text("ذخیره") }
            },
            dismissButton = { TextButton(onClick = { renameStudent = null; renameSubject = null }) { Text("انصراف") } }
        )
    }

    // ---- حذف ----
    deleteStudent?.let { st ->
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "«${st.name}» و همهٔ نمره‌هایش پاک می‌شود.",
            onConfirm = {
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
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "درس «${su.name}» با ${faInt(su.exams.size)} آزمون و همهٔ نمره‌هایش پاک می‌شود.",
            onConfirm = {
                h.update(data.copy(subjects = data.subjects.filter { it.id != su.id }))
                deleteSubject = null
            },
            onDismiss = { deleteSubject = null }
        )
    }
}

// ======================================================================================
// جدول نمره‌های یک درس
// ======================================================================================

private val NAME_W = 118.dp
private val AVG_W = 64.dp
private val EXAM_W = 88.dp

@Composable
fun SubjectGradesScreen(subjectId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val h = rememberGrades()
    val data = h.data
    val subject = data.subjects.firstOrNull { it.id == subjectId }
    if (subject == null) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            TextButton(onClick = onBack) { Text("→ بازگشت") }
            Text("این درس پیدا نشد.", color = Color.Gray)
        }
        return
    }
    // آزمون‌ها بر اساس تاریخ مرتب نمایش داده می‌شوند (قدیمی ← جدید)
    val exams = subject.exams.sortedBy { it.date }
    var examDialog by remember { mutableStateOf<GExam?>(null) }   // ویرایش (تاریخ/عنوان/سقف)
    var newExamOpen by remember { mutableStateOf(false) }
    var pdfOpen by remember { mutableStateOf(false) }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) } // صفحهٔ جزئیات یک آزمون
    val detailExam = subject.exams.firstOrNull { it.id == detailId }
    androidx.activity.compose.BackHandler(enabled = detailExam != null) { detailId = null }
    var bulkFor by remember { mutableStateOf<GExam?>(null) }      // ثبت نمرهٔ همه
    var cell by remember { mutableStateOf<Pair<GExam, GStudent>?>(null) }
    var deleteExam by remember { mutableStateOf<GExam?>(null) }
    val hScroll = rememberScrollState()

    fun updateSubject(s: GSubject) = h.update(data.copy(subjects = data.subjects.map { if (it.id == s.id) s else it }))

    if (detailExam != null) ExamDetailPage(
        subjectName = subject.name,
        exam = detailExam,
        students = data.students,
        onBack = { detailId = null },
        onRegister = { bulkFor = detailExam },
        onEdit = { examDialog = detailExam },
        onDelete = { deleteExam = detailExam }
    ) else Column(modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        ManageHeader(
            icon = "📘",
            title = subject.name,
            crumb = "دفتر نمرات",
            subtitle = "${faInt(exams.size)} آزمون · ${faInt(data.students.size)} دانش‌آموز",
            onBack = onBack,
            action = { HeaderActionButton("➕ آزمون") { newExamOpen = true } }
        )
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = { pdfOpen = true },
            enabled = data.students.isNotEmpty() && exams.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
        ) { Text("📄 خروجی PDF این درس") }
        Spacer(Modifier.height(10.dp))

        if (data.students.isEmpty()) {
            EmptyHint("🧑‍🎓", "دانش‌آموزی نیست")
        } else if (exams.isEmpty()) {
            EmptyHint("📝", "هنوز آزمونی ثبت نشده.\nبا «➕ آزمون» تاریخ آزمون را بنویسید و نمره‌ها را وارد کنید.")
        } else {

            // ردیف عنوان ستون‌ها: تاریخ (بالا)، بالاترین و پایین‌ترین نمره
            Row(verticalAlignment = Alignment.Top) {
                HeaderCell("دانش‌آموز", NAME_W)
                HeaderCell("میانگین", AVG_W, accent = true)
                Row(modifier = Modifier.horizontalScroll(hScroll)) {
                    exams.forEach { e ->
                        Column(
                            modifier = Modifier
                                .width(EXAM_W)
                                .padding(1.dp)
                                .background(GreenLight, MaterialTheme.shapes.small)
                                .clickable { detailId = e.id }
                                .padding(vertical = 14.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // فقط تاریخ؛ با لمس آن، صفحهٔ جزئیات آزمون باز می‌شود
                            Text(GradeFmt.showDate(e.date), fontWeight = FontWeight.Bold, fontSize = 12.sp, color = GreenDark, maxLines = 1)
                        }
                    }
                }
            }

            // ردیف دانش‌آموزان
            data.students.forEach { st ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    BodyCell(st.name, NAME_W, left = true)
                    BodyCell(GradeFmt.score(GradeStore.average(subject, st.id)), AVG_W, bold = true, accent = true)
                    Row(modifier = Modifier.horizontalScroll(hScroll)) {
                        exams.forEach { e ->
                            val sc = e.scores[st.id]
                            BodyCell(
                                GradeFmt.score(sc), EXAM_W,
                                dim = sc == null,
                                onClick = { cell = e to st }
                            )
                        }
                    }
                }
            }

            // ردیف میانگین کلاس
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                BodyCell("میانگین کلاس", NAME_W, bold = true, left = true)
                val avgs = data.students.mapNotNull { GradeStore.average(subject, it.id) }
                BodyCell(GradeFmt.score(if (avgs.isEmpty()) null else GradeStore.round2(avgs.average())), AVG_W, bold = true, accent = true)
                Row(modifier = Modifier.horizontalScroll(hScroll)) {
                    exams.forEach { e -> BodyCell(GradeFmt.score(GradeStore.examAverage(e)), EXAM_W, bold = true) }
                }
            }
        }
    }

    if (pdfOpen) GradePdfDialog(data = data, onlySubjectId = subject.id, onDismiss = { pdfOpen = false })

    // ---- آزمون تازه / ویرایش آزمون ----
    if (newExamOpen) {
        ExamInfoDialog(
            initial = null,
            onSave = { date, title, max ->
                val ne = GExam(GradeStore.newId(), date, title, max, emptyMap())
                updateSubject(subject.copy(exams = subject.exams + ne))
                newExamOpen = false
                bulkFor = ne // بلافاصله نمره‌ها را وارد می‌کنیم
            },
            onDismiss = { newExamOpen = false }
        )
    }
    examDialog?.let { cur ->
        ExamInfoDialog(
            initial = cur,
            onSave = { date, title, max ->
                // نمره‌ها روی مبنای ۲۰ ذخیره‌اند؛ تغییر سقف فقط شیوهٔ نوشتن/خواندنِ نمره را عوض می‌کند
                updateSubject(subject.copy(exams = subject.exams.map { if (it.id == cur.id) it.copy(date = date, title = title, max = max) else it }))
                examDialog = null
            },
            onDismiss = { examDialog = null }
        )
    }

    deleteExam?.let { e ->
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "آزمون ${GradeFmt.showDate(e.date)} و نمره‌هایش پاک می‌شود.",
            onConfirm = { updateSubject(subject.copy(exams = subject.exams.filter { it.id != e.id })); deleteExam = null; detailId = null },
            onDismiss = { deleteExam = null }
        )
    }

    // ---- ثبت نمرهٔ همه ----
    bulkFor?.let { e0 ->
        val e = subject.exams.firstOrNull { it.id == e0.id } ?: e0
        val texts = remember(e.id) {
            mutableStateMapOf<String, String>().apply {
                data.students.forEach { st -> put(st.id, e.scores[st.id]?.let { GradeFmt.fa(com.example.quizapp.ResultLogic.scoreText(GradeStore.fromBase20(it, e.max))) } ?: "") }
            }
        }
        AlertDialog(
            onDismissRequest = { bulkFor = null },
            title = { Text("نمره‌ها — ${GradeFmt.showDate(e.date)}" + if (e.title.isNotBlank()) " ${e.title}" else "") },
            text = {
                Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Text("نمره از ${GradeFmt.score(e.max)}", color = Color.Gray, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    data.students.forEach { st ->
                        val v = texts[st.id].orEmpty()
                        val bad = v.isNotBlank() && GradeFmt.parseScore(v, e.max) == null
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                            Text(st.name, modifier = Modifier.weight(1f), fontSize = 14.sp)
                            OutlinedTextField(
                                value = v,
                                onValueChange = { texts[st.id] = it.take(7) },
                                singleLine = true,
                                isError = bad,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, textAlign = TextAlign.Center),
                                modifier = Modifier.width(92.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val out = HashMap<String, Double>()
                    var invalid = 0
                    data.students.forEach { st ->
                        val t = texts[st.id].orEmpty().trim()
                        if (t.isNotEmpty()) {
                            val d = GradeFmt.parseScore(t, e.max)
                            if (d == null) invalid++ else out[st.id] = GradeStore.toBase20(d, e.max)
                        }
                    }
                    if (invalid > 0) {
                        Toast.makeText(context, "${faInt(invalid)} نمره درست نیست (۰ تا ${GradeFmt.score(e.max)})", Toast.LENGTH_LONG).show()
                    } else {
                        updateSubject(subject.copy(exams = subject.exams.map { if (it.id == e.id) it.copy(scores = out) else it }))
                        bulkFor = null
                    }
                }) { Text("ذخیره") }
            },
            dismissButton = { TextButton(onClick = { bulkFor = null }) { Text("انصراف") } }
        )
    }

    // ---- نمرهٔ یک دانش‌آموز ----
    cell?.let { (e, st) ->
        var t by remember(e.id, st.id) { mutableStateOf(e.scores[st.id]?.let { GradeFmt.fa(com.example.quizapp.ResultLogic.scoreText(GradeStore.fromBase20(it, e.max))) } ?: "") }
        AlertDialog(
            onDismissRequest = { cell = null },
            title = { Text(st.name) },
            text = {
                Column {
                    Text("آزمون ${GradeFmt.showDate(e.date)} · نمره از ${GradeFmt.score(e.max)}" + (if (e.max != 20.0) " (در دفتر روی ۲۰ ذخیره می‌شود)" else ""), color = Color.Gray, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = t,
                        onValueChange = { t = it.take(7) },
                        singleLine = true,
                        isError = t.isNotBlank() && GradeFmt.parseScore(t, e.max) == null,
                        label = { Text("نمره (خالی = بدون نمره)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val s = t.trim()
                    val d = if (s.isEmpty()) null else GradeFmt.parseScore(s, e.max)
                    if (s.isNotEmpty() && d == null) {
                        Toast.makeText(context, "نمره باید بین ۰ و ${GradeFmt.score(e.max)} باشد", Toast.LENGTH_SHORT).show()
                    } else {
                        updateSubject(
                            subject.copy(exams = subject.exams.map {
                                if (it.id == e.id) it.copy(scores = if (d == null) it.scores - st.id else it.scores + (st.id to GradeStore.toBase20(d, e.max))) else it
                            })
                        )
                        cell = null
                    }
                }) { Text("ذخیره") }
            },
            dismissButton = { TextButton(onClick = { cell = null }) { Text("انصراف") } }
        )
    }
}

// ---- صفحهٔ جزئیات یک آزمون ----

@Composable
private fun StatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

/** تاریخ، نام، نمره از، کمترین/بیشترین/میانگین و فهرست نمرهٔ دانش‌آموزان یک آزمون */
@Composable
private fun ExamDetailPage(
    subjectName: String,
    exam: GExam,
    students: List<GStudent>,
    onBack: () -> Unit,
    onRegister: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val scored = students.mapNotNull { st -> exam.scores[st.id]?.let { st to it } }.sortedByDescending { it.second }
    val missing = students.size - scored.size
    val hi = scored.firstOrNull()
    val lo = scored.lastOrNull()
    val avg = GradeStore.examAverage(exam)
    val pass = scored.count { it.second >= 10.0 }
    Column(modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        ManageHeader(
            icon = "📝",
            title = "جزئیات آزمون",
            crumb = subjectName,
            subtitle = GradeFmt.showDate(exam.date),
            onBack = onBack
        )
        Spacer(Modifier.height(10.dp))
        androidx.compose.material3.Card(
            modifier = Modifier.fillMaxWidth(),
            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                StatRow("تاریخ آزمون", GradeFmt.showDate(exam.date))
                StatRow("نام آزمون", exam.title.ifBlank { "—" })
                StatRow("نمره از", GradeFmt.score(exam.max))
                StatRow("دانش‌آموزان دارای نمره", "${faInt(scored.size)} از ${faInt(students.size)}")
                if (missing > 0) StatRow("بدون نمره", faInt(missing))
                Spacer(Modifier.height(4.dp))
                StatRow("بیشترین نمره", if (hi != null) "${GradeFmt.score(hi.second)}  (${hi.first.name})" else "—")
                StatRow("کمترین نمره", if (lo != null) "${GradeFmt.score(lo.second)}  (${lo.first.name})" else "—")
                StatRow("میانگین نمره", GradeFmt.score(avg))
                if (scored.isNotEmpty()) {
                    StatRow("نمرهٔ ۱۰ و بالاتر", "${faInt(pass)} نفر")
                    StatRow("زیر ۱۰", "${faInt(scored.size - pass)} نفر")
                }
                Text(
                    "همهٔ نمره‌ها روی مبنای ۲۰ حساب شده‌اند" + (if (exam.max != 20.0) " (آزمون از ${GradeFmt.score(exam.max)} بوده است)." else "."),
                    fontSize = 12.sp, color = Color.Gray, modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onRegister,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
        ) { Text("📝 ثبت نمرهٔ همهٔ دانش‌آموزان") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onEdit, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
            Text("✏️ ویرایش تاریخ، عنوان و سقف نمره")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onDelete, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
            Text("🗑 حذف این آزمون", color = com.example.quizapp.ui.theme.Danger)
        }
        if (scored.isNotEmpty()) {
            SectionLabel("نمرهٔ دانش‌آموزان", scored.size)
            scored.forEach { (st, v) ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(st.name, modifier = Modifier.weight(1f), fontSize = 14.sp)
                    Text(GradeFmt.score(v), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}

// ---- اجزای جدول ----

@Composable
private fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp, accent: Boolean = false) {
    Box(
        modifier = Modifier
            .width(width)
            .padding(1.dp)
            .background(if (accent) GreenPrimary else Color(0xFF455A64), MaterialTheme.shapes.small)
            .padding(vertical = 14.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
}

@Composable
private fun BodyCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    bold: Boolean = false,
    accent: Boolean = false,
    dim: Boolean = false,
    left: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val bg = when {
        accent -> Color(0xFFFFE082)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Box(
        modifier = Modifier
            .width(width)
            .heightIn(min = 44.dp)
            .padding(1.dp)
            .background(bg, MaterialTheme.shapes.small)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = if (left) Alignment.CenterStart else Alignment.Center
    ) {
        Text(
            text,
            fontSize = 13.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (dim) Color.Gray else if (accent) Color(0xFF1A1A1A) else MaterialTheme.colorScheme.onSurface,
            maxLines = 2
        )
    }
}

/** تاریخ، عنوان (اختیاری) و سقف نمرهٔ یک آزمون */
@Composable
private fun ExamInfoDialog(
    initial: GExam?,
    onSave: (date: String, title: String, max: Double) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var date by remember { mutableStateOf(GradeFmt.showDate(initial?.date ?: GradeFmt.today())) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var max by remember { mutableStateOf(GradeFmt.score(initial?.max ?: 20.0)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "آزمون تازه" else "ویرایش آزمون") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it.take(10) },
                    label = { Text("تاریخ آزمون (مثل ۱۴۰۵/۰۹/۱۳)", fontSize = 12.sp) },
                    singleLine = true,
                    isError = GradeFmt.normalizeDate(date) == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(20) },
                    label = { Text("عنوان (اختیاری؛ مثل میان‌ترم)", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = max,
                    onValueChange = { max = it.take(6) },
                    label = { Text("نمره از", fontSize = 12.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val d = GradeFmt.normalizeDate(date)
                val m = GradeFmt.parseScore(max, 1000.0)
                if (d == null) Toast.makeText(context, "تاریخ را مثل ۱۴۰۵/۰۹/۱۳ بنویسید", Toast.LENGTH_SHORT).show()
                else if (m == null || m <= 0.0) Toast.makeText(context, "سقف نمره درست نیست", Toast.LENGTH_SHORT).show()
                else onSave(d, title.trim(), m)
            }) { Text("ذخیره") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}


/** خروجی PDF دفتر نمرات: «همهٔ دروس + خلاصهٔ میانگین» یا فقط یک درس؛ بعد از ساخت، برگهٔ اشتراک‌گذاری باز می‌شود */
@Composable
private fun GradePdfDialog(data: GradeData, onlySubjectId: String?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var scopeSubject by remember { mutableStateOf(onlySubjectId) } // null = همه
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("📄 خروجی PDF دفتر نمرات") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                if (onlySubjectId == null) {
                    Text("چه چیزی در PDF بیاید؟", color = Color.Gray, fontSize = 13.sp)
                    listOf<Pair<String?, String>>(null to "همهٔ دروس + خلاصهٔ میانگین دانش‌آموزان").plus(
                        data.subjects.filter { it.exams.isNotEmpty() }.map { it.id to "فقط درس ${it.name}" }
                    ).forEach { (id, label) ->
                        if (scopeSubject == id) {
                            Button(onClick = { scopeSubject = id }, modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)) { Text(label, fontSize = 14.sp) }
                        } else {
                            OutlinedButton(onClick = { scopeSubject = id }, modifier = Modifier.fillMaxWidth()) { Text(label, fontSize = 14.sp) }
                        }
                    }
                } else {
                    Text("جدول این درس", fontSize = 14.sp)
                }
                if (busy) Text("در حال ساخت PDF...", color = GreenDark, fontSize = 13.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    try {
                        val f = withContext(Dispatchers.IO) { com.example.quizapp.GradebookPrint.render(context, data, scopeSubject) }
                        shareFile(context, f, "application/pdf", "دفتر نمرات", "دفتر نمرات")
                        onDismiss()
                    } catch (e: Exception) {
                        Toast.makeText(context, "ساخت PDF انجام نشد", Toast.LENGTH_SHORT).show()
                        busy = false
                    }
                }
            }) { Text("ساخت و ارسال PDF") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("انصراف") } }
    )
}
