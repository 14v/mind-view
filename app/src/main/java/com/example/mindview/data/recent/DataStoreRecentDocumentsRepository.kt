package com.example.mindview.data.recent

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.mindview.domain.model.DocumentRef
import com.example.mindview.domain.repository.RecentDocumentsRepository
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Persists recents as a JSON list in a preferences DataStore.
 *
 * The list is small and always read as a whole, so a single serialized value is cheaper than a
 * database and keeps the repository a pure Flow source.
 */
class DataStoreRecentDocumentsRepository(
    private val dataStore: DataStore<Preferences>,
    private val json: Json = Json { ignoreUnknownKeys = true },
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) : RecentDocumentsRepository {

    override val recentDocuments: Flow<List<DocumentRef>> = dataStore.data
        .catch { cause ->
            // A corrupt or unreadable store should degrade to "no recents", not crash the screen.
            if (cause is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw cause
        }
        .map { preferences -> preferences.decodeDocuments() }

    override suspend fun record(document: DocumentRef) {
        dataStore.edit { preferences ->
            val updated = (listOf(document) + preferences.decodeDocuments())
                .distinctBy { it.uri }
                .take(maxEntries)
            preferences[KEY_DOCUMENTS] = json.encodeToString(updated)
        }
    }

    override suspend fun remove(uri: String) {
        dataStore.edit { preferences ->
            val updated = preferences.decodeDocuments().filterNot { it.uri == uri }
            preferences[KEY_DOCUMENTS] = json.encodeToString(updated)
        }
    }

    override suspend fun clear() {
        dataStore.edit { preferences -> preferences.remove(KEY_DOCUMENTS) }
    }

    private fun Preferences.decodeDocuments(): List<DocumentRef> {
        val encoded = this[KEY_DOCUMENTS] ?: return emptyList()
        return runCatching { json.decodeFromString<List<DocumentRef>>(encoded) }
            .getOrDefault(emptyList())
            .sortedByDescending { it.lastOpenedAt }
    }

    private companion object {
        const val DEFAULT_MAX_ENTRIES = 10
        val KEY_DOCUMENTS = stringPreferencesKey("documents")
    }
}
