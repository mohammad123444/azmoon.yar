package com.example.quizapp

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import com.example.quizapp.screens.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import com.example.quizapp.screens.ExamEditorScreen
import com.example.quizapp.screens.ExamModeScreen
import com.example.quizapp.screens.ExamTestEditorScreen
import com.example.quizapp.screens.TeacherResultsScreen
import com.example.quizapp.screens.FileExamEditorScreen
import com.example.quizapp.screens.FileExamScreen
import com.example.quizapp.screens.HomeScreen
import com.example.quizapp.screens.ImportScreen
import com.example.quizapp.screens.QuizScreen
import com.example.quizapp.screens.SettingsScreen
import com.example.quizapp.screens.SetupScreen
import com.example.quizapp.screens.StudentBookScreen
import com.example.quizapp.screens.StudentChapterScreen
import com.example.quizapp.screens.TeacherBookScreen
import com.example.quizapp.screens.TeacherChapterScreen
import com.example.quizapp.screens.LibraryBookScreen
import com.example.quizapp.screens.LibraryScreen
import com.example.quizapp.screens.LocalSetHeaderTitle
import com.example.quizapp.screens.ManageTabs
import com.example.quizapp.screens.OnlineExamScreen
import com.example.quizapp.screens.PdfSearchScreen
import com.example.quizapp.screens.PdfSearchState
import com.example.quizapp.screens.LibrarySearchState
import com.example.quizapp.screens.RestoreBackupDialog
import com.example.quizapp.screens.TeacherScreen
import com.example.quizapp.ui.theme.QuizAppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** پیشوندِ ورودی‌هایی که فایل هستند (zip، JSON یا متن)؛ محتوا بعداً در پس‌زمینه خوانده می‌شود */
private const val FILE_PREFIX = "azmoon-file:"

class MainActivity : ComponentActivity() {
    // لینک یا فایل آزمونی که از بیرون برنامه رسیده است
    private val incomingLink = mutableStateOf<String?>(null)

    private fun linkFrom(intent: Intent?): String? {
        if (intent == null) return null
        val uri: Uri? = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND ->
                if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                }
            else -> null
        }
        if (uri == null) return null
        return if (uri.scheme == "content" || uri.scheme == "file") FILE_PREFIX + uri.toString() else uri.toString()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingLink.value = linkFrom(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReport.install(this)
        val lastCrash = CrashReport.pending(this)
        if (lastCrash != null) {
            // دفعهٔ قبل خطایی رخ داده؛ ابتدا متن آن نشان داده می‌شود تا قابل ارسال باشد
            CrashReport.show(this, lastCrash) { recreate() }
            return
        }
        incomingLink.value = linkFrom(intent)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            var settings by remember { mutableStateOf(AppSettings.load(this@MainActivity)) }
            val baseDensity = LocalDensity.current
            // اندازهٔ نوشته‌ها (کوچک / متوسط / بزرگ) برای کل برنامه
            val scaledDensity = remember(baseDensity, settings.fontLevel) {
                Density(baseDensity.density, baseDensity.fontScale * AppSettings.fontFactor(settings.fontLevel))
            }
            val dark = when (settings.themeMode) {
                1 -> false
                2 -> true
                else -> isSystemInDarkTheme()
            }
            QuizAppTheme(darkTheme = dark) {
                // اجبار RTL برای کل رابط کاربری
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalDensity provides scaledDensity,
                    LocalAppSettings provides settings
                ) {
                    AppRoot(
                        incomingLink = incomingLink.value,
                        onLinkHandled = { incomingLink.value = null },
                        settings = settings,
                        onSettingsChange = {
                            settings = it
                            AppSettings.save(this@MainActivity, it)
                        }
                    )
                }
            }
        }
    }
}

/** صفحه‌های اپ */
sealed interface Screen {
    object Home : Screen
    object Settings : Screen
    data class Import(val prefill: String = "", val book: String = "", val chapter: String = "") : Screen
    object Teacher : Screen
    /** منوی «معلم»: دفتر نمرات و نتایج */
    object TeacherHub : Screen
    /** فهرست «آزمون‌های ارسال‌شده» (هر ارسال یک رکورد) */
    object SentList : Screen
    /** نتیجه‌ها و نمره‌دهیِ یک آزمون ارسال‌شده */
    data class SentResults(val sentId: String) : Screen
    /** فهرست آزمون‌های تستی برای دیدن نتایج */
    object ResultsList : Screen
    /** آزمون ضمن خدمت: ارسال آزمونِ آماده به هوش مصنوعی برای جدا کردن سوال و پاسخ */
    /** mode 0: سوال و پاسخ در PDF؛ mode 1: سوال تایپی + پاسخ دست‌نویس */
    data class InService(val mode: Int = 0) : Screen
    object Online : Screen
    object Search : Screen
    object Library : Screen
    data class LibraryBook(val id: String, val title: String) : Screen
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
    data class TeacherResults(val bookName: String, val chapter: String, val examKey: String) : Screen
    /** دفتر نمرات معلم: فهرست دروس و دانش‌آموزان */
    object Gradebook : Screen
    /** جدول نمره‌های یک درس (شناسهٔ درس) */
    data class Grades(val subjectId: String) : Screen
    /** «امتحان بدون پاسخ»: صفحهٔ جدا برای دانش‌آموز؛ بدون سرتیتر و تب‌های برنامه، بدون ذخیره در کتاب‌ها */
    data class Sealed(val shared: SharedExam) : Screen
}

