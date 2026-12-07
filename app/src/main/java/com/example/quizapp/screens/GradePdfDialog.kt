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

/** خروجی PDF دفتر نمرات: «همهٔ دروس + خلاصهٔ میانگین» یا فقط یک درس؛ بعد از ساخت، برگهٔ اشتراک‌گذاری باز می‌شود */
@Composable
internal fun GradePdfDialog(data: GradeData, onlySubjectId: String?, onDismiss: () -> Unit) {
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
                    Text("چه چیزی در PDF بیاید؟", color = Color.Gray, fontSize = Ds.fsSmall)
                    listOf<Pair<String?, String>>(null to "همهٔ دروس + خلاصهٔ میانگین دانش‌آموزان").plus(
                        data.subjects.filter { it.exams.isNotEmpty() }.map { it.id to "فقط درس ${it.name}" }
                    ).forEach { (id, label) ->
                        if (scopeSubject == id) {
                            Button(onClick = { scopeSubject = id }, modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)) { Text(label, fontSize = Ds.fsBody) }
                        } else {
                            OutlinedButton(onClick = { scopeSubject = id }, modifier = Modifier.fillMaxWidth()) { Text(label, fontSize = Ds.fsBody) }
                        }
                    }
                } else {
                    Text("جدول این درس", fontSize = Ds.fsBody)
                }
                if (busy) Text("در حال ساخت PDF...", color = GreenDark, fontSize = Ds.fsSmall)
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
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { AliveIcon("✕", size = 18) } }
    )
}

