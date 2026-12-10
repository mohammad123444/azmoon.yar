package com.example.quizapp

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// ذخیرهٔ موقتِ «شبیه‌سازی آزمون معلم» (PendingAi) و فهرست‌های انتخاب (PrefLists): JSON به‌جای رشتهٔ چسبیده با «|»
@RunWith(RobolectricTestRunner::class)
class PendingAiTest {
    private val expect = SpecExpect(listOf("واژه‌آموزی" to 8, "پایان درس" to 6), listOf("عین کتاب" to 5), 20, 10)
    private val counts = listOf(10, 2, 3, 4)

    @Test
    fun simRecordRoundTrip() {
        Chk.reset()
        val c = newCtx("pa-sim")
        check("nothing saved", PendingAi.simRecord(c, "کتاب") == null)
        PendingAi.saveSim(c, "کتاب", counts, expect)
        val r = PendingAi.simRecord(c, "کتاب")
        check("counts", r?.counts == counts)
        check("expect parts", r?.expect?.parts == expect.parts && r?.expect?.relations == expect.relations)
        check("expect style", r?.expect?.negPct == 20 && r?.expect?.allNonePct == 10)
        check("other book gets nothing", PendingAi.simRecord(c, "کتاب دیگر") == null)

        // ارسال تازه جای قبلی را می‌گیرد؛ بدون توزیع فقط تعداد می‌ماند
        PendingAi.saveSim(c, "کتاب", listOf(1, 1, 1, 1), null)
        val r2 = PendingAi.simRecord(c, "کتاب")
        check("replaced counts", r2?.counts == listOf(1, 1, 1, 1))
        check("replaced expect", r2?.expect == null)

        PendingAi.clearSim(c)
        check("cleared", PendingAi.simRecord(c, "کتاب") == null)
        Chk.assertNone()
    }

    @Test
    fun bookNamesWithSeparatorsWork() {
        Chk.reset()
        val c = newCtx("pa-pipe")
        // در قالب قدیمی «|» و «,» در نام کتاب فهرست را خراب می‌کرد
        for (name in listOf("کتاب|ویژه|۲", "علوم, هفتم", "a|b,c|d")) {
            PendingAi.saveSim(c, name, counts, expect)
            check("round trip $name", PendingAi.simRecord(c, name)?.counts == counts)
            check("not matching prefix of $name", PendingAi.simRecord(c, name.substringBefore("|")) == null || !name.contains("|"))
        }
        Chk.assertNone()
    }

    @Test
    fun expiresAfter48Hours() {
        Chk.reset()
        val c = newCtx("pa-expire")
        val now = System.currentTimeMillis()
        PendingAi.saveSim(c, "کتاب", counts, expect, now = now - 49L * 3600 * 1000)
        check("expired", PendingAi.simRecord(c, "کتاب") == null)
        PendingAi.saveSim(c, "کتاب", counts, expect, now = now - 47L * 3600 * 1000)
        check("still valid", PendingAi.simRecord(c, "کتاب") != null)
        Chk.assertNone()
    }

    @Test
    fun legacyPackedStringsStillRead() {
        Chk.reset()
        val c = newCtx("pa-legacy")
        val now = System.currentTimeMillis()
        c.getSharedPreferences("library", 0).edit()
            .putString("sim_expect", "10,2,3,4|کتاب|$now")
            .putString("sim_expect_dist", "کتاب|$now|${expect.toJson()}")
            .apply()
        val r = PendingAi.simRecord(c, "کتاب")
        check("legacy counts", r?.counts == counts)
        check("legacy expect", r?.expect?.parts == expect.parts)
        check("legacy other book", PendingAi.simRecord(c, "کتاب دیگر") == null)
        // ارسال تازه قالب قدیمی را پاک می‌کند
        PendingAi.saveSim(c, "کتاب", listOf(5, 0, 0, 0), null)
        val sp = c.getSharedPreferences("library", 0)
        check("legacy keys removed", sp.getString("sim_expect", null) == null && sp.getString("sim_expect_dist", null) == null)
        check("new value wins", PendingAi.simRecord(c, "کتاب")?.counts == listOf(5, 0, 0, 0))
        PendingAi.clearSim(c)
        Chk.assertNone()
    }

    @Test
    fun prefListsKeepItemsWithSeparators() {
        Chk.reset()
        val c = newCtx("pa-lists")
        val sp = c.getSharedPreferences("library", 0)
        check("absent", PrefLists.read(sp, "k2", "k1") == null)

        val items = listOf("بیشتر بدانیم", "فعالیت | گفت‌وگو", "الف,ب")
        sp.edit().putString("k2", PrefLists.json(items)).apply()
        check("json round trip", PrefLists.read(sp, "k2", "k1") == items)

        // قالب قدیمی فقط وقتی خوانده می‌شود که کلید تازه نیست
        sp.edit().remove("k2").putString("k1", "الف|ب||ج").apply()
        check("legacy read", PrefLists.read(sp, "k2", "k1") == listOf("الف", "ب", "ج"))
        sp.edit().putString("k1", "").apply()
        check("legacy empty is empty list, not absent", PrefLists.read(sp, "k2", "k1") == emptyList<String>())
        sp.edit().putString("k2", PrefLists.json(listOf("x"))).apply()
        check("new key wins", PrefLists.read(sp, "k2", "k1") == listOf("x"))
        sp.edit().putString("k2", "not json").apply()
        check("corrupt new key falls back to legacy", PrefLists.read(sp, "k2", "k1") == emptyList<String>())
        check("fallback order", PrefLists.read(sp, "none", "missing", "k1") == emptyList<String>())
        Chk.assertNone()
    }
}
