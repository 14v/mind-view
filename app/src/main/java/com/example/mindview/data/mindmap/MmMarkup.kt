package com.example.mindview.data.mindmap

private val ATTRIBUTE = Regex("""([\w:.-]+)\s*=\s*(?:"([^"]*)"|'([^']*)')""")
private val ENTITY = Regex("""&(#[xX][0-9a-fA-F]+|#\d+|\w+);""")
private val MARKUP_TAG = Regex("""<[^>]*>""")
private val WHITESPACE = Regex("""\s+""")

/** Parses a start tag's attribute region into decoded name/value pairs. */
internal fun parseAttributes(raw: ByteArray): Map<String, String> {
    if (raw.isEmpty()) return emptyMap()
    return ATTRIBUTE.findAll(raw.decodeToString()).associate { match ->
        val (name, doubleQuoted, singleQuoted) = match.destructured
        name to decodeEntities(doubleQuoted.ifEmpty { singleQuoted })
    }
}

/** Flattens a `richcontent` body to the plain text a node row can display. */
internal fun flattenMarkup(html: String): String =
    decodeEntities(MARKUP_TAG.replace(html, " "))
        .replace(WHITESPACE, " ")
        .trim()

internal fun decodeEntities(text: String): String {
    if ('&' !in text) return text
    return ENTITY.replace(text) { match ->
        when (val entity = match.groupValues[1]) {
            "amp" -> "&"
            "lt" -> "<"
            "gt" -> ">"
            "quot" -> "\""
            "apos" -> "'"
            "nbsp" -> " "
            else -> entity.toCodePoint()?.let { String(Character.toChars(it)) } ?: match.value
        }
    }
}

private fun String.toCodePoint(): Int? = when {
    startsWith("#x") || startsWith("#X") -> drop(2).toIntOrNull(radix = 16)
    startsWith("#") -> drop(1).toIntOrNull()
    else -> null
}?.takeIf { Character.isValidCodePoint(it) }
