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
// دفتر نمرات: اول فهرست کلاس‌ها (سال › مدرسه › پایه و شعبه؛ همه اختیاری)، بعد دفتر همان کلاس
// ======================================================================================

@Composable
fun GradebookScreen(onBack: () -> Unit, onOpenSubject: (String) -> Unit) {
    val context = LocalContext.current
    // برگشت از صفحهٔ یک درس: همان کلاس باز می‌ماند؛ ورود تازه از منوی معلم: فهرست کلاس‌ها
    var openId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(if (GradeStore.takeReturning(context)) GradeStore.activeId(context) else null) }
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
    var search by remember { mutableStateOf("") }
    val sq = com.example.quizapp.ExamSearch.normalize(search).trim()
    val visible = if (sq.isEmpty()) classes else classes.filter {
        com.example.quizapp.ExamSearch.normalize(listOf(it.year, it.school, it.grade, it.branch).joinToString(" ")).contains(sq)
    }
    val years = visible.map { it.year }.distinct().let { l -> l.filter { it.isNotBlank() }.sortedDescending() + l.filter { it.isBlank() } }

    Column(modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Ds.spaceLg)) {
        ManageHeader(
            icon = "🎓",
            title = "دفتر نمرات",
            subtitle = "${faInt(classes.size)} کلاس",
            onBack = onBack,
            action = { HeaderActionButton("➕ کلاس") { addOpen = true } }
        )
        Spacer(Modifier.height(10.dp))
        if (classes.size > 5) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it.take(40) },
                label = { Text("🔎 جست‌وجوی مدرسه، پایه، شعبه یا سال") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            if (visible.isEmpty()) EmptyHint("🔎", "کلاسی پیدا نشد")
        }
        years.forEach { y ->
            val inYear = visible.filter { it.year == y }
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
                            fontWeight = FontWeight.Bold, fontSize = Ds.fsSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp, bottom = Ds.spaceXs)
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
                                                marks = emptyList(),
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
        val undo = LocalUndo.current
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "«${c.title()}» با ${faInt(c.data.students.size)} دانش‌آموز و همهٔ نمره‌هایش پاک می‌شود. چند ثانیه فرصت دارید برش گردانید.",
            onConfirm = {
                val snap = GradeStore.exportRaw(context)
                undo.offer("«${c.title()}» پاک شد") { GradeStore.importRaw(context, snap); tick++ }
                GradeStore.deleteClass(context, c.id); tick++; deleteFor = null
            },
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
                OutlinedTextField(
                    value = year, onValueChange = { year = it.take(9) },
                    label = { Text("سال تحصیلی (مثل ۱۴۰۵)", fontSize = Ds.fsCaption) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = school, onValueChange = { school = it.take(60) },
                    label = { Text("مدرسه", fontSize = Ds.fsCaption) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = grade, onValueChange = { grade = it.take(40) },
                    label = { Text("پایه / کلاس (مثل هفتم)", fontSize = Ds.fsCaption) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = branch, onValueChange = { branch = it.take(20) },
                    label = { Text("شعبه (مثل ۲ یا ب)", fontSize = Ds.fsCaption) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(ExamSearchNormalize(year), school, grade, branch) }) { AliveIcon("💾", size = 22) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { AliveIcon("✕", size = 18) } }
    )
}

private fun ExamSearchNormalize(t: String): String = com.example.quizapp.ExamSearch.normalize(t).trim()
