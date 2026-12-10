import java.io.InputStream
import java.net.URL
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// نام فایل خروجی: AzmoonYar-debug.apk
base {
    archivesName.set("AzmoonYar")
}

android {
    namespace = "com.example.quizapp"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.quizapp"
        minSdk = 24
        targetSdk = 34
        // در GitHub Actions با هر بیلد خودکار بالا می‌رود تا نسخهٔ جدید روی قبلی نصب شود
        versionCode = (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1) + 1000
        versionName = "168" // باید با README و آخرین CHANGES-vN.md یکی باشد (tools/check-version.sh)
    }

    // امضای ثابت: بدون آن، هر بیلد با کلید متفاوت امضا می‌شود و به‌روزرسانی ممکن نیست
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        // کلید واقعیِ انتشار (اختیاری): اگر این چهار متغیرِ محیطی (یا Secret در CI) تنظیم باشد، release با آن امضا می‌شود.
        // توجه: عوض کردن کلید یعنی نسخهٔ جدید روی نسخهٔ نصب‌شده با کلید قبلی نصب نمی‌شود (باید یک بار پاک و نصب شود).
        val relStore = System.getenv("RELEASE_KEYSTORE")
        if (!relStore.isNullOrBlank() && file(relStore).exists()) {
            create("release") {
                storeFile = file(relStore)
                storePassword = System.getenv("RELEASE_STORE_PASSWORD")
                keyAlias = System.getenv("RELEASE_KEY_ALIAS")
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // R8: کوچک‌کردن کد و منابع. قاعده‌ها در proguard-rules.pro
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // کلید انتشار اگر تنظیم شده باشد؛ وگرنه همان کلید ثابتِ دیباگ (تا روی نسخهٔ قبلی نصب شود)
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
    testOptions {
        unitTests {
            // فراخوانی‌های اندرویدیِ شبیه‌سازی‌نشده به‌جای خطا مقدار پیش‌فرض بدهند
            isReturnDefaultValues = true
            // Robolectric به منابع و مانیفست نیاز دارد
            isIncludeAndroidResources = true
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.core:core-ktx:1.12.0")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // تست‌های JVM (app/src/test): جزو بیلد؛ org.json واقعی چون نسخهٔ android.jar در تست کار نمی‌کند
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20231013")
    // Robolectric: Context، SharedPreferences و SQLite واقعی روی JVM (تست DocDb و مهاجرت‌ها)
    testImplementation("org.robolectric:robolectric:4.12.2")
    testImplementation("androidx.test:core:1.5.0")
}

// ---------------------------------------------------------------------------
// KaTeX (نمایش فرمول‌های ریاضی، فیزیک و شیمی به‌صورت آفلاین)
// هنگام بیلد یک‌بار دانلود و داخل اپ گذاشته می‌شود؛ بعد از نصب اپ اینترنت لازم ندارد.
// ---------------------------------------------------------------------------
val katexVersion = "0.16.9"
val katexFonts = listOf(
    "KaTeX_AMS-Regular", "KaTeX_Caligraphic-Bold", "KaTeX_Caligraphic-Regular",
    "KaTeX_Fraktur-Bold", "KaTeX_Fraktur-Regular", "KaTeX_Main-Bold", "KaTeX_Main-BoldItalic",
    "KaTeX_Main-Italic", "KaTeX_Main-Regular", "KaTeX_Math-BoldItalic", "KaTeX_Math-Italic",
    "KaTeX_SansSerif-Bold", "KaTeX_SansSerif-Italic", "KaTeX_SansSerif-Regular",
    "KaTeX_Script-Regular", "KaTeX_Size1-Regular", "KaTeX_Size2-Regular", "KaTeX_Size3-Regular",
    "KaTeX_Size4-Regular", "KaTeX_Typewriter-Regular"
)

val downloadKatex by tasks.registering {
    val outDir = file("src/main/assets/katex")
    doLast {
        val bases = listOf(
            "https://cdn.jsdelivr.net/npm/katex@$katexVersion/dist",
            "https://unpkg.com/katex@$katexVersion/dist"
        )
        fun fetch(rel: String, dest: File, required: Boolean) {
            if (dest.exists() && dest.length() > 0L) return
            dest.parentFile.mkdirs()
            var ok = false
            for (base in bases) {
                try {
                    URL("$base/$rel").openStream().use { input: InputStream ->
                        dest.outputStream().use { out -> input.copyTo(out) }
                    }
                    ok = true
                    break
                } catch (e: Exception) {
                    dest.delete()
                }
            }
            if (!ok && required) {
                throw GradleException("دانلود KaTeX ناموفق بود: $rel (اینترنت هنگام بیلد لازم است)")
            }
        }
        fetch("katex.min.css", File(outDir, "katex.min.css"), true)
        fetch("katex.min.js", File(outDir, "katex.min.js"), true)
        fetch("contrib/auto-render.min.js", File(outDir, "auto-render.min.js"), true)
        fetch("contrib/mhchem.min.js", File(outDir, "mhchem.min.js"), true)
        katexFonts.forEach { fetch("fonts/$it.woff2", File(outDir, "fonts/$it.woff2"), false) }
    }
}

tasks.named("preBuild").configure { dependsOn(downloadKatex) }

// ---------------------------------------------------------------------------
// فونت وزیرمتن (OFL). هنگام بیلد یک‌بار دانلود و در assets/fonts گذاشته می‌شود.
// اگر دانلود نشد بیلد خراب نمی‌شود و برنامه با فونت سیستم می‌ماند؛ می‌توانید فایل‌ها را دستی
// در app/src/main/assets/fonts بگذارید: Vazirmatn-Regular.ttf, -Medium.ttf, -SemiBold.ttf, -Bold.ttf
// ---------------------------------------------------------------------------
val vazirVersion = "33.0.3"
val vazirFiles = listOf("Regular", "Medium", "SemiBold", "Bold")

val downloadFonts by tasks.registering {
    val outDir = file("src/main/assets/fonts")
    doLast {
        val bases = listOf(
            "https://cdn.jsdelivr.net/npm/vazirmatn@$vazirVersion/fonts/ttf",
            "https://unpkg.com/vazirmatn@$vazirVersion/fonts/ttf"
        )
        vazirFiles.forEach { w ->
            val dest = File(outDir, "Vazirmatn-$w.ttf")
            if (dest.exists() && dest.length() > 50_000L) return@forEach
            dest.parentFile.mkdirs()
            var ok = false
            for (base in bases) {
                try {
                    URL("$base/Vazirmatn-$w.ttf").openStream().use { input: InputStream ->
                        dest.outputStream().use { out -> input.copyTo(out) }
                    }
                    ok = dest.length() > 50_000L
                    if (ok) break
                    dest.delete()
                } catch (e: Exception) {
                    dest.delete()
                }
            }
            if (!ok) logger.warn("هشدار: فونت Vazirmatn-$w دانلود نشد؛ فونت سیستم استفاده می‌شود")
        }
    }
}

tasks.named("preBuild").configure { dependsOn(downloadFonts) }
