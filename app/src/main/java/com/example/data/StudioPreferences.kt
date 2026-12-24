package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "forge_studio_prefs")

enum class ThemeMode {
  SYSTEM,
  DARK,
  LIGHT,
}

data class StudioSettings(
  val defaultPackagePrefix: String = "com.forge",
  val defaultMinSdk: Int = 24,
  val autoSign: Boolean = true,
  val autoAlign: Boolean = true,
  val themeMode: ThemeMode = ThemeMode.DARK,
)

class StudioPreferences(private val context: Context) {

  private object Keys {
    val DEFAULT_PREFIX = stringPreferencesKey("default_package_prefix")
    val DEFAULT_MIN_SDK = intPreferencesKey("default_min_sdk")
    val AUTO_SIGN = booleanPreferencesKey("auto_sign")
    val AUTO_ALIGN = booleanPreferencesKey("auto_align")
    val THEME_MODE = stringPreferencesKey("theme_mode")
  }

  val settingsFlow: Flow<StudioSettings> =
    context.studioDataStore.data.map { prefs ->
      val modeName = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
      val mode = ThemeMode.entries.firstOrNull { it.name == modeName } ?: ThemeMode.DARK
      StudioSettings(
        defaultPackagePrefix = prefs[Keys.DEFAULT_PREFIX] ?: "com.forge",
        defaultMinSdk = prefs[Keys.DEFAULT_MIN_SDK] ?: 24,
        autoSign = prefs[Keys.AUTO_SIGN] ?: true,
        autoAlign = prefs[Keys.AUTO_ALIGN] ?: true,
        themeMode = mode,
      )
    }

  suspend fun updateDefaultPrefix(prefix: String) {
    context.studioDataStore.edit { it[Keys.DEFAULT_PREFIX] = prefix.trim().lowercase() }
  }

  suspend fun updateDefaultMinSdk(sdk: Int) {
    context.studioDataStore.edit { it[Keys.DEFAULT_MIN_SDK] = sdk.coerceIn(21, 35) }
  }

  suspend fun updateAutoSign(enabled: Boolean) {
    context.studioDataStore.edit { it[Keys.AUTO_SIGN] = enabled }
  }

  suspend fun updateAutoAlign(enabled: Boolean) {
    context.studioDataStore.edit { it[Keys.AUTO_ALIGN] = enabled }
  }

  suspend fun updateThemeMode(mode: ThemeMode) {
    context.studioDataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }
}
