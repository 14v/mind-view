package com.example.mindview.ui.welcome

import com.example.mindview.domain.TimeProvider
import com.example.mindview.domain.model.DocumentMetadata
import com.example.mindview.domain.model.DocumentRef
import com.example.mindview.domain.repository.DocumentAccessRepository
import com.example.mindview.domain.repository.RecentDocumentsRepository
import com.example.mindview.domain.usecase.ForgetDocumentUseCase
import com.example.mindview.domain.usecase.OpenDocumentUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WelcomeViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val recents = FakeRecentDocumentsRepository()
    private val access = FakeDocumentAccessRepository()

    private fun viewModel() = WelcomeViewModel(
        recentDocumentsRepository = recents,
        openDocument = OpenDocumentUseCase(access, recents, TimeProvider { FIXED_NOW }),
        forgetDocument = ForgetDocumentUseCase(access, recents),
    )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `picking a document emits DocumentOpened and records it as recent`() = runTest(dispatcher) {
        access.metadata["content://doc/1"] = DocumentMetadata("Notes.md", 128)
        val viewModel = viewModel()

        viewModel.onDocumentPicked("content://doc/1")

        val event = viewModel.events.first()
        assertEquals(
            WelcomeEvent.DocumentOpened(DocumentRef("content://doc/1", "Notes.md", 128, FIXED_NOW)),
            event,
        )
        assertEquals(listOf("content://doc/1"), recents.documents.value.map { it.uri })
    }

    @Test
    fun `cancelling the picker changes nothing`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.onDocumentPicked(null)

        assertTrue(recents.documents.value.isEmpty())
        assertEquals(WelcomeUiState(), viewModel.uiState.value)
    }

    @Test
    fun `a recent that can no longer be read is reported and forgotten`() = runTest(dispatcher) {
        val stale = DocumentRef("content://doc/gone", "Gone.md", null, FIXED_NOW)
        recents.record(stale)
        val viewModel = viewModel()

        viewModel.onRecentDocumentSelected(stale)

        assertTrue(viewModel.events.first() is WelcomeEvent.ShowMessage)
        assertTrue(recents.documents.value.isEmpty())
        assertTrue(access.released.contains(stale.uri))
    }

    private class FakeRecentDocumentsRepository : RecentDocumentsRepository {
        val documents = MutableStateFlow<List<DocumentRef>>(emptyList())
        override val recentDocuments: Flow<List<DocumentRef>> = documents

        override suspend fun record(document: DocumentRef) =
            documents.update { current -> listOf(document) + current.filterNot { it.uri == document.uri } }

        override suspend fun remove(uri: String) =
            documents.update { current -> current.filterNot { it.uri == uri } }

        override suspend fun clear() = documents.update { emptyList() }
    }

    private class FakeDocumentAccessRepository : DocumentAccessRepository {
        val metadata = mutableMapOf<String, DocumentMetadata>()
        val released = mutableListOf<String>()

        override suspend fun persistAccess(uri: String) = true
        override suspend fun releaseAccess(uri: String) { released += uri }
        override suspend fun readMetadata(uri: String) = metadata[uri]
    }

    private companion object {
        const val FIXED_NOW = 1_700_000_000_000L
    }
}
