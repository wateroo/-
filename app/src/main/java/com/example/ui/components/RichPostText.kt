package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import androidx.core.text.HtmlCompat

private val NAMED_COLOR_MAP = mapOf(
    "red" to Color(0xFFE53935),
    "darkred" to Color(0xFF8B0000),
    "crimson" to Color(0xFFDC143C),
    "orange" to Color(0xFFFB8C00),
    "darkorange" to Color(0xFFFF8C00),
    "yellow" to Color(0xFFFBC02D),
    "gold" to Color(0xFFD4A017),
    "green" to Color(0xFF2E7D32),
    "darkgreen" to Color(0xFF006400),
    "lime" to Color(0xFF43A047),
    "teal" to Color(0xFF00897B),
    "cyan" to Color(0xFF00ACC1),
    "blue" to Color(0xFF1E88E5),
    "darkblue" to Color(0xFF00008B),
    "navy" to Color(0xFF000080),
    "royalblue" to Color(0xFF4169E1),
    "purple" to Color(0xFF8E24AA),
    "magenta" to Color(0xFFC2185B),
    "pink" to Color(0xFFD81B60),
    "brown" to Color(0xFF6D4C41),
    "gray" to Color(0xFF757575),
    "grey" to Color(0xFF757575),
    "silver" to Color(0xFF9E9E9E),
    "black" to Color(0xFF1C1C1E),
    "white" to Color(0xFFFFFFFF),
)

private val TAG_OR_TEXT_REGEX = Regex("""<[^>]+>|[^<]+""", RegexOption.DOT_MATCHES_ALL)
private val ATTR_REGEX = Regex("""([a-zA-Z\-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""")

/**
 * Converts Discuz! inline HTML into a Compose AnnotatedString while preserving:
 * - Bold / Italic / Underline / Strikethrough
 * - Font & span colors (#hex, rgb(), named colors)
 * - Font sizes (<font size="1..7"> and style="font-size: XXpx")
 * - Background highlights
 * - Faithful line breaks (<br>, <p>, <div>, <li>, <tr>)
 */
