# v158 — بقیهٔ تست‌های JVM هم با Robolectric وارد Gradle و CI شدند

## تغییر
- **۹ مجموعه تست جزو بیلد:** `OptionParserTest`، `SpecCompareTest` (از v157)، و تازه: `InsightsTest`، `OnlineApiTest` (T22)، `SentExamTest` (T25)، `BackupIntegrationTest` (T26)، `BackupFormatTest` (T27)، `GradebookTest` (T28)، `TeacherAnalysisTest` (T30). بررسی‌های هر تست همان قبلی است؛ فقط جای `main` و شبیه‌ساز دست‌ساز، JUnit و Robolectric آمده.
- **`DocDb` واقعی در تست:** تست‌ها به‌جای `DocDbMem` روی SQLite واقعی (Robolectric) اجرا می‌شوند. `TestEnv.kt`: هر `newCtx(...)` یک دستگاه جدا با پوشه، دیتابیس و SharedPreferences خودش است.
- **تغییر در کد برنامه (`DocDb.kt`):** دیتابیس و حافظهٔ میانیِ خواندن به‌جای یک شیء سراسری، به‌ازای مسیر فایل دیتابیس نگه داشته می‌شوند. در برنامه فقط یک مسیر هست، پس رفتار عوض نمی‌شود؛ برای تست دو «دستگاه» (مثل src/dst در T26) لازم بود.
- Gradle: `robolectric 4.12.2`، `androidx.test:core`، `isIncludeAndroidResources`، `robolectric.properties` (sdk=34). CI: کش `~/.m2` برای فایل‌های Robolectric.

## توجه
- **هیچ‌کدام اجرا نشده** (کامپایلر و Gradle در این محیط نیست). تبدیل فایل‌ها با اسکریپت انجام شد و فقط `check-structure` (۰ مشکل) روی آن‌ها اجرا شد.
- تست‌ها از چند نسخه پیش با کد اصلی اجرا نشده بودند؛ ممکن است بعضی بررسی‌ها قدیمی شده باشند. در این صورت پیام شکست نام همهٔ بررسی‌های ناموفق را یک‌جا می‌دهد.
- دو جای حدسی: (۱) در T26 فایل پشتیبان با `Uri.fromFile` خوانده می‌شود، نه ContentProvider؛ (۲) Robolectric باید در CI فایل android-all را دانلود کند (اینترنت لازم).
- تست مهاجرت‌های `DocDb.steps` هنوز نیست (الان `steps` خالی است).
- فایل‌ها: `DocDb.kt`، `app/build.gradle.kts`، `.github/workflows/ci.yml`، `app/src/test/…`، `app/src/test/resources/robolectric.properties`، `tools/jvm-tests/README.md`.
