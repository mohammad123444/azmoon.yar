package com.example.quizapp.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import com.example.quizapp.Book
import com.example.quizapp.GradeFmt
import com.example.quizapp.GradeStore
import com.example.quizapp.PersianSort
import com.example.quizapp.SentLogic
import com.example.quizapp.SentStore
import com.example.quizapp.ResultLogic
import com.example.quizapp.SessionLogic
import com.example.quizapp.Exam
import com.example.quizapp.ExamFiles
import com.example.quizapp.ExamPackage
import com.example.quizapp.ExamText
import com.example.quizapp.OnlineApi
import com.example.quizapp.OnlineException
import com.example.quizapp.ui.theme.GreenPrimary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.Alignment
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.example.quizapp.ui.theme.Tones
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** گزینهٔ تکی (دایره‌ای) */
@Composable
internal fun ChoiceRow(selected: Boolean, title: String, desc: String = "", onClick: () -> Unit) {
    SelectRow(selected = selected, title = title, desc = desc, onClick = onClick)
}

/** گزینهٔ چندتایی (مربعی) */
@Composable
internal fun CheckRow(checked: Boolean, title: String, desc: String = "", onChange: (Boolean) -> Unit) {
    SelectRow(selected = checked, title = title, desc = desc, multi = true, onClick = { onChange(!checked) })
}

/** کارت بزرگِ انتخاب نوع ارسال (با پاسخ / بدون پاسخ) */
@Composable
internal fun ModeCard(selected: Boolean, icon: String, title: String, desc: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(Ds.radiusMd)
    val tick = rememberTick()
    Column(
        modifier = modifier.popOnSelect(selected).clip(shape)
            .background(animSel(selected, cs.primaryContainer, Color.Transparent))
            .border(if (selected) 2.dp else 1.dp, animSel(selected, cs.primary, cs.outlineVariant), shape)
            .clickable { tick(); onClick() }
            .padding(Ds.spaceMd),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AliveIcon(icon, size = 26)
        Spacer(Modifier.height(4.dp))
        Text(
            title, fontSize = Ds.fsBody, fontWeight = FontWeight.Bold,
            color = if (selected) cs.onPrimaryContainer else cs.onSurface
        )
    }
}
