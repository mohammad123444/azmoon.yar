package com.example.quizapp.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Alignment
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.Book
import com.example.quizapp.Exam
import com.example.quizapp.PersianDate
import com.example.quizapp.ExamStore
import com.example.quizapp.ExamText
import com.example.quizapp.OptionParser
import com.example.quizapp.Question
import com.example.quizapp.QuestionParser
import com.example.quizapp.ui.theme.GreenPrimary

/** پنل مدیریت — مرحلهٔ ۳: افزودن یا ویرایش آزمون (نام، سوال‌ها، پاسخ‌ها) */
@Composable
fun ExamEditorScreen(
    books: List<Book>,
    bookName: String,
    chapter: String,
    originalKey: String?,
    onBooksChange: (List<Book>) -> Unit,
    onDone: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val book = books.firstOrNull { it.name == bookName }
    val original = book?.exams?.firstOrNull { it.key == originalKey }

    var title by rememberSaveable(originalKey) { mutableStateOf(original?.title ?: "") }
    // آزمون تازه: تا وقتی نام را خودتان دست نزده‌اید، نام پیش‌فرض (تستی ۱، تشریحی ۲، ...) خودکار نوشته می‌شود
    var titleEdited by rememberSaveable(originalKey) { mutableStateOf(originalKey != null) }
    var questionsText by rememberSaveable(originalKey) {
        mutableStateOf(original?.let { ExamText.numbered(it.questions.map { q -> OptionParser.editorQuestionText(q) }) } ?: "")
    }
    var answersText by rememberSaveable(originalKey) {
        mutableStateOf(original?.let { ExamText.numbered(it.questions.map { q -> OptionParser.editorAnswerText(q) }) } ?: "")
    }

    var analysisText by rememberSaveable(originalKey) {
        mutableStateOf(original?.let { ExamText.numberedSparse(it.questions.map { q -> q.analysis }) } ?: "")
    }

    // پیش‌نمایش پیش‌فرض بسته است
    var showPreview by rememberSaveable { mutableStateOf(false) }
    var reviewAll by rememberSaveable { mutableStateOf(false) }

    val questionItems = QuestionParser.parseItems(questionsText)
    // خط‌های یادداشتِ پایان پاسخ‌ها («تکمیل‌شده توسط هوش مصنوعی: ...»، «مغایرت: ...») جزو پاسخ‌ها حساب نمی‌شوند
    val answerSplit = com.example.quizapp.AiReply.splitNotes(answersText)
    val aiNotes = answerSplit.second
    // «| منبع: صفحهٔ N» آخر هر پاسخ جدا می‌شود (فقط برای معلم؛ جزو پاسخ نیست)
    // «| بخش: ... | نسبت: ...» (برچسب مقایسه با تحلیل معلم) هم پیش از منبع جدا می‌شود
    val tagSplit = com.example.quizapp.AiReply.splitTags(answerSplit.first)
    val tagMap = tagSplit.second
    val sourceSplit = com.example.quizapp.AiReply.splitSources(tagSplit.first)
    val sources = sourceSplit.second
    val answerItems = QuestionParser.parseItems(sourceSplit.first, compact = true)
    // جفت‌کردن بر اساس شماره: پاسخ n فقط به سوال n وصل می‌شود
    val pairing = QuestionParser.pair(questionItems, answerItems)
    val pairs = pairing.pairs
    val pairError = pairing.error
    // پاسخ تحلیلی اختیاری: به شمارهٔ سوال وصل می‌شود
    val aligned = QuestionParser.alignOptional(questionItems, QuestionParser.parseItems(analysisText))
    val analysisError = aligned.error

    // سوالِ دارای چهار گزینه (الف ب ج د / A B C D / 1 2 3 4) که پاسخش مشخص باشد «تستی» می‌شود؛ بقیه تشریحی‌اند
    val built = pairs.map { (q, a) -> OptionParser.build(q, a) }
    val testCount = built.count { it.isTest }

    // نام پیش‌فرض بر اساس نوع سوال‌ها و شمارهٔ آزمون‌های ثبت‌شدهٔ همین فصل
    val kindName = when {
        built.isEmpty() -> ""
        built.all { it.isTest } -> "تستی"
        built.none { it.isTest } -> "تشریحی"
        else -> "تستی تشریحی"
    }
    val autoTitle = if (kindName.isEmpty()) "" else kindName + " " + persianDigits(nextExamNumber(book, chapter, kindName))
    LaunchedEffect(autoTitle) {
        if (!titleEdited && autoTitle.isNotEmpty()) title = autoTitle
    }
    val effTitle = title.trim().ifBlank { autoTitle }
    val canSave = effTitle.isNotBlank() && pairs.isNotEmpty() && pairError == null && analysisError == null
    val unresolvedCount = built.count { it.unresolved }
    val errTone = com.example.quizapp.ui.theme.Tones.error()
    val warnTone = com.example.quizapp.ui.theme.Tones.warn()
    val okTone = com.example.quizapp.ui.theme.Tones.success()

    // مواردِ مشکوک برای «بررسی پیش از ذخیره»: شمارهٔ سوال ← فهرست برچسب‌ها
    val aiNums = aiNotes.filter { it.kind == "ai" }.flatMap { it.numbers }.toSet()
    val mismatchNums = aiNotes.filter { it.kind == "mismatch" }.flatMap { it.numbers }.toSet()
    fun numOf(i: Int): Int = questionItems.getOrNull(i)?.number ?: (i + 1)
    // منبع هر سوال: از متن پاسخ‌ها؛ اگر نبود، منبعِ ثبت‌شدهٔ همان سوال در آزمون قبلی
    fun sourceOf(i: Int, stem: String): String =
        sources[numOf(i)] ?: original?.questions?.firstOrNull { it.q == stem }?.source.orEmpty()
    // اعتبارسنجی «منبع» و قالب برچسب‌ها (AiValidate.kt): خرابیِ بی‌صدا به هشدار تبدیل می‌شود
    val sentPages = remember(bookName, originalKey) {
        if (originalKey == null) com.example.quizapp.PendingAi.pages(context, bookName) else null
    }
    val sourceIssues = com.example.quizapp.SourceCheck.issues(sources, sentPages)
    val sourceUnparsed = com.example.quizapp.SourceCheck.looksUnparsed(sourceSplit.first)
    val tagReport = com.example.quizapp.TagCheck.analyze(answerSplit.first)
    val flagged = built.mapIndexedNotNull { i, b ->
        val n = numOf(i)
        val tags = mutableListOf<String>()
        if ((listOf(b.stem, b.answer) + b.options).any { it.contains("[؟]") || it.contains("[?]") }) tags.add("❓ ناخوانا ([؟])")
        if (n in aiNums) tags.add("🤖 پاسخ را هوش مصنوعی نوشته")
        if (n in mismatchNums) tags.add("≠ مغایرت با پاسخ دست‌نویس")
        if (b.unresolved) tags.add("گزینه به پاسخ وصل نشد")
        if (sources.isNotEmpty() && n !in sources) tags.add("📖 منبع ندارد")
        when (sourceIssues[n]) {
            com.example.quizapp.SourceIssue.NO_PAGE -> tags.add("📖 در منبع شمارهٔ صفحه نیست")
            com.example.quizapp.SourceIssue.INVALID -> tags.add("📖 شمارهٔ صفحهٔ منبع نامعتبر است")
            com.example.quizapp.SourceIssue.OUT_OF_RANGE -> tags.add("📖 منبع بیرون از صفحه‌های ارسال‌شده است (${sentPages?.first}–${sentPages?.last})")
            null -> {}
        }
        if (tags.isEmpty()) null else n to tags
    }

    // فرمول نامطمئن ([؟] که هوش مصنوعی گذاشته) یا ناتمام ($ بدون جفت، آکولاد ناقص): شمارهٔ سوال‌ها
    val formulaIssues = remember(built.map { it.stem + it.options.joinToString() + it.answer }) {
        built.mapIndexedNotNull { i, b ->
            val parts = listOf(b.stem, b.answer) + b.options
            val bad = parts.any { it.contains("[؟]") || it.contains("[?]") || com.example.quizapp.MathText.brokenFormula(it) }
            if (bad) i + 1 else null
        }
    }

    // خواسته‌شدهٔ «شبیه‌سازی آزمون معلم»: برای آزمونِ تازه، آنچه هنگام ارسال نوشته شده (تا ۴۸ ساعت)؛ برای آزمونِ ذخیره‌شده،
    // آنچه همراه خودِ آزمون ذخیره شده است. هنگام ذخیره به آزمون چسبانده می‌شود و در پشتیبان هم می‌آید.
    val simRecord = remember(bookName, originalKey) {
        if (originalKey == null) com.example.quizapp.PendingAi.simRecord(context, bookName) else original?.sim
    }
    val expectCounts = simRecord?.counts
    // برچسب هر سوال: از پاسخ‌های چسبانده‌شده؛ اگر نبود، برچسبِ ذخیره‌شدهٔ همان سوال در آزمون قبلی
    fun tagOf(i: Int, stem: String): com.example.quizapp.QuestionTag =
        tagMap[numOf(i)] ?: original?.questions?.firstOrNull { it.q == stem }?.tag ?: com.example.quizapp.QuestionTag()
    val actualCounts = run {
        val tf = built.count { !it.isTest && (it.answer.trim() == "درست" || it.answer.trim() == "نادرست") }
        val blank = built.count { !it.isTest && !(it.answer.trim() == "درست" || it.answer.trim() == "نادرست") && (it.stem.contains("...") || it.stem.contains("…") || it.stem.contains("___")) }
        listOf(testCount, blank, tf, built.size - testCount - blank - tf)
    }
    val countDiffs = expectCounts?.let { ex ->
        val names = listOf("تستی", "جای‌خالی", "درست/نادرست", "تشریحی")
        names.indices.filter { ex[it] != actualCounts[it] }.map { "${names[it]}: خواسته‌شده ${ex[it]}، موجود ${actualCounts[it]}" }
    }.orEmpty()

    // مقایسهٔ توزیع «بخش‌های کتاب» و «نسبت به کتاب» با تحلیل نمونه؛ وقتی برچسب‌ها آمده باشند
    val distExpect = simRecord?.expect
    val partCmp = distExpect?.let { ex ->
        com.example.quizapp.SpecCompare.compare(ex.parts, built.indices.map { tagOf(it, built[it].stem).part }, built.size)
    }
    val relCmp = distExpect?.let { ex ->
        com.example.quizapp.SpecCompare.compareRelations(ex.relations, built.indices.map { tagOf(it, built[it].stem).relation }, built.size)
    }
    // سبک تستی‌ها (سوال منفی، «همهٔ موارد/هیچ‌کدام»، بلندترین بودنِ گزینهٔ درست)؛ از خودِ متن سوال‌ها حساب می‌شود
    val styleFind = distExpect?.let { ex ->
        com.example.quizapp.SpecCompare.styleFindings(
            com.example.quizapp.SpecCompare.styleStats(built.filter { it.isTest }.map { Triple(it.stem, it.options, it.correct) }), ex
        )
    }.orEmpty()
    var distOpen by rememberSaveable { mutableStateOf(false) }

    // هشدار سوال تکراری: با سوال‌های ثبت‌شدهٔ همین فصل و میان سوال‌های تازه مقایسه می‌شود
    val dupHits = remember(built.map { it.stem }, book, chapter, originalKey) {
        com.example.quizapp.DuplicateCheck.find(book, chapter, originalKey, built.map { it.stem })
    }

    // اگر جواب هوش مصنوعی از قبل کپی شده، پیشنهاد چسباندن با یک لمس
    var clipSuggestion by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (originalKey == null && questionsText.isBlank()) {
            try {
                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                val raw = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                if (raw.isNotBlank() && com.example.quizapp.AiReply.place(raw, "", "", "") != null) clipSuggestion = true
            } catch (e: Exception) { }
        }
    }

    // تاریخ بارگذاری: سوالی که قبلاً ذخیره شده تاریخ خودش را نگه می‌دارد، سوال تازه «جدید» است
    fun savedDate(q: String): Long? = original?.questions?.firstOrNull { it.q == q }?.addedAt

    // چسباندن جواب هوش مصنوعی از کلیپ‌بورد در کادرهای سوال/پاسخ/تحلیل
    fun pasteAi() {
        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val raw = try {
            cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        } catch (e: Exception) { "" }
        val placement = if (raw.isBlank()) null
        else com.example.quizapp.AiReply.place(raw, questionsText, answersText, analysisText)
        if (placement == null) {
            Toast.makeText(
                context,
                if (raw.isBlank()) "چیزی کپی نشده است؛ جواب هوش مصنوعی را کپی کنید و دوباره بزنید"
                else "بخش سوال/پاسخ در متن کپی‌شده پیدا نشد (یا هر سه کادر پر است)",
                Toast.LENGTH_LONG
            ).show()
        } else {
            questionsText = placement.questions
            answersText = placement.answers
            analysisText = placement.analysis
            Toast.makeText(
                context,
                "جایگذاری شد: " + placement.placed.joinToString("، ") { com.example.quizapp.AiReply.label(it) },
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // آمدن از پیشنهاد «جواب هوش مصنوعی آماده است»: جواب خودکار چسبانده می‌شود
    LaunchedEffect(Unit) {
        if (com.example.quizapp.PendingAi.autoPaste) {
            com.example.quizapp.PendingAi.autoPaste = false
            if (originalKey == null && questionsText.isBlank()) pasteAi()
        }
    }

    // دریافت یک بخش از کلیپ‌بورد (سوال، پاسخ یا پاسخ تحلیلی) و گذاشتن آن فقط در کادر همان بخش
    fun fetchPart(kind: com.example.quizapp.AiKind) {
        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val raw = try {
            cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        } catch (e: Exception) { "" }
        val chunks = com.example.quizapp.AiReply.split(raw)
        if (chunks.isEmpty()) {
            Toast.makeText(context, "چیزی کپی نشده است؛ متن را کپی کنید و دوباره بزنید", Toast.LENGTH_LONG).show()
            return
        }
        val order = listOf(com.example.quizapp.AiKind.QUESTIONS, com.example.quizapp.AiKind.ANSWERS, com.example.quizapp.AiKind.ANALYSIS)
        val text = (chunks.firstOrNull { (it.kind ?: com.example.quizapp.AiReply.classify(it.text)) == kind }
            ?: if (chunks.size == 1) chunks[0] else chunks.getOrNull(order.indexOf(kind)) ?: chunks[0]).text
        when (kind) {
            com.example.quizapp.AiKind.QUESTIONS -> questionsText = text
            com.example.quizapp.AiKind.ANSWERS -> answersText = text
            com.example.quizapp.AiKind.ANALYSIS -> analysisText = text
        }
        Toast.makeText(context, com.example.quizapp.AiReply.label(kind) + " دریافت شد", Toast.LENGTH_SHORT).show()
    }

    // ذخیرهٔ آزمون؛ هم دکمهٔ بالا و هم دکمهٔ پایین صفحه از همین استفاده می‌کنند
    fun saveExam() {
        val newTitle = effTitle
        val newKey = Exam.keyOf(chapter, newTitle)
        val duplicate = book?.exams?.any { it.key == newKey && it.key != originalKey } == true
        if (duplicate) {
            Toast.makeText(context, "آزمونی با این نام در این فصل هست", Toast.LENGTH_LONG).show()
        } else {
            val now = System.currentTimeMillis()
            val exam = Exam(
                newTitle,
                built.mapIndexed { i, bq ->
                    Question(
                        bq.stem,
                        bq.answer,
                        savedDate(bq.stem) ?: now,
                        aligned.values.getOrElse(i) { "" },
                        if (bq.isTest) bq.options else emptyList(),
                        if (bq.isTest) bq.correct else -1,
                        source = sourceOf(i, bq.stem),
                        tag = tagOf(i, bq.stem)
                    )
                },
                chapter = chapter,
                sim = simRecord
            )
            onBooksChange(ExamStore.saveExam(books, bookName, originalKey, exam))
            if (originalKey == null && simRecord != null) com.example.quizapp.PendingAi.clearSim(context)
            Toast.makeText(context, "ذخیره شد", Toast.LENGTH_SHORT).show()
            onDone()
        }
    }


    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(Ds.spaceLg)
    ) {
        TextAction("بازگشت", onBack, tone = IconTone.PLAIN)
        Text(
            if (chapter.isBlank()) "کتاب: $bookName" else "کتاب: $bookName — فصل: $chapter",
            color = MaterialTheme.colorScheme.outline
        )
        HeaderTitleEffect(if (originalKey == null) "افزودن آزمون" else "ویرایش آزمون")
        Spacer(Modifier.height(10.dp))

        // دکمه‌های دریافت: تا وقتی کادرشان خالی است سبز؛ پر که شد به رنگ پس‌زمینه برمی‌گردند
        @Composable
        fun RowScope.FetchButton(label: String, kind: com.example.quizapp.AiKind, filled: Boolean) {
            Button(
                onClick = { fetchPart(kind) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                border = if (filled) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (filled) MaterialTheme.colorScheme.background else GreenPrimary,
                    contentColor = if (filled) MaterialTheme.colorScheme.onBackground else Color.White
                )
            ) {
                Text(label, fontSize = Ds.fsSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FetchButton("چسباندن سوال", com.example.quizapp.AiKind.QUESTIONS, questionsText.isNotBlank())
            FetchButton("چسباندن پاسخ", com.example.quizapp.AiKind.ANSWERS, answersText.isNotBlank())
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FetchButton("چسباندن پاسخ تحلیلی", com.example.quizapp.AiKind.ANALYSIS, analysisText.isNotBlank())
            Button(
                onClick = { saveExam() },
                enabled = canSave,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
            ) { Text("ذخیره", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) }
        }
        if (!canSave) {
            Spacer(Modifier.height(6.dp))
            Text(
                when {
                    pairs.isEmpty() -> "برای ذخیره: سوال‌ها و پاسخ‌ها را بچسبانید."
                    pairError != null || analysisError != null -> "برای ذخیره: خطای قرمزِ پایین را برطرف کنید."
                    else -> "برای ذخیره: نام آزمون را بنویسید."
                },
                fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.outline
            )
        }
        if (formulaIssues.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = errTone.container)
            ) {
                Column(modifier = Modifier.padding(Ds.spaceMd)) {
                    Text(
                        "❗ فرمول سوال ${formulaIssues.take(8).joinToString("، ")}" +
                            (if (formulaIssues.size > 8) " و ${formulaIssues.size - 8} مورد دیگر" else "") + " را بررسی کنید",
                        fontWeight = FontWeight.Bold, fontSize = Ds.fsBody, color = errTone.content
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "در پیش‌نمایش ببینید و [؟] را پاک کنید.",
                        fontSize = Ds.fsCaption, lineHeight = 18.sp, color = errTone.content
                    )
                }
            }
        }
        if (dupHits.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = warnTone.container)
            ) {
                Column(modifier = Modifier.padding(Ds.spaceMd)) {
                    Text(
                        "⚠️ ${dupHits.size} سوال شبیه سوال‌های قبلی است",
                        fontWeight = FontWeight.Bold, fontSize = Ds.fsBody, color = warnTone.content
                    )
                    dupHits.take(3).forEach { h ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "سوال ${h.number} ≈ «${h.similar.replace("\n", " ").take(45)}» (${h.where})",
                            fontSize = Ds.fsCaption, lineHeight = 18.sp, color = warnTone.content
                        )
                    }
                    if (dupHits.size > 3) {
                        Text("و ${dupHits.size - 3} مورد دیگر", fontSize = Ds.fsCaption, color = warnTone.content)
                    }
                    Spacer(Modifier.height(4.dp))
                    
                }
            }
        }
        if (built.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            val okColor = flagged.isEmpty() && pairError == null
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = if (okColor) okTone.container else warnTone.container)
            ) {
                Column(modifier = Modifier.padding(Ds.spaceMd)) {
                    Text("🔎 بررسی پیش از ذخیره", fontWeight = FontWeight.Bold, fontSize = Ds.fsBody, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${built.size} سوال  •  تستی: $testCount  •  تشریحی: ${built.size - testCount}  •  پاسخ: ${answerItems.size}",
                        fontSize = Ds.fsSmall, color = MaterialTheme.colorScheme.onSurface
                    )
                    if (countDiffs.isNotEmpty()) {
                        Text(
                            "⚠️ تعداد با خواستهٔ شما نمی‌خواند — " + countDiffs.joinToString(" | "),
                            fontSize = Ds.fsCaption, lineHeight = 18.sp, color = errTone.content
                        )
                    }
                    SpecDistLines(partCmp, relCmp, distOpen, { distOpen = !distOpen }, warnTone, okTone)
                    if (styleFind.isNotEmpty()) {
                        val anyW = styleFind.any { it.warn }
                        Text(
                            (if (anyW) "⚠️ " else "✅ ") + "سبک تستی‌ها: " + (if (anyW) "با نمونه فرق دارد" else "نزدیک نمونه"),
                            fontSize = Ds.fsCaption, lineHeight = 18.sp, color = if (anyW) warnTone.content else okTone.content
                        )
                        styleFind.forEach { f ->
                            Text(
                                (if (f.warn) "• ⚠️ " else "• ") + f.text,
                                fontSize = Ds.fsCaption, lineHeight = 18.sp,
                                color = if (f.warn) warnTone.content else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (distExpect != null && (distExpect.parts.isNotEmpty() || distExpect.relations.isNotEmpty()) && partCmp == null && relCmp == null) {
                        Text(
                            "📊 مقایسه با نمونه انجام نشد: برچسب «بخش / نسبت» در پاسخ‌ها نیست یا کمتر از ${com.example.quizapp.SpecCompare.MIN_TAGGED} سوال برچسب دارد.",
                            fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.outline
                        )
                    }
                    if (sources.isNotEmpty()) {
                        Text(
                            "📖 منبع: ${built.indices.count { sourceOf(it, built[it].stem).isNotBlank() }} از ${built.size} سوال (فقط برای معلم؛ برای دانش‌آموز فرستاده نمی‌شود)",
                            fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (tagReport.status == com.example.quizapp.TagStatus.BROKEN_FORMAT) {
                        Text(
                            "⚠️ در ${tagReport.leftoverLines.size} خط از پاسخ‌ها نشانهٔ «| بخش / نسبت» هست ولی خوانده نشد؛ احتمالاً هوش مصنوعی قالب را عوض کرده. برچسب‌ها را بررسی کنید.",
                            fontSize = Ds.fsCaption, lineHeight = 18.sp, color = warnTone.content
                        )
                    } else if (tagReport.status == com.example.quizapp.TagStatus.PARTIAL && distExpect != null) {
                        Text(
                            "⚠️ فقط ${tagReport.tagged} از ${tagReport.answers} پاسخ برچسب «بخش / نسبت» دارد؛ مقایسه با نمونه ناقص است.",
                            fontSize = Ds.fsCaption, lineHeight = 18.sp, color = warnTone.content
                        )
                    }
                    if (sourceUnparsed.isNotEmpty()) {
                        Text(
                            "⚠️ در ${sourceUnparsed.size} خط از پاسخ‌ها نشانهٔ «منبع» مانده ولی خوانده نشد؛ قالب منبع را بررسی کنید.",
                            fontSize = Ds.fsCaption, lineHeight = 18.sp, color = warnTone.content
                        )
                    }
                    if (questionItems.size != answerItems.size) {
                        Text(
                            "⚠️ تعداد سوال‌ها (${questionItems.size}) با تعداد پاسخ‌ها (${answerItems.size}) برابر نیست.",
                            fontSize = Ds.fsCaption, lineHeight = 18.sp, color = errTone.content
                        )
                    }
                    if (flagged.isEmpty()) {
                        if (pairError == null) Text("✅ مورد مشکوکی پیدا نشد.", fontSize = Ds.fsCaption, color = okTone.content)
                    } else {
                        Spacer(Modifier.height(4.dp))
                        flagged.take(15).forEach { (n, tags) ->
                            Text("• سوال $n: " + tags.joinToString(" · "), fontSize = Ds.fsCaption, lineHeight = 18.sp, color = warnTone.content)
                        }
                        if (flagged.size > 15) Text("و ${flagged.size - 15} مورد دیگر", fontSize = Ds.fsCaption, color = warnTone.content)
                    }
                    TextButton(onClick = { reviewAll = !reviewAll }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                        Text(if (reviewAll) "▲ بستن فهرست سوال‌ها" else "▼ دیدن فهرست کوتاه همهٔ سوال‌ها و پاسخ‌ها", fontSize = Ds.fsCaption)
                    }
                    if (reviewAll) {
                        built.forEachIndexed { i, b ->
                            val ans = if (b.isTest && b.correct in b.options.indices) b.options[b.correct] else b.answer
                            Text(
                                "${numOf(i)}. " + b.stem.trim() + "\n← " + ans.trim() +
                                    sourceOf(i, b.stem).let { if (it.isBlank()) "" else "  (📖 $it)" },
                                fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        EditorCard("سوال، پاسخ و پاسخ تحلیلی") {
            OutlinedTextField(
                value = questionsText,
                onValueChange = { questionsText = it },
                label = { Text("همهٔ سوال‌ها") },
                minLines = 6,
                maxLines = 12,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = answersText,
                onValueChange = { answersText = it },
                label = { Text("همهٔ پاسخ‌ها") },
                minLines = 6,
                maxLines = 12,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = analysisText,
                onValueChange = { analysisText = it },
                label = { Text("پاسخ‌های تحلیلی (اختیاری)") },
                
                minLines = 4,
                maxLines = 12,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(12.dp))

        EditorCard("نام آزمون") {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; titleEdited = true },
                label = { Text("نام آزمون") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(12.dp))

        Button(
            onClick = { saveExam() },
            enabled = canSave,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = GreenPrimary,
                contentColor = Color.White
            )
        ) {
            Text("ذخیره", fontSize = Ds.fsTitle, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))

        // خلاصهٔ وضعیت: سبز اگر درست است، قرمز اگر خطا دارد
        val hasError = pairError != null || analysisError != null
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = if (hasError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
        ) {
            Column(modifier = Modifier.padding(horizontal = Ds.spaceMd, vertical = 10.dp)) {
                val fg = if (hasError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
                Text(
                    "سوال: ${questionItems.size}  •  پاسخ: ${answerItems.size}" +
                        if (pairs.isNotEmpty()) "  •  تستی: $testCount  •  تشریحی: ${pairs.size - testCount}" else "",
                    color = fg,
                    fontWeight = FontWeight.Medium,
                    fontSize = Ds.fsBody
                )
                if (pairError != null) Text(pairError, color = fg, fontSize = Ds.fsSmall)
                if (analysisError != null) Text(analysisError, color = fg, fontSize = Ds.fsSmall)
                if (unresolvedCount > 0) {
                    Text(
                        "⚠️ در $unresolvedCount سوال گزینه هست ولی پاسخ به یکی از گزینه‌ها وصل نشد (مثلاً «ب»)؛ این سوال‌ها تشریحی ذخیره می‌شوند.",
                        color = fg,
                        fontSize = Ds.fsSmall,
                        lineHeight = 20.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        // پیش‌نمایش تاشو: با زدن روی سرِ کادر باز و بسته می‌شود
        if (pairs.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showPreview = !showPreview }
                            .padding(horizontal = Ds.spaceMd, vertical = Ds.spaceMd),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "👁 پیش‌نمایش (${built.size} سوال)",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(if (showPreview) "▲" else "▼", color = MaterialTheme.colorScheme.outline)
                    }
                    if (showPreview) {
                        Column(
                            modifier = Modifier.padding(start = Ds.spaceMd, end = Ds.spaceMd, bottom = Ds.spaceMd),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            built.forEachIndexed { i, bq ->
                                val date = savedDate(bq.stem)
                                val note = aligned.values.getOrElse(i) { "" }
                                val onCard = MaterialTheme.colorScheme.onSurface
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Column(modifier = Modifier.padding(Ds.spaceMd)) {
                                        RichText("${i + 1}. ${bq.stem}", onCard, 14.sp)
                                        Spacer(Modifier.height(4.dp))
                                        if (bq.isTest) {
                                            bq.options.forEachIndexed { oi, o ->
                                                RichText(
                                                    (if (oi == bq.correct) "✔ " else "   ") + "${OptionParser.label(oi)}) $o",
                                                    if (oi == bq.correct) GreenPrimary else onCard,
                                                    13.sp
                                                )
                                            }
                                            Text("نوع: تستی", fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.outline)
                                        } else {
                                            RichText("پاسخ: ${bq.answer}", GreenPrimary, 14.sp)
                                            Text("نوع: تشریحی", fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.outline)
                                        }
                                        if (note.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            RichText("🔍 تحلیل: $note", MaterialTheme.colorScheme.tertiary, 13.sp)
                                        }
                                        sourceOf(i, bq.stem).let { src ->
                                            if (src.isNotBlank()) {
                                                Spacer(Modifier.height(4.dp))
                                                Text("📖 منبع: $src", fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.outline)
                                            }
                                        }
                                        if (date != null) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                "📅 تاریخ بارگذاری: " + PersianDate.format(date),
                                                fontSize = Ds.fsCaption,
                                                color = MaterialTheme.colorScheme.outline
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

    }
}

/** کادرِ بخش‌بندی‌شدهٔ ویرایشگر: عنوان کوچک و محتوا، با رنگ‌های پوسته */
@Composable
private fun EditorCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(Ds.spaceMd)) {
            Text(title, fontSize = Ds.fsBody, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}


/**
 * نتیجهٔ مقایسهٔ آزمونِ ساخته‌شده با تحلیل نمونهٔ معلم: یک خط خلاصه برای «بخش‌های کتاب» و یکی برای «نسبت به کتاب».
 * اگر فاصله زیاد بود (بیش از یک‌چهارم سوال‌ها باید جابه‌جا شوند) هشدار است و با یک لمس سطرهای ناهماهنگ دیده می‌شود.
 */
@Composable
private fun SpecDistLines(
    part: com.example.quizapp.SpecDistResult?,
    rel: com.example.quizapp.SpecDistResult?,
    open: Boolean,
    toggle: () -> Unit,
    warnTone: com.example.quizapp.ui.theme.Tone,
    okTone: com.example.quizapp.ui.theme.Tone
) {
    val items = listOfNotNull(
        part?.let { "بخش‌های کتاب" to it },
        rel?.let { "نسبت به کتاب" to it }
    )
    if (items.isEmpty()) return
    val anyWarn = items.any { it.second.warn }
    items.forEach { (title, r) ->
        val pct = Math.round(r.distance * 100).toInt()
        val missing = r.total - r.tagged
        Text(
            (if (r.warn) "⚠️ " else "✅ ") + title + (if (r.warn) ": با نمونه فرق دارد (حدود ${pct}٪ سوال‌ها جابه‌جا شوند)" else ": نزدیک نمونه") +
                (if (missing > 0) "  •  $missing سوال بی‌برچسب" else ""),
            fontSize = Ds.fsCaption, lineHeight = 18.sp,
            color = if (r.warn) warnTone.content else okTone.content
        )
    }
    TextButton(onClick = toggle, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
        Text(if (open) "▲ بستن مقایسه" else if (anyWarn) "▼ دیدن تفاوت‌ها" else "▼ دیدن مقایسه", fontSize = Ds.fsCaption)
    }
    if (open) {
        items.forEach { (title, r) ->
            Text(title, fontSize = Ds.fsCaption, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            r.rows.forEach { row ->
                Text(
                    (if (row.flagged) "• ⚠️ " else "• ") + com.example.quizapp.SpecCompare.rowText(row),
                    fontSize = Ds.fsCaption, lineHeight = 18.sp,
                    color = if (row.flagged) warnTone.content else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun persianDigits(n: Int): String = n.toString().map { '۰' + (it - '0') }.joinToString("")

/** شمارهٔ بعدیِ آزمونی که نامش «<نوع> <عدد>» است، میان آزمون‌های ثبت‌شدهٔ همین فصل (ارقام فارسی یا لاتین) */
private fun nextExamNumber(book: Book?, chapter: String, kind: String): Int {
    val re = Regex("^" + Regex.escape(kind) + "\\s+([0-9۰-۹]+)$")
    val max = book?.exams.orEmpty().filter { it.chapter == chapter }.mapNotNull { e ->
        re.find(e.title.trim())?.groupValues?.get(1)
            ?.map { if (it in '۰'..'۹') '0' + (it - '۰') else it }?.joinToString("")?.toIntOrNull()
    }.maxOrNull() ?: 0
    return max + 1
}
