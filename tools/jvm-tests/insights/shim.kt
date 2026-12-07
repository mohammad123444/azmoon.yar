package com.example.quizapp

object ExamSearch { fun normalize(s: String) = s }
object GradeStore {
    fun round2(v: Double): Double = Math.round(v * 100.0) / 100.0
    fun average(subject: GSubject, studentId: String): Double? {
        val v = subject.exams.mapNotNull { it.scores[studentId] }
        return if (v.isEmpty()) null else round2(v.average())
    }
    fun overall(data: GradeData, studentId: String): Double? {
        val v = data.subjects.mapNotNull { average(it, studentId) }
        return if (v.isEmpty()) null else round2(v.average())
    }
    data class GradeRef(val classId: String, val subjectId: String, val examId: String,
        val studentId: String, val studentName: String, val score20: Double, val at: Long)
}
object GradeFmt {
    fun fa(s: String): String = s.map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")
    fun showDate(d: String): String = fa(d)
}
object ResultLogic {
    fun scoreText(v: Double): String =
        if (v == Math.floor(v)) v.toInt().toString() else String.format(java.util.Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
    fun resolve(r: StudentResult, exam: Exam?): List<Question?>? {
        if (exam == null) return null
        return r.order.map { exam.questions.getOrNull(it) }
    }
}
data class Question(val q: String, val a: String = "", val addedAt: Long = 0L, val options: List<String> = emptyList(),
    val correct: Int = -1, val points: Double = 0.0, val id: String = "") {
    val isTest: Boolean get() = options.isNotEmpty()
    val weight: Double get() = if (points > 0.0) points else 1.0
    fun contentHash(): String = q + options.joinToString("|")
}
data class Exam(val title: String, val questions: List<Question>, val chapter: String = "")
class StudentResult(val bookName: String, val chapter: String, val order: List<Int>, val chosen: List<Int>)
class StoredResult(val result: StudentResult, val receivedAt: Long, val qScores: Map<Int, Double> = emptyMap(), val reg: GradeStore.GradeRef? = null)
