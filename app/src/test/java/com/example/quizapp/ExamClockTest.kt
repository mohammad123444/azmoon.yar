package com.example.quizapp

import org.junit.Test

// ساعتِ آزمون: با عقب‌کشیدنِ ساعتِ گوشی زمان برنمی‌گردد
class ExamClockTest {
    @Test
    fun clockNeverGoesBack() {
        Chk.reset()
        var wall = 1_000_000L
        var mono = 5_000L
        val c = ExamClock(wall = { wall }, mono = { mono })
        check("first", c.now() == 1_000_000L)

        // ۱۰ ثانیه واقعی می‌گذرد و ساعت دیوار هم همان‌قدر جلو می‌رود
        wall += 10_000; mono += 10_000
        check("normal", c.now() == 1_010_000L)

        // دانش‌آموز ساعت را یک ساعت عقب می‌برد؛ ۵ ثانیهٔ واقعی می‌گذرد
        wall -= 3_600_000; mono += 5_000
        check("rollback ignored", c.now() == 1_015_000L)

        // جلو بردنِ ساعت دیوار پذیرفته می‌شود (فقط وقتِ خودش را کم می‌کند)
        wall = 2_000_000; mono += 1_000
        check("forward ok", c.now() == 2_000_000L)
        Chk.assertNone()
    }

    @Test
    fun floorBlocksRollbackBetweenSessions() {
        Chk.reset()
        // آزمونِ نیمه‌تمام در لحظهٔ ۵٬۰۰۰٬۰۰۰ ذخیره شده؛ ساعت گوشی حالا ۴٬۰۰۰٬۰۰۰ است
        val c = ExamClock(floor = 5_000_000L, wall = { 4_000_000L }, mono = { 1L })
        check("floor wins", c.now() == 5_000_000L)
        Chk.assertNone()
    }
}
