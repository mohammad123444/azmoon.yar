package com.example.quizapp.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// فونت پیش‌فرض سیستم (پشتیبانی از فارسی). فاصلهٔ حروف صفر است تا حروف فارسی از هم جدا نشوند.
private val base = Typography()

/** family خالی = فونت سیستم (اگر فایل فونت در assets/fonts نبود) */
fun appTypography(family: FontFamily?): Typography {
    fun TextStyle.fa(): TextStyle = copy(letterSpacing = 0.sp, fontFamily = family ?: fontFamily)
    return Typography(
    displayLarge = base.displayLarge.fa(),
    displayMedium = base.displayMedium.fa(),
    displaySmall = base.displaySmall.fa(),
    headlineLarge = base.headlineLarge.fa(),
    headlineMedium = base.headlineMedium.fa(),
    headlineSmall = base.headlineSmall.fa().copy(fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.fa().copy(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.fa().copy(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.fa(),
    bodyLarge = base.bodyLarge.fa().copy(lineHeight = 26.sp),
    bodyMedium = base.bodyMedium.fa().copy(lineHeight = 22.sp),
    bodySmall = base.bodySmall.fa(),
    labelLarge = base.labelLarge.fa(),
    labelMedium = base.labelMedium.fa(),
    labelSmall = base.labelSmall.fa()
)
}
