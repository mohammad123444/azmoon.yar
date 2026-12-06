package com.example.quizapp

/**
 * منطقِ «نتیجه‌های رسیده»: همهٔ نتیجه‌های دانش‌آموزان یک‌جا، گروه‌بندی‌شده بر اساس آزمون.
 * هر نتیجه یا «در انتظار تأیید» است یا معلم آن را بررسی، نمره‌دهی و در دفتر نمرات تأیید کرده («ثبت‌شده»).
 */
object InboxLogic {

    /** وضعیت یک نتیجه نسبت به دفتر نمرات */
    enum class Status { PENDING, REGISTERED, CHANGED }

    /** آزمونی که این نتیجه به آن تعلق دارد: نسخهٔ ارسال‌شده، وگرنه آزمونِ کتاب، وگرنه هیچ (نمرهٔ اعلام‌شدهٔ دانش‌آموز) */
    class Source(val exam: Exam?, val sent: SentExam?, val bookName: String)

    /** فهرستِ آزمون‌ها با اثر انگشتِ از پیش‌حساب‌شده تا برای هر نتیجه دوباره حساب نشود */
    class Index(books: List<Book>, private val sent: List<SentExam>) {
        private class Entry(val book: String, val exam: Exam, val fp: String)
        private val entries = books.flatMap { b -> b.exams.map { e -> Entry(b.name, e, SessionLogic.fingerprint(e)) } }
        private val cache = HashMap<String, Source>()

        fun source(r: StudentResult): Source = cache.getOrPut(r.id) {
            val owner = SentLogic.owner(r, sent)
            if (owner != null) Source(owner.exam, owner, owner.bookName)
            else {
                // همان قاعدهٔ ResultStore.forExam: هم‌شناسه، یا هم‌نام و هم‌محتوا، یا هم‌نام در همان کتاب و فصل
                val hit = entries.firstOrNull { en ->
                    (r.examId.isNotBlank() && r.examId == en.exam.id) ||
                        (r.fingerprint == en.fp && r.examTitle == en.exam.title) ||
                        (r.bookName == en.book && r.chapter == en.exam.chapter && r.examTitle == en.exam.title)
                }
                if (hit != null) Source(hit.exam, null, hit.book) else Source(null, null, r.bookName)
            }
        }
    }

    fun sourceOf(r: StudentResult, books: List<Book>, sent: List<SentExam>): Source = Index(books, sent).source(r)

    /** کلیدِ گروه: همهٔ نتیجه‌های یک آزمون یک کلید دارند */
    fun groupKey(r: StudentResult, src: Source): String =
        src.sent?.let { "s:" + it.id } ?: ("f:" + r.fingerprint + "|" + r.examTitle)

    fun statusOf(s: StoredResult, gradeScore: Double?): Status = when {
        s.reg == null -> Status.PENDING
        gradeScore != null && Math.abs(gradeScore - s.reg.score20) < 0.005 -> Status.REGISTERED
        else -> Status.CHANGED
    }

    class Group(
        val key: String,
        val title: String,
        val info: String,
        val source: Source,
        val items: List<StoredResult>
    )

    /** گروه‌ها؛ گروهِ دارای نتیجهٔ منتظر اول، و در هر گروه منتظرها اول (به ترتیب نام) */
    fun groups(all: List<StoredResult>, books: List<Book>, sent: List<SentExam>): List<Group> {
        val index = Index(books, sent)
        val map = LinkedHashMap<String, MutableList<Pair<StoredResult, Source>>>()
        for (s in all) {
            val src = index.source(s.result)
            map.getOrPut(groupKey(s.result, src)) { ArrayList() }.add(s to src)
        }
        val out = ArrayList<Group>()
        for ((k, list) in map) {
            val src = list.first().second
            val first = list.first().first.result
            val info = listOfNotNull(
                src.sent?.let { PersianDate.format(it.sentAt) },
                src.sent?.classLabel?.takeIf { it.isNotBlank() },
                src.bookName.takeIf { it.isNotBlank() }
            ).joinToString(" · ")
            val items = list.map { it.first }.sortedWith(
                compareBy<StoredResult> { it.reg != null }.thenBy { ExamSearch.normalize(it.result.studentName) }
            )
            out.add(Group(k, first.examTitle, info, src, items))
        }
        return out.sortedWith(
            compareBy<Group> { g -> g.items.none { it.reg == null } }
                .thenByDescending { g -> g.items.maxOfOrNull { it.receivedAt } ?: 0L }
        )
    }

