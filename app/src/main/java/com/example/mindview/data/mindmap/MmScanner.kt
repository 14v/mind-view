package com.example.mindview.data.mindmap

import java.io.InputStream

/** A node as it appears in the file, before it is given a document URI and turned into a model. */
internal data class ScannedNode(
    val id: String?,
    val text: String,
    val isFolded: Boolean,
    val link: String?,
    val hasChildren: Boolean,
    val childrenStart: Long,
    val elementEnd: Long,
)

/**
 * Reads FreeMind `.mm` structure one generation at a time.
 *
 * Both entry points are forward-only and stop as soon as they have what was asked for, so the
 * caller pays for the node it opened and nothing below it. Skipping over a sibling's subtree costs
 * a byte scan but allocates nothing, which is what keeps a large map cheap to browse.
 */
internal object MmScanner {

    private const val NODE = "node"
    private const val RICH_CONTENT = "richcontent"
    private const val RICH_CONTENT_END = "</richcontent>"

    /**
     * Reads the root node's own tag and stops at the first evidence of whether it has children,
     * leaving the rest of the document unread.
     */
    fun scanRoot(input: InputStream): ScannedNode? {
        val cursor = MmCursor(input)
        while (cursor.advanceToTag(Long.MAX_VALUE)) {
            val token = cursor.readToken()
            if (token !is MmToken.Start || token.name != NODE) continue

            val childrenStart = cursor.offset
            if (token.selfClosing) {
                return token.toScannedNode(false, childrenStart, childrenStart)
            }
            return token.toScannedNode(
                hasChildren = cursor.hasChildBeforeClose(),
                childrenStart = childrenStart,
                // The root's closing tag sits at the very end of the file; finding it would mean
                // reading everything the lazy reader exists to avoid.
                elementEnd = Long.MAX_VALUE,
            )
        }
        return null
    }

    /**
     * Reads the direct children of the node occupying `[startOffset, endOffset)`.
     *
     * [input] must already be positioned at [startOffset].
     */
    fun scanChildren(input: InputStream, startOffset: Long, endOffset: Long): List<ScannedNode> {
        val cursor = MmCursor(input, startOffset)
        val children = mutableListOf<ScannedNode>()
        var open: OpenNode? = null
        var depth = 0

        while (cursor.advanceToTag(endOffset)) {
            val tagStart = cursor.offset - 1
            when (val token = cursor.readToken()) {
                is MmToken.Start -> when {
                    token.name == NODE && depth == 0 -> {
                        val childrenStart = cursor.offset
                        if (token.selfClosing) {
                            children += token.toScannedNode(false, childrenStart, childrenStart)
                        } else {
                            open = OpenNode(token, childrenStart)
                            depth = 1
                        }
                    }

                    token.name == NODE -> {
                        // Anything nested below the open child only matters as proof that it has
                        // children and for keeping the depth count straight.
                        open?.hasChildren = true
                        if (!token.selfClosing) depth++
                    }

                    // A node whose text is formatted carries it as markup instead of a TEXT
                    // attribute; read it only for the child currently being opened.
                    depth == 1 && open != null && token.isNodeRichContent() ->
                        open.richText = flattenMarkup(cursor.captureUntil(RICH_CONTENT_END))

                    else -> Unit
                }

                is MmToken.End -> if (token.name == NODE) {
                    if (depth == 0) return children // The parent closed: no siblings left.
                    depth--
                    if (depth == 0) {
                        open?.let { children += it.toScannedNode(elementEnd = tagStart) }
                        open = null
                    }
                }

                MmToken.Skipped -> Unit
            }
        }
        return children
    }

    /** Scans just far enough to answer whether the node just opened has a child element. */
    private fun MmCursor.hasChildBeforeClose(): Boolean {
        while (advanceToTag(Long.MAX_VALUE)) {
            when (val token = readToken()) {
                is MmToken.Start -> if (token.name == NODE) return true
                is MmToken.End -> if (token.name == NODE) return false
                MmToken.Skipped -> Unit
            }
        }
        return false
    }

    private fun MmToken.Start.isNodeRichContent(): Boolean =
        name == RICH_CONTENT && !selfClosing && attributes["TYPE"].equals("NODE", ignoreCase = true)

    private fun MmToken.Start.toScannedNode(
        hasChildren: Boolean,
        childrenStart: Long,
        elementEnd: Long,
        richText: String? = null,
    ) = ScannedNode(
        id = attributes["ID"],
        text = attributes["TEXT"] ?: richText.orEmpty(),
        isFolded = attributes["FOLDED"].toBoolean(),
        link = attributes["LINK"],
        hasChildren = hasChildren,
        childrenStart = childrenStart,
        elementEnd = elementEnd,
    )

    /** A direct child whose start tag has been read but whose extent is not known yet. */
    private class OpenNode(val token: MmToken.Start, val childrenStart: Long) {
        var hasChildren = false
        var richText: String? = null

        fun toScannedNode(elementEnd: Long): ScannedNode =
            token.toScannedNode(hasChildren, childrenStart, elementEnd, richText)
    }
}
