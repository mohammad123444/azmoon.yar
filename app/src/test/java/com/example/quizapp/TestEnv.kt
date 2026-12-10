package com.example.quizapp

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import java.io.File

/** SharedPreferences حافظه‌ای: هر TestCtx مجموعهٔ جدا دارد (SharedPreferences واقعی بین Contextها مشترک می‌شد). */
class MemPrefs : SharedPreferences {
    private val m = HashMap<String, Any?>()
    override fun getAll(): MutableMap<String, *> = HashMap(m)
    override fun getString(key: String?, defValue: String?): String? = if (m.containsKey(key)) m[key] as String? else defValue
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        if (m.containsKey(key)) (m[key] as Set<String>?)?.toMutableSet() else defValues
    override fun getInt(key: String?, defValue: Int): Int = (m[key] as Int?) ?: defValue
    override fun getLong(key: String?, defValue: Long): Long = (m[key] as Long?) ?: defValue
    override fun getFloat(key: String?, defValue: Float): Float = (m[key] as Float?) ?: defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = (m[key] as Boolean?) ?: defValue
    override fun contains(key: String?): Boolean = m.containsKey(key)
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        override fun putString(key: String?, value: String?) = apply { m[key!!] = value }
        override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { m[key!!] = values?.toSet() }
        override fun putInt(key: String?, value: Int) = apply { m[key!!] = value }
        override fun putLong(key: String?, value: Long) = apply { m[key!!] = value }
        override fun putFloat(key: String?, value: Float) = apply { m[key!!] = value }
        override fun putBoolean(key: String?, value: Boolean) = apply { m[key!!] = value }
        override fun remove(key: String?) = apply { m.remove(key) }
        override fun clear() = apply { m.clear() }
        override fun commit(): Boolean = true
        override fun apply() {}
    }
}

/**
 * یک «دستگاه» جدا برای تست: پوشهٔ فایل، دیتابیس و SharedPreferences مخصوص خودش (مثل Contextهای src/dst در T26).
 * فقط داخل تست‌های Robolectric ساخته شود (newCtx).
 */
class TestCtx(base: Context, val root: File) : ContextWrapper(base) {
    private val prefs = HashMap<String, MemPrefs>()
    override fun getApplicationContext(): Context = this
    override fun getFilesDir(): File = File(root, "files").apply { mkdirs() }
    override fun getCacheDir(): File = File(root, "cache").apply { mkdirs() }
    override fun getDatabasePath(name: String): File = File(File(root, "databases").apply { mkdirs() }, name)
    override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = prefs.getOrPut(name) { MemPrefs() }

    /** فایل را در پوشهٔ همین Context می‌نویسد و Uri از نوع file: برمی‌گرداند */
    fun put(name: String, bytes: ByteArray): Uri {
        val f = File(File(root, "uploads").apply { mkdirs() }, name)
        f.writeBytes(bytes)
        return Uri.fromFile(f)
    }
    val resolver get() = contentResolver
}

fun newCtx(tag: String): TestCtx =
    TestCtx(ApplicationProvider.getApplicationContext(), java.nio.file.Files.createTempDirectory(tag).toFile())
