package com.example.i18n

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class AppLanguage(val code: String, val nativeName: String, val isRtl: Boolean) {
    FR("fr", "Français", false),
    EN("en", "English", false),
    ES("es", "Español", false),
    AR("ar", "العربية", true);

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: FR
    }
}

private val Context.languageDataStore by preferencesDataStore(name = "klipflow_language_prefs")

class LanguagePreferenceStore(private val context: Context) {
    private val keyLang = stringPreferencesKey("preferred_language")

    val languageFlow: Flow<AppLanguage> = context.languageDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[keyLang])
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.languageDataStore.edit { prefs ->
            prefs[keyLang] = language.code
        }
    }
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.FR }
val LocalAppStrings = staticCompositionLocalOf { AppStrings.forLanguage(AppLanguage.FR) }
