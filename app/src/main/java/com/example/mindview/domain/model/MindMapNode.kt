package com.example.mindview.domain.model

/**
 * A single node of a mind map, read without its subtree.
 *
 * [hasChildren] is known as soon as the node itself is read, so the UI can show an expand affordance
 * without paying for the children; the children themselves are fetched through
 * [com.example.mindview.domain.repository.MindMapRepository.readChildren] when the node is opened.
 */
data class MindMapNode(
    val id: String?,
    val text: String,
    val hasChildren: Boolean,
    /** `FOLDED="true"` in the file: the author saved this node collapsed. */
    val isFolded: Boolean,
    val link: String?,
    val address: NodeAddress,
) {
    /**
     * Stable identity for a node within one document. Two nodes can share a `TEXT`, and `ID` is
     * optional in the format, but no two elements start at the same byte.
     */
    val key: Long get() = address.childrenStart
}

/**
 * Where a node lives inside its document, so its children can be read on demand.
 *
 * @param childrenStart byte offset just past the node's own start tag.
 * @param elementEnd byte offset of the node's closing tag, or [Long.MAX_VALUE] when the node runs
 *   to the end of the document — true for the root, whose end is not worth scanning for up front.
 */
data class NodeAddress(
    val documentUri: String,
    val childrenStart: Long,
    val elementEnd: Long,
)
