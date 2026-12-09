package com.example.quizapp

/**
 * آماده‌سازی متن درسی (ریاضی، فیزیک، شیمی و...) برای نمایش با KaTeX.
 * فرمول را می‌شود این‌طور نوشت: $ ... $  یا  \( ... \)  یا  $$ ... $$  یا  \[ ... \]
 * دستورهای فرمولِ بدون علامت (مثل -4\frac{1}{5} یا \sqrt{25}) هم خودکار تشخیص داده می‌شوند.
 * شیمی: \ce{H2SO4 + 2NaOH -> Na2SO4 + 2H2O}
 */
object MathText {

    // ---- اجزای الگوی تشخیص فرمولِ بدون علامت ----
    private val group = """\{(?:[^{}]|\{[^{}]*\})*\}"""
    private val scripts = """(?:\s?[\^_](?:$group|[0-9a-zA-Z]))*"""
    private val cmdTerm = """\\[a-zA-Z]+(?:$group|\[[^\]]*\])*$scripts"""
    private val numTerm = """[0-9۰-۹]+(?:[.,٫][0-9۰-۹]+)?$scripts"""
    private val term = """(?:$cmdTerm|$numTerm)"""
    private val joiner = """\s?[-+±=<>×÷*/]\s?[-+]?\s?"""
    private val span = Regex(
        """(?:[-+±]\s?)?(?:[0-9۰-۹]+(?:[.,٫][0-9۰-۹]+)?\s?)?$cmdTerm(?:$joiner$term|\s?$cmdTerm)*"""
    )

    // بخش‌هایی که خودِ کاربر با علامت مشخص کرده است
    private val delimited = Regex(
        """(\$\$[\s\S]+?\$\$|\$[^$\n]+?\$|\\\([\s\S]+?\\\)|\\\[[\s\S]+?\\\])"""
    )


    // ---------------------------------------------------------------------------------
    // محافظت از فرمول‌ها هنگام تحلیل متنِ کپی‌شده (جداکردن سوال‌ها، شمارهٔ سوال، گزینه‌ها)
    // ---------------------------------------------------------------------------------

    class Masked(val text: String, val parts: List<String>)

    private val maskRe = Regex("\uE000([\uE010-\uE019]+)\uE001")

    /**
     * هر فرمول (با علامت $...$ ، \(...\) ، $$...$$ ، \[...\] یا دستور LaTeX بدون علامت) را با یک نشانهٔ بی‌رقم عوض می‌کند
     * تا تحلیلگر شماره‌ها و برچسب گزینه‌ها (مثل «۵ - ۲x» یا «P(A)») به درون فرمول دست نزند.
     * بعد از تحلیل، unmask همان فرمول‌ها را عیناً برمی‌گرداند.
     */
    fun mask(text: String): Masked {
        if (!text.contains('\\') && !text.contains('$')) return Masked(text, emptyList())
        val parts = ArrayList<String>()
        fun token(v: String): String {
            parts.add(v)
            val sb = StringBuilder().append('\uE000')
            (parts.size - 1).toString().forEach { sb.append('\uE010' + (it - '0')) }
            return sb.append('\uE001').toString()
        }
        var out = delimited.replace(text) { token(it.value) }
        out = span.replace(out) { m -> if (m.value.contains('\\')) token(m.value) else m.value }
        return Masked(out, parts)
    }

    fun unmask(text: String, parts: List<String>): String {
        if (parts.isEmpty() || !text.contains('\uE000')) return text
        return maskRe.replace(text) { m ->
            val idx = m.groupValues[1].map { '0' + (it - '\uE010') }.joinToString("").toIntOrNull()
            if (idx != null && idx in parts.indices) parts[idx] else m.value
        }
    }

    private val doubledCmd = Regex("""\\\\(?=[a-zA-Z]{2,})""")
    private val singleCmd = Regex("""(?<!\\)\\(?=[a-zA-Z]{2,})""")
    private val escapedDollar = Regex("""\\\$""")
    private val plainDollar = Regex("""(?<!\\)\$""")

    /**
     * بعضی برنامه‌ها هنگام کپی، خط‌مورب‌های LaTeX را دوبرابر (\\frac) یا دلار را با خط‌مورب (\$) می‌دهند.
     * فقط وقتی «همهٔ» دستورها دوبرابرند (و هیچ دستور تکی نیست) اصلاح می‌شود تا \\ واقعیِ LaTeX خراب نشود.
     */
    fun repairCopied(text: String): String {
        var t = arabicToPersian(text)
        if (t.contains("\\\\") && doubledCmd.containsMatchIn(t) && !singleCmd.containsMatchIn(t)) {
            t = t.replace(doubledCmd) { "\\" }
        }
        if (t.contains('$') && escapedDollar.findAll(t).count() >= 2 && !plainDollar.containsMatchIn(t)) {
            t = t.replace(escapedDollar) { "$" }
        }
        return t
    }

