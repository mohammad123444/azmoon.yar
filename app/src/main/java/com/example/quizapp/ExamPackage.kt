package com.example.quizapp

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * ارسال آزمون‌های فایل‌دار و پشتیبان‌گیری به‌صورت یک فایل zip (شامل JSON + فایل‌های PDF و عکس).
 * فایل‌ها هنگام خواندن با نام تازه داخل برنامه ذخیره می‌شوند.
 */
object ExamPackage {
    private const val EXAM_ENTRY = "exam.json"
    private const val BACKUP_ENTRY = "backup.json"
    private const val EXTRAS_ENTRY = "extras.json"

    /** مرور درس‌ها و اشتباهاتِ آخرین فایل پشتیبانِ خوانده‌شده؛ فقط بعد از تأیید بازیابی اعمال می‌شود */
    @Volatile private var pendingExtras: String? = null
    /** شناسه ← نام کتاب‌های همان پشتیبان؛ برای وصل‌کردن مرور درس‌ها و اشتباهاتِ پشتیبان به کتابِ هم‌نامِ فعلی */
    @Volatile private var pendingBookNames: Map<String, String> = emptyMap()

    fun applyPendingExtras(context: Context) {
        val raw = pendingExtras ?: return
        pendingExtras = null
        BookIds.incomingNames = pendingBookNames
        try {
            BackupSections.importAll(context, raw)
        } finally {
            BookIds.incomingNames = emptyMap()
            pendingBookNames = emptyMap()
        }
    }
    private const val FILES = "files/"
    private val allowedExt = setOf("pdf", "png", "jpg", "jpeg", "webp")

    // ---------- نوشتن ----------

    private fun addFile(context: Context, zip: ZipOutputStream, name: String): Boolean {
        val f = ExamFiles.file(context, name)
        if (!f.exists()) return false
        zip.putNextEntry(ZipEntry(FILES + name))
        f.inputStream().use { it.copyTo(zip) }
        zip.closeEntry()
        return true
    }

    private fun examJson(bookName: String, exam: Exam): String =
        ExamCodec.toWire(bookName, exam, ExamCodec.WIRE_ZIP, withFiles = true).toString()

