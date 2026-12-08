package com.example.apexdialer.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.apexPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "apex_dialer_prefs")

enum class AppThemeMode { SYSTEM, LIGHT, DARK, AMOLED }
enum class DialPadStyle { CLASSIC, MINIMAL, GLASSMORPHISM, AMOLED, ROUNDED, COMPACT, ACCESSIBILITY }
enum class LandingTab { HOME, RECENTS, KEYPAD, CONTACTS, FAVORITES }

data class AppPreferences(
    val onboardingCompleted: Boolean = false,
    val appThemeMode: AppThemeMode = AppThemeMode.DARK,
    val useDynamicColor: Boolean = false,
    val customAccentHex: String = "#2563EB",
    val compactLayout: Boolean = false,
    val largeTextMode: Boolean = false,
    val reducedMotion: Boolean = false,
    val oneHandedMode: Boolean = false,
    val defaultLandingTab: LandingTab = LandingTab.HOME,
    val dialPadStyle: DialPadStyle = DialPadStyle.GLASSMORPHISM,
    val keypadSoundsEnabled: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val globalThemeId: String = "theme_midnight_amoled",
    val activeWallpaperId: String = "wp_aurora_silk",
    val randomWallpaperRotation: Boolean = false,
    val preferredSimMode: String = "ASK", // ASK, SIM_1, SIM_2
    val showPostCallSummary: Boolean = true,
    val hideNotesOnLockScreen: Boolean = true,
    val screenshotProtection: Boolean = false,
    val appLockEnabled: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val blockUnknownNumbers: Boolean = false,
    val blockPrivateNumbers: Boolean = false,
    val blockInternationalNumbers: Boolean = false,
    val missedCallNotifications: Boolean = true,
    val blockedCallNotifications: Boolean = true,
    val privacyRedactNotifications: Boolean = false,
    val voicemailNumber: String = ""
)

