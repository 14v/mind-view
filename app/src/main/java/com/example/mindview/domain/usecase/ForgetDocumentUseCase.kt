package com.example.mindview.domain.usecase

import com.example.mindview.domain.repository.DocumentAccessRepository
import com.example.mindview.domain.repository.RecentDocumentsRepository

/** Drops a document from the recents list and releases the permission held for it. */
class ForgetDocumentUseCase(
    private val documentAccess: DocumentAccessRepository,
    private val recentDocuments: RecentDocumentsRepository,
) {
    suspend operator fun invoke(uri: String) {
        recentDocuments.remove(uri)
        documentAccess.releaseAccess(uri)
    }
}
