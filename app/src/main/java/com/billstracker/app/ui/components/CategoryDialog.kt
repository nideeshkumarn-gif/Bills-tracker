package com.billstracker.app.ui.components

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.billstracker.app.data.Categories
import com.billstracker.app.model.Category
import com.billstracker.app.model.CategoryInfo
import com.billstracker.app.model.IconLibrary
import com.billstracker.app.security.PinManager
import com.billstracker.app.util.IconImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val swatches = listOf(
    0xFFEF5350, 0xFFFF7043, 0xFFFFA726, 0xFFFBC02D, 0xFF9CCC65, 0xFF26A69A,
    0xFF29B6F6, 0xFF5C6BC0, 0xFFAB47BC, 0xFFEC407A, 0xFF8D6E63, 0xFF78909C,
)

/**
 * Create or edit a category. [lockType] hides the expense / income switch
 * (used when adding from the expense editor, where the type is already chosen).
 * For a new category, [onSave] gets one with an empty key.
 */
@Composable
fun CategoryDialog(
    initial: CategoryInfo?,
    income: Boolean,
    lockType: Boolean,
    onSave: (CategoryInfo) -> Unit,
    onDismiss: () -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    var name by rememberSaveable { mutableStateOf(initial?.label ?: "") }
    var emoji by rememberSaveable { mutableStateOf(initial?.emoji ?: IconLibrary.DEFAULT) }
    var image by rememberSaveable { mutableStateOf(initial?.image) }
    var color by rememberSaveable { mutableLongStateOf(initial?.colorHex ?: swatches[(System.currentTimeMillis() % swatches.size).toInt()]) }
    var isIncome by rememberSaveable { mutableStateOf(initial?.income ?: income) }
    // Two categories with one name can't be told apart in lists or in an exported file.
    val taken = Categories.forPicker(isIncome).any { it.key != initial?.key && it.label.equals(name.trim(), ignoreCase = true) }
    val canSave = name.isNotBlank() && !taken

    var choosingIcon by rememberSaveable { mutableStateOf(false) }
    var cropping by remember { mutableStateOf<Bitmap?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        PinManager.get(context).onPickerClosed()
        if (uri != null) scope.launch {
            val picked = withContext(Dispatchers.IO) { IconImage.load(context, uri) }
            if (picked != null) cropping = picked
            else Toast.makeText(context, "Couldn't open that image", Toast.LENGTH_SHORT).show()
        }
    }
    fun pickEmoji(e: String) { emoji = e; image = null }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New category" else "Edit category") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (!lockType && initial == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !isIncome, onClick = { isIncome = false }, label = { Text("Expense") })
                        FilterChip(selected = isIncome, onClick = { isIncome = true }, label = { Text("Income") })
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.clip(MaterialTheme.shapes.medium).clickable(onClickLabel = "Choose icon") { choosingIcon = true }) {
                        CategoryBadge(CategoryInfo("", name, emoji, color, isIncome, image = image), 56.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { v -> if (v.length <= 30) name = v },
                        label = { Text("Name") },
                        singleLine = true,
                        isError = taken,
                        supportingText = if (taken) { { Text("You already have this category") } } else null,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text("Icon", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    IconLibrary.suggestions(isIncome).forEach { e ->
                        EmojiChoice(e, image == null && e == emoji, Color(color)) { pickEmoji(e) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { choosingIcon = true }, contentPadding = PaddingValues(horizontal = 14.dp)) { Text("More icons") }
                    OutlinedButton(
                        onClick = {
                            PinManager.get(context).onPickerOpened()
                            pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) { Text("From image") }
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
                if (initial != null) {
                    Spacer(Modifier.height(12.dp))
                    if (onRemove != null) TextButton(onClick = onRemove) { Text("Remove category", color = MaterialTheme.colorScheme.error) }
                    else Text(
                        if (Category.isOwnTransfer(initial.key)) "This one can't be removed, because it keeps transfers between your own accounts out of the totals."
                        else "This one can't be removed, because it holds everything that has no other category.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = canSave, onClick = {
                onSave(
                    CategoryInfo(
                        key = initial?.key ?: "",
                        label = name.trim(),
                        emoji = emoji.trim().ifBlank { IconLibrary.DEFAULT },
                        colorHex = color,
                        income = isIncome,
                        customId = initial?.customId,
                        image = image,
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    if (choosingIcon) {
        IconPickerDialog(
            selected = emoji.takeIf { image == null },
            tint = Color(color),
            onPick = { pickEmoji(it); choosingIcon = false },
            onPickDrawing = { drawing ->
                choosingIcon = false
                scope.launch { image = withContext(Dispatchers.Default) { IconImage.encodeDrawing(context, drawing) } }
            },
            onDismiss = { choosingIcon = false },
        )
    }

    cropping?.let { source ->
        CropIconDialog(
            source = source,
            tint = Color(color),
            onDone = { frame ->
                cropping = null
                scope.launch { image = withContext(Dispatchers.Default) { IconImage.encode(source, frame) } }
            },
            onDismiss = { cropping = null },
        )
    }
}
