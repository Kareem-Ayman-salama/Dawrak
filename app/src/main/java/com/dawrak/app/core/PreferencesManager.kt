package com.dawrak.app.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dawrakDataStore: DataStore<Preferences> by preferencesDataStore(name = "dawrak_preferences")

data class UserPreferences(
    val language: AppLanguage = AppLanguage.ARABIC,
    val darkTheme: Boolean = true,
    val demoModeEnabled: Boolean = false,
    val demoRole: String = "CUSTOMER",
    val demoBarberId: String = "barber_bo_gasser"
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val DEMO_MODE = booleanPreferencesKey("demo_mode_enabled")
        val DEMO_ROLE = stringPreferencesKey("demo_role")
        val DEMO_BARBER_ID = stringPreferencesKey("demo_barber_id")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dawrakDataStore.data.map { prefs ->
        UserPreferences(
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            demoModeEnabled = prefs[Keys.DEMO_MODE] ?: false,
            demoRole = prefs[Keys.DEMO_ROLE] ?: "CUSTOMER",
            demoBarberId = prefs[Keys.DEMO_BARBER_ID] ?: "barber_bo_gasser"
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dawrakDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun toggleLanguage(current: AppLanguage) {
        val next = if (current == AppLanguage.ARABIC) AppLanguage.ENGLISH else AppLanguage.ARABIC
        setLanguage(next)
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dawrakDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        context.dawrakDataStore.edit { it[Keys.DEMO_MODE] = enabled }
    }

    suspend fun setDemoRole(role: String) {
        context.dawrakDataStore.edit { it[Keys.DEMO_ROLE] = role }
    }

    suspend fun setDemoBarberId(barberId: String) {
        context.dawrakDataStore.edit { it[Keys.DEMO_BARBER_ID] = barberId }
    }
}
