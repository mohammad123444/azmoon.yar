package com.example.quizapp.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quizapp.Book
import kotlinx.coroutines.delay

/**
 * «برگردان» بعد از حذف: هر حذف یک پیام کوتاه با دکمهٔ «برگردان» نشان می‌دهد.
 * فقط آخرین حذف قابل برگشت است. وقتی مهلت تمام شد [onExpire] صدا زده می‌شود (مثلاً پاک‌سازی فایل‌های بی‌استفاده).
 */
class UndoState(private val onExpire: () -> Unit = {}) {
    var message by mutableStateOf<String?>(null)
        private set
    /** با هر پیشنهاد تازه بالا می‌رود تا مهلت از نو شروع شود */
    var token by mutableIntStateOf(0)
        private set
    /** کتاب‌هایی که تا پایان مهلت باید فایل‌هایشان پاک نشود */
    var heldBooks: List<Book> = emptyList()
        private set
    private var restore: (() -> Unit)? = null

    /** پیشنهاد برگردان. نکته: باید «قبل از» اعمال حذف صدا زده شود تا پاک‌سازی فایل‌ها [heldBooks] را ببیند. */
    fun offer(message: String, heldBooks: List<Book> = emptyList(), restore: () -> Unit) {
        this.message = message
        this.heldBooks = heldBooks
        this.restore = restore
        token++
    }

    fun undo() {
        val r = restore
        clear()
        r?.invoke()
    }

    fun expire() {
        if (message == null) return
        clear()
        onExpire()
    }

    private fun clear() {
        message = null
        restore = null
        heldBooks = emptyList()
    }
}

val LocalUndo = staticCompositionLocalOf { UndoState() }

private const val UNDO_MILLIS = 7000L

/** نوار پایینِ صفحه؛ باید داخل یک Box قرار بگیرد */
@Composable
fun androidx.compose.foundation.layout.BoxScope.UndoHost(state: UndoState) {
    val msg = state.message ?: return
    LaunchedEffect(state.token) {
        delay(UNDO_MILLIS)
        state.expire()
    }
    Card(
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(Ds.spaceMd),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.inverseSurface)
    ) {
        Row(modifier = Modifier.padding(start = Ds.spaceMd, top = Ds.spaceXs, bottom = Ds.spaceXs), verticalAlignment = Alignment.CenterVertically) {
            Text(
                msg, fontSize = Ds.fsSmall, lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { state.undo() }) {
                Text("برگردان", fontSize = Ds.fsBody, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.inversePrimary)
            }
        }
    }
}
