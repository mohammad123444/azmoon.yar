package com.example.quizapp.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer

/**
 * ابزارهای انیمیشن مشترک (یک‌جا، تا همهٔ صفحه‌ها یک حس داشته باشند).
 * زمان‌ها کوتاه‌اند (۲۰۰ تا ۶۰۰ میلی‌ثانیه) تا برنامه کند نشود.
 */

/** منحنی «تند شروع، نرم فرود» (Material emphasized)؛ حرکت‌های بزرگ همه با همین‌اند */
val EmphasizedEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** با فشردن، نرم کوچک می‌شود و با فنر برمی‌گردد (حسِ دکمهٔ فیزیکی) */
@Composable
fun Modifier.pressScale(source: MutableInteractionSource, pressed: Float = 0.95f): Modifier {
    val down by source.collectIsPressedAsState()
    val s by animateFloatAsState(
        if (down) pressed else 1f,
        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "press"
    )
    return this.graphicsLayer { scaleX = s; scaleY = s }
}

/** جایگزین clickable برای کارت‌ها: موج لمس + فشردنِ فنری */
@Composable
fun Modifier.bouncyClickable(
    shape: Shape = RectangleShape,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier {
    val src = remember { MutableInteractionSource() }
    return this.pressScale(src, 0.97f).clip(shape).clickable(
        interactionSource = src,
        indication = LocalIndication.current,
        enabled = enabled,
        onClick = onClick
    )
}

/** آیکن تب: انتخاب‌شدن با جهشِ فنری بزرگ می‌شود و کمی بالا می‌آید */
@Composable
fun BounceIcon(selected: Boolean, content: @Composable () -> Unit) {
    val s by animateFloatAsState(
        if (selected) 1.2f else 1f,
        spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium),
        label = "navBounce"
    )
    val lift by animateFloatAsState(
        if (selected) -3f else 0f,
        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow),
        label = "navLift"
    )
    Box(modifier = Modifier.graphicsLayer { scaleX = s; scaleY = s; translationY = lift * density }) { content() }
}

/** رنگی که با انتخاب‌شدن نرم عوض می‌شود */
@Composable
fun animSel(selected: Boolean, on: Color, off: Color): Color =
    animateColorAsState(if (selected) on else off, tween(220), label = "sel").value

/** با انتخاب‌شدن، لحظه‌ای کمی بزرگ می‌شود و با فنر برمی‌گردد */
@Composable
fun Modifier.popOnSelect(selected: Boolean): Modifier {
    val s by animateFloatAsState(
        if (selected) 1.02f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "pop"
    )
    return this.graphicsLayer { scaleX = s; scaleY = s }
}

/** کسر پیشرفت (۰ تا ۱) که نرم به مقدار تازه می‌رود */
@Composable
fun animatedFraction(target: Float): Float =
    animateFloatAsState(target.coerceIn(0f, 1f), tween(700, easing = EmphasizedEasing), label = "frac").value

/** عددی که اولین بار از صفر و بعد از هر تغییر از مقدار قبلی تا مقدار تازه شمرده می‌شود */
@Composable
fun animatedCount(target: Int): Int {
    val a = remember { Animatable(0f) }
    LaunchedEffect(target) { a.animateTo(target.toFloat(), tween(1000, easing = EmphasizedEasing)) }
    return a.value.roundToInt()
}

/** عدد اعشاری که نرم عوض می‌شود (برای نمره) */
@Composable
fun animatedNumber(target: Float): Float =
    animateFloatAsState(target, tween(800, easing = EmphasizedEasing), label = "num").value

/** هنگام اولین نمایش، پله‌پله (بر اساس شمارهٔ ردیف) محو، لغزان و با کمی بزرگ‌شدن وارد می‌شود؛ ردیف‌های بعد از دهم بی‌انیمیشن‌اند */
@Composable
fun StaggerIn(index: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (index >= 10) {
        Box(modifier = modifier) { content() }
        return
    }
    val state = remember { MutableTransitionState(false).apply { targetState = true } }
    val delay = index * 55
    AnimatedVisibility(
        visibleState = state,
        modifier = modifier,
        enter = fadeIn(tween(350, delayMillis = delay, easing = EmphasizedEasing)) +
            slideInVertically(tween(480, delayMillis = delay, easing = EmphasizedEasing)) { it / 5 } +
            scaleIn(tween(480, delayMillis = delay, easing = EmphasizedEasing), initialScale = 0.94f)
    ) { content() }
}

/** کلیدِ یکتا برای هر ردیفِ فهرست (اگر کلیدی تکراری بود شمارنده می‌گیرد)؛ برای animateItem لازم است */
fun uniqueKeys(keys: List<String>): List<String> {
    val seen = HashMap<String, Int>()
    return keys.map { k ->
        val n = seen[k] ?: 0
        seen[k] = n + 1
        if (n == 0) k else "$k#$n"
    }
}

