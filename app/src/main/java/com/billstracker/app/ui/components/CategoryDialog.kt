package com.billstracker.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.billstracker.app.data.CustomCategory

private val swatches = listOf(
    0xFFEF5350, 0xFFFF7043, 0xFFFFA726, 0xFFFBC02D, 0xFF9CCC65, 0xFF26A69A,
    0xFF29B6F6, 0xFF5C6BC0, 0xFFAB47BC, 0xFFEC407A, 0xFF8D6E63, 0xFF78909C,
)
private val expenseEmojis = listOf("🏷️", "☕", "🍺", "🐶", "👶", "🧹", "🔧", "📱", "💻", "🎮", "⚽", "🎨", "🚗", "🏍️", "🧾", "🙏")
private val incomeEmojis = listOf("🏷️", "💼", "🧑‍💻", "🏢", "🏘️", "📈", "🎁", "🤝", "🪙", "💸")

/**
 * Create or edit a custom category. [lockType] hides the expense / income switch
 * (used when adding from the expense editor, where the type is already chosen).
 */
@Composable
fun CategoryDialog(
    initial: CustomCategory?,
    income: Boolean,
    lockType: Boolean,
    onSave: (CustomCategory) -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var emoji by rememberSaveable { mutableStateOf(initial?.emoji ?: "🏷️") }
    var color by rememberSaveable { mutableLongStateOf(initial?.colorHex ?: swatches[(System.currentTimeMillis() % swatches.size).toInt()]) }
    var isIncome by rememberSaveable { mutableStateOf(initial?.income ?: income) }
    val canSave = name.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New category" else "Edit category") },
        text = {
            Column {
                if (!lockType && initial == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !isIncome, onClick = { isIncome = false }, label = { Text("Expense") })
                        FilterChip(selected = isIncome, onClick = { isIncome = true }, label = { Text("Income") })
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = emoji,
                        onValueChange = { v -> if (v.length <= 8) emoji = v },
                        label = { Text("Icon") },
                        singleLine = true,
                        modifier = Modifier.width(84.dp),
                        textStyle = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { v -> if (v.length <= 30) name = v },
                        label = { Text("Name") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (if (isIncome) incomeEmojis else expenseEmojis).forEach { e ->
                        Box(
                            Modifier.size(40.dp).clip(CircleShape)
                                .background(if (e == emoji) Color(color).copy(alpha = 0.25f) else Color.Transparent)
                                .clickable { emoji = e },
                            contentAlignment = Alignment.Center,
                        ) { Text(e, fontSize = 20.sp) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Color", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    swatches.forEach { c ->
                        Box(
                            Modifier.size(30.dp).clip(CircleShape).background(Color(c))
                                .border(3.dp, if (c == color) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                                .clickable { color = c },
                        )
                    }
                }
                if (onDelete != null) {
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = onDelete) { Text("Delete category", color = MaterialTheme.colorScheme.error) }
                    Text(
                        "Entries in this category move to ${if (isIncome) "Other income" else "Others"}.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = canSave, onClick = {
                onSave(
                    (initial ?: CustomCategory(name = "", emoji = "", colorHex = 0)).copy(
                        name = name.trim(),
                        emoji = emoji.trim().ifBlank { "🏷️" },
                        colorHex = color,
                        income = isIncome,
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
