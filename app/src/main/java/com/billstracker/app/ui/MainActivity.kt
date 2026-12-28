package com.billstracker.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.billstracker.app.data.Expense
import com.billstracker.app.notify.EveningReminder
import com.billstracker.app.security.PinManager
import com.billstracker.app.settings.SettingsStore
import com.billstracker.app.ui.screens.CreatePin
import com.billstracker.app.ui.screens.ExpenseEditorSheet
import com.billstracker.app.ui.screens.HomeScreen
import com.billstracker.app.ui.screens.InsightsScreen
import com.billstracker.app.ui.screens.LockScreen
import com.billstracker.app.ui.screens.Onboarding
import com.billstracker.app.ui.screens.SettingsScreen
import com.billstracker.app.ui.theme.BillsTheme
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    private val pins by lazy { PinManager.get(this) }
    private val store by lazy { SettingsStore.get(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val settings by store.state.collectAsStateWithLifecycle()
            BillsTheme(settings) { AppRoot() }
        }
    }

    override fun onStart() {
        super.onStart()
        pins.onAppForeground(store.current.lockDelaySeconds)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) pins.onAppBackground()
    }

    private fun biometricAvailable(): Boolean =
        BiometricManager.from(this).canAuthenticate(BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

    private fun showBiometric() {
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { pins.unlock() }
        })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Bills Tracker")
                .setAllowedAuthenticators(BIOMETRIC_WEAK)
                .setNegativeButtonText("Use PIN")
                .build()
        )
    }

    private fun granted(p: String) = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED
    private fun smsGranted() = granted(Manifest.permission.RECEIVE_SMS)
    private fun notificationsGranted() = Build.VERSION.SDK_INT < 33 || granted(Manifest.permission.POST_NOTIFICATIONS)

    @Composable
    private fun AppRoot() {
        val settings by store.state.collectAsStateWithLifecycle()
        val locked by pins.locked.collectAsStateWithLifecycle()
        var smsOk by remember { mutableStateOf(smsGranted()) }
        var notifOk by remember { mutableStateOf(notificationsGranted()) }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { smsOk = smsGranted(); notifOk = notificationsGranted() }

        val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            smsOk = smsGranted(); notifOk = notificationsGranted()
        }
        val requestPermissions = {
            val perms = buildList {
                add(Manifest.permission.RECEIVE_SMS); add(Manifest.permission.READ_SMS)
                if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
            }
            permLauncher.launch(perms.toTypedArray())
        }

        val screen = when {
            !settings.onboarded || !pins.hasPin() -> 0
            locked -> 1
            else -> 2
        }
        AnimatedContent(screen, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "root") { s ->
            when (s) {
                0 -> Onboarding(
                    onPinCreated = { pins.setPin(it) },
                    smsGranted = smsOk,
                    notificationsGranted = notifOk,
                    onRequestPermissions = requestPermissions,
                    onFinish = { store.update { it.copy(onboarded = true) } },
                )
                1 -> LockScreen(
                    check = { pins.check(it) },
                    onBiometric = if (settings.biometric && biometricAvailable()) ({ showBiometric() }) else null,
                )
                else -> MainScaffold(smsOk, notifOk, requestPermissions)
            }
        }
    }

    private enum class Tab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector) {
        HOME("Home", Icons.Outlined.Home, Icons.Filled.Home),
        INSIGHTS("Insights", Icons.Outlined.PieChart, Icons.Filled.PieChart),
        SETTINGS("Settings", Icons.Outlined.Settings, Icons.Filled.Settings),
    }

    @Composable
    private fun MainScaffold(smsOk: Boolean, notifOk: Boolean, requestPermissions: () -> Unit) {
        val vm: MainViewModel = viewModel()
        val expenses by vm.expenses.collectAsStateWithLifecycle()
        val settings by store.state.collectAsStateWithLifecycle()
        var tab by rememberSaveable { mutableIntStateOf(0) }
        var editing by remember { mutableStateOf<Expense?>(null) }
        var adding by rememberSaveable { mutableStateOf(false) }
        var changingPin by remember { mutableStateOf(false) }
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()

        val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
            if (uri != null) vm.exportCsv(uri) { ok -> toast(if (ok) "Exported" else "Export failed") }
        }

        val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) vm.restoreCsv(uri) { toast(it) }
        }

        // Opened from a notification with an expense id: jump straight into it.
        LaunchedEffect(expenses) {
            val id = intent.getLongExtra(QuickEntryActivity.EXTRA_ID, -1)
            if (id > 0) {
                expenses?.firstOrNull { it.id == id }?.let { editing = it; intent.removeExtra(QuickEntryActivity.EXTRA_ID) }
            }
        }

        if (changingPin) {
            CreatePin(title = "New PIN", onCreated = { pins.setPin(it); changingPin = false; toast("PIN changed") }, onCancel = { changingPin = false })
            return
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                NavigationBar {
                    Tab.entries.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = { Icon(if (tab == i) t.selectedIcon else t.icon, null) },
                            label = { Text(t.label) },
                        )
                    }
                }
            },
            floatingActionButton = {
                // Insights has its own Add button, because this one would cover the amounts there.
                if (tab == 0) {
                    ExtendedFloatingActionButton(
                        onClick = { adding = true },
                        icon = { Icon(Icons.Filled.Add, null) },
                        text = { Text("Add") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            },
        ) { padding ->
            // Padding on the box, not inside the lists, keeps scrolled content out from under the status bar.
            Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
                val belowBar = PaddingValues(bottom = padding.calculateBottomPadding())
                val list = expenses ?: emptyList()
                AnimatedContent(tab, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "tabs") { t ->
                    when (t) {
                        0 -> HomeScreen(list, settings.monthlyBudget, belowBar) { editing = it }
                        1 -> InsightsScreen(list, belowBar, onAdd = { adding = true }) { editing = it }
                        else -> SettingsScreen(
                            settings = settings,
                            contentPadding = belowBar,
                            smsGranted = smsOk,
                            notificationsGranted = notifOk,
                            biometricAvailable = biometricAvailable(),
                            onUpdate = { store.update(it) },
                            onReminder = { on, minutes ->
                                store.update { it.copy(reminder = on, reminderMinutes = minutes) }
                                EveningReminder.onSettingsChanged(this@MainActivity)
                            },
                            onRequestPermissions = requestPermissions,
                            onChangePin = { changingPin = true },
                            onImport = {
                                if (!smsOk) requestPermissions()
                                else vm.importInbox { n -> toast(if (n == 0) "Nothing new found" else "Added $n entries") }
                            },
                            onExport = { exportLauncher.launch("bills-tracker-export.csv") },
                            onRestore = { restoreLauncher.launch(arrayOf("*/*")) },
                        )
                    }
                }
            }
        }

        if (adding) {
            ExpenseEditorSheet(
                initial = null,
                onSave = { e, _ -> vm.save(e); adding = false },
                onDismiss = { adding = false },
            )
        }
        editing?.let { e ->
            ExpenseEditorSheet(
                initial = e,
                onSave = { saved, similar ->
                    vm.save(saved, similar) { filed ->
                        scope.launch {
                            val result = snackbar.showSnackbar(
                                "${filed.size} similar also filed under ${saved.categoryInfo.label}",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Long,
                            )
                            if (result == SnackbarResult.ActionPerformed) vm.undoSimilar(filed, saved.category)
                        }
                    }
                    editing = null
                },
                onDismiss = { editing = null },
                onIgnore = { vm.ignore(e); editing = null },
                onDelete = { vm.delete(e); editing = null },
            )
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
