package com.billstracker.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.billstracker.app.data.Expense
import com.billstracker.app.model.CategoryInfo
import com.billstracker.app.ui.components.BarChart
import com.billstracker.app.ui.components.CategoryBadge
import com.billstracker.app.ui.components.DonutChart
import com.billstracker.app.ui.components.ExpenseRow
import com.billstracker.app.ui.components.IncomeGreen
import com.billstracker.app.ui.components.SectionTitle
import com.billstracker.app.ui.components.Slice
import com.billstracker.app.ui.components.color
import com.billstracker.app.util.Dates
import com.billstracker.app.util.Money
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(expenses: List<Expense>, contentPadding: PaddingValues, onOpen: (Expense) -> Unit) {
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var drillCategory by remember { mutableStateOf<CategoryInfo?>(null) }

    val (start, end) = Dates.monthRange(offset)
    val (prevStart, prevEnd) = Dates.monthRange(offset - 1)
    val counted = expenses.filter { it.countsInTotals }
    val monthAll = counted.filter { it.timestamp in start until end }
    val month = monthAll.filter { !it.isIncome }
    val incomeList = monthAll.filter { it.isIncome }
    val total = month.sumOf { it.amount }
    val incomeTotal = incomeList.sumOf { it.amount }
    val prevTotal = counted.filter { !it.isIncome && it.timestamp in prevStart until prevEnd }.sumOf { it.amount }

    val byIncomeCategory = incomeList.groupBy { it.categoryInfo }
        .map { (c, l) -> Triple(c, l.sumOf { it.amount }, l.size) }
        .sortedByDescending { it.second }
    val byCategory = month.groupBy { it.categoryInfo }
        .map { (c, l) -> Triple(c, l.sumOf { it.amount }, l.size) }
        .sortedByDescending { it.second }
    val bySource = month.groupBy { it.sourceLabel }
        .map { (s, l) -> s to l.sumOf { it.amount } }
        .sortedByDescending { it.second }

    val daysInMonth = Calendar.getInstance().apply { timeInMillis = start }.getActualMaximum(Calendar.DAY_OF_MONTH)
    val daily = DoubleArray(daysInMonth).also { arr ->
        month.forEach { e ->
            val d = Calendar.getInstance().apply { timeInMillis = e.timestamp }.get(Calendar.DAY_OF_MONTH)
            arr[d - 1] += e.amount
        }
    }.toList()
    val todayIndex = if (offset == 0) Calendar.getInstance().get(Calendar.DAY_OF_MONTH) - 1 else -1
    val daysElapsed = if (offset == 0) todayIndex + 1 else daysInMonth

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 96.dp,
        ),
    ) {
        item {
            Text("Insights", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = 4.dp))
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { offset-- }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month") }
                Text(Dates.monthLabel(offset), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                IconButton(onClick = { offset++ }, enabled = offset < 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month") }
            }
        }

        item {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    DonutChart(
                        slices = byCategory.map { Slice(it.first.label, it.second, it.first.color()) },
                        centerTop = Money.format(total),
                        centerBottom = "${month.size} spends",
                        modifier = Modifier.fillMaxWidth(0.72f),
                    )
                    Spacer(Modifier.height(12.dp))
                    if (prevTotal > 0) {
                        val change = ((total - prevTotal) / prevTotal * 100).roundToInt()
                        val up = change > 0
                        Text(
                            if (change == 0) "Same as last month"
                            else "${if (up) "▲" else "▼"} ${abs(change)}% vs last month (${Money.format(prevTotal)})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (up) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (daysElapsed > 0 && total > 0) {
                        Text("Avg ${Money.format(total / daysElapsed)} a day", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (byCategory.isEmpty()) item {
            Text("No spends this month yet.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (byCategory.isNotEmpty()) item { SectionTitle("By category", Modifier.padding(horizontal = 4.dp)) }
        items(byCategory, key = { it.first.key }) { (c, amount, count) ->
            CategoryShareRow(c, amount, count, if (total > 0) (amount / total).toFloat() else 0f) { drillCategory = c }
        }

        if (incomeList.isNotEmpty()) item {
            SectionTitle("Income", Modifier.padding(horizontal = 4.dp))
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Received", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("+" + Money.format(incomeTotal), style = MaterialTheme.typography.titleLarge, color = IncomeGreen, fontWeight = FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Spent", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Money.format(total), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f)) {
                        val net = incomeTotal - total
                        Text(if (net >= 0) "Saved" else "Overspent", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Money.format(abs(net)), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                            color = if (net >= 0) IncomeGreen else MaterialTheme.colorScheme.error)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        items(byIncomeCategory, key = { "in-" + it.first.key }) { (c, amount, count) ->
            CategoryShareRow(c, amount, count, if (incomeTotal > 0) (amount / incomeTotal).toFloat() else 0f) { drillCategory = c }
        }

        if (month.isNotEmpty()) item {
            SectionTitle("Day by day", Modifier.padding(horizontal = 4.dp))
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(16.dp)) {
                    BarChart(daily, highlight = todayIndex)
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Text("1", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                        Text("$daysInMonth", style = MaterialTheme.typography.labelSmall)
                    }
                    val maxDay = daily.withIndex().maxByOrNull { it.value }
                    if (maxDay != null && maxDay.value > 0) {
                        Text("Biggest day: ${maxDay.index + 1} · ${Money.format(maxDay.value)}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (bySource.isNotEmpty()) item {
            SectionTitle("By account & card", Modifier.padding(horizontal = 4.dp))
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    bySource.forEach { (s, amt) ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(s, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(Money.format(amt), style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }
    }

    drillCategory?.let { c ->
        val list = monthAll.filter { it.categoryInfo.key == c.key && it.isIncome == c.income }
        ModalBottomSheet(
            onDismissRequest = { drillCategory = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
        ) {
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                CategoryBadge(c)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(c.label, style = MaterialTheme.typography.titleLarge)
                    Text("${Dates.monthLabel(offset)} · ${Money.format(list.sumOf { it.amount })}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            LazyColumn(contentPadding = PaddingValues(12.dp)) {
                items(list, key = { it.id }) { e -> ExpenseRow(e, onClick = { drillCategory = null; onOpen(e) }) }
            }
        }
    }
}

@Composable
private fun CategoryShareRow(c: CategoryInfo, amount: Double, count: Int, share: Float, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryBadge(c, 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(c.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(Money.format(amount), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    Box(Modifier.fillMaxWidth(share.coerceIn(0.01f, 1f)).height(6.dp).clip(CircleShape).background(c.color()))
                }
                Spacer(Modifier.width(10.dp))
                Text("${(share * 100).roundToInt()}% · $count", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
