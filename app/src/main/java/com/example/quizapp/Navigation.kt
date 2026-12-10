package com.example.quizapp

import androidx.compose.runtime.saveable.Saver

/** صفحه‌های اپ */
sealed interface Screen {
    object Home : Screen
    object Settings : Screen
    data class Import(val prefill: String = "", val book: String = "", val chapter: String = "") : Screen
    object Teacher : Screen
    /** منوی «معلم»: ورود آزمون‌های پاسخ داده شده و دفتر نمرات */
    object TeacherHub : Screen
    /** «مثبت و منفی» در منوی معلم */
    object Marks : Screen
    /** «ورود آزمون‌های پاسخ داده شده»: همهٔ نتیجه‌ها یک‌جا، دسته‌بندی‌شده بر اساس آزمون */
    object ResultsList : Screen
    /** بررسی، نمره‌دهی، مشخص‌کردنِ دانش‌آموز و تأییدِ یک نتیجه (شناسهٔ نتیجه) */
    data class ResultReview(val resultId: String, val fromAnalysis: String = "", val fromClassReport: String = "") : Screen
    /** گزارش تفکیکی کلاس (کلاس، درس و آزمون را معلم انتخاب می‌کند)؛ classId خالی = کلاس فعالِ دفتر */
    data class ClassReport(val classId: String = "") : Screen
    /** کارنامهٔ PDF دانش‌آموزان یک کلاس؛ classId خالی = کلاس فعالِ دفتر */
    data class ReportCards(val classId: String = "", val fromReport: Boolean = false) : Screen
    /** انتخاب آزمون برای تحلیل سوال‌ها (از منوی معلم) */
    object AnalysisList : Screen
    /** تحلیل سوال‌های یک آزمون از روی ورود آزمون‌های پاسخ داده شده (کلید گروه در «ورود آزمون‌های پاسخ داده شده») */
    data class ItemAnalysis(val groupKey: String, val fromResult: String = "") : Screen
    /** «تحلیل آزمون‌های معلم» (زیر «شبیه‌سازی آزمون معلم»): نمونه‌آزمون‌های هر کتاب و سال بارگذاری و تحلیل می‌شود */
    object TeacherAnalysis : Screen
    /** یک تحلیل (شناسهٔ تحلیل): نمونه‌ها، ارسال برای تحلیل و ثبت مشخصات */
    data class TeacherAnalysisEdit(val id: String) : Screen
    /** آزمون ضمن خدمت: ارسال آزمونِ آماده به هوش مصنوعی برای جدا کردن سوال و پاسخ */
    /** mode 0: سوال و پاسخ در PDF؛ mode 1: سوال تایپی + پاسخ دست‌نویس */
    data class InService(val mode: Int = 0) : Screen
    object Online : Screen
    object Search : Screen
    object Library : Screen
    /** sim = باز شدن از «شبیه‌سازی آزمون معلم» در آزمون‌ساز (برگشت به آزمون‌ساز، ارسال با نمونهٔ معلم) */
    data class LibraryBook(val id: String, val title: String, val sim: Boolean = false) : Screen
    data class StudentBook(val bookName: String) : Screen
    data class StudentChapter(val bookName: String, val chapter: String) : Screen
    data class Setup(val bookName: String, val exam: Exam) : Screen
    data class Quiz(val bookName: String, val exam: Exam, val count: Int, val resume: SavedSession? = null) : Screen
    data class ExamMode(
        val bookName: String, val exam: Exam, val count: Int,
        val resume: SavedSession? = null, val studentName: String = ""
    ) : Screen
    data class FileExam(val bookName: String, val exam: Exam) : Screen
    data class TeacherBook(val bookName: String) : Screen
    data class TeacherChapter(val bookName: String, val chapter: String) : Screen
    data class ExamEditor(val bookName: String, val chapter: String, val examKey: String?) : Screen
    data class FileExamEditor(val bookName: String, val chapter: String, val examKey: String?) : Screen
    data class TestEditor(val bookName: String, val chapter: String, val examKey: String?) : Screen
    /** «دانش‌آموزان» در منوی معلم: ثبت‌نام، ویرایش مشخصات و حذف */
    object Students : Screen
    /** دفتر نمرات معلم: فهرست دروس و جست‌وجوی دانش‌آموز */
    object Gradebook : Screen
    /** جدول نمره‌های یک درس (شناسهٔ درس) */
    data class Grades(val subjectId: String, val fromReport: String = "") : Screen
    /** «امتحان بدون پاسخ»: صفحهٔ جدا برای دانش‌آموز؛ بدون سرتیتر و تب‌های برنامه، بدون ذخیره در کتاب‌ها */
    data class Sealed(val shared: SharedExam) : Screen
}

