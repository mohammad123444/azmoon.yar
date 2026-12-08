# v114 بیلد خودکار و وارسی ساختار کد

- .github/workflows/compile-check.yml: روی هر push و pull request، اول وارسی ساختار (چند ثانیه) و بعد کامپایل واقعی `assembleDebug` اجرا می‌شود و APK دیباگ به‌عنوان خروجی می‌ماند
- tools/check-structure.py: تعادل پرانتز، آکولاد و کروشه و بسته‌بودن رشته‌ها را در همهٔ فایل‌های Kotlin وارسی می‌کند (بدون نیاز به اندروید SDK). جای کامپایل را نمی‌گیرد ولی اشتباه ویرایش دستی را سریع می‌گیرد؛ محلی هم اجرا می‌شود: `python3 tools/check-structure.py`
- توجه: README به workflow «Build APK» اشاره می‌کند که در این پوشه نیست. اگر آن workflow از قبل در مخزن هست و روی هر push کامپایل می‌کند، compile-check.yml را حذف کنید و فقط مرحلهٔ structure را به آن اضافه کنید
