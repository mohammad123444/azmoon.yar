package com.example.quizapp.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.Book
import com.example.quizapp.Exam
import com.example.quizapp.ExamSearch
import com.example.quizapp.NoteEntry
import com.example.quizapp.NoteKind
import com.example.quizapp.NoteSearch
import com.example.quizapp.SavedSession
import com.example.quizapp.SessionLogic

/**
 * صفحهٔ اصلی (پنل دانش‌آموز):
 *  - کارت «ادامهٔ آزمون» فقط وقتی وضعیت ذخیره‌شدهٔ واقعی هست
 *  - جست‌وجوی کتاب، فصل و آزمون؛ زدن روی نتیجه مستقیم به صفحهٔ همان آزمون می‌رود
 *  - فهرست کتاب‌ها با تعداد فصل و آزمون
 */
@Composable
fun HomeScreen(
    books: List<Book>,
    query: String,
    onQueryChange: (String) -> Unit,
    resume: Pair<SavedSession, Exam>?,
    onResume: (SavedSession, Exam) -> Unit,
    onOpenBook: (String) -> Unit,
    onOpenExam: (String, Exam) -> Unit,
    /** باز کردن صفحهٔ یک فصل (برای نتیجه‌های جستجو در مرور درس‌ها و اشتباهات) */
    onOpenChapter: (String, String) -> Unit = { _, _ -> },
    onGoImport: () -> Unit,
    onGoTeacher: () -> Unit,
    onGoSettings: () -> Unit = {}
) {
    // کتاب‌های بدون آزمون به دانش‌آموز نشان داده نمی‌شوند
    // (کتابی که فقط مرور درس دارد هم نشان داده می‌شود)
    val homeContext = androidx.compose.ui.platform.LocalContext.current
    val visibleBooks = books.filter {
        it.exams.isNotEmpty() || com.example.quizapp.NotesStore.visibleChapters(homeContext, it).isNotEmpty() ||
            com.example.quizapp.NotesStore.hasReviews(homeContext, it.name, "")
    }

    // دفتر نمرات هم دادهٔ ارزشمند است؛ معلمی که فقط دفتر دارد هم یادآوری پشتیبان را ببیند
    val hasGradebook = remember { com.example.quizapp.GradeStore.classes(homeContext).any { it.data.students.isNotEmpty() } }
    // پشتیبان‌گیری خودکار (فقط اگر محل پشتیبان قبلاً انتخاب شده): چند ثانیه بعد از باز شدن، بی‌صدا
    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(5000)
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.example.quizapp.BackupTarget.autoIfDue(homeContext, books, hasGradebook)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Ds.spaceLg, vertical = Ds.spaceSm)
    ) {
        ManageHeader(title = "آزمون‌ها")
        var showBackup by remember { mutableStateOf((visibleBooks.isNotEmpty() || hasGradebook) && com.example.quizapp.BackupTarget.reminderDue(homeContext)) }
        if (showBackup) {
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.Card(
                modifier = Modifier.fillMaxWidth(),
                colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(modifier = Modifier.padding(start = Ds.spaceMd, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    val lastB = com.example.quizapp.BackupTarget.lastTime(homeContext)
                    Text(
                        if (lastB <= 0L) "💾 هنوز پشتیبان نگرفته‌اید"
                        else "💾 آخرین پشتیبان ${com.example.quizapp.BackupTarget.agoText(lastB)} بود؛ پشتیبان تازه بگیرید",
                        fontSize = Ds.fsSmall, lineHeight = 19.sp, modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onGoSettings) { Text("پشتیبان‌گیری", fontSize = Ds.fsSmall, fontWeight = FontWeight.Bold) }
                    TextButton(onClick = {
                        com.example.quizapp.BackupTarget.snoozeReminder(homeContext); showBackup = false
                    }) { Text("بعداً", fontSize = Ds.fsSmall) }
                }
            }
        }
        if (visibleBooks.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            EmptyHome(onGoImport = onGoImport, onGoTeacher = onGoTeacher)
        } else {
            HomeContent(visibleBooks, query, onQueryChange, resume, onResume, onOpenBook, onOpenExam, onOpenChapter)
        }
    }
}

