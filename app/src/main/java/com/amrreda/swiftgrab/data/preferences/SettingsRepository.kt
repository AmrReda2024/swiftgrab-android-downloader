package com.amrreda.swiftgrab.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.swiftGrabDataStore: DataStore<Preferences> by preferencesDataStore(name = "swiftgrab_settings")

enum class ThemeMode { SYSTEM, DARK, LIGHT }

data class AppSettings(
    val language: String = "ar",
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dynamicColor: Boolean = false,
    val defaultSegments: Int = 8,
    val maxConcurrentDownloads: Int = 3,
    val speedLimitKbps: Int = 0, // 0 = Unlimited
    val wifiOnly: Boolean = false,
    val maxRetries: Int = 3,
    val clipboardMonitor: Boolean = true,
    val nightScheduleEnabled: Boolean = false,
    val nightStartMinutes: Int = 120, // 02:00 AM
    val nightEndMinutes: Int = 480,   // 08:00 AM
    val vaultBiometricEnabled: Boolean = true,
    val hasVaultPin: Boolean = false
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val DEFAULT_SEGMENTS = intPreferencesKey("default_segments")
        val MAX_CONCURRENT = intPreferencesKey("max_concurrent")
        val SPEED_LIMIT_KBPS = intPreferencesKey("speed_limit_kbps")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val MAX_RETRIES = intPreferencesKey("max_retries")
        val CLIPBOARD_MONITOR = booleanPreferencesKey("clipboard_monitor")
        val NIGHT_SCHEDULE_ENABLED = booleanPreferencesKey("night_schedule_enabled")
        val NIGHT_START_MINUTES = intPreferencesKey("night_start_minutes")
        val NIGHT_END_MINUTES = intPreferencesKey("night_end_minutes")
        val VAULT_BIOMETRIC_ENABLED = booleanPreferencesKey("vault_biometric_enabled")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val VAULT_PIN_SALT = stringPreferencesKey("vault_pin_salt")
    }

    val settingsFlow: Flow<AppSettings> = context.swiftGrabDataStore.data.map { prefs ->
        AppSettings(
            language = prefs[Keys.LANGUAGE] ?: "ar",
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            defaultSegments = (prefs[Keys.DEFAULT_SEGMENTS] ?: 8).coerceIn(1, 16),
            maxConcurrentDownloads = (prefs[Keys.MAX_CONCURRENT] ?: 3).coerceIn(1, 5),
            speedLimitKbps = (prefs[Keys.SPEED_LIMIT_KBPS] ?: 0).coerceAtLeast(0),
            wifiOnly = prefs[Keys.WIFI_ONLY] ?: false,
            maxRetries = (prefs[Keys.MAX_RETRIES] ?: 3).coerceIn(0, 10),
            clipboardMonitor = prefs[Keys.CLIPBOARD_MONITOR] ?: true,
            nightScheduleEnabled = prefs[Keys.NIGHT_SCHEDULE_ENABLED] ?: false,
            nightStartMinutes = prefs[Keys.NIGHT_START_MINUTES] ?: 120,
            nightEndMinutes = prefs[Keys.NIGHT_END_MINUTES] ?: 480,
            vaultBiometricEnabled = prefs[Keys.VAULT_BIOMETRIC_ENABLED] ?: true,
            hasVaultPin = !prefs[Keys.VAULT_PIN_HASH].isNullOrBlank() && !prefs[Keys.VAULT_PIN_SALT].isNullOrBlank()
        )
    }

    suspend fun getCurrentSettings(): AppSettings = settingsFlow.first()

    suspend fun setLanguage(lang: String) {
        context.swiftGrabDataStore.edit { it[Keys.LANGUAGE] = if (lang == "en") "en" else "ar" }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.swiftGrabDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.swiftGrabDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setDefaultSegments(count: Int) {
        context.swiftGrabDataStore.edit { it[Keys.DEFAULT_SEGMENTS] = count.coerceIn(1, 16) }
    }

    suspend fun setMaxConcurrentDownloads(count: Int) {
        context.swiftGrabDataStore.edit { it[Keys.MAX_CONCURRENT] = count.coerceIn(1, 5) }
    }

    suspend fun setSpeedLimitKbps(kbps: Int) {
        context.swiftGrabDataStore.edit { it[Keys.SPEED_LIMIT_KBPS] = kbps.coerceAtLeast(0) }
    }

    suspend fun setWifiOnly(enabled: Boolean) {
        context.swiftGrabDataStore.edit { it[Keys.WIFI_ONLY] = enabled }
    }

    suspend fun setMaxRetries(retries: Int) {
        context.swiftGrabDataStore.edit { it[Keys.MAX_RETRIES] = retries.coerceIn(0, 10) }
    }

    suspend fun setClipboardMonitor(enabled: Boolean) {
        context.swiftGrabDataStore.edit { it[Keys.CLIPBOARD_MONITOR] = enabled }
    }

    suspend fun setNightSchedule(enabled: Boolean, startMinutes: Int, endMinutes: Int) {
        context.swiftGrabDataStore.edit {
            it[Keys.NIGHT_SCHEDULE_ENABLED] = enabled
            it[Keys.NIGHT_START_MINUTES] = startMinutes.coerceIn(0, 1439)
            it[Keys.NIGHT_END_MINUTES] = endMinutes.coerceIn(0, 1439)
        }
    }

    suspend fun setVaultBiometricEnabled(enabled: Boolean) {
        context.swiftGrabDataStore.edit { it[Keys.VAULT_BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setVaultPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = hashPin(pin, salt)
        val encoder = Base64.getEncoder()
        context.swiftGrabDataStore.edit {
            it[Keys.VAULT_PIN_SALT] = encoder.encodeToString(salt)
            it[Keys.VAULT_PIN_HASH] = encoder.encodeToString(hash)
        }
    }

    suspend fun verifyVaultPin(pin: String): Boolean {
        val prefs = context.swiftGrabDataStore.data.first()
        val saltStr = prefs[Keys.VAULT_PIN_SALT] ?: return false
        val hashStr = prefs[Keys.VAULT_PIN_HASH] ?: return false
        val decoder = Base64.getDecoder()
        val salt = runCatching { decoder.decode(saltStr) }.getOrNull() ?: return false
        val expectedHash = runCatching { decoder.decode(hashStr) }.getOrNull() ?: return false
        val computed = hashPin(pin, salt)
        return computed.contentEquals(expectedHash)
    }

    private fun hashPin(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 10_000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }
}
