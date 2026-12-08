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
import androidx.compose.runtime.rememberCoroutineScope


// ======================================================================================
// پروندهٔ یک دانش‌آموز در دفتر نمرات: گزارش درس‌ها، کارنامهٔ PDF و ثبت مثبت و منفی برای هر درس
// ======================================================================================

@Composable
internal fun StudentFile(
    h: GradeHolder,
    student: GStudent,
    onClose: () -> Unit,
    onOpenSubject: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val undo = LocalUndo.current
    val data = h.data
    var pickedSubject by rememberSaveable(student.id) { mutableStateOf("") }
    var note by rememberSaveable(student.id) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val subjectId = if (data.subjects.any { it.id == pickedSubject }) pickedSubject else data.subjects.firstOrNull()?.id ?: ""
    val overall = GradeStore.overall(data, student.id)
    val (pos, neg) = GradeStore.markCounts(data, student.id)
    val myMarks = data.marks.filter { it.studentId == student.id }

    fun addMark(positive: Boolean) {
        if (subjectId.isEmpty()) return
        val m = GMark(GradeStore.newId(), student.id, subjectId, positive, GradeFmt.today(), note.trim().take(120))
        val before = data
        h.update(data.copy(marks = data.marks + m))
        note = ""
        undo.offer(if (positive) "مثبت ثبت شد" else "منفی ثبت شد") { h.update(before) }
    }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("🧑‍🎓 ${student.name}", fontWeight = FontWeight.Bold, fontSize = Ds.fsBody, modifier = Modifier.weight(1f))
        TextAction("بستن پرونده", onClose, tone = IconTone.TONAL)
    }
    Spacer(Modifier.height(Ds.spaceSm))
    InfoBanner(
        com.example.quizapp.ui.theme.Tones.info(),
        (if (overall != null) "میانگین همهٔ درس‌ها: ${GradeFmt.score(overall)} از ۲۰" else "هنوز نمره‌ای ثبت نشده") +
            "\n➕ ${faInt(pos)} مثبت · ➖ ${faInt(neg)} منفی (در کل سال)"
    )
    Spacer(Modifier.height(Ds.spaceMd))

    // ---- مثبت و منفی ----
    FoldCard(icon = "", title = "ثبت مثبت یا منفی", startOpen = true, stateKey = student.id) {
        if (data.subjects.isEmpty()) {
            Text("اول از تب «نمرات» یک درس بسازید.", fontSize = Ds.fsBody)
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            ) {
                data.subjects.forEach { sj -> ChoicePill(sj.name, sj.id == subjectId) { pickedSubject = sj.id } }
            }
            Spacer(Modifier.height(Ds.spaceSm))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(120) },
                label = { Text("توضیح (اختیاری)", fontSize = Ds.fsCaption) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(Ds.spaceSm))
            Row(horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { addMark(true) },
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                ) {
                    AliveIcon("➕", size = 18, animated = false)
                    Spacer(Modifier.width(6.dp))
                    Text("مثبت", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { addMark(false) },
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = com.example.quizapp.ui.theme.Danger, contentColor = Color.White
                    )
                ) {
                    AliveIcon("➖", size = 18, animated = false)
                    Spacer(Modifier.width(6.dp))
                    Text("منفی", fontWeight = FontWeight.Bold)
                }
            }
            // جمع هر درس
            val perSubject = data.subjects.mapNotNull { sj ->
                val (p, n) = GradeStore.markCounts(data, student.id, sj.id)
                if (p + n == 0) null else "${sj.name}: ➕ ${faInt(p)}  ➖ ${faInt(n)}"
            }
            if (perSubject.isNotEmpty()) {
                Spacer(Modifier.height(Ds.spaceMd))
                perSubject.forEach { Text(it, fontSize = Ds.fsBody, modifier = Modifier.padding(vertical = 2.dp)) }
            }
        }
    }
    Spacer(Modifier.height(Ds.spaceMd))

    // ---- فهرست مثبت و منفی‌ها ----
    if (myMarks.isNotEmpty()) {
        FoldCard(icon = "", title = "همهٔ مثبت و منفی‌ها (${faInt(myMarks.size)})", stateKey = student.id) {
            PagedForEach(myMarks.asReversed().sortedByDescending { it.date }, "marks" + student.id) { _, m ->
                val sn = data.subjects.firstOrNull { it.id == m.subjectId }?.name ?: "درس حذف‌شده"
                ItemCard(
                    icon = if (m.positive) "➕" else "➖",
                    title = (if (m.positive) "مثبت" else "منفی") + " · " + sn,
                    subtitle = GradeFmt.showDate(m.date) + if (m.note.isNotBlank()) " · " + m.note else "",
                    showSubtitle = true,
                    trailing = {
                        RowMenu(
                            listOf(
                                MenuAction("حذف", "🗑", danger = true) {
                                    val before = data
                                    undo.offer("حذف شد") { h.update(before) }
                                    h.update(data.copy(marks = data.marks.filter { it.id != m.id }))
                                }
                            )
                        )
                    }
                )
                Spacer(Modifier.height(6.dp))
            }
        }
        Spacer(Modifier.height(Ds.spaceMd))
    }

    // ---- گزارش درس‌ها ----
    FoldCard(icon = "", title = "گزارش نمرهٔ درس‌ها", stateKey = student.id) {
        val any = data.subjects.any { GradeStore.average(it, student.id) != null }
        if (!any) Text("نمره‌ای ثبت نشده است.", fontSize = Ds.fsBody)
        data.subjects.forEach { sj ->
            val avg = GradeStore.average(sj, student.id) ?: return@forEach
            val classAvg = data.students.mapNotNull { GradeStore.average(sj, it.id) }.let { if (it.isEmpty()) null else GradeStore.round2(it.average()) }
            ItemCard(
                icon = "📘",
                title = sj.name,
                subtitle = "میانگین ${GradeFmt.score(avg)}" + (if (classAvg != null) " · میانگین کلاس ${GradeFmt.score(classAvg)}" else "") +
                    "\n" + sj.exams.filter { it.scores[student.id] != null }.joinToString(" · ") {
                        (if (it.title.isNotBlank()) it.title + " " else "") + GradeFmt.score(it.scores[student.id])
                    },
                showSubtitle = true,
                onClick = { onOpenSubject(sj.id) }
            )
            Spacer(Modifier.height(6.dp))
        }
    }
    Spacer(Modifier.height(Ds.spaceMd))

    TextAction(
        if (busy) "صبر کنید..." else "🧾 کارنامهٔ PDF این دانش‌آموز",
        {
            if (!busy) {
                busy = true
                scope.launch {
                    try {
                        val f = withContext(Dispatchers.IO) {
                            val cls = GradeStore.classes(context).first { it.id == GradeStore.activeId(context) }
                            ReportCardPrint.render(context, cls, listOf(student.id), ResultStore.loadAll(context), false, "")
                        }
                        if (f == null) Toast.makeText(context, "نمره‌ای برای ساخت کارنامه نیست", Toast.LENGTH_SHORT).show()
                        else shareFile(context, f, "application/pdf", "کارنامه", "کارنامهٔ پیشرفت تحصیلی")
                    } catch (e: Exception) {
                        Toast.makeText(context, "ساخت کارنامه انجام نشد", Toast.LENGTH_SHORT).show()
                    }
                    busy = false
                }
            }
        },
        tone = IconTone.PRIMARY, enabled = !busy && overall != null,
        modifier = Modifier.fillMaxWidth(), height = 48.dp
    )
    Spacer(Modifier.height(Ds.spaceXl))
}
