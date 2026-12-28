package com.billstracker.app.ui.screens

import android.os.Build
import android.text.format.DateFormat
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.billstracker.app.data.CustomCategory
import com.billstracker.app.settings.Palette
import com.billstracker.app.ui.components.CategoryBadge
import com.billstracker.app.ui.components.CategoryDialog
import com.billstracker.app.settings.Settings
import com.billstracker.app.settings.ThemeMode
import com.billstracker.app.util.Dates
import com.billstracker.app.util.Money

@Composable
fun SettingsScreen(
    settings: Settings,
    contentPadding: PaddingValues,
    smsGranted: Boolean,
    notificationsGranted: Boolean,
    biometricAvailable: Boolean,
    onUpdate: ((Settings) -> Settings) -> Unit,
    onRequestPermissions: () -> Unit,
    onChangePin: () -> Unit,
    onImport: () -> Unit,
    onExport: () -> Unit,
    onRestore: () -> Unit,
    onReminder: (on: Boolean, minutes: Int) -> Unit = { _, _ -> },
    customCategories: List<CustomCategory> = emptyList(),
    onSaveCategory: (CustomCategory) -> Unit = {},
    onDeleteCategory: (CustomCategory) -> Unit = {},
) {
    val context = LocalContext.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    var budgetDialog by remember { mutableStateOf(false) }
    var reminderDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CustomCategory?>(null) }
    var newCategory by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = contentPadding.calculateTopPadding() + 8.dp, bottom = contentPadding.calculateBottomPadding() + 24.dp)
            .padding(horizontal = 16.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = 4.dp))

        Group("Appearance") {
            Column(Modifier.padding(16.dp)) {
                Text("Theme", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { m ->
                        FilterChip(selected = settings.themeMode == m, onClick = { onUpdate { it.copy(themeMode = m) } }, label = { Text(m.label) })
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("Colour", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Palette.entries.forEach { p ->
                        val selected = !settings.dynamicColor && settings.palette == p
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(p.seed))
                                .border(3.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                                .clickable { onUpdate { it.copy(palette = p, dynamicColor = false) } },
                            contentAlignment = Alignment.Center,
                        ) { if (selected) Icon(Icons.Filled.Check, p.label, tint = Color.White) }
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= 31) {
                SwitchRow("Match my wallpaper", "Use your phone's colours (Material You)", settings.dynamicColor) { v ->
                    onUpdate { it.copy(dynamicColor = v) }
                }
            }
        }

        Group("Automatic tracking") {
            SwitchRow(
                "Pop up on bank SMS",
                if (smsGranted) "Spends from SMS show a quick entry notification" else "SMS permission is off",
                settings.smsAlerts && smsGranted,
            ) { v -> if (v && (!smsGranted || !notificationsGranted)) onRequestPermissions(); onUpdate { it.copy(smsAlerts = v) } }
            if (!smsGranted || !notificationsGranted) {
                LinkRow("Allow SMS & notifications", "Needed to catch spends automatically", onRequestPermissions)
            }
            LinkRow("Import last 30 days", "Find spends and money received in SMS already on your phone", onImport)
        }

        Group("End-of-day reminder") {
            SwitchRow(
                "Remind me to categorise",
                if (notificationsGranted) "Only when some spends still need a category" else "Notification permission is off",
                settings.reminder && notificationsGranted,
            ) { v -> if (v && !notificationsGranted) onRequestPermissions(); onReminder(v, settings.reminderMinutes) }
            if (settings.reminder && notificationsGranted) {
                LinkRow("Reminder time", "Around ${Dates.timeOfDay(settings.reminderMinutes)}") { reminderDialog = true }
            }
        }

        Group("Your categories") {
            customCategories.forEach { c ->
                Row(
                    Modifier.fillMaxWidth().clickable { editingCategory = c }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CategoryBadge(c.toInfo(), 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(c.name, style = MaterialTheme.typography.titleSmall)
                        Text(if (c.income) "Income" else "Expense", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            LinkRow(
                "Add a category",
                if (customCategories.isEmpty()) "Make your own, like Pets, Kids or Side income" else null,
            ) { newCategory = true }
        }

        Group("Budget") {
            LinkRow(
                "Monthly budget",
                if (settings.monthlyBudget > 0) Money.format(settings.monthlyBudget) else "Not set. Set one to see what's left each month",
            ) { budgetDialog = true }
        }

        Group("Security") {
            LinkRow("Change PIN", "4-digit PIN that unlocks the app", onChangePin)
            if (biometricAvailable) {
                SwitchRow("Unlock with fingerprint / face", null, settings.biometric) { v -> onUpdate { it.copy(biometric = v) } }
            }
            Column(Modifier.padding(16.dp)) {
                Text("Lock again after leaving the app", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Instantly", 30 to "30 sec", 60 to "1 min", 300 to "5 min").forEach { (s, l) ->
                        FilterChip(selected = settings.lockDelaySeconds == s, onClick = { onUpdate { it.copy(lockDelaySeconds = s) } }, label = { Text(l) })
                    }
                }
            }
        }

        Group("Your data") {
            LinkRow("Export to spreadsheet (CSV)", "Save all expenses and income as a file", onExport)
            LinkRow("Restore from export", "Bring back spends from a file made by Export", onRestore)
        }

        Text(
            "Everything stays on this phone. Nothing is uploaded anywhere.\nVersion $version",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
    }

    if (newCategory || editingCategory != null) {
        val c = editingCategory
        CategoryDialog(
            initial = c,
            income = c?.income ?: false,
            lockType = false,
            onDismiss = { newCategory = false; editingCategory = null },
            onSave = { onSaveCategory(it); newCategory = false; editingCategory = null },
            onDelete = c?.let { { onDeleteCategory(it); editingCategory = null } },
        )
    }

    if (reminderDialog) {
        ReminderTimeDialog(
            minutes = settings.reminderMinutes,
            onDismiss = { reminderDialog = false },
            onSave = { onReminder(true, it); reminderDialog = false },
        )
    }

    if (budgetDialog) {
        var text by remember { mutableStateOf(if (settings.monthlyBudget > 0) settings.monthlyBudget.toLong().toString() else "") }
        AlertDialog(
            onDismissRequest = { budgetDialog = false },
            title = { Text("Monthly budget") },
            text = {
                OutlinedTextField(
                    value = text, onValueChange = { v -> if (v.all(Char::isDigit) && v.length <= 9) text = v },
                    prefix = { Text("₹ ") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    placeholder = { Text("e.g. 30000") },
                )
            },
            confirmButton = {
                TextButton(onClick = { onUpdate { it.copy(monthlyBudget = text.toDoubleOrNull() ?: 0.0) }; budgetDialog = false }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { onUpdate { it.copy(monthlyBudget = 0.0) }; budgetDialog = false }) { Text("Remove") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderTimeDialog(minutes: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    val state = rememberTimePickerState(minutes / 60, minutes % 60, DateFormat.is24HourFormat(LocalContext.current))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reminder time") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { TimePicker(state) } },
        confirmButton = { TextButton(onClick = { onSave(state.hour * 60 + state.minute) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 24.dp, bottom = 8.dp))
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column { content() }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun LinkRow(title: String, subtitle: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
