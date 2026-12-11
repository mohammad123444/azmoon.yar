package com.example.quizapp.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.quizapp.ExamPrompts
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenLight
import com.example.quizapp.ui.theme.GreenPrimary
import kotlinx.coroutines.launch

/**
 * ارسال بخشی از فایل‌های آزمون / کتاب: از صفحهٔ … تا صفحهٔ … به هر برنامه‌ای (تلگرام، ایتا، واتساپ و ...).
 * در کتابخانه (withPrompts) پیام همراه فایل برای هوش مصنوعی هم با چند انتخاب ساده ساخته می‌شود.
 */
@Composable
fun SendPagesDialog(
    files: List<String>, currentPage: Int, baseName: String, onDismiss: () -> Unit, dir: java.io.File? = null,
    withPrompts: Boolean = false,
    teacherSim: Boolean = false,
    onOpenAnalysis: () -> Unit = {},
    /** شناسهٔ کتابِ کتابخانه (برای پیدا کردن پوشهٔ آزمونِ وصل‌شده به آن)؛ خالی = ناشناخته */
    libId: String = ""
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var total by remember { mutableStateOf(0) }
    var loaded by remember { mutableStateOf(false) }
    var from by remember { mutableStateOf("") }
    var to by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var askOut by remember { mutableStateOf(false) }
    // پیام همراه فایل (فقط در کتابخانه): با انتخاب‌ها ساخته می‌شود و آخرین انتخاب‌ها یادآوری می‌شود
    val prefs = remember { context.getSharedPreferences("library", android.content.Context.MODE_PRIVATE) }
    var tickTest by remember { mutableStateOf(withPrompts && prefs.getBoolean("p_test", false)) }
    var tickEssay by remember { mutableStateOf(withPrompts && prefs.getBoolean("p_essay", false)) }
    var tickAnswers by remember { mutableStateOf(withPrompts && prefs.getBoolean("p_answers", false)) }
    var tickAnalysis by remember { mutableStateOf(withPrompts && prefs.getBoolean("p_analysis", false)) }
    var tickSummary by remember { mutableStateOf(withPrompts && !teacherSim && prefs.getBoolean("p_summary", false)) }
    var tickBlank by remember { mutableStateOf(withPrompts && prefs.getBoolean("p_blank", false)) }
    var tickTf by remember { mutableStateOf(withPrompts && prefs.getBoolean("p_tf", false)) }
    var countTest by remember { mutableStateOf(prefs.getString("p_ntest", "20") ?: "20") }
    var countEssay by remember { mutableStateOf(prefs.getString("p_nessay", "10") ?: "10") }
    var countBlank by remember { mutableStateOf(prefs.getString("p_nblank", "10") ?: "10") }
    var countTf by remember { mutableStateOf(prefs.getString("p_ntf", "10") ?: "10") }
    var promptText by remember { mutableStateOf("") }
    // شبیه‌سازی: null = خودکار (اگر نمونه از فصل‌های دیگر است فقط شیوه‌اش به کار می‌رود)، true = همیشه فقط شیوه، false = موضوع‌های نمونه هم رعایت شود
    var styleOnlyPick by remember { mutableStateOf<Boolean?>(null) }
    // بخش‌هایی که نباید از آن‌ها سوال یا نکته ساخته شود (مثل «بیشتر بدانیم»)؛ آخرین انتخاب یادآوری می‌شود
    // انتخاب‌های «بخش ممنوع» و نمونهٔ معلم برای هر کتاب جدا نگه داشته می‌شود
    val bookKey = remember(baseName) { baseName.hashCode().toString().replace("-", "m") }
    var skipChosen by remember {
        mutableStateOf(
            if (withPrompts) com.example.quizapp.PrefLists.read(prefs, "p_skip_v2@$bookKey", "p_skip@$bookKey", "p_skip")
                .orEmpty().filter { it.isNotBlank() }.toSet()
            else emptySet()
        )
    }
    var skipCustom by remember {
        mutableStateOf(
            if (withPrompts) prefs.getString("p_skip_custom@$bookKey", prefs.getString("p_skip_custom", "")) ?: "" else ""
        )
    }

    // تحلیل‌های ذخیره‌شدهٔ همین کتاب (از «تحلیل آزمون‌های معلم»): شبیه‌سازی فقط نام کتاب و سال را می‌گیرد
    val analyses = remember(baseName) {
        if (teacherSim) {
            com.example.quizapp.TeacherAnalysisStore.migrateLegacy(
                context, com.example.quizapp.LibraryStore.saved(context).map { it.id to it.title }
            )
            com.example.quizapp.TeacherAnalysisStore.forBook(context, baseName).filter { it.analyzed }
        } else emptyList()
    }
    var selectedIds by remember {
        mutableStateOf<Set<String>>(
            run {
                val all = analyses.map { it.id }
                val saved = com.example.quizapp.PrefLists.read(prefs, "sim_sel_v2@$bookKey", "sim_sel@$bookKey")
                val chosen = saved?.filter { it in all }?.toSet().orEmpty()
                if (saved == null || chosen.isEmpty()) all.toSet() else chosen
            }
        )
    }
    // چند سال چطور ترکیب شوند: تازه‌ترها بیشتر (پیش‌فرض)، میانگین ساده، یا فقط آخرین سال
    // سختیِ آزمون بعدی (از بازخوردِ بعد از آزمون؛ اینجا قابل تغییر یا برداشتن است)
    var nextLevel by remember { mutableStateOf(com.example.quizapp.NextLevel.of(prefs.getString(com.example.quizapp.NextLevelStore.key(baseName), null))) }
    var yearMode by remember { mutableStateOf(com.example.quizapp.YearMode.of(prefs.getString("sim_year_mode@$bookKey", null))) }
    val spec: com.example.quizapp.TeacherSpec? = remember(selectedIds, analyses, yearMode) {
        if (teacherSim) com.example.quizapp.TeacherAnalysisStore.mergedBy(analyses.filter { it.id in selectedIds }, yearMode) else null
    }

    // «تنظیمات بیشتر» تا وقتی چیزی انتخاب نشده بسته است تا پنجره شلوغ نباشد

    var moreOpen by remember { mutableStateOf(skipChosen.isNotEmpty() || skipCustom.isNotBlank() || tickSummary) }

    // مقصد جواب هوش مصنوعی (کتاب و فصلِ آزمونی که بعداً ساخته می‌شود)؛ آخرین انتخاب یادآوری می‌شود
    val allBooks = remember { if (withPrompts) com.example.quizapp.ExamStore.load(context) else emptyList() }
    // پوشهٔ وصل‌شده به همین کتابِ کتابخانه پیش‌فرض است؛ وگرنه آخرین انتخاب
    val linkedBook = remember(libId) { com.example.quizapp.ExamStore.bookForLibrary(allBooks, libId) }
    var targetBook by remember {
        mutableStateOf(
            linkedBook?.name
                ?: prefs.getString("t_book", "").orEmpty().takeIf { b -> allBooks.any { it.name == b } }
                ?: allBooks.firstOrNull()?.name.orEmpty()
        )
    }
    var targetChapter by remember {
        mutableStateOf(
            allBooks.firstOrNull { it.name == targetBook }?.let { bk ->
                prefs.getString("t_chapter", "").orEmpty().takeIf { it in bk.pickerChapters } ?: bk.allChapters.firstOrNull().orEmpty()
            }.orEmpty()
        )
    }

    fun skipList(): List<String> =
        SKIP_SECTIONS.filter { it in skipChosen } + skipCustom.split(",", "،", "\n").map { it.trim() }.filter { it.isNotEmpty() }

    // شبیه‌سازی: نقشهٔ موضوع‌های نمونه به همان صفحه‌هایی که فرستاده می‌شود محدود می‌شود (بازهٔ نادرست = بدون محدودیت)
    fun rangeSpec(sp: com.example.quizapp.TeacherSpec?): com.example.quizapp.TeacherSpec? {
        if (sp == null || !teacherSim) return sp
        val a = from.toIntOrNull()
        val b = to.toIntOrNull()
        return if (a != null && b != null && a >= 1 && a <= b) sp.forRange(a, b, styleOnlyPick) else sp
    }

    fun regen(sp: com.example.quizapp.TeacherSpec? = spec) {
        if (!withPrompts) return
        promptText = ExamPrompts.build(
            test = if (tickTest) (countTest.toIntOrNull() ?: 0) else 0,
            essay = if (tickEssay) (countEssay.toIntOrNull() ?: 0) else 0,
            answers = tickAnswers,
            analysis = tickAnalysis,
            summary = tickSummary,
            skip = skipList(),
            blank = if (tickBlank) (countBlank.toIntOrNull() ?: 0) else 0,
            tf = if (tickTf) (countTf.toIntOrNull() ?: 0) else 0,
            spec = if (teacherSim) rangeSpec(sp) else null,
            level = nextLevel
        )
        prefs.edit()
            .putString("p_skip_v2@$bookKey", com.example.quizapp.PrefLists.json(skipChosen)).putString("p_skip_custom@$bookKey", skipCustom)
            .putBoolean("p_test", tickTest).putBoolean("p_essay", tickEssay)
            .putBoolean("p_answers", tickAnswers).putBoolean("p_analysis", tickAnalysis)
            .putBoolean("p_summary", tickSummary)
            .putBoolean("p_blank", tickBlank).putBoolean("p_tf", tickTf)
            .putString("p_ntest", countTest).putString("p_nessay", countEssay)
            .putString("p_nblank", countBlank).putString("p_ntf", countTf)
            .apply()
    }

    // انتخاب سال‌ها: تعدادها از تحلیل پر می‌شوند و معلم می‌تواند در بخش «ساخت» اصلاحشان کند
    fun applySpec(sp: com.example.quizapp.TeacherSpec?) {
        if (sp == null) { regen(null); return }
        val c = sp.counts
        tickSummary = false
        tickTest = (c[com.example.quizapp.SpecType.TEST] ?: 0) > 0
        tickBlank = (c[com.example.quizapp.SpecType.BLANK] ?: 0) > 0
        tickTf = (c[com.example.quizapp.SpecType.TF] ?: 0) > 0
        tickEssay = (c[com.example.quizapp.SpecType.ESSAY] ?: 0) > 0
        c[com.example.quizapp.SpecType.TEST]?.let { countTest = it.coerceIn(1, 200).toString() }
        c[com.example.quizapp.SpecType.BLANK]?.let { countBlank = it.coerceIn(1, 200).toString() }
        c[com.example.quizapp.SpecType.TF]?.let { countTf = it.coerceIn(1, 200).toString() }
        c[com.example.quizapp.SpecType.ESSAY]?.let { countEssay = it.coerceIn(1, 200).toString() }
        regen(sp)
    }
    fun select(ids: Set<String>) {
        selectedIds = ids
        prefs.edit().putString("sim_sel_v2@$bookKey", com.example.quizapp.PrefLists.json(ids)).apply()
        applySpec(com.example.quizapp.TeacherAnalysisStore.mergedBy(analyses.filter { it.id in ids }, yearMode))
    }
    fun selectMode(m: com.example.quizapp.YearMode) {
        yearMode = m
        prefs.edit().putString("sim_year_mode@$bookKey", m.name).apply()
        applySpec(com.example.quizapp.TeacherAnalysisStore.mergedBy(analyses.filter { it.id in selectedIds }, m))
    }
    LaunchedEffect(Unit) {
        // بار اولی که تحلیل هست و هیچ نوع سوالی انتخاب نشده، تعدادها از تحلیل پر می‌شوند
        if (teacherSim && spec != null && !tickTest && !tickBlank && !tickTf && !tickEssay) applySpec(spec) else regen()
    }

    LaunchedEffect(files) {
        total = countExamPages(context, files, dir)
        if (total > 0) {
            from = "1"
            to = total.toString()
            if (teacherSim) regen()
        }
        loaded = true
    }

    val f = from.toIntOrNull()
    val t = to.toIntOrNull()
    val rangeOk = total > 0 && f != null && t != null && f >= 1 && t <= total && f <= t
    val ready = loaded && total > 0

    // در شبیه‌سازی مشخصاتِ تحلیل‌شده و نوع سوال لازم است؛ نمونه‌ها دیگر همراه فایل نمی‌آیند (فقط نام کتاب و سال)
    val simReady = withPrompts && teacherSim && spec != null && promptText.isNotBlank() && !tickSummary

    fun send(pdf: Boolean = false) {
        if (!rangeOk || f == null || t == null) {
            Toast.makeText(context, "صفحه‌ها را درست بنویسید (۱ تا $total)", Toast.LENGTH_LONG).show()
            return
        }
        if (teacherSim && !simReady) {
            Toast.makeText(
                context,
                if (spec == null) "اول در «تحلیل آزمون‌های معلم» برای این کتاب تحلیل بگیرید" else "نوع سوال را انتخاب کنید",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        scope.launch {
            busy = true
            val baseMsg = if (withPrompts && promptText.isNotBlank()) promptText.trim() else baseName
            // «منبع هر سوال» فقط در خروجی متنی (برای چسباندن در برنامه) و وقتی پاسخ خواسته شده
            val srcRule = if (!pdf && withPrompts && promptText.isNotBlank() && tickAnswers && !tickSummary) ExamPrompts.sourceRule(f) else ""
            // شبیه‌سازی: کنار منبعِ هر پاسخ، «بخش» و «نسبت» هم نوشته شود تا بعد از چسباندن با تحلیل نمونه مقایسه شود
            // بخش‌های «سوال نشود» از توزیع و برچسب‌ها و مقایسه کنار گذاشته می‌شوند
            val effSpec = rangeSpec(spec)?.without(skipList())
            val tagRule = if (srcRule.isNotEmpty() && teacherSim && effSpec != null) ExamPrompts.tagRule(effSpec) else ""
            val msg = if (simReady) (if (pdf) ExamPrompts.pdfOutputRules() else "") + baseMsg + srcRule + tagRule else baseMsg + srcRule
            if (withPrompts && promptText.isNotBlank()) {
                try {
                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("prompt", msg))
                    Toast.makeText(context, "پیام کپی شد", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) { }
            }
            val err = shareExamFilesRange(
                context, files, f, t, "ارسال صفحه‌های $f تا $t", msg, dir
            )
            busy = false
            if (err != null) {
                Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            } else {
                if (!pdf && withPrompts && promptText.isNotBlank() && targetBook.isNotBlank()) {
                    prefs.edit().putString("t_book", targetBook).putString("t_chapter", targetChapter).apply()
                    com.example.quizapp.PendingAi.set(context, targetBook, targetChapter)
                    com.example.quizapp.PendingAi.setPages(context, f, t)
                    // تعدادِ خواسته‌شده (تستی، جای‌خالی، درست/نادرست، تشریحی) برای مقایسه در ویرایشگر بعد از چسباندن
                    if (teacherSim && !tickSummary) {
                        fun n(on: Boolean, v: String) = if (on) (v.toIntOrNull() ?: 0) else 0
                        // توزیع بخش‌ها و نسبت‌های تحلیل نمونه برای مقایسه با آزمونِ ساخته‌شده
                        val dist = if (srcRule.isNotEmpty() && effSpec != null) com.example.quizapp.SpecExpect.fromSpec(effSpec) else null
                        com.example.quizapp.PendingAi.saveSim(
                            context, targetBook,
                            listOf(n(tickTest, countTest), n(tickBlank, countBlank), n(tickTf, countTf), n(tickEssay, countEssay)),
                            dist
                        )
                    } else {
                        // ارسالِ بدون شبیه‌سازی: خواسته‌شدهٔ ارسال قبلی نباید به این جواب بچسبد
                        com.example.quizapp.PendingAi.clearSim(context)
                    }
                }
                onDismiss()
            }
        }
    }

    // «تنظیمات بیشتر: بخش‌هایی که سوال نشود»؛ در ارسال عادی داخل کارت پیام و در شبیه‌سازی کارتِ جدا زیر تحلیل معلم
    @Composable
    fun SkipBlock() {
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = { moreOpen = !moreOpen }, modifier = Modifier.fillMaxWidth()) {
            Text(
                (if (moreOpen) "▲ " else "▼ ") + (if (tickSummary) "چه چیزهایی در مرور درس نیاید؟" else "تنظیمات بیشتر: بخش‌هایی که سوال نشود") +
                    (if (skipChosen.isNotEmpty() || skipCustom.isNotBlank()) " ✓" else ""),
                fontSize = Ds.fsSmall
            )
        }
        if (moreOpen) {
            SendLabel(if (tickSummary) "این بخش‌ها در مرور درس نیاید" else "بخش‌هایی که سوال و نکته از آن‌ها ساخته نشود")
            SKIP_SECTIONS.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { name ->
                        SelectChip(name, name in skipChosen, true, Modifier.weight(1f)) {
                            skipChosen = if (name in skipChosen) skipChosen - name else skipChosen + name
                            regen()
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
            }
            OutlinedTextField(
                value = skipCustom,
                onValueChange = { skipCustom = it; regen() },
                label = {
                    Text(
                        if (tickSummary) "موارد دیگری که در مرور درس نیاید (مثلاً مثال‌ها، شعرها، داستان‌ها؛ هر مورد در یک خط)"
                        else "عنوان‌های دیگر (هر عنوان در یک خط؛ برای عنوان بعدی اینتر بزنید)",
                        fontSize = Ds.fsCaption
                    )
                },
                minLines = 2,
                maxLines = 6,
                shape = androidx.compose.material3.MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (askOut) {
        AlertDialog(
            onDismissRequest = { askOut = false },
            title = { Text("خروجی هوش مصنوعی چه باشد؟") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { askOut = false; send(false) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                    ) { Text("📝 متن (برای چسباندن در برنامه)", fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = { askOut = false; send(true) },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                    ) { Text("📄 PDF و عکس با کیفیت بالا", fontWeight = FontWeight.Bold) }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { askOut = false }) { Text("✕") } }
        )
    }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 700.dp),
            shape = androidx.compose.material3.MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column {
                // ---- سربرگ ----
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(GreenDark, GreenPrimary)))
                        .padding(horizontal = Ds.spaceLg, vertical = Ds.spaceLg)
                ) {
                    Column {
                        AliveIcon(if (teacherSim) "🎯" else "📤", size = 26)
                        if (teacherSim) {
                            Text("شبیه‌سازی آزمون معلم", color = Color.White, fontWeight = FontWeight.Bold, fontSize = Ds.fsTitle)
                        }
                        if (baseName.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                baseName,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = Ds.fsSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // ---- بدنه (قابل اسکرول) ----
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Ds.spaceLg, vertical = Ds.spaceMd),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!loaded) {
                        Text("در حال خواندن فایل...", color = Color.Gray)
                    } else if (total == 0) {
                        Text("فایلی برای ارسال پیدا نشد.", color = Color.Gray)
                    } else {
                        // بازهٔ صفحه‌ها
                        SendCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SendTitle("بازهٔ صفحه‌ها")
                                Surface(shape = RoundedCornerShape(50), color = GreenLight) {
                                    Text(
                                        "کل: $total صفحه",
                                        color = GreenDark,
                                        fontSize = Ds.fsCaption,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = Ds.spaceMd, vertical = Ds.spaceXs)
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = from,
                                    onValueChange = { from = it.filter { c -> c.isDigit() }.take(5); if (teacherSim) regen() },
                                    label = { Text("از صفحه") },
                                    singleLine = true,
                                    shape = androidx.compose.material3.MaterialTheme.shapes.medium,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = to,
                                    onValueChange = { to = it.filter { c -> c.isDigit() }.take(5); if (teacherSim) regen() },
                                    label = { Text("تا صفحه") },
                                    singleLine = true,
                                    shape = androidx.compose.material3.MaterialTheme.shapes.medium,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            if (rangeOk && f != null && t != null) {
                                Text("✓ ${t - f + 1} صفحه ساخته و فرستاده می‌شود", color = GreenDark, fontSize = Ds.fsCaption)
                            } else {
                                Text("بازهٔ صفحه‌ها درست نیست (۱ تا $total)", color = com.example.quizapp.ui.theme.Danger, fontSize = Ds.fsCaption)
                            }
                        }

                        if (withPrompts && teacherSim) {
                            // نمونه‌آزمون‌ها و تحلیلشان در «تحلیل آزمون‌های معلم» می‌ماند؛ اینجا فقط سال‌ها انتخاب می‌شود
                            SendCard {
                                SendTitle("🎯 تحلیل آزمون‌های معلم")
                                Spacer(Modifier.height(6.dp))
                                if (analyses.isEmpty()) {
                                    Text(
                                        "برای «$baseName» هنوز تحلیلی ثبت نشده است. اول نمونه‌آزمون‌های معلم را در «تحلیل آزمون‌های معلم» بارگذاری و تحلیل کنید؛ بعد از آن، شبیه‌سازی خودکار از همان می‌خواند و فقط نام کتاب و سال لازم است.",
                                        fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Button(
                                        onClick = onOpenAnalysis,
                                        modifier = Modifier.fillMaxWidth().height(46.dp),
                                        shape = androidx.compose.material3.MaterialTheme.shapes.medium,
                                        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                                    ) { Text("📊 رفتن به تحلیل آزمون‌های معلم", fontWeight = FontWeight.Bold) }
                                } else {
                                    Text(
                                        "کتاب: $baseName. معلم یا سال‌هایی را که الگو از آن‌ها گرفته شود انتخاب کنید.",
                                        fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    // فیلتر معلم: با یک ضربه فقط تحلیل‌های همان معلم (همهٔ سال‌هایش) انتخاب می‌شود
                                    val teachers = analyses.map { it.teacher.trim() }.filter { it.isNotEmpty() }.distinct()
                                    if (teachers.isNotEmpty() && (teachers.size > 1 || analyses.any { it.teacher.isBlank() })) {
                                        SendLabel("معلم")
                                        val allIds = analyses.map { it.id }.toSet()
                                        val opts = listOf("" to allIds) + teachers.map { t -> t to analyses.filter { it.teacher.trim() == t }.map { it.id }.toSet() }
                                        opts.chunked(2).forEach { pair ->
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                pair.forEach { (name, ids) ->
                                                    SelectChip(if (name.isEmpty()) "همه" else name, selectedIds == ids, true, Modifier.weight(1f)) { select(ids) }
                                                }
                                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                                            }
                                            Spacer(Modifier.height(8.dp))
                                        }
                                        SendLabel("سال")
                                    }
                                    analyses.chunked(2).forEach { pair ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            pair.forEach { an ->
                                                val label = an.yearLabel + when {
                                                    an.teacher.isNotBlank() -> " · " + an.teacher.take(12)
                                                    an.note.isNotBlank() -> " (" + an.note.take(12) + ")"
                                                    else -> ""
                                                }
                                                SelectChip(label, an.id in selectedIds, true, Modifier.weight(1f)) {
                                                    val next = if (an.id in selectedIds) selectedIds - an.id else selectedIds + an.id
                                                    if (next.isNotEmpty()) select(next)
                                                }
                                            }
                                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                        Spacer(Modifier.height(8.dp))
                                    }
                                    if (selectedIds.size > 1) {
                                        Text(
                                            when (yearMode) {
                                                com.example.quizapp.YearMode.AVERAGE -> "همهٔ سال‌های انتخاب‌شده برابر حساب می‌شوند."
                                                com.example.quizapp.YearMode.RECENT -> "سال تازه‌تر وزن بیشتری دارد؛ سال‌های قدیمی‌تر کمتر اثر می‌گذارند."
                                                com.example.quizapp.YearMode.LAST -> "فقط تازه‌ترین سالِ انتخاب‌شده به کار می‌رود."
                                            },
                                            fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            com.example.quizapp.YearMode.values().forEach { m ->
                                                SelectChip(m.label, yearMode == m, true, Modifier.weight(1f)) { selectMode(m) }
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                    }
                                    val sp = spec
                                    if (sp != null) {
                                        // خلاصه‌ای که نشان داده می‌شود همان است که در پیام می‌رود (محدود به صفحه‌های انتخابی)
                                        val shown = rangeSpec(sp) ?: sp
                                        shown.summaryLines().forEach { line ->
                                            Text(line, fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                        if (shown.styleSamples.isEmpty()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                "💡 این تحلیل «نمونهٔ سبک» ندارد (مال نسخه‌های قبل است). برای اینکه سوال‌ها به شیوهٔ نوشتن معلم نزدیک‌تر شوند، در «تحلیل آزمون‌های معلم» دوباره تحلیل بگیرید.",
                                                fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        val pr = shown.pageRange
                                        if (pr != null && shown.outsideTopics > 0) {
                                            Spacer(Modifier.height(4.dp))
                                            if (shown.styleOnly) {
                                                Text(
                                                    "✅ نمونهٔ معلم از فصل‌های دیگر است؛ فقط شیوهٔ او (نوع و تعداد سوال‌ها، سبک، بخش‌های کتاب، نسبت‌ها) برای صفحه‌های ${pr.first} تا ${pr.last} به کار می‌رود و موضوع‌ها را هوش مصنوعی از خودِ فایل انتخاب می‌کند.",
                                                    fontSize = Ds.fsCaption, lineHeight = 18.sp, color = GreenDark
                                                )
                                            } else if (shown.topics.isEmpty()) {
                                                Text(
                                                    "⚠️ هیچ‌کدام از سوال‌های نمونه از صفحه‌های ${pr.first} تا ${pr.last} نیست؛ توزیع موضوع‌ها در پیام نمی‌آید و سوال‌ها بین بخش‌های همین صفحه‌ها پخش می‌شوند.",
                                                    fontSize = Ds.fsCaption, lineHeight = 18.sp, color = com.example.quizapp.ui.theme.Danger
                                                )
                                            } else {
                                                Text(
                                                    "📄 فقط صفحه‌های ${pr.first} تا ${pr.last}: ${shown.outsideTopics} سوالِ نمونه از بیرون این بازه بود و کنار گذاشته شد؛ نسبت‌ها از بقیه حساب شده است.",
                                                    fontSize = Ds.fsCaption, lineHeight = 18.sp, color = GreenDark
                                                )
                                            }
                                        }
                                        if (sp.topics.isNotEmpty()) {
                                            TextButton(onClick = { styleOnlyPick = !shown.styleOnly; regen() }) {
                                                Text(
                                                    if (shown.styleOnly) "موضوع‌های نمونه هم رعایت شود" else "فقط شیوهٔ معلم؛ موضوع‌ها را از فایل انتخاب کن",
                                                    fontSize = Ds.fsSmall
                                                )
                                            }
                                        }
                                    }
                                    if (promptText.isBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text("⚠️ نوع سوال را انتخاب کنید.", fontSize = Ds.fsCaption, color = com.example.quizapp.ui.theme.Danger)
                                    }
                                    TextButton(onClick = onOpenAnalysis) { Text("📊 مدیریت تحلیل‌ها / افزودن سال", fontSize = Ds.fsSmall) }
                                }
                            }
                        }

                        if (withPrompts && teacherSim) {
                            // همان «بخش‌هایی که سوال نشود»؛ در شبیه‌سازی هم در پیام و هم در توزیعِ بخش‌های نمونه اثر دارد
                            SendCard { SkipBlock() }
                        }

                        if (withPrompts) {
                            // پیام همراه فایل
                            SendCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.weight(1f)) { SendTitle("پیام همراه فایل برای هوش مصنوعی") }
                                }

                                Spacer(Modifier.height(12.dp))
                                SendLabel(if (teacherSim) "ساخت (نوع و تعداد سوال‌ها)" else "سوال‌ها")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SelectChip("تستی ۴گزینه‌ای", tickTest, !tickSummary, Modifier.weight(1f)) {
                                        tickTest = !tickTest; regen()
                                    }
                                    SelectChip("تشریحی", tickEssay, !tickSummary, Modifier.weight(1f)) {
                                        tickEssay = !tickEssay; regen()
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SelectChip("جای‌خالی", tickBlank, !tickSummary, Modifier.weight(1f)) {
                                        tickBlank = !tickBlank; regen()
                                    }
                                    SelectChip("درست و نادرست", tickTf, !tickSummary, Modifier.weight(1f)) {
                                        tickTf = !tickTf; regen()
                                    }
                                }
                                if (tickTest && !tickSummary) {
                                    Spacer(Modifier.height(8.dp))
                                    CountRow("تعداد سوال تستی", countTest) { countTest = it; regen() }
                                }
                                if (tickBlank && !tickSummary) {
                                    Spacer(Modifier.height(8.dp))
                                    CountRow("تعداد سوال جای‌خالی", countBlank) { countBlank = it; regen() }
                                }
                                if (tickTf && !tickSummary) {
                                    Spacer(Modifier.height(8.dp))
                                    CountRow("تعداد سوال درست و نادرست", countTf) { countTf = it; regen() }
                                }
                                if (tickEssay && !tickSummary) {
                                    Spacer(Modifier.height(8.dp))
                                    CountRow("تعداد سوال تشریحی", countEssay) { countEssay = it; regen() }
                                }

                                Spacer(Modifier.height(12.dp))
                                SendLabel("پاسخ‌ها")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SelectChip("پاسخ", tickAnswers, !tickSummary, Modifier.weight(1f)) {
                                        tickAnswers = !tickAnswers
                                        if (!tickAnswers) tickAnalysis = false
                                        regen()
                                    }
                                    SelectChip("پاسخ تحلیلی", tickAnalysis, tickAnswers && !tickSummary, Modifier.weight(1f)) {
                                        tickAnalysis = !tickAnalysis; regen()
                                    }
                                }

                                if (!teacherSim) {
                                Spacer(Modifier.height(12.dp))
                                SendLabel("یا")
                                SelectChip("📚 مرور درس: فقط خلاصهٔ نکته‌ها (به‌جای سوال)", tickSummary, true, Modifier.fillMaxWidth()) {
                                    tickSummary = !tickSummary
                                    if (tickSummary) moreOpen = true
                                    regen()
                                }

                                }

                                if (!teacherSim) SkipBlock()
                            }

                            if (!tickSummary) {
                            SendCard {
                                SendTitle("🎚️ سختیِ آزمون بعدی")
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "نسبت به آزمونی که دانش‌آموز داده؛ روی گزینهٔ انتخاب‌شده دوباره بزنید تا برداشته شود.",
                                    fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    com.example.quizapp.NextLevel.values().forEach { lv ->
                                        SelectChip(lv.label, nextLevel == lv, true, Modifier.weight(1f)) {
                                            nextLevel = if (nextLevel == lv) null else lv
                                            prefs.edit().apply {
                                                if (nextLevel == null) remove(com.example.quizapp.NextLevelStore.key(baseName))
                                                else putString(com.example.quizapp.NextLevelStore.key(baseName), nextLevel!!.name)
                                            }.apply()
                                            regen()
                                        }
                                    }
                                }
                            }
                            }

                            // مقصد جواب: کتاب و فصلی که آزمون بعداً در آن ساخته می‌شود
                            if (promptText.isNotBlank() && allBooks.isNotEmpty()) {
                                SendCard {
                                    SendTitle("📍 جواب را در این فصل بسازم")
                                    Spacer(Modifier.height(8.dp))
                                    val targetBk = allBooks.firstOrNull { it.name == targetBook }
                                    // فصل‌های آماده (۱ تا ۳۰) هم هست؛ کتابِ بدون فصل گزینهٔ «بدون فصل» را هم نگه می‌دارد
                                    val chapters = targetBk?.pickerChapters.orEmpty().let { if (targetBk?.allChapters.isNullOrEmpty()) listOf("") + it else it }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        PickButton(targetBook, allBooks.map { it.name }, Modifier.weight(1f)) { b ->
                                            targetBook = b
                                            targetChapter = allBooks.firstOrNull { it.name == b }?.allChapters.orEmpty().firstOrNull().orEmpty()
                                        }
                                        PickButton(targetChapter.ifBlank { "بدون فصل" }, chapters, Modifier.weight(1f)) {
                                            targetChapter = it
                                        }
                                    }
                                    if (linkedBook != null && linkedBook.name != targetBook) {
                                        TextButton(
                                            onClick = {
                                                targetBook = linkedBook.name
                                                targetChapter = linkedBook.allChapters.firstOrNull().orEmpty()
                                            },
                                            contentPadding = PaddingValues(0.dp)
                                        ) { Text("🔗 پوشهٔ وصل‌شده به این کتاب: ${linkedBook.name}", fontSize = Ds.fsCaption) }
                                    }
                                }
                            }

                            // متن پیام
                            if (promptText.isNotBlank()) {
                                SendCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        SendTitle("متن پیام")
                                        TextButton(onClick = { editing = !editing }) {
                                            Text(if (editing) "بستن ویرایش ▲" else "ویرایش ▼", fontSize = Ds.fsSmall)
                                        }
                                    }
                                    if (editing) {
                                        OutlinedTextField(
                                            value = promptText,
                                            onValueChange = { promptText = it },
                                            minLines = 4,
                                            maxLines = 8,
                                            shape = androidx.compose.material3.MaterialTheme.shapes.medium,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    } else {
                                        Text(
                                            promptText,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                            color = Color.Gray,
                                            fontSize = Ds.fsCaption,
                                            lineHeight = 18.sp
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    "هیچ‌چیز انتخاب نشده؛ فقط فایل فرستاده می‌شود.",
                                    color = Color.Gray, fontSize = Ds.fsCaption
                                )
                            }
                        }
                    }
                }

                // ---- پایین: دو دکمهٔ کوچک ----
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Ds.spaceLg, vertical = Ds.spaceMd),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { if (!busy) onDismiss() },
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = androidx.compose.material3.MaterialTheme.shapes.medium
                    ) { AliveIcon("✕", size = 18) }
                    Button(
                        onClick = { if (teacherSim && simReady && rangeOk) askOut = true else send() },
                        enabled = ready && !busy && (!teacherSim || simReady),
                        modifier = Modifier.weight(2f).height(46.dp),
                        shape = androidx.compose.material3.MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                    ) { Text(if (busy) "در حال آماده‌سازی..." else "📤 ارسال", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ اجزای کوچک

/** عنوان بخش‌های رایج کتاب‌های درسی که می‌شود از سوال‌سازی کنار گذاشت */
private val SKIP_SECTIONS = listOf(
    "بیشتر بدانیم", "فعالیت",
    "آزمایش", "خود را بیازمایید",
    "فکر کنید", "مطالعهٔ آزاد",
    "پرسش‌ها و تمرین‌ها", "کاربرگ"
)

/** دکمهٔ انتخابِ کوچک با فهرست بازشو (برای کتاب و فصل) */
@Composable
private fun PickButton(text: String, options: List<String>, modifier: Modifier, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
            shape = androidx.compose.material3.MaterialTheme.shapes.small,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
        ) {
            Text(text.ifBlank { "—" } + " ▾", fontSize = Ds.fsSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(o.ifBlank { "بدون فصل" }) },
                    onClick = { open = false; onPick(o) }
                )
            }
        }
    }
}

