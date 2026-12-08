package com.example.quizapp.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * دکمهٔ «انتخاب تصادفی»: مهرهٔ شماره‌دارِ منچ. با لمس، مهره سه بار می‌پرد و می‌چرخد،
 * عددش چند لحظه تند عوض می‌شود و روی تعداد سوال‌های انتخاب‌شده می‌ایستد.
 * onPick درست هنگام لمس صدا زده می‌شود (انتخاب تازه انجام می‌شود).
 */
@Composable
fun RandomPawnButton(number: Int, onPick: () -> Unit, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val hop = remember { Animatable(0f) }
    val spin = remember { Animatable(0f) }
    var shown by remember { mutableIntStateOf(1) }
    var rolling by remember { mutableStateOf(false) }
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    val pawn = com.example.quizapp.ui.theme.GreenPrimary

    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .border(1.dp, cs.outline, androidx.compose.material3.MaterialTheme.shapes.small)
            .bouncyClickable(androidx.compose.material3.MaterialTheme.shapes.small) {
            if (!rolling) {
                rolling = true
                onPick()
                scope.launch {
                    // پریدن سه‌باره
                    launch {
                        repeat(3) {
                            hop.animateTo(1f, tween(130, easing = FastOutSlowInEasing))
                            hop.animateTo(0f, tween(130, easing = FastOutSlowInEasing))
                        }
                    }
                    launch {
                        spin.snapTo(0f)
                        spin.animateTo(360f, tween(780, easing = FastOutSlowInEasing))
                    }
                    // عددِ در حال چرخش
                    val rnd = java.util.Random()
                    val top = maxOf(number, 9)
                    repeat(11) {
                        shown = 1 + rnd.nextInt(top)
                        delay(65)
                    }
                    delay(60)
                    rolling = false
                }
            }
        },
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(40.dp).graphicsLayer {
                translationY = -14.dp.toPx() * hop.value
                rotationY = spin.value
            },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(40.dp)) {
                val w = size.width
                val h = size.height
                val shadow = Color.Black.copy(alpha = 0.14f)
                // سایه و پایه
                drawOval(shadow, topLeft = Offset(w * 0.12f, h * 0.86f), size = Size(w * 0.76f, h * 0.12f))
                drawOval(pawn, topLeft = Offset(w * 0.14f, h * 0.76f), size = Size(w * 0.72f, h * 0.18f))
                // بدنهٔ ذوزنقه‌ای
                val body = Path().apply {
                    moveTo(w * 0.36f, h * 0.38f)
                    lineTo(w * 0.64f, h * 0.38f)
                    lineTo(w * 0.80f, h * 0.82f)
                    lineTo(w * 0.20f, h * 0.82f)
                    close()
                }
                drawPath(body, pawn)
                // سر
                drawCircle(pawn, radius = w * 0.20f, center = Offset(w * 0.5f, h * 0.24f))
                drawCircle(Color.White.copy(alpha = 0.30f), radius = w * 0.07f, center = Offset(w * 0.43f, h * 0.18f))
            }
            Text(
                com.example.quizapp.GradeFmt.fa((if (rolling) shown else number).toString()),
                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                modifier = Modifier.graphicsLayer { translationY = 6.dp.toPx() }
            )
        }
        Text(
            "انتخاب تصادفی", fontSize = Ds.fsSmall, fontWeight = FontWeight.Medium,
            color = cs.primary, maxLines = 1, softWrap = false
        )
    }
}
