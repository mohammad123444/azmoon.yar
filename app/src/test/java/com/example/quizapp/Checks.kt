package com.example.quizapp

import org.junit.Assert.assertTrue

/** جمع‌کنندهٔ بررسی‌ها: همهٔ بررسی‌های ناموفق با هم گزارش می‌شوند (نه فقط اولی) */
object Chk {
    val failed = ArrayList<String>()
    fun reset() = failed.clear()
    fun assertNone() = assertTrue("بررسی‌های ناموفق (${failed.size}): $failed", failed.isEmpty())
}

fun check(name: String, ok: Boolean) { if (!ok) Chk.failed.add(name) }