@Composable
private fun SendCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.material3.MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Column(modifier = Modifier.padding(Ds.spaceMd)) { content() }
    }
}

@Composable
private fun SendTitle(text: String) {
    Text(text, fontWeight = FontWeight.Bold, fontSize = Ds.fsBody)
}

/** سرِ کارتِ تاشو: عنوان + وضعیتِ کوتاه (وقتی بسته است هم دیده می‌شود) + پیکان؛ با لمس باز و بسته می‌شود */
@Composable
private fun FoldHeader(title: String, status: String, open: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onToggle() },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            SendTitle(title)
            Text(status, fontSize = Ds.fsCaption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(if (open) "▲" else "▼", fontSize = Ds.fsBody, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
    }
}

@Composable
private fun SendLabel(text: String) {
    Text(
        text,
        fontSize = Ds.fsCaption,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

/** گزینهٔ انتخابی گرد (به‌جای چک‌باکس): انتخاب‌شده سبز می‌شود */
@Composable
private fun SelectChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (selected && enabled) GreenPrimary else MaterialTheme.colorScheme.surface
    val fg = when {
        !enabled -> Color.Gray
        selected -> Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(androidx.compose.material3.MaterialTheme.shapes.medium)
            .background(bg)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            (if (selected && enabled) "✓ " else "") + label,
            color = fg,
            fontSize = Ds.fsBody,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

/** تعداد سوال: دکمهٔ − و +، عدد دلخواه در وسط، و انتخاب سریع ۵ تا ۵۰ */
@Composable
private fun CountRow(title: String, value: String, onChange: (String) -> Unit) {
    val n = value.toIntOrNull() ?: 0
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(androidx.compose.material3.MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = Ds.spaceMd, vertical = Ds.spaceSm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, fontSize = Ds.fsSmall)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StepBox("−") { onChange((n - 1).coerceAtLeast(1).toString()) }
                BasicTextField(
                    value = value,
                    onValueChange = { onChange(it.filter { c -> c.isDigit() }.take(3)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = TextStyle(
                        fontSize = Ds.fsTitle,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(GreenPrimary),
                    modifier = Modifier.width(48.dp)
                )
                StepBox("+") { onChange((n + 1).coerceAtMost(200).toString()) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(5, 10, 15, 20, 25, 30, 40, 50).forEach { k ->
                val sel = value == k.toString()
                Box(
                    modifier = Modifier
                        .height(32.dp)
                        .clip(androidx.compose.material3.MaterialTheme.shapes.small)
                        .background(if (sel) GreenPrimary else GreenLight)
                        .clickable { onChange(k.toString()) }
                        .padding(horizontal = Ds.spaceMd),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "$k",
                        color = if (sel) Color.White else GreenDark,
                        fontSize = Ds.fsSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun StepBox(symbol: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(androidx.compose.material3.MaterialTheme.shapes.small)
            .background(GreenLight)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, color = GreenDark, fontSize = Ds.fsLarge, fontWeight = FontWeight.Bold)
    }
}
