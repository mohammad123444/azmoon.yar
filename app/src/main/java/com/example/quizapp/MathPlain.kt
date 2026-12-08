package com.example.quizapp

/**
 * تبدیل فرمول\u200Cهای LaTeX به متن یونیکد\u0650 خوانا برای PDF (StaticLayout فرمول نمی\u200Cکشد).
 * مثال: \vec{a} = \begin{bmatrix} ۲ \\ -۱ \end{bmatrix}  ←  a\u20D7 = [ ۲ ; −۱ ]
 * علامت\u200Cهای $ و \( \) حذف می\u200Cشوند (حتی اگر جفت نباشند)، هر فرمول چپ\u200Cبه\u200Cراست نشان داده می\u200Cشود
 * تا ارقام و علامت\u200Cها در متن راست\u200Cبه\u200Cچپ برعکس نشوند. متن بدون فرمول دست\u200Cنخورده برمی\u200Cگردد.
 */
object MathPlain {
    private const val LRE = "\u202A"
    private const val PDF = "\u202C"
    private const val VEC = "\u20D7"
    private const val BAR = "\u0305"
    private const val HAT = "\u0302"

    private val sym = mapOf(
        "times" to "×", "cdot" to "·", "div" to "÷", "pm" to "±", "mp" to "∓", "leq" to "≤", "le" to "≤",
        "geq" to "≥", "ge" to "≥", "neq" to "≠", "ne" to "≠", "approx" to "≈", "equiv" to "≡", "infty" to "∞",
        "pi" to "π", "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ", "Delta" to "Δ", "theta" to "θ",
        "lambda" to "λ", "mu" to "μ", "sigma" to "σ", "Sigma" to "Σ", "omega" to "ω", "Omega" to "Ω", "phi" to "φ",
        "rho" to "ρ", "epsilon" to "ε", "rightarrow" to "→", "to" to "→", "leftarrow" to "←", "Rightarrow" to "⇒",
        "Leftrightarrow" to "⇔", "leftrightarrow" to "↔", "circ" to "°", "degree" to "°", "angle" to "∠",
        "parallel" to "∥", "perp" to "⊥", "in" to "∈", "notin" to "∉", "cup" to "∪", "cap" to "∩", "subset" to "⊂",
        "subseteq" to "⊆", "emptyset" to "∅", "forall" to "∀", "exists" to "∃", "sum" to "∑", "prod" to "∏",
        "int" to "∫", "partial" to "∂", "nabla" to "∇", "ldots" to "…", "cdots" to "⋯", "dots" to "…",
        "therefore" to "∴", "because" to "∵", "triangle" to "△"
    )
    private val sup: Map<Char, Char> = buildMap {
        "0123456789+-()ni".zip("⁰¹²³⁴⁵⁶⁷⁸⁹⁺⁻⁽⁾ⁿⁱ").forEach { put(it.first, it.second) }
        "۰۱۲۳۴۵۶۷۸۹".zip("⁰¹²³⁴⁵⁶⁷⁸⁹").forEach { put(it.first, it.second) }
        put('−', '⁻')
    }
    private val sub: Map<Char, Char> = buildMap {
        "0123456789+-()".zip("₀₁₂₃₄₅₆₇₈₉₊₋₍₎").forEach { put(it.first, it.second) }
        "۰۱۲۳۴۵۶۷۸۹".zip("₀₁₂₃₄₅₆₇₈₉").forEach { put(it.first, it.second) }
        listOf('n' to 'ₙ', 'a' to 'ₐ', 'x' to 'ₓ', 'e' to 'ₑ', 'i' to 'ᵢ', 'o' to 'ₒ', 'k' to 'ₖ', 'm' to 'ₘ', 'p' to 'ₚ', 't' to 'ₜ', 's' to 'ₛ', '−' to '₋')
            .forEach { put(it.first, it.second) }
    }

    private val isDigit: (Char) -> Boolean = { it in '0'..'9' || it in '۰'..'۹' }
    private val simpleRe = Regex("[A-Za-z0-9۰-۹.٫\u0300-\u036F\u20D7√]+")
    private val cmdNameRe = Regex("^[A-Za-z]+")
    private val nakedRe = Regex("(?<![\\\\A-Za-z])(vec|frac|dfrac|sqrt|overrightarrow)\\{")
    private val delimRe = Regex("(?<!\\\\)\\\\[()\\[\\]]")
    private val envRe = Regex("\\\\begin\\{([A-Za-z*]+)\\}(.*?)\\\\end\\{\\1\\}", RegexOption.DOT_MATCHES_ALL)
    private val runRe = Regex(
        "[A-Za-z0-9۰-۹\u0300-\u036F\u20D0-⃿²³¹⁰-₟←-⋿√∛∞±×÷·°=<>≤≥≠≈+−*/^()\\[\\]{}|;:αβγδεθλμπρσφωΔΣΩ_ \\-.…⇌△]+"
    )
    private val subDigitsRe = Regex("(?<=[A-Za-z)])([0-9]+)")

    fun toPrint(text: String): String {
        if (!text.contains('\\') && !text.contains('$') && !text.contains("vec{")) return text
        var t = text.replace("\\$", "").replace("$", "")
        t = delimRe.replace(t, "")
        t = nakedRe.replace(t) { "\\" + it.groupValues[1] + "{" }
        t = envRe.replace(t) { matrix(it.groupValues[1], it.groupValues[2]) }
        t = conv(t)
        return runRe.replace(t) { wrap(it.value) }
    }

