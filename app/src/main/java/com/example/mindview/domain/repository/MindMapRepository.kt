package com.example.mindview.domain.repository

import com.example.mindview.domain.model.MindMapNode

/**
 * Reads a mind map incrementally: one node's children per call, never the whole tree.
 *
 * A document is addressed by URI on every call rather than held open, so no reader state outlives
 * the call and the same instance can serve several documents.
 */
interface MindMapRepository {

    /** Reads the document's root node. Does not read any of its children. */
    suspend fun openRoot(uri: String): MindMapNode

    /** Reads [node]'s direct children. Grandchildren are left in the file. */
    suspend fun readChildren(node: MindMapNode): List<MindMapNode>
}

/** The document is not a readable mind map — wrong format, truncated, or missing a root node. */
class MalformedMindMapException(uri: String) : IllegalStateException("Not a readable mind map: $uri")
