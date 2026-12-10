package com.example.i18n

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Locale

private val Context.appLanguageDataStore by preferencesDataStore(name = "app_language_prefs")

enum class AppLanguage(val code: String, val locale: Locale) {
    ENGLISH("en", Locale.ENGLISH),
    BANGLA("bn", Locale("bn", "BD"));

    companion object {
        fun fromCode(raw: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: ENGLISH
    }
}

object AppLanguageHolder {
    @Volatile
    var current: AppLanguage = AppLanguage.ENGLISH
}

class AppLanguagePreferences(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("app_language")

    val languageFlow: Flow<AppLanguage> = context.appLanguageDataStore.data.map { prefs ->
        val lang = AppLanguage.fromCode(prefs[keyLanguage])
        AppLanguageHolder.current = lang
        lang
    }

    suspend fun getLanguage(): AppLanguage = languageFlow.first()

    suspend fun setLanguage(language: AppLanguage) {
        AppLanguageHolder.current = language
        context.appLanguageDataStore.edit { prefs ->
            prefs[keyLanguage] = language.code
        }
    }
}

fun Context.localizedResources(language: AppLanguage = AppLanguageHolder.current): Resources {
    val currentLocale = resources.configuration.locales[0]
    if (currentLocale != null && currentLocale.language.equals(language.locale.language, ignoreCase = true)) {
        return resources
    }
    val config = Configuration(resources.configuration)
    config.setLocale(language.locale)
    return createConfigurationContext(config).resources
}

fun Context.localizedString(@StringRes id: Int, vararg formatArgs: Any): String {
    val res = localizedResources(AppLanguageHolder.current)
    return if (formatArgs.isEmpty()) res.getString(id) else res.getString(id, *formatArgs)
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ENGLISH }
val LocalAppLocale = staticCompositionLocalOf { Locale.ENGLISH }
val LocalAppResources = compositionLocalOf<Resources> {
    error("LocalAppResources not provided")
}

@Composable
fun tr(@StringRes id: Int): String = LocalAppResources.current.getString(id)

@Composable
fun tr(@StringRes id: Int, vararg formatArgs: Any): String =
    LocalAppResources.current.getString(id, *formatArgs)