class AppPreferencesRepository(private val context: Context) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val APP_THEME_MODE = stringPreferencesKey("app_theme_mode")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val CUSTOM_ACCENT_HEX = stringPreferencesKey("custom_accent_hex")
        val COMPACT_LAYOUT = booleanPreferencesKey("compact_layout")
        val LARGE_TEXT_MODE = booleanPreferencesKey("large_text_mode")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val ONE_HANDED_MODE = booleanPreferencesKey("one_handed_mode")
        val DEFAULT_LANDING_TAB = stringPreferencesKey("default_landing_tab")
        val DIAL_PAD_STYLE = stringPreferencesKey("dial_pad_style")
        val KEYPAD_SOUNDS = booleanPreferencesKey("keypad_sounds")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val GLOBAL_THEME_ID = stringPreferencesKey("global_theme_id")
        val ACTIVE_WALLPAPER_ID = stringPreferencesKey("active_wallpaper_id")
        val RANDOM_WALLPAPER_ROTATION = booleanPreferencesKey("random_wallpaper_rotation")
        val PREFERRED_SIM_MODE = stringPreferencesKey("preferred_sim_mode")
        val SHOW_POST_CALL_SUMMARY = booleanPreferencesKey("show_post_call_summary")
        val HIDE_NOTES_LOCKSCREEN = booleanPreferencesKey("hide_notes_lockscreen")
        val SCREENSHOT_PROTECTION = booleanPreferencesKey("screenshot_protection")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val BLOCK_UNKNOWN = booleanPreferencesKey("block_unknown")
        val BLOCK_PRIVATE = booleanPreferencesKey("block_private")
        val BLOCK_INTERNATIONAL = booleanPreferencesKey("block_international")
        val MISSED_CALL_NOTIFS = booleanPreferencesKey("missed_call_notifs")
        val BLOCKED_CALL_NOTIFS = booleanPreferencesKey("blocked_call_notifs")
        val PRIVACY_REDACT_NOTIFS = booleanPreferencesKey("privacy_redact_notifs")
        val VOICEMAIL_NUMBER = stringPreferencesKey("voicemail_number")
    }

    val preferencesFlow: Flow<AppPreferences> = context.apexPrefsDataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            AppPreferences(
                onboardingCompleted = p[Keys.ONBOARDING_COMPLETED] ?: false,
                appThemeMode = runCatching { AppThemeMode.valueOf(p[Keys.APP_THEME_MODE] ?: "DARK") }.getOrDefault(AppThemeMode.DARK),
                useDynamicColor = p[Keys.USE_DYNAMIC_COLOR] ?: false,
                customAccentHex = p[Keys.CUSTOM_ACCENT_HEX] ?: "#2563EB",
                compactLayout = p[Keys.COMPACT_LAYOUT] ?: false,
                largeTextMode = p[Keys.LARGE_TEXT_MODE] ?: false,
                reducedMotion = p[Keys.REDUCED_MOTION] ?: false,
                oneHandedMode = p[Keys.ONE_HANDED_MODE] ?: false,
                defaultLandingTab = runCatching { LandingTab.valueOf(p[Keys.DEFAULT_LANDING_TAB] ?: "HOME") }.getOrDefault(LandingTab.HOME),
                dialPadStyle = runCatching { DialPadStyle.valueOf(p[Keys.DIAL_PAD_STYLE] ?: "GLASSMORPHISM") }.getOrDefault(DialPadStyle.GLASSMORPHISM),
                keypadSoundsEnabled = p[Keys.KEYPAD_SOUNDS] ?: true,
                hapticFeedbackEnabled = p[Keys.HAPTIC_FEEDBACK] ?: true,
                globalThemeId = p[Keys.GLOBAL_THEME_ID] ?: "theme_midnight_amoled",
                activeWallpaperId = p[Keys.ACTIVE_WALLPAPER_ID] ?: "wp_aurora_silk",
                randomWallpaperRotation = p[Keys.RANDOM_WALLPAPER_ROTATION] ?: false,
                preferredSimMode = p[Keys.PREFERRED_SIM_MODE] ?: "ASK",
                showPostCallSummary = p[Keys.SHOW_POST_CALL_SUMMARY] ?: true,
                hideNotesOnLockScreen = p[Keys.HIDE_NOTES_LOCKSCREEN] ?: true,
                screenshotProtection = p[Keys.SCREENSHOT_PROTECTION] ?: false,
                appLockEnabled = p[Keys.APP_LOCK_ENABLED] ?: false,
                biometricLockEnabled = p[Keys.BIOMETRIC_LOCK_ENABLED] ?: false,
                blockUnknownNumbers = p[Keys.BLOCK_UNKNOWN] ?: false,
                blockPrivateNumbers = p[Keys.BLOCK_PRIVATE] ?: false,
                blockInternationalNumbers = p[Keys.BLOCK_INTERNATIONAL] ?: false,
                missedCallNotifications = p[Keys.MISSED_CALL_NOTIFS] ?: true,
                blockedCallNotifications = p[Keys.BLOCKED_CALL_NOTIFS] ?: true,
                privacyRedactNotifications = p[Keys.PRIVACY_REDACT_NOTIFS] ?: false,
                voicemailNumber = p[Keys.VOICEMAIL_NUMBER] ?: ""
            )
        }

    suspend fun update(transform: (MutablePreferences) -> Unit) {
        context.apexPrefsDataStore.edit(transform)
    }

    suspend fun setOnboardingCompleted(done: Boolean) = update { it[Keys.ONBOARDING_COMPLETED] = done }
    suspend fun setThemeMode(mode: AppThemeMode) = update { it[Keys.APP_THEME_MODE] = mode.name }
    suspend fun setDynamicColor(enabled: Boolean) = update { it[Keys.USE_DYNAMIC_COLOR] = enabled }
    suspend fun setCustomAccent(hex: String) = update { it[Keys.CUSTOM_ACCENT_HEX] = hex }
    suspend fun setDialPadStyle(style: DialPadStyle) = update { it[Keys.DIAL_PAD_STYLE] = style.name }
    suspend fun setLandingTab(tab: LandingTab) = update { it[Keys.DEFAULT_LANDING_TAB] = tab.name }
    suspend fun setGlobalThemeId(id: String) = update { it[Keys.GLOBAL_THEME_ID] = id }
    suspend fun setActiveWallpaperId(id: String) = update { it[Keys.ACTIVE_WALLPAPER_ID] = id }
    suspend fun setPreferredSimMode(mode: String) = update { it[Keys.PREFERRED_SIM_MODE] = mode }
    suspend fun setKeypadSounds(enabled: Boolean) = update { it[Keys.KEYPAD_SOUNDS] = enabled }
    suspend fun setHapticFeedback(enabled: Boolean) = update { it[Keys.HAPTIC_FEEDBACK] = enabled }
    suspend fun setPostCallSummary(enabled: Boolean) = update { it[Keys.SHOW_POST_CALL_SUMMARY] = enabled }
    suspend fun setHideNotesOnLockScreen(enabled: Boolean) = update { it[Keys.HIDE_NOTES_LOCKSCREEN] = enabled }
    suspend fun setScreenshotProtection(enabled: Boolean) = update { it[Keys.SCREENSHOT_PROTECTION] = enabled }
    suspend fun setAppLockEnabled(enabled: Boolean) = update { it[Keys.APP_LOCK_ENABLED] = enabled }
    suspend fun setBiometricLockEnabled(enabled: Boolean) = update { it[Keys.BIOMETRIC_LOCK_ENABLED] = enabled }
    suspend fun setBlockUnknown(enabled: Boolean) = update { it[Keys.BLOCK_UNKNOWN] = enabled }
    suspend fun setBlockPrivate(enabled: Boolean) = update { it[Keys.BLOCK_PRIVATE] = enabled }
    suspend fun setBlockInternational(enabled: Boolean) = update { it[Keys.BLOCK_INTERNATIONAL] = enabled }
    suspend fun setCompactLayout(enabled: Boolean) = update { it[Keys.COMPACT_LAYOUT] = enabled }
    suspend fun setLargeTextMode(enabled: Boolean) = update { it[Keys.LARGE_TEXT_MODE] = enabled }
    suspend fun setReducedMotion(enabled: Boolean) = update { it[Keys.REDUCED_MOTION] = enabled }
    suspend fun setOneHandedMode(enabled: Boolean) = update { it[Keys.ONE_HANDED_MODE] = enabled }
    suspend fun setRandomWallpaperRotation(enabled: Boolean) = update { it[Keys.RANDOM_WALLPAPER_ROTATION] = enabled }
    suspend fun setMissedCallNotifications(enabled: Boolean) = update { it[Keys.MISSED_CALL_NOTIFS] = enabled }
    suspend fun setBlockedCallNotifications(enabled: Boolean) = update { it[Keys.BLOCKED_CALL_NOTIFS] = enabled }
    suspend fun setPrivacyRedactNotifications(enabled: Boolean) = update { it[Keys.PRIVACY_REDACT_NOTIFS] = enabled }
    suspend fun setVoicemailNumber(number: String) = update { it[Keys.VOICEMAIL_NUMBER] = number }
}
