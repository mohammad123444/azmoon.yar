package com.example.quizapp

import android.content.Context

/**
 * شناسهٔ ثابتِ کتاب‌ها برای داده‌هایی که پیش‌تر با «نام کتاب» وصل بودند (مرور درس‌ها، «اشتباهات من»).
 *
 * هر [Book] یک [Book.id] دارد که با تغییر نام عوض نمی‌شود. این‌جا فقط یک دفتر کوچک «نام ← شناسه» نگه داشته می‌شود
 * که ExamStore.save هر بار از روی فهرست کتاب‌ها دوباره می‌نویسد. NotesStore و WrongStore کتاب را همچنان با نام می‌گیرند
 * (امضای تابع‌ها عوض نشده)، ولی داخل خودشان با [scope] به شناسه تبدیلش می‌کنند:
 *  - تغییر نام کتاب دیگر دادهٔ این دو را جابه‌جا نمی‌کند؛ شناسه همان می‌ماند.
 *  - کتابِ تازه با نامی که قبلاً حذف شده، دادهٔ قدیمی را به ارث نمی‌برد (شناسه‌اش تازه است).
 *  - نامِ بی‌شناسه (مثلاً کتابِ ساختگیِ «ضمن خدمت» یا کتابی که هنوز ذخیره نشده) مثل قبل با خودِ نام کار می‌کند.
 */
object BookIds {
    private const val PREFS = "book_ids"
    private const val FLAG = "migrated_v1"
    private const val NAME_PREFIX = "n:"

    /** پیشوند «کلید با شناسه»؛ نامِ کتاب هرگز با این نویسه شروع نمی‌شود */
    const val SCOPE = "\u0005"

    /**
     * شناسه ← نام کتاب‌های فایل پشتیبانی که در حال بازیابی است (ExamPackage پیش از ورود بخش‌های اضافی می‌گذارد).
     * کلیدِ داخل پشتیبان با شناسهٔ همان پشتیبان نوشته شده؛ این نقشه کمک می‌کند به کتابِ هم‌نامِ فعلی وصل شود.
     */
    @Volatile var incomingNames: Map<String, String> = emptyMap()

    private fun sp(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun idOf(context: Context, name: String): String? =
        sp(context).getString(NAME_PREFIX + name, null)?.takeIf { it.isNotBlank() }

    /** کلیدِ کتاب برای ذخیره: «شناسه» اگر کتاب ثبت شده، وگرنه خودِ نام (رفتار قدیمی) */
    fun scope(context: Context, name: String): String = idOf(context, name)?.let { SCOPE + it } ?: name

    /**
     * دفتر را از روی فهرست کامل کتاب‌ها می‌نویسد. بار اول (و فقط وقتی کتابی هست) دادهٔ قدیمیِ نام‌کلیدی
     * به شناسهٔ همان کتاب‌ها می‌رود. بعد از آن هیچ دادهٔ نام‌کلیدی‌ای خودکار به کتابِ تازه وصل نمی‌شود.
     */
    fun sync(context: Context, books: List<Book>) {
        val map = LinkedHashMap<String, String>()
        for (b in books) if (b.id.isNotBlank()) map[b.name] = b.id
        val sp = sp(context)
        if (map.isNotEmpty() && !sp.getBoolean(FLAG, false)) {
            NotesStore.adoptIds(context, map)
            WrongStore.adoptIds(context, map)
        }
        val e = sp.edit()
        for (k in sp.all.keys) if (k.startsWith(NAME_PREFIX)) e.remove(k)
        for ((n, id) in map) e.putString(NAME_PREFIX + n, id)
        if (map.isNotEmpty()) e.putBoolean(FLAG, true)
        e.apply()
    }

    /** بعد از تغییر نام کتاب: همان شناسه با نام تازه (بدون جابه‌جایی داده) */
    fun rename(context: Context, oldName: String, newName: String) {
        if (oldName == newName) return
        val id = idOf(context, oldName) ?: return
        sp(context).edit().remove(NAME_PREFIX + oldName).putString(NAME_PREFIX + newName, id).apply()
    }

    fun forget(context: Context, name: String) {
        sp(context).edit().remove(NAME_PREFIX + name).apply()
    }

    /**
     * «بخش کتاب» یک کلید یا ردیفِ واردشده از فایل پشتیبان را به بخشِ کتابِ فعلی ترجمه می‌کند.
     *  - با شناسهٔ پشتیبان: از نقشهٔ [incomingNames] نامش را می‌گیرد و به شناسهٔ فعلیِ همان نام وصل می‌کند.
     *  - نام‌کلیدیِ قدیمی: اگر کتابی با آن نام هست به شناسه‌اش می‌رود.
     *  - غیر از این‌ها همان می‌ماند.
     */
    fun resolveIncoming(context: Context, part: String): String {
        if (part.startsWith(SCOPE)) {
            val name = incomingNames[part.substring(SCOPE.length)] ?: return part
            return idOf(context, name)?.let { SCOPE + it } ?: part
        }
        return idOf(context, part)?.let { SCOPE + it } ?: part
    }
}
