package com.example.quizapp

import android.content.Context

/** نوع یک مورد قابل جستجو در کنار آزمون‌ها */
enum class NoteKind { REVIEW, WRONG }

/** یک «مرور درس» یا یک «سوال اشتباهِ من» با جای آن (کتاب و فصل) */
class NoteEntry(val bookName: String, val chapter: String, val kind: NoteKind, val title: String, val text: String)

/** نتیجهٔ جستجو در مرور درس‌ها و اشتباهات؛ با زدن روی آن صفحهٔ همان فصل باز می‌شود */
data class NoteHit(
    val bookName: String, val chapter: String, val kind: NoteKind,
    val title: String, val snippet: String, val score: Int
)

/**
 * جستجو در «مرور درس‌ها» و «اشتباهات من» (علاوه بر نام کتاب، فصل و آزمون در [ExamSearch]).
 * قاعده مثل ExamSearch است: همهٔ کلمه‌ها باید در عنوان، متن یا نام کتاب و فصل پیدا شوند.
 */
object NoteSearch {
    private fun firstLine(s: String): String = s.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()

    /** همهٔ مرور درس‌ها و اشتباهاتِ کتاب‌های داده‌شده (روی نخِ پس‌زمینه صدا بزنید؛ از حافظه می‌خواند) */
    fun collect(context: Context, books: List<Book>): List<NoteEntry> {
        val out = ArrayList<NoteEntry>()
        for (b in books) {
            for (ch in (b.allChapters + "").distinct()) {
                for (r in NotesStore.reviews(context, b.name, ch)) {
                    out.add(NoteEntry(b.name, ch, NoteKind.REVIEW, r.title.ifBlank { firstLine(r.text) }, r.text))
                }
                for (q in WrongStore.forChapter(context, b.name, ch)) {
                    val body = (listOf(q.a, q.analysis) + q.options).filter { it.isNotBlank() }.joinToString("\n")
                    out.add(NoteEntry(b.name, ch, NoteKind.WRONG, firstLine(q.q), q.q + "\n" + body))
                }
            }
        }
        return out
    }

    /** خطی از متن که کلمهٔ جستجو در آن است، کوتاه‌شده؛ اگر با عنوان یکی بود خالی برمی‌گردد */
    private fun snippet(e: NoteEntry, words: List<String>): String {
        val lines = e.text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val line = lines.firstOrNull { l -> ExamSearch.normalize(l).let { n -> words.any { n.contains(it) } } } ?: lines.firstOrNull().orEmpty()
        if (line == e.title.trim()) return ""
        return if (line.length > 90) line.take(90) + "…" else line
    }

    fun search(entries: List<NoteEntry>, query: String, limit: Int = 30): List<NoteHit> {
        val words = ExamSearch.tokens(query)
        if (words.isEmpty()) return emptyList()
        val hits = ArrayList<NoteHit>()
        for (e in entries) {
            val t = ExamSearch.normalize(e.title)
            val x = ExamSearch.normalize(e.text)
            val c = ExamSearch.normalize(e.chapter + " " + e.bookName)
            var score = 0
            var all = true
            for (w in words) {
                var s = 0
                if (t.contains(w)) s += 3
                if (x.contains(w)) s += 2
                if (c.contains(w)) s += 1
                if (s == 0) { all = false; break }
                score += s
            }
            if (all) hits.add(NoteHit(e.bookName, e.chapter, e.kind, e.title.trim().let { if (it.length > 90) it.take(90) + "…" else it }, snippet(e, words), score))
        }
        return hits.sortedByDescending { it.score }.take(limit)
    }
}
