package com.example.quizapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.Html
import android.util.Base64
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.storage.StorageManager
import kotlinx.coroutines.CancellationException
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Calendar
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** یک نتیجهٔ جستجو */
data class WebResult(
    val title: String,
    val url: String,
    val host: String,
    val isPdf: Boolean,
    /** چکیدهٔ زیر عنوان که موتور جستجو نشان می‌دهد (مثل گوگل)؛ ممکن است خالی باشد */
    val snippet: String = ""
)

/**
 * مشخصات یک فایل PDF پیش از دانلود نهایی.
 * lastModified: تاریخی که سرور برای فایل اعلام کرده (نزدیک‌ترین چیز به «تاریخ بارگذاری»)؛ ۰ یعنی سرور نگفته.
 * createdMillis: تاریخ ساخت فایل از داخل خود PDF (اگر تاریخ سرور نبود به‌عنوان جایگزین نشان داده می‌شود).
 * sizeBytes: ‎-۱ یعنی نامعلوم. pages: ۰ یعنی شمرده نشد.
 */
data class PdfMeta(
    val lastModified: Long = 0L,
    val createdMillis: Long = 0L,
    val sizeBytes: Long = -1L,
    val pages: Int = 0,
    val loaded: Boolean = false,
    /** false یعنی فایل واقعاً وجود ندارد یا PDF نیست (از فهرست حذف می‌شود) */
    val exists: Boolean = false
)

/**
 * جستجو در اینترنت، دریافت فایل PDF و جدا کردن صفحه‌های دلخواه از آن.
 * همهٔ توابع این شیء باید خارج از ترد اصلی (Dispatchers.IO) صدا زده شوند.
 */
object WebSearch {
    private const val UA =
        "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
    internal const val MAX_BYTES = 80L * 1024 * 1024

    internal fun connect(
        startUrl: String,
        extra: Map<String, String> = emptyMap(),
        connectMs: Int = 15000,
        readMs: Int = 30000
    ): HttpURLConnection {
        var current = startUrl
        for (i in 0 until 6) {
            // اندروید اتصال بدون رمزنگاری (http) را مسدود می‌کند؛ نسخهٔ https امتحان می‌شود
            if (current.startsWith("http://")) current = "https://" + current.removePrefix("http://")
            val c = URL(current).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = connectMs
            c.readTimeout = readMs
            c.setRequestProperty("User-Agent", UA)
            c.setRequestProperty("Accept-Language", "fa,en;q=0.8")
            for ((k, v) in extra) c.setRequestProperty(k, v)
            val code = c.responseCode
            if (code in 300..399) {
                val loc = c.getHeaderField("Location")
                c.disconnect()
                if (loc == null) throw IOException("redirect")
                current = URL(URL(current), loc).toString()
                continue
            }
            return c
        }
        throw IOException("too many redirects")
    }

    private fun cleanHtml(s: String): String =
        Html.fromHtml(s, Html.FROM_HTML_MODE_LEGACY).toString().replace('\n', ' ').trim()

    private fun looksLikePdf(url: String): Boolean =
        url.substringBefore('?').substringBefore('#').endsWith(".pdf", ignoreCase = true)

    private fun fetchHtml(
        url: String,
        limitChars: Int = 3_000_000,
        extra: Map<String, String> = emptyMap(),
        fast: Boolean = false
    ): String? {
        // موتور جستجویی که از پشت فیلتر یا فیلترشکن کند است زود رها می‌شود تا بقیه معطل نمانند
        val c = if (fast) connect(url, extra, 8000, 14000) else connect(url, extra)
        return try {
            if (c.responseCode != 200) null
            else c.inputStream.bufferedReader(Charsets.UTF_8).use { r ->
                val sb = StringBuilder()
                val buf = CharArray(16 * 1024)
                while (sb.length < limitChars) {
                    val n = r.read(buf)
                    if (n < 0) break
                    sb.append(buf, 0, n)
                }
                sb.toString()
            }
        } finally {
            c.disconnect()
        }
    }

    private fun hostOf(url: String): String? = try { URL(url).host.removePrefix("www.") } catch (e: Exception) { null }

