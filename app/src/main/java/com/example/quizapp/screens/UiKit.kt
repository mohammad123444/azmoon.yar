package com.example.quizapp.screens

import androidx.compose.animation.animateContentSize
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

/** تابعی که عنوان نوار بالای برنامه را عوض می‌کند (در AppRoot مقدار می‌گیرد) */
val LocalSetHeaderTitle = androidx.compose.runtime.staticCompositionLocalOf<(String?) -> Unit> { {} }

/** عنوان صفحه را به جای نوشتهٔ «آزمون‌یار» در نوار بالا می‌گذارد؛ با خروج از صفحه به حالت پیش‌فرض برمی‌گردد */
@Composable
fun HeaderTitleEffect(title: String) {
    val set = LocalSetHeaderTitle.current
    androidx.compose.runtime.DisposableEffect(title) {
        set(title)
        onDispose { set(null) }
    }
}

/**
 * سرتیتر صفحه: خودِ عنوان در نوار بالای برنامه نشان داده می‌شود؛
 * اینجا فقط دکمهٔ بازگشت، مسیر و دکمه‌های اختیاری می‌ماند (اگر هیچ‌کدام نبود، چیزی کشیده نمی‌شود).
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
    HeaderTitleEffect(title)
    if (crumb == null && onEdit == null && trailing == null) return
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            if (crumb != null) {
                Text(
                    crumb,
                    color = MaterialTheme.colorScheme.outline,
                    fontSize = Ds.fsCaption,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (crumbEdit != null) {
                    IconAction("✏️", "ویرایش نام کتاب", crumbEdit, tone = IconTone.PLAIN, size = 34.dp, iconSize = 15)
                }
            }
        }
        if (onEdit != null) {
            IconAction("✏️", "ویرایش نام", onEdit, tone = IconTone.PLAIN, size = 36.dp, iconSize = 16)
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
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
        confirmButton = { IconAction("💾", "ذخیره", { onSave(text.trim()) }, tone = IconTone.PRIMARY) },
        dismissButton = { IconAction("✕", "انصراف", onDismiss) }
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
            fontSize = Ds.fsCaption,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}

/** عنوان یک دسته (بخش) همراه با تعداد، خط جداکننده */
@Composable
fun SectionLabel(text: String, count: Int? = null) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = Ds.spaceSm)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text, fontSize = Ds.fsBody, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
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
fun IconBadge(icon: String, size: Int = 38) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(androidx.compose.material3.MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) { AliveIcon(icon, size = size / 2, color = MaterialTheme.colorScheme.primary) }
}

/** پهنای نشان گوشه + فاصله تا عنوان؛ عنوانِ کارت به‌اندازهٔ همین از لبه فاصله می‌گیرد (بدون پدینگِ کارت) */
val CornerTabWidth = 30.dp
val CornerTabTitleInset = CornerTabWidth - 12.dp + 6.dp

/**
 * نشان گوشهٔ کارت: شکلکِ کوچک، چسبیده به گوشهٔ بالا-شروع کادر (در فارسی بالا-راست).
 * به‌جای جعبهٔ ۳۸ دی‌پی کنار عنوان، فقط گوشه را می‌گیرد؛ توضیح و برچسب‌های زیر عنوان تا لبهٔ کارت کشیده می‌شوند.
 * باید اولین فرزندِ Box باشد تا محتوای کارت (و لمس) روی آن بیاید.
 */
@Composable
fun androidx.compose.foundation.layout.BoxScope.CornerTab(icon: String) {
    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .size(width = CornerTabWidth, height = 26.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(bottomEnd = Ds.radiusSm)),
        contentAlignment = Alignment.Center
    ) { AliveIcon(icon, size = 15, color = MaterialTheme.colorScheme.primary) }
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
    showSubtitle: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    collapsible: Boolean = false,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    // collapsible: توضیح (مثل تعداد آزمون) و نوار دکمه‌ها (▲ ▼ ویرایش حذف) پشت یک فلش تاشو هستند
    var expanded by remember { mutableStateOf(false) }
    val shape = MaterialTheme.shapes.medium
    val clickMod = if (onClick != null) Modifier.bouncyClickable(shape = shape, onClick = onClick) else Modifier
    Card(
        modifier = modifier.fillMaxWidth().then(clickMod),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = Ds.elevCard),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        // بدون leading: شکلک به‌صورت نشان گوشه می‌آید. با leading (چک‌باکس انتخاب) همان جعبهٔ کنار عنوان می‌ماند
        val corner = leading == null
        Box {
        if (corner) CornerTab(icon)
        Column(modifier = Modifier.animateContentSize().padding(horizontal = Ds.spaceMd, vertical = Ds.spaceSm + 2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (leading != null) {
                    leading()
                    Spacer(Modifier.width(6.dp))
                    IconBadge(icon)
                    Spacer(Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = if (corner) Modifier.padding(start = CornerTabTitleInset) else Modifier
                    )
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showSubtitle && !subtitle.isNullOrBlank() && (!collapsible || expanded),
                        enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)) + androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(240, easing = EmphasizedEasing)),
                        exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) + androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(200, easing = EmphasizedEasing))
                    ) {
                        Text(subtitle.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = Ds.fsSmall, maxLines = 2)
                    }
                    if (chips.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { chips.forEach { Pill(it) } }
                    }
                }
                if (trailing != null) trailing()
                else if (collapsible) {
                    IconAction(if (expanded) "⌃" else "⌄", if (expanded) "بستن" else "باز کردن", { expanded = !expanded }, size = 36.dp, iconSize = 20)
                } else if (onClick != null) Text("‹", fontSize = Ds.fsHero, color = MaterialTheme.colorScheme.outline)
            }
            if (footer != null) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = !collapsible || expanded,
                    enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)) + androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(240, easing = EmphasizedEasing)),
                    exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) + androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(200, easing = EmphasizedEasing))
                ) { Column { footer() } }
            }
        }
        }
    }
}

