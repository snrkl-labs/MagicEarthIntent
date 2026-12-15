package org.snrkl.magicearthintent.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * Settings Repository: Preferences DataStore for [DefaultAction] and [FallbackMode].
 *
 * Per profile by nature of Android users. Link Family enabled state is deliberately NOT stored
 * here: it lives in PackageManager component state, so the two can never disagree.
 */
class SettingsRepository(context: Context) {
    private val store = context.applicationContext.settingsStore

    val defaultAction: Flow<DefaultAction> = store.data.map { prefs ->
        prefs[DEFAULT_ACTION_KEY].toEnum(DefaultAction.ShowPlace)
    }

    val fallbackMode: Flow<FallbackMode> = store.data.map { prefs ->
        prefs[FALLBACK_MODE_KEY].toEnum(FallbackMode.Alert)
    }

    suspend fun currentDefaultAction(): DefaultAction = defaultAction.first()
    suspend fun currentFallbackMode(): FallbackMode = fallbackMode.first()

    suspend fun setDefaultAction(value: DefaultAction) {
        store.edit { it[DEFAULT_ACTION_KEY] = value.name }
    }

    suspend fun setFallbackMode(value: FallbackMode) {
        store.edit { it[FALLBACK_MODE_KEY] = value.name }
    }

    private companion object {
        val DEFAULT_ACTION_KEY = stringPreferencesKey("default_action")
        val FALLBACK_MODE_KEY = stringPreferencesKey("fallback_mode")
    }
}

private inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
    enumValues<E>().firstOrNull { it.name == this } ?: default