    /** آیا فرمولی در متن ناتمام است؟ (آکولاد باز/بسته نابرابر، \left و \right نابرابر، یا $ بدون جفت) */
    fun brokenFormula(text: String): Boolean {
        if (!text.contains('\\') && !text.contains('$')) return false
        val m = mask(text)
        val unclosedDollar = m.text.replace("$$", "").count { it == '$' } % 2 == 1
        if (unclosedDollar) return true
        return m.parts.any { f ->
            var depth = 0
            var bad = false
            var i = 0
            while (i < f.length) {
                val c = f[i]
                if (c == '\\' && i + 1 < f.length) { i += 2; continue } // \{ و \} فرمولی نیستند
                if (c == '{') depth++
                if (c == '}') { depth--; if (depth < 0) bad = true }
                i++
            }
            bad || depth != 0 || Regex("""\\left""").findAll(f).count() != Regex("""\\right""").findAll(f).count()
        }
    }


    // ---------------------------------------------------------------------------------
    // اعداد فارسی و علامت‌ها (کتاب‌هایی که ارقام را فارسی می‌نویسند)
    // ---------------------------------------------------------------------------------

    private const val NUM = "[0-9۰-۹]+(?:[.,٫][0-9۰-۹]+)?"
    private const val POW = "(?:\\^[+\\-−]?[0-9۰-۹]+)?"
    // پرانتز (تا یک پرانتزِ تو در تو) با محتوای ریاضی؛ مثل (x + ۲) یا (۲ + (۳ × ۴))
    private const val PBODY = "[0-9۰-۹a-zA-Z+\\-−±×÷=<>≤≥*/.^_ ،,٫]"
    private const val PAREN = "\\((?:$PBODY|\\($PBODY*\\))+\\)"
    // عدد یا متغیر یا پرانتز، با ضریب یا پرانتزِ چسبیده (مثل ۳(x+۲) و (a+b)(a-b) و (a+b)^۲)
    private const val ATOM = "(?:(?:$NUM[a-zA-Z]?|[a-zA-Z]|$PAREN)(?:$PAREN)*$POW)"
    private val chain = Regex(
        "(?<![\\p{L}\\p{Nd}\uE000\uE001\uE010-\uE019])" +
            "[+\\-−±]?$ATOM(?:\\s?[+\\-−×÷=<>≤≥*]\\s?[+\\-−]?$ATOM)*" +
            "(?![\\p{L}\\p{Nd}])"
    )

    private fun isDigit(c: Char) = c in '0'..'9' || c in '۰'..'۹'

    /**
     * در متن راست‌به‌چپ، عددِ علامت‌دار («-۳» ، «+۵») یا عبارتِ عددی («۲ + ۳ = ۵») بدون محافظ برعکس نمایش داده می‌شود
     * («۳-» یا «۵ = ۳ + ۲»). این‌ها داخل $...$ گذاشته می‌شوند تا همیشه چپ‌به‌راست و با علامت سمتِ درست نمایش داده شوند.
     * ارقام و علامت‌ها همان‌طور که نوشته شده‌اند می‌مانند (فارسی یا لاتین). ورودی باید فرمول‌ها را نشانه‌گذاری‌شده (mask) داشته باشد.
     */
    fun wrapExpressions(masked: String): String {
        if (!masked.any { isDigit(it) }) return masked
        return chain.replace(masked) { m ->
            val v = m.value
            val hasDigit = v.any { isDigit(it) }
            val startsWithSign = v.first() in "+-−±"
            val hasOperator = v.drop(1).any { it in "+-−×÷=<>≤≥*" }
            val needsWrap = hasDigit && (startsWithSign || (v.contains('(') && hasOperator) ||
                (hasOperator && (v.contains(' ') || v.any { it in "=<>≤≥×÷" })))
            if (needsWrap) "$" + v + "$" else v
        }
    }

    /** اگر در فرمول‌ها ارقام فارسی به کار رفته باشد، هنگام نمایش همهٔ رقم‌های فرمول فارسی نشان داده می‌شود */
    fun usesPersianDigits(text: String): Boolean =
        mask(text).parts.any { p -> p.any { it in '۰'..'۹' || it in '٠'..'٩' } }

