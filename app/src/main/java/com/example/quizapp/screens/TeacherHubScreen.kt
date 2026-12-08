package com.example.quizapp.screens

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.Book
import com.example.quizapp.ExamSearch
import com.example.quizapp.GradeFmt
import com.example.quizapp.GradeStore
import com.example.quizapp.InboxLogic
import com.example.quizapp.OnlineApi
import com.example.quizapp.OnlineException
import com.example.quizapp.ResultCodec
import com.example.quizapp.ResultLogic
import com.example.quizapp.ResultStore
import com.example.quizapp.SentStore
import com.example.quizapp.SessionLogic
import com.example.quizapp.ui.theme.Danger
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** منوی «معلم»: ورود آزمون‌های پاسخ داده شده (بررسی و تأیید) و دفتر نمرات */
@Composable
fun TeacherHubScreen(
    onOpenGradebook: () -> Unit,
    onOpenStudents: () -> Unit,
    onOpenMarks: () -> Unit,
    onOpenResults: () -> Unit,
    onOpenAnalysis: () -> Unit,
    onOpenReport: (classId: String) -> Unit,
    onOpenReportCards: () -> Unit
) {
    val context = LocalContext.current
    val pending = remember { ResultStore.loadAll(context).count { it.reg == null } }
    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Ds.spaceLg)
    ) {
        ManageHeader(title = "معلم")
        Spacer(Modifier.height(14.dp))
        ActionCard(
            "📥",
            "ورود آزمون‌های پاسخ داده شده" + if (pending > 0) " (${GradeFmt.fa(pending.toString())} در انتظار تأیید)" else "",
            onClick = onOpenResults,
            primary = pending > 0
        )
        Spacer(Modifier.height(10.dp))
        ActionCard("📈", "گزارش تفکیکی کلاس", onClick = { onOpenReport("") })
        Spacer(Modifier.height(10.dp))
        ActionCard("🧾", "کارنامهٔ دانش‌آموز (PDF)", onClick = onOpenReportCards)
        Spacer(Modifier.height(10.dp))
        ActionCard("📊", "تحلیل سوال‌های آزمون", onClick = onOpenAnalysis)
        Spacer(Modifier.height(10.dp))
        ActionCard("🧑‍🎓", "دانش‌آموزان", onClick = onOpenStudents)
        Spacer(Modifier.height(10.dp))
        ActionCard("➕", "مثبت و منفی", onClick = onOpenMarks)
        Spacer(Modifier.height(10.dp))
        ActionCard("🎓", "دفتر نمرات", onClick = onOpenGradebook)
    }
}

/**
 * «ورود آزمون‌های پاسخ داده شده»: نتیجهٔ همهٔ دانش‌آموزان یک‌جا، دسته‌بندی‌شده بر اساس آزمون.
 * هر نتیجه را باز می‌کنید، نمره می‌دهید، دانش‌آموز را مشخص می‌کنید و تأیید می‌کنید تا در دفتر نمرات بنشیند.
 * نتیجه از سه راه می‌رسد: باز کردنِ لینک، چسباندنِ پیام (همین‌جا) و دریافتِ آنلاین.
 */
