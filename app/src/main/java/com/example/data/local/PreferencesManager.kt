package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppThemeMode
import com.example.data.model.EditorViewMode
import com.example.data.model.PageSizePreset
import com.example.ui.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.wordDocDataStore by preferencesDataStore(name = "worddoc_prefs")

data class AppPreferences(
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val language: AppLanguage = AppLanguage.EN,
    val defaultFont: String = "Inter",
    val defaultPageSize: PageSizePreset = PageSizePreset.A4,
    val defaultViewMode: EditorViewMode = EditorViewMode.PRINT,
    val autoSaveEnabled: Boolean = true,
    val equationModeEnabled: Boolean = false,
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val DEFAULT_FONT = stringPreferencesKey("default_font")
        val DEFAULT_PAGE_SIZE = stringPreferencesKey("default_page_size")
        val DEFAULT_VIEW_MODE = stringPreferencesKey("default_view_mode")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val EQUATION_MODE = booleanPreferencesKey("equation_mode")
    }

    val preferencesFlow: Flow<AppPreferences> = context.wordDocDataStore.data.map { prefs ->
        AppPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                ?: AppThemeMode.LIGHT,
            language = prefs[Keys.LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                ?: AppLanguage.EN,
            defaultFont = prefs[Keys.DEFAULT_FONT] ?: "Inter",
            defaultPageSize = prefs[Keys.DEFAULT_PAGE_SIZE]?.let { runCatching { PageSizePreset.valueOf(it) }.getOrNull() }
                ?: PageSizePreset.A4,
            defaultViewMode = prefs[Keys.DEFAULT_VIEW_MODE]?.let { runCatching { EditorViewMode.valueOf(it) }.getOrNull() }
                ?: EditorViewMode.PRINT,
            autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true,
            equationModeEnabled = prefs[Keys.EQUATION_MODE] ?: false,
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.wordDocDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.wordDocDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setDefaultFont(font: String) {
        context.wordDocDataStore.edit { it[Keys.DEFAULT_FONT] = font }
    }

    suspend fun setDefaultPageSize(size: PageSizePreset) {
        context.wordDocDataStore.edit { it[Keys.DEFAULT_PAGE_SIZE] = size.name }
    }

    suspend fun setDefaultViewMode(mode: EditorViewMode) {
        context.wordDocDataStore.edit { it[Keys.DEFAULT_VIEW_MODE] = mode.name }
    }

    suspend fun setAutoSave(enabled: Boolean) {
        context.wordDocDataStore.edit { it[Keys.AUTO_SAVE] = enabled }
    }

    suspend fun setEquationModeEnabled(enabled: Boolean) {
        context.wordDocDataStore.edit { it[Keys.EQUATION_MODE] = enabled }
    }
}
