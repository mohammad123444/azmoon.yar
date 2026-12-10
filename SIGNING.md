# ساخت کلید امضا (یک بار)

۱) کلید را بسازید (یکی از دو راه):
 - کامپیوتر: `keytool -genkeypair -v -keystore release.jks -alias azmoonyar -keyalg RSA -keysize 2048 -validity 10000` سپس `base64 -w0 release.jks` (در مک: `base64 -i release.jks`)
 - فقط گوشی: در GitHub ← Actions ← «Make keystore» ← Run workflow؛ بعد Artifact «keystore-ONE-TIME» را بگیرید.
۲) در GitHub ← Settings ← Secrets and variables ← Actions چهار Secret بسازید:
   `RELEASE_KEYSTORE_B64` (متن base64)، `RELEASE_STORE_PASSWORD`، `RELEASE_KEY_ALIAS`، `RELEASE_KEY_PASSWORD`
۳) workflow «CI» را اجرا کنید؛ خروجی Artifact با نام `AzmoonYar-release` است.
۴) فایل `release.jks` و رمزها را جای امن (دو جا) نگه دارید. اگر گم شود، دیگر نمی‌توانید به‌روزرسانی بدهید.
۵) پاک‌کردن Artifact «keystore-ONE-TIME» و فایل `make-keystore.yml`.
