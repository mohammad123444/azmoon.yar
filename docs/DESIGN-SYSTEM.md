# راهنمای یکدستی ظاهر (Design System)

همهٔ اندازه‌ها فقط از شیء `Ds` (فایل `screens/DesignSystem.kt`) خوانده می‌شوند. عدد دستی ننویسید.

| دسته | توکن‌ها |
|---|---|
| گوشه | `radiusXs` 8 · `radiusSm` 12 · `radiusMd` 16 · `radiusLg` 20 · `radiusXl` 24 |
| فاصله | `spaceXs` 4 · `spaceSm` 8 · `spaceMd` 12 · `spaceLg` 16 · `spaceXl` 24 |
| متن | `fsCaption` 12 · `fsSmall` 13 · `fsBody` 14 · `fsTitle` 16 · `fsHeading` 18 · `fsLarge` 20 · `fsXl` 22 · `fsHero` 26 |
| کادر | `borderThin` 1 · `borderSelected` 2 |
| سایه | `elevCard` 1 · `elevRaised` 4 · `headerElevation` 3 · `barElevation` 8 |

قواعد:
- رنگ‌ها فقط از `MaterialTheme.colorScheme` (نه `Color(0x...)` در صفحه‌ها).
- آیکن‌ها فقط از طریق `AliveIcon` / `IconBadge`: نام ایموجی در `AppIcons.kt` (`vectorFor`) به آیکن برداریِ خطی نگاشته می‌شود؛ ایموجیِ بدون نگاشت همان ایموجی می‌ماند. `Text(icon)` ننویسید.
- کارت، دکمه و دیالوگ جدید نسازید؛ از `UiKit.kt` و `DesignSystem.kt` استفاده کنید.
- قبل از ارسال نسخه: `bash tools/check-design.sh`
- فونت: وزیرمتن از `assets/fonts` (در `ui/theme/Theme.kt` بارگذاری می‌شود؛ نبودنش فقط یعنی فونت سیستم).
- ارقام: `Text` همهٔ صفحه‌ها (`AutoText.kt`) ارقام لاتین را فارسی می‌کند، مگر نوشته حرف لاتین داشته باشد. برای رقم لاتینِ عمدی، حرف لاتین کنارش بگذارید یا از `RichText` استفاده کنید.
- رنگ تأکید (کهربایی): `colorScheme.tertiaryContainer` با `onTertiaryContainer` فقط برای دکمهٔ اصلیِ هر صفحه (آزمون‌ساز، ارسال). بقیهٔ دکمه‌ها سبز می‌مانند. `colorScheme.tertiary` برای متن برجسته.
- شکلکِ ابتدای نوشته: اگر `Text("✅ درست")` با ایموجیِ دارای نگاشت (AppIcons.kt) شروع شود، خودکار به آیکن برداریِ هم‌رنگ و هم‌اندازهٔ نوشته تبدیل می‌شود. ایموجی وسط یا آخر جمله (مثل «🏆» تشویق) دست نمی‌خورد.
