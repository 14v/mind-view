package com.example.mindview.ui.mindmap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mindview.R
import com.example.mindview.domain.model.DocumentRef
import com.example.mindview.domain.model.MindMapNode
import com.example.mindview.domain.repository.MindMapRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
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

/**
 * Drives the mind map view, holding only what the user has opened.
 *
 * Children are fetched the first time a node is expanded and then cached for the life of the
 * screen, so collapsing and reopening a branch does not hit the file again.
 */
@HiltViewModel(assistedFactory = MindMapViewModel.Factory::class)
class MindMapViewModel @AssistedInject constructor(
    @Assisted private val document: DocumentRef,
    private val mindMapRepository: MindMapRepository,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(document: DocumentRef): MindMapViewModel
    }

    private val root = MutableStateFlow<MindMapNode?>(null)
    private val isLoadingRoot = MutableStateFlow(true)
    private val selectedKey = MutableStateFlow<Long?>(null)
    private val viewMode = MutableStateFlow(MindMapViewMode.TREE)
    private val childrenByNode = MutableStateFlow<Map<Long, List<MindMapNode>>>(emptyMap())
    private val expandedNodes = MutableStateFlow<Set<Long>>(emptySet())
    private val loadingNodes = MutableStateFlow<Set<Long>>(emptySet())

    private val _events = Channel<MindMapEvent>(Channel.BUFFERED)
    val events: Flow<MindMapEvent> = _events.receiveAsFlow()

    private val rows: Flow<List<MindMapRow>> =
        combine(root, childrenByNode, expandedNodes, loadingNodes) { root, children, expanded, loading ->
            buildList { root?.let { appendRows(it, 0, children, expanded, loading) } }
        }

    val uiState: StateFlow<MindMapUiState> =
        combine(rows, isLoadingRoot, selectedKey, viewMode) { rows, isLoading, selected, mode ->
            MindMapUiState(
                title = document.name,
                isLoading = isLoading,
                rows = rows,
                selectedKey = selected,
                viewMode = mode,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = MindMapUiState(title = document.name),
        )

    init {
        viewModelScope.launch {
            mindMapRepository.runCatching { openRoot(document.uri) }
                .onSuccess { node ->
                    root.value = node
                    selectedKey.value = node.key
                    // The author's own fold state decides whether the map opens expanded.
                    if (!node.isFolded) expand(node)
                }
                .onFailure {
                    root.value = null
                    _events.send(MindMapEvent.ShowMessage(R.string.mindmap_read_failed))
                }
            isLoadingRoot.value = false
        }
    }

    /** Selection is shared by both view modes, so a node picked in one is current in the other. */
    fun onNodeSelected(node: MindMapNode) {
        selectedKey.value = node.key
    }

    fun onViewModeSelected(mode: MindMapViewMode) {
        viewMode.value = mode
    }

    fun onNodeToggled(node: MindMapNode) {
        if (node.key in expandedNodes.value) {
            expandedNodes.update { it - node.key }
        } else {
            expand(node)
        }
    }

    private fun expand(node: MindMapNode) {
        expandedNodes.update { it + node.key }
        if (!node.hasChildren || childrenByNode.value.containsKey(node.key)) return

        loadingNodes.update { it + node.key }
        viewModelScope.launch {
            mindMapRepository.runCatching { readChildren(node) }
                .onSuccess { children -> childrenByNode.update { it + (node.key to children) } }
                .onFailure {
                    expandedNodes.update { it - node.key }
                    _events.send(MindMapEvent.ShowMessage(R.string.mindmap_read_failed))
                }
            loadingNodes.update { it - node.key }
        }
    }

    private fun MutableList<MindMapRow>.appendRows(
        node: MindMapNode,
        depth: Int,
        children: Map<Long, List<MindMapNode>>,
        expanded: Set<Long>,
        loading: Set<Long>,
    ) {
        val isExpanded = node.key in expanded
        add(
            MindMapRow(
                node = node,
                depth = depth,
                isExpanded = isExpanded,
                isLoadingChildren = node.key in loading,
            ),
        )
        if (!isExpanded) return
        children[node.key]?.forEach { child ->
            appendRows(child, depth + 1, children, expanded, loading)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
