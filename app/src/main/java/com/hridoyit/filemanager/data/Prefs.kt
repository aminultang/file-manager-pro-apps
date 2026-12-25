package com.hridoyit.filemanager.data

import android.content.Context
import android.content.res.Configuration
import com.hridoyit.filemanager.ui.AppTheme
import com.hridoyit.filemanager.ui.ThemeMode
import java.util.Locale

/** Small settings that must survive a restart. */
class Prefs(context: Context) {
    private val store = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** "bn", "en", or null when the user has not chosen yet. */
    var language: String?
        get() = store.getString("language", null)
        set(value) = store.edit().putString("language", value).apply()

    var theme: AppTheme
        get() = enumOr(store.getString("theme", null), AppTheme.DEFAULT)
        set(value) = store.edit().putString("theme", value.name).apply()

    var mode: ThemeMode
        get() = enumOr(store.getString("mode", null), ThemeMode.SYSTEM)
        set(value) = store.edit().putString("mode", value.name).apply()

    var permissionSkipped: Boolean
        get() = store.getBoolean("permission_skipped", false)
        set(value) = store.edit().putBoolean("permission_skipped", value).apply()

    /** Names of the tool sections left open; PDF and images are open at first. */
    var openSections: Set<String>
        get() = store.getStringSet("open_sections", null)?.toSet() ?: setOf("PDF", "IMAGE")
        set(value) = store.edit().putStringSet("open_sections", value).apply()

    private inline fun <reified T : Enum<T>> enumOr(name: String?, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: fallback

    companion object {
        /** Wraps a context so that its strings come in the chosen language. */
        fun localized(base: Context): Context {
            val language = Prefs(base).language ?: "bn"
            val config = Configuration(base.resources.configuration)
            config.setLocale(Locale.forLanguageTag(language))
            return base.createConfigurationContext(config)
        }
    }
}
