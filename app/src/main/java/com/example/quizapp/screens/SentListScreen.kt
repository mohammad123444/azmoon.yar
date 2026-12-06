package com.example.quizapp.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.ExamKind
import com.example.quizapp.GradeFmt
import com.example.quizapp.PersianDate
import com.example.quizapp.ResultStore
import com.example.quizapp.SentLogic
import com.example.quizapp.SentStore

/**
 * «آزمون‌های ارسال‌شده»: هر بار ارسالِ فایل یک رکورد است (تاریخ، کلاس، نسخهٔ ثابتِ سوال‌ها و نمره‌ها).
 * روی هر کدام بزنید تا نتیجه‌ها و نمره‌دهی‌اش باز شود. آزمونِ ترکیبی هم همین‌جاست و لازم نیست در کتاب باشد.
 */
@Composable
fun SentListScreen(
    onBack: () -> Unit,
    onOpen: (sentId: String) -> Unit
) {
    val context = LocalContext.current
    val sent = remember { SentStore.loadAll(context) }
    val counts = remember(sent) { SentLogic.counts(ResultStore.loadAll(context), sent) }
    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        ManageHeader(title = "آزمون‌های ارسال‌شده", crumb = "معلم", onBack = onBack)
        Spacer(Modifier.height(10.dp))
        if (sent.isEmpty()) {
            Text(
                "هنوز آزمونی ارسال نشده است. هر بار از «ارسال» در فهرست آزمون‌ها فایل بفرستید، یک رکورد اینجا ساخته می‌شود.",
                fontSize = 13.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        sent.forEach { s ->
            val n = counts[s.id] ?: 0
            ItemCard(
                icon = when (s.exam.kind) {
                    ExamKind.TEST -> "🔘"
                    ExamKind.ESSAY -> "✍️"
                    else -> "🔀"
                },
                title = s.title,
                subtitle = PersianDate.format(s.sentAt) +
                    (if (s.classLabel.isNotBlank()) " · ${s.classLabel}" else "") +
                    " · ${GradeFmt.fa(n.toString())} نتیجه",
                showSubtitle = true,
                chips = listOfNotNull(
                    if (s.sealed) "🔒 بدون پاسخ" else "✅ با پاسخ",
                    if (s.isMerged) "ترکیبی" else null,
                    "${GradeFmt.fa(s.exam.questions.size.toString())} سوال"
                ),
                onClick = { onOpen(s.id) }
            )
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(16.dp))
    }
}