private const val MAX_SAVED_PREFILL = 20000

/**
 * ذخیرهٔ صفحهٔ فعلی برای زمانی که سیستم برنامه را هنگام باز بودن انتخابگر فایل می‌بندد.
 * صفحه‌های دارای آزمون فقط با نام کتاب/فصل/آزمون ذخیره می‌شوند و هنگام بازگشت از روی فهرست کتاب‌ها ساخته می‌شوند.
 */
fun screenSaver(booksProvider: () -> List<Book>): Saver<Screen, ArrayList<String>> = Saver(
    save = { s ->
        when (s) {
            is Screen.Home -> arrayListOf("home")
            is Screen.Settings -> arrayListOf("settings")
            is Screen.Teacher -> arrayListOf("teacher")
            is Screen.TeacherHub -> arrayListOf("thub")
            is Screen.ResultsList -> arrayListOf("rlist")
            is Screen.ResultReview -> arrayListOf("rrev", s.resultId, s.fromAnalysis, s.fromClassReport)
            is Screen.ClassReport -> arrayListOf("creport", s.classId)
            is Screen.ReportCards -> arrayListOf("rcards", s.classId, if (s.fromReport) "1" else "0")
            is Screen.AnalysisList -> arrayListOf("alist")
            is Screen.ItemAnalysis -> arrayListOf("ianalysis", s.groupKey, s.fromResult)
            is Screen.TeacherAnalysis -> arrayListOf("tanalysis")
            is Screen.TeacherAnalysisEdit -> arrayListOf("tanedit", s.id)
            is Screen.InService -> arrayListOf("inservice", s.mode.toString())
            is Screen.Online -> arrayListOf("online")
            is Screen.Search -> arrayListOf("search")
            is Screen.Library -> arrayListOf("library")
            is Screen.LibraryBook -> arrayListOf("libbook", s.id, s.title, if (s.sim) "1" else "0")
            is Screen.Import -> arrayListOf("import", if (s.prefill.length <= MAX_SAVED_PREFILL) s.prefill else "", s.book, s.chapter)
            is Screen.StudentBook -> arrayListOf("sbook", s.bookName)
            is Screen.StudentChapter -> arrayListOf("schap", s.bookName, s.chapter)
            is Screen.Setup -> arrayListOf("setup", s.bookName, s.exam.chapter, s.exam.title)
            is Screen.Quiz -> arrayListOf("quiz", s.bookName, s.exam.chapter, s.exam.title, s.count.toString())
            is Screen.ExamMode -> arrayListOf("emode", s.bookName, s.exam.chapter, s.exam.title, s.count.toString())
            is Screen.FileExam -> arrayListOf("fexam", s.bookName, s.exam.chapter, s.exam.title)
            is Screen.TeacherBook -> arrayListOf("tbook", s.bookName)
            is Screen.TeacherChapter -> arrayListOf("tchap", s.bookName, s.chapter)
            is Screen.ExamEditor ->
                arrayListOf("ed", s.bookName, s.chapter).also { l -> s.examKey?.let { l.add(it) } }
            is Screen.FileExamEditor ->
                arrayListOf("fed", s.bookName, s.chapter).also { l -> s.examKey?.let { l.add(it) } }
            is Screen.TestEditor ->
                arrayListOf("ted", s.bookName, s.chapter).also { l -> s.examKey?.let { l.add(it) } }
            is Screen.Students -> arrayListOf("students")
            is Screen.Marks -> arrayListOf("marks")
            is Screen.Gradebook -> arrayListOf("gbook")
            is Screen.Grades -> arrayListOf("grades", s.subjectId, s.fromReport)
            is Screen.Sealed -> arrayListOf("home") // بعد از بسته‌شدنِ کاملِ برنامه، آزمون را باید دوباره از فایل باز کرد
        }
    },
    restore = { l ->
        val books = booksProvider()
        fun exam(book: String, chapter: String, title: String): Exam? =
            books.firstOrNull { it.name == book }?.exams?.firstOrNull { it.chapter == chapter && it.title == title }
        try {
            when (l[0]) {
                "settings" -> Screen.Settings
                "teacher" -> Screen.Teacher
                "thub" -> Screen.TeacherHub
                "rlist" -> Screen.ResultsList
                "rrev" -> Screen.ResultReview(l[1], l.getOrElse(2) { "" }, l.getOrElse(3) { "" })
                "creport" -> Screen.ClassReport(l.getOrElse(1) { "" })
                "rcards" -> Screen.ReportCards(l.getOrElse(1) { "" }, l.getOrNull(2) == "1")
                "alist" -> Screen.AnalysisList
                "ianalysis" -> Screen.ItemAnalysis(l[1], l.getOrElse(2) { "" })
                "tanalysis" -> Screen.TeacherAnalysis
                "tanedit" -> Screen.TeacherAnalysisEdit(l[1])
                "inservice" -> Screen.InService(l.getOrNull(1)?.toIntOrNull() ?: 0)
                "online" -> Screen.Online
                "search" -> Screen.Search
                "library" -> Screen.Library
                "libbook" -> Screen.LibraryBook(l[1], l[2], l.getOrNull(3) == "1")
                "import" -> Screen.Import(l.getOrElse(1) { "" }, l.getOrElse(2) { "" }, l.getOrElse(3) { "" })
                "sbook" -> Screen.StudentBook(l[1])
                "schap" -> Screen.StudentChapter(l[1], l[2])
                "setup" -> exam(l[1], l[2], l[3])?.let { Screen.Setup(l[1], it) } ?: Screen.StudentChapter(l[1], l[2])
                "quiz" -> exam(l[1], l[2], l[3])?.let { Screen.Setup(l[1], it) } ?: Screen.StudentChapter(l[1], l[2])
                "emode" -> exam(l[1], l[2], l[3])?.let { Screen.Setup(l[1], it) } ?: Screen.StudentChapter(l[1], l[2])
                "fexam" -> exam(l[1], l[2], l[3])?.let { Screen.FileExam(l[1], it) } ?: Screen.StudentChapter(l[1], l[2])
                "tbook" -> Screen.TeacherBook(l[1])
                "tchap" -> Screen.TeacherChapter(l[1], l[2])
                "ed" -> Screen.ExamEditor(l[1], l[2], l.getOrNull(3))
                "fed" -> Screen.FileExamEditor(l[1], l[2], l.getOrNull(3))
                "ted" -> Screen.TestEditor(l[1], l[2], l.getOrNull(3))
                "students" -> Screen.Students
                "marks" -> Screen.Marks
                "gbook" -> Screen.Gradebook
                "grades" -> Screen.Grades(l[1], l.getOrElse(2) { "" })
                else -> Screen.Home
            }
        } catch (e: Exception) {
            Screen.Home
        }
    }
)

