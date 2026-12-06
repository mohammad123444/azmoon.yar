package com.example.quizapp

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** کاری که برنامه باید برای فایل یا لینکِ رسیده انجام دهد (تصمیم اینجا گرفته می‌شود؛ اجرای آن، با صفحه‌ها، در AppRoot است) */
sealed interface LinkAction {
    /** PDF که برای «انتخاب صفحه‌ها» به بخش آنلاین می‌رود */
    object PdfToOnline : LinkAction
    class Restore(val books: List<Book>) : LinkAction
    class ImportExam(val shared: SharedExam) : LinkAction
    /** فایلی که آزمون‌یار نیست یا خراب است */
    object BadFile : LinkAction
    /** نتیجهٔ دانش‌آموز (فقط روی دستگاه معلم) */
    class ResultReceived(val result: StudentResult) : LinkAction
    /** متنی که آزمون یا نتیجه نبود؛ در صفحهٔ دریافت پر می‌شود */
    class PrefillImport(val text: String) : LinkAction
}

object IncomingLink {
    /** پیشوندی که MainActivity به آدرس فایل (content/file) می‌دهد تا از لینک متنی جدا شود */
    const val FILE_PREFIX = "azmoon-file:"

    suspend fun classify(context: Context, link: String): LinkAction {
        if (link.startsWith(FILE_PREFIX)) {
            val uri = Uri.parse(link.removePrefix(FILE_PREFIX))
            val incoming = withContext(Dispatchers.IO) {
                try {
                    ExamPackage.readIncomingFromUri(context, uri)
                } catch (e: Exception) {
                    null
                }
            }
            val shared = incoming?.exam
            return when {
                incoming?.pdf == true -> LinkAction.PdfToOnline
                incoming?.backup != null -> LinkAction.Restore(incoming!!.backup!!)
                shared != null -> LinkAction.ImportExam(shared)
                else -> LinkAction.BadFile
            }
        }
        val shared = ExamText.fromShareText(link)
        val studentResult = if (shared == null) ResultCodec.fromText(link) else null
        return when {
            studentResult != null -> LinkAction.ResultReceived(studentResult)
            shared != null -> LinkAction.ImportExam(shared)
            else -> LinkAction.PrefillImport(link)
        }
    }
}
