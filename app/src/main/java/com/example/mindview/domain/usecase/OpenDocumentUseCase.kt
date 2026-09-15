package com.example.mindview.domain.usecase

import com.example.mindview.domain.TimeProvider
import com.example.mindview.domain.model.DocumentRef
import com.example.mindview.domain.repository.DocumentAccessRepository
import com.example.mindview.domain.repository.RecentDocumentsRepository
import javax.inject.Inject

/**
 * Opens the document at [uri]: secures long-lived access, reads its metadata and promotes it to
 * the top of the recents list.
 *
 * Used both for freshly picked documents and for reopening a recent one, so the caller does not
 * have to care where the URI came from. A document that can no longer be read fails instead of
 * being recorded.
 */
class OpenDocumentUseCase @Inject constructor(
    private val documentAccess: DocumentAccessRepository,
    private val recentDocuments: RecentDocumentsRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(uri: String): Result<DocumentRef> = runCatching {
        documentAccess.persistAccess(uri)
        val metadata = documentAccess.readMetadata(uri)
            ?: throw DocumentUnavailableException(uri)
        DocumentRef(
            uri = uri,
            name = metadata.name,
            sizeBytes = metadata.sizeBytes,
            lastOpenedAt = timeProvider.nowMillis(),
        ).also { recentDocuments.record(it) }
    }
}

/** The document behind a URI was moved, deleted, or its permission was revoked. */
class DocumentUnavailableException(uri: String) : IllegalStateException("Cannot read document: $uri")
