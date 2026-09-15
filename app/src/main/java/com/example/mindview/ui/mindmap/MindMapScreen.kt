package com.example.mindview.ui.mindmap

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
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
import com.example.mindview.ui.theme.MindViewTheme

/** Indent per generation. Deep branches stay readable because the text column keeps its width. */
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
        onNodeClick = viewModel::onNodeToggled,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MindMapScreen(
    uiState: MindMapUiState,
    onBack: () -> Unit,
    onNodeClick: (MindMapNode) -> Unit,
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

                else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(uiState.rows, key = { it.node.key }) { row ->
                        NodeRow(row = row, onClick = { onNodeClick(row.node) })
                    }
                }
            }
        }
    }
}

@Composable
private fun NodeRow(
    row: MindMapRow,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = row.node.hasChildren, onClick = onClick)
            .padding(start = 12.dp + DEPTH_INDENT * row.depth, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NodeBullet(row)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                text = row.node.text.ifEmpty { stringResource(R.string.mindmap_untitled_node) },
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
private fun NodeBullet(row: MindMapRow, modifier: Modifier = Modifier) {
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

            row.node.hasChildren -> Icon(
                imageVector = Icons.Filled.KeyboardArrowRight,
                contentDescription = stringResource(
                    if (row.isExpanded) R.string.mindmap_collapse else R.string.mindmap_expand,
                ),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.rotate(rotation),
            )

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
    fun node(text: String, hasChildren: Boolean, offset: Long, link: String? = null) = MindMapNode(
        id = "ID_$offset",
        text = text,
        hasChildren = hasChildren,
        isFolded = false,
        link = link,
        address = NodeAddress("content://doc/1", offset, offset + 100),
    )

    MindViewTheme {
        MindMapScreen(
            uiState = MindMapUiState(
                title = "Roadmap.mm",
                isLoading = false,
                rows = listOf(
                    MindMapRow(node("Roadmap", true, 1), 0, isExpanded = true, isLoadingChildren = false),
                    MindMapRow(node("Now", true, 2), 1, isExpanded = true, isLoadingChildren = false),
                    MindMapRow(node("Ship the reader", false, 3, "https://example.com"), 2, false, false),
                    MindMapRow(node("Later", true, 4), 1, isExpanded = false, isLoadingChildren = true),
                ),
            ),
            onBack = {},
            onNodeClick = {},
        )
    }
}