/** با جهشِ فنری از کوچک به اندازهٔ اصلی درمی‌آید (برای تیک و نشان‌های موفقیت) */
@Composable
fun PopIn(content: @Composable () -> Unit) {
    val s = remember { Animatable(0.3f) }
    LaunchedEffect(Unit) {
        s.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    Box(
        modifier = Modifier.graphicsLayer {
            scaleX = s.value
            scaleY = s.value
            alpha = ((s.value - 0.3f) / 0.5f).coerceIn(0f, 1f)
        }
    ) { content() }
}

private class Confetti(val angle: Float, val speed: Float, val size: Float, val color: Color, val rect: Boolean)

/**
 * جشنِ کوتاه (کاغذرنگی) بالای صفحه؛ یک‌بار اجرا می‌شود و تمام می‌شود. لمس را نمی‌گیرد.
 * مبدأ: وسط و حدود یک‌چهارم ارتفاع (کنار نشان موفقیت).
 */
@Composable
fun FinishBurst(modifier: Modifier = Modifier) {
    val colors = remember {
        listOf(Color(0xFF66BB6A), Color(0xFFFFCA28), Color(0xFF42A5F5), Color(0xFFEF5350), Color(0xFFAB47BC))
    }
    val parts = remember {
        val r = java.util.Random(7)
        List(36) {
            Confetti(
                angle = (-Math.PI * (0.12 + 0.76 * r.nextDouble())).toFloat(),
                speed = 260f + r.nextFloat() * 520f,
                size = 5f + r.nextFloat() * 6f,
                color = colors[r.nextInt(colors.size)],
                rect = r.nextBoolean()
            )
        }
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(1800, easing = LinearOutSlowInEasing)) }
    Canvas(modifier) {
        val t = progress.value
        if (t >= 1f) return@Canvas
        val ox = size.width / 2f
        val oy = size.height * 0.22f
        val alpha = (1f - t * t).coerceIn(0f, 1f)
        for (p in parts) {
            val x = ox + cos(p.angle) * p.speed * t * density
            val y = oy + sin(p.angle) * p.speed * t * density + 900f * density * t * t
            val sz = p.size * density
            if (p.rect) drawRect(p.color.copy(alpha = alpha), Offset(x - sz, y - sz / 2f), Size(sz * 2f, sz))
            else drawCircle(p.color.copy(alpha = alpha), sz / 2f, Offset(x, y))
        }
    }
}

// ---------------------------------------------------------------------------
// لرزش سبک (Haptic)
// ---------------------------------------------------------------------------

/** لرزشِ خیلی سبک برای انتخاب یک گزینه */
@Composable
fun rememberTick(): () -> Unit {
    val h = androidx.compose.ui.platform.LocalHapticFeedback.current
    return { h.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove) }
}

/** لرزشِ محکم‌تر برای کارهای مهم (پایان آزمون، ارسال، تأیید) و هشدار زمان */
@Composable
fun rememberStrongTick(): () -> Unit {
    val h = androidx.compose.ui.platform.LocalHapticFeedback.current
    return { h.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) }
}

// ---------------------------------------------------------------------------
// اسکلت بارگذاری (shimmer)
// ---------------------------------------------------------------------------

/** نوار روشنی که روی زمینهٔ خاکستری از یک سو به سوی دیگر می‌رود */
@Composable
fun Modifier.shimmer(): Modifier {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "shimmer")
    val x by t.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            tween(1100, easing = androidx.compose.animation.core.LinearEasing)
        ),
        label = "shimmerX"
    )
    val base = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant
    val hi = androidx.compose.material3.MaterialTheme.colorScheme.surface
    val brush = androidx.compose.ui.graphics.Brush.linearGradient(
        colors = listOf(base, hi, base),
        start = Offset(x * 2000f - 400f, 0f),
        end = Offset(x * 2000f + 400f, 0f)
    )
    return this.background(brush)
}

/** یک خط یا مستطیلِ اسکلتی */
@Composable
fun SkeletonBox(modifier: Modifier = Modifier) {
    Box(modifier = modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(Ds.radiusXs)).shimmer())
}

/** کارتِ اسکلتی هم‌شکل با ItemCard */
@Composable
fun SkeletonCard() {
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    androidx.compose.foundation.layout.Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(Ds.radiusMd))
            .background(cs.surface)
            .padding(Ds.spaceMd),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        SkeletonBox(Modifier.size(44.dp))
        androidx.compose.foundation.layout.Spacer(Modifier.width(12.dp))
        androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
            SkeletonBox(Modifier.fillMaxWidth(0.55f).height(14.dp))
            androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
            SkeletonBox(Modifier.fillMaxWidth(0.35f).height(11.dp))
        }
    }
}

/** چند کارت اسکلتی زیر هم (هنگام بارگذاری یک فهرست) */
@Composable
fun SkeletonList(count: Int = 4) {
    androidx.compose.foundation.layout.Column(
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
    ) { repeat(count) { SkeletonCard() } }
}

/** وقتی active است، مقیاسی که نرم بین ۱ و ۱٫۱۲ می‌تپد (برای زمان‌سنجِ رو به پایان)؛ وگرنه ۱ */
@Composable
fun pulseScale(active: Boolean): Float {
    if (!active) return 1f
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "pulse")
    val s by t.animateFloat(
        initialValue = 1f, targetValue = 1.12f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            tween(500, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            androidx.compose.animation.core.RepeatMode.Reverse
        ),
        label = "pulseS"
    )
    return s
}

/**
 * لرزش افقیِ کوتاه وقتی active تازه درست می‌شود (برای پاسخ نادرست). بار اول که صفحه ساخته می‌شود نمی‌لرزد.
 */
@Composable
fun Modifier.shakeWhen(active: Boolean): Modifier {
    val x = remember { Animatable(0f) }
    val seen = remember { booleanArrayOf(false) }
    LaunchedEffect(active) {
        if (active && seen[0]) {
            for (v in listOf(-10f, 9f, -7f, 5f, -2f, 0f)) x.animateTo(v, tween(45))
        } else {
            x.snapTo(0f)
        }
        seen[0] = true
    }
    return this.graphicsLayer { translationX = x.value }
}
