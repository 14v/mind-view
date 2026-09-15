package com.example.mindview.ui.welcome

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.example.mindview.domain.model.DocumentRef

/** Everything the welcome screen renders. Produced by [WelcomeViewModel], never mutated by the UI. */
@Immutable
data class WelcomeUiState(
    val isLoadingRecents: Boolean = true,
    val recentDocuments: List<DocumentRef> = emptyList(),
    val openingUri: String? = null,
) {
    val hasRecentDocuments: Boolean get() = recentDocuments.isNotEmpty()

    /** The picker and the recents list are disabled while a document is being opened. */
    val isOpening: Boolean get() = openingUri != null
}

/** One-shot effects the screen consumes exactly once: navigation and transient messages. */
sealed interface WelcomeEvent {

    data class DocumentOpened(val document: DocumentRef) : WelcomeEvent

    data class ShowMessage(@StringRes val messageRes: Int) : WelcomeEvent
}
