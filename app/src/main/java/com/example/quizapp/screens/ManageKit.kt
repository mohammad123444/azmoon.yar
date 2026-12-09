package com.example.quizapp.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenLight
import com.example.quizapp.ui.theme.GreenPrimary

/** اجزای ظاهری بخش «مدیریت»: سرتیتر کارتی، منوی سه‌نقطه و دکمه‌های اصلی کارت */

private val DangerRed = com.example.quizapp.ui.theme.Danger

/** یک گزینهٔ منوی سه‌نقطه */
class MenuAction(
    val label: String,
    val icon: String,
    val danger: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

/** دکمهٔ گردِ «⋮» که فهرست کارهای کم‌کاربرد (تغییر نام، جابه‌جایی، حذف) را باز می‌کند */
@Composable
fun RowMenu(actions: List<MenuAction>) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconAction("⋮", "گزینه‌ها", { open = true }, size = 40.dp, iconSize = 22)
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            actions.forEach { a ->
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AliveIcon(a.icon, size = 18)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                a.label,
                                color = if (a.danger) DangerRed else MaterialTheme.colorScheme.onSurface,
                                fontSize = Ds.fsBody
                            )
                        }
                    },
                    enabled = a.enabled,
                    onClick = {
                        open = false
                        a.onClick()
                    }
                )
            }
        }
    }
}

/**
 * سرتیتر صفحه: عنوان در نوار بالای برنامه (به‌جای «آزمون‌یار») نشان داده می‌شود.
 * اینجا فقط دکمهٔ بازگشت، مسیر و دکمهٔ اصلیِ اختیاری می‌ماند؛ اگر هیچ‌کدام نبود چیزی کشیده نمی‌شود.
 */
@Composable
fun ManageHeader(
    icon: String = "",
    title: String,
    crumb: String? = null,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    action: (@Composable () -> Unit)? = null
) {
    HeaderTitleEffect(title)
    if (crumb == null && action == null) return
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            crumb.orEmpty(),
            fontSize = Ds.fsCaption,
            color = MaterialTheme.colorScheme.outline,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (action != null) {
            Spacer(Modifier.width(8.dp))
            action()
        }
    }
}