    /** نتیجهٔ DuckDuckGo: آدرس واقعی داخل پارامتر uddg است */
    private fun parseDuckDuckGo(html: String): List<WebResult> {
        val regex = Regex("""<a[^>]*class="result__a"[^>]*href="([^"]+)"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
        val snipRegex = Regex("""class="result__snippet"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
        val ms = regex.findAll(html).toList()
        val out = mutableListOf<WebResult>()
        for ((i, m) in ms.withIndex()) {
            var href = Html.fromHtml(m.groupValues[1], Html.FROM_HTML_MODE_LEGACY).toString()
            val uddg = Regex("""[?&]uddg=([^&]+)""").find(href)
            if (uddg != null) href = URLDecoder.decode(uddg.groupValues[1], "UTF-8")
            if (href.startsWith("//")) href = "https:$href"
            if (!href.startsWith("http")) continue
            val host = hostOf(href) ?: continue
            val from = m.range.last + 1
            val to = ms.getOrNull(i + 1)?.range?.first ?: minOf(html.length, from + 4000)
            val snippet = if (from < to) snipRegex.find(html.substring(from, to))?.groupValues?.get(1)?.let { cleanHtml(it) } ?: "" else ""
            out.add(WebResult(cleanHtml(m.groupValues[2]).ifBlank { host }, href, host, looksLikePdf(href), snippet))
        }
        return out
    }

    /** نتیجهٔ Bing: گاهی آدرس واقعی با پیشوند a1 و base64 داخل پارامتر u است */
    private fun parseBing(html: String): List<WebResult> {
        val head = Regex("""<h2[^>]*><a[^>]*href="([^"]+)"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
        val para = Regex("""<p[^>]*>(.*?)</p>""", RegexOption.DOT_MATCHES_ALL)
        val out = mutableListOf<WebResult>()
        for (blk in html.split("<li class=\"b_algo\"").drop(1)) {
            val m = head.find(blk) ?: continue
            var href = Html.fromHtml(m.groupValues[1], Html.FROM_HTML_MODE_LEGACY).toString()
            val u = Regex("""[?&]u=([^&]+)""").find(href)
            if (href.contains("bing.com/ck/") && u != null) {
                val v = URLDecoder.decode(u.groupValues[1], "UTF-8")
                if (v.startsWith("a1")) {
                    try {
                        href = String(Base64.decode(v.substring(2), Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP), Charsets.UTF_8)
                    } catch (e: Exception) {
                        continue
                    }
                }
            }
            if (!href.startsWith("http")) continue
            val host = hostOf(href) ?: continue
            val snippet = para.find(blk, m.range.last)?.groupValues?.get(1)?.let { cleanHtml(it) } ?: ""
            out.add(WebResult(cleanHtml(m.groupValues[2]).ifBlank { host }, href, host, looksLikePdf(href), snippet))
        }
        return out
    }

    private val ENGINE_HOSTS = listOf("google.com", "bing.com", "duckduckgo.com", "mojeek.com", "yahoo.com", "brave.com", "msn.com")

    /** آدرس واقعی را از لینک‌های تغییر مسیر موتورها (uddg، url، q، u و RU در یاهو) بیرون می‌کشد */
    private fun unwrapRedirect(raw: String): String? {
        var h = raw.trim()
        if (h.startsWith("//")) h = "https:$h"
        Regex("""/RU=([^/]+)/R[KS]""").find(h)?.let {
            return try { URLDecoder.decode(it.groupValues[1], "UTF-8") } catch (e: Exception) { null }
        }
        val host = hostOf(h)
        if (host != null && ENGINE_HOSTS.none { host.endsWith(it) }) return if (h.startsWith("http")) h else null
        for (key in listOf("uddg", "url", "q", "u", "target")) {
            val m = Regex("[?&]$key=([^&]+)").find(h) ?: continue
            val v = try { URLDecoder.decode(m.groupValues[1], "UTF-8") } catch (e: Exception) { continue }
            if (v.startsWith("http")) return v
        }
        return null
    }

    /**
     * تجزیه‌گر عمومی برای موتورهایی که قالب مخصوصی برایشان نوشته نشده: هر لینکی که به فایل .pdf برسد نتیجه حساب می‌شود.
     * چون جستجو با filetype:pdf است، تقریباً همهٔ لینک‌های نتیجه همین‌اند.
     */
    private fun parseGeneric(html: String): List<WebResult> {
        val regex = Regex("""<a\s[^>]*?href=["']([^"']+)["'][^>]*>(.{0,600}?)</a>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val out = mutableListOf<WebResult>()
        for (m in regex.findAll(html)) {
            val href0 = Html.fromHtml(m.groupValues[1], Html.FROM_HTML_MODE_LEGACY).toString()
            val href = unwrapRedirect(href0) ?: continue
            if (!looksLikePdf(href)) continue
            val host = hostOf(href) ?: continue
            if (ENGINE_HOSTS.any { host.endsWith(it) }) continue
            val name = try { URLDecoder.decode(href.substringBefore('?').substringAfterLast('/'), "UTF-8") } catch (e: Exception) { host }
            out.add(WebResult(cleanHtml(m.groupValues[2]).ifBlank { name.ifBlank { host } }, href, host, true))
        }
        return out
    }

    /** نتیجهٔ گوگل (نسخهٔ ساده و بدون جاوااسکریپت): آدرس واقعی داخل /url?q= است. اگر گوگل پاسخ ندهد فهرست خالی است. */
    private fun parseGoogle(html: String): List<WebResult> {
        val regex = Regex("""<a href="/url\?q=([^"&]+)[^"]*"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
        val out = mutableListOf<WebResult>()
        for (m in regex.findAll(html)) {
            val href = try { URLDecoder.decode(m.groupValues[1], "UTF-8") } catch (e: Exception) { continue }
            if (!href.startsWith("http")) continue
            val host = hostOf(href) ?: continue
            if (host.endsWith("google.com") || host.endsWith("googleusercontent.com")) continue
            val title = cleanHtml(m.groupValues[2])
            if (title.isBlank()) continue
            out.add(WebResult(title, href, host, looksLikePdf(href)))
        }
        return out
    }

    // ------------------------------------------------------------------
    // جستجوی هوشمند (در حد موتور جستجو): عملگرها، هم‌معنی‌ها، غلط‌یابی ساده، چند موتور و رتبه‌بندی
    //   "عبارت دقیق"   -کلمهٔ ناخواسته   site:example.com
    // ------------------------------------------------------------------

    private const val MAX_RESULTS = 30

    /** گروه‌های هم‌معنی؛ اگر کاربر یکی را بنویسد، فایل‌هایی که یکی دیگر از گروه را دارند هم نزدیک حساب می‌شوند */
    private val EXAM_WORDS = listOf("سوال", "سوالات", "آزمون", "امتحان", "امتحانی", "امتحانات", "نمونه سوال", "exam", "quiz")
    private val ANSWER_WORDS = listOf("پاسخ", "پاسخنامه", "پاسخ نامه", "جواب", "جواب نامه", "کلید", "answer", "pasokh", "javab")
    private val BOOK_WORDS = listOf("کتاب", "جزوه", "کتاب درسی", "pdf", "book")
    private val ORDINAL_WORDS = listOf(
        listOf("اول", "یکم", "1"), listOf("دوم", "2"), listOf("سوم", "3"), listOf("چهارم", "4"),
        listOf("پنجم", "5"), listOf("ششم", "6"), listOf("هفتم", "7"), listOf("هشتم", "8"),
        listOf("نهم", "9"), listOf("دهم", "10"), listOf("یازدهم", "11"), listOf("دوازدهم", "12")
    )
    private val OTHER_GROUPS = listOf(
        listOf("ریاضی", "ریاضیات", "math"),
        listOf("علوم", "علوم تجربی", "science"),
        listOf("ادبیات", "فارسی", "نگارش"),
        listOf("فیزیک", "physics"),
        listOf("شیمی", "chemistry"),
        listOf("زیست", "زیست شناسی", "biology"),
        listOf("عربی", "arabic"),
        listOf("انگلیسی", "زبان انگلیسی", "english"),
        listOf("ترم", "نیمسال", "نوبت"),
        listOf("پایانی", "نهایی", "پایان ترم"),
        listOf("پایه", "کلاس"),
        listOf("فصل", "درس")
    )
    /** گروه‌هایی که در جستجوی «یا» (OR) هم به موتور جستجو داده می‌شوند */
    private val OR_GROUPS: List<List<String>> = listOf(EXAM_WORDS, ANSWER_WORDS, BOOK_WORDS) + ORDINAL_WORDS
    private val ALL_GROUPS: List<List<String>> = OR_GROUPS + OTHER_GROUPS
    private val STOP_WORDS = setOf("با", "و", "برای", "در", "از", "به", "را", "که", "یک", "این", "های", "ی")

    /** آیا نتیجه پاسخ هم دارد (در نام یا نشانی فایل «پاسخ/جواب/کلید» آمده) */
    fun hasAnswer(r: WebResult): Boolean {
        val text = r.title + " " + (try { URLDecoder.decode(r.url, "UTF-8") } catch (e: Exception) { r.url })
        val spaced = fold(text)
        val compact = spaced.replace(" ", "")
        return ANSWER_WORDS.any { matches(spaced, compact, fold(it).replace(" ", "")) }
    }

    /** یکسان‌سازی نوشته برای مقایسه: ی/ي، ک/ك، آ/ا، اعراب، نیم‌فاصله، رقم فارسی/عربی/لاتین */
    private fun fold(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) {
            when {
                c == 'ي' || c == 'ى' -> sb.append('ی')
                c == 'ك' -> sb.append('ک')
                c == 'آ' || c == 'أ' || c == 'إ' || c == 'ٱ' -> sb.append('ا')
                c == 'ة' -> sb.append('ه')
                c == 'ؤ' -> sb.append('و')
                c in '\u06F0'..'\u06F9' -> sb.append('0' + (c - '\u06F0'))
                c in '\u0660'..'\u0669' -> sb.append('0' + (c - '\u0660'))
                c == '\u0640' || c in '\u064B'..'\u065F' || c == '\u0670' -> {}
                Character.isLetterOrDigit(c) -> sb.append(c.lowercaseChar())
                else -> sb.append(' ')
            }
        }
        return sb.toString().replace(Regex(" +"), " ").trim()
    }

    /** شکل سبک‌شدهٔ عبارت کاربر برای فرستادن به موتور جستجو (فقط ي/ك عربی و اعراب اصلاح می‌شود) */
    private fun cleanQuery(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) {
            when {
                c == 'ي' || c == 'ى' -> sb.append('ی')
                c == 'ك' -> sb.append('ک')
                c == '\u201C' || c == '\u201D' || c == '«' || c == '»' -> sb.append('"')
                c == '\u0640' || c in '\u064B'..'\u065F' || c == '\u0670' -> {}
                else -> sb.append(c)
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun toAsciiDigits(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) {
            sb.append(
                when (c) {
                    in '\u06F0'..'\u06F9' -> '0' + (c - '\u06F0')
                    in '\u0660'..'\u0669' -> '0' + (c - '\u0660')
                    else -> c
                }
            )
        }
        return sb.toString()
    }

    private fun toFaDigits(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) sb.append(if (c in '0'..'9') '\u06F0' + (c - '0') else c)
        return sb.toString()
    }

    /** ریشهٔ ساده: «سوالات» ← «سوال»، «کتاب‌ها» ← «کتاب» */
    private fun stem(w: String): String {
        for (suf in listOf("های", "ها", "ات", "ان")) {
            if (w.endsWith(suf) && w.length - suf.length >= 3) return w.dropLast(suf.length)
        }
        return w
    }

    private fun compactOf(w: String): String = fold(w).replace(" ", "")

    private fun queryTokens(query: String): List<String> =
        fold(query).split(' ').filter { it.isNotEmpty() && it !in STOP_WORDS }

    /** عبارت کاربر پس از جدا کردن عملگرها */
    private class ParsedQuery(
        val tokens: List<String>,
        val phrases: List<String>,
        val excluded: List<String>,
        val site: String?,
        val advanced: Boolean
    )

    private fun parseQuery(query: String): ParsedQuery {
        var rest = cleanQuery(query)
        val phrases = ArrayList<String>()
        for (m in Regex("\"([^\"]+)\"").findAll(rest)) {
            val p = fold(m.groupValues[1])
            if (p.isNotEmpty()) phrases.add(p)
        }
        rest = rest.replace(Regex("\"[^\"]*\""), " ")
        var site: String? = null
        val excluded = ArrayList<String>()
        val plain = ArrayList<String>()
        for (w in rest.split(' ').filter { it.isNotEmpty() }) {
            when {
                w.startsWith("site:", ignoreCase = true) && w.length > 5 -> site = w.substring(5).lowercase().removePrefix("www.")
                w.length > 1 && w.startsWith("-") -> fold(w.substring(1)).takeIf { it.isNotEmpty() }?.let { excluded.add(it) }
                else -> plain.add(w)
            }
        }
        val tokens = queryTokens(plain.joinToString(" "))
        return ParsedQuery(tokens, phrases, excluded, site, phrases.isNotEmpty() || excluded.isNotEmpty() || site != null)
    }

    /** همهٔ شکل‌هایی که یک واژه می‌تواند در نام فایل داشته باشد */
    private fun altsOf(token: String): Set<String> {
        val alts = LinkedHashSet<String>()
        alts.add(token)
        val st = stem(token)
        alts.add(st)
        for (g in ALL_GROUPS) {
            if (g.any { val k = compactOf(it); k == token || k == st }) {
                for (w in g) alts.add(compactOf(w))
            }
        }
        return alts
    }

    private fun matches(spaced: String, compact: String, alt: String): Boolean {
        if (alt.isEmpty()) return false
        return if (alt.all { it in '0'..'9' }) {
            Regex("(?<![0-9])$alt(?![0-9])").containsMatchIn(spaced)
        } else {
            compact.contains(alt)
        }
    }

    /** آیا دو واژه حداکثر یک حرف (کم، زیاد یا عوض) با هم فرق دارند؟ برای غلط املایی */
    private fun within1(a: String, b: String): Boolean {
        if (Math.abs(a.length - b.length) > 1) return false
        var i = 0
        var j = 0
        var edits = 0
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) { i++; j++; continue }
            edits++
            if (edits > 1) return false
            when {
                a.length > b.length -> i++
                a.length < b.length -> j++
                else -> { i++; j++ }
            }
        }
        edits += (a.length - i) + (b.length - j)
        return edits <= 1
    }

    /** چه بخشی از واژه‌های عبارت کاربر (با هم‌معنی‌ها و غلط املایی) در متن دیده می‌شود: عددی بین ۰ و ۱ */
    private fun relevance(tokens: List<String>, text: String): Double {
        if (tokens.isEmpty()) return 0.0
        val spaced = fold(text)
        val compact = spaced.replace(" ", "")
        val words by lazy { spaced.split(' ') }
        var hit = 0.0
        for (t in tokens) {
            if (altsOf(t).any { matches(spaced, compact, it) }) hit += 1.0
            else if (t.length >= 5 && !t.all { it in '0'..'9' } && words.any { within1(it, t) }) hit += 0.6
        }
        return hit / tokens.size
    }

    /**
     * رتبه‌بندی مثل موتور جستجو: نزدیکی عنوان و آدرس به عبارت، نزدیکی چکیده، عبارت دقیق، داشتن پاسخ.
     * عملگرها: site: فقط همان سایت، -کلمه حذف نتیجه‌هایی که آن کلمه را دارند.
     */
    private fun rank(list: List<WebResult>, pq: ParsedQuery): List<WebResult> {
        val scored = ArrayList<Pair<WebResult, Double>>()
        for (r in list) {
            if (pq.site != null && !r.host.lowercase().contains(pq.site)) continue
            val urlText = try { URLDecoder.decode(r.url, "UTF-8") } catch (e: Exception) { r.url }
            val whole = fold(r.title + " " + urlText + " " + r.snippet)
            val wholeCompact = whole.replace(" ", "")
            if (pq.excluded.any { wholeCompact.contains(it.replace(" ", "")) }) continue
            var score = relevance(pq.tokens, r.title + " " + urlText) * 0.55 +
                relevance(pq.tokens, r.snippet) * 0.2 +
                relevance(pq.tokens, r.title) * 0.25
            for (p in pq.phrases) if (wholeCompact.contains(p.replace(" ", ""))) score += 0.5
            if (hasAnswer(r)) score += 0.25
            scored.add(Pair(r, score))
        }
        return scored.sortedByDescending { it.second }.map { it.first }
    }

    /** یک واژه را به شکل «(الف OR ب OR ج)» درمی‌آورد؛ اگر هم‌معنی نداشت خودش برمی‌گردد */
    private fun orForm(raw: String): String {
        val f = compactOf(raw)
        val st = stem(f)
        val alts = LinkedHashSet<String>()
        alts.add(raw)
        if (f.isNotEmpty() && f.all { it in '0'..'9' }) {
            alts.add(f)
            alts.add(toFaDigits(f))
        }
        for (g in OR_GROUPS) {
            if (g.any { val k = compactOf(it); k == f || k == st }) {
                for (w in g) {
                    alts.add(w)
                    if (w.all { it in '0'..'9' }) alts.add(toFaDigits(w))
                }
            }
        }
        val list = alts.toList().take(5)
        if (list.size < 2) return raw
        return "(" + list.joinToString(" OR ") { if (it.contains(' ')) "\"$it\"" else it } + ")"
    }

    /** چند شکل مختلف از همان عبارت برای موتورهای جستجو (حداکثر ۵ تا) */
    private fun buildVariants(query: String): List<String> {
        val base = cleanQuery(query)
        val out = LinkedHashSet<String>()
        if (base.isEmpty()) return emptyList()
        out.add(base)
        // عملگرهای کاربر (نقل‌قول، منفی، site:) دست‌نخورده می‌ماند؛ فقط رقم لاتین امتحان می‌شود
        if (parseQuery(base).advanced) {
            out.add(toAsciiDigits(base))
            return out.toList().take(3)
        }
        val tokens = base.split(' ').filter { it.isNotEmpty() }
        // شکل «یا»: سوال یا سوالات یا آزمون، پاسخ یا جواب، هشتم یا ۸ ...
        out.add(tokens.joinToString(" ") { orForm(it) })
        // رقم لاتین به‌جای فارسی (و برعکس)
        out.add(toAsciiDigits(base))
        // نیم‌فاصله به‌جای فاصله
        if (base.contains('\u200c')) out.add(base.replace('\u200c', ' '))
        // اگر نوشته‌اند فقط «ریاضی هشتم»، «نمونه سوال» هم اضافه شود
        val tk = queryTokens(base)
        val hasExamWord = tk.any { t -> altsOf(t).any { a -> EXAM_WORDS.any { compactOf(it) == a } } }
        if (!hasExamWord) out.add("$base نمونه سوال")
        // آخرین واژه کنار گذاشته شود (گاهی واژهٔ آخر باعث می‌شود چیزی پیدا نشود)
        if (tokens.size >= 3) out.add(tokens.dropLast(1).joinToString(" "))
        return out.toList().take(5)
    }

    private fun fetchEngine(
        url: String,
        answered: AtomicBoolean,
        extra: Map<String, String> = emptyMap(),
        parse: (String) -> List<WebResult>
    ): List<WebResult>? {
        val html = (try { fetchHtml(url, extra = extra, fast = true) } catch (e: Throwable) { null }) ?: return null
        answered.set(true)
        return try { parse(html) } catch (e: Throwable) { null }
    }

    private const val LYNX_UA = "Lynx/2.9.0 libwww-FM/2.14 SSL-MM/1.4.1"

    /**
     * جستجو در کل اینترنت؛ فقط فایل‌های PDF (قابل دانلود) برمی‌گردند.
     * عبارت به چند شکل (املای دیگر، رقم لاتین، هم‌معنی‌ها) و در سه موتور جستجو (Bing، گوگل، DuckDuckGo) هم‌زمان
     * امتحان می‌شود و نتیجه‌ها (همراه چکیده) بر اساس نزدیکی به عبارت کاربر مرتب می‌شوند.
     * page از ۰ شروع می‌شود؛ برای «نتایج بیشتر» ۱، ۲، ... داده شود.
     * null یعنی هیچ موتوری در دسترس نبود (مثلاً اینترنت قطع است).
     */
    fun searchPdfs(query: String, page: Int = 0): List<WebResult>? {
        val variants = buildVariants(query)
        if (variants.isEmpty()) return emptyList()
        val pq = parseQuery(query)
        val answered = AtomicBoolean(false)
        val tasks = ArrayList<Callable<List<WebResult>?>>()
        fun add(url: String, extra: Map<String, String> = emptyMap(), parse: (String) -> List<WebResult>) {
            tasks.add(Callable<List<WebResult>?> { fetchEngine(url, answered, extra, parse) })
        }
        variants.forEachIndexed { i, v ->
            val enc = URLEncoder.encode("$v filetype:pdf", "UTF-8")
            val off = page * 30
            // شکل اولِ عبارت در همهٔ موتورها؛ شکل دوم فقط در سه موتور اصلی (تا درخواست‌ها زیاد نشود)
            if (i < 2 && (page == 0 || i == 0)) {
                add("https://www.bing.com/search?q=$enc&setlang=fa&count=30&first=${off + 1}") { parseBing(it) }
                add("https://html.duckduckgo.com/html/?q=$enc&s=$off&dc=${off + 1}") { parseDuckDuckGo(it) }
                add("https://www.google.com/search?q=$enc&num=30&start=$off&hl=fa&gbv=1", mapOf("User-Agent" to LYNX_UA)) { parseGoogle(it) }
            }
            // موتورهای پشتیبان: وقتی یکی از موتورهای بالا روی اپراتور یا فیلترشکنِ کاربر بسته است، اینها جواب می‌دهند
            if (i == 0) {
                add("https://cn.bing.com/search?q=$enc&setlang=fa&count=30&first=${off + 1}") { parseBing(it) }
                if (page == 0) {
                    add("https://lite.duckduckgo.com/lite/?q=$enc") { parseGeneric(it) }
                    add("https://www.mojeek.com/search?q=$enc") { parseGeneric(it) }
                    add("https://search.yahoo.com/search?p=$enc&n=30") { parseGeneric(it) }
                    add("https://search.brave.com/search?q=$enc&source=web") { parseGeneric(it) }
                }
            }
        }
        val found = LinkedHashMap<String, WebResult>()
        val pool = Executors.newFixedThreadPool(6)
        try {
            val done = java.util.concurrent.ExecutorCompletionService<List<WebResult>?>(pool)
            repeat(tasks.size) { done.submit(tasks[it]) }
            val startedAt = System.currentTimeMillis()
            var firstHitAt = 0L
            var left = tasks.size
            while (left > 0) {
                val now = System.currentTimeMillis()
                // به محض رسیدن نتیجه، حداکثر ۶ ثانیهٔ دیگر برای بقیهٔ موتورها صبر می‌شود؛ سقف کل ۳۰ ثانیه
                val limit = if (firstHitAt > 0L) minOf(startedAt + 30_000L, firstHitAt + 6_000L) else startedAt + 30_000L
                val wait = limit - now
                if (wait <= 0L) break
                val f = done.poll(wait, TimeUnit.MILLISECONDS) ?: break
                left--
                val list = (try { f.get() } catch (e: Throwable) { null }) ?: continue
                for (r in list) {
                    if (!r.isPdf) continue
                    val key = r.url.substringBefore('#')
                    val old = found[key]
                    // اگر یک موتور چکیده نداشت و موتور دیگر داشت، نسخهٔ چکیده‌دار نگه داشته می‌شود
                    if (old == null || (old.snippet.isBlank() && r.snippet.isNotBlank())) found[key] = r
                }
                if (found.isNotEmpty() && firstHitAt == 0L) firstHitAt = System.currentTimeMillis()
            }
        } finally {
            pool.shutdownNow()
        }
        if (!answered.get()) return null
        return rank(found.values.toList(), pq).take(MAX_RESULTS)
    }

    /** پیشنهادهای حین نوشتن (مثل گوگل)؛ اگر اینترنت نبود یا چیزی پیدا نشد فهرست خالی است */
    fun suggest(query: String): List<String> {
        val t = cleanQuery(query)
        if (t.length < 2) return emptyList()
        return try {
            val url = "https://suggestqueries.google.com/complete/search?client=firefox&hl=fa&q=" + URLEncoder.encode(t, "UTF-8")
            val body = fetchHtml(url, 200_000) ?: return emptyList()
            val list = org.json.JSONArray(body).getJSONArray(1)
            val out = ArrayList<String>()
            for (i in 0 until minOf(list.length(), 7)) {
                val s = list.optString(i).trim()
                if (s.isNotEmpty() && !s.equals(t, ignoreCase = true)) out.add(s)
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }
}