/** چیزهایی که قاعدهٔ «بازگشت» از وضعیت برنامه لازم دارد (تا خود قاعده‌ها تابعِ خالص بمانند) */
class NavEnv(
    val hasChapters: (String) -> Boolean,
    val onlyChapter: (String) -> String?,
    val onlineParent: () -> Screen
)

/** قاعده‌های ناوبری: بازگشت به صفحهٔ والد، صفحهٔ اصلیِ هر تب و عنوان پیش‌فرض نوار بالا */
object NavRules {
    fun parentOf(s: Screen, env: NavEnv): Screen = when (s) {
        is Screen.Home -> Screen.Home
        is Screen.Settings -> Screen.Home
        is Screen.Teacher -> Screen.Home
        is Screen.TeacherHub -> Screen.Home
        is Screen.ResultsList -> Screen.TeacherHub
        is Screen.ResultReview -> when {
            s.fromAnalysis.isNotBlank() -> Screen.ItemAnalysis(s.fromAnalysis)
            s.fromClassReport.isNotBlank() -> Screen.ClassReport(s.fromClassReport)
            else -> Screen.ResultsList
        }
        is Screen.ClassReport -> Screen.TeacherHub
        is Screen.ReportCards -> if (s.fromReport) Screen.ClassReport(s.classId) else Screen.TeacherHub
        is Screen.AnalysisList -> Screen.TeacherHub
        is Screen.ItemAnalysis -> if (s.fromResult.isNotBlank()) Screen.ResultReview(s.fromResult) else Screen.AnalysisList
        is Screen.TeacherAnalysis -> Screen.Import()
        is Screen.TeacherAnalysisEdit -> Screen.TeacherAnalysis
        is Screen.InService -> Screen.Import()
        is Screen.Import -> Screen.Home
        is Screen.Online -> env.onlineParent()
        is Screen.Search -> Screen.Import()
        is Screen.Library -> Screen.Home
        is Screen.LibraryBook -> if (s.sim) Screen.Import() else Screen.Library
        is Screen.StudentBook -> Screen.Home
        is Screen.StudentChapter ->
            if (env.hasChapters(s.bookName) && env.onlyChapter(s.bookName) == null) Screen.StudentBook(s.bookName) else Screen.Home
        is Screen.Setup -> Screen.StudentChapter(s.bookName, s.exam.chapter)
        is Screen.Quiz -> Screen.Setup(s.bookName, s.exam)
        is Screen.ExamMode -> Screen.StudentChapter(s.bookName, s.exam.chapter)
        is Screen.FileExam -> Screen.StudentChapter(s.bookName, s.exam.chapter)
        is Screen.TeacherBook -> Screen.Teacher
        is Screen.TeacherChapter -> Screen.TeacherBook(s.bookName)
        is Screen.ExamEditor -> Screen.TeacherChapter(s.bookName, s.chapter)
        is Screen.FileExamEditor -> Screen.TeacherChapter(s.bookName, s.chapter)
        is Screen.TestEditor -> Screen.TeacherChapter(s.bookName, s.chapter)
        is Screen.Students -> Screen.TeacherHub
        is Screen.Marks -> Screen.TeacherHub
        is Screen.Gradebook -> Screen.TeacherHub
        is Screen.Grades -> if (s.fromReport.isNotBlank()) Screen.ClassReport(s.fromReport) else Screen.Gradebook
        is Screen.Sealed -> Screen.Home
    }

