package com.example.quizapp.screens

import android.content.Context
import android.widget.Toast
import com.example.quizapp.Exam
import com.example.quizapp.ExamPackage
import com.example.quizapp.ExamText
import com.example.quizapp.GradeStore
import com.example.quizapp.SentLogic
import com.example.quizapp.SentStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * ارسال سریع از منوی آزمون: فایل آزمون (JSON؛ برای آزمون فایل‌دار zip) بدون هیچ پنجره‌ای ساخته و مستقیم
 * به منوی اشتراک‌گذاری (پیام‌رسان‌ها) داده می‌شود. «با پاسخ» ارسال می‌شود؛ برای «بدون پاسخ» و نمره‌دهی از دکمهٔ ارسالِ کارت استفاده کنید.
 * مثل ارسال عادی، یک «آزمون ارسال‌شده» برای پیگیری نتیجه‌ها ثبت می‌شود.
 */
suspend fun quickSendExam(context: Context, bookName: String, exam: Exam) {
    try {
        var toSend = exam
        if (!toSend.isFileExam) {
            val l = GradeStore.classes(context)
            val cls = l.firstOrNull { it.id == GradeStore.activeId(context) } ?: l.first()
            val rec = SentLogic.create(
                bookName, toSend, false, listOf(exam.title),
                cls.id, SentLogic.classLabel(cls), System.currentTimeMillis()
            )
            SentStore.add(context, rec)
            toSend = rec.exam
        }
        val send = toSend
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val name = safeFileName(send.title)
            if (send.isFileExam) {
                File(dir, "$name.zip").also { f -> f.outputStream().use { out -> ExamPackage.writeExam(context, bookName, send, out) } }
            } else {
                File(dir, "$name.json").also { f -> f.writeText(ExamText.toShareFileJson(bookName, send, false), Charsets.UTF_8) }
            }
        }
        launchShare(context, file, if (send.isFileExam) "application/zip" else "application/json", bookName, send, false)
    } catch (e: Exception) {
        Toast.makeText(context, "ساخت فایل آزمون ناموفق بود", Toast.LENGTH_LONG).show()
    }
}
