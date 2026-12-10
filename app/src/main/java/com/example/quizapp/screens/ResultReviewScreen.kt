package com.example.quizapp.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import com.example.quizapp.ui.theme.Tones
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import com.example.quizapp.Book
import com.example.quizapp.GStudent
import com.example.quizapp.GradeFmt
import com.example.quizapp.GradeStore
import com.example.quizapp.InboxLogic
import com.example.quizapp.PersianDate
import com.example.quizapp.ResultLogic
import com.example.quizapp.ResultStore
import com.example.quizapp.SentLogic
import com.example.quizapp.SentStore
import com.example.quizapp.StoredResult
import com.example.quizapp.ui.theme.Danger
import com.example.quizapp.ui.theme.DangerLight
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenLight
import com.example.quizapp.ui.theme.GreenPrimary

/**
 * بررسی و تأییدِ یک نتیجه، همه در یک صفحه:
 *  ۱) پاسخ‌ها و نمره‌دهی (تستی خودکار؛ تشریحی را معلم نمره می‌دهد)
 *  ۲) این نتیجه مالِ کدام دانش‌آموز است؟ (جست‌وجو یا نوشتنِ نام)
 *  ۳) ثبت در کدام درس و آزمونِ دفتر
 *  و یک دکمهٔ «تأیید و ثبت». بعد از تأیید، نتیجهٔ منتظرِ بعدیِ همان آزمون باز می‌شود.
 */
@Composable
fun ResultReviewScreen(
    books: List<Book>,
    resultId: String,
    onBack: () -> Unit,
    /** بعد از تأیید یا حذف: شناسهٔ نتیجهٔ منتظرِ بعدی در همان آزمون، یا null = برگشت به فهرست */
    onNext: (String?) -> Unit,
    /** باز کردن تحلیل همین آزمون (کلیدِ گروه) */
    onOpenAnalysis: (groupKey: String) -> Unit = {}
) {
    val context = LocalContext.current
    val stored = remember(resultId) { ResultStore.get(context, resultId) }
    if (stored == null) {
        Column(modifier = Modifier.padding(Ds.spaceLg)) {
            IconAction("→", "بازگشت", onBack, tone = IconTone.PLAIN, size = 40.dp, iconSize = 20)
            Text("این نتیجه پیدا نشد (شاید حذف شده است).")
        }
        return
    }
    key(resultId) { ReviewBody(books, stored, onBack, onNext, onOpenAnalysis) }
}

@Composable
private fun StepCard(num: String, title: String, done: Boolean, content: @Composable ColumnScope.() -> Unit) {
    SectionCard(title = title, num = num, done = done, content = content)
}

@Composable
private fun PillRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) { content() }
}

@Composable
private fun PickRow(selected: Boolean, label: String, badge: String? = null, onClick: () -> Unit) {
    SelectRow(selected = selected, title = label, badge = badge, onClick = onClick)
}

/** یک گام در نوار پیشرفتِ بالای صفحه */
@Composable
private fun StepChip(label: String, done: Boolean, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = modifier.clip(RoundedCornerShape(Ds.radiusMd))
            .background(animSel(done, cs.primaryContainer, cs.surfaceVariant))
            .padding(horizontal = Ds.spaceSm, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            if (done) "✓" else "○", fontSize = Ds.fsSmall, fontWeight = FontWeight.Bold,
            color = if (done) cs.primary else cs.onSurfaceVariant
        )
        Spacer(Modifier.width(5.dp))
        Text(
            label, fontSize = Ds.fsCaption, fontWeight = FontWeight.Medium, maxLines = 1,
            color = if (done) cs.onPrimaryContainer else cs.onSurfaceVariant
        )
    }
}

private fun describeRef(context: Context, ref: GradeStore.GradeRef): String {
    val c = GradeStore.classes(context).firstOrNull { it.id == ref.classId } ?: return ref.studentName
    val s = c.data.subjects.firstOrNull { it.id == ref.subjectId }
    val e = s?.exams?.firstOrNull { it.id == ref.examId }
    return listOfNotNull(ref.studentName, s?.name, e?.let { GradeFmt.showDate(it.date) }).joinToString(" ← ")
}

