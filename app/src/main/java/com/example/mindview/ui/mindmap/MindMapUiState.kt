package com.example.mindview.ui.mindmap

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.example.mindview.domain.model.MindMapNode

/** How the same map is presented. Both modes render the same rows and share one selection. */
enum class MindMapViewMode { TREE, TEXT }

/** The visible slice of the map: the root plus every generation the user has opened. */
@Immutable
data class MindMapUiState(
    val title: String,
    val isLoading: Boolean = true,
    val rows: List<MindMapRow> = emptyList(),
    val selectedKey: Long? = null,
    val viewMode: MindMapViewMode = MindMapViewMode.TREE,
) {
    val isEmpty: Boolean get() = !isLoading && rows.isEmpty()

    /** Index of the selected row, or -1 when nothing is selected or it is hidden by a fold. */
    val selectedIndex: Int get() = rows.indexOfFirst { it.node.key == selectedKey }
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
