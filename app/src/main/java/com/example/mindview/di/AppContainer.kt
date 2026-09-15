package com.example.mindview.di

import android.content.Context
import com.example.mindview.data.document.SafDocumentAccessRepository
import com.example.mindview.data.recent.DataStoreRecentDocumentsRepository
import com.example.mindview.data.recent.recentDocumentsDataStore
import com.example.mindview.domain.repository.DocumentAccessRepository
import com.example.mindview.domain.repository.RecentDocumentsRepository
import com.example.mindview.domain.usecase.ForgetDocumentUseCase
import com.example.mindview.domain.usecase.OpenDocumentUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Manual dependency container held by the [com.example.mindview.MindViewApplication].
 *
 * Everything is lazy and application-scoped. ViewModels pull what they need from here through
 * their factories, which keeps construction explicit and swappable in tests.
 */
class AppContainer(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    val recentDocumentsRepository: RecentDocumentsRepository by lazy {
        DataStoreRecentDocumentsRepository(context.recentDocumentsDataStore)
    }

    val documentAccessRepository: DocumentAccessRepository by lazy {
        SafDocumentAccessRepository(context, ioDispatcher)
    }

    val openDocument: OpenDocumentUseCase by lazy {
        OpenDocumentUseCase(documentAccessRepository, recentDocumentsRepository)
    }

    val forgetDocument: ForgetDocumentUseCase by lazy {
        ForgetDocumentUseCase(documentAccessRepository, recentDocumentsRepository)
    }
}
