package com.example.quizapp.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.animateContentSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenPrimary
import com.example.quizapp.ui.theme.Tone

/**
 * سیستم طراحی یکدست آزمون‌یار: عددهای مشترک (گوشه، فاصله، ضخامت) و اجزای تکراری.
 * صفحه‌های تازه باید از همین‌ها استفاده کنند، نه عدد یا رنگ مستقیم.
 * رنگ‌ها همیشه از MaterialTheme.colorScheme و Tones می‌آیند تا در حالت شب هم درست باشند.
 */
object Ds {
    // گوشه‌ها (هم‌اندازهٔ MaterialTheme.shapes)
    val radiusSm = 12.dp
    val radiusMd = 16.dp
    val radiusLg = 20.dp
    val radiusXl = 24.dp

    // فاصله‌ها
    val spaceXs = 4.dp
    val spaceSm = 8.dp
    val spaceMd = 12.dp
    val spaceLg = 16.dp
    val spaceXl = 24.dp

    // کادرها
    val borderThin = 1.dp
    val borderSelected = 2.dp

    // سایهٔ نوارهای ثابت بالا و پایین
    val barElevation = 8.dp
    val headerElevation = 3.dp
}

/** گزینهٔ قابل انتخاب: تکی (دایره) یا چندتایی (مربع)، با انیمیشن و لرزش سبک */
@Composable
fun SelectRow(
    selected: Boolean,
    title: String,
    desc: String = "",
    multi: Boolean = false,
    badge: String? = null,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val tick = rememberTick()
    val shape = RoundedCornerShape(Ds.radiusSm + 2.dp)
    val mark = if (multi) RoundedCornerShape(6.dp) else CircleShape
    Row(
        modifier = Modifier.fillMaxWidth().popOnSelect(selected).clip(shape)
            .background(animSel(selected, cs.primaryContainer, Color.Transparent))
            .border(
                if (selected) Ds.borderSelected else Ds.borderThin,
                animSel(selected, cs.primary, cs.outlineVariant), shape
            )
            .clickable { tick(); onClick() }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(22.dp).clip(mark)
                .border(2.dp, animSel(selected, cs.primary, cs.outline), mark)
                .background(animSel(selected, cs.primary, Color.Transparent)),
            contentAlignment = Alignment.Center
        ) { if (selected) Text("✓", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = cs.onPrimary) }
        Spacer(Modifier.width(Ds.spaceMd))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title, fontSize = 14.sp, lineHeight = 20.sp, maxLines = 3,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = animSel(selected, cs.onPrimaryContainer, cs.onSurface)
            )
            if (desc.isNotBlank() && desc.length <= 18) Text(desc, fontSize = 12.sp, color = cs.onSurfaceVariant, lineHeight = 17.sp)
        }
        if (badge != null) Pill(badge, cs.secondaryContainer, cs.onSecondaryContainer)
    }
}

/**
 * بخش (کارت) صفحه. icon: نشان شکلکی؛ یا num + done: دایرهٔ شماره‌دار که با تکمیل بخش تیک می‌خورد.
 */
@Composable
fun SectionCard(
    title: String,
    subtitle: String = "",
    icon: String? = null,
    num: String? = null,
    done: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(Ds.radiusLg), color = cs.surface,
        border = BorderStroke(Ds.borderThin, animSel(done, cs.primary.copy(alpha = 0.5f), cs.outlineVariant))
    ) {
        Column(modifier = Modifier.fillMaxWidth().animateContentSize().padding(Ds.spaceLg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    IconBadge(icon, 36)
                } else {
                    Box(
                        modifier = Modifier.size(30.dp).popOnSelect(done).clip(CircleShape)
                            .background(animSel(done, cs.primary, cs.surfaceVariant)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (done) "✓" else (num ?: ""), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                            color = if (done) cs.onPrimary else cs.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.width(Ds.spaceMd))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
                }
            }
            Spacer(Modifier.height(Ds.spaceMd))
            content()
        }
    }
}

/** سربرگ سبزِ بزرگ (آزمون، نتیجه). متن‌های داخلش سفید هستند */
@Composable
fun HeroCard(horizontalAlignment: Alignment.Horizontal = Alignment.Start, content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Ds.radiusXl))
            .background(Brush.verticalGradient(listOf(GreenDark, GreenPrimary)))
            .padding(20.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = horizontalAlignment, content = content)
    }
}

/** کادر آمار کوچک: عدد بزرگ و برچسب */
@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier.clip(RoundedCornerShape(Ds.radiusMd)).background(cs.surfaceVariant).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 12.sp, color = cs.onSurfaceVariant)
    }
}

/** پیام رنگی (اطلاع، موفقیت، هشدار، خطا) که در حالت شب هم خوانا است */
@Composable
fun InfoBanner(tone: Tone, text: String, modifier: Modifier = Modifier) {
    Text(
        text, fontSize = 13.sp, lineHeight = 21.sp, color = tone.content,
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(Ds.radiusMd)).background(tone.container).padding(14.dp)
    )
}
