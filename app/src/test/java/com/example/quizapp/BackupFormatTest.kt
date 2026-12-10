package com.example.quizapp

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

// برگهٔ مشخصات پشتیبان: نسخه، چک‌سام، تعداد فایل، سقف حجم، و سازگاری با پشتیبان قدیمی (بدون manifest)

private fun reason(block: () -> Unit): BackupException.Reason? =
    try { block(); null } catch (e: BackupException) { e.reason }

/** zip پشتیبان را بازنویسی می‌کند؛ edit برای هر ورودی (نام، بایت) بایت تازه یا null (= حذف ورودی) برمی‌گرداند */
private fun rewrite(src: ByteArray, edit: (String, ByteArray) -> ByteArray?): ByteArray {
    val out = ByteArrayOutputStream()
    ZipOutputStream(out).use { zo ->
        ZipInputStream(ByteArrayInputStream(src)).use { zi ->
            var e = zi.nextEntry
            while (e != null) {
                val bytes = zi.readBytes()
                val nb = edit(e.name, bytes)
                if (nb != null) { zo.putNextEntry(ZipEntry(e.name)); zo.write(nb); zo.closeEntry() }
                e = zi.nextEntry
            }
        }
    }
    return out.toByteArray()
}

// نسخهٔ JUnit از tools/jvm-tests/T27.kt
@RunWith(RobolectricTestRunner::class)
class BackupFormatTest {
    @Test
    fun allChecks() {
        Chk.reset()
    // ۱) تابع‌های خالص
    val shas = mapOf("backup.json" to BackupManifest.sha256("a".toByteArray()), "extras.json" to BackupManifest.sha256("b".toByteArray()))
    val m = BackupManifest.build(shas, 3, 1L)
    check("verify ok", reason { BackupManifest.verify(m, shas, 3) } == null)
    check("sha differs", reason { BackupManifest.verify(m, shas + ("extras.json" to "x"), 3) } == BackupException.Reason.CORRUPT)
    check("sha missing", reason { BackupManifest.verify(m, shas - "extras.json", 3) } == BackupException.Reason.CORRUPT)
    check("file count differs", reason { BackupManifest.verify(m, shas, 2) } == BackupException.Reason.CORRUPT)
    check("newer format", reason { BackupManifest.verify("{\"ver\":${BackupManifest.FORMAT + 1}}", emptyMap(), 0) } == BackupException.Reason.NEWER)
    check("garbage manifest", reason { BackupManifest.verify("###", emptyMap(), 0) } == BackupException.Reason.CORRUPT)
    check("messages", BackupException.Reason.values().all { BackupException(it).userMessage().isNotBlank() })

    // ۲) پشتیبان واقعی
    val a = Exam("آزمون الف", mcq3(3, true), chapter = "فصل ۱", id = "ea")
    val books = listOf(Book("کتاب", listOf(a), listOf("فصل ۱")))
    val src = newCtx("t27a")
    val bo = ByteArrayOutputStream()
    ExamPackage.writeBackup(src, books, bo)
    val good = bo.toByteArray()

    val names = ArrayList<String>()
    ZipInputStream(ByteArrayInputStream(good)).use { z -> var e = z.nextEntry; while (e != null) { names.add(e.name); e = z.nextEntry } }
    check("backup.json first (old readers)", names.first() == "backup.json")
    check("manifest last", names.last() == "manifest.json")

    val dst = newCtx("t27b")
    check("good reads", ExamPackage.readBackup(dst, ByteArrayInputStream(good))?.get(0)?.exams?.size == 1)

    val tampered = rewrite(good) { n, b -> if (n == "backup.json") String(b, Charsets.UTF_8).replace("آزمون الف", "آزمون ب").toByteArray() else b }
    check("tampered rejected", reason { ExamPackage.readBackup(dst, ByteArrayInputStream(tampered)) } == BackupException.Reason.CORRUPT)

    val noExtras = rewrite(good) { n, b -> if (n == "extras.json") null else b }
    check("missing extras rejected", reason { ExamPackage.readBackup(dst, ByteArrayInputStream(noExtras)) } == BackupException.Reason.CORRUPT)

    val newer = rewrite(good) { n, b -> if (n == "manifest.json") "{\"ver\":${BackupManifest.FORMAT + 1}}".toByteArray() else b }
    check("newer rejected", reason { ExamPackage.readBackup(dst, ByteArrayInputStream(newer)) } == BackupException.Reason.NEWER)

    val legacy = rewrite(good) { n, b -> if (n == "manifest.json") null else b }
    check("legacy (no manifest) accepted", ExamPackage.readBackup(dst, ByteArrayInputStream(legacy))?.get(0)?.exams?.size == 1)

    // فهرست مرکزی zip بعد از همهٔ ورودی‌هاست و خواندن جریانی آن را نمی‌خواند؛ پس باید تا داخل دادهٔ برگهٔ مشخصات (آخرین ورودی) کوتاه شود
    val eocd = good.size - 22
    val cdOff = (good[eocd + 16].toInt() and 0xff) or ((good[eocd + 17].toInt() and 0xff) shl 8) or ((good[eocd + 18].toInt() and 0xff) shl 16) or ((good[eocd + 19].toInt() and 0xff) shl 24)
    val truncated = good.copyOf(cdOff - 40)
    val tr = try { ExamPackage.readBackup(dst, ByteArrayInputStream(truncated)); "ok" } catch (e: Exception) { "error" }
    check("truncated zip does not read as ok", tr == "error")

    // ۳) سقف حجم: ورودی json بزرگ‌تر از سقف رد می‌شود
    val big = ByteArrayOutputStream()
    ZipOutputStream(big).use { zo ->
        zo.putNextEntry(ZipEntry("backup.json"))
        val chunk = ByteArray(1024 * 1024)
        repeat((BackupManifest.MAX_JSON_BYTES / chunk.size + 1).toInt()) { zo.write(chunk) }
        zo.closeEntry()
    }
    check("oversize rejected", reason { ExamPackage.readBackup(dst, ByteArrayInputStream(big.toByteArray())) } == BackupException.Reason.TOO_BIG)

        Chk.assertNone()
    }
}
