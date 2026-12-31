package id.voicenusa

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("consent")

data class Consent(val accessibility: Boolean = false, val onlineSpeech: Boolean = false)

class ConsentStore(private val context: Context) {
    private val access = booleanPreferencesKey("accessibility")
    private val online = booleanPreferencesKey("online_speech")
    val flow = context.store.data.map { Consent(it[access] ?: false, it[online] ?: false) }
    suspend fun setAccessibility(value: Boolean) { context.store.edit { it[access] = value } }
    suspend fun setOnlineSpeech(value: Boolean) { context.store.edit { it[online] = value } }
}
