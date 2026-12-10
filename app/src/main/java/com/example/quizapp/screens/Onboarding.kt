package com.example.quizapp.screens

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.quizapp.R
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenPrimary
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * کارت‌های معرفی برنامه (آموزش ورود).
 * «دیگر نمایش داده نشود» فقط همین یک مقدار را ذخیره می‌کند؛ از تنظیمات هم می‌شود دوباره دیدش.
 */
object Onboarding {
    private const val PREFS = "app_settings"
    private const val KEY_HIDE = "onboarding_hide"

    /** true: کاربر گفته دیگر خودکار نشان داده نشود */
    fun isHidden(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_HIDE, false)

    fun setHidden(context: Context, hidden: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_HIDE, hidden).apply()
    }
}

/** یک کارت معرفی: tab شمارهٔ تبِ پررنگ در نوار کوچک (۱- یعنی هیچ‌کدام) */
private class TourStep(
    val icon: String,
    val tab: Int,
    val title: String,
    val tagline: String,
    val points: List<Pair<String, String>>
)

private const val LOGO = "logo"

/** ترتیب تب‌های پایین برنامه از راست */
private val TourTabs = listOf(
    "👩‍🏫" to "معلم",
    "🎓" to "آزمون‌ها",
    "✨" to "آزمون‌ساز",
    "🗂️" to "مدیریت"
)

private val TourSteps = listOf(
    TourStep(
        icon = LOGO, tab = -1,
        title = "به آزمون‌یار خوش آمدید",
        tagline = "با چند کارت کوتاه، بخش‌های برنامه را با هم می‌بینیم.",
        points = listOf(
            "🎓" to "آزمون بدهید و نتیجه‌تان را ببینید",
            "✨" to "آزمون بسازید؛ دستی یا با هوش مصنوعی",
            "👩‍🏫" to "اگر معلم هستید، نمره‌ها و گزارش کلاس هم اینجاست"
        )
    ),
    TourStep(
        icon = "🎓", tab = 1,
        title = "آزمون‌ها",
        tagline = "اینجا آزمون می‌دهید.",
        points = listOf(
            "📚" to "کتاب و فصل را باز کنید و یک آزمون انتخاب کنید",
            "🔄" to "آزمونِ نیمه‌تمام را از همان‌جا ادامه بدهید",
            "🔎" to "با جست‌وجو، آزمون موردنظر را سریع پیدا کنید"
        )
    ),
    TourStep(
        icon = "✨", tab = 2,
        title = "آزمون‌ساز",
        tagline = "اینجا آزمون می‌سازید یا آزمون می‌گیرید.",
        points = listOf(
            "🤖" to "از روی صفحه‌های کتاب، با هوش مصنوعی آزمون و «مرور درس» بسازید",
            "📎" to "سوال‌ها را خودتان تایپ کنید یا از PDF و عکس وارد کنید",
            "📥" to "آزمونی را که برایتان فرستاده‌اند، با فایل یا کد دریافت کنید"
        )
    ),
    TourStep(
        icon = "🗂️", tab = 3,
        title = "مدیریت",
        tagline = "اینجا کتاب‌ها و آزمون‌هایتان را مرتب می‌کنید.",
        points = listOf(
            "📚" to "کتاب و فصل بسازید، نامشان را عوض کنید یا حذف کنید",
            "🔎" to "کتاب را از اینترنت پیدا کنید یا از حافظهٔ گوشی اضافه کنید",
            "📤" to "آزمون را ویرایش کنید یا برای دیگران بفرستید"
        )
    ),
    TourStep(
        icon = "👩‍🏫", tab = 0,
        title = "معلم",
        tagline = "ابزارهای ویژهٔ معلم‌ها؛ دانش‌آموزان به آن نیازی ندارند.",
        points = listOf(
            "📥" to "نتیجهٔ آزمونِ دانش‌آموزان را بگیرید و تأیید کنید",
            "🎓" to "دفتر نمرات، گزارش کلاس و کارنامهٔ PDF",
            "📊" to "تحلیل سوال‌ها را ببینید تا بدانید کدام‌ها سخت بوده‌اند"
        )
    )
)

/**
 * پنجرهٔ تمام‌صفحهٔ معرفی. آخرین کارت دربارهٔ «تنظیمات ← آموزش برنامه» توضیح می‌دهد و بعد از آن تیک «دیگر نمایش داده نشود» می‌آید.
 * onFinish(dontShowAgain) هنگام بسته‌شدن صدا زده می‌شود (با «شروع»، «رد کردن» یا دکمهٔ برگشت).
 */