/** کارت اقدام (مثلاً «ساخت آزمون»): شکلک و عنوان (بدون توضیح). primary = رنگ اصلی */
@Composable
fun ActionCard(icon: String, title: String, desc: String = "", onClick: () -> Unit, primary: Boolean = false, modifier: Modifier = Modifier) {
    val shape = MaterialTheme.shapes.medium
    val bg = if (primary) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surface
    val fg = if (primary) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface
    val sub = if (primary) MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
    Card(
        modifier = modifier.fillMaxWidth().bouncyClickable(shape = shape, onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = bg),
        elevation = CardDefaults.cardElevation(defaultElevation = if (primary) 3.dp else 1.dp),
        border = if (primary) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(modifier = Modifier.padding(horizontal = Ds.spaceMd, vertical = Ds.spaceSm + 2.dp), verticalAlignment = Alignment.CenterVertically) {
            AliveIcon(icon, size = 22, color = fg)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = fg, fontWeight = FontWeight.Bold, fontSize = Ds.fsTitle)
            }
            Text("‹", fontSize = Ds.fsHero, color = sub)
        }
    }
}

// ---------- دسته‌بندی آزمون‌ها ----------

fun examKindIcon(e: Exam): String = when (e.kind) {
    com.example.quizapp.ExamKind.FILE -> "📎"
    com.example.quizapp.ExamKind.TEST -> "☑️"
    com.example.quizapp.ExamKind.MIXED -> "🔀"
    com.example.quizapp.ExamKind.ESSAY -> "✍️"
}

fun examKindName(e: Exam): String = when (e.kind) {
    com.example.quizapp.ExamKind.FILE -> "PDF و عکس"
    com.example.quizapp.ExamKind.TEST -> "تستی"
    com.example.quizapp.ExamKind.MIXED -> "ترکیبی"
    com.example.quizapp.ExamKind.ESSAY -> "تشریحی"
}

/** برچسب‌های کارت آزمون: نوع، تعداد سوال یا فایل، زمان */
fun examChips(e: Exam, withSim: Boolean = false): List<String> {
    val out = ArrayList<String>()
    out.add(examKindName(e))
    if (e.isFileExam) out.add("${e.questionFiles.size} فایل") else out.add("${e.questions.size} سوال")
    if (e.timeLimitMin > 0) out.add("⏱ ${e.timeLimitMin} دقیقه")
    // آزمونِ «شبیه‌سازی آزمون معلم»: نتیجهٔ مقایسه با نمونه (از خواسته‌شدهٔ ذخیره‌شدهٔ همراه آزمون)
    val rep = if (!withSim) null else try { com.example.quizapp.SpecCompare.savedReport(e) } catch (ex: Exception) { null }
    if (rep != null && rep.hasAny) out.add(if (rep.hasWarn) "📊 فرق با نمونه" else "📊 نزدیک نمونه")
    return out
}

/** آزمون‌ها را دسته‌بندی می‌کند: تستی، ترکیبی، تشریحی، فایل (دسته‌های خالی نمی‌آیند) */
fun groupExams(exams: List<Exam>): List<Pair<String, List<Exam>>> = listOf(
    "آزمون‌های تستی" to exams.filter { it.kind == com.example.quizapp.ExamKind.TEST },
    "آزمون‌های ترکیبی (تستی و تشریحی)" to exams.filter { it.kind == com.example.quizapp.ExamKind.MIXED },
    "آزمون‌های تشریحی" to exams.filter { it.kind == com.example.quizapp.ExamKind.ESSAY },
    "آزمون‌های PDF و عکس" to exams.filter { it.kind == com.example.quizapp.ExamKind.FILE }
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
    IconAction("➕", buttonLabel.removePrefix("➕").trim(), onClick, tone = IconTone.PRIMARY, size = 42.dp, iconSize = 18)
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
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = Ds.spaceSm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(fieldLabel, fontSize = Ds.fsCaption) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconAction(
                    "✔️", "ثبت",
                    { if (onSubmit(text.trim())) { text = ""; onClose() } },
                    tone = IconTone.PRIMARY, enabled = text.isNotBlank(), size = 44.dp
                )
                IconAction("✕", "بستن", { text = ""; onClose() }, tone = IconTone.PLAIN, size = 40.dp, iconSize = 16)
            }
        }
    }
}
