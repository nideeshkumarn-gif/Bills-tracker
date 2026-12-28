package com.billstracker.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.billstracker.app.data.Expense
import com.billstracker.app.model.Category
import com.billstracker.app.model.CategoryInfo
import com.billstracker.app.util.Dates
import com.billstracker.app.util.IconImage
import com.billstracker.app.util.Money

fun Category.color(): Color = Color(colorHex)
fun CategoryInfo.color(): Color = Color(colorHex)

/** Green used for money coming in. */
val IncomeGreen = Color(0xFF2E9E5B)

/** Corner radius and background strength of a category icon, as a share of its size and of the category color. */
const val BADGE_CORNER = 0.32f
const val BADGE_TINT = 0.18f

@Composable
fun CategoryBadge(category: CategoryInfo, size: Dp = 44.dp, color: Color = category.color()) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * BADGE_CORNER))
            .background(color.copy(alpha = BADGE_TINT)),
        contentAlignment = Alignment.Center,
    ) {
        val image = rememberIcon(category.image)
        if (image != null) Image(image, null, Modifier.fillMaxSize())
        else Text(category.emoji, fontSize = (size.value * 0.45f).sp)
    }
}

/** The category's picture icon, or null when it uses an emoji. */
@Composable
fun rememberIcon(image: String?): ImageBitmap? = remember(image) { image?.let { IconImage.decode(it) }?.asImageBitmap() }

@Composable
fun ExpenseRow(e: Expense, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryBadge(e.categoryInfo)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(e.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = buildString {
                append(if (e.note.isNotBlank()) e.note else e.categoryInfo.label)
                append(" · ").append(e.sourceLabel)
                if (!e.countsInTotals) append(" · Not in totals")
            }
            Text(
                sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                (if (e.isIncome) "+" else "−") + Money.format(e.amount),
                style = MaterialTheme.typography.titleMedium,
                color = if (!e.countsInTotals) MaterialTheme.colorScheme.onSurfaceVariant else if (e.isIncome) IncomeGreen else Color.Unspecified,
            )
            Text(Dates.time(e.timestamp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

data class Slice(val label: String, val value: Double, val color: Color)

/** Animated donut chart with a center label. */
@Composable
fun DonutChart(slices: List<Slice>, centerTop: String, centerBottom: String, modifier: Modifier = Modifier) {
    val progress = remember(slices) { Animatable(0f) }
    LaunchedEffect(slices) { progress.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(8.dp)) {
            val stroke = size.minDimension * 0.13f
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            val total = slices.sumOf { it.value }.takeIf { it > 0 } ?: return@Canvas
            var start = -90f
            slices.forEach { s ->
                val sweep = (s.value / total * 360f).toFloat() * progress.value
                // A thin slice gets a thinner gap, so that the gap never swallows it.
                val gap = if (slices.size > 1) minOf(2.5f, sweep * 0.4f) else 0f
                drawArc(s.color, start + gap / 2, sweep - gap, false, Offset(inset, inset), arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Butt))
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerTop, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(centerBottom, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Simple animated bar chart (e.g. spend per day). [highlight] index is drawn in the accent color. */
@Composable
fun BarChart(values: List<Double>, highlight: Int, modifier: Modifier = Modifier) {
    val max = values.maxOrNull()?.takeIf { it > 0 } ?: 1.0
    val anim by animateFloatAsState(1f, tween(700), label = "bars")
    val base = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val accent = MaterialTheme.colorScheme.primary
    val empty = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier.fillMaxWidth().height(120.dp)) {
        if (values.isEmpty()) return@Canvas
        val slot = size.width / values.size
        val barW = slot * 0.6f
        values.forEachIndexed { i, v ->
            val h = if (v <= 0) 4f else ((v / max).toFloat() * size.height * anim).coerceAtLeast(6f)
            drawRoundRect(
                color = when { v <= 0 -> empty; i == highlight -> accent; else -> base },
                topLeft = Offset(i * slot + (slot - barW) / 2, size.height - h),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2, barW / 2),
            )
        }
    }
}

/** 4-dot PIN entry with a numeric keypad. */
@Composable
fun PinPad(
    entered: String,
    error: Boolean,
    onDigit: (Char) -> Unit,
    onDelete: () -> Unit,
    onBiometric: (() -> Unit)? = null,
    length: Int = 4,
) {
    val shake = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(error) {
        if (error) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            for (x in listOf(-18f, 18f, -12f, 12f, -6f, 0f)) shake.animateTo(x, spring(stiffness = Spring.StiffnessHigh))
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.graphicsLayer { translationX = shake.value }, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            repeat(length) { i ->
                val filled = i < entered.length
                val scale by animateFloatAsState(if (filled) 1.15f else 1f, label = "dot")
                Box(
                    Modifier
                        .size(16.dp)
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .clip(CircleShape)
                        .background(
                            when {
                                error -> MaterialTheme.colorScheme.error
                                filled -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            }
                        )
                )
            }
        }
        Spacer(Modifier.height(36.dp))
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "bio", "0", "del")
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                row.forEach { k ->
                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            when (k) {
                                "del" -> onDelete()
                                "bio" -> onBiometric?.invoke()
                                else -> onDigit(k[0])
                            }
                        },
                        enabled = k != "bio" || onBiometric != null,
                        shape = CircleShape,
                        color = if (k.length == 1) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
                        modifier = Modifier.size(72.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            when (k) {
                                "del" -> Icon(Icons.AutoMirrored.Filled.Backspace, "Delete")
                                "bio" -> if (onBiometric != null) Icon(Icons.Filled.Fingerprint, "Use fingerprint", Modifier.size(30.dp), tint = MaterialTheme.colorScheme.primary)
                                else -> Text(k, fontSize = 26.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}
