package com.example.quizapp.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * نگاشتِ شکلک‌های ایموجی به آیکن‌های برداریِ یکدست و مدرن (Material Rounded).
 * هر شکلکی که اینجا نباشد مثل قبل با ایموجی نشان داده می‌شود؛ پس افزودن یک مورد جدید بی‌خطر است.
 */
fun vectorFor(icon: String): ImageVector? {
    val k = icon.replace("\uFE0F", "").trim()
    return when {
        k.startsWith("✕") -> Icons.Rounded.Close
        k.startsWith("➕") -> Icons.Rounded.Add
        k.startsWith("💾") -> Icons.Rounded.Save
        k.startsWith("📤") -> Icons.Rounded.Share
        k.startsWith("📥") -> Icons.Rounded.Download
        k.startsWith("🗑") -> Icons.Rounded.Delete
        k.startsWith("✏") -> Icons.Rounded.Edit
        k.startsWith("📝") -> Icons.Rounded.EditNote
        k.startsWith("📎") -> Icons.Rounded.AttachFile
        k.startsWith("📋") -> Icons.Rounded.ContentCopy
        k.startsWith("🗒") -> Icons.Rounded.ContentPaste
        k.startsWith("📊") -> Icons.Rounded.BarChart
        k.startsWith("🔎") || k.startsWith("🔍") -> Icons.Rounded.Search
        k.startsWith("📚") -> Icons.Rounded.LibraryBooks
        k.startsWith("📖") || k.startsWith("📘") -> Icons.Rounded.MenuBook
        k.startsWith("🎓") -> Icons.Rounded.School
        k.startsWith("📁") || k.startsWith("🗂") -> Icons.Rounded.Folder
        k.startsWith("🎲") -> Icons.Rounded.Casino
        k.startsWith("✅") -> Icons.Rounded.CheckCircle
        k.startsWith("✔") -> Icons.Rounded.Check
        k.startsWith("▼") || k.startsWith("⌄") -> Icons.Rounded.KeyboardArrowDown
        k.startsWith("▲") || k.startsWith("⌃") -> Icons.Rounded.KeyboardArrowUp
        k.startsWith("⋮") -> Icons.Rounded.MoreVert
        k.startsWith("👩") -> Icons.Rounded.Groups
        k.startsWith("✨") -> Icons.Rounded.AutoAwesome
        k.startsWith("⚙") -> Icons.Rounded.Settings
        k.startsWith("🔥") -> Icons.Rounded.LocalFireDepartment
        k.startsWith("🎯") -> Icons.Rounded.Flag
        else -> null
    }
}
