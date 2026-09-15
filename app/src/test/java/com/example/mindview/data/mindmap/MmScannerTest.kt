package com.example.mindview.data.mindmap

import java.io.ByteArrayInputStream
import java.io.FilterInputStream
import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MmScannerTest {

    @Test
    fun `root is read without its children`() {
        val map = mm(
            """
            <node TEXT="Roadmap" ID="ID_1">
              <node TEXT="Now"><node TEXT="Ship reader"/></node>
              <node TEXT="Later"/>
            </node>
            """,
        )

        val root = map.scanRoot()!!

        assertEquals("Roadmap", root.text)
        assertEquals("ID_1", root.id)
        assertTrue(root.hasChildren)
    }

    @Test
    fun `a document without a root node is not a mind map`() {
        assertNull(mm("").scanRoot())
    }

    @Test
    fun `only direct children are returned and each knows whether it has its own`() {
        val map = mm(
            """
            <node TEXT="Roadmap">
              <node TEXT="Now"><node TEXT="Ship reader"><node TEXT="Deeper"/></node></node>
              <node TEXT="Later"/>
              <node TEXT="Someday"></node>
            </node>
            """,
        )

        val children = map.childrenOf(map.scanRoot()!!)

        assertEquals(listOf("Now", "Later", "Someday"), children.map { it.text })
        assertEquals(listOf(true, false, false), children.map { it.hasChildren })
    }

    @Test
    fun `opening a child reads the next generation down`() {
        val map = mm(
            """
            <node TEXT="Roadmap">
              <node TEXT="Now"><node TEXT="Ship reader"/><node TEXT="Ship viewer"/></node>
              <node TEXT="Later"/>
            </node>
            """,
        )

        val now = map.childrenOf(map.scanRoot()!!).first()
        val grandchildren = map.childrenOf(now)

        assertEquals(listOf("Ship reader", "Ship viewer"), grandchildren.map { it.text })
        assertTrue(grandchildren.none { it.hasChildren })
    }

    @Test
    fun `opening a node does not read the rest of the document`() {
        val target = """<node TEXT="Target"><node TEXT="Payload"/></node>"""
        val trailing = (1..8_000).joinToString("") {
            """<node TEXT="filler $it"><node TEXT="deep $it"/></node>"""
        }
        val map = mm("""<node TEXT="Roadmap">$target$trailing</node>""")
        assertTrue(map.bytes.size > 300_000)
        val node = map.childrenOf(map.scanRoot()!!).first()

        val counted = CountingStream(map.streamAt(node.childrenStart))
        val payload = MmScanner.scanChildren(counted, node.childrenStart, node.elementEnd)

        assertEquals(listOf("Payload"), payload.map { it.text })
        // The node's own extent is a few dozen bytes; the rest of what is read is one buffer fill.
        assertTrue(
            "read ${counted.bytesRead} of ${map.bytes.size} bytes",
            counted.bytesRead < map.bytes.size / 4,
        )
    }

    @Test
    fun `markup that is not structure does not confuse the scan`() {
        val map = mm(
            """
            <node TEXT="Roadmap">
              <!-- <node TEXT="commented out"/> -->
              <node TEXT="a &gt; b &amp; c &#65;"/>
              <node TEXT="single" LINK='http://example.com/?a=1&amp;b=2'/>
              <node><![CDATA[<node TEXT="cdata"/>]]></node>
            </node>
            """,
        )

        val children = map.childrenOf(map.scanRoot()!!)

        // The node hidden in the comment and the one inside CDATA are markup, not structure.
        assertEquals(listOf("a > b & c A", "single", ""), children.map { it.text })
        assertEquals("http://example.com/?a=1&b=2", children[1].link)
        assertFalse(children[2].hasChildren)
    }

    @Test
    fun `formatted node text is read from richcontent`() {
        val map = mm(
            """
            <node TEXT="Roadmap">
              <node ID="ID_9" FOLDED="true">
                <richcontent TYPE="NODE"><html><body><p>Multi <b>line</b></p></body></html></richcontent>
                <node TEXT="child"/>
              </node>
            </node>
            """,
        )

        val child = map.childrenOf(map.scanRoot()!!).single()

        assertEquals("Multi line", child.text)
        assertTrue(child.isFolded)
        assertTrue(child.hasChildren)
    }

    @Test
    fun `a node with no children at all reports none`() {
        val map = mm("""<node TEXT="Lonely"/>""")

        val root = map.scanRoot()!!

        assertFalse(root.hasChildren)
        assertEquals(emptyList<ScannedNode>(), map.childrenOf(root))
    }

    private class MindMapFile(source: String) {
        val bytes: ByteArray = source.toByteArray()

        fun streamAt(offset: Long): InputStream =
            ByteArrayInputStream(bytes).apply { skip(offset) }

        fun scanRoot(): ScannedNode? = MmScanner.scanRoot(streamAt(0))

        fun childrenOf(node: ScannedNode): List<ScannedNode> =
            MmScanner.scanChildren(
                streamAt(node.childrenStart),
                node.childrenStart,
                node.elementEnd.coerceAtMost(bytes.size.toLong()),
            )
    }

    private class CountingStream(delegate: InputStream) : FilterInputStream(delegate) {
        var bytesRead = 0L
            private set

        override fun read(): Int = super.read().also { if (it >= 0) bytesRead++ }

        override fun read(b: ByteArray, off: Int, len: Int): Int =
            super.read(b, off, len).also { if (it > 0) bytesRead += it }
    }

    private companion object {
        fun mm(body: String) = MindMapFile(
            """<?xml version="1.0" encoding="UTF-8"?><map version="1.0.1">$body</map>""",
        )
    }
}
