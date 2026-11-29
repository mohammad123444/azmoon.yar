package com.example.quizapp

var p24 = 0; var f24 = 0
fun c24(name: String, ok: Boolean) { if (ok) p24++ else { f24++; println("FAIL: $name") } }

fun main() {
    // --- تشخیص گزینه
    val s1 = OptionParser.split("پایتخت ایران کجاست؟\nالف) تبریز\nب) تهران\nج) شیراز\nد) اصفهان")
    c24("persian letters", s1 != null && s1.stem == "پایتخت ایران کجاست؟" && s1.options == listOf("تبریز", "تهران", "شیراز", "اصفهان"))
    val s2 = OptionParser.split("2+2 چند است؟ A) 3 B) 4 C) 5 D) 6")
    c24("inline latin", s2 != null && s2.options == listOf("3", "4", "5", "6"))
    val s3 = OptionParser.split("سوال؟\n۱) یک\n۲) دو\n۳) سه\n۴) چهار")
    c24("digits (persian numerals)", s3 != null && s3.options.size == 4 && s3.options[1] == "دو")
    c24("written has no options", OptionParser.split("چرا آسمان آبی است؟ توضیح دهید.") == null)
    c24("two subparts is not test", OptionParser.split("الف) اول را بنویسید ب) دوم را بنویسید") == null)
    c24("only 3 options is not test", OptionParser.split("سوال؟\nالف) 1\nب) 2\nج) 3") == null)
    // --- پاسخ
    val o = listOf("تبریز", "تهران", "شیراز", "اصفهان")
    c24("ans letter", OptionParser.answerIndex("ب", o) == 1)
    c24("ans letter paren text", OptionParser.answerIndex("ج) شیراز", o) == 2)
    c24("ans digit", OptionParser.answerIndex("۴", o) == 3)
    c24("ans latin", OptionParser.answerIndex("A", o) == 0)
    c24("ans by text", OptionParser.answerIndex("تهران", o) == 1)
    c24("ans word دو not a label", OptionParser.answerIndex("دو", o) == null)
    // --- ساخت
    val b = OptionParser.build("سوال؟\nالف) x\nب) y\nج) z\nد) w", "ج")
    c24("build test", b.isTest && b.correct == 2 && b.answer == "z" && b.stem == "سوال؟")
    val w = OptionParser.build("چرا؟", "چون...")
    c24("build written", !w.isTest && w.answer == "چون..." && !w.unresolved)
    val u = OptionParser.build("سوال؟\nالف) x\nب) y\nج) z\nد) w", "نمی‌دانم")
    c24("build unresolved", !u.isTest && u.unresolved && u.stem.contains("الف)"))
    // --- جداکردن شماره‌دار با گزینه‌های «1) 2) 3) 4)» (سوال ۱ نباید به چند سوال بشکند)
    val txt = "1. سوال اول؟\n1) الف\n2) ب\n3) ج\n4) د\n2. سوال دوم؟\n1) الف\n2) ب\n3) ج\n4) د"
    val items = QuestionParser.parseItems(txt)
    c24("numbered with numeric options", items.size == 2 && items[0].number == 1 && items[1].number == 2)
    val ans = QuestionParser.parseItems("1. ب\n2. ج", compact = true)
    c24("answers still split", ans.size == 2 && ans[1].text == "ج")
    // --- رفت‌وبرگشت ویرایشگر
    val q = Question("سوال؟", "y", 1L, "", listOf("x", "y", "z", "w"), 1)
    c24("editor roundtrip", OptionParser.build(OptionParser.editorQuestionText(q), OptionParser.editorAnswerText(q)).let { it.isTest && it.correct == 1 && it.stem == "سوال؟" })
    // --- بخش‌های Gemini
    val sec = OptionParser.splitSections("=== سوالات ===\n1. الف؟\n2. ب؟\n=== پاسخ‌ها ===\n1. x\n2. y\n=== تحلیل ===\n1. چون")
    c24("sections", sec != null && sec.first.startsWith("1.") && sec.second.contains("2. y") && sec.third.contains("چون"))
    c24("no sections", OptionParser.splitSections("فقط یک متن") == null)
    println("passed=$p24 failed=$f24")
}
