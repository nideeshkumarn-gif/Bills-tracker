package com.billstracker.app.ui.screens

import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.billstracker.app.data.Expense
import com.billstracker.app.ui.components.CategoryBadge
import com.billstracker.app.ui.components.ExpenseRow
import com.billstracker.app.ui.components.IncomeGreen
import com.billstracker.app.ui.components.SectionTitle
import com.billstracker.app.ui.theme.heroGradient
import com.billstracker.app.util.Dates
import com.billstracker.app.util.Money
import java.util.Calendar
import kotlin.math.abs

@Composable
fun HomeScreen(
    expenses: List<Expense>,
    budget: Double,
    contentPadding: PaddingValues,
    onOpen: (Expense) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }

    val (monthStart, monthEnd) = remember { Dates.monthRange(0) }
    val today = remember { Dates.startOfDay() }
    val weekStart = remember { Dates.startOfWeek() }
    val counted = expenses.filter { it.countsInTotals }
    val spends = counted.filter { !it.isIncome }
    val month = spends.filter { it.timestamp in monthStart until monthEnd }
    val monthTotal = month.sumOf { it.amount }
    val monthIncome = counted.filter { it.isIncome && it.timestamp in monthStart until monthEnd }.sumOf { it.amount }
    val todayTotal = spends.filter { it.timestamp >= today }.sumOf { it.amount }
    val weekTotal = spends.filter { it.timestamp >= weekStart }.sumOf { it.amount }
    val pending = expenses.filter { it.pending }

    val list = if (query.isBlank()) expenses.filter { !it.pending } else expenses.filter {
        val q = query.trim().lowercase()
        it.merchant.lowercase().contains(q) || it.note.lowercase().contains(q) ||
            it.categoryInfo.label.lowercase().contains(q) || it.sourceLabel.lowercase().contains(q)
    }
    val grouped = list.take(300).groupBy { Dates.startOfDay(it.timestamp) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 96.dp,
        ),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(greeting(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Your spending", style = MaterialTheme.typography.headlineMedium)
                }
                IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                    Icon(Icons.Filled.Search, "Search")
                }
            }
            if (searching) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    placeholder = { Text("Search shop, note, category…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    shape = MaterialTheme.shapes.large,
                    keyboardOptions = KeyboardOptions.Default,
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        if (!searching) item {
            HeroCard(monthTotal, todayTotal, weekTotal, budget, monthIncome)
        }

        if (!searching && pending.isNotEmpty()) item {
            SectionTitle("To review (${pending.size})", Modifier.padding(horizontal = 4.dp)) {
                Icon(Icons.Outlined.NotificationsActive, null, tint = MaterialTheme.colorScheme.tertiary)
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(pending, key = { it.id }) { e -> PendingCard(e) { onOpen(e) } }
            }
        }

        if (grouped.isEmpty()) item {
            EmptyState(searching)
        }

        grouped.forEach { (day, items) ->
            item(key = "h$day") {
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 20.dp, bottom = 6.dp)) {
                    Text(Dates.dayHeader(day), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    val dayIn = items.filter { it.isIncome && it.countsInTotals }.sumOf { it.amount }
                    val dayOut = items.filter { !it.isIncome && it.countsInTotals }.sumOf { it.amount }
                    if (dayIn > 0) {
                        Text("+" + Money.format(dayIn), style = MaterialTheme.typography.labelLarge, color = IncomeGreen)
                        if (dayOut > 0) Text("  ·  ", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (dayOut > 0 || dayIn == 0.0) {
                        Text(Money.format(dayOut), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            items(items, key = { it.id }) { e ->
                ExpenseRow(e, onClick = { onOpen(e) }, modifier = Modifier.animateItem())
            }
        }
    }
}

@Composable
private fun HeroCard(month: Double, today: Double, week: Double, budget: Double, income: Double) {
    val onHero = MaterialTheme.colorScheme.onPrimary
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.linearGradient(heroGradient()))
            .padding(22.dp)
            .animateContentSize(),
    ) {
        // Decorative circles
        Box(Modifier.align(Alignment.TopEnd).size(120.dp).padding(0.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f)))
        Column {
            Text("Spent in ${Dates.monthLabel(0).substringBefore(' ')}", color = onHero.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium)
            Text(Money.format(month), color = onHero, style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HeroPill("Today", Money.format(today), onHero, Modifier.weight(1f))
                HeroPill("This week", Money.format(week), onHero, Modifier.weight(1f))
            }
            if (income > 0) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HeroPill("Received", "+" + Money.format(income), onHero, Modifier.weight(1f))
                    val net = income - month
                    HeroPill(if (net >= 0) "Saved" else "Overspent", Money.format(abs(net)), onHero, Modifier.weight(1f))
                }
            }
            if (budget > 0) {
                Spacer(Modifier.height(16.dp))
                val used = (month / budget).toFloat()
                LinearProgressIndicator(
                    progress = { used.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                    color = if (used > 1f) Color(0xFFFFB4AB) else onHero,
                    trackColor = onHero.copy(alpha = 0.25f),
                    drawStopIndicator = {},
                )
                Spacer(Modifier.height(6.dp))
                val left = budget - month
                Text(
                    if (left >= 0) "${Money.format(left)} left of ${Money.format(budget)} budget"
                    else "${Money.format(-left)} over your ${Money.format(budget)} budget",
                    color = onHero.copy(alpha = 0.9f), style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun HeroPill(label: String, value: String, color: Color, modifier: Modifier) {
    Column(
        modifier.clip(MaterialTheme.shapes.medium).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(label, color = color.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium)
        Text(value, color = color, style = MaterialTheme.typography.titleMedium, maxLines = 1)
    }
}

@Composable
private fun PendingCard(e: Expense, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.width(200.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryBadge(e.categoryInfo, 36.dp)
                Spacer(Modifier.width(10.dp))
                Text((if (e.isIncome) "+" else "") + Money.format(e.amount), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            Text(e.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(e.sourceLabel, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.75f))
            Spacer(Modifier.height(6.dp))
            Text("Tap to add category & note", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
        }
    }
}

@Composable
private fun EmptyState(searching: Boolean) {
    Column(Modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (searching) "🔍" else "🧾", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(12.dp))
        Text(if (searching) "Nothing matches" else "No expenses yet", style = MaterialTheme.typography.titleMedium)
        Text(
            if (searching) "Try another word" else "Spends and money received from bank SMS will pop up here.\nOr tap + to add one yourself.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}
