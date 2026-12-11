package com.example.quizapp

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** addedAt: زمان بارگذاری سوال (میلی‌ثانیه). برای داده‌های قدیمی هنگام اولین بارگذاری مقدار می‌گیرد */
enum class QuestionKind { TEST, ESSAY }

/** نوع آزمون: تستی، تشریحی، ترکیبی (هر دو) یا فایل‌دار (PDF / عکس) */
enum class ExamKind { TEST, ESSAY, MIXED, FILE }

/** شناسهٔ تصادفی کوتاه */
fun newEntityId(): String = java.util.UUID.randomUUID().toString().replace("-", "").take(12)

data class Question(
    val q: String,
    val a: String,
    val addedAt: Long = 0L,
    /** پاسخ تحلیلی (اختیاری): توضیح کامل دربارهٔ همین سوال؛ می‌تواند خالی باشد */
    val analysis: String = "",
    /** سوال تستی: گزینه‌ها (۲ تا ۶ مورد) و شمارهٔ گزینهٔ درست (از صفر). برای سوال تشریحی خالی است */
    val options: List<String> = emptyList(),
    val correct: Int = -1,
    /** نمرهٔ این سوال (اختیاری، برای ارسال «بدون پاسخ»)؛ صفر یعنی تعیین نشده */
    val points: Double = 0.0,
    /** شناسهٔ ثابت سوال: با ویرایش عوض نمی‌شود (خالی = هنوز ذخیره نشده؛ هنگام ذخیره ساخته می‌شود) */
    val id: String = "",
    /** منبع سوال برای معلم (مثلاً «صفحهٔ 14»)؛ فقط در ذخیرهٔ داخلی می‌ماند و برای دانش‌آموز فرستاده نمی‌شود */
    val source: String = "",
    /** برچسب «بخش کتاب» و «نسبت به کتاب» که هوش مصنوعی برای مقایسه با تحلیل معلم نوشته؛ فقط ذخیرهٔ داخلی و پشتیبان (برای دانش‌آموز فرستاده نمی‌شود) */
    val tag: QuestionTag = QuestionTag()
) {
    /** نوع سوال: تستی یا تشریحی (همه‌جا از همین استفاده شود) */
    val kind: QuestionKind get() = if (isTest) QuestionKind.TEST else QuestionKind.ESSAY

    /**
     * اثر انگشتِ «خودِ سوال» (متن و گزینه‌ها؛ نه پاسخ و نمره). نتیجهٔ دانش‌آموز با آن می‌فهمد
     * سوال بعد از ارسال تغییر کرده یا فقط پاسخ‌نامه و نمره اصلاح شده است.
     */
    fun contentHash(): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        md.update(q.toByteArray(Charsets.UTF_8))
        md.update(0x1F.toByte())
        for (o in options) {
            md.update(o.toByteArray(Charsets.UTF_8))
            md.update(0x1D.toByte())
        }
        val b = md.digest()
        return (0 until 6).joinToString("") { String.format("%02x", b[it].toInt() and 0xFF) }
    }

    /** نمرهٔ مؤثر: اگر تعیین نشده باشد ۱ */
    val weight: Double get() = if (points > 0.0) points else 1.0

    val isTest: Boolean get() = options.size >= 2 && correct in options.indices

    /** متن سوال همراه با گزینه‌ها برای نمایش */
    val displayText: String
        get() = if (isTest) q + "\n\n" + options.mapIndexed { i, o -> "${i + 1}) $o" }.joinToString("\n") else q

    /** پاسخ برای نمایش: در سوال تستی «شماره) متن گزینهٔ درست» */
    val answerText: String
        get() = if (isTest) "${correct + 1}) ${options[correct]}" else a
}
/**
 * آزمون. دو نوع دارد:
 *  - نوشتاری: سوال‌ها و پاسخ‌ها متن هستند (questionFiles خالی است)
 *  - فایل‌دار: سوال‌ها PDF یا عکس هستند (questionFiles پر است). پاسخ‌ها یا فایل‌اند (answerFiles)
 *    یا متنِ دستی (questions: «q» خالی و «a» پاسخِ سوالِ شمارهٔ index+1)
 */
