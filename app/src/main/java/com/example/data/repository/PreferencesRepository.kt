package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.StageSoundOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.theaterPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "theater_fullday_prefs"
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val STAGE_SOUND = stringPreferencesKey("stage_sound")
        val SOUND_MUTED = booleanPreferencesKey("sound_muted")
        val PRIVATE_PUSH_ENABLED = booleanPreferencesKey("private_push_enabled")
    }

    val stageSoundFlow: Flow<StageSoundOption> = context.theaterPrefsDataStore.data.map { prefs ->
        StageSoundOption.fromKey(prefs[Keys.STAGE_SOUND])
    }

    val soundMutedFlow: Flow<Boolean> = context.theaterPrefsDataStore.data.map { prefs ->
        prefs[Keys.SOUND_MUTED] ?: false
    }

    val privatePushEnabledFlow: Flow<Boolean> = context.theaterPrefsDataStore.data.map { prefs ->
        prefs[Keys.PRIVATE_PUSH_ENABLED] ?: true
    }

    suspend fun setStageSound(option: StageSoundOption) {
        context.theaterPrefsDataStore.edit { prefs ->
            prefs[Keys.STAGE_SOUND] = option.key
        }
    }

    suspend fun setSoundMuted(muted: Boolean) {
        context.theaterPrefsDataStore.edit { prefs ->
            prefs[Keys.SOUND_MUTED] = muted
        }
    }

    suspend fun setPrivatePushEnabled(enabled: Boolean) {
        context.theaterPrefsDataStore.edit { prefs ->
            prefs[Keys.PRIVATE_PUSH_ENABLED] = enabled
        }
    }
}
