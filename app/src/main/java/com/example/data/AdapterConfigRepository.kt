package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AdapterConfig
import com.example.model.VideoJobRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "goku_studio_prefs")

class AdapterConfigRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val SERVER_BASE_URL = stringPreferencesKey("server_base_url")
        val AUTH_TOKEN = stringPreferencesKey("auth_token")
        val HEALTH_PATH = stringPreferencesKey("health_path")
        val GENERATE_PATH = stringPreferencesKey("generate_path")
        val STATUS_PATH_TEMPLATE = stringPreferencesKey("status_path_template")
        val JOB_HISTORY_JSON = stringPreferencesKey("job_history_json")
    }

    val adapterConfigFlow: Flow<AdapterConfig> = context.studioDataStore.data.map { prefs ->
        AdapterConfig(
            serverBaseUrl = prefs[Keys.SERVER_BASE_URL] ?: "",
            authToken = prefs[Keys.AUTH_TOKEN] ?: "",
            healthPath = prefs[Keys.HEALTH_PATH] ?: "/health",
            generatePath = prefs[Keys.GENERATE_PATH] ?: "/v1/videos/generations",
            statusPathTemplate = prefs[Keys.STATUS_PATH_TEMPLATE] ?: "/v1/videos/generations/{id}"
        )
    }

    val jobsFlow: Flow<List<VideoJobRecord>> = context.studioDataStore.data.map { prefs ->
        val raw = prefs[Keys.JOB_HISTORY_JSON] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<VideoJobRecord>>(raw) }.getOrDefault(emptyList())
    }

    suspend fun saveConfig(config: AdapterConfig) {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.SERVER_BASE_URL] = config.serverBaseUrl.trim()
            prefs[Keys.AUTH_TOKEN] = config.authToken.trim()
            prefs[Keys.HEALTH_PATH] = config.healthPath.trim().ifEmpty { "/health" }
            prefs[Keys.GENERATE_PATH] = config.generatePath.trim().ifEmpty { "/v1/videos/generations" }
            prefs[Keys.STATUS_PATH_TEMPLATE] =
                config.statusPathTemplate.trim().ifEmpty { "/v1/videos/generations/{id}" }
        }
    }

    suspend fun saveJobs(jobs: List<VideoJobRecord>) {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.JOB_HISTORY_JSON] = json.encodeToString(jobs.take(50))
        }
    }
}
