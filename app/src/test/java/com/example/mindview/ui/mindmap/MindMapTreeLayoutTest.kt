package com.example.mindview.ui.mindmap

import com.example.mindview.domain.model.MindMapNode
import com.example.mindview.domain.model.NodeAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MindMapTreeLayoutTest {

    @Test
    fun `an empty map lays out to nothing`() {
        assertEquals(MindMapTreeLayout.Empty, layout(emptyList()))
    }

    @Test
    fun `depth decides the column and columns clear the widest box`() {
        val result = layout(rows("Root" to 0, "A" to 1, "A1" to 2))

        val (root, a, a1) = result.boxes
        assertEquals(0f, root.x, 0.001f)
        assertEquals(root.width + GAP, a.x, 0.001f)
        assertEquals(a.x + a.width + GAP, a1.x, 0.001f)
    }

    @Test
    fun `a parent is centred on the span of its children`() {
        val result = layout(rows("Root" to 0, "A" to 1, "B" to 1, "C" to 1))

        val root = result.boxes.first()
        val children = result.boxes.drop(1)
        val expected = (children.first().centerY + children.last().centerY) / 2
        assertEquals(expected, root.centerY, 0.001f)
        // The middle child sits between its siblings rather than on top of them.
        assertTrue(children[0].centerY < children[1].centerY)
        assertTrue(children[1].centerY < children[2].centerY)
    }

    @Test
    fun `siblings never overlap vertically`() {
        val result = layout(rows("Root" to 0, "A" to 1, "A1" to 2, "A2" to 2, "B" to 1))

        val leaves = result.boxes.filter { it.row.node.text in setOf("A1", "A2", "B") }
            .sortedBy { it.y }
        leaves.zipWithNext { above, below ->
            assertTrue("${above.row.node.text} overlaps ${below.row.node.text}", above.y + above.height <= below.y)
        }
    }

    @Test
    fun `each top level branch gets its own colour index and descendants inherit it`() {
        val result = layout(rows("Root" to 0, "A" to 1, "A1" to 2, "A1a" to 3, "B" to 1, "B1" to 2))

        val branchOf = result.boxes.associate { it.row.node.text to it.branch }
        assertEquals(MindMapTreeLayout.ROOT_BRANCH, branchOf.getValue("Root"))
        assertEquals(0, branchOf.getValue("A"))
        assertEquals(0, branchOf.getValue("A1"))
        assertEquals(0, branchOf.getValue("A1a"))
        assertEquals(1, branchOf.getValue("B"))
        assertEquals(1, branchOf.getValue("B1"))
    }

    @Test
    fun `edges run from a parent's right edge to its child's left edge`() {
        val result = layout(rows("Root" to 0, "A" to 1))

        val (root, a) = result.boxes
        val edge = result.edges.single()
        assertEquals(root.right, edge.fromX, 0.001f)
        assertEquals(root.centerY, edge.fromY, 0.001f)
        assertEquals(a.x, edge.toX, 0.001f)
        assertEquals(a.centerY, edge.toY, 0.001f)
        assertEquals(1, edge.depth)
    }

    @Test
    fun `a lone root has no edges and the size of its box`() {
        val result = layout(rows("Root" to 0))

        assertTrue(result.edges.isEmpty())
        assertEquals(WIDTH, result.width, 0.001f)
        assertEquals(HEIGHT, result.height, 0.001f)
    }

    @Test
    fun `hit testing finds the box under a point and nothing outside one`() {
        val result = layout(rows("Root" to 0, "A" to 1))

        val a = result.boxes[1]
        assertEquals(a, result.boxAt(a.x + 1f, a.centerY))
        assertEquals(null, result.boxAt(a.x - GAP / 2, a.centerY))
        assertEquals(a, result.boxFor(a.row.node.key))
    }

    private fun layout(rows: List<MindMapRow>) =
        layoutMindMapTree(rows, TreeLayoutMetrics(GAP, GAP)) { NodeSize(WIDTH, HEIGHT) }

    private fun rows(vararg textToDepth: Pair<String, Int>): List<MindMapRow> =
        textToDepth.mapIndexed { index, (text, depth) ->
            MindMapRow(
                node = MindMapNode(
                    id = null,
                    text = text,
                    hasChildren = textToDepth.drop(index + 1).firstOrNull()?.second == depth + 1,
                    isFolded = false,
                    link = null,
                    address = NodeAddress("content://doc", index.toLong() + 1, index + 100L),
                ),
                depth = depth,
                isExpanded = true,
                isLoadingChildren = false,
            )
        }

    private companion object {
        const val WIDTH = 100f
        const val HEIGHT = 40f
        const val GAP = 10f
    }
}
