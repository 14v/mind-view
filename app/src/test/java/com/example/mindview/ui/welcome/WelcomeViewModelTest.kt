package com.example.mindview.ui.welcome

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
        openDocument = OpenDocumentUseCase(access, recents),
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

        val opened = viewModel.events.first() as WelcomeEvent.DocumentOpened
        assertEquals("content://doc/1", opened.document.uri)
        assertEquals("Notes.md", opened.document.name)
        assertEquals(128L, opened.document.sizeBytes)
        assertEquals(listOf(opened.document), recents.documents.value)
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
        val stale = DocumentRef("content://doc/gone", "Gone.md", null, lastOpenedAt = 1L)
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
}
