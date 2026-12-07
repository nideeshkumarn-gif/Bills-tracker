package com.billstracker.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.billstracker.app.ui.components.PinPad
import com.billstracker.app.ui.theme.heroGradient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
private fun AppMark() {
    Box(
        Modifier.size(72.dp).clip(CircleShape).background(Brush.linearGradient(heroGradient())),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(32.dp)) }
}

/** Shown when the app is locked. [check] runs off the main thread. */
@Composable
fun LockScreen(check: (String) -> Boolean, onBiometric: (() -> Unit)?) {
    var pin by remember { mutableStateOf("") }
    var errorTick by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { onBiometric?.invoke() }
    LaunchedEffect(pin) {
        if (pin.length == 4) {
            val ok = withContext(Dispatchers.Default) { check(pin) }
            if (!ok) { error = true; errorTick++; delay(450); pin = ""; error = false }
        }
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppMark()
        Spacer(Modifier.height(20.dp))
        Text("Welcome back", style = MaterialTheme.typography.headlineSmall)
        Text(if (error) "Wrong PIN, try again" else "Enter your PIN", style = MaterialTheme.typography.bodyMedium,
            color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(32.dp))
        PinPad(
            entered = pin,
            error = error,
            onDigit = { if (pin.length < 4) pin += it },
            onDelete = { pin = pin.dropLast(1) },
            onBiometric = onBiometric,
        )
    }
}

/** Two-step "create PIN / confirm PIN". */
@Composable
fun CreatePin(title: String = "Create a PIN", onCreated: (String) -> Unit, onCancel: (() -> Unit)? = null) {
    var first by remember { mutableStateOf<String?>(null) }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    LaunchedEffect(pin) {
        if (pin.length == 4) {
            delay(150)
            val f = first
            when {
                f == null -> { first = pin; pin = "" }
                f == pin -> onCreated(pin)
                else -> { error = true; delay(450); error = false; first = null; pin = "" }
            }
        }
    }

    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppMark()
        Spacer(Modifier.height(20.dp))
        AnimatedContent(first == null, label = "pinTitle") { isFirst ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (isFirst) title else "Confirm your PIN", style = MaterialTheme.typography.headlineSmall)
                Text(
                    when { error -> "PINs didn't match, start again"; isFirst -> "4 digits to keep your spends private"; else -> "Enter it once more" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(32.dp))
        PinPad(entered = pin, error = error, onDigit = { if (pin.length < 4) pin += it }, onDelete = { pin = pin.dropLast(1) })
        if (onCancel != null) {
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onCancel) { Text("Cancel") }
        }
    }
}

/** First-run: welcome → PIN → permissions. */
@Composable
fun Onboarding(
    onPinCreated: (String) -> Unit,
    smsGranted: Boolean,
    notificationsGranted: Boolean,
    onRequestPermissions: () -> Unit,
    onFinish: () -> Unit,
) {
    var step by remember { mutableIntStateOf(0) }
    AnimatedContent(step, label = "onboarding") { s ->
        when (s) {
            0 -> Column(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()
                    .verticalScroll(rememberScrollState()).padding(28.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier.size(84.dp).clip(MaterialTheme.shapes.extraLarge).background(Brush.linearGradient(heroGradient())),
                    contentAlignment = Alignment.Center,
                ) { Text("₹", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onPrimary) }
                Spacer(Modifier.height(28.dp))
                Text("Track every rupee,\nwithout the effort.", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(24.dp))
                Feature("📩", "Spends from bank, card and UPI SMS are picked up instantly")
                Feature("👆", "One tap to pick a category, add a note right from the notification")
                Feature("📊", "See where your money goes, by category, day and card")
                Feature("🔒", "Locked with your PIN and fingerprint")
                Spacer(Modifier.height(32.dp))
                Button(onClick = { step = 1 }, modifier = Modifier.fillMaxWidth().height(56.dp), shape = MaterialTheme.shapes.large) {
                    Text("Get started")
                }
            }
            1 -> CreatePin(onCreated = { onPinCreated(it); step = 2 })
            else -> Column(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(28.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text("📩", style = MaterialTheme.typography.displaySmall)
                Spacer(Modifier.height(16.dp))
                Text("Catch spends automatically", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Allow SMS so the app can spot bank, card and UPI alerts the moment they arrive, and notifications so it can ask you for the category and note. Your messages never leave your phone.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(20.dp))
                PermissionLine("Read bank SMS", smsGranted)
                PermissionLine("Show spend pop-ups", notificationsGranted)
                Spacer(Modifier.height(28.dp))
                if (!smsGranted || !notificationsGranted) {
                    Button(onClick = onRequestPermissions, modifier = Modifier.fillMaxWidth().height(56.dp), shape = MaterialTheme.shapes.large) {
                        Text("Allow")
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onFinish, modifier = Modifier.fillMaxWidth().height(52.dp), shape = MaterialTheme.shapes.large) {
                        Text("Skip, I'll add spends myself")
                    }
                } else {
                    Button(onClick = onFinish, modifier = Modifier.fillMaxWidth().height(56.dp), shape = MaterialTheme.shapes.large) {
                        Text("Done")
                    }
                }
            }
        }
    }
}

@Composable
private fun Feature(emoji: String, text: String) {
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Text(emoji, style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun PermissionLine(label: String, granted: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (granted) "✅" else "⬜", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Start)
    }
}
