package com.example.mindview.data.recent

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

private const val RECENT_DOCUMENTS_STORE = "recent_documents"

/** Single process-wide DataStore instance holding the recents list. */
internal val Context.recentDocumentsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = RECENT_DOCUMENTS_STORE,
)
