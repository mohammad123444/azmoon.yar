package com.example.quizapp

import com.example.quizapp.screens.Onboarding
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// کارت‌های معرفی: تیک «دیگر نمایش داده نشود» ماندگار است و با ذخیرهٔ تنظیمات یا بازیابی پشتیبان پاک نمی‌شود
@RunWith(RobolectricTestRunner::class)
class OnboardingTest {
    @Test
    fun hideFlagRoundTrip() {
        Chk.reset()
        val c = newCtx("onboarding")
        check("shown by default", !Onboarding.isHidden(c))
        Onboarding.setHidden(c, true)
        check("hidden after tick", Onboarding.isHidden(c))
        Onboarding.setHidden(c, false)
        check("shown again after untick", !Onboarding.isHidden(c))
        Chk.assertNone()
    }

    @Test
    fun settingsSaveAndRestoreKeepFlag() {
        Chk.reset()
        val c = newCtx("onboarding-settings")
        Onboarding.setHidden(c, true)
        AppSettings.save(c, AppSettingsState(fontLevel = 2, palette = 1))
        check("flag kept after save", Onboarding.isHidden(c))
        AppSettings.importRaw(c, AppSettings.exportRaw(c))
        check("flag kept after restore", Onboarding.isHidden(c))
        Chk.assertNone()
    }
}
