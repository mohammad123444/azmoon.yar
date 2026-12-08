package com.example.quizapp.screens

import androidx.compose.foundation.border
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.AppSettingsState
import com.example.quizapp.Book
import com.example.quizapp.ExamPackage
import com.example.quizapp.BackupTarget
import com.example.quizapp.PersianDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** صفحهٔ تنظیمات؛ تغییرها همان لحظه اعمال و ذخیره می‌شوند */
@Composable
fun SettingsScreen(
    settings: AppSettingsState,
    onChange: (AppSettingsState) -> Unit,
    books: List<Book>,
    onRestoreReady: (List<Book>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var lastBackup by remember { mutableStateOf(BackupTarget.lastTime(context)) }
    var busy by remember { mutableStateOf(false) }
    var safety by remember { mutableStateOf(com.example.quizapp.SafetyCopy.latest(context)) }

    // پشتیبان‌گیری روی «یک» فایل ثابت: بار اول محل فایل پرسیده می‌شود، دفعات بعد همان فایل به‌روز می‌شود
    fun finishBackup(ok: Boolean, updated: Boolean) {
        busy = false
        if (ok) {
            BackupTarget.markDone(context)
            lastBackup = BackupTarget.lastTime(context)
        }
        Toast.makeText(
            context,
            when {
                !ok -> "ذخیرهٔ پشتیبان انجام نشد"
                updated -> "پشتیبان قبلی به‌روز شد"
                else -> "پشتیبان ذخیره شد"
            },
            Toast.LENGTH_LONG
        ).show()
    }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                busy = true
                val ok = withContext(Dispatchers.IO) { BackupTarget.write(context, uri, books) }
                if (ok) BackupTarget.set(context, uri)
                finishBackup(ok, updated = false)
            }
        }
    }

    fun newBackupFile() {
        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        backupLauncher.launch("azmoonyar-backup-$stamp.zip")
    }

    fun runBackup() {
        val saved = BackupTarget.get(context)
        if (saved == null) {
            newBackupFile()
            return
        }
        scope.launch {
            busy = true
            val ok = withContext(Dispatchers.IO) { BackupTarget.write(context, saved, books) }
            if (ok) {
                finishBackup(true, updated = true)
            } else {
                // فایل قبلی پاک شده یا دسترسی ندارد: فایل جدید پرسیده می‌شود
                BackupTarget.clear(context)
                busy = false
                Toast.makeText(context, "فایل پشتیبان قبلی پیدا نشد؛ محل جدید را انتخاب کنید", Toast.LENGTH_LONG).show()
                newBackupFile()
            }
        }
    }

    fun sendBackup() {
        scope.launch {
            busy = true
            try {
                val file = withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "shared").apply { mkdirs() }
                    dir.listFiles()?.forEach { it.delete() }
                    File(dir, "azmoonyar-backup.zip").also { f ->
                        f.outputStream().use { out -> ExamPackage.writeBackup(context, books, out) }
                    }
                }
                shareFile(
                    context, file, "application/zip", "ارسال فایل پشتیبان",
                    "پشتیبان کامل آزمون‌یار. فایل را با برنامهٔ آزمون‌یار باز کنید یا در تنظیمات «بازیابی از فایل پشتیبان» را بزنید."
                )
            } catch (e: Exception) {
                Toast.makeText(context, "ساخت فایل پشتیبان ناموفق بود", Toast.LENGTH_LONG).show()
            }
            busy = false
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                var failure: String? = null
                val restored = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openInputStream(uri)?.let { ExamPackage.readBackup(context, it) }
                    } catch (e: com.example.quizapp.BackupException) {
                        failure = e.userMessage()
                        null
                    } catch (e: Exception) {
                        null
                    }
                }
                if (restored == null) {
                    Toast.makeText(context, failure ?: "این فایل، پشتیبان معتبر نیست یا خراب است. فایل پشتیبان دیگری انتخاب کنید. آزمون‌های شما بدون تغییر ماندند.", Toast.LENGTH_LONG).show()
                } else {
                    onRestoreReady(restored)
                }
                safety = com.example.quizapp.SafetyCopy.latest(context)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Ds.spaceLg, vertical = Ds.spaceMd)
    ) {

        SettingsCard(icon = "🎨", title = "ظاهر برنامه") {
            SettingLabel("اندازهٔ نوشته‌ها")
            SegmentedRow(
                options = listOf("کوچک", "متوسط", "بزرگ"),
                selected = settings.fontLevel,
                onSelect = { onChange(settings.copy(fontLevel = it)) }
            )
            Spacer(Modifier.height(16.dp))
            SettingLabel("پوستهٔ برنامه")
            SegmentedRow(
                options = listOf("مطابق سیستم", "روشن", "تاریک"),
                selected = settings.themeMode,
                onSelect = { onChange(settings.copy(themeMode = it)) }
            )
            Spacer(Modifier.height(16.dp))
            SettingLabel("رنگ برنامه")
            PaletteRow(selected = settings.palette, onSelect = { onChange(settings.copy(palette = it)) })
        }
        Spacer(Modifier.height(14.dp))

        SettingsCard(icon = "📝", title = "آزمون") {
            SwitchRow(
                icon = "🔀",
                title = "ترتیب تصادفی سوال‌ها",
                checked = settings.shuffle,
                onCheckedChange = { onChange(settings.copy(shuffle = it)) }
            )
            SettingsDivider()
            SwitchRow(
                icon = "📅",
                title = "نمایش تاریخ بارگذاری سوال",
                checked = settings.showDate,
                onCheckedChange = { onChange(settings.copy(showDate = it)) }
            )
            SettingsDivider()
            SwitchRow(
                icon = "💡",
                title = "روشن ماندن صفحه هنگام آزمون",
                checked = settings.keepScreenOn,
                onCheckedChange = { onChange(settings.copy(keepScreenOn = it)) }
            )
        }
        Spacer(Modifier.height(14.dp))

        SettingsCard(icon = "🏫", title = "مشخصات سربرگ برگهٔ سوال") {
            Text("این موارد در سربرگ PDF آزمون‌ها چاپ می‌شود", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = Ds.fsCaption)
            Spacer(Modifier.height(10.dp))
            androidx.compose.material3.OutlinedTextField(
                value = settings.schoolName,
                onValueChange = { onChange(settings.copy(schoolName = it)) },
                label = { Text("نام مدرسه") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.OutlinedTextField(
                value = settings.teacherName,
                onValueChange = { onChange(settings.copy(teacherName = it)) },
                label = { Text("نام معلم (طراح)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.OutlinedTextField(
                value = settings.gradeName,
                onValueChange = { onChange(settings.copy(gradeName = it)) },
                label = { Text("پایه / دوره (مثلاً: پایه هشتم دورهٔ اول متوسطه)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(14.dp))

        SettingsCard(
            icon = "💾",
            title = "پشتیبان‌گیری"
        ) {
            Button(
                onClick = { runBackup() },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = MaterialTheme.shapes.medium
            ) { Text(if (busy) "در حال پشتیبان‌گیری..." else "💾 گرفتن پشتیبان", fontSize = Ds.fsBody) }
            Spacer(Modifier.height(6.dp))
            Text(
                if (lastBackup > 0L) "آخرین پشتیبان: ${PersianDate.format(lastBackup)} (${BackupTarget.agoText(lastBackup)})  ·  پشتیبان قبلی جایگزین می‌شود" +
                    (if (BackupTarget.get(context) != null) "\nپشتیبان‌گیری خودکار: هر روز که برنامه را باز کنید، روی همین فایل به‌روز می‌شود" else "")
                else "هنوز پشتیبانی نگرفته‌اید",
                color = if (BackupTarget.isStale(lastBackup)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = Ds.fsCaption
            )
            Spacer(Modifier.height(10.dp))
            ActionRow("📍", "انتخاب محل تازه برای فایل پشتیبان", enabled = !busy) { newBackupFile() }
            SettingsDivider()
            ActionRow("📤", "ارسال فایل پشتیبان", enabled = !busy) { sendBackup() }
            SettingsDivider()
            ActionRow("♻️", "بازیابی از فایل پشتیبان", enabled = true) { restoreLauncher.launch(arrayOf("*/*")) }
            val sc = safety
            if (sc != null) {
                SettingsDivider()
                ActionRow("↩️", "برگرداندن به پیش از آخرین بازیابی (${PersianDate.format(com.example.quizapp.SafetyCopy.time(sc))})", enabled = !busy) {
                    scope.launch {
                        busy = true
                        val restored = withContext(Dispatchers.IO) {
                            try { sc.inputStream().use { ExamPackage.readBackup(context, it) } } catch (e: Exception) { null }
                        }
                        busy = false
                        if (restored == null) {
                            Toast.makeText(context, "نسخهٔ ایمنی خوانده نشد", Toast.LENGTH_LONG).show()
                            safety = com.example.quizapp.SafetyCopy.latest(context)
                        } else {
                            onRestoreReady(restored)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("آزمون‌یار", fontWeight = FontWeight.Bold, fontSize = Ds.fsBody, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val version = remember {
                try {
                    context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
                } catch (e: Exception) {
                    ""
                }
            }
            val faVersion = version.map { if (it in '0'..'9') ('۰' + (it - '0')) else if (it == '.') '٫' else it }.joinToString("")
            Text(
                (if (faVersion.isNotEmpty()) "نسخهٔ $faVersion · " else "") + "نویسنده: محمد یگانه",
                color = MaterialTheme.colorScheme.outline,
                fontSize = Ds.fsCaption
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** کارت یک بخش از تنظیمات: نشان گرد + عنوان + محتوا */
@Composable
private fun SettingsCard(
    icon: String,
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = androidx.compose.material3.MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = Ds.elevCard),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(Ds.spaceLg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) { AliveIcon(icon, size = 18, color = MaterialTheme.colorScheme.primary) }
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun SettingLabel(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = Ds.fsSmall)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun SettingsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Ds.spaceXs)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    )
}

/** گزینه‌های کنار هم داخل یک کادر گرد؛ گزینهٔ انتخاب‌شده پررنگ می‌شود */
@Composable
private fun SegmentedRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val track = androidx.compose.material3.MaterialTheme.shapes.medium
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(track)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(Ds.spaceXs),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(androidx.compose.material3.MaterialTheme.shapes.small)
                    .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(horizontal = Ds.spaceXs),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    maxLines = 1,
                    fontSize = Ds.fsBody,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(
    icon: String,
    title: String,
    subtitle: String = "",
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = Ds.spaceXs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AliveIcon(icon, size = 20, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text(title, fontSize = Ds.fsBody, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

/** یک سطر قابل‌زدن با شکلک، عنوان و فلش */
@Composable
private fun ActionRow(icon: String, title: String, enabled: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(androidx.compose.material3.MaterialTheme.shapes.small)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = Ds.spaceXs, vertical = Ds.spaceMd),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AliveIcon(icon, size = 20, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Text(
            title,
            fontSize = Ds.fsBody,
            modifier = Modifier.weight(1f),
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
        )
        Text("‹", fontSize = Ds.fsXl, color = MaterialTheme.colorScheme.outline)
    }
}

/** انتخاب رنگ برنامه: چند دایرهٔ رنگی با نام زیرشان */
@Composable
private fun PaletteRow(selected: Int, onSelect: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        com.example.quizapp.ui.theme.Palette.all.forEach { p ->
            val sel = p.id == selected
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(p.primary)
                        .border(
                            if (sel) 3.dp else 1.dp,
                            if (sel) cs.onSurface else cs.outlineVariant,
                            androidx.compose.foundation.shape.CircleShape
                        )
                        .clickable { onSelect(p.id) },
                    contentAlignment = Alignment.Center
                ) {
                    if (sel) Text("✓", color = Color.White, fontSize = Ds.fsTitle, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(4.dp))
                Text(p.label, fontSize = Ds.fsCaption, color = if (sel) cs.onSurface else cs.onSurfaceVariant,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}
