# تست منطق روی JVM (اختیاری؛ جزو بیلد Gradle نیست)
منطق بدون رابط کاربری (جست‌وجو، وضعیت آزمون، ذخیره‌سازی، بررسی فایل، پشتیبان) با شبیه‌ساز سبک اندروید (stubs) اجرا می‌شود.
- Gen19.kt با کد نسخهٔ ۱۹ فایل نمونه می‌سازد و T20.kt آن‌ها را با کد نسخهٔ ۲۰ می‌خواند (آزمون سازگاری).
- build.sh به کامپایلر Kotlin (داخل Gradle) نیاز دارد؛ مسیر LIB را در آن تنظیم کنید.
- T26.kt: پشتیبان یکپارچه (BackupSections). با آرگومان مسیر سورس (`app/src/main/java/com/example/quizapp`) اجرا شود تا هر مجموعهٔ DocDb که در پشتیبان یا فهرست «کنارگذاشته‌ها» نباشد خطا بدهد.
- stubs/DocDbMem.kt: جایگزین حافظه‌ایِ DocDb (شبیه‌ساز SQLite ندارد). برای تست‌هایی که به ResultStore، SentStore، GradeStore و مانند آن نیاز دارند (T26، T27) این فایل را «به‌جای» app/.../DocDb.kt کامپایل کنید.
- T27.kt: برگهٔ مشخصات پشتیبان (نسخه، چک‌سام، تعداد فایل، سقف حجم، پشتیبان قدیمی بدون manifest).
- مهاجرت‌های DocDb (DocDb.steps) به SQLite واقعی نیاز دارند و در این شبیه‌ساز تست نمی‌شوند؛ با Robolectric یا روی دستگاه امتحان شوند.
- insights/: تست منطق صبح‌نامه، دانش‌آموز در خطر، رتبه‌بندی و آزمون تقویتی فردی (Insights.kt). مستقل از بقیه، با `bash tools/jvm-tests/insights/run.sh` از ریشهٔ پروژه اجرا می‌شود.
- T28.kt: داده‌های معلم (StudentNames، تبدیل نمرهٔ قدیمی، رفت‌وبرگشت و ادغام پشتیبان GradeStore). مثل T26 و T27 با stubs/DocDbMem.kt به‌جای DocDb.kt کامپایل شود.
- T29.kt: مقایسهٔ آزمونِ ساخته‌شده با تحلیل نمونهٔ معلم (SpecCompare: توزیع بخش‌های کتاب و نسبت «عین کتاب/موقعیت تازه»)، جداکردن برچسب «| بخش: ... | نسبت: ...» از پاسخ‌ها (AiReply.splitTags) و قانون ExamPrompts.tagRule. به‌جز DocDb به چیز دیگری نیاز ندارد؛ فایل‌های AiReply، QuestionParser، TeacherSpec، SpecCompare، ExamPrompts (و وابستگی‌هایشان) را با Harness.kt و stubs کامپایل کنید. همچنین محدودکردن نقشهٔ موضوع‌ها به بازهٔ صفحه (TeacherSpec.inPages، بخش ۱۶) و نمونه‌های سبک معلم (StyleSample، بخش ۱۷) و توصیف سبک هر نوع (styleNotes، بخش ۱۸) و سنجش سبک تستی‌ها (styleStats، بخش ۱۹).
- T30.kt: رد و بدل و پشتیبان تحلیل‌های معلم (TeacherAnalysisExchange، TeacherAnalysisStore: خروجی/ورودی متنی، ادغام بی‌خطر، پاک‌سازی ورودی، رفت‌وبرگشت پشتیبان). فقط TeacherAnalysisExchange، TeacherAnalysisStore، TeacherSpec و SpecCompare را با Harness.kt و stubs کامپایل کنید.

## تست‌های داخل بیلد (از v157/v158)
همهٔ تست‌های این پوشه به JUnit برگردانده شدند و در `app/src/test/java/com/example/quizapp/` جزو بیلد Gradle‌اند: `gradle :app:testDebugUnitTest`. CI (`.github/workflows/ci.yml`) آن‌ها را روی هر push اجرا می‌کند.

| قدیمی | JUnit | نوع |
|---|---|---|
| T24 | OptionParserTest | JVM ساده |
| T29 | SpecCompareTest | JVM ساده |
| insights/Test | InsightsTest | JVM ساده |
| T22 | OnlineApiTest | Robolectric |
| T25 | SentExamTest | Robolectric (DocDb واقعی) |
| T26 | BackupIntegrationTest | Robolectric |
| T27 | BackupFormatTest | Robolectric |
| T28 | GradebookTest | Robolectric |
| T30 | TeacherAnalysisTest | Robolectric |
| (تازه v159) | AiValidateTest | JVM ساده |
| (تازه v160) | BookIdsTest | Robolectric |
| (تازه v161) | PendingAiTest | Robolectric |

- زیرساخت: `TestEnv.kt` (`newCtx(tag)` = یک «دستگاه» جدا با پوشه، دیتابیس و SharedPreferences خودش) و `Checks.kt` (`check` + `Chk`). `DocDb` حالا دیتابیس را به‌ازای مسیر فایل نگه می‌دارد، پس stubs/DocDbMem.kt و `AndroidStubs*` دیگر لازم نیستند.
- مهاجرت‌های `DocDb.steps` حالا روی SQLite واقعی قابل تست‌اند (تستشان هنوز نوشته نشده).
- Gen19/T20 (سازگاری با فایل‌های نسخهٔ ۱۹) و `build.sh` هنوز دستی‌اند.
- بعد از اولین CI سبز، فایل‌های قدیمیِ T22، T24 تا T30، insights و stubs حذف شوند تا دو نسخه از هم جدا نشوند.
