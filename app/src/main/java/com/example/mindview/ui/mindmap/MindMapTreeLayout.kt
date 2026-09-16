package com.example.mindview.ui.mindmap

/** Measured size of a node box, in content pixels. */
data class NodeSize(val width: Float, val height: Float)

/** Spacing between columns and between sibling boxes, in content pixels. */
data class TreeLayoutMetrics(val horizontalGap: Float, val verticalGap: Float)

/**
 * One node placed in content coordinates — before pan and zoom are applied.
 *
 * [branch] is the index of the top-level branch this node descends from, which is what gives a
 * whole limb of the map a single colour. The root belongs to no branch and carries [ROOT_BRANCH].
 */
data class TreeBox(
    val row: MindMapRow,
    val branch: Int,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
) {
    val right: Float get() = x + width
    val centerY: Float get() = y + height / 2

    fun contains(pointX: Float, pointY: Float): Boolean =
        pointX >= x && pointX <= right && pointY >= y && pointY <= y + height
}

/** A parent-to-child connector, drawn as a curve from the parent's right edge. */
data class TreeEdge(
    val fromX: Float,
    val fromY: Float,
    val toX: Float,
    val toY: Float,
    val branch: Int,
    val depth: Int,
)

data class MindMapTreeLayout(
    val boxes: List<TreeBox>,
    val edges: List<TreeEdge>,
    val width: Float,
    val height: Float,
) {
    fun boxAt(pointX: Float, pointY: Float): TreeBox? =
        boxes.firstOrNull { it.contains(pointX, pointY) }

    fun boxFor(key: Long?): TreeBox? =
        key?.let { boxes.firstOrNull { box -> box.row.node.key == it } }

    companion object {
        val Empty = MindMapTreeLayout(emptyList(), emptyList(), 0f, 0f)
        const val ROOT_BRANCH = -1
    }
}

/**
 * Lays the visible rows out as a left-to-right tree.
 *
 * Columns are as wide as their widest box so depth stays readable, and every parent is centred on
 * the span of its children — the classic tidy-tree placement, computed bottom-up from the leaves.
 *
 * [rows] must be in pre-order with each row's depth one greater than its parent's, which is how
 * the ViewModel already flattens the tree.
 */
fun layoutMindMapTree(
    rows: List<MindMapRow>,
    metrics: TreeLayoutMetrics,
    sizeOf: (MindMapRow) -> NodeSize,
): MindMapTreeLayout {
    if (rows.isEmpty()) return MindMapTreeLayout.Empty

    val sizes = rows.map(sizeOf)
    val children = List(rows.size) { mutableListOf<Int>() }
    val parent = IntArray(rows.size) { -1 }

    // ancestors[d] is the index of the node at depth d on the path to the row being visited.
    val ancestors = mutableListOf<Int>()
    rows.forEachIndexed { index, row ->
        while (ancestors.size > row.depth) ancestors.removeAt(ancestors.lastIndex)
        if (row.depth > 0 && ancestors.size == row.depth) {
            val parentIndex = ancestors[row.depth - 1]
            parent[index] = parentIndex
            children[parentIndex] += index
        }
        ancestors += index
    }

    // Rows are pre-order, so a parent's branch is always assigned before its children are reached.
    val branch = IntArray(rows.size) { MindMapTreeLayout.ROOT_BRANCH }
    children[0].forEachIndexed { position, child -> branch[child] = position }
    rows.indices.forEach { index ->
        val parentIndex = parent[index]
        if (parentIndex > 0) branch[index] = branch[parentIndex]
    }

    val maxDepth = rows.maxOf { it.depth }
    val columnWidth = FloatArray(maxDepth + 1)
    rows.forEachIndexed { index, row ->
        columnWidth[row.depth] = maxOf(columnWidth[row.depth], sizes[index].width)
    }
    val columnX = FloatArray(maxDepth + 1)
    for (depth in 1..maxDepth) {
        columnX[depth] = columnX[depth - 1] + columnWidth[depth - 1] + metrics.horizontalGap
    }

    val centerY = FloatArray(rows.size)
    var nextLeafTop = 0f
    fun place(index: Int) {
        val ownChildren = children[index]
        if (ownChildren.isEmpty()) {
            centerY[index] = nextLeafTop + sizes[index].height / 2
            nextLeafTop += sizes[index].height + metrics.verticalGap
        } else {
            ownChildren.forEach(::place)
            centerY[index] = (centerY[ownChildren.first()] + centerY[ownChildren.last()]) / 2
        }
    }
    place(0)

    val boxes = rows.mapIndexed { index, row ->
        TreeBox(
            row = row,
            branch = branch[index],
            x = columnX[row.depth],
            y = centerY[index] - sizes[index].height / 2,
            width = sizes[index].width,
            height = sizes[index].height,
        )
    }

    val edges = rows.indices.mapNotNull { index ->
        val parentIndex = parent[index].takeIf { it >= 0 } ?: return@mapNotNull null
        val from = boxes[parentIndex]
        val to = boxes[index]
        TreeEdge(
            fromX = from.right,
            fromY = from.centerY,
            toX = to.x,
            toY = to.centerY,
            branch = branch[index],
            depth = rows[index].depth,
        )
    }

    return MindMapTreeLayout(
        boxes = boxes,
        edges = edges,
        width = columnX[maxDepth] + columnWidth[maxDepth],
        height = boxes.maxOf { it.y + it.height },
    )
}