data class Exam(
    val title: String,
    val questions: List<Question>,
    val questionFiles: List<String> = emptyList(),
    val answerFiles: List<String> = emptyList(),
    /** فصلی که آزمون داخل آن است؛ برای آزمون‌های قدیمی خالی است */
    val chapter: String = "",
    /** زمان آزمون به دقیقه؛ صفر یعنی بدون محدودیت */
    val timeLimitMin: Int = 0,
    /** شناسهٔ ثابت آزمون: با ویرایش و تغییر نام عوض نمی‌شود (خالی = هنوز ذخیره نشده) */
    val id: String = "",
    /** خواسته‌شدهٔ «شبیه‌سازی آزمون معلم» که هنگام ارسال به هوش مصنوعی ثبت شد؛ فقط ذخیرهٔ داخلی و پشتیبان (null = آزمون شبیه‌سازی نبوده) */
    val sim: SimRecord? = null
) {
    val kind: ExamKind
        get() = when {
            isFileExam -> ExamKind.FILE
            questions.all { it.isTest } && questions.isNotEmpty() -> ExamKind.TEST
            questions.any { it.isTest } -> ExamKind.MIXED
            else -> ExamKind.ESSAY
        }

    val isFileExam: Boolean get() = questionFiles.isNotEmpty()

    /** آزمون تستی: همهٔ سوال‌ها گزینه‌دار هستند */
    val isTest: Boolean get() = !isFileExam && questions.isNotEmpty() && questions.all { it.isTest }

    /** شناسهٔ یکتای آزمون داخل کتاب: آزمونِ هم‌نام در فصل‌های مختلف مجاز است */
    val key: String get() = keyOf(chapter, title)

    companion object {
        fun keyOf(chapter: String, title: String): String = chapter + "\u001F" + title
    }
}

