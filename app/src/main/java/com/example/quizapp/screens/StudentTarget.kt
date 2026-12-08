package com.example.quizapp.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.example.quizapp.GClass
import com.example.quizapp.GradeStore
import com.example.quizapp.PersianSort

/** شناسهٔ ویژهٔ «همهٔ کلاس‌ها» در انتخابِ دانش‌آموزان */
const val ROSTER_ALL_CLASSES = "*all-classes*"

/**
 * مدیریت یکپارچهٔ «کدام کلاس / کدام دانش‌آموزان».
 * هم صفحهٔ ارسال آزمون و هم پنجرهٔ PDF از همین‌جا می‌خوانند و می‌نویسند؛
 * پس کلاسی که یک بار انتخاب شد همه‌جا (و دفعهٔ بعد) همان می‌ماند و دوباره پرسیده نمی‌شود.
 */
object StudentTarget {
    private const val PREFS = "student_target"

    private fun hasStudents(c: GClass) = c.data.students.any { it.name.isNotBlank() }

    fun savedClassId(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("classId", null)

    fun saveClassId(context: Context, id: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("classId", id).apply()
    }

    /** حالت نام روی برگهٔ PDF: ۰ جای خالی، ۱ همهٔ کلاس، ۲ انتخاب چند نفر */
    fun savedNameMode(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("nameMode", 0).coerceIn(0, 2)

    fun saveNameMode(context: Context, mode: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("nameMode", mode).apply()
    }

    /** کلاس پیش‌فرض: آخرین انتخاب؛ وگرنه کلاسِ فعالِ دفتر؛ اگر دانش‌آموزی ندارد، اولین کلاسِ دارای دانش‌آموز */
    fun defaultClassId(context: Context, classes: List<GClass>): String {
        val saved = savedClassId(context)
        if (saved == ROSTER_ALL_CLASSES && classes.size > 1) return saved
        if (saved != null && classes.any { it.id == saved }) return saved
        val active = GradeStore.activeId(context)
        if (classes.firstOrNull { it.id == active }?.let { hasStudents(it) } == true) return active
        return classes.firstOrNull { hasStudents(it) }?.id ?: active
    }

    /** (نام، شناسه) دانش‌آموزان؛ بدون نام تکراری و به ترتیب الفبای فارسی */
    fun students(classes: List<GClass>, classId: String): List<Pair<String, String>> {
        val src = if (classId == ROSTER_ALL_CLASSES) classes.flatMap { it.data.students }
        else (classes.firstOrNull { it.id == classId } ?: classes.firstOrNull())?.data?.students.orEmpty()
        return src.map { it.name.trim() to it.id }
            .filter { it.first.isNotEmpty() }
            .distinctBy { it.first }
            .sortedWith { a, b -> PersianSort.compare(a.first, b.first) }
    }

    fun label(classes: List<GClass>, classId: String): String =
        if (classId == ROSTER_ALL_CLASSES) "همهٔ کلاس‌ها"
        else (classes.firstOrNull { it.id == classId } ?: classes.firstOrNull())?.title().orEmpty()
}

/**
 * انتخابگر کلاسِ مشترک: یک کارت برای کلاس (جست‌وجودار) و یک گزینهٔ «همهٔ کلاس‌ها».
 * با یک کلاس فقط یک خط اطلاعات نشان می‌دهد؛ چیزی برای انتخاب نیست.
 */
@Composable
fun ClassScopeChooser(
    classes: List<GClass>,
    selectedId: String,
    onSelect: (String) -> Unit,
    allowAll: Boolean = true
) {
    val cs = MaterialTheme.colorScheme
    val all = selectedId == ROSTER_ALL_CLASSES
    var lastSpecific by remember { mutableStateOf(classes.firstOrNull { it.id == selectedId }?.id ?: classes.firstOrNull()?.id.orEmpty()) }
    Column(verticalArrangement = Arrangement.spacedBy(Ds.spaceSm)) {
        if (classes.size > 1) {
            ClassPicker(
                classes = classes, selectedId = selectedId,
                onSelect = { lastSpecific = it; onSelect(it) },
                noneLabel = if (all) "همهٔ کلاس‌ها" else null
            )
            if (allowAll) {
                Row(horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm), verticalAlignment = Alignment.CenterVertically) {
                    ChoicePill("فقط یک کلاس", !all) { if (all) onSelect(lastSpecific) }
                    ChoicePill("همهٔ کلاس‌ها", all) { onSelect(ROSTER_ALL_CLASSES) }
                }
            }
        } else {
            val c = classes.firstOrNull()
            if (c != null) {
                val cnt = c.data.students.map { it.name.trim() }.filter { it.isNotEmpty() }.distinct().size
                Text(
                    "کلاس: " + c.title() + " · " + faInt(cnt) + " نفر",
                    fontSize = Ds.fsSmall, fontWeight = FontWeight.Bold, color = cs.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Ds.radiusSm))
                        .background(cs.surfaceVariant).padding(Ds.spaceMd)
                )
            }
        }
    }
}
