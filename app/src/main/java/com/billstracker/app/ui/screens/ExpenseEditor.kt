package com.billstracker.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.billstracker.app.data.Categories
import com.billstracker.app.data.Expense
import com.billstracker.app.data.ExpenseRepository
import com.billstracker.app.data.ExpenseRepository.Companion.needsFiling
import com.billstracker.app.model.Category
import com.billstracker.app.model.CategoryInfo
import com.billstracker.app.ui.components.CategoryManager
import com.billstracker.app.model.SourceType
import com.billstracker.app.sms.CategoryGuesser
import com.billstracker.app.ui.components.color
import com.billstracker.app.ui.components.rememberIcon
import com.billstracker.app.ui.theme.AmountStyle
import com.billstracker.app.util.Dates
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * Bottom sheet for adding, reviewing (from an SMS) or editing an expense.
 * Everything is one screen: amount, category tap, optional note, save.
 * [onSave] also gets the similar entries that should take the same category.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseEditorSheet(
    initial: Expense?,
    onSave: (Expense, similar: List<Expense>) -> Unit,
    onDismiss: () -> Unit,
    onIgnore: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun closeThen(action: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { action() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        ExpenseEditor(
            initial = initial,
            onSave = { e, similar -> closeThen { onSave(e, similar) } },
            onIgnore = onIgnore?.let { f -> { closeThen(f) } },
            onDelete = onDelete?.let { f -> { closeThen(f) } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ExpenseEditor(
    initial: Expense?,
    onSave: (Expense, similar: List<Expense>) -> Unit,
    onIgnore: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val isNew = initial == null || initial.id == 0L
    val fromSms = initial?.fromSms == true
    val reviewing = initial?.pending == true

    var amount by rememberSaveable { mutableStateOf(initial?.amount?.let { fmtAmount(it) } ?: "") }
    var merchant by rememberSaveable { mutableStateOf(initial?.merchant ?: "") }
    var isIncome by rememberSaveable { mutableStateOf(initial?.isIncome ?: false) }
    var category by rememberSaveable { mutableStateOf(Categories.of(initial?.category ?: Category.FOOD.name, initial?.isIncome ?: false).key) }
    var userPickedCategory by rememberSaveable { mutableStateOf(!isNew) }
    var source by rememberSaveable { mutableStateOf(initial?.sourceEnum ?: SourceType.UPI) }
    var note by rememberSaveable { mutableStateOf(initial?.note ?: "") }
    var time by rememberSaveable { mutableLongStateOf(initial?.timestamp ?: System.currentTimeMillis()) }
    var showDate by remember { mutableStateOf(false) }
    var addingCategory by remember { mutableStateOf(false) }
    // While on, tapping a category opens it for changes instead of choosing it.
    var managing by rememberSaveable { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryInfo?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = Categories.forPicker(isIncome)

    fun switchType(income: Boolean) {
        if (income == isIncome) return
        isIncome = income
        if (Categories.of(category, income).income != income || Categories.of(category, income).key != category) {
            category = Categories.of((if (income) Category.RECEIVED else Category.FOOD).name, income).key
            userPickedCategory = false
        }
    }

    val amountFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (initial == null) runCatching { amountFocus.requestFocus() } }

    val parsedAmount = amount.replace(",", "").toDoubleOrNull()
    val canSave = parsedAmount != null && parsedAmount > 0

    // Other entries from the same payee. Matched on what the SMS said, not on edits made here.
    // Null while still looking.
    var found by remember { mutableStateOf<ExpenseRepository.Similar?>(null) }
    suspend fun findSimilar() = if (initial == null || isNew) ExpenseRepository.Similar() else ExpenseRepository.get(context).similarTo(initial)
    LaunchedEffect(initial?.id) {
        found = findSimilar()
    }
    // Null until the user touches the switch: on, except for Others, which just means "not categorised yet".
    var similarChoice by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val applySimilar = similarChoice ?: !ExpenseRepository.isFallback(category)
    var applyMaybe by rememberSaveable { mutableStateOf(false) }
    val sameType = isIncome == initial?.isIncome
    fun toFile(entries: List<Expense>?) = if (sameType) entries.orEmpty().filter { it.needsFiling(category) } else emptyList()
    val similar = toFile(found?.sure)
    val maybe = toFile(found?.maybe)
    var saving by remember { mutableStateOf(false) }

    fun save() {
        if (!canSave || saving) return
        saving = true
        val base = initial ?: Expense(amount = 0.0)
        val saved = base.copy(
            amount = parsedAmount!!,
            merchant = merchant.trim(),
            category = category,
            sourceType = source.name,
            isIncome = isIncome,
            note = note.trim(),
            timestamp = time,
            pending = false,
        )
        scope.launch {
            // Someone quick can press Save before the search is done, so wait for it here.
            val result = found ?: findSimilar()
            onSave(saved, (if (applySimilar) toFile(result.sure) else emptyList()) + (if (applyMaybe) toFile(result.maybe) else emptyList()))
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            // Scrolling the form must never drag the sheet closed; only the handle does that.
            .nestedScroll(KeepSheetOpen)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .imePadding()
            .navigationBarsPadding()
            .padding(bottom = 16.dp),
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        reviewing -> if (isIncome) "Money received" else "New spend detected"
                        isNew -> if (isIncome) "Add income" else "Add expense"
                        else -> if (isIncome) "Edit income" else "Edit expense"
                    },
                    style = MaterialTheme.typography.titleLarge,
                )
                if (fromSms && initial != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Sms, null, Modifier.padding(end = 4.dp).height(14.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            "${initial.sourceLabel} · ${Dates.dateTime(initial.timestamp)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (onDelete != null && !isNew) {
                TextButton(onClick = onDelete) {
                    Icon(Icons.Outlined.Delete, null); Spacer(Modifier.width(4.dp)); Text("Delete")
                }
            }
        }

        // The bank's own words help to recognise a payment that names nobody.
        if (!initial?.smsBody.isNullOrBlank()) {
            var showSms by rememberSaveable { mutableStateOf(false) }
            Text(
                if (showSms) initial!!.smsBody!!.trim() else "Show message",
                style = if (showSms) MaterialTheme.typography.bodySmall else MaterialTheme.typography.labelLarge,
                color = if (showSms) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                modifier = Modifier.clip(MaterialTheme.shapes.small).clickable { showSms = !showSms }.padding(vertical = 8.dp),
            )
        }

        // Expense / income
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !isIncome, onClick = { switchType(false) }, label = { Text("Expense") })
            FilterChip(selected = isIncome, onClick = { switchType(true) }, label = { Text("Income") })
        }

        // Amount
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (isIncome) "+₹" else "₹", style = AmountStyle, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = amount,
                onValueChange = { v -> if (v.length <= 12 && v.all { it.isDigit() || it == '.' || it == ',' }) amount = v },
                textStyle = AmountStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                singleLine = true,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                modifier = Modifier.weight(1f).focusRequester(amountFocus),
                decorationBox = { inner ->
                    Box {
                        if (amount.isEmpty()) Text("0", style = AmountStyle, color = MaterialTheme.colorScheme.outline)
                        inner()
                    }
                },
            )
        }

        // Paid to
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = merchant,
            onValueChange = {
                merchant = it
                if (!userPickedCategory && !isIncome) CategoryGuesser.guess(it).takeIf { c -> c != Category.OTHERS }?.let { c -> category = Categories.of(c.name).key }
            },
            label = { Text(if (isIncome) "Received from" else "Paid to") },
            placeholder = { Text(if (isIncome) "Employer, person or app" else "Shop, person or app") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
        )

        // Category grid
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (managing) "Tap a category to change or remove it" else "Category",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { managing = !managing }) { Text(if (managing) "Done" else "Edit") }
        }
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = 4,
        ) {
            picker.forEach { c ->
                CategoryTile(c, selected = !managing && c.key == category, modifier = Modifier.weight(1f)) {
                    if (managing) editingCategory = c
                    else { category = c.key; userPickedCategory = true }
                }
            }
            NewCategoryTile(Modifier.weight(1f)) { addingCategory = true }
            // Keep the last row's tiles the same width as the others.
            repeat((4 - (picker.size + 1) % 4) % 4) { Spacer(Modifier.weight(1f)) }
        }

        val label = Categories.of(category, isIncome).label
        if (similar.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            val names = similar.map { it.title }.distinct()
            SimilarRow(
                "Also put ${similar.size} similar in $label",
                names.take(3).joinToString(", ") + if (names.size > 3) " and ${names.size - 3} more" else "",
                applySimilar,
            ) { similarChoice = it }
        }
        if (maybe.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            SimilarRow(
                "Also put ${maybe.size} more in $label",
                "${initial?.sourceLabel}, other amounts. The messages don't say who was paid",
                applyMaybe,
            ) { applyMaybe = it }
        }

        // Source
        Spacer(Modifier.height(16.dp))
        Text(if (isIncome) "Received in" else "Paid using", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SourceType.entries.forEach { s ->
                FilterChip(
                    selected = s == source,
                    onClick = { source = s },
                    label = { Text("${s.emoji} ${if (s == initial?.sourceEnum && initial.sourceName.isNotBlank()) initial.sourceName else s.label}") },
                )
            }
        }

        // Note + date
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Note (optional)") },
            placeholder = { Text("What was it for?") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier
                .clip(MaterialTheme.shapes.small)
                .clickable { showDate = true }
                .padding(vertical = 8.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.CalendarMonth, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text(Dates.dateTime(time), style = MaterialTheme.typography.bodyMedium)
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { save() },
            enabled = canSave,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = MaterialTheme.shapes.large,
        ) {
            Icon(Icons.Filled.Check, null); Spacer(Modifier.width(8.dp))
            Text(if (reviewing) "Save" else if (isNew) (if (isIncome) "Add income" else "Add expense") else "Save changes", fontSize = 16.sp)
        }
        if (onIgnore != null && reviewing) {
            TextButton(onClick = onIgnore, modifier = Modifier.fillMaxWidth()) {
                Text(if (isIncome) "Not income, remove it" else "Not a spend, remove it", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (addingCategory) {
        CategoryManager(
            initial = null,
            income = isIncome,
            lockType = true,
            onDismiss = { addingCategory = false },
            onSaved = { category = it; userPickedCategory = true },
        )
    }
    editingCategory?.let { c ->
        CategoryManager(
            initial = c,
            income = c.income,
            lockType = true,
            onDismiss = { editingCategory = null },
            onRemoved = { movedTo ->
                if (category == c.key) category = movedTo
                // The similar entries may just have moved too.
                scope.launch { found = findSimilar() }
            },
        )
    }

    if (showDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = time)
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { picked ->
                        // Keep the time of day, change only the date.
                        val old = Calendar.getInstance().apply { timeInMillis = time }
                        val utc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = picked }
                        time = Calendar.getInstance().apply {
                            set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH),
                                old.get(Calendar.HOUR_OF_DAY), old.get(Calendar.MINUTE), 0)
                        }.timeInMillis
                    }
                    showDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun CategoryTile(c: CategoryInfo, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val bg by animateColorAsState(
        if (selected) c.color().copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh, label = "tile",
    )
    val border = if (selected) c.color() else Color.Transparent
    Column(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(bg)
            .border(2.dp, border, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val image = rememberIcon(c.image)
        if (image != null) Image(image, null, Modifier.size(29.dp).clip(MaterialTheme.shapes.small))
        else Text(c.emoji, fontSize = 22.sp)
        Spacer(Modifier.height(2.dp))
        Text(
            c.shortLabel,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SimilarRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun NewCategoryTile(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Filled.Add, null, Modifier.height(29.dp), tint = MaterialTheme.colorScheme.primary)
        Text("New", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1)
    }
}

/**
 * Sits between the form's scroll and the bottom sheet. It soaks up any scroll or fling the form
 * didn't use, so a gentle scroll at the top of the form no longer pulls the sheet down and closes it.
 */
private val KeepSheetOpen = object : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available.copy(x = 0f)
    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available.copy(x = 0f)
}

private fun fmtAmount(v: Double): String = if (v % 1.0 == 0.0) v.toLong().toString() else "%.2f".format(v)