/** کتاب ← فصل‌ها ← آزمون‌ها. chapters فصل‌هایی است که ساخته شده‌اند (حتی اگر هنوز آزمونی ندارند) */
data class Book(
    val name: String,
    val exams: List<Exam>,
    val chapters: List<String> = emptyList(),
    /**
     * شناسهٔ کتابِ کتابخانه (LibSaved.id) که این پوشهٔ آزمون‌ها برای آن است. اتصال با «شناسه» است نه نام، پس با تغییر نامِ هر
     * طرف می‌ماند. خالی = وصل نیست (و برنامه می‌تواند با نامِ دقیقاً یکسان خودش وصل کند)؛ NO_LINK = خودتان جدا کرده‌اید و دوباره خودکار وصل نمی‌شود.
     */
    val libId: String = "",
    /**
     * شناسهٔ ثابت کتاب: با تغییر نام عوض نمی‌شود. مرور درس‌ها و «اشتباهات من» با همین شناسه به کتاب وصل‌اند (BookIds).
     * کتابِ تازه خودش شناسه می‌گیرد؛ در ذخیره و پشتیبان با کلید «bid» می‌آید.
     */
    val id: String = newEntityId()
) {
    /** شناسهٔ کتابِ کتابخانهٔ وصل‌شده؛ خالی اگر وصل نیست */
    val linkedId: String get() = libId.takeIf { it.isNotBlank() && it != NO_LINK }.orEmpty()

    /** همهٔ فصل‌ها به ترتیب طبیعی (فصل اول، دوم، سوم …؛ یا ۱، ۲، ۱۰): فصل‌های ساخته‌شده + فصل‌هایی که آزمون دارند، هر ترتیبی که ثبت شده باشند */
    val allChapters: List<String>
        get() = (chapters + exams.map { it.chapter }.filter { it.isNotBlank() }).distinct().sortedWith(ChapterOrder.comparator)

    /** آزمون‌های قدیمی که فصل ندارند */
    val unsortedExams: List<Exam> get() = exams.filter { it.chapter.isBlank() }

    fun examsIn(chapter: String): List<Exam> = exams.filter { it.chapter == chapter }

    /**
     * فهرست فصل‌ها برای انتخاب هنگام ساختن آزمون (آزمون‌ساز، مقصد جواب هوش مصنوعی، آزمون آنلاین): فصل‌های موجود + «فصل ۱» تا
     * «فصل ۳۰» که هر کتابی از همان اول دارد. این فصل‌های آماده ذخیره نمی‌شوند و در «مدیریت» دیده نمی‌شوند؛ فقط وقتی آزمونی
     * (یا مرور درسی) در آن‌ها ذخیره شود، فصل واقعی می‌شود و در مدیریت نشان داده می‌شود (allChapters از آزمون‌ها خوانده می‌شود).
     * فصل‌های غیرشماره‌ای (مثلاً «مقدمه») اول می‌آیند و بعد فصل ۱ تا ۳۰ به ترتیب؛ «فصل 3»، «فصل ۰۳» و «فصل۳» همان «فصل ۳» حساب می‌شوند.
     */
    val pickerChapters: List<String>
        get() {
            val byNum = HashMap<Int, String>()
            val custom = ArrayList<String>()
            for (c in allChapters) {
                val n = presetNumber(c)
                if (n != null && !byNum.containsKey(n)) byNum[n] = c else custom.add(c)
            }
            return custom + (1..PRESET_CHAPTERS).map { byNum[it] ?: presetName(it) }
        }

    companion object {
        /** تعداد فصل‌های آمادهٔ هر کتاب در فهرست انتخاب */
        const val PRESET_CHAPTERS = 30

        /** نشانهٔ «خودم جدا کردم»؛ «~» در شناسهٔ کتابخانه مجاز نیست پس هیچ‌وقت با شناسهٔ واقعی یکی نمی‌شود */
        const val NO_LINK = "~"

        fun presetName(n: Int): String = "فصل " + n.toString().map { '۰' + (it - '0') }.joinToString("")

        /** شمارهٔ فصل اگر نام از شکل «فصل N» (رقم فارسی، عربی یا لاتین؛ N از ۱ تا ۳۰) باشد، وگرنه null */
        fun presetNumber(name: String): Int? {
            val t = name.map {
                when (it) {
                    in '۰'..'۹' -> '0' + (it - '۰')
                    in '٠'..'٩' -> '0' + (it - '٠')
                    '\u200c', '\u00a0' -> ' '
                    else -> it
                }
            }.joinToString("").trim()
            val m = Regex("^فصل\\s*(\\d{1,3})$").find(t) ?: return null
            return m.groupValues[1].toIntOrNull()?.takeIf { it in 1..PRESET_CHAPTERS }
        }
    }
}

/** ذخیره و بازیابی کتاب‌ها و آزمون‌ها روی خود گوشی (آفلاین) + پشتیبان‌گیری */
object ExamStore {
    private const val PREFS = "exam_store"
    private const val KEY = "books_v2"
    private val COLL = DocDb.Coll("books", PREFS, KEY) { it.optString("name") }

    class ParseState { var missingDate = false; var missingId = false }

    /** گزینه‌ها و گزینهٔ درست (فقط برای سوال تستی نوشته می‌شود؛ قالب قدیمی بدون تغییر می‌ماند) */
    fun putTestFields(o: JSONObject, q: Question) = ExamCodec.putTestFields(o, q)

    fun readOptions(o: JSONObject): Pair<List<String>, Int> = ExamCodec.readOptions(o)

    fun readPoints(o: JSONObject): Double = ExamCodec.readPoints(o)

    private fun readStrings(arr: JSONArray?): List<String> = ExamCodec.readStrings(arr)