    // ---------- پیدا کردنِ دانش‌آموز ----------

    private fun tokens(s: String): List<String> =
        GradeStore.nameKey(s).split(' ').filter { it.isNotBlank() }

    /** نمرهٔ شباهتِ نام دانش‌آموزِ دفتر به نامی که دانش‌آموز نوشته؛ ۰ = بی‌ربط، ۳ = دقیقاً یکی */
    fun similarity(typed: String, name: String): Int {
        val a = GradeStore.nameKey(typed)
        val b = GradeStore.nameKey(name)
        if (a.isEmpty() || b.isEmpty()) return 0
        if (a == b) return 3
        val ta = tokens(typed).toSet()
        val tb = tokens(name).toSet()
        if (ta.isNotEmpty() && (ta.all { it in tb } || tb.all { it in ta })) return 2
        if (a.contains(b) || b.contains(a)) return 2
        if (ta.any { it.length >= 3 && it in tb }) return 1
        return 0
    }

    /**
     * دانش‌آموزان دفتر با جست‌وجوی معلم. query خالی: شبیه‌ترین‌ها به نامِ نوشته‌شدهٔ دانش‌آموز (typed) اول، بعد بقیه.
     * query پر: هر کلمه باید در نام باشد.
     */
    fun searchStudents(students: List<GStudent>, query: String, typed: String): List<GStudent> {
        val q = tokens(query)
        if (q.isEmpty()) {
            return students.sortedWith(
                compareByDescending<GStudent> { similarity(typed, it.name) }.thenBy { GradeStore.nameKey(it.name) }
            )
        }
        return students.filter { st ->
            val n = GradeStore.nameKey(st.name)
            q.all { n.contains(it) }
        }.sortedBy { GradeStore.nameKey(it.name) }
    }

    /** دانش‌آموزی که با اطمینان همان است (نامِ دقیق یا فقط یک نامزدِ قوی)؛ وگرنه null */
    fun autoPick(students: List<GStudent>, typed: String): GStudent? {
        val exact = students.filter { similarity(typed, it.name) == 3 }
        if (exact.size == 1) return exact[0]
        if (exact.isNotEmpty()) return null
        val strong = students.filter { similarity(typed, it.name) == 2 }
        return if (strong.size == 1) strong[0] else null
    }

    // ---------- پیش‌فرضِ درس و آزمونِ دفتر ----------

    /** درس و آزمونِ دفتر که نتیجه‌های دیگرِ همین آزمون قبلاً در آن ثبت شده‌اند؛ تا همهٔ نمره‌ها در یک ستون بیفتند */
    fun siblingRef(target: StoredResult, all: List<StoredResult>, books: List<Book>, sent: List<SentExam>): GradeStore.GradeRef? {
        val index = Index(books, sent)
        val key = groupKey(target.result, index.source(target.result))
        return all.asSequence()
            .filter { it.reg != null && it.result.id != target.result.id }
            .filter { groupKey(it.result, index.source(it.result)) == key }
            .sortedByDescending { it.reg!!.at }
            .firstOrNull()?.reg
    }

    /** تاریخِ پیش‌فرضِ آزمونِ تازهٔ دفتر: تاریخ ارسال، وگرنه تاریخ پایان آزمونِ دانش‌آموز، وگرنه امروز */
    fun defaultDate(r: StudentResult, src: Source): String {
        val millis = src.sent?.sentAt?.takeIf { it > 0L } ?: r.finishedAt.takeIf { it > 0L }
        return (millis?.let { GradeFmt.normalizeDate(PersianDate.format(it)) }) ?: GradeFmt.today()
    }
}