@Composable
fun ResultsListScreen(
    books: List<Book>,
    onBack: () -> Unit,
    onOpen: (resultId: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }
    val sentList = remember(tick) { SentStore.loadAll(context) }
    val all = remember(tick) { ResultStore.loadAll(context) }
    val groups = remember(all, books) { InboxLogic.groups(all, books, sentList) }
    // نمرهٔ فعلیِ هر نتیجهٔ ثبت‌شده در دفتر؛ برای فهمیدنِ اینکه هنوز با دفتر یکی است یا نه
    val statuses = remember(all) {
        all.associate { s ->
            s.result.id to InboxLogic.statusOf(s, s.reg?.let { GradeStore.currentScore(context, it) })
        }
    }
    val needAction = statuses.values.count { it != InboxLogic.Status.REGISTERED }
    val done = all.size - needAction

    var filter by remember { mutableIntStateOf(0) } // ۰ نیازمند اقدام، ۱ ثبت‌شده، ۲ همه
    var query by remember { mutableStateOf("") }
    var pasteText by remember { mutableStateOf("") }
    var pasteMessage by remember { mutableStateOf<String?>(null) }
    var fetchMessage by remember { mutableStateOf<String?>(null) }
    var fetchOk by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }

    val published = remember(books, tick) {
        books.flatMap { it.exams }.filter { !it.isFileExam && OnlineApi.codeFor(context, SessionLogic.fingerprint(it)) != null }
    }
    val canFetch = OnlineApi.configured && OnlineApi.account(context) != null && published.isNotEmpty()

    Column(
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Ds.spaceLg)
    ) {
        ManageHeader(title = "ورود آزمون‌های پاسخ داده شده", crumb = "معلم", onBack = onBack)
        Spacer(Modifier.height(10.dp))

        FoldCard(icon = "", title = "افزودن نتیجه", startOpen = all.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = pasteText,
                    onValueChange = { pasteText = it },
                    label = { Text("لینک یا متن نتیجه") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                IconAction(
                    "🗒", "چسباندن",
                    {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = cm.primaryClip
                        val pasted = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(context)?.toString().orEmpty() else ""
                        if (pasted.isBlank()) Toast.makeText(context, "چیزی کپی نشده است", Toast.LENGTH_SHORT).show()
                        else pasteText = pasted
                    },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                    size = 38.dp, iconSize = 18
                )
            }
            val msg = pasteMessage
            if (msg != null) {
                Spacer(Modifier.height(8.dp))
                Text("❌ $msg", color = Danger, fontSize = Ds.fsBody, lineHeight = 21.sp)
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val r = ResultCodec.fromText(pasteText)
                    if (r == null) {
                        pasteMessage = "این متن، نتیجهٔ آزمون‌یار نیست یا ناقص کپی شده. از دانش‌آموز بخواهید دوباره بفرستد."
                    } else {
                        // ارسالِ دوباره‌اش نتیجهٔ تکراری نمی‌سازد؛ همان نتیجه برای بررسی باز می‌شود
                        ResultStore.add(context, r)
                        pasteMessage = null
                        pasteText = ""
                        tick++
                        onOpen(r.id)
                    }
                },
                enabled = pasteText.isNotBlank(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
            ) { Text("بررسی و ثبت نمره", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) }
        }

        if (canFetch) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    scope.launch {
                        busy = true
                        fetchMessage = null
                        var total = 0
                        var added = 0
                        var error: String? = null
                        withContext(Dispatchers.IO) {
                            for (e in published) {
                                try {
                                    val f = OnlineApi.fetchResults(context, e)
                                    total += f.total
                                    added += f.added
                                } catch (ex: OnlineException) {
                                    error = ex.userMessage
                                    break
                                } catch (ex: Exception) {
                                    error = "دریافت نتیجه‌ها انجام نشد."
                                    break
                                }
                            }
                        }
                        val err = error
                        fetchOk = err == null
                        fetchMessage = err ?: if (total == 0) "هنوز کسی نتیجه نفرستاده است."
                        else "${GradeFmt.fa(added.toString())} نتیجهٔ تازه دریافت شد."
                        if (added > 0) tick++
                        busy = false
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text(if (busy) "صبر کنید..." else "🔄 دریافت نتیجه‌های آنلاین") }
            val fm = fetchMessage
            if (fm != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    (if (fetchOk) "✅ " else "❌ ") + fm,
                    color = if (fetchOk) GreenDark else Danger, fontSize = Ds.fsBody, lineHeight = 21.sp
                )
            }
        }

        if (all.isEmpty()) {
            EmptyHint("📥", "هنوز نتیجه‌ای نرسیده است\nوقتی دانش‌آموز پاسخ‌هایش را برایتان بفرستد، اینجا می‌آید و می‌توانید تصحیح و ثبت کنید.")
            return@Column
        }

        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoicePill("در انتظار (${GradeFmt.fa(needAction.toString())})", filter == 0) { filter = 0 }
            ChoicePill("ثبت‌شده (${GradeFmt.fa(done.toString())})", filter == 1) { filter = 1 }
            ChoicePill("همه", filter == 2) { filter = 2 }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it.take(60) },
            label = { Text("🔎 جست‌وجوی دانش‌آموز یا آزمون") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        val q = ExamSearch.normalize(query).trim()
        var shownAny = false
        groups.forEach { g ->
            val items = g.items.filter { s ->
                val st = statuses[s.result.id] ?: InboxLogic.Status.PENDING
                val okFilter = when (filter) {
                    0 -> st != InboxLogic.Status.REGISTERED
                    1 -> st == InboxLogic.Status.REGISTERED
                    else -> true
                }
                okFilter && (q.isEmpty() ||
                    ExamSearch.normalize(s.result.studentName + " " + (s.reg?.studentName ?: "") + " " + g.title).contains(q))
            }
            if (items.isEmpty()) return@forEach
            shownAny = true
            // هر آزمون یک کارت تاشو؛ در «همه» همه بسته شروع می‌شوند
            FoldCard(
                icon = "",
                title = "${g.title} (${GradeFmt.fa(items.size.toString())})",
                startOpen = filter != 2,
                stateKey = g.key + "|" + filter
            ) {
                if (g.info.isNotBlank()) {
                    Text(g.info, fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = Ds.spaceSm))
                }
                PagedForEach(items, g.key + "|" + filter + "|" + q) { rowIndex, s ->
                  StaggerIn(rowIndex) {
                    Column {
                    val ev = ResultLogic.evaluate(s.result, g.source.exam, s.qScores)
                    val score = s.scoreOverride ?: ev.score20
                    val st = statuses[s.result.id] ?: InboxLogic.Status.PENDING
                    val lines = ArrayList<String>()
                    lines.add(
                        "نمره ${GradeFmt.fa(ResultLogic.scoreText(score))} از ۲۰" +
                            if (ev.ungraded > 0 && s.scoreOverride == null) " · ✍️ ${GradeFmt.fa(ev.ungraded.toString())} سوال بی‌نمره" else ""
                    )
                    s.reg?.let { lines.add("👤 ثبت‌شده برای: ${it.studentName}") }
                    ItemCard(
                        icon = when (st) {
                            InboxLogic.Status.PENDING -> "⏳"
                            InboxLogic.Status.REGISTERED -> "✅"
                            InboxLogic.Status.CHANGED -> "⚠️"
                        },
                        title = s.result.studentName,
                        subtitle = lines.joinToString("\n"),
                        showSubtitle = true,
                        chips = listOf(
                            when (st) {
                                InboxLogic.Status.PENDING -> "در انتظار تأیید"
                                InboxLogic.Status.REGISTERED -> "ثبت‌شده"
                                InboxLogic.Status.CHANGED -> "در دفتر تغییر کرده"
                            }
                        ),
                        onClick = { onOpen(s.result.id) }
                    )
                    Spacer(Modifier.height(8.dp))
                    }
                  }
                }
            }
            Spacer(Modifier.height(Ds.spaceSm))
        }
        if (!shownAny) {
            EmptyHint(
                if (filter == 0 && q.isEmpty()) "✅" else "🔎",
                if (filter == 0 && q.isEmpty()) "همهٔ نتیجه‌ها تأیید و ثبت شده‌اند\nکار تازه‌ای برای بررسی نمانده است." else "نتیجه‌ای پیدا نشد\nجست‌وجو یا فیلتر را عوض کنید."
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}
