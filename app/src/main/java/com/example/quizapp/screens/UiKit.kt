package com.example.quizapp.screens

import androidx.compose.foundation.BorderStroke
import com.example.quizapp.ui.theme.GreenPrimary
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.Exam

/** اجزای مشترک ظاهر برنامه: عنوان صفحه، عنوان بخش، برچسب کوچک، کارت فهرست و کارت اقدام */

/** عنوان ساده (بدون توضیح اضافه) */
@Composable
fun TitleText(
    title: String,
    style: TextStyle = MaterialTheme.typography.headlineSmall
) {
    Text(title, style = style, modifier = Modifier.fillMaxWidth())
}

/**
 * عنوان صفحه با مسیر (مثلاً «کتاب: ...») و دکمهٔ بازگشت اختیاری.
 * edit: اگر داده شود، کنار عنوان دکمهٔ ✏️ برای ویرایش نام می‌آید.
 */
@Composable
fun PageHeader(
    title: String,
    crumb: String? = null,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    crumbEdit: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    // سرتیتر جمع‌وجور: دکمهٔ گردِ بازگشت کنار عنوان، و نام کتاب/مسیر کوچک بالای عنوان (به‌جای دو ردیف جدا)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center
                ) { Text("→", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
                Spacer(Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                if (crumb != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            crumb,
                            color = MaterialTheme.colorScheme.outline,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (crumbEdit != null) {
                            TextButton(onClick = crumbEdit, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                                Text("✏️ نام کتاب", fontSize = 12.sp)
                            }
                        }
                    }
                }
                Text(
                    title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 26.sp,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
            if (onEdit != null) {
                TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                    Text("✏️ ویرایش نام", fontSize = 13.sp)
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                trailing()
            }
        }
        if (subtitle != null) {
            Spacer(Modifier.height(6.dp))
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 20.sp)
        }
    }
}

/** دیالوگ ویرایش نام (کتاب یا فصل). onSave فقط وقتی صدا زده می‌شود که نام تازه خالی نباشد */
@Composable
fun RenameDialog(
    title: String,
    initial: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onSave(text.trim()) }) { Text("ذخیره") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

/** برچسب کوچک گرد (تعداد سوال، نوع آزمون، ...) */
@Composable
fun Pill(
    text: String,
    container: Color = MaterialTheme.colorScheme.surfaceVariant,
    content: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Surface(shape = RoundedCornerShape(50), color = container) {
        Text(
            text,
            color = content,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}

/** عنوان یک دسته (بخش) همراه با تعداد، خط جداکننده */
@Composable
fun SectionLabel(text: String, count: Int? = null) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            if (count != null) {
                Spacer(Modifier.width(8.dp))
                Pill(count.toString(), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )
        }
    }
}

/** نشان گرد با شکلک */
@Composable
fun IconBadge(icon: String, size: Int = 44) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(androidx.compose.material3.MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) { Text(icon, fontSize = (size / 2).sp) }
}

/**
 * کارت فهرست: شکلک، عنوان، توضیح، برچسب‌ها و (اختیاری) نوار دکمه‌ها در پایین کارت.
 * onClick خالی باشد، کارت فقط نمایشی است.
 */
@Composable
fun ItemCard(
    icon: String,
    title: String,
    subtitle: String? = null,
    chips: List<String> = emptyList(),
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    collapsible: Boolean = false,
    footer: (@Composable ColumnScope.() -> Unit)? = null
) {
    // collapsible: توضیح (مثل تعداد آزمون) و نوار دکمه‌ها (▲ ▼ ویرایش حذف) پشت یک فلش تاشو هستند
    var expanded by remember { mutableStateOf(false) }
    val shape = MaterialTheme.shapes.medium
    val clickMod = if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier
    Card(
        modifier = Modifier.fillMaxWidth().then(clickMod),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (leading != null) {
                    leading()
                    Spacer(Modifier.width(6.dp))
                }
                IconBadge(icon)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    if (!subtitle.isNullOrBlank() && (!collapsible || expanded)) {
                        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, maxLines = 2)
                    }
                    if (chips.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { chips.forEach { Pill(it) } }
                    }
                }
                if (trailing != null) trailing()
                else if (collapsible) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { expanded = !expanded },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (expanded) "⌃" else "⌄",
                            fontSize = 20.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (onClick != null) Text("‹", fontSize = 26.sp, color = MaterialTheme.colorScheme.outline)
            }
            if (footer != null && (!collapsible || expanded)) footer()
        }
    }
}