fun htmlToAnnotatedString(
    rawHtml: String,
    fallbackText: String,
    baseFontSizeSp: Float,
    linkColor: Color,
    isDark: Boolean,
): AnnotatedString {
    if (rawHtml.isBlank() || !rawHtml.contains('<')) {
        return AnnotatedString(fallbackText)
    }

    val normalized = rawHtml
        .replace(Regex("""\r\n|\r"""), "\n")
        .replace(Regex("""(?i)<br\s*/?>"""), "\n")
        .replace(Regex("""(?i)</(?:p|div|li|tr|h[1-6]|blockquote)>"""), "\n")
        .replace(Regex("""(?i)<li\b[^>]*>"""), "• ")
        .replace(Regex("""(?i)<hr\s*/?>"""), "\n──────────\n")

    val styleStack = ArrayDeque<Pair<String, SpanStyle>>()

    return buildAnnotatedString {
        var lastWasNewline = true

        fun appendCleanText(chunk: String) {
            if (chunk.isEmpty()) return
            val unescaped = HtmlCompat.fromHtml(chunk, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
            // Preserve intentional newlines, collapse redundant inline spaces
            val lines = unescaped.split('\n')
            val start = length
            lines.forEachIndexed { idx, line ->
                if (idx > 0) {
                    if (!endsWithTwoNewlines(this)) {
                        append('\n')
                    }
                    lastWasNewline = true
                }
                val cleaned = line.replace('\u00A0', ' ').replace(Regex("""[ \t]{2,}"""), " ")
                if (cleaned.isNotEmpty()) {
                    if (lastWasNewline) {
                        val trimmedStart = cleaned.trimStart()
                        if (trimmedStart.isNotEmpty()) {
                            append(trimmedStart)
                            lastWasNewline = false
                        }
                    } else {
                        append(cleaned)
                    }
                }
            }
            val end = length
            if (end > start) {
                for ((_, style) in styleStack) {
                    addStyle(style, start, end)
                }
            }
        }

        for (m in TAG_OR_TEXT_REGEX.findAll(normalized)) {
            val token = m.value
            if (!token.startsWith('<')) {
                appendCleanText(token)
                continue
            }
            val isClosing = token.startsWith("</")
            val tagName = token
                .removePrefix("</")
                .removePrefix("<")
                .takeWhile { it.isLetterOrDigit() }
                .lowercase()
            if (tagName.isEmpty()) continue

            if (isClosing) {
                val idx = styleStack.indexOfLast { it.first == tagName }
                if (idx >= 0) {
                    styleStack.removeAt(idx)
                }
                continue
            }

            if (token.endsWith("/>")) continue

            val attrs = mutableMapOf<String, String>()
            for (am in ATTR_REGEX.findAll(token)) {
                val key = am.groupValues[1].lowercase()
                val value = am.groupValues[2].ifEmpty { am.groupValues[3] }.ifEmpty { am.groupValues[4] }
                attrs[key] = value
            }

            val style = parseTagSpanStyle(tagName, attrs, baseFontSizeSp, linkColor, isDark)
            if (style != null) {
                styleStack.addLast(tagName to style)
            }
        }

        // Trim leading/trailing blank lines safely
        val raw = toString()
        if (raw.isBlank()) {
            return AnnotatedString(fallbackText)
        }
    }
}

private fun endsWithTwoNewlines(sb: AnnotatedString.Builder): Boolean {
    val s = sb.toString()
    return s.length >= 2 && s[s.length - 1] == '\n' && s[s.length - 2] == '\n'
}

private fun parseTagSpanStyle(
    tagName: String,
    attrs: Map<String, String>,
    baseFontSizeSp: Float,
    linkColor: Color,
    isDark: Boolean,
): SpanStyle? {
    var weight: FontWeight? = null
    var fontStyle: FontStyle? = null
    var decoration: TextDecoration? = null
    var color: Color? = null
    var background: Color? = null
    var fontSizeSp: Float? = null

    when (tagName) {
        "b", "strong", "h1", "h2", "h3", "h4" -> {
            weight = FontWeight.Bold
            if (tagName == "h1") fontSizeSp = baseFontSizeSp * 1.28f
            if (tagName == "h2") fontSizeSp = baseFontSizeSp * 1.18f
            if (tagName == "h3") fontSizeSp = baseFontSizeSp * 1.10f
        }
        "i", "em" -> fontStyle = FontStyle.Italic
        "u" -> decoration = TextDecoration.Underline
        "s", "del", "strike" -> decoration = TextDecoration.LineThrough
        "a" -> {
            color = linkColor
            decoration = TextDecoration.Underline
        }
        "font" -> {
            attrs["color"]?.let { color = parseCssColor(it, isDark) }
            attrs["size"]?.let { s ->
                fontSizeSp = when (s.trim()) {
                    "1" -> baseFontSizeSp * 0.78f
                    "2" -> baseFontSizeSp * 0.88f
                    "3" -> baseFontSizeSp
                    "4" -> baseFontSizeSp * 1.12f
                    "5" -> baseFontSizeSp * 1.26f
                    "6" -> baseFontSizeSp * 1.42f
                    "7" -> baseFontSizeSp * 1.58f
                    else -> null
                }
            }
        }
    }

    attrs["style"]?.let { css ->
        css.split(';').forEach { decl ->
            val colon = decl.indexOf(':')
            if (colon <= 0) return@forEach
            val prop = decl.substring(0, colon).trim().lowercase()
            val value = decl.substring(colon + 1).trim()
            when (prop) {
                "color" -> parseCssColor(value, isDark)?.let { color = it }
                "background-color", "background" -> parseCssColor(value, isDark)?.let { background = it }
                "font-weight" -> {
                    val v = value.lowercase()
                    if (v == "bold" || v == "bolder" || (v.toIntOrNull() ?: 0) >= 600) {
                        weight = FontWeight.Bold
                    }
                }
                "font-style" -> if (value.equals("italic", true)) fontStyle = FontStyle.Italic
                "text-decoration", "text-decoration-line" -> {
                    val v = value.lowercase()
                    if (v.contains("underline")) decoration = TextDecoration.Underline
                    if (v.contains("line-through")) decoration = TextDecoration.LineThrough
                }
                "font-size" -> {
                    val px = Regex("""(\d+(?:\.\d+)?)\s*px""", RegexOption.IGNORE_CASE).find(value)?.groupValues?.getOrNull(1)?.toFloatOrNull()
                    if (px != null) {
                        val ratio = (px / 14f).coerceIn(0.75f, 1.75f)
                        fontSizeSp = baseFontSizeSp * ratio
                    }
                }
            }
        }
    }

    if (weight == null && fontStyle == null && decoration == null && color == null && background == null && fontSizeSp == null) {
        return null
    }
    return SpanStyle(
        color = color ?: Color.Unspecified,
        background = background ?: Color.Unspecified,
        fontSize = fontSizeSp?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified,
        fontWeight = weight,
        fontStyle = fontStyle,
        textDecoration = decoration,
    )
}

private fun parseCssColor(raw: String, isDark: Boolean): Color? {
    val value = raw.trim().lowercase()
    if (value.isEmpty() || value == "inherit" || value == "initial" || value == "transparent") return null

    NAMED_COLOR_MAP[value]?.let { c ->
        // Avoid black-on-dark or white-on-light invisible text in dark/light mode
        if (isDark && (value == "black" || value == "navy" || value == "darkblue")) return Color(0xFFE5E5EA)
        if (!isDark && value == "white") return Color(0xFF1C1C1E)
        return c
    }

    if (value.startsWith('#')) {
        val hex = value.removePrefix("#")
        val full = when (hex.length) {
            3 -> hex.map { "$it$it" }.joinToString("")
            6 -> hex
            else -> return null
        }
        val rgb = full.toLongOrNull(16) ?: return null
        val r = ((rgb shr 16) and 0xFF).toInt()
        val g = ((rgb shr 8) and 0xFF).toInt()
        val b = (rgb and 0xFF).toInt()
        val lum = 0.299 * r + 0.587 * g + 0.114 * b
        if (isDark && lum < 45) return Color(0xFFE5E5EA)
        if (!isDark && lum > 225) return Color(0xFF1C1C1E)
        return Color(r, g, b)
    }

    val rgbMatch = Regex("""rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)""").find(value)
    if (rgbMatch != null) {
        val r = rgbMatch.groupValues[1].toIntOrNull()?.coerceIn(0, 255) ?: return null
        val g = rgbMatch.groupValues[2].toIntOrNull()?.coerceIn(0, 255) ?: return null
        val b = rgbMatch.groupValues[3].toIntOrNull()?.coerceIn(0, 255) ?: return null
        val lum = 0.299 * r + 0.587 * g + 0.114 * b
        if (isDark && lum < 45) return Color(0xFFE5E5EA)
        if (!isDark && lum > 225) return Color(0xFF1C1C1E)
        return Color(r, g, b)
    }
    return null
}