    // صفحهٔ اصلیِ تبی که الان در آن هستیم (دکمهٔ «خانه» به همین‌جا برمی‌گردد)
    fun tabRootOf(s: Screen): Screen = when (s) {
        is Screen.LibraryBook -> if (s.sim) Screen.Import() else Screen.Library
        is Screen.Library -> Screen.Library
        is Screen.Import, is Screen.Search, is Screen.Online -> Screen.Import()
        is Screen.InService -> Screen.Import()
        is Screen.TeacherAnalysis, is Screen.TeacherAnalysisEdit -> Screen.Import()
        is Screen.TeacherHub, is Screen.ResultsList, is Screen.ResultReview, is Screen.AnalysisList, is Screen.ItemAnalysis,
        is Screen.ClassReport, is Screen.ReportCards, is Screen.Students, is Screen.Marks, is Screen.Gradebook, is Screen.Grades -> Screen.TeacherHub
        is Screen.Teacher, is Screen.TeacherBook, is Screen.TeacherChapter,
        is Screen.ExamEditor, is Screen.FileExamEditor, is Screen.TestEditor -> Screen.Teacher
        else -> Screen.Home
    }

    /** عنوان پیش‌فرض نوار بالا برای صفحه‌هایی که خودشان عنوان نمی‌گذارند */
    fun defaultHeaderTitle(s: Screen): String = when (s) {
        is Screen.Home -> "آزمون‌ها"
        is Screen.Settings -> "تنظیمات"
        is Screen.Import -> "آزمون‌ساز"
        is Screen.Teacher, is Screen.Library -> "مدیریت"
        is Screen.TeacherAnalysis, is Screen.TeacherAnalysisEdit -> "تحلیل آزمون‌های معلم"
        is Screen.TeacherHub -> "معلم"
        is Screen.LibraryBook -> s.title
        is Screen.Search -> "جست‌وجو"
        is Screen.FileExamEditor -> "آزمون از فایل"
        else -> "آزمون‌یار"
    }
}
