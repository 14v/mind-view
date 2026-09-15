package com.example.mindview.domain.usecase

import com.example.mindview.domain.repository.DocumentAccessRepository
import com.example.mindview.domain.repository.RecentDocumentsRepository
import javax.inject.Inject

/** Drops a document from the recents list and releases the permission held for it. */
class ForgetDocumentUseCase @Inject constructor(
    private val documentAccess: DocumentAccessRepository,
    private val recentDocuments: RecentDocumentsRepository,
) {
    suspend operator fun invoke(uri: String) {
        recentDocuments.remove(uri)
        documentAccess.releaseAccess(uri)
    }
}
