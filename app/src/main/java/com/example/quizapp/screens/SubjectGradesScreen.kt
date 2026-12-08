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
        Column(modifier = Modifier.fillMaxSize().padding(Ds.spaceLg)) {
            IconAction("→", "بازگشت", onBack, tone = IconTone.PLAIN, size = 40.dp, iconSize = 20)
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
    ) else Column(modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Ds.spaceLg)) {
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
            EmptyHint("🧑‍🎓", "دانش‌آموزی نیست\nدانش‌آموزان را در «دفتر نمرات» به کلاس اضافه کنید.")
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
                                .padding(vertical = Ds.spaceMd, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // فقط تاریخ؛ با لمس آن، صفحهٔ جزئیات آزمون باز می‌شود
                            Text(GradeFmt.showDate(e.date), fontWeight = FontWeight.Bold, fontSize = Ds.fsCaption, color = GreenDark, maxLines = 1)
                        }
                    }
                }
            }

            // ردیف دانش‌آموزان
            PagedForEach(data.students, "graderows") { _, st ->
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
        val undo = LocalUndo.current
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "آزمون ${GradeFmt.showDate(e.date)} و نمره‌هایش پاک می‌شود. چند ثانیه فرصت دارید برش گردانید.",
            onConfirm = {
                val old = subject
                undo.offer("آزمون ${GradeFmt.showDate(e.date)} پاک شد") { updateSubject(old) }
                updateSubject(subject.copy(exams = subject.exams.filter { it.id != e.id })); deleteExam = null; detailId = null
            },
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
                    Text("نمره از ${GradeFmt.score(e.max)}", color = Color.Gray, fontSize = Ds.fsCaption)
                    Spacer(Modifier.height(6.dp))
                    data.students.forEach { st ->
                        val v = texts[st.id].orEmpty()
                        val bad = v.isNotBlank() && GradeFmt.parseScore(v, e.max) == null
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                            Text(st.name, modifier = Modifier.weight(1f), fontSize = Ds.fsBody)
                            OutlinedTextField(
                                value = v,
                                onValueChange = { texts[st.id] = it.take(7) },
                                singleLine = true,
                                isError = bad,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = Ds.fsBody, textAlign = TextAlign.Center),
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
                }) { AliveIcon("💾", size = 22) }
            },
            dismissButton = { TextButton(onClick = { bulkFor = null }) { AliveIcon("✕", size = 18) } }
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
                    Text("آزمون ${GradeFmt.showDate(e.date)} · نمره از ${GradeFmt.score(e.max)}" + (if (e.max != 20.0) " (در دفتر روی ۲۰ ذخیره می‌شود)" else ""), color = Color.Gray, fontSize = Ds.fsSmall)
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
                }) { AliveIcon("💾", size = 22) }
            },
            dismissButton = { TextButton(onClick = { cell = null }) { AliveIcon("✕", size = 18) } }
        )
    }
}

// ---- صفحهٔ جزئیات یک آزمون ----

@Composable
private fun StatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), fontSize = Ds.fsBody, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = Ds.fsBody, fontWeight = FontWeight.Bold)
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
    Column(modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Ds.spaceLg)) {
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
            Column(modifier = Modifier.padding(Ds.spaceMd)) {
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
                    if (exam.max != 20.0) "روی مبنای ۲۰ (آزمون از ${GradeFmt.score(exam.max)})" else "",
                    fontSize = Ds.fsCaption, color = Color.Gray, modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onRegister,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
        ) { AliveIcon("📝", size = 22) }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onEdit, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
            AliveIcon("✏️", size = 20)
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onDelete, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
            AliveIcon("🗑", size = 20)
        }
        if (scored.isNotEmpty()) {
            SectionLabel("نمرهٔ دانش‌آموزان", scored.size)
            scored.forEach { (st, v) ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small)
                        .padding(horizontal = Ds.spaceMd, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(st.name, modifier = Modifier.weight(1f), fontSize = Ds.fsBody)
                    Text(GradeFmt.score(v), fontWeight = FontWeight.Bold, fontSize = Ds.fsBody)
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
            .padding(vertical = Ds.spaceMd, horizontal = Ds.spaceXs),
        contentAlignment = Alignment.Center
    ) { Text(text, color = Color.White, fontSize = Ds.fsCaption, fontWeight = FontWeight.Bold, maxLines = 1) }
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
            .padding(horizontal = 6.dp, vertical = Ds.spaceSm),
        contentAlignment = if (left) Alignment.CenterStart else Alignment.Center
    ) {
        Text(
            text,
            fontSize = Ds.fsSmall,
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
                    label = { Text("تاریخ آزمون (مثل ۱۴۰۵/۰۹/۱۳)", fontSize = Ds.fsCaption) },
                    singleLine = true,
                    isError = GradeFmt.normalizeDate(date) == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(20) },
                    label = { Text("عنوان (اختیاری؛ مثل میان‌ترم)", fontSize = Ds.fsCaption) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = max,
                    onValueChange = { max = it.take(6) },
                    label = { Text("نمره از", fontSize = Ds.fsCaption) },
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
            }) { AliveIcon("💾", size = 22) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { AliveIcon("✕", size = 18) } }
    )
}


