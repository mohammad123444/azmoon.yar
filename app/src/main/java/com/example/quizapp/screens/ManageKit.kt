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
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { open = true },
            contentAlignment = Alignment.Center
        ) { Text("⋮", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            actions.forEach { a ->
                DropdownMenuItem(
                    text = {
                        Text(
                            a.icon + "   " + a.label,
                            color = if (a.danger) DangerRed else MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp
                        )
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
    if (crumb == null && onBack == null && action == null) return
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) { Text("→", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = GreenDark) }
            Spacer(Modifier.width(12.dp))
        }
        Text(
            crumb.orEmpty(),
            fontSize = 12.sp,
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

/** دو تبِ بالای منوی «مدیریت»: کتاب‌ها (کتابخانه) و پوشه‌ها */
@Composable
fun ManageTabs(selected: Int, onSelect: (Int) -> Unit) {
    val labels = listOf("📚 کتاب‌ها", "🗂️ پوشه‌ها")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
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
                    fontSize = 15.sp,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                    color = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** دکمهٔ اصلیِ سرتیتر (مثلاً «افزودن فصل») */
@Composable
fun HeaderActionButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 40.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
    ) { Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
}

/** پیام خالی بودنِ فهرست */
@Composable
fun EmptyHint(icon: String, text: String) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(icon, fontSize = 34.sp)
            Spacer(Modifier.height(6.dp))
            Text(text.substringBefore('\n'), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, lineHeight = 21.sp)
        }
    }
}

/** دو دکمهٔ اصلیِ کارت آزمون: ویرایش (حاشیه‌دار) و ارسال (سبز)، و در صورت نیاز یک دکمهٔ سوم */
@Composable
fun CardPrimaryActions(
    editLabel: String = "ویرایش",
    onEdit: () -> Unit,
    sendLabel: String = "ارسال",
    onSend: () -> Unit,
    extraLabel: String? = null,
    onExtra: (() -> Unit)? = null
) {
    Spacer(Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = onEdit,
            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp)
        ) { Text(editLabel, fontSize = 14.sp) }
        if (extraLabel != null && onExtra != null) {
            OutlinedButton(
                onClick = onExtra,
                modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) { Text(extraLabel, fontSize = 14.sp) }
        }
        Button(
            onClick = onSend,
            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
        ) { Text(sendLabel, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
    }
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
    content: @Composable ColumnScope.() -> Unit
) {
    var open by rememberSaveable(title) { mutableStateOf(startOpen) }
    val shape = MaterialTheme.shapes.medium
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = container
                ?: if (highlight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clip(shape).clickable { open = !open },
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconBadge(icon)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) { Text(if (open) "⌃" else "⌄", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (open) {
                Spacer(Modifier.height(12.dp))
                content()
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
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🔎", fontSize = 18.sp)
        Spacer(Modifier.width(10.dp))
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp, modifier = Modifier.weight(1f))
    }
}
