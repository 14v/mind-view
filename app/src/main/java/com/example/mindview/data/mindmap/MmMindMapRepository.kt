package com.example.mindview.data.mindmap

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.example.mindview.di.IoDispatcher
import com.example.mindview.domain.model.MindMapNode
import com.example.mindview.domain.model.NodeAddress
import com.example.mindview.domain.repository.MalformedMindMapException
import com.example.mindview.domain.repository.MindMapRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** Reads `.mm` documents held behind SAF content URIs. */
class MmMindMapRepository @Inject constructor(
    @ApplicationContext context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : MindMapRepository {

    private val contentResolver: ContentResolver = context.applicationContext.contentResolver

    override suspend fun openRoot(uri: String): MindMapNode = withContext(ioDispatcher) {
        val root = openAt(uri, offset = 0).use { MmScanner.scanRoot(it) }
            ?: throw MalformedMindMapException(uri)
        root.toMindMapNode(uri)
    }

    override suspend fun readChildren(node: MindMapNode): List<MindMapNode> {
        if (!node.hasChildren) return emptyList()
        val address = node.address
        return withContext(ioDispatcher) {
            openAt(address.documentUri, address.childrenStart).use { stream ->
                MmScanner.scanChildren(stream, address.childrenStart, address.elementEnd)
            }.map { it.toMindMapNode(address.documentUri) }
        }
    }

    /**
     * Opens the document positioned at [offset].
     *
     * Most providers hand back a seekable descriptor, which makes reopening a node essentially
     * free. The ones that do not — pipes and cloud-backed documents — still have to be read from
     * the start, so fall back to skipping forward rather than failing.
     */
    private fun openAt(uri: String, offset: Long): InputStream {
        val parsed = Uri.parse(uri)
        if (offset <= 0L) return openStream(parsed)

        val descriptor = runCatching { contentResolver.openFileDescriptor(parsed, "r") }.getOrNull()
        if (descriptor != null) {
            val stream = ParcelFileDescriptor.AutoCloseInputStream(descriptor)
            runCatching { stream.channel.position(offset) }
                .onSuccess { return stream }
                .onFailure { stream.close() }
        }
        return openStream(parsed).apply { skipExactly(offset) }
    }

    private fun openStream(uri: Uri): InputStream =
        contentResolver.openInputStream(uri) ?: throw IOException("Cannot open $uri")

    private fun InputStream.skipExactly(offset: Long) {
        var remaining = offset
        while (remaining > 0) {
            val skipped = skip(remaining)
            if (skipped <= 0) {
                // skip() is allowed to stall short of the end; read to make progress or give up.
                if (read() < 0) throw IOException("Document ended before offset $offset")
                remaining--
            } else {
                remaining -= skipped
            }
        }
    }

    private fun ScannedNode.toMindMapNode(uri: String) = MindMapNode(
        id = id,
        text = text,
        hasChildren = hasChildren,
        isFolded = isFolded,
        link = link,
        address = NodeAddress(uri, childrenStart, elementEnd),
    )
}
