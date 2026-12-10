package com.example.quizapp

import android.os.SystemClock

/**
 * ساعتِ آزمون که با عقب‌کشیدنِ ساعت گوشی عقب نمی‌رود.
 * هر بار [now] می‌گوید: بزرگ‌ترِ «ساعت دیوار» و «آخرین زمان + مدتِ سپری‌شده روی ساعت یکنواخت (elapsedRealtime)».
 * پس اگر دانش‌آموز ساعت را عقب ببرد، شمارش‌معکوس ادامه می‌یابد؛ جلو بردنِ ساعت فقط وقتِ خودش را کم می‌کند.
 * [floor]: کمترین زمانِ مجاز (مثلاً آخرین زمانِ ذخیرهٔ آزمونِ نیمه‌تمام) تا با عقب‌کشیدنِ ساعتِ بین دو بار ورود هم زمان برنگردد.
 */
class ExamClock(
    private val floor: Long = 0L,
    private val wall: () -> Long = { System.currentTimeMillis() },
    private val mono: () -> Long = { SystemClock.elapsedRealtime() }
) {
    private var started = false
    private var lastNow = 0L
    private var lastMono = 0L

    fun now(): Long {
        val w = wall()
        val m = mono()
        val v = if (!started) maxOf(w, floor) else maxOf(w, lastNow + (m - lastMono).coerceAtLeast(0L))
        started = true
        lastNow = v
        lastMono = m
        return v
    }
}
