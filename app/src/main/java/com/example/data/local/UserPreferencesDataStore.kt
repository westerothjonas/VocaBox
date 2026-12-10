package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "vokabelbox_prefs")

class UserPreferencesDataStore(private val context: Context) {

    companion object {
        private val ACTIVE_ACCOUNT_ID = longPreferencesKey("active_account_id")
        private val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val activeAccountId: Flow<Long?> = context.dataStore.data.map { prefs ->
        prefs[ACTIVE_ACCOUNT_ID]?.takeIf { it > 0L }
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        when (prefs[THEME_MODE]) {
            ThemeMode.LIGHT.name -> ThemeMode.LIGHT
            ThemeMode.DARK.name -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
    }

    suspend fun setActiveAccountId(accountId: Long?) {
        context.dataStore.edit { prefs ->
            if (accountId == null) {
                prefs.remove(ACTIVE_ACCOUNT_ID)
            } else {
                prefs[ACTIVE_ACCOUNT_ID] = accountId
            }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[THEME_MODE] = mode.name
        }
    }
}
