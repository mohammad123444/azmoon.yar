package com.example.quizapp.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.quizapp.ExamSearch
import com.example.quizapp.GExam
import com.example.quizapp.GSubject
import com.example.quizapp.GradeFmt
import com.example.quizapp.PersianDate
import com.example.quizapp.ResultLogic

/** کادر جستجوی یکدست با ذره‌بین (و ✕ برای پاک کردن) */
@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.take(60)) },
        placeholder = { Text(hint, fontSize = Ds.fsBody) },
        leadingIcon = { AliveIcon("🔎", size = 20) },
        trailingIcon = if (value.isNotEmpty()) {
            { IconAction("✕", "پاک کردن", { onValueChange("") }, tone = IconTone.PLAIN, size = 36.dp, iconSize = 15) }
        } else null,
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth()
    )
}

/** یک آزمونِ یک درس (برای فهرست انتخاب) */
class ExamPick(val subject: GSubject, val exam: GExam)

private fun monthKey(date: String) = date.take(7)   // «1405/09»

private fun monthTitle(key: String): String {
    val m = key.drop(5).toIntOrNull() ?: 0
    return PersianDate.monthName(m) + " " + GradeFmt.fa(key.take(4))
}

/** خلاصهٔ نمرهٔ یک آزمون: «۲۶ نمره · میانگین ۱۴٫۵ از ۲۰» */
private fun statText(e: GExam): String {
    if (e.scores.isEmpty()) return "هنوز نمره‌ای ثبت نشده"
    val avg = e.scores.values.average()
    return GradeFmt.fa(e.scores.size.toString()) + " نمره · میانگین " + GradeFmt.fa(ResultLogic.scoreText(avg)) +
        " از " + GradeFmt.fa(ResultLogic.scoreText(e.max))
}

/** ردیفِ باز‌کنندهٔ انتخابگر: عنوان کوچک، مقدار انتخاب‌شده و فلش (یا ✕ برای برگشت به «همه») */
@Composable
fun ExamPickerField(label: String, value: String, onClick: () -> Unit, onClear: (() -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(cs.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = Ds.spaceMd, vertical = Ds.spaceSm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AliveIcon("🔎", size = 20)
        Spacer(Modifier.width(Ds.spaceSm))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, fontSize = Ds.fsCaption, color = cs.onSurfaceVariant)
            Text(value, fontSize = Ds.fsBody, fontWeight = FontWeight.Bold, maxLines = 2)
        }
        if (onClear != null) {
            IconAction("✕", "همهٔ آزمون‌ها", onClear, tone = IconTone.PLAIN, size = 36.dp, iconSize = 15)
        } else {
            Text("⌄", fontSize = Ds.fsLarge, color = cs.onSurfaceVariant)
        }
    }
}

/**
 * انتخابگر حرفه‌ایِ آزمون: جستجو (عنوان، درس، تاریخ یا نام ماه)، فیلتر ماه و فهرست گروه‌بندی‌شده بر اساس ماه
 * با نمرهٔ هر آزمون؛ برای بازهٔ زمانی طولانی هم آزمون به‌سرعت پیدا می‌شود. onPick(null) = «همهٔ آزمون‌ها».
 */
@Composable
fun ExamPickerDialog(
    items: List<ExamPick>,
    selectedId: String,
    showSubject: Boolean,
    onPick: (ExamPick?) -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    var month by remember { mutableStateOf("") }
    val sorted = remember(items) { items.sortedWith(compareByDescending<ExamPick> { it.exam.date }.thenBy { it.subject.name }) }
    val haystack = remember(sorted) {
        sorted.map { p ->
            val d = p.exam.date
            ExamSearch.normalize(
                p.exam.title + " " + p.subject.name + " " + d + " " + d.replace("/0", "/") + " " + monthTitle(monthKey(d))
            )
        }
    }
    val months = remember(sorted) { sorted.map { monthKey(it.exam.date) }.distinct() }
    val tokens = ExamSearch.normalize(query).trim().split(' ').filter { it.isNotBlank() }
    val shown = remember(sorted, haystack, query, month) {
        sorted.filterIndexed { i, p ->
            (month.isEmpty() || monthKey(p.exam.date) == month) && tokens.all { haystack[i].contains(it) }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(top = 40.dp).imePadding(),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = cs.background
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(Ds.spaceLg)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("انتخاب آزمون", fontSize = Ds.fsXl, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Pill(GradeFmt.fa(shown.size.toString()) + " آزمون", cs.primaryContainer, cs.onPrimaryContainer)
                    Spacer(Modifier.width(Ds.spaceSm))
                    IconAction("✕", "بستن", onDismiss, tone = IconTone.PLAIN, size = 40.dp, iconSize = 16)
                }
                Spacer(Modifier.height(Ds.spaceSm))
                SearchField(query, { query = it }, "جستجو: عنوان، درس، تاریخ یا نام ماه")
                if (months.size > 1) {
                    Spacer(Modifier.height(Ds.spaceSm))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm),
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    ) {
                        ChoicePill("همهٔ زمان‌ها", month.isEmpty()) { month = "" }
                        months.forEach { m ->
                            ChoicePill(monthTitle(m), month == m) { month = if (month == m) "" else m }
                        }
                    }
                }
                Spacer(Modifier.height(Ds.spaceSm))
                LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item(key = "all") {
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                                .background(if (selectedId.isEmpty()) cs.primaryContainer else cs.surfaceVariant)
                                .clickable { onPick(null) }.padding(Ds.spaceMd),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("همهٔ آزمون‌ها", fontSize = Ds.fsBody, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            if (selectedId.isEmpty()) Text("✓", fontSize = Ds.fsLarge, color = cs.primary)
                        }
                    }
                    if (shown.isEmpty()) {
                        item(key = "none") {
                            Text(
                                "آزمونی پیدا نشد؛ عبارت ساده‌تری بنویسید یا فیلتر ماه را بردارید.",
                                fontSize = Ds.fsSmall, color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = Ds.spaceLg)
                            )
                        }
                    }
                    var last = ""
                    shown.forEach { p ->
                        val mk = monthKey(p.exam.date)
                        if (mk != last) {
                            last = mk
                            item(key = "h$mk") {
                                Text(
                                    monthTitle(mk), fontSize = Ds.fsSmall, fontWeight = FontWeight.Bold, color = cs.primary,
                                    modifier = Modifier.padding(top = Ds.spaceSm)
                                )
                            }
                        }
                        item(key = p.subject.id + "|" + p.exam.id) {
                            val sel = p.exam.id == selectedId
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                                    .background(if (sel) cs.primaryContainer else cs.surface)
                                    .clickable { onPick(p) }
                                    .padding(Ds.spaceMd),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        p.exam.title.ifBlank { "آزمون بدون عنوان" },
                                        fontSize = Ds.fsBody, fontWeight = FontWeight.Bold, maxLines = 2
                                    )
                                    Text(
                                        GradeFmt.showDate(p.exam.date) + if (showSubject) " · " + p.subject.name else "",
                                        fontSize = Ds.fsSmall, color = cs.onSurfaceVariant
                                    )
                                    Text(statText(p.exam), fontSize = Ds.fsCaption, color = cs.onSurfaceVariant)
                                }
                                if (sel) Text("✓", fontSize = Ds.fsLarge, color = cs.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}
