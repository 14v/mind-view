package com.example.mindview.ui.welcome

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.mindview.R
import com.example.mindview.domain.model.DocumentRef
import com.example.mindview.ui.theme.MindViewTheme
import kotlinx.coroutines.flow.Flow

/** MIME types offered in the system picker. Widen or narrow once the document format is fixed. */
private val OPENABLE_MIME_TYPES = arrayOf("*/*")

/**
 * Stateful entry point: owns the ViewModel, the file picker launcher and the event plumbing.
 *
 * @param onDocumentOpened invoked once a document is ready, for the caller to navigate to it.
 */
@Composable
fun WelcomeRoute(
    onDocumentOpened: (DocumentRef) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WelcomeViewModel = viewModel(factory = WelcomeViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        viewModel.onDocumentPicked(uri?.toString())
    }

    WelcomeEvents(events = viewModel.events) { event ->
        when (event) {
            is WelcomeEvent.DocumentOpened -> onDocumentOpened(event.document)
            is WelcomeEvent.ShowMessage ->
                snackbarHostState.showSnackbar(context.getString(event.messageRes))
        }
    }

    WelcomeScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onOpenFileClick = { picker.launch(OPENABLE_MIME_TYPES) },
        onRecentClick = viewModel::onRecentDocumentSelected,
        onRecentRemove = viewModel::onRecentDocumentRemoved,
        onClearRecents = viewModel::onClearRecentDocuments,
        modifier = modifier,
    )
}

@Composable
private fun WelcomeEvents(
    events: Flow<WelcomeEvent>,
    onEvent: suspend (WelcomeEvent) -> Unit,
) {
    LaunchedEffect(events) { events.collect { event -> onEvent(event) } }
}

/** Stateless welcome screen: renders [uiState] and reports intents upwards. */
@Composable
fun WelcomeScreen(
    uiState: WelcomeUiState,
    onOpenFileClick: () -> Unit,
    onRecentClick: (DocumentRef) -> Unit,
    onRecentRemove: (DocumentRef) -> Unit,
    onClearRecents: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(WindowInsets(0)),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp),
        ) {
            item(key = "header") {
                WelcomeHeader(
                    isOpening = uiState.isOpening,
                    onOpenFileClick = onOpenFileClick,
                )
            }

            item(key = "recent-header") {
                Spacer(Modifier.height(40.dp))
                RecentSectionHeader(
                    canClear = uiState.hasRecentDocuments && !uiState.isOpening,
                    onClearRecents = onClearRecents,
                )
            }

            if (uiState.hasRecentDocuments) {
                items(uiState.recentDocuments, key = { it.uri }) { document ->
                    RecentDocumentRow(
                        document = document,
                        enabled = !uiState.isOpening,
                        isOpening = uiState.openingUri == document.uri,
                        onClick = { onRecentClick(document) },
                        onRemove = { onRecentRemove(document) },
                    )
                }
            } else if (!uiState.isLoadingRecents) {
                item(key = "recent-empty") { RecentEmptyState() }
            }
        }
    }
}

@Composable
private fun WelcomeHeader(
    isOpening: Boolean,
    onOpenFileClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(96.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Hub,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(44.dp),
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        Text(
            text = stringResource(R.string.welcome_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.welcome_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp),
        )

        Spacer(Modifier.height(32.dp))

        Button(
            onClick = onOpenFileClick,
            enabled = !isOpening,
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
            modifier = Modifier.height(52.dp),
        ) {
            if (isOpening) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
            }
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
            Text(
                text = stringResource(
                    if (isOpening) R.string.welcome_opening else R.string.welcome_open_file,
                ),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
private fun RecentSectionHeader(
    canClear: Boolean,
    onClearRecents: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.welcome_recent_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (canClear) {
            TextButton(onClick = onClearRecents) {
                Text(stringResource(R.string.welcome_recent_clear))
            }
        }
    }
}

@Composable
private fun RecentDocumentRow(
    document: DocumentRef,
    enabled: Boolean,
    isOpening: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ListItem(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = {
            if (isOpening) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            } else {
                Icon(
                    imageVector = Icons.Outlined.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        },
        headlineContent = {
            Text(
                text = document.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
            )
        },
        supportingContent = {
            Text(
                text = document.subtitle(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
            )
        },
        trailingContent = {
            IconButton(onClick = onRemove, enabled = enabled) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(
                        R.string.welcome_recent_remove,
                        document.name,
                    ),
                )
            }
        },
    )
}

@Composable
private fun RecentEmptyState(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.welcome_recent_empty),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth().padding(vertical = 24.dp),
    )
}

/** "12 KB · 5 minutes ago", dropping the size when the provider did not report one. */
@Composable
private fun DocumentRef.subtitle(): String {
    val context = LocalContext.current
    val relativeTime = DateUtils.getRelativeTimeSpanString(
        lastOpenedAt,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
    ).toString()
    val size = sizeBytes?.let { Formatter.formatShortFileSize(context, it) }
    val separator = stringResource(R.string.welcome_recent_subtitle_separator)
    return if (size == null) relativeTime else "$size $separator $relativeTime"
}

@Preview(showBackground = true)
@Composable
private fun WelcomeScreenPreview() {
    MindViewTheme {
        WelcomeScreen(
            uiState = WelcomeUiState(
                isLoadingRecents = false,
                recentDocuments = listOf(
                    DocumentRef("content://doc/1", "Product strategy.md", 12_400, System.currentTimeMillis() - 300_000),
                    DocumentRef("content://doc/2", "Retro notes.txt", 2_048, System.currentTimeMillis() - 86_400_000),
                ),
            ),
            onOpenFileClick = {},
            onRecentClick = {},
            onRecentRemove = {},
            onClearRecents = {},
        )
    }
}

@Preview(showBackground = true, name = "Welcome – empty")
@Composable
private fun WelcomeScreenEmptyPreview() {
    MindViewTheme {
        WelcomeScreen(
            uiState = WelcomeUiState(isLoadingRecents = false),
            onOpenFileClick = {},
            onRecentClick = {},
            onRecentRemove = {},
            onClearRecents = {},
        )
    }
}