private const val MAX_SAVED_PREFILL = 20000

/**
 * ذخیرهٔ صفحهٔ فعلی برای زمانی که سیستم برنامه را هنگام باز بودن انتخابگر فایل می‌بندد.
 * صفحه‌های دارای آزمون فقط با نام کتاب/فصل/آزمون ذخیره می‌شوند و هنگام بازگشت از روی فهرست کتاب‌ها ساخته می‌شوند.
 */
private fun screenSaver(booksProvider: () -> List<Book>): Saver<Screen, ArrayList<String>> = Saver(
    save = { s ->
        when (s) {
            is Screen.Home -> arrayListOf("home")
            is Screen.Settings -> arrayListOf("settings")
            is Screen.Teacher -> arrayListOf("teacher")
            is Screen.TeacherHub -> arrayListOf("thub")
            is Screen.ResultsList -> arrayListOf("rlist")
            is Screen.SentList -> arrayListOf("sentlist")
            is Screen.SentResults -> arrayListOf("sres", s.sentId)
            is Screen.InService -> arrayListOf("inservice", s.mode.toString())
            is Screen.Online -> arrayListOf("online")
            is Screen.Search -> arrayListOf("search")
            is Screen.Library -> arrayListOf("library")
            is Screen.LibraryBook -> arrayListOf("libbook", s.id, s.title)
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
            is Screen.TeacherResults -> arrayListOf("tres", s.bookName, s.chapter, s.examKey)
            is Screen.Gradebook -> arrayListOf("gbook")
            is Screen.Grades -> arrayListOf("grades", s.subjectId)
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
                "sentlist" -> Screen.SentList
                "sres" -> Screen.SentResults(l[1])
                "inservice" -> Screen.InService(l.getOrNull(1)?.toIntOrNull() ?: 0)
                "online" -> Screen.Online
                "search" -> Screen.Search
                "library" -> Screen.Library
                "libbook" -> Screen.LibraryBook(l[1], l[2])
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
                "tres" -> Screen.TeacherResults(l[1], l[2], l[3])
                "gbook" -> Screen.Gradebook
                "grades" -> Screen.Grades(l[1])
                else -> Screen.Home
            }
        } catch (e: Exception) {
            Screen.Home
        }
    }
)

@Composable
private fun AppHeader(title: String, showBack: Boolean, onBack: () -> Unit, onHome: () -> Unit, onSettings: () -> Unit) {
    // نام برنامه در یک گوشه؛ دکمهٔ «خانه» و «تنظیمات» کنار هم در گوشهٔ مقابل (در همهٔ صفحه‌ها)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_app_logo),
            contentDescription = null,
            modifier = Modifier.size(32.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        // «بازگشت» کنار «خانه» (در همهٔ صفحه‌هایی که صفحهٔ اصلی نیستند)
        if (showBack) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) { Text("→", fontSize = 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
            Spacer(Modifier.width(8.dp))
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { onHome() },
            contentAlignment = Alignment.Center
        ) { Text("🏠", fontSize = 20.sp) }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { onSettings() },
            contentAlignment = Alignment.Center
        ) { Text("⚙️", fontSize = 20.sp) }
    }
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

/** چهار تب پایین صفحه (از راست): معلم، آزمون‌ها، آزمون‌ساز، مدیریت (کتابخانه و کتاب‌ها داخل مدیریت‌اند). تنظیمات با ⚙️ بالای صفحه است. */
@Composable
private fun BottomTabs(screen: Screen, onGo: (Screen) -> Unit) {
    NavigationBar(windowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp)) {
        val tabs = listOf(
            Triple("👩‍🏫", "معلم", Screen.TeacherHub as Screen),
            Triple("🎓", "آزمون‌ها", Screen.Home as Screen),
            Triple("📥", "آزمون‌ساز", Screen.Import() as Screen),
            Triple("🗂️", "مدیریت", Screen.Library as Screen)
        )
        tabs.forEach { (icon, label, target) ->
            val selected = when (target) {
                is Screen.Home -> screen is Screen.Home
                is Screen.TeacherHub -> screen is Screen.TeacherHub
                is Screen.Library -> screen is Screen.Library || screen is Screen.Teacher
                else -> screen is Screen.Import
            }
            NavigationBarItem(
                selected = selected,
                onClick = { if (!selected) onGo(target) },
                icon = { Text(icon, fontSize = 20.sp) },
                label = { Text(label, maxLines = 1, fontSize = 11.sp, overflow = TextOverflow.Ellipsis) },
                alwaysShowLabel = true
            )
        }
    }
}

