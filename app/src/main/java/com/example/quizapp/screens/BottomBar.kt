package com.example.quizapp.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.ui.theme.BlueSecondary
import com.example.quizapp.ui.theme.GreenPrimary

/**
 * نوار دکمه‌های پایین صفحه: کادرهای کوچک و مرتب، حداکثر دو ردیف.
 * در همهٔ صفحه‌های پاسخ‌گویی و بررسی نتیجه از همین استفاده می‌شود.
 */

enum class BarKind { Primary, Danger, Info, Muted, Outline }

private val BarRed = com.example.quizapp.ui.theme.Danger
private val BarGrayBg = com.example.quizapp.ui.theme.NeutralBg
private val BarGrayText = com.example.quizapp.ui.theme.NeutralText
private val BarDisabledText = com.example.quizapp.ui.theme.NeutralDisabled

/** پایهٔ نوار پایین: کارت گرد با سایهٔ ملایم */
@Composable
fun BottomBar(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = androidx.compose.material3.MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = Ds.spaceSm),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = content
        )
    }
}

/** یک ردیف از نوار پایین */
@Composable
fun BarRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/** دکمهٔ کوچک (ارتفاع ۴۲) برای داخل BarRow؛ پهنا بین دکمه‌های همان ردیف تقسیم می‌شود */
@Composable
fun RowScope.BarButton(
    text: String,
    onClick: () -> Unit,
    kind: BarKind = BarKind.Primary,
    enabled: Boolean = true,
    weight: Float = 1f
) {
    val shape = androidx.compose.material3.MaterialTheme.shapes.small
    val pad = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val mod = Modifier.weight(weight).height(42.dp).pressScale(src)
    if (kind == BarKind.Outline) {
        OutlinedButton(
            onClick = onClick,
            modifier = mod,
            enabled = enabled,
            shape = shape,
            contentPadding = pad,
            interactionSource = src
        ) { Text(text, fontSize = Ds.fsBody, maxLines = 1) }
    } else {
        val bg: Color
        val fg: Color
        when (kind) {
            BarKind.Danger -> { bg = BarRed; fg = Color.White }
            BarKind.Info -> { bg = BlueSecondary; fg = Color.Black }
            BarKind.Muted -> { bg = BarGrayBg; fg = BarGrayText }
            else -> { bg = GreenPrimary; fg = Color.White }
        }
        Button(
            onClick = onClick,
            modifier = mod,
            enabled = enabled,
            shape = shape,
            contentPadding = pad,
            interactionSource = src,
            colors = ButtonDefaults.buttonColors(
                containerColor = bg,
                contentColor = fg,
                disabledContainerColor = BarGrayBg,
                disabledContentColor = BarDisabledText
            )
        ) { Text(text, fontSize = Ds.fsBody, maxLines = 1, fontWeight = FontWeight.Medium) }
    }
}

/** فیلتر سه‌تایی (همه / صحیح / اشتباه ...) به‌شکل یک نوار یکپارچه */
@Composable
fun BarSegments(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(androidx.compose.material3.MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        labels.forEachIndexed { i, label ->
            val sel = i == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(androidx.compose.material3.MaterialTheme.shapes.small)
                    .background(if (sel) GreenPrimary else Color.Transparent)
                    .clickable { onSelect(i) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    fontSize = Ds.fsCaption,
                    maxLines = 1,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                    color = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