/** کارت اقدام (مثلاً «ساخت آزمون»): شکلک، عنوان و توضیح کوتاه. primary = رنگ اصلی */
@Composable
fun ActionCard(icon: String, title: String, desc: String, onClick: () -> Unit, primary: Boolean = false) {
    val shape = MaterialTheme.shapes.medium
    val bg = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val sub = if (primary) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
    Card(
        modifier = Modifier.fillMaxWidth().clip(shape).clickable(onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = bg),
        elevation = CardDefaults.cardElevation(defaultElevation = if (primary) 3.dp else 1.dp),
        border = if (primary) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 26.sp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = fg, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(desc, color = sub, fontSize = 12.sp, lineHeight = 18.sp)
            }
            Text("‹", fontSize = 26.sp, color = sub)
        }
    }
}

// ---------- دسته‌بندی آزمون‌ها ----------

fun examKindIcon(e: Exam): String = when {
    e.isFileExam -> "📎"
    e.isTest -> "☑️"
    e.questions.any { it.isTest } -> "🔀"
    else -> "✍️"
}

fun examKindName(e: Exam): String = when {
    e.isFileExam -> "PDF و عکس"
    e.isTest -> "تستی"
    e.questions.any { it.isTest } -> "ترکیبی"
    else -> "تشریحی"
}

/** برچسب‌های کارت آزمون: نوع، تعداد سوال یا فایل، زمان */
fun examChips(e: Exam): List<String> {
    val out = ArrayList<String>()
    out.add(examKindName(e))
    if (e.isFileExam) out.add("${e.questionFiles.size} فایل") else out.add("${e.questions.size} سوال")
    if (e.timeLimitMin > 0) out.add("⏱ ${e.timeLimitMin} دقیقه")
    return out
}

/** آزمون‌ها را دسته‌بندی می‌کند: تستی، ترکیبی، تشریحی، فایل (دسته‌های خالی نمی‌آیند) */
fun groupExams(exams: List<Exam>): List<Pair<String, List<Exam>>> = listOf(
    "آزمون‌های تستی" to exams.filter { !it.isFileExam && it.isTest },
    "آزمون‌های ترکیبی (تستی و تشریحی)" to exams.filter { !it.isFileExam && !it.isTest && it.questions.any { q -> q.isTest } },
    "آزمون‌های تشریحی" to exams.filter { !it.isFileExam && !it.isTest && it.questions.none { q -> q.isTest } },
    "آزمون‌های PDF و عکس" to exams.filter { it.isFileExam }
).filter { it.second.isNotEmpty() }


/**
 * کادر افزودنِ کوچک و تاشو (مدیریت): فقط یک دکمهٔ کوچک دیده می‌شود. با زدن آن، کادر نام و دکمهٔ «ثبت» باز می‌شود
 * و بعد از ثبت موفق دوباره بسته می‌شود. onSubmit باید true برگرداند اگر ثبت انجام شد.
 */
@Composable
fun CompactAddBox(
    buttonLabel: String,
    fieldLabel: String,
    onSubmit: (String) -> Boolean
) {
    var open by remember { mutableStateOf(false) }
    if (!open) CompactAddButton(buttonLabel) { open = true }
    else CompactAddForm(fieldLabel, onSubmit, onClose = { open = false })
}

/** فقط دکمهٔ کوچکِ «افزودن …» (برای قرار گرفتن کنار عنوان) */
@Composable
fun CompactAddButton(buttonLabel: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 40.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp)
    ) { Text(buttonLabel, fontSize = 14.sp) }
}

/** کادر نام + «ثبت» */
@Composable
fun CompactAddForm(fieldLabel: String, onSubmit: (String) -> Boolean, onClose: () -> Unit) {
    var text by remember { mutableStateOf("") }
    run {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(fieldLabel, fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (onSubmit(text.trim())) { text = ""; onClose() }
                    },
                    enabled = text.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                ) { Text("ثبت", fontSize = 14.sp) }
                TextButton(
                    onClick = { text = ""; onClose() },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) { Text("✕", fontSize = 16.sp) }
            }
        }
    }
}
