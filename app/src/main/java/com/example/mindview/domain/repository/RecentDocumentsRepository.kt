package com.example.mindview.domain.repository

import com.example.mindview.domain.model.DocumentRef
import kotlinx.coroutines.flow.Flow

/** Stores the documents the user opened most recently, newest first. */
interface RecentDocumentsRepository {

    /** Emits a new list every time the recents change. */
    val recentDocuments: Flow<List<DocumentRef>>

    /** Adds [document], or moves it to the top if its URI is already known. */
    suspend fun record(document: DocumentRef)

    suspend fun remove(uri: String)

    suspend fun clear()
}
