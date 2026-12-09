package com.example.quizapp.screens

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.ui.theme.Danger
import com.example.quizapp.ui.theme.GreenPrimary
import kotlin.math.PI
import kotlin.math.sin

/**
 * آیکون‌های پویا: به‌جای دکمه‌های نوشته‌دار (ویرایش، ارسال، ...) یک آیکونِ زنده.
 * یک ساعتِ مشترک برای کل برنامه می‌چرخد (فقط یک انیمیشن)، هر آیکون با فاز و حرکتِ خودش از آن می‌خواند
 * و فقط در مرحلهٔ کشیدن (graphicsLayer) عوض می‌شود؛ پس فهرست‌های بلند سنگین نمی‌شوند.
 */

/** حرکت آرام هر آیکون */
enum class AliveMotion { PULSE, WIGGLE, FLOAT, SHAKE, SWAY }

/** ساعت مشترک ۰ تا ۱ که مدام تکرار می‌شود */
val LocalAliveClock = staticCompositionLocalOf<State<Float>> { mutableStateOf(0f) }

/**
 * ساعت مشترک را برای همهٔ صفحه‌ها فراهم می‌کند.
 * برای صرفه‌جویی در باتری ساعت دائماً نمی‌چرخد: فقط چند ثانیه بعد از شروع برنامه یا هر لمس حرکت می‌کند
 * و بعد می‌ایستد (صفحه ساکن می‌شود و دیگر هر فریم دوباره کشیده نمی‌شود).
 * اگر انیمیشن‌های گوشی خاموش یا «صرفه‌جویی باتری» روشن باشد اصلاً حرکت نمی‌کند.
 */
@Composable
fun ProvideAliveClock(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val reduced = remember {
        try {
            val off = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
            val pm = context.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
            off || pm.isPowerSaveMode
        } catch (e: Exception) {
            false
        }
    }
    if (reduced) {
        content()
        return
    }
    val phase = remember { mutableStateOf(0f) }
    var kick by remember { mutableStateOf(0) }
    val lastKick = remember { longArrayOf(0L) }
    LaunchedEffect(kick) {
        // دو دور کامل (حدود ۷ ثانیه) و بعد توقف کامل
        val start = phase.value % 1f
        val a = androidx.compose.animation.core.Animatable(start)
        a.animateTo(start + 2f, tween(7200, easing = LinearEasing)) { phase.value = value % 1f }
    }
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        val now = System.currentTimeMillis()
                        if (now - lastKick[0] > 6000L) {
                            lastKick[0] = now
                            kick++
                        }
                    }
                }
            }
    ) {
        CompositionLocalProvider(LocalAliveClock provides phase, content = content)
    }
}

/** نوع حرکت مناسب هر شکلک */
fun aliveMotionFor(icon: String): AliveMotion = when {
    icon.startsWith("✏") || icon.startsWith("📝") || icon.startsWith("🔍") || icon.startsWith("🔎") -> AliveMotion.WIGGLE
    icon.startsWith("📤") || icon.startsWith("📥") || icon.startsWith("▲") || icon.startsWith("⬆") -> AliveMotion.FLOAT
    icon.startsWith("🗑") || icon.startsWith("✕") || icon.startsWith("❌") -> AliveMotion.SHAKE
    icon.startsWith("📋") || icon.startsWith("🗒") || icon.startsWith("📎") || icon.startsWith("▼") || icon.startsWith("🔗") -> AliveMotion.SWAY
    else -> AliveMotion.PULSE
}

/** شکلکِ زنده (بدون دکمه): آیکن برداریِ مدرن (یا ایموجی اگر نگاشتی نداشته باشد)؛ animated=false یعنی ساکن */
@Composable
fun AliveIcon(
    icon: String,
    modifier: Modifier = Modifier,
    size: Int = 20,
    color: Color = Color.Unspecified,
    motion: AliveMotion = aliveMotionFor(icon),
    animated: Boolean = true
) {
    val clock = LocalAliveClock.current
    val offset = remember(icon) { ((icon.hashCode() and 0x7fffffff) % 100) / 100f }
    val vec = remember(icon) { vectorFor(icon) }
    val moving = modifier.graphicsLayer {
        if (!animated) return@graphicsLayer
        val p = (clock.value + offset) % 1f
        val s = sin(p * 2f * PI.toFloat())
        when (motion) {
            AliveMotion.PULSE -> { val k = 1f + 0.05f * s; scaleX = k; scaleY = k }
            AliveMotion.WIGGLE -> rotationZ = 7f * s
            AliveMotion.FLOAT -> translationY = -2.dp.toPx() * s
            AliveMotion.SHAKE -> rotationZ = 6f * sin(p * 4f * PI.toFloat()) * (if (p < 0.25f) 1f else 0.2f)
            AliveMotion.SWAY -> translationX = 2.dp.toPx() * s
        }
    }
    if (vec != null) {
        androidx.compose.material3.Icon(
            imageVector = vec,
            contentDescription = null,
            modifier = moving.size((size * 1.1f).dp),
            tint = if (color == Color.Unspecified) androidx.compose.material3.LocalContentColor.current else color
        )
    } else {
        Text(icon, fontSize = size.sp, color = color, modifier = moving)
    }
}