    /** یک آزمون ← JSON (همان قالبِ ذخیرهٔ کتاب؛ برای «آزمون ارسال‌شده» هم استفاده می‌شود) */
    fun examToJson(exam: Exam): JSONObject {
        val qArr = JSONArray()
        for (question in exam.questions) {
            val qo = JSONObject()
                .put("q", question.q)
                .put("a", question.a)
                .put("t", question.addedAt)
                .put("x", question.analysis)
            if (question.source.isNotBlank()) qo.put("src", question.source)
            if (!question.tag.isEmpty) qo.put("tg", JSONArray().put(question.tag.part).put(question.tag.relation))
            putTestFields(qo, question)
            qArr.put(qo)
        }
        val eo = JSONObject()
            .put("title", exam.title)
            .put("questions", qArr)
            .put("qf", JSONArray(exam.questionFiles))
            .put("af", JSONArray(exam.answerFiles))
            .put("ch", exam.chapter)
        if (exam.timeLimitMin > 0) eo.put("tl", exam.timeLimitMin)
        if (exam.id.isNotBlank()) eo.put("eid", exam.id)
        exam.sim?.takeIf { !it.isEmpty() }?.let { eo.put("sim", it.toJson()) }
        return eo
    }

    private fun booksToArray(books: List<Book>): JSONArray {
        val booksArr = JSONArray()
        for (book in books) {
            val examsArr = JSONArray()
            for (exam in book.exams) examsArr.put(examToJson(exam))
            booksArr.put(
                JSONObject()
                    .put("name", book.name)
                    .put("exams", examsArr)
                    .put("chapters", JSONArray(book.chapters))
                    .apply { if (book.libId.isNotBlank()) put("lib", book.libId) }
                    .put("bid", book.id)
            )
        }
        return booksArr
    }

    /** JSON ← یک آزمون (بدون شناسه‌دادن؛ شناسه‌های نوشته‌شده همان می‌مانند). state اختیاری است */
    fun examFromJson(eObj: JSONObject, now: Long, state: ParseState = ParseState()): Exam {
        val qArr = eObj.getJSONArray("questions")
        val questions = mutableListOf<Question>()
        for (k in 0 until qArr.length()) {
            val qObj = qArr.getJSONObject(k)
            val t = qObj.optLong("t", 0L)
            if (t <= 0L) state.missingDate = true
            val q = ExamCodec.readQuestion(qObj, "t", now)
            if (q.id.isBlank()) state.missingId = true
            questions.add(q)
        }
        return Exam(
            eObj.getString("title"),
            questions,
            readStrings(eObj.optJSONArray("qf")),
            readStrings(eObj.optJSONArray("af")),
            eObj.optString("ch", ""),
            eObj.optLong("tl", 0L).toInt(),
            eObj.optString("eid", "").also { if (it.isBlank()) state.missingId = true },
            SimRecord.fromJson(eObj.optJSONObject("sim"))
        )
    }

    private fun booksFromArray(booksArr: JSONArray, now: Long, state: ParseState): List<Book> {
        val books = mutableListOf<Book>()
        for (i in 0 until booksArr.length()) {
            val bObj = booksArr.getJSONObject(i)
            val examsArr = bObj.getJSONArray("exams")
            val exams = mutableListOf<Exam>()
            for (j in 0 until examsArr.length()) exams.add(examFromJson(examsArr.getJSONObject(j), now, state))
            val bid = bObj.optString("bid", "")
            if (bid.isBlank()) state.missingId = true // کتابِ قدیمیِ بدون شناسه: یک‌بار شناسه می‌گیرد و ذخیره می‌شود
            books.add(Book(bObj.getString("name"), exams.map { stampIds(it, null) }, readStrings(bObj.optJSONArray("chapters")), bObj.optString("lib", ""), bid.ifBlank { newEntityId() }))
        }
        return ordered(books)
    }

    /** کتاب‌ها همیشه به ترتیب حروف الفبای فارسیِ نام (فصل‌ها هم خودشان در Book.allChapters به ترتیب طبیعی‌اند) */
    fun ordered(books: List<Book>): List<Book> = books.sortedWith { a, b -> PersianSort.compare(a.name, b.name) }

    /** پیش‌خوانی دیتابیس در پس‌زمینه (فقط حافظهٔ میانی را گرم می‌کند؛ چیزی پارس یا نوشته نمی‌شود) */
    fun warmUp(context: Context) { DocDb.read(context, COLL) }

