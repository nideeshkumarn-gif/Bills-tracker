package com.billstracker.app.security

import android.content.Context
import android.os.SystemClock
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Stores a salted PBKDF2 hash of the 4-digit PIN and tracks whether the app is locked. */
class PinManager private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("security", Context.MODE_PRIVATE)

    private val _locked = MutableStateFlow(hasPin())
    val locked: StateFlow<Boolean> = _locked.asStateFlow()
    private var backgroundedAt: Long = -1
    private var picking = false

    fun hasPin(): Boolean = prefs.contains("hash")

    fun setPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        prefs.edit()
            .putString("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("hash", Base64.encodeToString(derive(pin, salt), Base64.NO_WRAP))
            .apply()
        _locked.value = false
    }

    fun check(pin: String): Boolean {
        val salt = Base64.decode(prefs.getString("salt", null) ?: return false, Base64.NO_WRAP)
        val expected = prefs.getString("hash", null) ?: return false
        val ok = Base64.encodeToString(derive(pin, salt), Base64.NO_WRAP) == expected
        if (ok) _locked.value = false
        return ok
    }

    fun unlock() { _locked.value = false }

    fun onAppBackground() { backgroundedAt = SystemClock.elapsedRealtime() }

    /**
     * The app opened a picker itself. Locking at the usual delay would throw away the screen waiting for the
     * result, so allow a few minutes for this one trip.
     */
    fun onPickerOpened() { picking = true }
    fun onPickerClosed() { picking = false }

    fun onAppForeground(delaySeconds: Int) {
        val delay = if (picking) maxOf(delaySeconds, PICKER_SECONDS) else delaySeconds
        picking = false
        if (!hasPin()) return
        if (backgroundedAt < 0) return
        if (SystemClock.elapsedRealtime() - backgroundedAt >= delay * 1000L) _locked.value = true
        backgroundedAt = -1
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
            .generateSecret(PBEKeySpec(pin.toCharArray(), salt, 20_000, 256)).encoded

    companion object {
        private const val PICKER_SECONDS = 180

        @Volatile private var instance: PinManager? = null
        fun get(context: Context): PinManager = instance ?: synchronized(this) {
            instance ?: PinManager(context.applicationContext).also { instance = it }
        }
    }
}
