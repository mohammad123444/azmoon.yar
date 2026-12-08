# قاعده‌های R8 برای آزمون‌یار
# برنامه Gson/kotlinx-serialization ندارد؛ JSON با org.json دستی خوانده و نوشته می‌شود،
# پس بازتابِ دادهٔ ذخیره‌شده در کار نیست. تنها نیاز واقعی، پل جاوااسکریپتِ نمایش فرمول‌هاست.

# خط‌های stack trace در گزارش خطا (CrashReport.kt) خوانا بمانند
-keepattributes SourceFile,LineNumberTable,*Annotation*
-renamesourcefileattribute SourceFile

# متدهای @JavascriptInterface را WebView با نام صدا می‌زند؛ اگر نامشان عوض یا حذف شود فرمول‌ها ارتفاع نمی‌گیرند
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.example.quizapp.screens.HeightBridge { *; }