@Composable
private fun ReviewBody(
    books: List<Book>,
    stored: StoredResult,
    onBack: () -> Unit,
    onNext: (String?) -> Unit,
    onOpenAnalysis: (String) -> Unit
) {
    val context = LocalContext.current
    val r = stored.result
    val sentList = remember { SentStore.loadAll(context) }
    val allStored = remember { ResultStore.loadAll(context) }
    val src = remember { InboxLogic.sourceOf(r, books, sentList) }
    val exam = src.exam
    val sibling = remember { InboxLogic.siblingRef(stored, allStored, books, sentList) }
    val oldRef = stored.reg

    // ---------- نمره‌دهی ----------
    var qScores by remember { mutableStateOf(stored.qScores) }
    var manual by remember { mutableStateOf(stored.scoreOverride != null) }
    var scoreText by remember { mutableStateOf(ResultLogic.scoreText(stored.scoreOverride ?: ResultLogic.evaluate(r, exam, stored.qScores).score20)) }
    val ev = ResultLogic.evaluate(r, exam, qScores)
    val auto = ev.score20
    val shownScore = if (manual) scoreText else ResultLogic.scoreText(auto)
    val finalScore = ResultLogic.parseScore(shownScore)?.takeIf { it <= 20.0 }

    fun saveScores(m: Map<Int, Double>) {
        qScores = m
        ResultStore.setQScores(context, r.id, m)
        if (manual) ResultLogic.parseScore(scoreText)?.let { ResultStore.setScore(context, r.id, it) }
    }

    // ---------- دانش‌آموز، درس و آزمونِ دفتر ----------
    val classList = remember { GradeStore.classes(context) }
    var classId by remember {
        mutableStateOf(
            listOfNotNull(oldRef?.classId, sibling?.classId, src.sent?.classId)
                .firstOrNull { id -> classList.any { it.id == id } } ?: GradeStore.activeId(context)
        )
    }
    val data = (classList.firstOrNull { it.id == classId } ?: classList.first()).data
    val typed = r.studentName

    var query by remember(classId) { mutableStateOf("") }
    var showAll by remember(classId) { mutableStateOf(false) }
    var selId by remember(classId) {
        mutableStateOf<String?>(
            oldRef?.takeIf { it.classId == classId && data.students.any { s -> s.id == it.studentId } }?.studentId
                ?: r.studentId.takeIf { it.isNotBlank() }?.let { sid -> data.students.firstOrNull { it.id == sid }?.id }
                ?: InboxLogic.autoPick(data.students, typed)?.id
        )
    }
    // نامِ دانش‌آموزِ تازه (وقتی در دفتر نیست): پیش‌فرض همان نامی که دانش‌آموز نوشته
    var newName by remember(classId) { mutableStateOf<String?>(if (selId == null && data.students.none { InboxLogic.similarity(typed, it.name) >= 2 }) typed else null) }

    val refHere = (oldRef ?: sibling)?.takeIf { it.classId == classId }
    var subjectId by remember(classId) {
        mutableStateOf<String?>(
            refHere?.subjectId?.takeIf { id -> data.subjects.any { it.id == id } }
                ?: data.subjects.firstOrNull { GradeStore.nameKey(it.name) == GradeStore.nameKey(src.bookName) }?.id
                ?: data.subjects.firstOrNull()?.id
        )
    }
    var newSubject by remember(classId) { mutableStateOf(src.bookName.take(60)) }
    val subject = data.subjects.firstOrNull { it.id == subjectId }
    val dateDefault = remember { InboxLogic.defaultDate(r, src) }
    val titleDefault = r.examTitle.take(20)
    var gExamId by remember(classId, subjectId) {
        mutableStateOf<String?>(
            subject?.let { sj ->
                sj.exams.firstOrNull { refHere != null && it.id == refHere.examId && refHere.subjectId == sj.id }?.id
                    ?: sj.exams.firstOrNull {
                        it.title.isNotBlank() && GradeStore.nameKey(it.title) == GradeStore.nameKey(titleDefault) && it.date == dateDefault
                    }?.id
            }
        )
    }
    var date by remember { mutableStateOf(GradeFmt.showDate(dateDefault)) }
    var title by remember { mutableStateOf(titleDefault) }

    var confirmZero by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val studentName: String = selId?.let { id -> data.students.firstOrNull { it.id == id }?.name } ?: newName?.trim().orEmpty()
    val subjectName: String = subject?.name ?: newSubject.trim()
    val dateOk = gExamId != null || GradeFmt.normalizeDate(date) != null
    val canConfirm = studentName.isNotBlank() && subjectName.isNotBlank() && dateOk && finalScore != null

    fun doConfirm() {
        val v = finalScore ?: return
        ResultStore.setQScores(context, r.id, qScores)
        if (Math.abs(v - auto) >= 0.005) ResultStore.setScore(context, r.id, v)
        GradeStore.setActive(context, classId)
        val ref = GradeStore.registerOne(
            context, classId, selId, studentName, subject?.id, newSubject, gExamId,
            GradeFmt.normalizeDate(date) ?: dateDefault, title, v
        )
        if (ref == null) {
            Toast.makeText(context, "ثبت انجام نشد؛ نام درس و دانش‌آموز را بررسی کنید", Toast.LENGTH_SHORT).show()
            return
        }
        // اگر قبلاً جای دیگری ثبت شده بود (دانش‌آموز، درس یا آزمونِ دیگر)، نمرهٔ قبلی از آنجا برداشته می‌شود
        if (oldRef != null && (oldRef.classId != ref.classId || oldRef.subjectId != ref.subjectId ||
                oldRef.examId != ref.examId || oldRef.studentId != ref.studentId)
        ) GradeStore.unregister(context, oldRef)
        ResultStore.setReg(context, r.id, ref)
        Toast.makeText(context, "✅ نمرهٔ ${ref.studentName} ثبت شد", Toast.LENGTH_SHORT).show()
        onNext(nextPendingId(context, books, r.id))
    }

    val cs = MaterialTheme.colorScheme
    val strongTick = rememberStrongTick()
    val step1Done = exam == null || !ev.fromExam || manual || ev.ungraded == 0
    val step2Done = studentName.isNotBlank()
    val step3Done = subjectName.isNotBlank() && dateOk
    val suggestedId = remember(data.students, typed) { InboxLogic.autoPick(data.students, typed)?.id }

    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(Ds.spaceLg),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ManageHeader(title = "بررسی نتیجه", crumb = "معلم ‹ ورود آزمون‌های پاسخ داده شده", onBack = onBack)

            // تحلیل همین آزمون (فقط وقتی خودِ آزمون روی گوشی هست)
            val analysisKey = remember(stored.result.id) {
                InboxLogic.groups(allStored, books, sentList)
                    .firstOrNull { g -> g.source.exam != null && g.items.any { it.result.id == stored.result.id } }?.key
            }
            if (analysisKey != null) {
                androidx.compose.material3.OutlinedButton(
                    onClick = { onOpenAnalysis(analysisKey) },
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) { Text("📊 تحلیل این آزمون و سوال‌های سخت") }
            }

            // ---------- خلاصه ----------
            HeroCard {
                    Text("نامی که دانش‌آموز نوشته", color = Color.White.copy(alpha = 0.8f), fontSize = Ds.fsCaption)
                    Text(r.studentName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = Ds.fsXl)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "آزمون «${r.examTitle}»" + (if (r.finishedAt > 0L) " • " + PersianDate.format(r.finishedAt) else ""),
                        color = Color.White.copy(alpha = 0.9f), fontSize = Ds.fsSmall, lineHeight = 19.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val chip = Color.White.copy(alpha = 0.2f)
                        Pill("⏱ " + GradeFmt.fa(ResultLogic.durationText(r.durationSec)), chip, Color.White)
                        Pill(GradeFmt.fa(r.order.size.toString()) + " سوال", chip, Color.White)
                        if (ev.fromExam) Pill(GradeFmt.fa(ev.percent.toString()) + "٪", chip, Color.White)
                    }
                    Spacer(Modifier.height(14.dp))
                    val animScore = animatedNumber((finalScore ?: 0.0).toFloat())
                    val settled = finalScore == null || Math.abs(animScore - finalScore.toFloat()) < 0.005f
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            if (finalScore == null) "—"
                            else if (settled) GradeFmt.fa(shownScore)
                            else GradeFmt.fa(String.format(java.util.Locale.US, "%.1f", animScore)),
                            color = Color.White, fontWeight = FontWeight.Bold, fontSize = 46.sp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("از ۲۰", color = Color.White.copy(alpha = 0.85f), fontSize = Ds.fsHeading, modifier = Modifier.padding(bottom = Ds.spaceSm))
                    }
                    if (ev.ungraded > 0 && !manual) {
                        Text(
                            "${GradeFmt.fa(ev.ungraded.toString())} سوال تشریحی هنوز نمره ندارد",
                            color = Color.White.copy(alpha = 0.9f), fontSize = Ds.fsCaption
                        )
                    }
            }

            // ---------- نوار گام‌ها ----------
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StepChip("نمره‌دهی", step1Done, Modifier.weight(1f))
                StepChip("دانش‌آموز", step2Done, Modifier.weight(1f))
                StepChip("درس و آزمون", step3Done, Modifier.weight(1f))
            }

            if (oldRef != null) {
                val now = GradeStore.currentScore(context, oldRef)
                val same = now != null && Math.abs(now - oldRef.score20) < 0.005
                val tone = if (same) Tones.success() else Tones.error()
                Text(
                    if (same) "✅ در دفتر ثبت شده: ${describeRef(context, oldRef)} (نمره ${GradeFmt.score(oldRef.score20)})"
                    else "⚠️ این نتیجه قبلاً ثبت شده بود، ولی نمرهٔ آن در دفتر تغییر کرده یا پاک شده است. دوباره تأیید کنید تا یکی شوند.",
                    color = tone.content, fontSize = Ds.fsSmall, lineHeight = 21.sp,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Ds.radiusMd)).background(tone.container).padding(Ds.spaceMd)
                )
            }

            // ---------- ۱) پاسخ‌ها و نمره‌دهی ----------
            FoldCard(icon = "📝", title = "پاسخ‌ها و نمره‌دهی", startOpen = ev.ungraded > 0) {
                if (exam == null || !ev.fromExam) {
                    val tone = Tones.error()
                    Text(
                        "این آزمون (یا نسخهٔ فعلی‌اش) روی این گوشی نیست؛ پاسخ‌ها دیده نمی‌شود و نمرهٔ اعلام‌شدهٔ دانش‌آموز نشان داده می‌شود. اگر لازم است، نمرهٔ نهایی را پایین خودتان بنویسید.",
                        color = tone.content, fontSize = Ds.fsSmall, lineHeight = 20.sp,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Ds.radiusMd)).background(tone.container).padding(Ds.spaceMd)
                    )
                } else {
                    if (ev.changed > 0) {
                        val tone = Tones.warn()
                        Text(
                            "⚠️ ${GradeFmt.fa(ev.changed.toString())} سوال بعد از ارسال تغییر کرده یا حذف شده و در نمره حساب نشد.",
                            color = tone.content, fontSize = Ds.fsCaption, lineHeight = 18.sp,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Ds.radiusMd)).background(tone.container).padding(Ds.spaceMd)
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    val resolved = ResultLogic.resolve(r, exam)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (i in r.order.indices) {
                            val q = resolved?.get(i) ?: continue
                            val w = q.weight
                            if (q.isTest) {
                                val chosen = r.chosen[i]
                                val answered = chosen in q.options.indices
                                val ok = chosen == q.correct
                                val given = if (answered) "${GradeFmt.fa((chosen + 1).toString())}) ${q.options[chosen]}" else "بی‌پاسخ"
                                val tone = if (ok) Tones.success() else if (answered) Tones.error() else Tones.warn()
                                Column(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Ds.radiusMd)).background(tone.container).padding(Ds.spaceMd)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("سوال ${GradeFmt.fa((i + 1).toString())}", fontSize = Ds.fsSmall, fontWeight = FontWeight.Bold, color = tone.content)
                                        Spacer(Modifier.weight(1f))
                                        Text(
                                            if (ok) "✓ درست" else if (answered) "✗ نادرست" else "○ بی‌پاسخ",
                                            fontSize = Ds.fsCaption, fontWeight = FontWeight.Bold, color = tone.content
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    RichText(text = q.q, color = tone.content, fontSize = Ds.fsBody, lineHeight = 22.sp)
                                    Spacer(Modifier.height(8.dp))
                                    Text("پاسخ دانش‌آموز: $given", fontSize = Ds.fsSmall, lineHeight = 20.sp, fontWeight = FontWeight.Bold, color = tone.content)
                                    if (!ok) Text("پاسخ درست: ${q.answerText}", fontSize = Ds.fsSmall, lineHeight = 20.sp, color = tone.content)
                                }
                            } else {
                                val answer = r.textAt(i)
                                var fieldText by remember(r.id, i) {
                                    mutableStateOf(qScores[i]?.let { ResultLogic.scoreText(it) } ?: "")
                                }
                                val half = Math.round(w / 2.0 * 100.0) / 100.0
                                val graded = qScores[i] != null
                                Column(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Ds.radiusMd))
                                        .border(1.dp, cs.outlineVariant, RoundedCornerShape(Ds.radiusMd)).padding(Ds.spaceMd)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("سوال ${GradeFmt.fa((i + 1).toString())}", fontSize = Ds.fsSmall, fontWeight = FontWeight.Bold, color = cs.onSurface)
                                        Spacer(Modifier.width(8.dp))
                                        Pill("✍️ تشریحی", cs.secondaryContainer, cs.onSecondaryContainer)
                                        Spacer(Modifier.weight(1f))
                                        Pill(GradeFmt.fa(ResultLogic.scoreText(w)) + " نمره", cs.surfaceVariant, cs.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    RichText(text = q.q, color = cs.onSurface, fontSize = Ds.fsBody, lineHeight = 22.sp)
                                    Spacer(Modifier.height(10.dp))
                                    Text("پاسخ دانش‌آموز", fontSize = Ds.fsCaption, color = cs.onSurfaceVariant)
                                    Text(
                                        answer.ifBlank { "بی‌پاسخ" },
                                        fontSize = Ds.fsBody, lineHeight = 22.sp,
                                        color = if (answer.isBlank()) cs.onSurfaceVariant else cs.onSurface,
                                        modifier = Modifier.fillMaxWidth().padding(top = 3.dp).clip(RoundedCornerShape(Ds.radiusSm))
                                            .background(cs.surfaceVariant.copy(alpha = 0.6f)).padding(Ds.spaceMd)
                                    )
                                    if (q.a.isNotBlank()) {
                                        val ok = Tones.success()
                                        Spacer(Modifier.height(8.dp))
                                        Text("پاسخ شما (پاسخ‌نامه)", fontSize = Ds.fsCaption, color = cs.onSurfaceVariant)
                                        Text(
                                            q.a, fontSize = Ds.fsSmall, lineHeight = 20.sp, color = ok.content,
                                            modifier = Modifier.fillMaxWidth().padding(top = 3.dp).clip(RoundedCornerShape(Ds.radiusSm))
                                                .background(ok.container).padding(Ds.spaceMd)
                                        )
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedTextField(
                                            value = fieldText,
                                            onValueChange = { t ->
                                                fieldText = t.take(6)
                                                val v = ResultLogic.parseScore(t)
                                                saveScores(if (v == null) qScores - i else qScores + (i to v.coerceAtMost(w)))
                                            },
                                            label = { Text("نمره از ${GradeFmt.fa(ResultLogic.scoreText(w))}") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(Ds.radiusSm),
                                            isError = !graded && answer.isNotBlank(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.weight(1f)
                                        )
                                        ChoicePill("✔ کامل", graded && qScores[i] == w) { fieldText = ResultLogic.scoreText(w); saveScores(qScores + (i to w)) }
                                        ChoicePill("½", graded && qScores[i] == half && half != w) {
                                            fieldText = ResultLogic.scoreText(half); saveScores(qScores + (i to half))
                                        }
                                        ChoicePill("۰", graded && qScores[i] == 0.0) { fieldText = "0"; saveScores(qScores + (i to 0.0)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ---------- ۲) دانش‌آموز ----------
            StepCard("۲", "این نتیجه مالِ کدام دانش‌آموز است؟", step2Done) {
                if (classList.size > 1) {
                    ClassPicker(classes = classList, selectedId = classId, onSelect = { classId = it })
                    Spacer(Modifier.height(10.dp))
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.take(60); showAll = false },
                    label = { Text("🔎 جست‌وجو یا نوشتنِ نام دانش‌آموز") },
                    singleLine = true,
                    shape = RoundedCornerShape(Ds.radiusMd),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                val found = remember(data.students, query, typed) { InboxLogic.searchStudents(data.students, query, typed) }
                // بدون جست‌وجو فقط نام پیشنهادی (یا نزدیک‌ترین‌ها به نام نوشته‌شده) دیده می‌شود؛ بقیه با جست‌وجو پیدا می‌شوند
                val shown: List<GStudent> = if (query.isBlank()) {
                    val sug = found.filter { it.id == suggestedId }
                    if (sug.isNotEmpty()) sug
                    else found.filter { com.example.quizapp.InboxLogic.similarity(typed, it.name) >= 1 }.take(3)
                } else found
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PagedForEach(shown, "pickstudent") { _, st ->
                        PickRow(selId == st.id, st.name, if (st.id == suggestedId) "پیشنهاد" else null) { selId = st.id; newName = null }
                    }
                    if (query.isBlank() && shown.isEmpty() && data.students.isNotEmpty()) {
                        Text("نامی پیشنهاد نشد؛ نام را جست‌وجو کنید.", color = cs.onSurfaceVariant, fontSize = Ds.fsSmall)
                    }
                    if (query.isNotBlank() && found.isEmpty()) {
                        Text("دانش‌آموزی با این نام نیست.", color = cs.onSurfaceVariant, fontSize = Ds.fsSmall)
                    }
                    val addName = (if (query.isBlank()) typed else query).trim()
                    if (addName.isNotEmpty() && data.students.none { GradeStore.nameKey(it.name) == GradeStore.nameKey(addName) }) {
                        PickRow(selId == null && newName != null, "➕ دانش‌آموز تازه: «$addName»") { selId = null; newName = addName }
                    }
                }
            }

            // ---------- ۳) درس و آزمونِ دفتر ----------
            StepCard("۳", "ثبت در کدام درس و آزمون؟", step3Done) {
                Text("درس", color = cs.onSurfaceVariant, fontSize = Ds.fsCaption)
                Spacer(Modifier.height(6.dp))
                PillRow {
                    data.subjects.forEach { s -> ChoicePill(s.name, subjectId == s.id) { subjectId = s.id } }
                    ChoicePill("➕ درس تازه", subjectId == null) { subjectId = null }
                }
                if (subject == null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newSubject, onValueChange = { newSubject = it.take(60) },
                        label = { Text("نام درس") }, singleLine = true, shape = RoundedCornerShape(Ds.radiusMd),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text("آزمون در دفتر", color = cs.onSurfaceVariant, fontSize = Ds.fsCaption)
                Spacer(Modifier.height(6.dp))
                PillRow {
                    (subject?.exams?.sortedByDescending { it.date }.orEmpty()).forEach { e ->
                        ChoicePill(
                            GradeFmt.showDate(e.date) + (if (e.title.isNotBlank()) " · " + e.title else ""),
                            gExamId == e.id
                        ) { gExamId = e.id }
                    }
                    ChoicePill("➕ آزمون تازه", gExamId == null) { gExamId = null }
                }
                if (gExamId == null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = date, onValueChange = { date = it.take(10) },
                        label = { Text("تاریخ (مثل ۱۴۰۵/۰۹/۱۳)") }, singleLine = true,
                        shape = RoundedCornerShape(Ds.radiusMd),
                        isError = GradeFmt.normalizeDate(date) == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = title, onValueChange = { title = it.take(20) },
                        label = { Text("عنوان آزمون (اختیاری)") }, singleLine = true, shape = RoundedCornerShape(Ds.radiusMd),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                }
            }

            // ---------- نمرهٔ نهایی ----------
            StepCard("۴", "نمرهٔ نهایی", finalScore != null && step1Done) {
                if (ev.ungraded > 0 && !manual) {
                    val tone = Tones.warn()
                    Text(
                        "✍️ ${GradeFmt.fa(ev.ungraded.toString())} سوال تشریحی هنوز نمره ندارد (در بخش «پاسخ‌ها و نمره‌دهی» نمره بدهید).",
                        color = tone.content, fontSize = Ds.fsSmall, lineHeight = 19.sp,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Ds.radiusMd)).background(tone.container).padding(Ds.spaceMd)
                    )
                    Spacer(Modifier.height(10.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = shownScore,
                        onValueChange = { manual = true; scoreText = it.take(6) },
                        label = { Text("نمره (از ۲۰)") },
                        singleLine = true,
                        shape = RoundedCornerShape(Ds.radiusMd),
                        isError = finalScore == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    if (manual) {
                        TextButton(onClick = {
                            manual = false
                            ResultStore.setScore(context, r.id, null)
                        }) { Text("↺ خودکار (${GradeFmt.fa(ResultLogic.scoreText(auto))})") }
                    }
                }
            }

            OutlinedButton(
                onClick = { confirmDelete = true },
                shape = RoundedCornerShape(Ds.radiusMd),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { AliveIcon("🗑", size = 20) }
            Spacer(Modifier.height(4.dp))
        }

        // ---------- نوار پایین: خلاصه و تأیید ----------
        Surface(color = cs.surface, shadowElevation = Ds.barElevation) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Ds.spaceLg, vertical = 10.dp)) {
                Text(
                    if (canConfirm) "«$studentName» ← $subjectName ← ${GradeFmt.fa(shownScore)} از ۲۰"
                    else "دانش‌آموز، درس، آزمون و نمره را کامل کنید",
                    color = if (canConfirm) cs.primary else cs.onSurfaceVariant,
                    fontSize = Ds.fsSmall, lineHeight = 20.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth().padding(bottom = Ds.spaceSm)
                )
                Button(
                    onClick = { strongTick(); if (ev.ungraded > 0 && !manual) confirmZero = true else doConfirm() },
                    enabled = canConfirm,
                    shape = RoundedCornerShape(Ds.radiusMd),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                ) { Text(if (oldRef != null) "✅ تأیید دوباره و ثبت" else "✅ تأیید و ثبت نمره", fontSize = Ds.fsTitle, fontWeight = FontWeight.Bold) }
            }
        }
    }

    if (confirmZero) {
        AlertDialog(
            onDismissRequest = { confirmZero = false },
            title = { Text("سوال بی‌نمره") },
            text = { Text("${GradeFmt.fa(ev.ungraded.toString())} سوال تشریحی نمره ندارد و صفر حساب می‌شود. همین‌طور ثبت شود؟") },
            confirmButton = { TextButton(onClick = { confirmZero = false; doConfirm() }) { Text("بله، ثبت شود") } },
            dismissButton = { TextButton(onClick = { confirmZero = false }) { Text("برگردم و نمره بدهم") } }
        )
    }
    if (confirmDelete) {
        val undo = LocalUndo.current
        ConfirmDeleteDialog(
            title = "آیا مطمئن هستید؟",
            message = "نتیجهٔ «${r.studentName}» حذف می‌شود. چند ثانیه فرصت دارید برش گردانید." +
                (if (oldRef != null) " نمره‌ای که در دفتر ثبت شده دست‌نخورده می‌ماند." else ""),
            onConfirm = {
                confirmDelete = false
                val next = nextPendingId(context, books, r.id)
                undo.offer("نتیجهٔ «${r.studentName}» حذف شد") { ResultStore.restore(context, stored) }
                ResultStore.remove(context, r.id)
                onNext(next)
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

/** نتیجهٔ منتظرِ بعدی در همان آزمون (برای «تأیید و بعدی»)؛ null اگر نمانده است */
private fun nextPendingId(context: Context, books: List<Book>, currentId: String): String? {
    val groups = InboxLogic.groups(ResultStore.loadAll(context), books, SentStore.loadAll(context))
    val g = groups.firstOrNull { grp -> grp.items.any { it.result.id == currentId } } ?: return null
    return g.items.firstOrNull { it.reg == null && it.result.id != currentId }?.result?.id
}