/** دو تبِ بالای منوی «مدیریت»: مدیریت آزمون‌ها (۰) و کتاب‌ها (۱، کتابخانه) */
@Composable
fun ManageTabs(selected: Int, onSelect: (Int) -> Unit) {
    val labels = listOf("🗂️ مدیریت آزمون‌ها", "📚 کتاب‌ها")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Ds.spaceLg, vertical = Ds.spaceSm)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(Ds.spaceXs),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        labels.forEachIndexed { i, label ->
            val sel = i == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(if (sel) GreenPrimary else Color.Transparent)
                    .clickable { onSelect(i) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    fontSize = Ds.fsBody,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                    color = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** دکمهٔ اصلیِ سرتیتر (مثلاً «افزودن فصل»): فقط آیکونِ ➕ ؛ نام برای دسترس‌پذیری می‌ماند */
@Composable
fun HeaderActionButton(label: String, onClick: () -> Unit) {
    val text = label.removePrefix("➕").trim()
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(
        modifier = Modifier
            .pressScale(src, 0.94f)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.primary)
            .clickable(interactionSource = src, indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick)
            .padding(start = Ds.spaceSm, end = Ds.spaceMd, top = Ds.spaceXs + 1.dp, bottom = Ds.spaceXs + 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AliveIcon("➕", size = 15, color = MaterialTheme.colorScheme.onPrimary, animated = false)
        Spacer(Modifier.width(Ds.spaceXs))
        Text(text, fontSize = Ds.fsCaption, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary, maxLines = 1)
    }
}

/**
 * وضعیت خالیِ فهرست: تصویر شکلکیِ شناور در دو دایره، عنوان (خط اول متن)، توضیح (بقیهٔ خط‌ها) و اختیاری یک دکمهٔ اقدام.
 */
@Composable
fun EmptyHint(icon: String, text: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    val title = text.substringBefore('\n')
    // شناور شدن فقط چند بار و بعد ایستادن (صرفه‌جویی در باتری)
    val bobAnim = remember { androidx.compose.animation.core.Animatable(-6f) }
    LaunchedEffect(Unit) {
        repeat(3) {
            bobAnim.animateTo(6f, androidx.compose.animation.core.tween(1800, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            bobAnim.animateTo(-6f, androidx.compose.animation.core.tween(1800, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        }
    }
    val bob = bobAnim.value
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = Ds.spaceXl, bottom = Ds.spaceSm, start = Ds.spaceLg, end = Ds.spaceLg),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PopIn {
            Box(contentAlignment = Alignment.Center) {
                Box(Modifier.size(124.dp).clip(CircleShape).background(cs.primaryContainer.copy(alpha = 0.4f)))
                Box(Modifier.size(90.dp).clip(CircleShape).background(cs.primaryContainer))
                AliveIcon(icon, size = 40, color = cs.primary, animated = false, modifier = Modifier.graphicsLayer { translationY = bob })
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            title, fontSize = Ds.fsTitle, fontWeight = FontWeight.Bold, color = cs.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(14.dp))
            IconAction("➕", actionLabel, onAction, tone = IconTone.PRIMARY, size = 46.dp, iconSize = 20)
        }
    }
}

/**
 * دکمه‌های اصلیِ کارت آزمون به‌صورت آیکون: ✏️ ویرایش، 📤 ارسال و (اختیاری) یک آیکون سوم.
 * همین‌ها را در trailing خودِ کارت بگذارید تا کارت یک‌ردیفه بماند و اسکرول کمتر شود.
 */
@Composable
fun CardIconActions(
    onEdit: () -> Unit,
    onSend: () -> Unit,
    extraIcon: String? = null,
    extraLabel: String? = null,
    onExtra: (() -> Unit)? = null
) {
    IconRow {
        IconAction("✏️", "ویرایش", onEdit, size = 38.dp, iconSize = 17)
        if (extraIcon != null && onExtra != null) IconAction(extraIcon, extraLabel.orEmpty(), onExtra, size = 38.dp, iconSize = 17)
        IconAction("📤", "ارسال", onSend, tone = IconTone.PRIMARY, size = 38.dp, iconSize = 17)
    }
}

/** سازگاری با کدهای قدیمی: همان دو آیکون، در یک ردیف پایین کارت */
@Composable
fun CardPrimaryActions(
    editLabel: String = "ویرایش",
    onEdit: () -> Unit,
    sendLabel: String = "ارسال",
    onSend: () -> Unit,
    extraLabel: String? = null,
    onExtra: (() -> Unit)? = null
) {
    Spacer(Modifier.height(6.dp))
    CardIconActions(onEdit, onSend, extraIcon = if (extraLabel != null) "➕" else null, extraLabel = extraLabel, onExtra = onExtra)
}


/**
 * کارت تاشوی یکدست: نشان، عنوان (بدون توضیح) و فلش.
 * startOpen: باز یا بسته بودنِ اولیه. highlight: زمینهٔ رنگی برای کارت اصلی صفحه.
 */
@Composable
fun FoldCard(
    icon: String,
    title: String,
    startOpen: Boolean = false,
    highlight: Boolean = false,
    container: Color? = null,
    stateKey: String = "",
    content: @Composable ColumnScope.() -> Unit
) {
    var open by rememberSaveable(title, stateKey) { mutableStateOf(startOpen) }
    val shape = MaterialTheme.shapes.medium
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = container
                ?: if (highlight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = Ds.elevCard),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box {
        if (icon.isNotBlank()) CornerTab(icon)
        Column(modifier = Modifier.padding(horizontal = Ds.spaceMd, vertical = Ds.spaceMd)) {
            Row(
                modifier = Modifier.fillMaxWidth().clip(shape).clickable { open = !open },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        modifier = if (icon.isNotBlank()) Modifier.padding(start = CornerTabTitleInset) else Modifier
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    val rot by androidx.compose.animation.core.animateFloatAsState(
                        if (open) 180f else 0f, androidx.compose.animation.core.tween(260), label = "foldArrow"
                    )
                    Text(
                        "⌄", fontSize = Ds.fsLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.graphicsLayer { rotationZ = rot }
                    )
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = open,
                enter = androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(260)) +
                    androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(260)),
                exit = androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(220)) +
                    androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160))
            ) {
                Column {
                    Spacer(Modifier.height(12.dp))
                    content()
                }
            }
        }
        }
    }
}

/** نوار جست‌وجوی کلیک‌پذیر (شبیه کادر متن) برای باز کردن بخش جست‌وجو */
@Composable
fun SearchBarButton(text: String, container: Color? = null, onClick: () -> Unit) {
    val shape = androidx.compose.material3.MaterialTheme.shapes.medium
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(container ?: MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = Ds.spaceMd),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AliveIcon("🔎", size = 18)
        Spacer(Modifier.width(10.dp))
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = Ds.fsBody, modifier = Modifier.weight(1f))
    }
}
