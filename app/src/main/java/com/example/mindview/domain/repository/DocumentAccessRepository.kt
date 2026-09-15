package com.example.mindview.domain.repository

import com.example.mindview.domain.model.DocumentMetadata

/** Grants and inspects long-lived access to documents picked through the system file picker. */
interface DocumentAccessRepository {

    /**
     * Takes a persistable read permission so the document stays reachable across process death.
     * Returns `false` when the provider did not offer a persistable grant; the document can
     * usually still be read for the lifetime of this grant.
     */
    suspend fun persistAccess(uri: String): Boolean

    suspend fun releaseAccess(uri: String)

    /** Returns `null` when the document is gone or access was revoked. */
    suspend fun readMetadata(uri: String): DocumentMetadata?
}
