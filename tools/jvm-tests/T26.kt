package com.example.quizapp

import java.io.ByteArrayOutputStream
import java.io.File

// پشتیبان یکپارچه: هر مجموعهٔ DocDb باید در BackupSections باشد یا با دلیل کنار گذاشته شده باشد؛ رفت‌وبرگشت نتیجه‌ها
// استفاده: T26 <مسیر app/src/main/java/com/example/quizapp>
fun main(args: Array<String>) {
    // ۱) هیچ مجموعه‌ای فراموش نشده باشد (وارسی از روی سورس)
    if (args.isNotEmpty()) {
        val rx = Regex("DocDb\\.Coll\\(\"([^\"]+)\"")
        val names = File(args[0]).walkTopDown().filter { it.extension == "kt" }
            .flatMap { rx.findAll(it.readText()).map { m -> m.groupValues[1] } }.toSet()
        val covered = BackupSections.sections.mapNotNull { it.docColl }.toSet() + BackupSections.BOOKS_COLL + BackupSections.excluded.keys
        check("collections found", names.size >= 6)
        check("no forgotten collection: ${names - covered}", (names - covered).isEmpty())
        check("no stale registry entry", (covered - names).isEmpty())
    }
    check("unique keys", BackupSections.sections.map { it.key }.toSet().size == BackupSections.sections.size)

    // ۲) نتیجه‌ها: رفت‌وبرگشت و ادغام
    val a = Exam("آزمون الف", mcq3(3, true), chapter = "فصل ۱", id = "ea")
    val src = TestCtx(tmpDir("t26a"))
    ResultStore.add(src, res(a, "علی", 1000L, true))
    ResultStore.add(src, res(a, "رضا", 2000L, true))
    val id1 = ResultStore.loadAll(src).first { it.result.studentName == "علی" }.result.id
    ResultStore.setScore(src, id1, 17.5)

    val dst = TestCtx(tmpDir("t26b"))
    ResultStore.add(dst, res(a, "مینا", 3000L, true))
    val bo = ByteArrayOutputStream()
    ExamPackage.writeBackup(src, listOf(Book("کتاب", listOf(a), listOf("فصل ۱"))), bo)
    val u = dst.put("b.zip", bo.toByteArray())
    check("backup readable", ExamPackage.readIncomingFromUri(dst, u)?.backup != null)
    ExamPackage.readBackup(dst, dst.resolver.openInputStream(u)!!)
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

    println("passed=$passes failed=$failures")
    if (failures > 0) System.exit(1)
}
