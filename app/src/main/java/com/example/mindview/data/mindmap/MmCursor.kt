package com.example.mindview.data.mindmap

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.PushbackInputStream

/** A markup token. Anything the scanner does not care about is skipped and reported as [Skipped]. */
internal sealed interface MmToken {

    data class Start(
        val name: String,
        val attributes: Map<String, String>,
        val selfClosing: Boolean,
    ) : MmToken

    data class End(val name: String) : MmToken

    /** A comment, CDATA section, processing instruction or doctype, already consumed. */
    data object Skipped : MmToken
}

/**
 * Forward-only reader over a `.mm` byte stream that tracks the absolute offset of everything it
 * consumes.
 *
 * A pull parser cannot be used here: it buffers ahead, so it can report line and column but never
 * the byte offset of a node, and byte offsets are exactly what lets the reader come back later and
 * read one node's children without re-reading the file. Scanning at the byte level is safe for
 * UTF-8 because no markup character can occur inside a multi-byte sequence; element text is decoded
 * as UTF-8 only once it is actually captured.
 *
 * @param startOffset absolute offset [input] is already positioned at, so reported offsets are
 *   absolute rather than relative to this stream.
 */
internal class MmCursor(input: InputStream, startOffset: Long = 0L) {

    private val stream = PushbackInputStream(BufferedInputStream(input, BUFFER_SIZE), PUSHBACK_SIZE)

    var offset: Long = startOffset
        private set

    fun read(): Int {
        val byte = stream.read()
        if (byte >= 0) offset++
        return byte
    }

    private fun unread(byte: Int) {
        stream.unread(byte)
        offset--
    }

    /** Advances to just past the next `<`, returning false at end of input. */
    fun advanceToTag(limit: Long): Boolean {
        while (offset < limit) {
            val byte = read()
            when {
                byte < 0 -> return false
                byte == LT -> return true
            }
        }
        return false
    }

    /** Reads the token whose `<` was just consumed. */
    fun readToken(): MmToken {
        if (consume("!--")) return skipPast("-->").let { MmToken.Skipped }
        if (consume("![CDATA[")) return skipPast("]]>").let { MmToken.Skipped }
        if (consume("?")) return skipPast("?>").let { MmToken.Skipped }
        if (consume("!")) return skipPast(">").let { MmToken.Skipped }

        val isEnd = consume("/")
        val name = readName()
        if (isEnd) {
            skipPast(">")
            return MmToken.End(name)
        }
        val (raw, selfClosing) = readAttributeBytes()
        return MmToken.Start(name, parseAttributes(raw), selfClosing)
    }

    /**
     * Captures everything up to and including [literal], returning the text before it.
     * Used for element bodies such as `richcontent`, whose markup is not worth a second parser.
     */
    fun captureUntil(literal: String): String {
        val buffer = ByteArrayOutputStream()
        val window = IntArray(literal.length)
        var filled = 0
        while (true) {
            val byte = read()
            if (byte < 0) break
            buffer.write(byte)
            for (index in 0 until literal.length - 1) window[index] = window[index + 1]
            window[literal.length - 1] = byte
            if (filled < literal.length) filled++
            if (filled == literal.length && literal.indices.all { window[it] == literal[it].code }) {
                val bytes = buffer.toByteArray()
                return bytes.decodeToString(endIndex = bytes.size - literal.length)
            }
        }
        return buffer.toByteArray().decodeToString()
    }

    /** Consumes [literal] when it comes next, otherwise leaves the stream exactly as it was. */
    private fun consume(literal: String): Boolean {
        val seen = IntArray(literal.length)
        var count = 0
        while (count < literal.length) {
            val byte = read()
            if (byte < 0) break
            seen[count++] = byte
            if (byte != literal[count - 1].code) break
        }
        val matched = count == literal.length && seen[count - 1] == literal[count - 1].code
        if (!matched) {
            for (index in count - 1 downTo 0) unread(seen[index])
        }
        return matched
    }

    /** Consumes up to and including [literal]. Returns false at end of input. */
    private fun skipPast(literal: String): Boolean {
        val window = IntArray(literal.length)
        var filled = 0
        while (true) {
            val byte = read()
            if (byte < 0) return false
            for (index in 0 until literal.length - 1) window[index] = window[index + 1]
            window[literal.length - 1] = byte
            if (filled < literal.length) filled++
            if (filled == literal.length && literal.indices.all { window[it] == literal[it].code }) {
                return true
            }
        }
    }

    private fun readName(): String {
        val name = StringBuilder()
        while (true) {
            val byte = read()
            when {
                byte < 0 -> return name.toString()
                byte.isNameByte() -> name.append(byte.toChar())
                else -> {
                    unread(byte)
                    return name.toString()
                }
            }
        }
    }

    /**
     * Reads a start tag's attribute region up to its closing `>`, honouring quoted values so that a
     * `>` inside a node's text does not end the tag early.
     */
    private fun readAttributeBytes(): Pair<ByteArray, Boolean> {
        val raw = ByteArrayOutputStream()
        var quote = 0
        while (true) {
            val byte = read()
            if (byte < 0) break
            if (quote != 0) {
                if (byte == quote) quote = 0
                raw.write(byte)
                continue
            }
            when (byte) {
                QUOTE, APOSTROPHE -> {
                    quote = byte
                    raw.write(byte)
                }

                GT -> break
                else -> raw.write(byte)
            }
        }
        val bytes = raw.toByteArray()
        val lastMeaningful = bytes.indexOfLast { !it.toInt().isWhitespaceByte() }
        val selfClosing = lastMeaningful >= 0 && bytes[lastMeaningful].toInt() == SLASH
        return if (selfClosing) bytes.copyOf(lastMeaningful) to true else bytes to false
    }

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
        const val PUSHBACK_SIZE = 16
        const val LT = '<'.code
        const val GT = '>'.code
        const val SLASH = '/'.code
        const val QUOTE = '"'.code
        const val APOSTROPHE = '\''.code

        fun Int.isNameByte(): Boolean =
            this in 'a'.code..'z'.code || this in 'A'.code..'Z'.code ||
                this in '0'.code..'9'.code || this == '_'.code || this == '-'.code ||
                this == ':'.code || this == '.'.code

        fun Int.isWhitespaceByte(): Boolean =
            this == ' '.code || this == '\t'.code || this == '\n'.code || this == '\r'.code
    }
}
