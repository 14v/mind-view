package com.example.mindview.ui.mindmap

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mindview.R
import com.example.mindview.domain.model.DocumentRef
import com.example.mindview.domain.model.MindMapNode
import com.example.mindview.domain.model.NodeAddress
import com.example.mindview.ui.theme.MindMapBranchColors
import com.example.mindview.ui.theme.MindViewTheme

/** Indent per generation in text mode. */
private val DEPTH_INDENT = 20.dp

@Composable
fun MindMapRoute(
    document: DocumentRef,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: MindMapViewModel = hiltViewModel<MindMapViewModel, MindMapViewModel.Factory>(
        creationCallback = { factory -> factory.create(document) },
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is MindMapEvent.ShowMessage ->
                    snackbarHostState.showSnackbar(context.getString(event.messageRes))
            }
        }
    }

    MindMapScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onNodeSelect = viewModel::onNodeSelected,
        onNodeToggle = viewModel::onNodeToggled,
        onViewModeSelect = viewModel::onViewModeSelected,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MindMapScreen(
    uiState: MindMapUiState,
    onBack: () -> Unit,
    onNodeSelect: (MindMapNode) -> Unit,
    onNodeToggle: (MindMapNode) -> Unit,
    onViewModeSelect: (MindMapViewMode) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(uiState.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.document_back),
                        )
                    }
                },
                actions = {
                    ViewModeButton(
                        mode = MindMapViewMode.TREE,
                        current = uiState.viewMode,
                        icon = Icons.Outlined.AccountTree,
                        labelRes = R.string.mindmap_view_tree,
                        onSelect = onViewModeSelect,
                    )
                    ViewModeButton(
                        mode = MindMapViewMode.TEXT,
                        current = uiState.viewMode,
                        icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                        labelRes = R.string.mindmap_view_text,
                        onSelect = onViewModeSelect,
                    )
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.Center,
        ) {
            when {
                uiState.isLoading -> CircularProgressIndicator()

                uiState.isEmpty -> Text(
                    text = stringResource(R.string.mindmap_unreadable),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )

                uiState.viewMode == MindMapViewMode.TREE -> MindMapTree(
                    rows = uiState.rows,
                    selectedKey = uiState.selectedKey,
                    onSelect = { onNodeSelect(it.node) },
                    onToggleFold = { onNodeToggle(it.node) },
                )

                else -> TextOutline(
                    uiState = uiState,
                    onNodeSelect = onNodeSelect,
                    onNodeToggle = onNodeToggle,
                )
            }
        }
    }
}

@Composable
private fun ViewModeButton(
    mode: MindMapViewMode,
    current: MindMapViewMode,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    labelRes: Int,
    onSelect: (MindMapViewMode) -> Unit,
) {
    val isCurrent = mode == current
    IconButton(onClick = { onSelect(mode) }) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(labelRes),
            tint = if (isCurrent) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

/** The same rows as an indented outline, sharing the tree's selection. */
@Composable
private fun TextOutline(
    uiState: MindMapUiState,
    onNodeSelect: (MindMapNode) -> Unit,
    onNodeToggle: (MindMapNode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    // Entering text mode scrolls to whatever is selected, mirroring what the tree does on entry.
    LaunchedEffect(Unit) {
        val index = uiState.selectedIndex
        if (index >= 0) listState.scrollToItem(index)
    }

    LazyColumn(state = listState, modifier = modifier.fillMaxSize()) {
        items(uiState.rows, key = { it.node.key }) { row ->
            OutlineRow(
                row = row,
                isSelected = row.node.key == uiState.selectedKey,
                onClick = { onNodeSelect(row.node) },
                onToggle = { onNodeToggle(row.node) },
            )
        }
    }
}

@Composable
private fun OutlineRow(
    row: MindMapRow,
    isSelected: Boolean,
    onClick: () -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val branchColor = remember(row.depth, row.node.key) {
        if (row.depth == 0) null else MindMapBranchColors[(row.node.key.toInt() and 0x7FFFFFFF) % MindMapBranchColors.size]
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (isSelected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                } else {
                    Color.Transparent
                },
            )
            .clickable(onClick = onClick)
            .padding(
                start = 12.dp + DEPTH_INDENT * row.depth,
                end = 16.dp,
                top = 10.dp,
                bottom = 10.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FoldHandle(row = row, onToggle = onToggle)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                text = row.node.text.ifBlank { stringResource(R.string.mindmap_untitled_node) },
                style = if (row.depth == 0) {
                    MaterialTheme.typography.titleMedium
                } else {
                    MaterialTheme.typography.bodyLarge
                },
            )
            row.node.link?.let { link ->
                Text(
                    text = link,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FoldHandle(row: MindMapRow, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val rotation by animateFloatAsState(
        targetValue = if (row.isExpanded) 90f else 0f,
        label = "chevron",
    )
    Box(modifier = modifier.size(24.dp), contentAlignment = Alignment.Center) {
        when {
            row.isLoadingChildren -> CircularProgressIndicator(
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp),
            )

            row.node.hasChildren -> IconButton(onClick = onToggle, modifier = Modifier.size(24.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(
                        if (row.isExpanded) R.string.mindmap_collapse else R.string.mindmap_expand,
                    ),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.rotate(rotation),
                )
            }

            else -> Icon(
                imageVector = Icons.Outlined.Circle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.size(8.dp),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MindMapScreenPreview() {
    MindViewTheme {
        MindMapScreen(
            uiState = MindMapUiState(
                title = "Roadmap.mm",
                isLoading = false,
                rows = previewRows(),
                selectedKey = 3,
                viewMode = MindMapViewMode.TEXT,
            ),
            onBack = {},
            onNodeSelect = {},
            onNodeToggle = {},
            onViewModeSelect = {},
        )
    }
}

private fun previewRows(): List<MindMapRow> {
    fun node(text: String, hasChildren: Boolean, offset: Long, link: String? = null) = MindMapNode(
        id = "ID_$offset",
        text = text,
        hasChildren = hasChildren,
        isFolded = false,
        link = link,
        address = NodeAddress("content://doc/1", offset, offset + 100),
    )
    return listOf(
        MindMapRow(node("Roadmap", true, 1), 0, isExpanded = true, isLoadingChildren = false),
        MindMapRow(node("Now", true, 2), 1, isExpanded = true, isLoadingChildren = false),
        MindMapRow(node("Ship the reader", false, 3, "https://example.com"), 2, false, false),
        MindMapRow(node("Later", true, 4), 1, isExpanded = false, isLoadingChildren = true),
    )
}
