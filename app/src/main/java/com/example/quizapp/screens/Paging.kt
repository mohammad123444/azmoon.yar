package com.example.quizapp.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// ======================================================================================
// فهرست صفحه‌به‌صفحه: صفحه‌های معلم داخل ستونِ اسکرولی‌اند و LazyColumn در آن‌ها جا نمی‌شود.
// برای فهرست‌هایی که با گذشت سال‌ها بلند می‌شوند فقط [pageSize] مورد ساخته می‌شود و دکمهٔ «نمایش بیشتر» می‌آید.
// ======================================================================================

@Composable
fun <T> PagedForEach(
    items: List<T>,
    stateKey: Any,
    pageSize: Int = 25,
    content: @Composable (index: Int, item: T) -> Unit
) {
    var limit by rememberSaveable(stateKey.toString()) { mutableStateOf(pageSize) }
    val shown = if (items.size > limit) items.subList(0, limit) else items
    shown.forEachIndexed { i, item -> content(i, item) }
    val left = items.size - shown.size
    if (left > 0) {
        TextAction(
            "نمایش ${faInt(minOf(pageSize, left))} مورد بعدی (${faInt(left)} مورد مانده)",
            { limit += pageSize },
            modifier = Modifier.fillMaxWidth(),
            height = 44.dp
        )
        Spacer(Modifier.height(8.dp))
    }
}
