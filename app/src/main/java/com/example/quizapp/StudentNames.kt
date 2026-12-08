package com.example.quizapp

/**
 * تمیز کردن فهرست نامی که معلم از اکسل، واتساپ یا فایل Word می‌چسباند.
 *  - شمارهٔ ردیف اول خط (۱  ۲.  ۳)  - و …) و گلوله‌ها حذف می‌شود
 *  - ستون‌های جداشده با Tab (اکسل) با فاصله به هم می‌چسبند
 *  - «ي» و «ك» عربی به «ی» و «ک» فارسی تبدیل می‌شود؛ فاصله‌های اضافه و نویسه‌های نامرئی جهت‌نما پاک می‌شود
 *  - نام تکراری (در همین فهرست یا بین دانش‌آموزان موجود) جدا شمرده می‌شود
 */
object StudentNames {
    class Row(val name: String, val duplicate: Boolean)

    class Result(val rows: List<Row>) {
        val fresh: List<String> get() = rows.filter { !it.duplicate }.map { it.name }
        val duplicates: Int get() = rows.count { it.duplicate }
    }

    private val rowNumber = Regex("^[\\s\\u200e\\u200f]*[0-9\\u06F0-\\u06F9\\u0660-\\u0669]{1,4}\\s*[.)\\-:،]*\\s+")
    private val bullet = Regex("^[\\s\\u200e\\u200f]*[-•*–—·]+\\s*")
    private val spaces = Regex("[\\s\\u00A0]+")
    private val invisible = Regex("[\\u200e\\u200f\\u202a-\\u202e\\u2066-\\u2069\\uFEFF]")

    fun cleanLine(raw: String): String {
        var s = raw.replace(invisible, "").replace('ي', 'ی').replace('ك', 'ک')
        s = s.replace('\t', ' ')
        s = bullet.replace(s, "")
        s = rowNumber.replace(s, "")
        return s.replace(spaces, " ").trim().take(60)
    }

    fun parse(text: String, existing: List<GStudent>): Result {
        val seen = HashSet<String>()
        existing.forEach { seen.add(GradeStore.nameKey(it.name)) }
        val rows = ArrayList<Row>()
        text.lines().forEach { line ->
            val n = cleanLine(line)
            if (n.isEmpty()) return@forEach
            val k = GradeStore.nameKey(n)
            rows.add(Row(n, !seen.add(k)))
        }
        return Result(rows)
    }
}