    fun writeExam(context: Context, bookName: String, exam: Exam, out: OutputStream) {
        ZipOutputStream(BufferedOutputStream(out)).use { zip ->
            zip.setLevel(1)
            zip.putNextEntry(ZipEntry(EXAM_ENTRY))
            zip.write(examJson(bookName, exam).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            (exam.questionFiles + exam.answerFiles).distinct().forEach { addFile(context, zip, it) }
        }
    }

    fun writeBackup(context: Context, books: List<Book>, out: OutputStream) {
        ZipOutputStream(BufferedOutputStream(out)).use { zip ->
            zip.setLevel(1)
            val backupBytes = ExamStore.toBackupJson(books).toByteArray(Charsets.UTF_8)
            zip.putNextEntry(ZipEntry(BACKUP_ENTRY))
            zip.write(backupBytes)
            zip.closeEntry()
            // همهٔ بخش‌های ثبت‌شده در BackupSections (مرور درس‌ها، اشتباهات، دفتر نمرات، ارسال‌ها، نتیجه‌ها)
            val extrasBytes = BackupSections.exportAll(context).toString().toByteArray(Charsets.UTF_8)
            zip.putNextEntry(ZipEntry(EXTRAS_ENTRY))
            zip.write(extrasBytes)
            zip.closeEntry()
            var fileCount = 0
            ExamFiles.referenced(books).forEach { if (addFile(context, zip, it)) fileCount++ }
            // برگهٔ مشخصات آخر از همه می‌آید (خوانندهٔ قدیمی آن را نادیده می‌گیرد)
            val manifest = BackupManifest.build(
                mapOf(
                    BACKUP_ENTRY to BackupManifest.sha256(backupBytes),
                    EXTRAS_ENTRY to BackupManifest.sha256(extrasBytes)
                ),
                fileCount, System.currentTimeMillis()
            )
            zip.putNextEntry(ZipEntry(BackupManifest.ENTRY))
            zip.write(manifest.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
    }

    // ---------- خواندن ----------

    private class ZipContent(val json: String, val nameMap: Map<String, String>, val extras: String? = null)

    /** فایل‌هایی که هنگام خواندنِ یک فایل ناقص یا نامعتبر کپی شده‌اند پاک می‌شوند تا چیزی در برنامه نماند */
    private fun deleteExtracted(context: Context, names: Collection<String>) {
        names.forEach { try { ExamFiles.file(context, it).delete() } catch (e: Exception) { /* نادیده گرفته می‌شود */ } }
    }

    private class Budget {
        var total = 0L
        var entries = 0
        fun add(n: Long) {
            total += n
            if (total > BackupManifest.MAX_TOTAL_BYTES) throw BackupException(BackupException.Reason.TOO_BIG)
        }
    }

    private fun readLimited(input: InputStream, max: Long, budget: Budget): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var size = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            size += n
            budget.add(n.toLong())
            if (size > max) throw BackupException(BackupException.Reason.TOO_BIG)
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun copyLimited(input: InputStream, output: OutputStream, max: Long, budget: Budget) {
        val buf = ByteArray(8192)
        var size = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            size += n
            budget.add(n.toLong())
            if (size > max) throw BackupException(BackupException.Reason.TOO_BIG)
            output.write(buf, 0, n)
        }
    }

    /**
     * zip را می‌خواند. برای پشتیبان، برگهٔ مشخصات (نسخه، چک‌سام، تعداد فایل) هم سنجیده می‌شود و
     * فایل خراب یا نسخهٔ جدیدتر [BackupException] می‌اندازد؛ فایل‌های نیمه‌خوانده پاک می‌شوند.
     */
    private fun readZip(context: Context, input: InputStream, jsonEntry: String): ZipContent? {
        val map = HashMap<String, String>()
        var json: String? = null
        var extras: String? = null
        var manifest: String? = null
        val shas = HashMap<String, String>()
        var fileEntries = 0
        val budget = Budget()
        try {
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (++budget.entries > BackupManifest.MAX_ENTRIES) throw BackupException(BackupException.Reason.TOO_BIG)
                    val entryName = entry.name
                    if (entryName == jsonEntry) {
                        val bytes = readLimited(zip, BackupManifest.MAX_JSON_BYTES, budget)
                        shas[entryName] = BackupManifest.sha256(bytes)
                        json = bytes.toString(Charsets.UTF_8)
                    } else if (entryName == EXTRAS_ENTRY) {
                        val bytes = readLimited(zip, BackupManifest.MAX_JSON_BYTES, budget)
                        shas[entryName] = BackupManifest.sha256(bytes)
                        extras = bytes.toString(Charsets.UTF_8)
                    } else if (entryName == BackupManifest.ENTRY) {
                        manifest = readLimited(zip, BackupManifest.MAX_JSON_BYTES, budget).toString(Charsets.UTF_8)
                    } else if (entryName.startsWith(FILES) && !entry.isDirectory) {
                        fileEntries++
                        val old = entryName.removePrefix(FILES).substringAfterLast('/')
                        val ext = old.substringAfterLast('.', "").lowercase()
                        if (ext in allowedExt) {
                            val newName = ExamFiles.newName(if (ext == "jpeg") "jpg" else ext)
                            map[old] = newName
                            ExamFiles.file(context, newName).outputStream().use {
                                copyLimited(zip, it, BackupManifest.MAX_FILE_BYTES, budget)
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            val m = manifest
            if (jsonEntry == BACKUP_ENTRY && m != null) BackupManifest.verify(m, shas, fileEntries)
        } catch (e: Exception) {
            deleteExtracted(context, map.values)
            throw e
        }
        val j = json
        if (j == null) {
            deleteExtracted(context, map.values)
            return null
        }
        return ZipContent(j, map, extras)
    }

    private fun strings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) list.add(arr.getString(i))
        return list
    }

    fun readExam(context: Context, input: InputStream): SharedExam? {
        val content = readZip(context, input, EXAM_ENTRY) ?: return null
        val result: SharedExam? = try {
            ExamCodec.fromWire(JSONObject(content.json), allowSealed = false) { content.nameMap[it] }
                ?.let { SharedExam(it.book, it.exam) }
        } catch (e: Exception) {
            null
        }
        if (result == null) deleteExtracted(context, content.nameMap.values)
        return result
    }

    private fun isZip(input: BufferedInputStream): Boolean {
        input.mark(8)
        val head = ByteArray(2)
        val n = input.read(head)
        input.reset()
        return n == 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()
    }

    /** فایل پشتیبان: zip (جدید) یا JSON (قدیمی) */
    fun readBackup(context: Context, input: InputStream): List<Book>? {
        val buffered = BufferedInputStream(input)
        if (!isZip(buffered)) {
            return ExamStore.fromBackupJson(buffered.readBytes().toString(Charsets.UTF_8))
        }
        val content = readZip(context, buffered, BACKUP_ENTRY) ?: return null
        val books = ExamStore.fromBackupJson(content.json)
        pendingExtras = content.extras
        pendingBookNames = books?.associate { it.id to it.name }.orEmpty()
        if (books == null) {
            deleteExtracted(context, content.nameMap.values)
            return null
        }
        return books.map { b ->
            b.copy(
                exams = b.exams.map { e ->
                    e.copy(
                        questionFiles = e.questionFiles.mapNotNull { content.nameMap[it] },
                        answerFiles = e.answerFiles.mapNotNull { content.nameMap[it] }
                    )
                }
            )
        }
    }

    /** نتیجهٔ خواندن فایلِ رسیده: یا یک آزمون است یا یک فایل پشتیبان کامل */
    class Incoming(val exam: SharedExam? = null, val backup: List<Book>? = null, val pdf: Boolean = false)

    /** نام اولین فایل داخل zip (برای تشخیص آزمون یا پشتیبان)؛ اگر zip نباشد null */
    private fun firstEntryName(context: Context, uri: Uri): String? {
        val raw = context.contentResolver.openInputStream(uri) ?: return null
        return BufferedInputStream(raw).use { b ->
            if (!isZip(b)) null else ZipInputStream(b).nextEntry?.name
        }
    }

    /** فایلی که از بیرون رسیده یا انتخاب شده: فقط فایل آزمونِ json پذیرفته می‌شود؛ وگرنه null */
    fun readIncomingFromUri(context: Context, uri: Uri): Incoming? {
        val text = try {
            context.contentResolver.openInputStream(uri)?.use { ins ->
                val b = BufferedInputStream(ins)
                if (isZip(b)) null else b.readBytes().toString(Charsets.UTF_8)
            }
        } catch (e: Exception) {
            null
        } ?: return null
        val exam = ExamText.fromShareText(text) ?: return null
        return Incoming(exam = exam)
    }

    /** آزمونِ ارسالی (zip، JSON یا متن) را از یک فایل می‌خواند */
    fun readSharedFromUri(context: Context, uri: Uri): SharedExam? {
        val raw = context.contentResolver.openInputStream(uri) ?: return null
        val buffered = BufferedInputStream(raw)
        return buffered.use { ins ->
            if (isZip(ins)) readExam(context, ins)
            else ExamText.fromShareText(ins.readBytes().toString(Charsets.UTF_8))
        }
    }
}
