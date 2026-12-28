package com.billstracker.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.billstracker.app.data.Categories
import com.billstracker.app.data.ExpenseRepository
import com.billstracker.app.model.CategoryInfo
import com.billstracker.app.ui.components.CategoryBadge
import com.billstracker.app.ui.components.CategoryManager
import kotlinx.coroutines.launch

/** Every category in one list: tap to change or remove it. Opened from Settings. */
@Composable
fun CategoriesScreen(contentPadding: PaddingValues, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var income by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CategoryInfo?>(null) }
    var adding by remember { mutableStateOf(false) }
    BackHandler(onBack = onBack)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = contentPadding.calculateTopPadding() + 8.dp, bottom = contentPadding.calculateBottomPadding() + 24.dp)
            .padding(horizontal = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text("Categories", style = MaterialTheme.typography.headlineMedium)
        }
        Row(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !income, onClick = { income = false }, label = { Text("Expense") })
            FilterChip(selected = income, onClick = { income = true }, label = { Text("Income") })
        }

        Group("Tap to change or remove") {
            LinkRow("Add a category", if (income) "Make your own, like Side income" else "Make your own, like Pets or Kids") { adding = true }
            Categories.forPicker(income).forEach { c ->
                CategoryRow(c, Modifier.clickable { editing = c }) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        val removed = Categories.removed(income)
        if (removed.isNotEmpty()) Group("Removed") {
            removed.forEach { c ->
                CategoryRow(c) {
                    TextButton(onClick = { scope.launch { ExpenseRepository.get(context).bringBack(c) } }) { Text("Bring back") }
                }
            }
        }
    }

    if (adding || editing != null) {
        CategoryManager(
            initial = editing,
            income = income,
            lockType = false,
            onDismiss = { adding = false; editing = null },
        )
    }
}

@Composable
private fun CategoryRow(c: CategoryInfo, modifier: Modifier = Modifier, end: @Composable () -> Unit) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryBadge(c, 36.dp)
        Spacer(Modifier.width(12.dp))
        Text(c.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        end()
    }
}
