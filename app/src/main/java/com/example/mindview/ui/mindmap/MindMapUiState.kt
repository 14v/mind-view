package com.example.mindview.ui.mindmap

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.example.mindview.domain.model.MindMapNode

/** The visible slice of the map: the root plus every generation the user has opened. */
@Immutable
data class MindMapUiState(
    val title: String,
    val isLoading: Boolean = true,
    val rows: List<MindMapRow> = emptyList(),
) {
    val isEmpty: Boolean get() = !isLoading && rows.isEmpty()
}

/** One node as a flattened list row. */
@Immutable
data class MindMapRow(
    val node: MindMapNode,
    val depth: Int,
    val isExpanded: Boolean,
    val isLoadingChildren: Boolean,
)

sealed interface MindMapEvent {

    data class ShowMessage(@StringRes val messageRes: Int) : MindMapEvent
}