/** عنوان پیش‌فرض نوار بالا برای صفحه‌هایی که خودشان عنوان نمی‌گذارند */
private fun defaultHeaderTitle(s: Screen): String = when (s) {
    is Screen.Home -> "آزمون‌ها"
    is Screen.Settings -> "تنظیمات"
    is Screen.Import -> "آزمون‌ساز"
    is Screen.Teacher, is Screen.Library -> "مدیریت"
    is Screen.TeacherHub -> "معلم"
    is Screen.LibraryBook -> s.title
    is Screen.Search -> "جست‌وجو"
    is Screen.FileExamEditor -> "آزمون از فایل"
    else -> "آزمون‌یار"
}

@Composable
fun AppRoot(
    incomingLink: String?,
    onLinkHandled: () -> Unit,
    settings: AppSettingsState,
    onSettingsChange: (AppSettingsState) -> Unit
) {
    val context = LocalContext.current
    var books by remember { mutableStateOf(ExamStore.load(context)) }
    // فایل پشتیبانی که منتظر انتخابِ «ادغام یا جایگزینی» است
    var pendingRestore by remember { mutableStateOf<List<Book>?>(null) }
    // آزمونِ دریافتی که هم‌نامش از قبل هست و منتظر تصمیم کاربر است
    var pendingImport by remember { mutableStateOf<SharedExam?>(null) }
    var resumeTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    var screen by rememberSaveable(stateSaver = screenSaver { books }) { mutableStateOf<Screen>(Screen.Home) }
    val backDispatcher = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    // عبارت جستجو و نتیجه‌ها اینجا نگه داشته می‌شود تا با رفتن به صفحهٔ دیگر و برگشتن پاک نشود
    val searchState = remember { PdfSearchState() }
    val librarySearch = remember { LibrarySearchState() }
    // جست‌وجوی صفحهٔ اصلی (کتاب، فصل، آزمون) هم همین‌طور
    var homeQuery by rememberSaveable { mutableStateOf("") }
    // با هر ذخیره یا پاک شدنِ وضعیت آزمون بالا می‌رود تا کارت «ادامهٔ آزمون» تازه شود
    var sessionVersion by remember { mutableIntStateOf(0) }
    // با هر بار زدن «خانه» بالا می‌رود تا هر پنجره/پیش‌نمایش/جستجوی بازِ صفحه بسته شود
    var homeTick by remember { mutableIntStateOf(0) }
    // صفحهٔ «انتخاب صفحه‌ها» با دکمهٔ برگشت به همان جایی برمی‌گردد که از آن آمده (جستجو یا دریافت آزمون)
    var onlineParent by remember { mutableStateOf<Screen>(Screen.Import()) }
    // سال تحصیلی انتخاب‌شده در کتابخانه؛ هر بار که تب کتابخانه زده می‌شود دوباره پرسیده می‌شود
    var libraryYear by rememberSaveable { mutableStateOf<String?>(null) }
    // عنوان نوار بالا: صفحه‌ها با HeaderTitleEffect عنوان خودشان را جای «آزمون‌یار» می‌گذارند
    var headerTitle by remember { mutableStateOf<String?>(null) }

    fun updateBooks(newBooks: List<Book>) {
        ExamStore.save(context, newBooks)
        books = newBooks
        // فایل‌های PDF/عکسی که دیگر هیچ آزمونی از آن‌ها استفاده نمی‌کند پاک می‌شوند (فایل‌های تازه نگه داشته می‌شوند)
        ExamFiles.cleanup(context, newBooks)
        // وضعیت آزمون‌هایی که حذف یا ویرایش شده‌اند دیگر قابل ادامه نیست
        SessionStore.prune(context, newBooks)
        sessionVersion++
    }

    fun finishImport(shared: SharedExam) {
        updateBooks(ExamStore.saveExam(books, shared.book, null, shared.exam))
        Toast.makeText(context, "آزمون «${shared.exam.title}» ذخیره شد", Toast.LENGTH_LONG).show()
        screen = Screen.Home
    }

    // آزمونِ دریافتی: اگر هم‌نام دارد، بدون پرسیدن جای آزمون قبلی نمی‌نشیند
    fun requestImport(shared: SharedExam) {
        // آزمونِ «بدون پاسخ» وارد کتاب‌ها نمی‌شود؛ در صفحهٔ جدا و مستقل باز می‌شود
        if (shared.sealed) {
            screen = Screen.Sealed(shared)
            return
        }
        if (ExamStore.hasExam(books, shared.book, shared.exam)) pendingImport = shared else finishImport(shared)
    }

    fun saveSession(bookName: String, exam: Exam, session: SavedSession) {
        // آزمونِ ترکیبی (ساخته‌شده از چند آزمون) در کتاب نیست و ذخیره نمی‌شود
        if (!ExamStore.hasExam(books, bookName, exam)) return
        SessionStore.put(context, session)
        sessionVersion++
    }

    fun clearSession(bookName: String, exam: Exam) {
        SessionStore.remove(context, SessionLogic.keyOf(bookName, exam.chapter, exam.title))
        sessionVersion++
    }

    fun resumeScreenFor(session: SavedSession, exam: Exam): Screen =
        if (session.mode == SessionLogic.MODE_EXAM) Screen.ExamMode(session.bookName, exam, session.order.size, session)
        else Screen.Quiz(session.bookName, exam, session.order.size, session)

    // فایل یا لینکی که از بیرون رسیده: اگر معتبر باشد ذخیره می‌شود، وگرنه صفحهٔ دریافت باز می‌شود
    LaunchedEffect(incomingLink) {
        val link = incomingLink
        if (link != null) {
            if (link.startsWith(FILE_PREFIX)) {
                val uri = Uri.parse(link.removePrefix(FILE_PREFIX))
                val incoming = withContext(Dispatchers.IO) {
                    try {
                        ExamPackage.readIncomingFromUri(context, uri)
                    } catch (e: Exception) {
                        null
                    }
                }
                val shared = incoming?.exam
                if (incoming?.pdf == true) {
                    onlineParent = Screen.Import()
                    screen = Screen.Online
                } else if (incoming?.backup != null) {
                    pendingRestore = incoming.backup
                    screen = Screen.Settings
                } else if (shared != null) {
                    requestImport(shared)
                } else {
                    Toast.makeText(
                        context,
                        "این فایل، فایل آزمون‌یار نیست یا خراب است. آزمون‌های شما بدون تغییر ماندند.",
                        Toast.LENGTH_LONG
                    ).show()
                    screen = Screen.Import()
                }
            } else {
                val shared = ExamText.fromShareText(link)
                val studentResult = if (shared == null) ResultCodec.fromText(link) else null
                if (studentResult != null) {
                    // نتیجهٔ دانش‌آموز (فقط در دستگاه معلم کاربرد دارد): ذخیره و نمایش در صفحهٔ نتایج
                    ResultStore.add(context, studentResult)
                    // اول ارسالی که این نتیجه به آن تعلق دارد؛ بعد آزمون‌های کتاب
                    val sentList = SentStore.loadAll(context)
                    var target: Screen? = SentLogic.owner(studentResult, sentList)?.let { Screen.SentResults(it.id) }
                    for (b in books) for (e in b.exams) {
                        if (target == null && ResultStore.forExam(listOf(StoredResult(studentResult, 0L)), b.name, e, sentList).isNotEmpty()) {
                            target = Screen.TeacherResults(b.name, e.chapter, e.key)
                        }
                    }
                    if (target != null) {
                        Toast.makeText(context, "نتیجهٔ ${studentResult.studentName} ذخیره شد", Toast.LENGTH_LONG).show()
                        screen = target
                    } else {
                        Toast.makeText(
                            context,
                            "این نتیجه مربوط به آزمونی است که در این دستگاه نیست. آزمون را بسازید یا وارد کنید و نتیجه را دوباره باز کنید.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                } else if (shared != null) {
                    requestImport(shared)
                } else {
                    screen = Screen.Import(link)
                }
            }
            onLinkHandled()
        }
    }

    // آزمون‌هایی که فصل‌بندی دارند؛ اگر نه (آزمون‌های قدیمی)، مستقیم فهرست آزمون‌ها باز می‌شود
    fun hasChapters(bookName: String): Boolean {
        val book = books.firstOrNull { it.name == bookName } ?: return false
        return NotesStore.visibleChapters(context, book).isNotEmpty()
    }

    // اگر کتاب فقط یک فصل دارد (و آزمونِ بدون فصل ندارد)، انتخاب فصل حذف می‌شود تا مسیر کوتاه‌تر شود
    fun onlyChapter(bookName: String): String? {
        val book = books.firstOrNull { it.name == bookName } ?: return null
        val chapters = NotesStore.visibleChapters(context, book)
        return if (chapters.size == 1 && book.unsortedExams.isEmpty()) chapters[0] else null
    }

    fun parentOf(s: Screen): Screen = when (s) {
        is Screen.Home -> Screen.Home
        is Screen.Settings -> Screen.Home
        is Screen.Teacher -> Screen.Home
        is Screen.TeacherHub -> Screen.Home
        is Screen.ResultsList -> Screen.TeacherHub
        is Screen.SentList -> Screen.TeacherHub
        is Screen.SentResults -> Screen.SentList
        is Screen.InService -> Screen.Import()
        is Screen.Import -> Screen.Home
        is Screen.Online -> onlineParent
        is Screen.Search -> Screen.Import()
        is Screen.Library -> Screen.Home
        is Screen.LibraryBook -> Screen.Library
        is Screen.StudentBook -> Screen.Home
        is Screen.StudentChapter ->
            if (hasChapters(s.bookName) && onlyChapter(s.bookName) == null) Screen.StudentBook(s.bookName) else Screen.Home
        is Screen.Setup -> Screen.StudentChapter(s.bookName, s.exam.chapter)
        is Screen.Quiz -> Screen.Setup(s.bookName, s.exam)
        is Screen.ExamMode -> Screen.StudentChapter(s.bookName, s.exam.chapter)
        is Screen.FileExam -> Screen.StudentChapter(s.bookName, s.exam.chapter)
        is Screen.TeacherBook -> Screen.Teacher
        is Screen.TeacherChapter -> Screen.TeacherBook(s.bookName)
        is Screen.ExamEditor -> Screen.TeacherChapter(s.bookName, s.chapter)
        is Screen.FileExamEditor -> Screen.TeacherChapter(s.bookName, s.chapter)
        is Screen.TestEditor -> Screen.TeacherChapter(s.bookName, s.chapter)
        is Screen.TeacherResults -> Screen.ResultsList
        is Screen.Gradebook -> Screen.TeacherHub
        is Screen.Grades -> Screen.Gradebook
        is Screen.Sealed -> Screen.Home
    }

    // صفحهٔ اصلیِ تبی که الان در آن هستیم (دکمهٔ «خانه» به همین‌جا برمی‌گردد)
    fun tabRootOf(s: Screen): Screen = when (s) {
        is Screen.Library, is Screen.LibraryBook -> Screen.Library
        is Screen.Import, is Screen.Search, is Screen.Online -> Screen.Import()
        is Screen.InService -> Screen.Import()
        is Screen.TeacherHub, is Screen.ResultsList, is Screen.SentList, is Screen.SentResults,
        is Screen.TeacherResults, is Screen.Gradebook, is Screen.Grades -> Screen.TeacherHub
        is Screen.Teacher, is Screen.TeacherBook, is Screen.TeacherChapter,
        is Screen.ExamEditor, is Screen.FileExamEditor, is Screen.TestEditor -> Screen.Teacher
        else -> Screen.Home
    }

    BackHandler(enabled = screen !is Screen.Home && screen !is Screen.Sealed) {
        screen = parentOf(screen)
    }

    // نام و آیکون برنامه بالا و چهار تب پایین، فقط در صفحه‌های اصلی دیده می‌شوند
    val showChrome = screen is Screen.Home || screen is Screen.Teacher || screen is Screen.TeacherHub ||
        screen is Screen.Import || screen is Screen.Settings || screen is Screen.Library
    val keyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    // آزمونِ نیمه‌تمامِ واقعی برای کارت «ادامه» (فقط در صفحهٔ اصلی لازم است)
    val resumeInfo = remember(books, screen, sessionVersion) {
        if (screen is Screen.Home) SessionLogic.latestValid(SessionStore.loadAll(context), books) else null
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        CompositionLocalProvider(LocalSetHeaderTitle provides { t: String? -> headerTitle = t }) {
        Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
            // دکمهٔ «خانه» کنار «تنظیمات» در همهٔ صفحه‌هاست تا بدون چند بار «برگشت» به صفحهٔ اول برگردیم
            if (screen !is Screen.Sealed) AppHeader(
                title = headerTitle ?: defaultHeaderTitle(screen),
                showBack = screen !is Screen.Home,
                // مثل دکمهٔ بازگشتِ خودِ گوشی؛ اگر صفحه جزئیاتِ داخلی باز دارد اول همان بسته می‌شود
                onBack = { backDispatcher?.onBackPressed() },
                onHome = {
                    // تحت هر شرایطی (جستجو، پیش‌نمایش، در حال دانلود/ذخیره، کیبورد باز) به صفحهٔ اصلی همان منو برمی‌گردد
                    val root = tabRootOf(screen)
                    if (root is Screen.Library) {
                        libraryYear = null
                        librarySearch.open = false
                    }
                    if (root is Screen.Home) homeQuery = ""
                    screen = root
                    homeTick++
                },
                onSettings = { if (screen !is Screen.Settings) screen = Screen.Settings }
            )
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                androidx.compose.runtime.key(homeTick) {
                when (val s = screen) {
                    is Screen.Home -> HomeScreen(
                        books = books,
                        query = homeQuery,
                        onQueryChange = { homeQuery = it },
                        resume = resumeInfo,
                        onResume = { session, exam -> screen = resumeScreenFor(session, exam) },
                        onOpenBook = { name ->
                            val only = onlyChapter(name)
                            screen = when {
                                only != null -> Screen.StudentChapter(name, only)
                                hasChapters(name) -> Screen.StudentBook(name)
                                else -> Screen.StudentChapter(name, "")
                            }
                        },
                        onOpenExam = { bookName, exam ->
                            screen = if (exam.isFileExam) Screen.FileExam(bookName, exam)
                            else Screen.Setup(bookName, exam)
                        },
                        onGoImport = { screen = Screen.Import() },
                        onGoTeacher = { screen = Screen.Teacher },
                        onGoSettings = { screen = Screen.Settings }
                    )
                    is Screen.Settings -> SettingsScreen(
                        settings = settings,
                        onChange = onSettingsChange,
                        books = books,
                        onRestoreReady = { pendingRestore = it }
                    )
                    is Screen.StudentBook -> StudentBookScreen(
                        book = books.firstOrNull { it.name == s.bookName } ?: Book(s.bookName, emptyList()),
                        onOpenChapter = { screen = Screen.StudentChapter(s.bookName, it) },
                        onBack = { screen = Screen.Home }
                    )
                    is Screen.StudentChapter -> StudentChapterScreen(
                        book = books.firstOrNull { it.name == s.bookName } ?: Book(s.bookName, emptyList()),
                        chapter = s.chapter,
                        onSelect = { exam ->
                            screen = if (exam.isFileExam) Screen.FileExam(s.bookName, exam)
                            else Screen.Setup(s.bookName, exam)
                        },
                        onBack = { screen = parentOf(s) }
                    )
                    is Screen.Setup -> {
                        // وضعیت ذخیره‌شدهٔ واقعیِ همین آزمون (اگر هست) برای دکمهٔ «ادامه»
                        val saved = remember(s, sessionVersion) {
                            SessionStore.loadAll(context).firstOrNull {
                                it.key == SessionLogic.keyOf(s.bookName, s.exam.chapter, s.exam.title) &&
                                    SessionLogic.resolve(it, books) != null
                            }
                        }
                        SetupScreen(
                            bookName = s.bookName,
                            exam = s.exam,
                            saved = saved,
                            initialName = remember {
                                context.getSharedPreferences("exam_student", Context.MODE_PRIVATE)
                                    .getString("name", "").orEmpty()
                            },
                            onResume = { if (saved != null) screen = resumeScreenFor(saved, s.exam) },
                            onStart = { count, mode, name ->
                                if (name.isNotBlank()) {
                                    context.getSharedPreferences("exam_student", Context.MODE_PRIVATE)
                                        .edit().putString("name", name).apply()
                                }
                                screen = if (mode == SessionLogic.MODE_EXAM) Screen.ExamMode(s.bookName, s.exam, count, null, name)
                                else Screen.Quiz(s.bookName, s.exam, count)
                            },
                            onBack = { screen = Screen.StudentChapter(s.bookName, s.exam.chapter) }
                        )
                    }
                    is Screen.TeacherHub -> com.example.quizapp.screens.TeacherHubScreen(
                        books = books,
                        onOpenGradebook = { screen = Screen.Gradebook },
                        onOpenResults = { screen = Screen.ResultsList },
                        onOpenSent = { screen = Screen.SentList }
                    )
                    is Screen.SentList -> com.example.quizapp.screens.SentListScreen(
                        onBack = { screen = Screen.TeacherHub },
                        onOpen = { screen = Screen.SentResults(it) }
                    )
                    is Screen.SentResults -> com.example.quizapp.screens.SentResultsScreen(
                        sentId = s.sentId,
                        onBack = { screen = Screen.SentList },
                        onDeleted = { screen = Screen.SentList }
                    )
                    is Screen.InService -> com.example.quizapp.screens.InServiceScreen(
                        books = books,
                        mode = s.mode,
                        onEnsureBook = { n -> if (books.none { it.name == n }) updateBooks(ExamStore.addBook(books, n)) },
                        onBack = { screen = Screen.Import() }
                    )
                    is Screen.ResultsList -> com.example.quizapp.screens.ResultsListScreen(
                        books = books,
                        onBack = { screen = Screen.TeacherHub },
                        onOpen = { b, c, k -> screen = Screen.TeacherResults(b, c, k) }
                    )
                    is Screen.Gradebook -> com.example.quizapp.screens.GradebookScreen(
                        onBack = { screen = Screen.TeacherHub },
                        onOpenSubject = { screen = Screen.Grades(it) }
                    )
                    is Screen.Grades -> com.example.quizapp.screens.SubjectGradesScreen(
                        subjectId = s.subjectId,
                        onBack = { screen = Screen.Gradebook }
                    )
                    is Screen.Sealed -> com.example.quizapp.screens.SealedExamScreen(
                        shared = s.shared,
                        onExit = { screen = Screen.Home }
                    )
                    is Screen.Quiz -> QuizScreen(
                        exam = s.exam,
                        count = s.count,
                        bookName = s.bookName,
                        resume = s.resume,
                        onSave = { saveSession(s.bookName, s.exam, it) },
                        onClear = { clearSession(s.bookName, s.exam) },
                        onFinish = { screen = Screen.StudentChapter(s.bookName, s.exam.chapter) }
                    )
                    is Screen.ExamMode -> ExamModeScreen(
                        bookName = s.bookName,
                        exam = s.exam,
                        count = s.count,
                        resume = s.resume,
                        onSave = { saveSession(s.bookName, s.exam, it) },
                        onClear = { clearSession(s.bookName, s.exam) },
                        onFinish = { screen = Screen.StudentChapter(s.bookName, s.exam.chapter) },
                        studentName = s.studentName
                    )
                    is Screen.FileExam -> FileExamScreen(
                        exam = s.exam,
                        onFinish = { screen = Screen.StudentChapter(s.bookName, s.exam.chapter) }
                    )
                    is Screen.Import -> ImportScreen(
                        initialText = s.prefill,
                        books = books,
                        onBooksChange = { updateBooks(it) },
                        presetBook = s.book,
                        presetChapter = s.chapter,
                        onCreate = { kind, book, chapter ->
                            screen = when (kind) {
                                1 -> Screen.TestEditor(book, chapter, null)
                                2 -> Screen.FileExamEditor(book, chapter, null)
                                else -> Screen.ExamEditor(book, chapter, null)
                            }
                        },
                        onImported = { shared -> requestImport(shared) },
                        onOpenSearch = { screen = Screen.Search },
                        onOpenLibrary = { screen = Screen.Library },
                        onOpenPdfMaker = { screen = Screen.InService(it) },
                        onResumeAi = { b, c ->
                            if (books.any { it.name == b }) {
                                PendingAi.autoPaste = true
                                screen = Screen.ExamEditor(b, c, null)
                            } else Toast.makeText(context, "کتابِ مقصد پیدا نشد؛ از «ساخت آزمون» استفاده کنید", Toast.LENGTH_LONG).show()
                        }
                    )
                    is Screen.Search -> PdfSearchScreen(
                        state = searchState,
                        onPdfReady = {
                            onlineParent = Screen.Search
                            screen = Screen.Online
                        },
                        onBack = { screen = Screen.Import() }
                    )
                    is Screen.Library -> Column(modifier = Modifier.fillMaxSize()) {
                        ManageTabs(selected = 0, onSelect = { if (it == 1) screen = Screen.Teacher })
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            LibraryScreen(
                                year = libraryYear,
                                onYearChange = { libraryYear = it },
                                onOpen = { id, title -> screen = Screen.LibraryBook(id, title) },
                                search = librarySearch
                            )
                        }
                    }
                    is Screen.LibraryBook -> LibraryBookScreen(
                        id = s.id,
                        title = s.title,
                        onBack = { screen = Screen.Library },
                        onGoExam = { b, c ->
                            if (books.any { it.name == b }) {
                                PendingAi.autoPaste = true
                                screen = Screen.ExamEditor(b, c, null)
                            } else {
                                screen = Screen.Import()
                            }
                        }
                    )
                    is Screen.Online -> OnlineExamScreen(
                        books = books,
                        onBooksChange = { updateBooks(it) },
                        onSaved = { screen = Screen.Home },
                        onBack = { screen = onlineParent }
                    )
                    is Screen.Teacher -> Column(modifier = Modifier.fillMaxSize()) {
                        ManageTabs(selected = 1, onSelect = {
                            if (it == 0) {
                                libraryYear = null
                                screen = Screen.Library
                            }
                        })
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            TeacherScreen(
                                books = books,
                                onBooksChange = { updateBooks(it) },
                                onOpenBook = { screen = Screen.TeacherBook(it) }
                            )
                        }
                    }
                    is Screen.TeacherBook -> TeacherBookScreen(
                        books = books,
                        bookName = s.bookName,
                        onBooksChange = { updateBooks(it) },
                        onOpenChapter = { screen = Screen.TeacherChapter(s.bookName, it) },
                        onBookRenamed = { screen = Screen.TeacherBook(it) },
                        onBack = { screen = Screen.Teacher }
                    )
                    is Screen.TeacherChapter -> TeacherChapterScreen(
                        books = books,
                        bookName = s.bookName,
                        chapter = s.chapter,
                        onBooksChange = { updateBooks(it) },
                        onEdit = { key -> screen = Screen.ExamEditor(s.bookName, s.chapter, key) },
                        onEditFile = { key -> screen = Screen.FileExamEditor(s.bookName, s.chapter, key) },
                        onEditTest = { key -> screen = Screen.TestEditor(s.bookName, s.chapter, key) },
                        onResults = { key -> screen = Screen.TeacherResults(s.bookName, s.chapter, key) },
                        onCreateHere = { screen = Screen.Import("", s.bookName, s.chapter) },
                        onBookRenamed = { screen = Screen.TeacherChapter(it, s.chapter) },
                        onChapterRenamed = { screen = Screen.TeacherChapter(s.bookName, it) },
                        onBack = { screen = Screen.TeacherBook(s.bookName) }
                    )
                    is Screen.ExamEditor -> ExamEditorScreen(
                        books = books,
                        bookName = s.bookName,
                        chapter = s.chapter,
                        originalKey = s.examKey,
                        onBooksChange = { updateBooks(it) },
                        onDone = { screen = Screen.TeacherChapter(s.bookName, s.chapter) },
                        onBack = { screen = Screen.TeacherChapter(s.bookName, s.chapter) }
                    )
                    is Screen.TestEditor -> ExamTestEditorScreen(
                        books = books,
                        bookName = s.bookName,
                        chapter = s.chapter,
                        originalKey = s.examKey,
                        onBooksChange = { updateBooks(it) },
                        onDone = { screen = Screen.TeacherChapter(s.bookName, s.chapter) },
                        onBack = { screen = Screen.TeacherChapter(s.bookName, s.chapter) }
                    )
                    is Screen.TeacherResults -> TeacherResultsScreen(
                        books = books,
                        bookName = s.bookName,
                        examKey = s.examKey,
                        onBack = { screen = Screen.ResultsList }
                    )
                    is Screen.FileExamEditor -> FileExamEditorScreen(
                        books = books,
                        bookName = s.bookName,
                        chapter = s.chapter,
                        originalKey = s.examKey,
                        onBooksChange = { updateBooks(it) },
                        onDone = { screen = Screen.TeacherChapter(s.bookName, s.chapter) },
                        onBack = { screen = Screen.TeacherChapter(s.bookName, s.chapter) }
                    )
                }
                }
            }
            if (showChrome && !keyboardOpen) {
                BottomTabs(screen = screen, onGo = {
                    // با هر بار رفتن به کتابخانه، سال تحصیلی دوباره پرسیده می‌شود
                    if (it is Screen.Library) libraryYear = null
                    screen = it
                })
            }
        }
        }
    }

    val restoring = pendingRestore
    if (restoring != null) {
        RestoreBackupDialog(
            restoring = restoring,
            books = books,
            onBooksChange = { updateBooks(it) },
            onDismiss = { pendingRestore = null }
        )
    }

    // آزمونِ دریافتیِ هم‌نام: جایگزینی فقط با تأیید روشن؛ «نگه داشتن هر دو» پیش‌فرض و بی‌خطر است
    val importing = pendingImport
    if (importing != null) {
        fun cancelImport() {
            // فایل‌های PDF/عکسِ همین آزمون که هنوز در هیچ آزمونی نیستند پاک می‌شوند
            ExamFiles.discard(
                context,
                importing.exam.questionFiles + importing.exam.answerFiles,
                ExamFiles.referenced(books)
            )
            pendingImport = null
        }
        AlertDialog(
            onDismissRequest = { cancelImport() },
            title = { Text("آزمونی با این نام هست") },
            text = {
                Column {
                    Text("در کتاب «${importing.book}» قبلاً آزمونی به نام «${importing.exam.title}» ذخیره شده است. چه کنیم؟")
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = {
                            pendingImport = null
                            finishImport(ExamStore.withUniqueTitle(books, importing.book, importing.exam).let {
                                SharedExam(importing.book, it)
                            })
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("نگه داشتن هر دو") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            pendingImport = null
                            finishImport(importing)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("جایگزین کردن") }
                    TextButton(
                        onClick = { cancelImport() },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("انصراف") }
                }
            },
            confirmButton = {}
        )
    }
}
