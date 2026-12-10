package com.example.quizapp

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.io.ByteArrayOutputStream
import java.io.File

// پشتیبان یکپارچه: هر مجموعهٔ DocDb باید در BackupSections باشد یا با دلیل کنار گذاشته شده باشد؛ رفت‌وبرگشت نتیجه‌ها
// استفاده: T26 <مسیر app/src/main/java/com/example/quizapp>

// نسخهٔ JUnit از tools/jvm-tests/T26.kt
@RunWith(RobolectricTestRunner::class)
class BackupIntegrationTest {
    @Test
    fun allChecks() {
        Chk.reset()
    // ۱) هیچ مجموعه‌ای فراموش نشده باشد (وارسی از روی سورس)
    run {
        val rx = Regex("DocDb\\.Coll\\(\"([^\"]+)\"")
        val names = File("src/main/java/com/example/quizapp").walkTopDown().filter { it.extension == "kt" }
            .flatMap { rx.findAll(it.readText()).map { m -> m.groupValues[1] } }.toSet()
        val covered = BackupSections.sections.mapNotNull { it.docColl }.toSet() + BackupSections.BOOKS_COLL + BackupSections.excluded.keys
        check("collections found", names.size >= 6)
        check("no forgotten collection: ${names - covered}", (names - covered).isEmpty())
        check("no stale registry entry", (covered - names).isEmpty())
    }
    check("unique keys", BackupSections.sections.map { it.key }.toSet().size == BackupSections.sections.size)

    // ۲) نتیجه‌ها: رفت‌وبرگشت و ادغام
    val a = Exam("آزمون الف", mcq3(3, true), chapter = "فصل ۱", id = "ea")
    val src = newCtx("t26a")
    ResultStore.add(src, res(a, "علی", 1000L, true))
    ResultStore.add(src, res(a, "رضا", 2000L, true))
    val id1 = ResultStore.loadAll(src).first { it.result.studentName == "علی" }.result.id
    ResultStore.setScore(src, id1, 17.5)

    val dst = newCtx("t26b")
    ResultStore.add(dst, res(a, "مینا", 3000L, true))
    val bo = ByteArrayOutputStream()
    ExamPackage.writeBackup(src, listOf(Book("کتاب", listOf(a), listOf("فصل ۱"))), bo)
    val u = dst.put("b.zip", bo.toByteArray())
    check("receive screen rejects backup zip", ExamPackage.readIncomingFromUri(dst, u) == null)
    check("backup readable", ExamPackage.readBackup(dst, dst.resolver.openInputStream(u)!!) != null)
    ExamPackage.applyPendingExtras(dst)
    val got = ResultStore.loadAll(dst)
    check("results merged", got.size == 3 && got.any { it.result.studentName == "مینا" })
    check("manual score kept", got.firstOrNull { it.result.id == id1 }?.scoreOverride == 17.5)

    // ادغام دوباره تکراری نمی‌سازد و نمرهٔ فعلی را عوض نمی‌کند
    ResultStore.setScore(dst, id1, 12.0)
    ResultStore.importRaw(dst, ResultStore.exportRaw(src))
    check("import idempotent", ResultStore.loadAll(dst).size == 3 && ResultStore.get(dst, id1)?.scoreOverride == 12.0)
    ResultStore.importRaw(dst, "not json")
    check("bad raw ignored", ResultStore.loadAll(dst).size == 3)

    // بخش خراب مانع بقیه نمی‌شود؛ پشتیبان قدیمی (بدون results) خوانده می‌شود
    check("old backup without results", BackupSections.importAll(dst, "{\"wrong\":\"[]\"}") == 0)
    check("garbage extras", BackupSections.importAll(dst, "###") == BackupSections.sections.size)

    // ۳) نسخهٔ ایمنی: ساخت، تازه‌ترین، نگه‌داشتن فقط دو نسخه، و خوانده‌شدن دوباره
    val sc = newCtx("t26c")
    val bk = listOf(Book("کتاب", listOf(a), listOf("فصل ۱")))
    check("no safety copy yet", SafetyCopy.latest(sc) == null)
    check("safety 1", SafetyCopy.create(sc, bk, 1000L))
    check("safety 2", SafetyCopy.create(sc, bk, 2000L))
    check("safety 3", SafetyCopy.create(sc, bk, 3000L))
    check("latest is newest", SafetyCopy.latest(sc)?.let { SafetyCopy.time(it) } == 3000L)
    check("only two kept", File(sc.filesDir, "before-restore").listFiles()!!.count { it.name.endsWith(".zip") } == 2)
    val back = SafetyCopy.latest(sc)!!.inputStream().use { ExamPackage.readBackup(sc, it) }
    check("safety readable", back != null && back[0].exams.size == 1)

    // ۴) برگرداندنِ نتیجهٔ حذف‌شده با نمره
    val rc = newCtx("t26d")
    ResultStore.add(rc, res(a, "علی", 1000L, true))
    val rid = ResultStore.loadAll(rc)[0].result.id
    ResultStore.setScore(rc, rid, 15.0)
    val kept = ResultStore.get(rc, rid)!!
    ResultStore.remove(rc, rid)
    check("removed", ResultStore.loadAll(rc).isEmpty())
    ResultStore.restore(rc, kept)
    ResultStore.restore(rc, kept)
    check("restored once with score", ResultStore.loadAll(rc).size == 1 && ResultStore.get(rc, rid)?.scoreOverride == 15.0)

    // ۵) متن روزهای پشتیبان
    val day = 24L * 3600 * 1000
    val now = 100 * day
    check("never", BackupTarget.daysSince(0L, now) == null && BackupTarget.agoText(0L, now) == "هرگز" && BackupTarget.isStale(0L, now))
    check("today", BackupTarget.agoText(now - 3600_000L, now) == "امروز" && !BackupTarget.isStale(now - 3600_000L, now))
    check("yesterday", BackupTarget.agoText(now - day - 1000L, now) == "دیروز")
    check("5 days fa", BackupTarget.agoText(now - 5 * day, now) == "۵ روز پیش")
    check("stale at 14", !BackupTarget.isStale(now - 13 * day, now) && BackupTarget.isStale(now - 14 * day, now))

        Chk.assertNone()
    }
}