@Composable
private fun ColumnScope.HomeContent(
    visibleBooks: List<Book>,
    query: String,
    onQueryChange: (String) -> Unit,
    resume: Pair<SavedSession, Exam>?,
    onResume: (SavedSession, Exam) -> Unit,
    onOpenBook: (String) -> Unit,
    onOpenExam: (String, Exam) -> Unit,
    onOpenChapter: (String, String) -> Unit = { _, _ -> }
) {
    val hasQuery = query.isNotBlank()
    val hits = remember(visibleBooks, query) {
        if (hasQuery) ExamSearch.search(visibleBooks, query) else emptyList()
    }
    // جستجو در مرور درس‌ها و «اشتباهات من»: با اولین حرف یک‌بار بارگذاری می‌شود (پس‌زمینه) و تا پاک شدن جستجو می‌ماند
    val context = androidx.compose.ui.platform.LocalContext.current
    val noteEntries by androidx.compose.runtime.produceState(emptyList<NoteEntry>(), visibleBooks, hasQuery) {
        value = if (hasQuery) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { NoteSearch.collect(context, visibleBooks) } else emptyList()
    }
    val noteHits = remember(noteEntries, query) { if (hasQuery) NoteSearch.search(noteEntries, query) else emptyList() }

    Spacer(Modifier.height(10.dp))

    // کارت سلام + جملهٔ انگیزشی
    StudyStatsCard()

    // «آزمون‌های من» (یا «نتیجهٔ جست‌وجو») و روبه‌رویش کادر جستجو. بیرون از LazyColumn است تا با تایپ، کادر و کیبورد نپرد.
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = Ds.spaceLg, bottom = Ds.spaceSm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            if (hasQuery) "نتیجهٔ جست‌وجو" else "آزمون‌های من",
            fontSize = Ds.fsBody, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 1
        )
        Spacer(Modifier.width(Ds.spaceSm))
        Pill(
            (if (hasQuery) hits.size + noteHits.size else visibleBooks.size).toString(),
            MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer
        )
        Spacer(Modifier.width(Ds.spaceMd))
        CompactSearchField(
            value = query,
            onValueChange = onQueryChange,
            hint = "جستجو…",
            modifier = Modifier.weight(1f)
        )
    }

    if (hasQuery) {
        if (hits.isEmpty() && noteHits.isEmpty()) {
            EmptyHint("🔎", "نتیجه‌ای پیدا نشد\nعبارت ساده‌تری بنویسید یا املای آن را بررسی کنید.")
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { onQueryChange("") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("پاک کردن جست‌وجو") }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val hitKeys = uniqueKeys(hits.map { it.bookName + "\u001F" + it.exam.key })
                itemsIndexed(hits, key = { i, _ -> hitKeys[i] }) { _, hit ->
                    val where = if (hit.exam.chapter.isBlank()) hit.bookName
                    else hit.bookName + " ‹ " + hit.exam.chapter
                    ItemCard(
                        icon = examKindIcon(hit.exam),
                        title = hit.exam.title,
                        subtitle = where,
                        showSubtitle = true,
                        chips = examChips(hit.exam),
                        onClick = { onOpenExam(hit.bookName, hit.exam) },
                        modifier = Modifier.animateItem()
                    )
                }
                if (noteHits.isNotEmpty()) {
                    item(key = "note-header") { SectionLabel("در مرور درس‌ها و اشتباهات من", noteHits.size) }
                    itemsIndexed(noteHits, key = { i, _ -> "note$i" }) { _, n ->
                        val where = if (n.chapter.isBlank()) n.bookName else n.bookName + " ‹ " + n.chapter
                        ItemCard(
                            icon = if (n.kind == NoteKind.REVIEW) "📝" else "❌",
                            title = n.title.ifBlank { "—" },
                            subtitle = if (n.snippet.isBlank()) where else where + "\n" + n.snippet,
                            showSubtitle = true,
                            chips = listOf(if (n.kind == NoteKind.REVIEW) "مرور درس" else "اشتباهات من"),
                            onClick = { onOpenChapter(n.bookName, n.chapter) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Ds.spaceSm)
        ) {
            if (resume != null) {
                item {
                    ResumeCard(session = resume.first, exam = resume.second, onResume = { onResume(resume.first, resume.second) })
                }
            }
            val bookKeys = uniqueKeys(visibleBooks.map { it.name })
            itemsIndexed(visibleBooks, key = { i, _ -> bookKeys[i] }) { i, book ->
                StaggerIn(i, Modifier.animateItem()) {
                    ItemCard(
                        icon = "📚",
                        title = book.name,
                        onClick = { onOpenBook(book.name) }
                    )
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun ResumeCard(session: SavedSession, exam: Exam, onResume: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val fg = cs.onPrimaryContainer
    // کارت برجسته: تنها کارتِ بلند و رنگیِ صفحهٔ خانه؛ بقیهٔ کارت‌ها تخت و کم‌سایه‌اند
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.material3.MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = cs.primaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = Ds.elevRaised),
        border = androidx.compose.foundation.BorderStroke(Ds.borderThin, cs.primary.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(cs.primaryContainer, cs.surface)))
                .padding(Ds.spaceMd)
        ) {
            Text("▶ ادامهٔ آزمون قبلی", color = fg, fontWeight = FontWeight.Bold, fontSize = Ds.fsTitle)
            Spacer(Modifier.height(4.dp))
            Text("${session.bookName} — ${exam.title}", color = fg, fontSize = Ds.fsBody, maxLines = 1)
            Text(SessionLogic.progressText(session), color = fg.copy(alpha = 0.8f), fontSize = Ds.fsSmall)
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onResume,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = cs.tertiaryContainer,
                    contentColor = cs.onTertiaryContainer
                )
            ) { Text("ادامه", fontSize = Ds.fsTitle, fontWeight = FontWeight.Bold) }
        }
    }
}

/** وقتی هنوز هیچ آزمونی نیست: دو مسیر کوتاه و روشن */
@Composable
private fun EmptyHome(onGoImport: () -> Unit, onGoTeacher: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        EmptyHint("🎓", "هنوز آزمونی ندارید\nیک آزمون بسازید یا فایل آزمونی را که معلم فرستاده دریافت کنید.")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm)) {
            ActionCard("✨", "آزمون‌ساز", onClick = onGoImport, primary = true, modifier = Modifier.weight(1f))
            ActionCard("🗂️", "مدیریت", onClick = onGoTeacher, modifier = Modifier.weight(1f))
        }
    }
}

/** کادر جستجوی فشرده (۴۴dp) برای کنار عنوان بخش؛ ذره‌بین در ابتدا و ✕ برای پاک کردن */
@Composable
private fun CompactSearchField(value: String, onValueChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    androidx.compose.foundation.text.BasicTextField(
        value = value,
        onValueChange = { onValueChange(it.take(60)) },
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(color = cs.onSurface, fontSize = Ds.fsBody),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(cs.primary),
        modifier = modifier,
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(shape)
                    .background(cs.surfaceVariant)
                    .border(Ds.borderThin, cs.outlineVariant, shape)
                    .padding(start = Ds.spaceMd, end = if (value.isEmpty()) Ds.spaceMd else Ds.spaceXs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AliveIcon("🔎", size = 18)
                Spacer(Modifier.width(Ds.spaceSm))
                androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(hint, color = cs.onSurfaceVariant, fontSize = Ds.fsBody, maxLines = 1)
                    inner()
                }
                if (value.isNotEmpty()) {
                    IconAction("✕", "پاک کردن", { onValueChange("") }, tone = IconTone.PLAIN, size = 32.dp, iconSize = 14)
                }
            }
        }
    )
}
