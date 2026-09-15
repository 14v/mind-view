package com.example.mindview.ui.welcome

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.mindview.MindViewApplication
import com.example.mindview.R
import com.example.mindview.domain.model.DocumentRef
import com.example.mindview.domain.repository.RecentDocumentsRepository
import com.example.mindview.domain.usecase.ForgetDocumentUseCase
import com.example.mindview.domain.usecase.OpenDocumentUseCase
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class WelcomeViewModel(
    private val recentDocumentsRepository: RecentDocumentsRepository,
    private val openDocument: OpenDocumentUseCase,
    private val forgetDocument: ForgetDocumentUseCase,
) : ViewModel() {

    private val openingUri = MutableStateFlow<String?>(null)

    val uiState: StateFlow<WelcomeUiState> =
        combine(recentDocumentsRepository.recentDocuments, openingUri) { recents, opening ->
            WelcomeUiState(
                isLoadingRecents = false,
                recentDocuments = recents,
                openingUri = opening,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = WelcomeUiState(),
        )

    private val _events = Channel<WelcomeEvent>(Channel.BUFFERED)
    val events: Flow<WelcomeEvent> = _events.receiveAsFlow()

    /** Called with the picker result; [uri] is `null` when the user backed out. */
    fun onDocumentPicked(uri: String?) {
        if (uri == null) return
        open(uri, forgetOnFailure = false)
    }

    fun onRecentDocumentSelected(document: DocumentRef) {
        open(document.uri, forgetOnFailure = true)
    }

    fun onRecentDocumentRemoved(document: DocumentRef) {
        viewModelScope.launch { forgetDocument(document.uri) }
    }

    fun onClearRecentDocuments() {
        viewModelScope.launch { recentDocumentsRepository.clear() }
    }

    private fun open(uri: String, forgetOnFailure: Boolean) {
        if (openingUri.value != null) return
        openingUri.value = uri
        viewModelScope.launch {
            openDocument(uri)
                .onSuccess { document -> _events.send(WelcomeEvent.DocumentOpened(document)) }
                .onFailure {
                    // A recent whose file vanished is dropped so the user is not offered it again.
                    if (forgetOnFailure) forgetDocument(uri)
                    _events.send(WelcomeEvent.ShowMessage(R.string.welcome_open_failed))
                }
            openingUri.update { current -> current.takeIf { it != uri } }
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = mindViewApplication().container
                WelcomeViewModel(
                    recentDocumentsRepository = container.recentDocumentsRepository,
                    openDocument = container.openDocument,
                    forgetDocument = container.forgetDocument,
                )
            }
        }

        private fun CreationExtras.mindViewApplication(): MindViewApplication =
            this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MindViewApplication
    }
}
