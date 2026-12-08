package com.example.quizapp.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.sp
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text as M3Text
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.graphics.vector.ImageVector

/** نوشته‌های کوتاه‌تر از این تعداد حرف، هرگز دو خطی نمی‌شوند؛ به‌جایش کوچک می‌شوند */
private const val SHORT_TEXT_MAX = 34
private const val MEDIUM_TEXT_MAX = 64
private const val MIN_SCALE = 0.55f
/** نوشتهٔ متوسط (عنوان کارت، برچسب بلند) تا این اندازه کوچک می‌شود؛ بعدش به‌جای ریز شدن، با … کوتاه می‌شود */
private const val MIN_SCALE_MEDIUM = 0.72f

/**
 * جایگزین Text در همهٔ صفحه‌ها: وقتی اندازهٔ نوشته‌ها (تنظیمات) بزرگ می‌شود و یک نوشتهٔ کوتاه
 * (نام دکمه، برچسب، عنوان کادر) در جای خودش جا نمی‌شود، به‌جای رفتن به خط دوم کوچک‌تر می‌شود تا در یک خط جا شود.
 * متن‌های بلند (پاراگراف، سوال، توضیح) مثل قبل چند خطی می‌مانند.
 */
@Composable
private fun TextCore(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current
) {
    // شکلکِ ابتدای نوشته («✅ درست»، «📤 ارسال ...») اگر آیکن برداری دارد، به‌صورت آیکن هم‌خط با نوشته کشیده می‌شود
    val token = text.takeWhile { !it.isWhitespace() }
    val leadVec: ImageVector? = if (token.isNotEmpty() && token.length < text.length) vectorFor(token) else null
    val body = if (leadVec != null) text.substring(token.length).trimStart() else text
    val tint = when {
        color != Color.Unspecified -> color
        style.color != Color.Unspecified -> style.color
        else -> LocalContentColor.current
    }
    val annotated = remember(body, leadVec) {
        if (leadVec == null) AnnotatedString(body)
        else buildAnnotatedString { appendInlineContent("lead", "\u2022"); append(" "); append(body) }
    }
    fun inl(size: TextUnit): Map<String, InlineTextContent> =
        if (leadVec == null) emptyMap() else mapOf(
            "lead" to InlineTextContent(
                Placeholder(size * 1.15f, size * 1.15f, PlaceholderVerticalAlign.TextCenter)
            ) { Icon(leadVec, contentDescription = null, tint = tint, modifier = Modifier.fillMaxSize()) }
        )
    val base: TextUnit = if (fontSize != TextUnit.Unspecified) fontSize else style.fontSize
    val iconSize: TextUnit = if (base != TextUnit.Unspecified && base.type == TextUnitType.Sp) base else 14.sp
    val eligible = softWrap && (maxLines == Int.MAX_VALUE || maxLines == 1) &&
        body.length <= MEDIUM_TEXT_MAX && !body.contains('\n') &&
        base != TextUnit.Unspecified && base.type == TextUnitType.Sp

    if (!eligible) {
        M3Text(
            text = annotated, inlineContent = inl(iconSize), modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle,
            fontWeight = fontWeight, fontFamily = fontFamily, letterSpacing = letterSpacing,
            textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight,
            overflow = overflow, softWrap = softWrap, maxLines = maxLines,
            onTextLayout = { onTextLayout?.invoke(it) }, style = style
        )
        return
    }

    val minScale = if (body.length <= SHORT_TEXT_MAX) MIN_SCALE else MIN_SCALE_MEDIUM
    var scale by remember(body, base) { mutableFloatStateOf(1f) }
    // اگر حتی با کوچک‌ترین اندازه در یک خط جا نشد و برای نوشته محدودیت خط نگذاشته‌اند (مثل سوال و گزینه)،
    // نوشته هرگز با «…» بریده نمی‌شود؛ با اندازهٔ اصلی چندخطی و کامل نمایش داده می‌شود.
    var wrapFully by remember(body, base) { mutableStateOf(false) }
    if (wrapFully) {
        M3Text(
            text = annotated, inlineContent = inl(iconSize), modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle,
            fontWeight = fontWeight, fontFamily = fontFamily, letterSpacing = letterSpacing,
            textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight,
            overflow = TextOverflow.Clip, softWrap = true, maxLines = Int.MAX_VALUE,
            onTextLayout = { onTextLayout?.invoke(it) }, style = style
        )
        return
    }
    M3Text(
        text = annotated, inlineContent = inl((base.value * scale).sp), modifier = modifier, color = color,
        fontSize = (base.value * scale).sp,
        fontStyle = fontStyle, fontWeight = fontWeight, fontFamily = fontFamily, letterSpacing = letterSpacing,
        textDecoration = textDecoration, textAlign = textAlign,
        // ارتفاع خط ثابت، با کوچک شدن نوشته به‌هم نمی‌ریزد
        lineHeight = if (lineHeight != TextUnit.Unspecified) (lineHeight.value * scale).sp else lineHeight,
        overflow = if (scale <= minScale && maxLines == 1) TextOverflow.Ellipsis else TextOverflow.Clip, softWrap = false, maxLines = 1,
        onTextLayout = {
            if (it.didOverflowWidth) {
                if (scale > minScale) scale = (scale * 0.92f).coerceAtLeast(minScale)
                else if (maxLines == Int.MAX_VALUE) wrapFully = true
            }
            onTextLayout?.invoke(it)
        },
        style = style
    )
}

/** نسخهٔ متن رنگی/قالب‌دار؛ بدون تغییر رفتار */
@Composable
fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current
) {
    M3Text(
        text = text, modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle,
        fontWeight = fontWeight, fontFamily = fontFamily, letterSpacing = letterSpacing,
        textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight,
        overflow = overflow, softWrap = softWrap, maxLines = maxLines,
        onTextLayout = { onTextLayout?.invoke(it) }, style = style
    )
}

/**
 * ارقام لاتین نوشته‌های رابط را فارسی می‌کند. اگر نوشته حرف لاتین دارد (نشانی، نام فایل، v116، A4، فرمول)
 * دست نمی‌خورد تا چیزی خراب نشود. نوشتهٔ تایپ‌شدهٔ کاربر در کادر ورودی از اینجا رد نمی‌شود.
 */
internal fun autoFa(s: String): String {
    var hasDigit = false
    for (c in s) {
        if (c in 'A'..'Z' || c in 'a'..'z') return s
        if (c in '0'..'9') hasDigit = true
    }
    if (!hasDigit) return s
    val sb = StringBuilder(s.length)
    for (c in s) sb.append(if (c in '0'..'9') '\u06F0' + (c - '0') else c)
    return sb.toString()
}

@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current
) {
    TextCore(
        text = autoFa(text), modifier = modifier, color = color, fontSize = fontSize, fontStyle = fontStyle,
        fontWeight = fontWeight, fontFamily = fontFamily, letterSpacing = letterSpacing,
        textDecoration = textDecoration, textAlign = textAlign, lineHeight = lineHeight,
        overflow = overflow, softWrap = softWrap, maxLines = maxLines, onTextLayout = onTextLayout, style = style
    )
}