    private fun wrap(r: String): String {
        val core = r.trim(' ', '.', ':', ';')
        if (core.isEmpty() || core.all { isDigit(it) || it in " .:;,-" }) return r
        val a = r.indexOf(core)
        return r.substring(0, a) + LRE + core + PDF + r.substring(a + core.length)
    }

    private fun matrix(env: String, bodyIn: String): String {
        var body = bodyIn
        if (env == "array") body = body.replaceFirst(Regex("^\\s*\\{[^}]*\\}"), "")
        val rows = body.split("\\\\").filter { it.isNotBlank() }.map { r ->
            r.split("&").joinToString("  ") { conv(it).trim() }
        }
        val (o, c) = when (env) {
            "pmatrix" -> "(" to ")"
            "vmatrix" -> "|" to "|"
            "Bmatrix" -> "{" to "}"
            "matrix" -> "" to ""
            else -> "[" to "]"
        }
        return (o + " " + rows.joinToString(" ; ") + " " + c).trim()
    }

    /** محتوای آکولاد (یا یک نویسه / یک دستور) از موقعیت i؛ (محتوا، موقعیت بعدی) */
    private fun group(s: String, start: Int): Pair<String, Int> {
        var i = start
        while (i < s.length && s[i] == ' ') i++
        if (i >= s.length) return "" to i
        if (s[i] != '{') {
            if (s[i] == '\\') {
                val m = cmdNameRe.find(s.substring(i + 1))
                val n = if (m != null) 1 + m.value.length else 2
                val e = minOf(i + n, s.length)
                return s.substring(i, e) to e
            }
            return s[i].toString() to i + 1
        }
        var d = 0
        var j = i
        while (j < s.length) {
            if (s[j] == '{') d++
            else if (s[j] == '}') {
                d--
                if (d == 0) return s.substring(i + 1, j) to j + 1
            }
            j++
        }
        return s.substring(i + 1) to s.length
    }

    private fun simple(t: String) = t.isNotEmpty() && simpleRe.matches(t)
    private fun paren(t: String) = if (simple(t)) t else "($t)"

    private fun script(c: String, map: Map<Char, Char>, mark: String): String =
        if (c.isNotEmpty() && c.all { it in map }) c.map { map[it]!! }.joinToString("") else "$mark($c)"

    private fun chem(t: String): String {
        val s = t.replace("<=>", "⇌").replace("->", "→")
        return subDigitsRe.replace(s) { m -> m.value.map { sub[it] ?: it }.joinToString("") }
    }

    private fun conv(s: String): String {
        val out = StringBuilder()
        var i = 0
        val n = s.length
        while (i < n) {
            val c = s[i]
            when {
                c == '\\' -> {
                    val m = if (i + 1 < n) cmdNameRe.find(s.substring(i + 1)) else null
                    if (m == null) {
                        val nx = if (i + 1 < n) s[i + 1] else ' '
                        out.append(
                            when (nx) {
                                '\\', ',', ';', ' ', ':' -> " "
                                '!' -> ""
                                else -> nx.toString()
                            }
                        )
                        i += 2
                    } else {
                        val name = m.value
                        i += 1 + name.length
                        when (name) {
                            "frac", "dfrac", "tfrac" -> {
                                val (a0, i1) = group(s, i); val (b0, i2) = group(s, i1); i = i2
                                out.append(paren(conv(a0))).append('/').append(paren(conv(b0)))
                            }
                            "sqrt" -> {
                                var root = ""
                                if (i < n && s[i] == '[') {
                                    val j = s.indexOf(']', i)
                                    if (j > i) { root = s.substring(i + 1, j).trim(); i = j + 1 }
                                }
                                val (a0, i1) = group(s, i); i = i1
                                val a = conv(a0)
                                out.append(if (root == "3") "∛" else if (root.isEmpty() || root == "2") "√" else "$root√").append(paren(a))
                            }
                            "vec", "overrightarrow" -> {
                                val (a0, i1) = group(s, i); i = i1
                                out.append(conv(a0)).append(VEC)
                            }
                            "overline", "bar" -> {
                                val (a0, i1) = group(s, i); i = i1
                                conv(a0).forEach { out.append(it).append(BAR) }
                            }
                            "hat", "widehat" -> {
                                val (a0, i1) = group(s, i); i = i1
                                out.append(conv(a0)).append(HAT)
                            }
                            "text", "mathrm", "mathbf", "textbf", "mathit", "boldsymbol", "operatorname", "mbox" -> {
                                val (a0, i1) = group(s, i); i = i1
                                out.append(conv(a0))
                            }
                            "ce" -> {
                                val (a0, i1) = group(s, i); i = i1
                                out.append(chem(a0))
                            }
                            "left", "right", "big", "Big", "displaystyle", "limits" -> {}
                            else -> out.append(sym[name] ?: name)
                        }
                    }
                }
                c == '^' || c == '_' -> {
                    val (a0, i1) = group(s, i + 1); i = i1
                    val a = conv(a0)
                    out.append(if (c == '^') script(a, sup, "^") else script(a, sub, "_"))
                }
                c == '{' || c == '}' -> i++
                c == '-' && i + 1 < n && isDigit(s[i + 1]) &&
                    (out.isEmpty() || !out[out.length - 1].isLetterOrDigit()) -> { out.append('−'); i++ }
                else -> { out.append(c); i++ }
            }
        }
        return out.toString()
    }
}