/** رنگ‌بندی دکمهٔ آیکونی */
enum class IconTone { TONAL, PRIMARY, DANGER, PLAIN }

/**
 * دکمهٔ آیکونیِ گرد. label فقط برای دسترس‌پذیری (TalkBack) است و دیده نمی‌شود.
 * با لمس، فنری کوچک می‌شود و برمی‌گردد؛ در حالت بیکار آرام تکان می‌خورد.
 */
@Composable
fun IconAction(
    icon: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: IconTone = IconTone.TONAL,
    enabled: Boolean = true,
    size: Dp = 36.dp,
    iconSize: Int = 18
) {
    val cs = MaterialTheme.colorScheme
    val bg = when (tone) {
        IconTone.TONAL -> cs.surfaceVariant
        IconTone.PRIMARY -> GreenPrimary
        IconTone.DANGER -> Danger.copy(alpha = 0.12f)
        IconTone.PLAIN -> Color.Transparent
    }
    val fg = when (tone) {
        IconTone.PRIMARY -> Color.White
        IconTone.DANGER -> Danger
        else -> cs.onSurfaceVariant
    }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(
        if (pressed) 0.78f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "iconPress"
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { scaleX = press; scaleY = press }
            .alpha(if (enabled) 1f else 0.38f)
            .clip(CircleShape)
            .background(bg)
            .clickable(
                interactionSource = source,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick
            )
            .semantics { contentDescription = label; role = Role.Button },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.clearAndSetSemantics { }) {
            AliveIcon(icon, size = iconSize, color = fg, motion = if (enabled) aliveMotionFor(icon) else AliveMotion.PULSE)
        }
    }
}

/**
 * دکمهٔ متنیِ کوچک (جایگزین IconAction در آزمون‌ساز): فقط نوشته، همان رنگ‌بندی و حالت فنری.
 * نوشتهٔ بلند خودکار کوچک می‌شود تا دو خطی نشود.
 */
@Composable
fun TextAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: IconTone = IconTone.TONAL,
    enabled: Boolean = true,
    height: Dp = 40.dp
) {
    val cs = MaterialTheme.colorScheme
    val bg = when (tone) {
        IconTone.TONAL -> cs.surfaceVariant
        IconTone.PRIMARY -> GreenPrimary
        IconTone.DANGER -> Danger.copy(alpha = 0.12f)
        IconTone.PLAIN -> Color.Transparent
    }
    val fg = when (tone) {
        IconTone.PRIMARY -> Color.White
        IconTone.DANGER -> Danger
        IconTone.PLAIN -> cs.primary
        else -> cs.onSurfaceVariant
    }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(
        if (pressed) 0.94f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "textPress"
    )
    Box(
        modifier = modifier
            .heightIn(min = height)
            .graphicsLayer { scaleX = press; scaleY = press }
            .alpha(if (enabled) 1f else 0.38f)
            .clip(MaterialTheme.shapes.small)
            .background(bg)
            .clickable(
                interactionSource = source,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = Ds.spaceMd)
            .semantics { role = Role.Button },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = Ds.fsBody, fontWeight = FontWeight.Bold, color = fg, maxLines = 1)
    }
}

/** دکمهٔ آیکونیِ پهن (مثلاً «ذخیره» در پایین ویرایشگر): فقط آیکون، کل عرض */
@Composable
fun IconActionWide(
    icon: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: IconTone = IconTone.PRIMARY,
    enabled: Boolean = true,
    height: Dp = 52.dp,
    iconSize: Int = 24
) {
    val cs = MaterialTheme.colorScheme
    val bg = if (tone == IconTone.PRIMARY) GreenPrimary else cs.surfaceVariant
    val fg = if (tone == IconTone.PRIMARY) Color.White else cs.onSurfaceVariant
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(
        if (pressed) 0.97f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "widePress"
    )
    Box(
        modifier = modifier
            .heightIn(min = height)
            .graphicsLayer { scaleX = press; scaleY = press }
            .alpha(if (enabled) 1f else 0.38f)
            .clip(MaterialTheme.shapes.medium)
            .background(bg)
            .clickable(
                interactionSource = source,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick
            )
            .semantics { contentDescription = label; role = Role.Button },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.clearAndSetSemantics { }) { AliveIcon(icon, size = iconSize, color = fg) }
    }
}

/** ردیفی از دکمه‌های آیکونیِ کنار هم (برای انتهای کارت) */
@Composable
fun IconRow(content: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
    ) { content() }
}
