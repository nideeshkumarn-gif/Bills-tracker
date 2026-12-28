package com.billstracker.app.settings

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) { SYSTEM("Auto"), LIGHT("Light"), DARK("Dark") }

enum class Palette(val label: String, val seed: Long) {
    INDIGO("Indigo", 0xFF5B5BD6),
    EMERALD("Emerald", 0xFF0E9F6E),
    SUNSET("Sunset", 0xFFF2673A),
    OCEAN("Ocean", 0xFF0B84C6),
    ROSE("Rose", 0xFFD6336C),
}

data class Settings(
    val onboarded: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val palette: Palette = Palette.INDIGO,
    val dynamicColor: Boolean = false,
    val biometric: Boolean = true,
    val lockDelaySeconds: Int = 30,
    val monthlyBudget: Double = 0.0,
    val smsAlerts: Boolean = true,
    /** Remind once a day about spends without a category. */
    val reminder: Boolean = true,
    /** Time of that reminder, in minutes after midnight. */
    val reminderMinutes: Int = 21 * 60,
)

/** Tiny SharedPreferences-backed settings with a StateFlow for Compose. */
class SettingsStore private constructor(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<Settings> = _state.asStateFlow()
    val current: Settings get() = _state.value

    private fun read() = Settings(
        onboarded = prefs.getBoolean("onboarded", false),
        themeMode = runCatching { ThemeMode.valueOf(prefs.getString("themeMode", null)!!) }.getOrDefault(ThemeMode.SYSTEM),
        palette = runCatching { Palette.valueOf(prefs.getString("palette", null)!!) }.getOrDefault(Palette.INDIGO),
        dynamicColor = prefs.getBoolean("dynamicColor", false),
        biometric = prefs.getBoolean("biometric", true),
        lockDelaySeconds = prefs.getInt("lockDelay", 30),
        monthlyBudget = prefs.getFloat("budget", 0f).toDouble(),
        smsAlerts = prefs.getBoolean("smsAlerts", true),
        reminder = prefs.getBoolean("reminder", true),
        reminderMinutes = prefs.getInt("reminderMinutes", 21 * 60),
    )

    fun update(block: (Settings) -> Settings) {
        val s = block(_state.value)
        prefs.edit()
            .putBoolean("onboarded", s.onboarded)
            .putString("themeMode", s.themeMode.name)
            .putString("palette", s.palette.name)
            .putBoolean("dynamicColor", s.dynamicColor)
            .putBoolean("biometric", s.biometric)
            .putInt("lockDelay", s.lockDelaySeconds)
            .putFloat("budget", s.monthlyBudget.toFloat())
            .putBoolean("smsAlerts", s.smsAlerts)
            .putBoolean("reminder", s.reminder)
            .putInt("reminderMinutes", s.reminderMinutes)
            .apply()
        _state.value = s
    }

    companion object {
        @Volatile private var instance: SettingsStore? = null
        fun get(context: Context): SettingsStore = instance ?: synchronized(this) {
            instance ?: SettingsStore(context.applicationContext).also { instance = it }
        }
    }
}
