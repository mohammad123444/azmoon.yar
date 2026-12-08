package com.example.quizapp.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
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
import com.example.quizapp.ExamSearch
import com.example.quizapp.GClass
import com.example.quizapp.GradeFmt

// ======================================================================================
// انتخابگر کلاس: وقتی ده سال و سی مدرسه ثبت شده، ردیف دکمه‌ها جواب نمی‌دهد.
// یک کارت کوچک کلاس فعلی را نشان می‌دهد؛ با لمس آن، فهرستِ جست‌وجودار و گروه‌بندی‌شده بر پایهٔ سال باز می‌شود.
// ======================================================================================

private fun yearOf(c: GClass): String = c.year.trim()
private fun yearText(y: String): String = if (y.isEmpty()) "بدون سال" else "سال ${GradeFmt.fa(y)}"
private fun schoolText(c: GClass): String = c.school.trim().ifEmpty { "بدون نام مدرسه" }

private fun searchBlob(c: GClass): String =
    ExamSearch.normalize(listOf(c.year, c.school, c.grade, c.branch).joinToString(" "))

@Composable
fun ClassPicker(
    classes: List<GClass>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** اگر نوشته شود و کلاسی انتخاب نشده باشد (مثلاً «همهٔ کلاس‌ها»)، همین روی کارت دیده می‌شود */
    noneLabel: String? = null
) {
    if (classes.size <= 1) return
    var open by remember { mutableStateOf(false) }
    val picked = classes.firstOrNull { it.id == selectedId }
    val cur = picked ?: classes.first()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { open = true }
            .padding(horizontal = Ds.spaceMd, vertical = Ds.spaceSm)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                if (picked == null && noneLabel != null) noneLabel else cur.title(),
                fontWeight = FontWeight.Bold, fontSize = Ds.fsBody, maxLines = 1
            )
            Text(
                if (picked == null && noneLabel != null) "برای انتخاب یک کلاس بلمس کنید"
                else schoolText(cur) + " · " + yearText(yearOf(cur)),
                fontSize = Ds.fsCaption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Spacer(Modifier.width(Ds.spaceSm))
        Text(
            "تغییر کلاس (${faInt(classes.size)})",
            fontSize = Ds.fsCaption,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1
        )
    }

    if (open) {
        var query by remember { mutableStateOf("") }
        var yearFilter by remember { mutableStateOf<String?>(null) }
        val years = remember(classes) { classes.map { yearOf(it) }.distinct().sortedDescending() }
        val q = ExamSearch.normalize(query).trim()
        val shown = classes
            .filter { yearFilter == null || yearOf(it) == yearFilter }
            .filter { q.isEmpty() || searchBlob(it).contains(q) }
        // سال‌های تازه‌تر بالا، داخل هر سال به ترتیب مدرسه
        val groups = shown.groupBy { yearOf(it) }.toList().sortedByDescending { it.first }

        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("انتخاب کلاس") },
            text = {
                Column {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it.take(40) },
                        label = { Text("🔎 مدرسه، پایه، شعبه یا سال", fontSize = Ds.fsCaption) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (years.size > 1) {
                        Spacer(Modifier.height(Ds.spaceSm))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(Ds.spaceSm),
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                        ) {
                            ChoicePill("همه", yearFilter == null) { yearFilter = null }
                            years.forEach { y -> ChoicePill(yearText(y), yearFilter == y) { yearFilter = y } }
                        }
                    }
                    Spacer(Modifier.height(Ds.spaceSm))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        if (groups.isEmpty()) {
                            Text("کلاسی پیدا نشد", fontSize = Ds.fsBody, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        groups.forEach { (y, list) ->
                            Text(
                                yearText(y) + " · ${faInt(list.size)} کلاس",
                                fontSize = Ds.fsCaption,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = Ds.spaceSm, bottom = 4.dp)
                            )
                            list.sortedWith(compareBy({ schoolText(it) }, { it.title() })).forEach { c ->
                                val sel = picked != null && c.id == picked.id
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp)
                                        .clip(MaterialTheme.shapes.small)
                                        .background(
                                            if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                        )
                                        .clickable { open = false; onSelect(c.id) }
                                        .padding(horizontal = Ds.spaceMd, vertical = 10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(schoolText(c), fontWeight = FontWeight.Bold, fontSize = Ds.fsBody, maxLines = 1)
                                        Text(
                                            c.title() + " · ${faInt(c.data.students.size)} دانش‌آموز",
                                            fontSize = Ds.fsCaption,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    if (sel) Text("✓", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { open = false }) { Text("بستن") } }
        )
    }
}
