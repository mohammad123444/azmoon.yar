# v112 کوچک‌تر کردن فایل‌های بزرگ (بدون تغییر رفتار)

- LibraryScreen.kt (۹۴۱ خط) ← ۵۹۱ خط؛ کارت‌ها، دیالوگ‌ها و کمک‌تابع‌ها به LibraryParts.kt رفت (BookCard، YearCard، AddOwnBookDialog، BookNameYearDialog، اشتراک‌گذاری کتاب و …)
- ShareDialog.kt (۸۶۱ خط) ← ۷۱۸ خط؛ تابع‌های اشتراک‌گذاری فایل (shareFile، shareFiles، shareExamFiles، copyToClipboard و …) به ShareFiles.kt و ردیف‌های انتخاب (ChoiceRow، CheckRow، ModeCard) به ShareRows.kt رفت
- فقط جابه‌جایی است: کد تغییر نکرده و تنها private به internal شده تا بین فایل‌های همین بسته دیده شود
- هنوز بزرگ: ShareExamDialog (یک تابع ~۶۳۰ خطی) و MainActivity؛ بدون اجرای برنامه تقسیمشان ریسک دارد