    fun load(context: Context): List<Book> {
        val raw = DocDb.read(context, COLL) ?: return emptyList()
        return try {
            val state = ParseState()
            val books = booksFromArray(JSONArray(raw), System.currentTimeMillis(), state)
            // سوال‌های قدیمیِ بدون تاریخ، همان لحظه تاریخ می‌گیرند و ذخیره می‌شوند
            // سوال‌ها و آزمون‌های قدیمیِ بدون شناسه، یک‌بار شناسه می‌گیرند و ذخیره می‌شوند
            if (state.missingDate || state.missingId) save(context, books)
            books
        } catch (e: Exception) {
            // دادهٔ خراب هرگز پاک نمی‌شود: یک نسخهٔ جدا نگه داشته می‌شود تا ذخیرهٔ بعدی آن را از بین نبرد
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY + "_corrupt", raw).commit()
            emptyList()
        }
    }

    fun save(context: Context, books: List<Book>) {
        DocDb.write(context, COLL, booksToArray(books).toString())
        BookIds.sync(context, books) // دفتر «نام ← شناسه» برای مرور درس‌ها و «اشتباهات من»
    }

    // ---- پشتیبان‌گیری ----

    fun toBackupJson(books: List<Book>): String =
        JSONObject()
            .put("app", "azmoonsaz")
            .put("version", 4)
            .put("exportedAt", System.currentTimeMillis())
            .put("books", booksToArray(books))
            .toString(2)

    /** اگر فایل معتبر نباشد null برمی‌گرداند */
    fun fromBackupJson(raw: String): List<Book>? = try {
        val t = raw.trim()
        val arr = if (t.startsWith("[")) JSONArray(t) else JSONObject(t).getJSONArray("books")
        booksFromArray(arr, System.currentTimeMillis(), ParseState())
    } catch (e: Exception) {
        null
    }

    /** ادغام پشتیبان با داده‌های فعلی (آزمونِ هم‌نام از پشتیبان جایگزین می‌شود) */
    fun merge(current: List<Book>, incoming: List<Book>): List<Book> {
        var result = current
        for (b in incoming) {
            // کتابِ تازه شناسهٔ پشتیبان را نگه می‌دارد (اگر آزاد باشد) تا دادهٔ وابسته‌اش مستقیم وصل شود
            result = if (result.any { it.name == b.name }) result
            else result + Book(b.name, emptyList(), id = if (b.id.isNotBlank() && result.none { it.id == b.id }) b.id else newEntityId())
            // اتصال به کتابِ کتابخانه: فقط اگر پوشهٔ فعلی وصل نیست و آن کتاب به پوشهٔ دیگری وصل نشده
            if (b.linkedId.isNotBlank() && result.none { it.linkedId == b.linkedId }) {
                result = result.map { if (it.name == b.name && it.libId.isBlank()) it.copy(libId = b.libId) else it }
            }
            for (c in b.chapters) result = addChapter(result, b.name, c)
            for (e in b.exams) result = saveExam(result, b.name, null, e)
        }
        return ordered(result)
    }

    // ---- عملیات خالص روی فهرست (بدون تغییر فهرست اصلی) ----

    fun addBook(books: List<Book>, name: String): List<Book> =
        if (books.any { it.name == name }) books else ordered(books + Book(name, emptyList()))

    /** تغییر نام کتابِ آزمون‌ها همراه با چیزهایی که با نام نگه داشته شده‌اند: مرور درس‌ها و «اشتباهات من» */
    fun renameBook(context: Context, books: List<Book>, oldName: String, newName: String): List<Book> {
        // کتابِ دارای شناسه چیزی جابه‌جا نمی‌کند؛ فقط دفتر نام ← شناسه عوض می‌شود. (ذخیرهٔ بعدی دفتر را دوباره می‌نویسد.)
        NotesStore.renameBook(context, oldName, newName)
        WrongStore.renameBook(context, oldName, newName)
        BookIds.rename(context, oldName, newName)
        return renameBook(books, oldName, newName)
    }

    /** تغییر نام فصل همراه با مرور درس‌ها و «اشتباهات من» همان فصل */
    fun renameChapter(context: Context, books: List<Book>, bookName: String, oldName: String, newName: String): List<Book> {
        NotesStore.renameChapter(context, bookName, oldName, newName)
        WrongStore.renameChapter(context, bookName, oldName, newName)
        return renameChapter(books, bookName, oldName, newName)
    }

    fun renameBook(books: List<Book>, oldName: String, newName: String): List<Book> =
        books.map { if (it.name == oldName) it.copy(name = newName) else it }

    // ---- اتصال پوشهٔ آزمون‌ها به کتاب کتابخانه ----

    /** پوشهٔ آزمونِ وصل به این کتابِ کتابخانه (یا null) */
    fun bookForLibrary(books: List<Book>, libId: String): Book? =
        if (libId.isBlank()) null else books.firstOrNull { it.linkedId == libId }

    /** پوشه را به کتابِ کتابخانه وصل می‌کند (هر کتاب فقط به یک پوشه؛ اتصال قبلیِ آن کتاب برداشته می‌شود) */
    fun linkLibrary(books: List<Book>, bookName: String, libId: String): List<Book> =
        books.map {
            when {
                it.name == bookName -> it.copy(libId = libId)
                it.linkedId == libId -> it.copy(libId = Book.NO_LINK)
                else -> it
            }
        }

    /** اتصال را برمی‌دارد و ثبت می‌کند که خودکار دوباره وصل نشود */
    fun unlinkLibrary(books: List<Book>, bookName: String): List<Book> =
        books.map { if (it.name == bookName) it.copy(libId = Book.NO_LINK) else it }

    /**
     * پوشه‌ای که هنوز وصل نیست و نامش (بعد از یکدست‌کردن ارقام، فاصله و نیم‌فاصله) دقیقاً با عنوانِ یک کتابِ کتابخانه یکی است
     * به همان وصل می‌شود؛ فقط وقتی هر دو طرف بی‌ابهام باشند. اتصالی که کتابش دیگر در کتابخانه نیست آزاد حساب می‌شود.
     * اگر چیزی عوض نشود همان فهرست برمی‌گردد.
     */
    fun autoLink(books: List<Book>, library: List<LibSaved>): List<Book> {
        if (library.isEmpty()) return books
        val ids = library.map { it.id }.toSet()
        val taken = HashSet<String>()
        books.forEach { if (it.linkedId in ids) taken.add(it.linkedId) }
        var changed = false
        val out = books.map { b ->
            if (b.libId == Book.NO_LINK || b.linkedId in ids) return@map b
            val k = SpecCompare.key(b.name)
            if (k.isEmpty()) return@map b
            val hits = library.filter { SpecCompare.key(it.title) == k }
            val sameName = books.count { SpecCompare.key(it.name) == k }
            if (hits.size == 1 && sameName == 1 && hits[0].id !in taken) {
                taken.add(hits[0].id)
                changed = true
                b.copy(libId = hits[0].id)
            } else b
        }
        return if (changed) out else books
    }

    fun deleteBook(books: List<Book>, name: String): List<Book> =
        books.filter { it.name != name }

    /** عکسِ مرور درس‌ها و «اشتباهات من» (پیش از حذف کتاب)، برای «برگردان» */
    class Extras(val notes: String, val wrong: String)

    fun snapshotExtras(context: Context): Extras =
        Extras(NotesStore.exportAll(context), WrongStore.exportRaw(context))

    /** بعد از برگرداندنِ کتاب‌ها صدا زده شود: مرور و اشتباهاتِ حذف‌شده برمی‌گردند (چیزی که الان هست پاک نمی‌شود) */
    fun restoreExtras(context: Context, s: Extras) {
        NotesStore.importAll(context, s.notes)
        WrongStore.importRaw(context, s.wrong)
    }

    /** حذف کتاب همراه با مرور درس‌ها و «اشتباهات من»ِ آن (تا به کتابِ تازه‌ای با همین نام وصل نشوند) */
    fun deleteBook(context: Context, books: List<Book>, name: String): List<Book> {
        NotesStore.purgeBook(context, name)
        WrongStore.purgeBook(context, name)
        BookIds.forget(context, name)
        return deleteBook(books, name)
    }

    // ---- فصل‌ها ----

    fun addChapter(books: List<Book>, bookName: String, chapter: String): List<Book> =
        books.map { book ->
            if (book.name != bookName || chapter in book.allChapters) book
            else book.copy(chapters = book.chapters + chapter)
        }

    fun renameChapter(books: List<Book>, bookName: String, oldName: String, newName: String): List<Book> =
        books.map { book ->
            if (book.name != bookName) book
            else book.copy(
                chapters = book.allChapters.map { if (it == oldName) newName else it }.distinct(),
                exams = book.exams.map { if (it.chapter == oldName) it.copy(chapter = newName) else it }
            )
        }

    /**
     * حذف فصل همراه با مرور درس‌ها و «اشتباهات من»ِ آن (تا به فصلِ تازه‌ای با همین نام وصل نشوند).
     * نکته: برای «برگردان» باید قبل از صدا زدن، عکسِ آن‌ها گرفته شود (NotesStore.reviews و WrongStore.exportRaw).
     */
    fun deleteChapter(context: Context, books: List<Book>, bookName: String, chapter: String): List<Book> {
        NotesStore.saveReviews(context, bookName, chapter, emptyList())
        WrongStore.clearChapter(context, bookName, chapter)
        return deleteChapter(books, bookName, chapter)
    }

    /** فصل با همهٔ آزمون‌هایش حذف می‌شود */
    fun deleteChapter(books: List<Book>, bookName: String, chapter: String): List<Book> =
        books.map { book ->
            if (book.name != bookName) book
            else book.copy(
                chapters = book.chapters.filter { it != chapter },
                exams = book.exams.filter { it.chapter != chapter }
            )
        }

    /**
     * ذخیرهٔ آزمون در یک کتاب.
     * originalKey: شناسهٔ (Exam.key) قبلی آزمون هنگام ویرایش (برای آزمون جدید null).
     * اگر کتاب وجود نداشته باشد ساخته می‌شود.
     */
    fun saveExam(books: List<Book>, bookName: String, originalKey: String?, exam: Exam): List<Book> {
        val withBook = if (books.any { it.name == bookName }) books else ordered(books + Book(bookName, emptyList()))
        return withBook.map { book ->
            if (book.name != bookName) {
                book
            } else {
                val list = book.exams.toMutableList()
                val idx = list.indexOfFirst { it.key == (originalKey ?: exam.key) }
                // شناسه‌ها: آزمون و سوالی که ویرایش شده شناسهٔ قبلی‌اش را نگه می‌دارد
                val stamped = stampIds(exam, if (idx >= 0) list[idx] else null)
                if (idx >= 0) list[idx] = stamped else list.add(stamped)
                book.copy(exams = list.filterIndexed { _, e -> e.key != stamped.key || e === stamped })
            }
        }
    }

    /**
     * به آزمون و سوال‌هایش شناسه می‌دهد. سوالِ بی‌شناسه اگر هم‌متن با سوالی از نسخهٔ قبلیِ همین آزمون باشد
     * (در آزمون فایل‌دار: هم‌شماره)، شناسه و نمرهٔ آن را می‌گیرد؛ وگرنه شناسهٔ تازه می‌گیرد.
     * شناسهٔ تکراری داخل یک آزمون (مثلاً ترکیبِ دو نسخه از یک آزمون) هم با شناسهٔ تازه عوض می‌شود.
     */
    fun stampIds(exam: Exam, prev: Exam?): Exam {
        val usedPrev = HashSet<Int>()
        val seen = HashSet<String>()
        val qs = exam.questions.mapIndexed { i, q ->
            var cur = q
            if (cur.id.isBlank() && prev != null) {
                val j: Int? = if (exam.isFileExam) {
                    i.takeIf { it in prev.questions.indices && it !in usedPrev }
                } else if (cur.q.isBlank()) {
                    null
                } else {
                    prev.questions.indices.firstOrNull { it !in usedPrev && prev.questions[it].q == cur.q }
                }
                if (j != null) {
                    usedPrev.add(j)
                    val o = prev.questions[j]
                    cur = cur.copy(id = o.id, points = if (cur.points > 0.0) cur.points else o.points)
                }
            }
            if (cur.id.isBlank() || cur.id in seen) cur = cur.copy(id = newEntityId())
            seen.add(cur.id)
            cur
        }
        val eid = exam.id.ifBlank { prev?.id?.takeIf { it.isNotBlank() } ?: newEntityId() }
        return exam.copy(questions = qs, id = eid)
    }

    /** آیا در این کتاب آزمونی با همین فصل و نام هست؟ */
    fun hasExam(books: List<Book>, bookName: String, exam: Exam): Boolean =
        books.firstOrNull { it.name == bookName }?.exams?.any { it.key == exam.key } == true

    /** اگر آزمونِ هم‌نام هست، به نام آزمون «(۲)»، «(۳)»... اضافه می‌شود تا هر دو نگه داشته شوند */
    fun withUniqueTitle(books: List<Book>, bookName: String, exam: Exam): Exam {
        if (!hasExam(books, bookName, exam)) return exam
        for (n in 2..999) {
            val candidate = exam.copy(title = "${exam.title} ($n)")
            if (!hasExam(books, bookName, candidate)) return candidate
        }
        return exam.copy(title = exam.title + " (" + System.currentTimeMillis() + ")")
    }

    fun deleteExam(books: List<Book>, bookName: String, key: String): List<Book> =
        books.map { book ->
            if (book.name == bookName) book.copy(exams = book.exams.filter { it.key != key }) else book
        }

    // ---- جابه‌جایی و انتقال ----

    /** آزمون را در همان فصل یک جا بالا (delta = -1) یا پایین (delta = +1) می‌برد */
    fun moveExam(books: List<Book>, bookName: String, key: String, delta: Int): List<Book> =
        books.map { book ->
            if (book.name != bookName) return@map book
            val exam = book.exams.firstOrNull { it.key == key } ?: return@map book
            val idxs = book.exams.indices.filter { book.exams[it].chapter == exam.chapter }
            val pos = idxs.indexOfFirst { book.exams[it].key == key }
            val target = pos + delta
            if (pos < 0 || target !in idxs.indices) return@map book
            val list = book.exams.toMutableList()
            val t = list[idxs[pos]]
            list[idxs[pos]] = list[idxs[target]]
            list[idxs[target]] = t
            book.copy(exams = list)
        }

    /** فصل را یک جا بالا یا پایین می‌برد */
    fun moveChapter(books: List<Book>, bookName: String, chapter: String, delta: Int): List<Book> =
        books.map { book ->
            if (book.name != bookName) return@map book
            val list = book.allChapters.toMutableList()
            val pos = list.indexOf(chapter)
            val target = pos + delta
            if (pos < 0 || target !in list.indices) return@map book
            val t = list[pos]
            list[pos] = list[target]
            list[target] = t
            book.copy(chapters = list)
        }

    /**
     * انتقال آزمون به فصلی دیگر (در همان کتاب یا کتابی دیگر).
     * اگر در مقصد آزمونی با همین نام باشد null برمی‌گرداند.
     */
    fun moveExamTo(books: List<Book>, fromBook: String, key: String, toBook: String, toChapter: String): List<Book>? {
        val exam = books.firstOrNull { it.name == fromBook }?.exams?.firstOrNull { it.key == key } ?: return books
        if (fromBook == toBook && exam.chapter == toChapter) return books
        val moved = exam.copy(chapter = toChapter)
        val dest = books.firstOrNull { it.name == toBook }
        if (dest != null && dest.exams.any { it.key == moved.key }) return null
        val removed = deleteExam(books, fromBook, key)
        val withChapter = if (toChapter.isNotBlank()) addChapter(removed, toBook, toChapter) else removed
        return saveExam(withChapter, toBook, null, moved)
    }
}
