package com.example.quizapp

import android.content.Context
import org.json.JSONObject

/**
 * فهرست یکپارچهٔ بخش‌هایی که در فایل پشتیبان می‌روند (extras.json).
 *
 * قبلاً هر بخش جدا داخل ExamPackage صدا زده می‌شد و بخشِ تازه‌ای که اضافه می‌شد ممکن بود فراموش شود
 * (نتیجه‌های دریافت‌شده از دانش‌آموزان همین‌طور از پشتیبان جا مانده بود). حالا:
 *  - بخش تازه فقط باید یک‌بار اینجا ثبت شود؛ نوشتن و بازیابی خودکار پوشش داده می‌شود.
 *  - هر مجموعهٔ DocDb یا در [sections] هست یا با دلیل در [excluded]؛ تست tools/jvm-tests/T26.kt این را وارسی می‌کند.
 * کلیدها همان نام‌های قدیمیِ extras.json هستند، پس پشتیبان‌های قبلی همچنان خوانده می‌شوند.
 */
object BackupSections {
    class Section(
        /** کلید داخل extras.json؛ بعد از انتشار نباید عوض شود */
        val key: String,
        /** نام مجموعهٔ DocDb که این بخش پوشش می‌دهد (اگر داشته باشد) */
        val docColl: String?,
        val export: (Context) -> String,
        /** ادغام: چیزی از داده‌های فعلی پاک نمی‌شود */
        val import: (Context, String) -> Unit
    )

    val sections: List<Section> = listOf(
        Section("notes", null, { NotesStore.exportAll(it) }, { c, r -> NotesStore.importAll(c, r) }),
        Section("wrong", "wrong", { WrongStore.exportRaw(it) }, { c, r -> WrongStore.importRaw(c, r) }),
        Section("grades", "classes", { GradeStore.exportRaw(it) }, { c, r -> GradeStore.importRaw(c, r) }),
        Section("sent", "sent", { SentStore.exportRaw(it) }, { c, r -> SentStore.importRaw(c, r) }),
        Section("results", "results", { ResultStore.exportRaw(it) }, { c, r -> ResultStore.importRaw(c, r) }),
        Section("streak", null, { com.example.quizapp.screens.StudyStats.exportRaw(it) }, { c, r -> com.example.quizapp.screens.StudyStats.importRaw(c, r) }),
        Section("teacher_analysis", null, { TeacherAnalysisStore.exportRaw(it) }, { c, r -> TeacherAnalysisStore.importRaw(c, r) }),
        Section("settings", null, { AppSettings.exportRaw(it) }, { c, r -> AppSettings.importRaw(c, r) })
    )

    /** مجموعه‌هایی که جای دیگری ذخیره می‌شوند (کتاب‌ها داخل backup.json هستند) */
    const val BOOKS_COLL = "books"

    /** مجموعه‌هایی که عمداً در پشتیبان نیستند، با دلیل */
    val excluded: Map<String, String> = mapOf(
        "sessions" to "آزمون‌های نیمه‌تمامِ همین گوشی؛ موقتی‌اند، حداکثر ۱۰ تا، و با تغییر آزمون‌ها پاک می‌شوند"
    )

    /** SharedPreferencesهایی که عمداً در پشتیبان نیستند (جدا از [excluded] چون مجموعهٔ DocDb نیستند)، با دلیل */
    val excludedPrefs: Map<String, String> = mapOf(
        "pending_ai" to "درخواست‌های نیمه‌کارهٔ هوش مصنوعی؛ موقتی‌اند",
        "online_account" to "حساب و کدهای آنلاین معلم؛ محرمانه‌اند و روی گوشی تازه باید دوباره وارد شوند",
        "search_history" to "تاریخچهٔ جست‌وجو؛ ارزش پشتیبان‌گیری ندارد",
        "book_ids" to "دفتر نام ← شناسهٔ کتاب؛ با هر ذخیرهٔ کتاب‌ها از روی خودِ کتاب‌ها (که شناسه‌شان در پشتیبان است) دوباره ساخته می‌شود"
    )

    /** همهٔ بخش‌ها را در یک شیء JSON می‌نویسد */
    fun exportAll(context: Context): JSONObject {
        val o = JSONObject()
        sections.forEach { o.put(it.key, it.export(context)) }
        return o
    }

    /** هر بخش جدا اعمال می‌شود تا خرابیِ یکی مانع بازیابی بقیه نشود. تعداد بخش‌های ناموفق را برمی‌گرداند. */
    fun importAll(context: Context, raw: String): Int {
        val o = try { JSONObject(raw) } catch (e: Exception) { return sections.size }
        var failed = 0
        for (s in sections) {
            val part = o.optString(s.key)
            if (part.isBlank()) continue
            try { s.import(context, part) } catch (e: Exception) { failed++ }
        }
        return failed
    }
}
