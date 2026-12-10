package com.example.quizapp.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.quizapp.GradeFmt
import com.example.quizapp.ui.theme.GreenDark
import com.example.quizapp.ui.theme.GreenPrimary
import java.io.File

/**
 * نمایشگرِ تمام‌صفحهٔ کتاب برای «انتخاب بازهٔ صفحه»: صفحه‌های کتاب را ورق بزنید (زوم و دابل‌تپ هم هست)، با شمارهٔ صفحه بپرید،
 * و همان‌جا «شروع بازه» و «پایان بازه» را روی صفحهٔ جاری بگذارید. با «تأیید بازه» همان بازه در کادرهای «از صفحه / تا صفحه» می‌نشیند؛
 * با «انصراف» یا بستن، چیزی عوض نمی‌شود.
 *
 * total: تعداد صفحه‌های کتاب (۰ = نامعلوم). from / to: بازهٔ فعلی به‌صورت متن (ممکن است خالی یا ناقص باشد).
 */
@Composable
fun BookPageViewerDialog(
    fileNames: List<String>,
    dir: File?,
    total: Int,
    from: String,
    to: String,
    onApply: (from: String, to: String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val state = remember { ViewerState().also { s -> from.toIntOrNull()?.let { s.goTo((it - 1).coerceAtLeast(0)) } } }
    var pickFrom by remember { mutableStateOf(from) }
    var pickTo by remember { mutableStateOf(to) }
    var jump by remember { mutableStateOf("") }

    val cur = (state.pageNo + 1).let { if (total > 0) it.coerceAtMost(total) else it }
    val f = pickFrom.toIntOrNull()
    val t = pickTo.toIntOrNull()
    val rangeOk = f != null && t != null && f >= 1 && f <= t && (total == 0 || t <= total)

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = Ds.spaceMd, vertical = Ds.spaceSm)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("📖 صفحه‌های کتاب", fontWeight = FontWeight.Bold, fontSize = Ds.fsBody)
                    TextButton(onClick = onClose) { Text("✕ بستن", fontSize = Ds.fsSmall) }
                }

                DocumentViewer(
                    fileNames = fileNames,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    state = state,
                    dir = dir
                )

                Spacer(Modifier.height(6.dp))
                // پریدن به یک صفحه
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = jump,
                        onValueChange = { jump = it.filter { c -> c.isDigit() }.take(5) },
                        label = { Text("برو به صفحهٔ ...", fontSize = Ds.fsCaption) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val n = jump.toIntOrNull()
                            if (n != null && n >= 1 && (total == 0 || n <= total)) {
                                state.goTo(n - 1)
                                jump = ""
                            } else {
                                Toast.makeText(context, if (total > 0) "شمارهٔ صفحه را بین ۱ تا $total بنویسید" else "شمارهٔ صفحه درست نیست", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("برو", fontSize = Ds.fsSmall) }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    "صفحهٔ جاری: ${GradeFmt.fa(cur.toString())}" + if (total > 0) " از ${GradeFmt.fa(total.toString())}" else "",
                    fontWeight = FontWeight.Bold, fontSize = Ds.fsSmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            pickFrom = cur.toString()
                            val tt = pickTo.toIntOrNull()
                            if (tt == null || tt < cur) pickTo = cur.toString()
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                    ) { Text("📍 شروع بازه از این صفحه", fontSize = Ds.fsCaption, lineHeight = 16.sp) }
                    Button(
                        onClick = {
                            pickTo = cur.toString()
                            val ff = pickFrom.toIntOrNull()
                            if (ff == null || ff > cur) pickFrom = cur.toString()
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                    ) { Text("📍 پایان بازه در این صفحه", fontSize = Ds.fsCaption, lineHeight = 16.sp) }
                }
                Spacer(Modifier.height(4.dp))
                if (rangeOk && f != null && t != null) {
                    Text(
                        "✓ بازه: از ${GradeFmt.fa(f.toString())} تا ${GradeFmt.fa(t.toString())} (${GradeFmt.fa((t - f + 1).toString())} صفحه) • " +
                            if (cur in f..t) "این صفحه داخل بازه است" else "این صفحه بیرون بازه است",
                        fontSize = Ds.fsCaption, lineHeight = 18.sp, color = GreenDark
                    )
                } else {
                    Text(
                        "بازه را با دو دکمهٔ بالا مشخص کنید.",
                        fontSize = Ds.fsCaption, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onClose, modifier = Modifier.weight(1f).heightIn(min = 46.dp)) { Text("انصراف", fontSize = Ds.fsSmall) }
                    Button(
                        onClick = { onApply(pickFrom, pickTo); onClose() },
                        enabled = rangeOk,
                        modifier = Modifier.weight(2f).heightIn(min = 46.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GreenPrimary, contentColor = Color.White)
                    ) { Text("✓ تأیید بازه", fontWeight = FontWeight.Bold, fontSize = Ds.fsSmall) }
                }
            }
        }
    }
}