@Composable
fun OnboardingDialog(initialDontShow: Boolean, onFinish: (dontShowAgain: Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val pageCount = TourSteps.size + 1
    val lastPage = pageCount - 1
    val pager = rememberPagerState(pageCount = { pageCount })
    var dontShow by rememberSaveable { mutableStateOf(initialDontShow) }
    val onLast = pager.currentPage == lastPage

    fun goTo(page: Int) {
        scope.launch { pager.animateScrollToPage(page.coerceIn(0, lastPage)) }
    }

    Dialog(
        // دکمهٔ برگشت: اول به کارت آخر (که توضیح و تیک دارد) می‌رود؛ همان‌جا بسته می‌شود
        onDismissRequest = { if (onLast) onFinish(dontShow) else goTo(lastPage) },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = cs.background) {
            Column(modifier = Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = Ds.spaceLg)) {
                // «رد کردن» تا کارت آخر می‌پرد تا کاربر توضیح تنظیمات و تیک را ببیند
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(Modifier.weight(1f))
                    if (!onLast) {
                        TextButton(onClick = { goTo(lastPage) }) {
                            Text("رد کردن", fontSize = Ds.fsBody, color = cs.onSurfaceVariant)
                        }
                    }
                }

                HorizontalPager(
                    state = pager,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    pageSpacing = Ds.spaceLg
                ) { page ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                // کارتی که از صفحه بیرون می‌رود کم‌کم محو می‌شود
                                val shift = (pager.currentPage - page) + pager.currentPageOffsetFraction
                                alpha = 1f - (abs(shift) * 0.7f).coerceIn(0f, 1f)
                            }
                            .verticalScroll(rememberScrollState())
                    ) {
                        if (page < TourSteps.size) {
                            TourPage(TourSteps[page])
                        } else {
                            FinalPage(dontShow = dontShow, onToggle = { dontShow = it })
                        }
                    }
                }

                Spacer(Modifier.height(Ds.spaceMd))
                Dots(count = pageCount, current = pager.currentPage)
                Spacer(Modifier.height(Ds.spaceLg))

                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = Ds.spaceLg),
                    horizontalArrangement = Arrangement.spacedBy(Ds.spaceMd),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (pager.currentPage > 0) {
                        OutlinedButton(
                            onClick = { goTo(pager.currentPage - 1) },
                            modifier = Modifier.weight(0.4f).heightIn(min = 52.dp),
                            shape = MaterialTheme.shapes.medium
                        ) { Text("قبلی", fontSize = Ds.fsBody) }
                    }
                    Button(
                        onClick = { if (onLast) onFinish(dontShow) else goTo(pager.currentPage + 1) },
                        modifier = Modifier.weight(0.6f).heightIn(min = 52.dp),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = cs.tertiaryContainer,
                            contentColor = cs.onTertiaryContainer
                        )
                    ) {
                        Text(
                            if (onLast) "شروع" else "بعدی",
                            fontSize = Ds.fsTitle,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/** کارت معرفی یک بخش: تصویر بالا، عنوان، یک جملهٔ کوتاه و سه نکته */
@Composable
private fun TourPage(step: TourStep) {
    val cs = MaterialTheme.colorScheme
    TourHero(icon = step.icon, tab = step.tab, height = 190)
    Spacer(Modifier.height(Ds.spaceXl))
    Text(
        step.title,
        fontSize = Ds.fsHero,
        fontWeight = FontWeight.Bold,
        color = cs.onSurface,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Start
    )
    Spacer(Modifier.height(Ds.spaceXs))
    Text(
        step.tagline,
        fontSize = Ds.fsTitle,
        lineHeight = 24.sp,
        color = cs.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(Ds.spaceLg))
    step.points.forEach { (icon, text) ->
        TourPoint(icon, text)
        Spacer(Modifier.height(Ds.spaceSm))
    }
    Spacer(Modifier.height(Ds.spaceSm))
}

/** کارت آخر: راهنمای برگشت به آموزش از تنظیمات، و بعد از آن تیک «دیگر نمایش داده نشود» */
@Composable
private fun FinalPage(dontShow: Boolean, onToggle: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    TourHero(icon = "⚙️", tab = -2, height = 150)
    Spacer(Modifier.height(Ds.spaceXl))
    Text(
        "آماده‌اید!",
        fontSize = Ds.fsHero,
        fontWeight = FontWeight.Bold,
        color = cs.onSurface,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(Ds.spaceXs))
    // این جمله باید قبل از تیک باشد
    Text(
        "هر زمان دوباره آموزش خواستید، بالای صفحه روی تنظیمات بزنید؛ «آموزش برنامه» اولین گزینه است.",
        fontSize = Ds.fsTitle,
        lineHeight = 24.sp,
        color = cs.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(Ds.spaceLg))
    SettingsHint()
    Spacer(Modifier.height(Ds.spaceLg))

    val shape = RoundedCornerShape(Ds.radiusMd)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(animSel(dontShow, cs.primaryContainer, Color.Transparent))
            .border(Ds.borderThin, animSel(dontShow, cs.primary, cs.outlineVariant), shape)
            .clickable { onToggle(!dontShow) }
            .padding(horizontal = Ds.spaceMd, vertical = Ds.spaceSm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = dontShow, onCheckedChange = null)
        Spacer(Modifier.width(Ds.spaceMd))
        Text(
            "دیگر نمایش داده نشود",
            fontSize = Ds.fsBody,
            fontWeight = if (dontShow) FontWeight.Bold else FontWeight.Normal,
            color = cs.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
    Spacer(Modifier.height(Ds.spaceSm))
}

/** نمونهٔ کوچکِ مسیر: دکمهٔ تنظیمات ← «آموزش برنامه» (اولین گزینه) */
@Composable
private fun SettingsHint() {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(Ds.radiusLg)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cs.surface)
            .border(Ds.borderThin, cs.outlineVariant, shape)
            .padding(Ds.spaceMd),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(CircleShape).background(cs.surfaceVariant),
            contentAlignment = Alignment.Center
        ) { AliveIcon("⚙️", size = 18, color = cs.onSurfaceVariant) }
        Spacer(Modifier.width(Ds.spaceMd))
        Text("←", fontSize = Ds.fsLarge, color = cs.outline)
        Spacer(Modifier.width(Ds.spaceMd))
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(Ds.radiusSm))
                .background(cs.primaryContainer)
                .padding(horizontal = Ds.spaceMd, vertical = Ds.spaceSm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AliveIcon("🎓", size = 18, color = cs.primary)
            Spacer(Modifier.width(Ds.spaceSm))
            Text(
                "آموزش برنامه",
                fontSize = Ds.fsBody,
                fontWeight = FontWeight.Bold,
                color = cs.onPrimaryContainer,
                modifier = Modifier.weight(1f)
            )
            Pill("اولین گزینه", cs.primary, cs.onPrimary)
        }
    }
}

