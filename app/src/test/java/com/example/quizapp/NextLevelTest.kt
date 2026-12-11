package com.example.quizapp

import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// بازخورد بعد از آزمون: پیشنهاد از روی نمره، ذخیره و برداشتن، و بندِ سختی در پیام هوش مصنوعی
// کامپایل با: NextLevel.kt ExamPrompts.kt TeacherSpec.kt SpecCompare.kt + Checks.kt + stubs

@RunWith(RobolectricTestRunner::class)
class NextLevelTest {
    @Test
    fun allChecks() {
        Chk.reset()

        check("suggest harder at 85", NextLevelStore.suggest(85) == NextLevel.HARDER && NextLevelStore.suggest(100) == NextLevel.HARDER)
        check("suggest similar in middle", NextLevelStore.suggest(84) == NextLevel.SIMILAR && NextLevelStore.suggest(50) == NextLevel.SIMILAR)
        check("suggest easier below 50", NextLevelStore.suggest(49) == NextLevel.EASIER && NextLevelStore.suggest(0) == NextLevel.EASIER)

        check("of unknown = null", NextLevel.of("x") == null && NextLevel.of(null) == null && NextLevel.of("HARDER") == NextLevel.HARDER)

        check("key is stable and distinct", NextLevelStore.key("ریاضی هفتم") == NextLevelStore.key("ریاضی هفتم") &&
            NextLevelStore.key("ریاضی هفتم") != NextLevelStore.key("فارسی هفتم"))

        // ذخیره و برداشتن (برای هر کتاب جدا)
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        NextLevelStore.set(ctx, "کتاب الف", NextLevel.HARDER)
        NextLevelStore.set(ctx, "کتاب ب", NextLevel.EASIER)
        check("saved per book", NextLevelStore.get(ctx, "کتاب الف") == NextLevel.HARDER && NextLevelStore.get(ctx, "کتاب ب") == NextLevel.EASIER)
        NextLevelStore.set(ctx, "کتاب الف", null)
        check("cleared", NextLevelStore.get(ctx, "کتاب الف") == null && NextLevelStore.get(ctx, "کتاب ب") == NextLevel.EASIER)

        // بند در پیام
        check("no level = no rule", NextLevelStore.rule(null, false) == null)
        check("harder rule text", NextLevelStore.rule(NextLevel.HARDER, false)!!.contains("سخت‌تر از آزمون قبلی"))
        check("teacher spec adds tail", NextLevelStore.rule(NextLevel.EASIER, true)!!.contains("مشخصات آزمون معلم") &&
            !NextLevelStore.rule(NextLevel.EASIER, false)!!.contains("مشخصات آزمون معلم"))

        val none = ExamPrompts.build(test = 5, essay = 0, answers = false, analysis = false, summary = false)
        val hard = ExamPrompts.build(test = 5, essay = 0, answers = false, analysis = false, summary = false, level = NextLevel.HARDER)
        check("prompt without level has no rule", !none.contains("سختی نسبت به آزمون قبلی"))
        check("prompt with level has rule", hard.contains("سختی نسبت به آزمون قبلی") && hard.length > none.length)
        check("rule is before numbering rule", hard.indexOf("سختی نسبت به آزمون قبلی") in 0 until hard.indexOf("شماره‌گذاری کن"))
        val sum = ExamPrompts.build(test = 5, essay = 0, answers = false, analysis = false, summary = true, level = NextLevel.HARDER)
        check("summary ignores level", !sum.contains("سختی نسبت به آزمون قبلی"))

        Chk.assertNone()
    }
}
