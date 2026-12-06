package com.example.quizapp.screens

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.ExamSearch
import com.example.quizapp.GradeFmt
import com.example.quizapp.GradeStore

@Composable
private fun ChoiceRow(selected: Boolean, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, fontSize = 14.sp)
    }
}

@Composable
private fun StepLabel(text: String) {
    Spacer(Modifier.height(8.dp))
    Text(text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
}

/**
 * ثبت نمرهٔ آزمون در دفتر نمرات. نمره‌ها (entries) همه از ۲۰ هستند.
 * یک نفر: معلم درس، آزمون و دانش‌آموز را انتخاب می‌کند (دانش‌آموزِ هم‌نام از قبل انتخاب است).
 * چند نفر: درس و آزمون انتخاب می‌شود و دانش‌آموزان با نام تطبیق داده می‌شوند (نامِ تازه به دفتر اضافه می‌شود).
 */
@Composable
fun RegisterGradeDialog(
    entries: List<Pair<String, Double>>,
    defaultTitle: String,
    onDismiss: () -> Unit,
    /** تاریخ پیش‌فرضِ آزمونِ تازه (مثلاً تاریخ ارسال)؛ خالی = امروز */
    defaultDate: String? = null,
    /** کلاسِ پیش‌فرض (مثلاً کلاسِ زمان ارسال)؛ اگر دیگر وجود نداشته باشد کلاس فعال می‌ماند */
    preferredClassId: String? = null
) {
    val context = LocalContext.current
    val classList = remember { GradeStore.classes(context) }
    var classId by remember {
        mutableStateOf(preferredClassId?.takeIf { id -> classList.any { it.id == id } } ?: GradeStore.activeId(context))
    }
    val data = remember(classId) { GradeStore.setActive(context, classId); GradeStore.load(context) }
    val single = entries.size == 1
    fun key(n: String) = ExamSearch.normalize(n).trim()

    var subjectId by remember(classId) { mutableStateOf<String?>(data.subjects.firstOrNull()?.id) }
    var newSubject by remember { mutableStateOf("") }
    var examId by remember(classId) { mutableStateOf<String?>(null) }   // null = آزمون تازه
    var detailId by remember { mutableStateOf<String?>(null) }
    var date by remember {
        mutableStateOf(GradeFmt.showDate(defaultDate?.let { GradeFmt.normalizeDate(it) } ?: GradeFmt.today()))
    }
    var title by remember { mutableStateOf(defaultTitle.take(20)) }
    var studentId by remember(classId) {
        mutableStateOf<String?>(if (single) data.students.firstOrNull { key(it.name) == key(entries[0].first) }?.id else null)
    }
    val subject = data.subjects.firstOrNull { it.id == subjectId }
    val exams = subject?.exams?.sortedByDescending { it.date }.orEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("📒 ثبت در دفتر نمرات") },
        text = {
            Column(modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                if (single) {
                    Text(
                        "${entries[0].first}  ←  نمره ${GradeFmt.score(entries[0].second)} از ۲۰",
                        fontWeight = FontWeight.Bold, fontSize = 15.sp
                    )
                } else {
                    Text("${GradeFmt.fa(entries.size.toString())} نمره (همه از ۲۰). دانش‌آموزان با نام تطبیق داده می‌شوند و نامِ تازه به دفتر اضافه می‌شود.", fontSize = 13.sp, color = Color.Gray, lineHeight = 19.sp)
                }

                if (classList.size > 1) {
                    StepLabel("کلاس")
                    classList.forEach { c ->
                        ChoiceRow(classId == c.id, listOfNotNull(c.year.takeIf { it.isNotBlank() }?.let { GradeFmt.fa(it) }, c.school.takeIf { it.isNotBlank() }, c.title()).joinToString(" · ")) {
                            classId = c.id
                        }
                    }
                }
                StepLabel("۱) درس")
                data.subjects.forEach { s ->
                    ChoiceRow(subjectId == s.id, s.name) { subjectId = s.id; examId = null }
                }
                ChoiceRow(subjectId == null, "➕ درس تازه") { subjectId = null; examId = null }
                if (subjectId == null) {
                    OutlinedTextField(
                        value = newSubject, onValueChange = { newSubject = it.take(60) },
                        label = { Text("نام درس", fontSize = 12.sp) }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                StepLabel("۲) آزمون")
                exams.forEach { e ->
                    ChoiceRow(examId == e.id, GradeFmt.showDate(e.date)) {
                        examId = e.id
                        detailId = if (detailId == e.id) null else e.id
                    }
                    if (detailId == e.id) {
                        val cnt = e.scores.size
                        Text(
                            (if (e.title.isNotBlank()) "عنوان: ${e.title}\n" else "") +
                                "سقف نمره: از ${GradeFmt.score(e.max)}" + (if (e.max != 20.0) " (در دفتر روی ۲۰)" else "") + "\n" +
                                "نمره‌های ثبت‌شده: ${GradeFmt.fa(cnt.toString())} نفر" +
                                (GradeStore.examAverage(e)?.let { "\nمیانگین کلاس: ${GradeFmt.score(it)}" } ?: ""),
                            fontSize = 12.sp, lineHeight = 18.sp, color = Color.Gray,
                            modifier = Modifier.padding(start = 40.dp, bottom = 4.dp)
                        )
                    }
                }
                ChoiceRow(examId == null, "➕ آزمون تازه") { examId = null }
                if (examId == null) {
                    OutlinedTextField(
                        value = date, onValueChange = { date = it.take(10) },
                        label = { Text("تاریخ (مثل ۱۴۰۵/۰۹/۱۳)", fontSize = 12.sp) }, singleLine = true,
                        isError = GradeFmt.normalizeDate(date) == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = title, onValueChange = { title = it.take(20) },
                        label = { Text("عنوان آزمون (اختیاری)", fontSize = 12.sp) }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text("نمرهٔ قبلیِ همان دانش‌آموز در این آزمون (اگر باشد) جایگزین می‌شود.", fontSize = 12.sp, color = Color.Gray)
                }

                if (single) {
                    StepLabel("۳) دانش‌آموز")
                    data.students.forEach { st ->
                        ChoiceRow(studentId == st.id, st.name) { studentId = st.id }
                    }
                    ChoiceRow(studentId == null, "➕ دانش‌آموز تازه: «${entries[0].first}»") { studentId = null }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (subjectId == null && newSubject.isBlank()) {
                    Toast.makeText(context, "نام درس را بنویسید", Toast.LENGTH_SHORT).show()
                } else if (examId == null && GradeFmt.normalizeDate(date) == null) {
                    Toast.makeText(context, "تاریخ را مثل ۱۴۰۵/۰۹/۱۳ بنویسید", Toast.LENGTH_SHORT).show()
                } else {
                    val list = entries.map { (n, sc) -> GradeStore.RegEntry(if (single) studentId else null, n, sc) }
                    val n = GradeStore.register(context, subjectId, newSubject, examId, date, title, list)
                    if (n > 0) {
                        Toast.makeText(context, "${GradeFmt.fa(n.toString())} نمره در دفتر نمرات ثبت شد", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    } else {
                        Toast.makeText(context, "ثبت انجام نشد", Toast.LENGTH_SHORT).show()
                    }
                }
            }) { Text("ثبت") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
