# v157 — کامپایل و تست خودکار روی هر push (CI)

## مشکل
چند بار بیلد روی GitHub Actions شکست (v90، v120، v142) و تست‌های JVM جزو بیلد نبودند؛ خطا فقط بعد از ارسال دیده می‌شد.

## تغییر
- **`.github/workflows/ci.yml`** (تازه): روی هر push و pull request
  1. `quick-checks`: `tools/check-version.sh` و `tools/check-structure.py` (چند ثانیه)
  2. `build-and-test`: کامپایل برنامه و تست‌ها ← `testDebugUnitTest` ← `assembleDebug`؛ گزارش تست و APK به‌عنوان artifact بالا می‌آید.
  - اگر از قبل workflow «Build APK» دارید، یا این را کنارش بگذارید یا مرحلهٔ APK را از آن حذف کنید تا دوبار ساخته نشود.
- **تست‌های JUnit داخل Gradle** (`app/src/test`): `OptionParserTest` (از T24) و `SpecCompareTest` (از T29: مقایسه با نمونهٔ معلم، `AiReply.splitTags`، `SpecExpect`، `ExamPrompts.tagRule`). وابستگی‌ها: `junit`، `org.json` واقعی، `isReturnDefaultValues`.
- `.gitignore` تازه.

## باگی که تست پیدا کرد و درست شد
`AiReply.splitTags`: وقتی برچسب‌های «| بخش: … | نسبت: …» وسط خط بودند و بعدشان «| منبع: …» می‌آمد، فاصلهٔ قبل از `|` خورده می‌شد (`2. الف| منبع: …`). تستِ «clean keeps answers» از نسخه‌ها پیش همین را قرمز نشان می‌داد. ریشه: گروه مقدار در `tagSeg` فاصلهٔ انتهایی را هم می‌خورد؛ حالا فاصله بیرون از مقدار می‌ماند. (منطق عیناً در پایتون با ورودی تست وارسی شد.)

## توجه
- **کامپایلر Kotlin/Gradle در این محیط نیست؛ هیچ‌کدام از این‌ها اجرا نشده.** نوشتن workflow و تست‌ها و اصلاح regex بدون کامپایل انجام شد. اولین اجرای CI تعیین می‌کند؛ اگر قرمز شد متن خطا را بفرستید.
- فقط دو مجموعه تست به Gradle رفت. T22، T25–T28، T30 و insights هنوز دستی‌اند (به `TestCtx`/`DocDb` نیاز دارند). قدم بعدی: Robolectric تا `DocDb` واقعی (SQLite و مهاجرت‌ها) هم تست شود.
- در GitHub: Settings ← Branches ← قاعدهٔ حفاظتی با «Require status checks» روی `کامپایل و تست`، وگرنه CI قرمز جلوی ادغام را نمی‌گیرد.
- فایل‌ها: `.github/workflows/ci.yml`، `.gitignore`، `app/build.gradle.kts`، `AiReply.kt`، `app/src/test/…`، `tools/jvm-tests/README.md`.
