package com.example.quizapp.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.quizapp.Exam
import com.example.quizapp.ExamPrint
import com.example.quizapp.GradeStore

/**
 * بعد از زدن دکمهٔ PDF: مشخصات سربرگ برگهٔ سوال (مدرسه، پایه، معلم، تاریخ، ساعت، مدت) و نامِ دانش‌آموزان
 * را می‌نویسید؛ همه در خودِ PDF چاپ می‌شود. مقدارهای قبلی خودکار پر می‌شوند.
 */
@Composable
fun PrintInfoDialog(
    exam: Exam,
    /** false = ارسال فایل آزمون (JSON)؛ نام دانش‌آموز ندارد ولی «پیام برای دانش‌آموز» دارد */
    forPdf: Boolean = true,
    confirmText: String = if (forPdf) "ساخت و ارسال PDF" else "ارسال فایل آزمون",
    /** اگر صفحهٔ ارسال از قبل کلاس را انتخاب کرده، همان می‌آید و اینجا دوباره پرسیده نمی‌شود */
    fixedClassId: String? = null,
    /** مقدارهای فعلی (مثلاً از صفحهٔ ارسال) به‌جای مقدارهای ذخیره‌شدهٔ قبلی */
    initial: ExamPrint.PrintInfo? = null,
    onConfirm: (ExamPrint.PrintInfo) -> Unit = {},
    /** اگر داده شود، بالای پنجره «نوع خروجی» (برگهٔ سوال / سوال + پاسخ‌نامه / فقط پاسخ‌نامه) دیده می‌شود و این به‌جای onConfirm صدا زده می‌شود */
    onConfirmMode: ((ExamPrint.PrintInfo, ExamPrint.Mode) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val d = remember { initial ?: ExamPrint.PrintInfoStore.defaults(context, exam) }
    var school by remember { mutableStateOf(d.school) }
    var grade by remember { mutableStateOf(d.grade) }
    var teacher by remember { mutableStateOf(d.teacher) }
    var date by remember { mutableStateOf(d.date) }
    var time by remember { mutableStateOf(d.time) }
    var note by remember { mutableStateOf(initial?.note.orEmpty()) }
    var minutes by remember { mutableStateOf(if (d.minutes > 0) d.minutes.toString() else "") }

    // ۰ بدون نام (جای خالی)، ۱ همهٔ دانش‌آموزان کلاس (برای هر نفر یک برگ)، ۲ انتخاب چند نفر
    var nameMode by remember { mutableStateOf(StudentTarget.savedNameMode(context)) }
    val classes = remember { GradeStore.classes(context) }
    var classId by remember { mutableStateOf(fixedClassId ?: StudentTarget.defaultClassId(context, classes)) }
    val roster = remember(classId) { StudentTarget.students(classes, classId).map { it.first } }
    val picked = remember { mutableStateMapOf<String, Boolean>() }

    fun enDigits(s: String) = s.map {
        when (it) {
            in '۰'..'۹' -> '0' + (it - '۰')
            in '٠'..'٩' -> '0' + (it - '٠')
            else -> it
        }
    }.joinToString("")

    val chosen = when (nameMode) {
        1 -> roster
        2 -> roster.filter { picked[it] == true }
        else -> emptyList()
    }
    var pmode by remember { mutableStateOf(ExamPrint.Mode.QUESTIONS) }
    val keyOnly = onConfirmMode != null && pmode == ExamPrint.Mode.KEY_ONLY
    val canConfirm = !forPdf || keyOnly || nameMode == 0 || chosen.isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (onConfirmMode != null) "🖨 خروجی چاپی" else if (forPdf) "🖨 مشخصات برگهٔ سوال" else "📎 مشخصات ارسال آزمون") },
        text = {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                Text((if (forPdf) "همهٔ این‌ها بالای برگه چاپ می‌شود" else "همهٔ این‌ها همراه فایل می‌رود و دانش‌آموز بالای آزمون می‌بیند") + " (آزمون: «${exam.title}»)", fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                if (onConfirmMode != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm),
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    ) {
                        ChoicePill("برگهٔ سوال", pmode == ExamPrint.Mode.QUESTIONS) { pmode = ExamPrint.Mode.QUESTIONS }
                        ChoicePill("سوال + پاسخ‌نامه", pmode == ExamPrint.Mode.QUESTIONS_AND_KEY) { pmode = ExamPrint.Mode.QUESTIONS_AND_KEY }
                        ChoicePill("فقط پاسخ‌نامه", pmode == ExamPrint.Mode.KEY_ONLY) { pmode = ExamPrint.Mode.KEY_ONLY }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (keyOnly) {
                    Text("پاسخ‌نامه برای معلم است؛ سربرگ و نام دانش‌آموز لازم نیست.", fontSize = Ds.fsSmall)
                } else {
                OutlinedTextField(value = school, onValueChange = { school = it.take(60) }, label = { Text("نام مدرسه") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = grade, onValueChange = { grade = it.take(60) }, label = { Text("پایه / دوره (مثلاً پایه هشتم دورهٔ اول متوسطه)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = teacher, onValueChange = { teacher = it.take(60) }, label = { Text("نام معلم (طراح)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = date, onValueChange = { date = it.take(20) }, label = { Text("تاریخ امتحان") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = time, onValueChange = { time = it.take(14) },
                        label = { Text("ساعت شروع") }, singleLine = true, modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minutes, onValueChange = { minutes = enDigits(it).filter { c -> c.isDigit() }.take(3) },
                        label = { Text("مدت (دقیقه)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!forPdf) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = note, onValueChange = { note = it.take(300) }, label = { Text("پیام برای دانش‌آموز (اختیاری)") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                }
                if (forPdf) {
                Spacer(Modifier.height(14.dp))
                Text("نام دانش‌آموز روی برگه", fontWeight = FontWeight.Bold, fontSize = Ds.fsSmall)
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                ) {
                    ChoicePill("جای خالی", nameMode == 0) { nameMode = 0 }
                    ChoicePill("همهٔ کلاس", nameMode == 1) { nameMode = 1 }
                    ChoicePill("انتخاب چند نفر", nameMode == 2) { nameMode = 2 }
                }
                if (nameMode != 0) {
                    Spacer(Modifier.height(8.dp))
                    if (fixedClassId != null) {
                        Text(
                            "دانش‌آموزان: " + StudentTarget.label(classes, classId) + " (همان کلاسِ صفحهٔ ارسال)",
                            fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        ClassScopeChooser(classes = classes, selectedId = classId, onSelect = { classId = it; picked.clear() })
                    }
                    Spacer(Modifier.height(6.dp))
                    if (roster.isEmpty()) {
                        Text("در این کلاس دانش‌آموزی ثبت نشده است (منوی معلم ← دانش‌آموزان).", fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.error)
                    } else if (nameMode == 1) {
                        Text("برای هر یک از ${faInt(roster.size)} دانش‌آموز، یک برگه با نام خودش ساخته می‌شود (همه در یک PDF).", fontSize = Ds.fsCaption)
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { roster.forEach { picked[it] = true } }) { Text("همه") }
                            TextButton(onClick = { picked.clear() }) { Text("هیچ‌کدام") }
                            Text("${faInt(chosen.size)} نفر انتخاب شده", fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        roster.forEach { name ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().clickable { picked[name] = !(picked[name] ?: false) }
                            ) {
                                Checkbox(checked = picked[name] == true, onCheckedChange = { picked[name] = it })
                                Text(name, fontSize = Ds.fsSmall)
                            }
                        }
                    }
                }
                }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canConfirm,
                onClick = {
                    val info = ExamPrint.PrintInfo(
                        school = school.trim(), grade = grade.trim(), teacher = teacher.trim(),
                        date = date.trim(), time = time.trim(),
                        minutes = minutes.toIntOrNull() ?: 0,
                        students = if (forPdf && !keyOnly) chosen else emptyList(),
                        note = note.trim()
                    )
                    ExamPrint.PrintInfoStore.save(context, info)
                    if (forPdf) {
                        StudentTarget.saveNameMode(context, nameMode)
                        if (fixedClassId == null) StudentTarget.saveClassId(context, classId)
                    }
                    if (onConfirmMode != null) onConfirmMode(info, pmode) else onConfirm(info)
                }
            ) { Text(confirmText, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("لغو") } }
    )
}