/** بالای هر کارت: زمینهٔ رنگیِ گرادیانی، نشان بزرگ و نوار کوچک چهار تب پایین (تبِ همین کارت پررنگ) */
@Composable
private fun TourHero(icon: String, tab: Int, height: Int) {
    val shape = RoundedCornerShape(Ds.radiusXl)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(GreenPrimary, GreenDark)))
    ) {
        // دایره‌های محو برای زیبایی
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = (-28).dp, y = (-36).dp)
                .size(130.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 24.dp, y = 34.dp)
                .size(110.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.07f))
        )
        val showStrip = tab >= -1
        Box(
            modifier = Modifier
                .align(if (showStrip) Alignment.TopCenter else Alignment.Center)
                .padding(top = if (showStrip) 24.dp else 0.dp)
                .size(84.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            if (icon == LOGO) {
                Image(
                    painter = painterResource(id = R.drawable.ic_app_logo),
                    contentDescription = null,
                    modifier = Modifier.size(56.dp)
                )
            } else {
                AliveIcon(icon, size = 40, color = Color.White)
            }
        }
        if (showStrip) {
            Box(
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)
            ) { TabStrip(active = tab) }
        }
    }
}

/** نمونهٔ کوچک نوار تب‌های پایین برنامه */
@Composable
private fun TabStrip(active: Int) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.16f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TourTabs.forEachIndexed { i, (icon, label) ->
            val on = i == active
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (on) Color.White else Color.Transparent)
                    .padding(horizontal = if (on) 12.dp else 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AliveIcon(
                    icon, size = 16, animated = false,
                    color = if (on) GreenPrimary else Color.White.copy(alpha = 0.9f)
                )
                if (on) {
                    Spacer(Modifier.width(6.dp))
                    Text(label, fontSize = Ds.fsCaption, fontWeight = FontWeight.Bold, color = GreenPrimary, maxLines = 1)
                }
            }
        }
    }
}

/** یک نکته: نشان گرد + یک جملهٔ کوتاه */
@Composable
private fun TourPoint(icon: String, text: String) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Ds.radiusMd))
            .background(cs.surfaceVariant.copy(alpha = 0.6f))
            .padding(Ds.spaceMd),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(CircleShape).background(cs.primaryContainer),
            contentAlignment = Alignment.Center
        ) { AliveIcon(icon, size = 18, color = cs.primary) }
        Spacer(Modifier.width(Ds.spaceMd))
        Text(
            text,
            fontSize = Ds.fsBody,
            lineHeight = 22.sp,
            color = cs.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

/** نقطه‌های پایین؛ نقطهٔ کارت فعلی کشیده و پررنگ می‌شود */
@Composable
private fun Dots(count: Int, current: Int) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (i in 0 until count) {
            val on = i == current
            val w by animateDpAsState(if (on) 24.dp else 8.dp, tween(220), label = "dotW")
            val c by animateColorAsState(if (on) cs.primary else cs.outlineVariant, tween(220), label = "dotC")
            Box(modifier = Modifier.padding(horizontal = 3.dp).height(8.dp).width(w).clip(CircleShape).background(c))
        }
    }
}
