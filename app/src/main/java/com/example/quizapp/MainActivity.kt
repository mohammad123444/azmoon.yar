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
import com.example.quizapp.screens.Ds
import com.example.quizapp.screens.EmphasizedEasing
import com.example.quizapp.screens.BounceIcon
import com.example.quizapp.screens.AliveIcon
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
import androidx.compose.animation.togetherWith
import androidx.core.view.WindowCompat
import com.example.quizapp.screens.ExamEditorScreen
import com.example.quizapp.screens.ExamModeScreen
import com.example.quizapp.screens.ExamTestEditorScreen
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
import com.example.quizapp.screens.LocalUndo
import com.example.quizapp.screens.UndoHost
import com.example.quizapp.screens.UndoState
import com.example.quizapp.screens.ManageTabs
import com.example.quizapp.screens.Onboarding
import com.example.quizapp.screens.OnboardingDialog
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
        return if (uri.scheme == "content" || uri.scheme == "file") IncomingLink.FILE_PREFIX + uri.toString() else uri.toString()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingLink.value = linkFrom(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // نسخهٔ دیباگ: هر خواندن یا نوشتن دیسک روی نخ اصلی در Logcat (برچسب StrictMode) ثبت می‌شود
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            android.os.StrictMode.setThreadPolicy(
                android.os.StrictMode.ThreadPolicy.Builder().detectDiskReads().detectDiskWrites().penaltyLog().build()
            )
        }
        CrashReport.install(this)
        val lastCrash = CrashReport.pending(this)
        if (lastCrash != null) {
            // دفعهٔ قبل خطایی رخ داده؛ ابتدا متن آن نشان داده می‌شود تا قابل ارسال باشد
            CrashReport.show(this, lastCrash) { recreate() }
            return
        }
        incomingLink.value = linkFrom(intent)
        // دیتابیس را همین حالا در پس‌زمینه می‌خوانیم تا اولین صفحه‌ها روی نخ اصلی منتظر دیسک و پارس نمانند
        val warmCtx = applicationContext
        Thread {
            try {
                ExamStore.warmUp(warmCtx)
                GradeStore.classes(warmCtx)
                ResultStore.loadAll(warmCtx)
                SentStore.loadAll(warmCtx)
            } catch (e: Exception) { /* بی‌اثر؛ هنگام نیاز خوانده می‌شود */ }
        }.start()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            var settings by remember {
                mutableStateOf(AppSettings.load(this@MainActivity).also { com.example.quizapp.ui.theme.Brand.palette = com.example.quizapp.ui.theme.Palette.of(it.palette) })
            }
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
                    com.example.quizapp.screens.ProvideAliveClock {
                        AppRoot(
                            incomingLink = incomingLink.value,
                            onLinkHandled = { incomingLink.value = null },
                            settings = settings,
                            onSettingsChange = {
                                com.example.quizapp.ui.theme.Brand.palette = com.example.quizapp.ui.theme.Palette.of(it.palette)
                                settings = it
                                AppSettings.save(this@MainActivity, it)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppHeader(title: String, showBack: Boolean, onBack: () -> Unit, onHome: () -> Unit, onSettings: () -> Unit) {
    // نام برنامه در یک گوشه؛ دکمهٔ «خانه» و «تنظیمات» کنار هم در گوشهٔ مقابل (در همهٔ صفحه‌ها)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = Ds.spaceLg, vertical = Ds.spaceSm),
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
            ) { Text("→", fontSize = Ds.fsLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
            Spacer(Modifier.width(8.dp))
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { onHome() },
            contentAlignment = Alignment.Center
        ) { AliveIcon("🏠", size = 18, color = MaterialTheme.colorScheme.onSurfaceVariant, animated = false) }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { onSettings() },
            contentAlignment = Alignment.Center
        ) { AliveIcon("⚙️", size = 18, color = MaterialTheme.colorScheme.onSurfaceVariant, animated = false) }
    }
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

/** چهار تب پایین صفحه (از راست): معلم، آزمون‌ها، آزمون‌ساز، مدیریت (کتابخانه و کتاب‌ها داخل مدیریت‌اند). تنظیمات با ⚙️ بالای صفحه است. */
@Composable
private fun BottomTabs(screen: Screen, onGo: (Screen) -> Unit) {
    // نوار شناور: کارت گرد با فاصله از لبه‌ها و سایهٔ نرم
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 10.dp
    ) {
    NavigationBar(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        tonalElevation = 0.dp,
        windowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp)
    ) {
        val tabs = listOf(
            Triple("👩‍🏫", "معلم", Screen.TeacherHub as Screen),
            Triple("🎓", "آزمون‌ها", Screen.Home as Screen),
            Triple("✨", "آزمون‌ساز", Screen.Import() as Screen),
            Triple("🗂️", "مدیریت", Screen.Teacher as Screen)
        )
        tabs.forEach { (icon, label, target) ->
            val selected = when (target) {
                is Screen.Home -> screen is Screen.Home
                is Screen.TeacherHub -> screen is Screen.TeacherHub
                is Screen.Teacher -> screen is Screen.Teacher || screen is Screen.Library
                else -> screen is Screen.Import
            }
            NavigationBarItem(
                selected = selected,
                onClick = { if (!selected) onGo(target) },
                icon = { BounceIcon(selected) { AliveIcon(icon, size = 22, animated = false) } },
                label = { Text(label, maxLines = 1, fontSize = Ds.fsCaption, overflow = TextOverflow.Ellipsis) },
                alwaysShowLabel = true
            )
        }
    }
    }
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
    // صفحه‌ای که عنوان را گذاشته؛ عنوانِ صفحهٔ در حال خروج (هنگام انیمیشن) عنوان صفحهٔ تازه را پاک نمی‌کند
    var headerOwner by remember { mutableStateOf<Any?>(null) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val undo = remember { UndoState(onExpire = { ExamFiles.cleanup(context, books) }) }

    fun updateBooks(unsortedBooks: List<Book>) {
        val newBooks = ExamStore.ordered(unsortedBooks) // کتاب‌ها همیشه به ترتیب الفبای فارسی
        ExamStore.save(context, newBooks)
        books = newBooks
        // فایل‌های PDF/عکسی که دیگر هیچ آزمونی از آن‌ها استفاده نمی‌کند پاک می‌شوند (فایل‌های تازه نگه داشته می‌شوند)
        // کتاب‌های در انتظارِ «برگردان» فایل‌هایشان تا پایان مهلت می‌ماند
        ExamFiles.cleanup(context, newBooks + undo.heldBooks)
        // وضعیت آزمون‌هایی که حذف یا ویرایش شده‌اند دیگر قابل ادامه نیست
        SessionStore.prune(context, newBooks)
        sessionVersion++
    }

    // پوشهٔ آزمون‌هایی که نامشان دقیقاً با عنوان یک کتابِ کتابخانه یکی است خودکار به آن کتاب وصل می‌شوند (فقط اتصال؛ آزمون‌ها دست نمی‌خورند)
    androidx.compose.runtime.LaunchedEffect(resumeTick) {
        val linked = ExamStore.autoLink(books, LibraryStore.saved(context))
        if (linked !== books) {
            ExamStore.save(context, linked)
            books = linked
        }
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
            when (val action = IncomingLink.classify(context, link)) {
                is LinkAction.PdfToOnline -> {
                    onlineParent = Screen.Import()
                    screen = Screen.Online
                }
                is LinkAction.Restore -> {
                    pendingRestore = action.books
                    screen = Screen.Settings
                }
                is LinkAction.ImportExam -> requestImport(action.shared)
                is LinkAction.BadFile -> {
                    Toast.makeText(
                        context,
                        "این فایل، فایل آزمون‌یار نیست یا خراب است. آزمون‌های شما بدون تغییر ماندند.",
                        Toast.LENGTH_LONG
                    ).show()
                    screen = Screen.Import()
                }
                is LinkAction.ResultReceived -> {
                    // نتیجهٔ دانش‌آموز (فقط در دستگاه معلم کاربرد دارد): ذخیره و مستقیم برای بررسی و تأیید باز می‌شود
                    ResultStore.add(context, action.result)
                    Toast.makeText(context, "نتیجهٔ ${action.result.studentName} دریافت شد", Toast.LENGTH_LONG).show()
                    screen = Screen.ResultReview(action.result.id)
                }
                is LinkAction.PrefillImport -> screen = Screen.Import(action.text)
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
        return if (chapters.size == 1 && book.unsortedExams.isEmpty() && !NotesStore.hasReviews(context, book.name, "")) chapters[0] else null
    }

    val navEnv = NavEnv(
        hasChapters = { hasChapters(it) },
        onlyChapter = { onlyChapter(it) },
        onlineParent = { onlineParent }
    )
    fun parentOf(s: Screen): Screen = NavRules.parentOf(s, navEnv)
    fun tabRootOf(s: Screen): Screen = NavRules.tabRootOf(s)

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

    // کارت‌های معرفی: بار اول (و تا وقتی «دیگر نمایش داده نشود» تیک نخورده) هنگام باز کردن برنامه؛
    // اگر برنامه با لینک یا فایل آزمون باز شده باشد مزاحم نمی‌شود. از تنظیمات هم دوباره باز می‌شود.
    var showTour by rememberSaveable { mutableStateOf(incomingLink == null && !Onboarding.isHidden(context)) }
    if (showTour) {
        OnboardingDialog(
            initialDontShow = Onboarding.isHidden(context),
            onFinish = { dontShowAgain ->
                Onboarding.setHidden(context, dontShowAgain)
                showTour = false
            }
        )
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        CompositionLocalProvider(LocalSetHeaderTitle provides { t: String? -> headerTitle = t }, LocalUndo provides undo) {
        Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
            // دکمهٔ «خانه» کنار «تنظیمات» در همهٔ صفحه‌هاست تا بدون چند بار «برگشت» به صفحهٔ اول برگردیم
            if (screen !is Screen.Sealed) AppHeader(
                title = (if (headerOwner == screen::class) headerTitle else null) ?: NavRules.defaultHeaderTitle(screen),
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
                // گذر بین صفحه‌ها: محو و لغزش کوتاه (به جلو یا عقب)؛ تغییر در همان نوع صفحه بدون انیمیشن است
                androidx.compose.animation.AnimatedContent(
                    targetState = screen,
                    contentKey = { it::class },
                    transitionSpec = {
                        // جابه‌جایی بین تب‌های اصلی: فقط محو شدنِ کوتاه (سریع و سبک)؛ لغزش و بزرگ‌نمایی فقط برای رفتن به صفحه‌های داخلی
                        fun isTab(x: Screen) = x is Screen.Home || x is Screen.Teacher || x is Screen.TeacherHub ||
                            x is Screen.Import || x is Screen.Library
                        if (isTab(initialState) && isTab(targetState)) {
                            androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(130)) togetherWith
                                androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(90))
                        } else {
                            val back = parentOf(initialState) == targetState
                            val dir = (if (back) -1 else 1) * (if (rtl) -1 else 1)
                            (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200, delayMillis = 40, easing = EmphasizedEasing)) +
                                androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(280, easing = EmphasizedEasing)) { dir * it / 5 } +
                                androidx.compose.animation.scaleIn(androidx.compose.animation.core.tween(280, easing = EmphasizedEasing), initialScale = 0.94f)) togetherWith
                                (androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140)) +
                                    androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(240, easing = EmphasizedEasing)) { -dir * it / 8 } +
                                    androidx.compose.animation.scaleOut(androidx.compose.animation.core.tween(200, easing = EmphasizedEasing), targetScale = 0.96f))
                        }
                    },
                    label = "screen"
                ) { s ->
                CompositionLocalProvider(
                    LocalSetHeaderTitle provides { t: String? ->
                        if (t != null) {
                            headerTitle = t
                            headerOwner = s::class
                        } else if (headerOwner == s::class) {
                            headerTitle = null
                            headerOwner = null
                        }
                    }
                ) {
                when (s) {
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
                        onOpenChapter = { book, chapter -> screen = Screen.StudentChapter(book, chapter) },
                        onGoImport = { screen = Screen.Import() },
                        onGoTeacher = { screen = Screen.Teacher },
                        onGoSettings = { screen = Screen.Settings }
                    )
                    is Screen.Settings -> SettingsScreen(
                        settings = settings,
                        onChange = onSettingsChange,
                        books = books,
                        onRestoreReady = { pendingRestore = it },
                        onShowTour = { showTour = true }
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
                        onOpenGradebook = { screen = Screen.Gradebook },
                        onOpenStudents = { screen = Screen.Students },
                        onOpenMarks = { screen = Screen.Marks },
                        onOpenResults = { screen = Screen.ResultsList },
                        onOpenAnalysis = { screen = Screen.AnalysisList },
                        onOpenReport = { screen = Screen.ClassReport(it) },
                        onOpenReportCards = { screen = Screen.ReportCards("") }
                    )
                    is Screen.ReportCards -> com.example.quizapp.screens.ReportCardsScreen(
                        presetClassId = s.classId,
                        onBack = { screen = if (s.fromReport) Screen.ClassReport(s.classId) else Screen.TeacherHub }
                    )
                    is Screen.ClassReport -> com.example.quizapp.screens.ClassReportScreen(
                        books = books,
                        presetClassId = s.classId,
                        onBooksChange = { updateBooks(it) },
                        onOpenReportCards = { id -> screen = Screen.ReportCards(id, fromReport = true) },
                        onOpenGrades = { classId, subjectId ->
                            GradeStore.setActive(context, classId) // صفحهٔ درس روی «کلاس فعال» باز می‌شود
                            screen = Screen.Grades(subjectId, fromReport = classId)
                        },
                        onOpenResult = { resultId, classId -> screen = Screen.ResultReview(resultId, fromClassReport = classId) },
                        onBack = { screen = Screen.TeacherHub }
                    )
                    is Screen.ResultReview -> com.example.quizapp.screens.ResultReviewScreen(
                        books = books,
                        resultId = s.resultId,
                        onBack = { screen = NavRules.parentOf(s, navEnv) },
                        onNext = { next ->
                            // از گزارش کلاس آمده‌ایم: بعد از تأیید یا حذف به همان گزارش برگرد (نتیجهٔ «بعدی» ربطی به گزارش ندارد)
                            screen = if (next != null && s.fromClassReport.isBlank()) Screen.ResultReview(next, s.fromAnalysis)
                            else NavRules.parentOf(s, navEnv)
                        },
                        onOpenAnalysis = { key -> screen = Screen.ItemAnalysis(key, fromResult = s.resultId) }
                    )
                    is Screen.TeacherAnalysis -> com.example.quizapp.screens.TeacherAnalysisScreen(
                        onBack = { screen = Screen.Import() },
                        onOpen = { screen = Screen.TeacherAnalysisEdit(it) }
                    )
                    is Screen.TeacherAnalysisEdit -> com.example.quizapp.screens.TeacherAnalysisEditScreen(
                        analysisId = s.id,
                        onBack = { screen = Screen.TeacherAnalysis }
                    )
                    is Screen.InService -> com.example.quizapp.screens.InServiceScreen(
                        books = books,
                        mode = s.mode,
                        onEnsureBook = { n -> if (books.none { it.name == n }) updateBooks(ExamStore.addBook(books, n)) },
                        onBack = { screen = Screen.Import() }
                    )
                    is Screen.AnalysisList -> com.example.quizapp.screens.AnalysisListScreen(
                        books = books,
                        onBack = { screen = Screen.TeacherHub },
                        onOpen = { screen = Screen.ItemAnalysis(it) }
                    )
                    is Screen.ItemAnalysis -> com.example.quizapp.screens.ItemAnalysisScreen(
                        books = books,
                        groupKey = s.groupKey,
                        onBooksChange = { updateBooks(it) },
                        onOpenResult = { id -> screen = Screen.ResultReview(id, fromAnalysis = s.groupKey) },
                        onEditExam = { book, e ->
                            screen = when {
                                e.isFileExam -> Screen.FileExamEditor(book, e.chapter, e.key)
                                e.isTest -> Screen.TestEditor(book, e.chapter, e.key)
                                else -> Screen.ExamEditor(book, e.chapter, e.key)
                            }
                        },
                        onBack = { screen = if (s.fromResult.isNotBlank()) Screen.ResultReview(s.fromResult) else Screen.AnalysisList }
                    )
                    is Screen.ResultsList -> com.example.quizapp.screens.ResultsListScreen(
                        books = books,
                        onBack = { screen = Screen.TeacherHub },
                        onOpen = { screen = Screen.ResultReview(it) }
                    )
                    is Screen.Marks -> com.example.quizapp.screens.MarksScreen(
                        onBack = { screen = Screen.TeacherHub },
                        onOpenSubject = { screen = Screen.Grades(it) }
                    )
                    is Screen.Students -> com.example.quizapp.screens.StudentsScreen(
                        onBack = { screen = Screen.TeacherHub },
                        onOpenSubject = { screen = Screen.Grades(it) }
                    )
                    is Screen.Gradebook -> com.example.quizapp.screens.GradebookScreen(
                        onBack = { screen = Screen.TeacherHub },
                        onOpenSubject = { screen = Screen.Grades(it) }
                    )
                    is Screen.Grades -> com.example.quizapp.screens.SubjectGradesScreen(
                        subjectId = s.subjectId,
                        onBack = { screen = if (s.fromReport.isNotBlank()) Screen.ClassReport(s.fromReport) else Screen.Gradebook }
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
                        onOpenSimBook = { id, title -> screen = Screen.LibraryBook(id, title, true) },
                        onOpenTeacherAnalysis = { screen = Screen.TeacherAnalysis },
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
                        ManageTabs(selected = 1, onSelect = { if (it == 0) screen = Screen.Teacher })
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
                        teacherSim = s.sim,
                        onOpenAnalysis = { screen = Screen.TeacherAnalysis },
                        onBack = { screen = if (s.sim) Screen.Import() else Screen.Library },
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
                        ManageTabs(selected = 0, onSelect = {
                            if (it == 1) {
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
                }
                UndoHost(undo)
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
                    ) { AliveIcon("✕", size = 18) }
                }
            },
            confirmButton = {}
        )
    }
}
