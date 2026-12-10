package com.example.quizapp.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext

private fun Context.activityOrNull(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/**
 * تا وقتی [enabled] است، اسکرین‌شات و ضبط صفحه (و پیش‌نمایشِ برنامه در لیست اخیر) بسته می‌شود (FLAG_SECURE).
 * با خروج از صفحه یا false شدن، قفل برداشته می‌شود.
 */
@Composable
fun SecureWindow(enabled: Boolean = true) {
    val context = LocalContext.current
    DisposableEffect(enabled) {
        val window = context.activityOrNull()?.window
        if (enabled) window?.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { if (enabled) window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}
