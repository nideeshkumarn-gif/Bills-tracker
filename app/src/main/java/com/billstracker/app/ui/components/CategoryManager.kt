package com.billstracker.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.billstracker.app.data.Categories
import com.billstracker.app.data.ExpenseRepository
import com.billstracker.app.model.Category
import com.billstracker.app.model.CategoryInfo
import kotlinx.coroutines.launch

/**
 * Adds, changes or removes a category and stores the result. [initial] is null for a new one.
 * [onDismiss] is called whenever it is finished, after [onSaved] or [onRemoved], which get the key
 * of the saved category and of the one that took over the entries.
 */
@Composable
fun CategoryManager(
    initial: CategoryInfo?,
    income: Boolean,
    lockType: Boolean,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit = {},
    onRemoved: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val repo = remember { ExpenseRepository.get(context) }
    val scope = rememberCoroutineScope()
    var removing by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    fun run(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch { action(); onDismiss() }
    }

    if (removing && initial != null) {
        var count by remember { mutableStateOf<Int?>(null) }
        LaunchedEffect(initial.key) { count = repo.countIn(initial) }
        RemoveCategoryDialog(
            category = initial,
            count = count,
            onRemove = { moveTo -> run { repo.removeCategory(initial, moveTo); onRemoved(moveTo) } },
            onDismiss = { removing = false },
        )
    } else {
        CategoryDialog(
            initial = initial,
            income = income,
            lockType = lockType,
            onSave = { c -> run { onSaved(repo.saveCategory(c)) } },
            onDismiss = onDismiss,
            onRemove = if (initial != null && Categories.canRemove(initial)) { { removing = true } } else null,
        )
    }
}

/** Asks where the entries of [category] should go. [count] is null while still counting. */
@Composable
fun RemoveCategoryDialog(category: CategoryInfo, count: Int?, onRemove: (moveTo: String) -> Unit, onDismiss: () -> Unit) {
    val fallback = Category.fallback(category.income).name
    var moveTo by remember { mutableStateOf(fallback) }
    // The usual place first, so that it shows without scrolling.
    val targets = Categories.forPicker(category.income).filter { it.key != category.key }.sortedByDescending { it.key == fallback }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Remove ${category.label}?") },
        text = {
            Column {
                Text(
                    when (count) {
                        null -> "Nothing is deleted. Choose where its entries go:"
                        0 -> "It has no entries. Choose where new ones like it should go:"
                        1 -> "Its 1 entry is kept. Choose where it goes:"
                        else -> "Its $count entries are kept. Choose where they go:"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    items(targets, key = { it.key }) { c ->
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { moveTo = c.key }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = c.key == moveTo, onClick = null, Modifier.padding(horizontal = 8.dp))
                            CategoryBadge(c, 32.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(c.label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onRemove(moveTo) }) { Text("Remove", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
