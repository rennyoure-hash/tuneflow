package com.tuneflow.music.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tuneflow.music.model.AudioQuality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tuneflow_settings")

class SettingsStore(private val context: Context) {

    private object Keys {
        val AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val UPDATE_CHANNEL = stringPreferencesKey("update_channel")
    }

    val audioQuality: Flow<AudioQuality> = context.dataStore.data.map { prefs ->
        val saved = prefs[Keys.AUDIO_QUALITY]
        AudioQuality.entries.firstOrNull { it.name == saved } ?: AudioQuality.BEST
    }

    val updateChannel: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.UPDATE_CHANNEL] ?: "STABLE"
    }

    suspend fun setAudioQuality(quality: AudioQuality) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUDIO_QUALITY] = quality.name
        }
    }

    suspend fun setUpdateChannel(channel: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.UPDATE_CHANNEL] = channel
        }
    }
}
