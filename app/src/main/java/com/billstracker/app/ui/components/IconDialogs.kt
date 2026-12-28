package com.billstracker.app.ui.components

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.billstracker.app.R
import com.billstracker.app.model.IconLibrary
import com.billstracker.app.util.CropFrame
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/** Icons that emoji lack, or that many phones can't show yet. */
private val internetDrawings = listOf(
    "Wi-Fi" to R.drawable.icon_wifi,
    "Broadband router" to R.drawable.icon_router,
    "Network cable" to R.drawable.icon_ethernet,
)

/** All the ready-made icons by topic, plus a field for any other emoji. */
@Composable
fun IconPickerDialog(
    selected: String?,
    tint: Color,
    onPick: (String) -> Unit,
    onPickDrawing: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    // Older phones can't draw the newest emoji; leave those out rather than show empty boxes.
    val groups = remember {
        val paint = Paint()
        IconLibrary.groups.map { (title, icons) -> title to icons.filter { paint.hasGlyph(it) } }.filter { it.second.isNotEmpty() }
    }
    var typed by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose an icon") },
        text = {
            Column {
                OutlinedTextField(
                    value = typed,
                    onValueChange = { v -> if (v.length <= 8) typed = v },
                    label = { Text("Or type any emoji") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                LazyVerticalGrid(GridCells.Adaptive(44.dp), Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
                    groups.forEach { (title, icons) ->
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                title,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                            )
                        }
                        if (title == IconLibrary.INTERNET) items(internetDrawings) { (name, drawing) ->
                            Box(
                                Modifier.size(44.dp).clip(CircleShape).clickable { onPickDrawing(drawing) },
                                contentAlignment = Alignment.Center,
                            ) { Image(painterResource(drawing), name, Modifier.size(26.dp)) }
                        }
                        items(icons) { e -> EmojiChoice(e, e == selected, tint) { onPick(e) } }
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = typed.isNotBlank(), onClick = { onPick(typed.trim()) }) { Text("Use typed") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun EmojiChoice(emoji: String, selected: Boolean, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape)
            .background(if (selected) tint.copy(alpha = 0.25f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(emoji, fontSize = 22.sp) }
}

/** Drag and zoom [source] in a frame shaped like the finished icon. */
@Composable
fun CropIconDialog(source: Bitmap, tint: Color, onDone: (CropFrame) -> Unit, onDismiss: () -> Unit) {
    val image = remember(source) { source.asImageBitmap() }
    var frame by remember(source) { mutableStateOf(CropFrame.cover(source.width, source.height)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust your icon") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Drag to move. Pinch or use the slider to zoom.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                Canvas(
                    Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(220.dp * BADGE_CORNER))
                        .background(tint.copy(alpha = BADGE_TINT))
                        .pointerInput(source) {
                            detectTransformGestures { centroid, pan, zoom, _ ->
                                frame = frame.transform(
                                    zoom,
                                    centroid.x / size.width - 0.5f, centroid.y / size.height - 0.5f,
                                    pan.x / size.width, pan.y / size.height,
                                )
                            }
                        }
                        .semantics { contentDescription = "Icon preview" },
                ) {
                    drawImage(
                        image,
                        dstOffset = IntOffset((frame.left * size.width).roundToInt(), (frame.top * size.height).roundToInt()),
                        dstSize = IntSize((frame.width * size.width).roundToInt(), (frame.height * size.height).roundToInt()),
                        filterQuality = FilterQuality.Medium,
                    )
                }
                Spacer(Modifier.height(8.dp))
                // Each step of the slider multiplies the size, so zooming feels even.
                val range = frame.maxScale / frame.minScale
                Slider(
                    value = ln(frame.scale / frame.minScale) / ln(range),
                    onValueChange = { v -> frame = frame.transform(frame.minScale * range.pow(v) / frame.scale) },
                    modifier = Modifier.semantics { contentDescription = "Zoom" },
                )
            }
        },
        confirmButton = { TextButton(onClick = { onDone(frame) }) { Text("Use image") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
