package com.example.quizapp

import android.content.Context
import org.json.JSONArray

/**
 * نمرهٔ هر سوال برای آزمونِ «بدون پاسخ» که معلم هنگام ارسال نوشته (اختیاری).
 * کلید = اثر انگشت آزمون؛ پس اگر آزمون بعداً ویرایش شود (و نتیجه‌ها دیگر با آن نخواند) نمره‌ها هم کنار می‌روند.
 */
object SealedPoints {
    private const val PREFS = "sealed_points"

    /** اگر هیچ سوالی نمره نداشته باشد، چیزی ذخیره نمی‌شود و نمرهٔ قبلی پاک می‌شود */
    fun save(context: Context, fingerprint: String, points: List<Double>) {
        val ed = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (points.any { it > 0.0 }) ed.putString(fingerprint, JSONArray(points).toString()) else ed.remove(fingerprint)
        ed.apply()
    }

    /** آزمون را با نمرهٔ ذخیره‌شدهٔ هر سوال برمی‌گرداند (اگر چیزی ذخیره نشده باشد، همان آزمون) */
    fun apply(context: Context, exam: Exam): Exam {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(SessionLogic.fingerprint(exam), null) ?: return exam
        return try {
            val a = JSONArray(raw)
            if (a.length() != exam.questions.size) exam
            else exam.copy(questions = exam.questions.mapIndexed { i, q ->
                val v = a.optDouble(i, 0.0)
                if (!v.isNaN() && v > 0.0) q.copy(points = v) else q
            })
        } catch (e: Exception) {
            exam
        }
    }
}