    /** آیا متن شاملِ فرمول است؟ (اگر نه، با Text ساده نمایش داده می‌شود) */
    fun needsMath(text: String): Boolean = text.contains('\\') || text.contains('$')

    /**
     * رقم‌های داخل فرمول: اگر کتاب رقم فارسی دارد همان فارسی نمایش داده می‌شود (رقم عربی ٤٥٦ هم به فارسی ۴۵۶ برمی‌گردد)؛
     * فقط فرمول شیمی (\ce) رقم لاتین می‌گیرد، چون KaTeX فقط با رقم لاتین اندیس می‌سازد (H2SO4).
     */
    private fun mathDigits(s: String): String =
        if (s.contains("\\ce")) asciiDigits(s) else arabicToPersian(s)

    private fun arabicToPersian(s: String): String {
        if (s.none { it in '٠'..'٩' }) return s
        val sb = StringBuilder()
        for (ch in s) sb.append(if (ch in '٠'..'٩') '۰' + (ch - '٠') else ch)
        return sb.toString()
    }

    private fun asciiDigits(s: String): String {
        val sb = StringBuilder()
        for (ch in s) {
            when (ch) {
                in '۰'..'۹' -> sb.append('0' + (ch - '۰'))
                in '٠'..'٩' -> sb.append('0' + (ch - '٠'))
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun escapeHtml(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun wrapPlain(part: String): String {
        val wrapped = span.replace(part) { m ->
            if (m.value.contains('\\')) "\\(" + mathDigits(m.value.trim()) + "\\)" else m.value
        }
        return escapeHtml(wrapped)
    }

    private fun toBody(text: String): String {
        val sb = StringBuilder()
        var last = 0
        for (m in delimited.findAll(text)) {
            sb.append(wrapPlain(text.substring(last, m.range.first)))
            sb.append(escapeHtml(mathDigits(m.value)))
            last = m.range.last + 1
        }
        sb.append(wrapPlain(text.substring(last)))
        return sb.toString().replace("\n", "<br>")
    }

    private val template = """<!DOCTYPE html>
<html><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<link rel="stylesheet" href="katex.min.css">
<script src="katex.min.js"></script>
<script src="mhchem.min.js"></script>
<script src="auto-render.min.js"></script>
<style>
html,body{margin:0;padding:0;background:transparent;}
body{direction:rtl;text-align:right;font-family:sans-serif;color:__COLOR__;font-size:__SIZE__px;font-weight:__W__;line-height:1.75;word-wrap:break-word;overflow-wrap:break-word;}
.katex{direction:ltr;unicode-bidi:isolate;font-size:1.08em;white-space:normal;}
.katex-display{overflow-x:auto;overflow-y:hidden;direction:ltr;}
</style></head>
<body><div id="c">__BODY__</div>
<script>
function report(){
  try{
    var h = document.getElementById('c').getBoundingClientRect().height;
    Android.onHeight(Math.ceil(h) + 2);
  }catch(e){}
}
try{
  renderMathInElement(document.getElementById('c'), {
    delimiters:[
      {left:'$$', right:'$$', display:true},
      {left:'\\[', right:'\\]', display:true},
      {left:'\\(', right:'\\)', display:false},
      {left:'$', right:'$', display:false}
    ],
    throwOnError:false,
    strict:'ignore'
  });
}catch(e){}
try{
  if (__FA__) {
    var FA = '۰۱۲۳۴۵۶۷۸۹';
    var els = document.querySelectorAll('.katex-html');
    for (var i = 0; i < els.length; i++) {
      var w = document.createTreeWalker(els[i], NodeFilter.SHOW_TEXT, null);
      var n;
      while ((n = w.nextNode())) {
        n.nodeValue = n.nodeValue.replace(/[0-9]/g, function (d) { return FA.charAt(+d); });
      }
    }
  }
}catch(e){}
report();
setTimeout(report, 120);
setTimeout(report, 400);
setTimeout(report, 1000);
window.addEventListener('resize', report);
try{ new ResizeObserver(report).observe(document.getElementById('c')); }catch(e){}
if (document.fonts && document.fonts.ready) { document.fonts.ready.then(report); }
</script></body></html>"""

    fun buildHtml(text: String, cssColor: String, fontPx: Float, bold: Boolean = false): String =
        template
            .replace("__W__", if (bold) "700" else "400")
            .replace("__COLOR__", cssColor)
            .replace("__SIZE__", fontPx.toString())
            .replace("__FA__", if (usesPersianDigits(text)) "true" else "false")
            .replace("__BODY__", toBody(text))
}
