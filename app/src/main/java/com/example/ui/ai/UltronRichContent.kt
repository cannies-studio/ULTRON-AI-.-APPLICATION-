package com.example.ui.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFamily

sealed interface RichSegment {
    data class TextBlock(val text: String) : RichSegment
    data class MathBlock(val expression: String) : RichSegment
    data class CodeBlock(val language: String, val code: String) : RichSegment
}

object UltronRichFormatter {
    private val FENCE_REGEX = Regex("```([a-zA-Z0-9_+-]*)\\s*\\n([\\s\\S]*?)```")
    private val MATH_BLOCK_REGEX = Regex("\\$\\$([\\s\\S]*?)\\$\\$|\\\\\\[([\\s\\S]*?)\\\\]")

    private val KEYWORDS = setOf(
        "fun", "val", "var", "if", "else", "for", "while", "when", "return", "class", "object",
        "interface", "function", "const", "let", "async", "await", "def", "import", "from",
        "public", "private", "true", "false", "null", "new", "try", "catch", "switch", "case",
        "SELECT", "FROM", "WHERE", "INSERT", "UPDATE", "DELETE"
    )

    fun formatMathUnicode(raw: String): String {
        var s = raw
            .replace("\\(", "")
            .replace("\\)", "")
            .replace("$$", "")
            .replace("\\[", "")
            .replace("\\]", "")
        // Convert \frac{a}{b} -> (a)/(b)
        val fracRegex = Regex("\\\\frac\\{([^{}]+)\\}\\{([^{}]+)\\}")
        repeat(3) {
            s = fracRegex.replace(s) { m -> "(${m.groupValues[1]}) / (${m.groupValues[2]})" }
        }
        val sqrtRegex = Regex("\\\\sqrt\\{([^{}]+)\\}")
        s = sqrtRegex.replace(s) { m -> "√(${m.groupValues[1]})" }

        val replacements = listOf(
            "\\times" to "×",
            "\\cdot" to "·",
            "\\div" to "÷",
            "\\pm" to "±",
            "\\leq" to "≤",
            "\\le" to "≤",
            "\\geq" to "≥",
            "\\ge" to "≥",
            "\\neq" to "≠",
            "\\approx" to "≈",
            "\\infty" to "∞",
            "\\rightarrow" to "→",
            "\\to" to "→",
            "\\Rightarrow" to "⇒",
            "\\int" to "∫",
            "\\sum" to "∑",
            "\\prod" to "∏",
            "\\pi" to "π",
            "\\theta" to "θ",
            "\\alpha" to "α",
            "\\beta" to "β",
            "\\gamma" to "γ",
            "\\delta" to "δ",
            "\\Delta" to "Δ",
            "\\lambda" to "λ",
            "\\sigma" to "σ",
            "\\omega" to "ω",
            "\\degree" to "°",
            "^2" to "²",
            "^3" to "³",
            "^{2}" to "²",
            "^{3}" to "³"
        )
        replacements.forEach { (k, v) -> s = s.replace(k, v) }
        // Clean inline $...$ without breaking currency like $10
        s = Regex("\\$([^\\s$][^$]*?)\\$").replace(s) { m -> m.groupValues[1] }
        return s.trim()
    }

    fun parseSegments(markdown: String): List<RichSegment> {
        val out = mutableListOf<RichSegment>()
        var cursor = 0
        for (match in FENCE_REGEX.findAll(markdown)) {
            if (match.range.first > cursor) {
                parseMathIntoTextSegments(markdown.substring(cursor, match.range.first), out)
            }
            val lang = match.groupValues[1].trim().ifBlank { "code" }
            val code = match.groupValues[2].trimEnd()
            out.add(RichSegment.CodeBlock(lang, code))
            cursor = match.range.last + 1
        }
        if (cursor < markdown.length) {
            parseMathIntoTextSegments(markdown.substring(cursor), out)
        }
        return out.ifEmpty { listOf(RichSegment.TextBlock(markdown)) }
    }

    private fun parseMathIntoTextSegments(chunk: String, out: MutableList<RichSegment>) {
        var cursor = 0
        for (match in MATH_BLOCK_REGEX.findAll(chunk)) {
            if (match.range.first > cursor) {
                val plain = formatMathUnicode(chunk.substring(cursor, match.range.first))
                if (plain.isNotBlank()) out.add(RichSegment.TextBlock(plain))
            }
            val exprRaw = match.groupValues[1].ifBlank { match.groupValues[2] }
            val formatted = formatMathUnicode(exprRaw)
            if (formatted.isNotBlank()) out.add(RichSegment.MathBlock(formatted))
            cursor = match.range.last + 1
        }
        if (cursor < chunk.length) {
            val tail = formatMathUnicode(chunk.substring(cursor))
            if (tail.isNotBlank()) out.add(RichSegment.TextBlock(tail))
        }
    }

    fun extractHtmlSandboxCode(markdown: String): String? {
        val codeBlocks = FENCE_REGEX.findAll(markdown).map {
            it.groupValues[1].trim().lowercase() to it.groupValues[2].trim()
        }.toList()

        val htmlBlock = codeBlocks.firstOrNull { (lang, body) ->
            lang in setOf("html", "htm", "svg") ||
                body.contains("<!doctype html", ignoreCase = true) ||
                body.contains("<html", ignoreCase = true) ||
                (body.contains("<canvas", ignoreCase = true) && body.contains("<script", ignoreCase = true))
        }?.second

        val cssBlock = codeBlocks.firstOrNull { it.first == "css" }?.second
        val jsBlock = codeBlocks.firstOrNull { it.first in setOf("js", "javascript") }?.second

        if (htmlBlock != null) {
            var doc = htmlBlock
            if (cssBlock != null && !doc.contains("<style", ignoreCase = true)) {
                doc = "<style>\n$cssBlock\n</style>\n$doc"
            }
            if (jsBlock != null && !doc.contains("<script", ignoreCase = true)) {
                doc = "$doc\n<script>\n$jsBlock\n</script>"
            }
            return wrapFullHtmlIfFragment(doc)
        }

        // Also detect raw <!DOCTYPE html> ... </html> even without markdown fences
        val docMatch = Regex("<!DOCTYPE html[\\s\\S]*?</html>", RegexOption.IGNORE_CASE).find(markdown)
        if (docMatch != null) return docMatch.value

        return null
    }

    private fun wrapFullHtmlIfFragment(rawHtml: String): String {
        if (rawHtml.contains("<html", ignoreCase = true)) return rawHtml
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <style>
                body { font-family: system-ui, sans-serif; margin: 12px; background: #0F172A; color: #F8FAFC; }
              </style>
            </head>
            <body>
            $rawHtml
            </body>
            </html>
        """.trimIndent()
    }

    fun highlightCode(
        code: String,
        keywordColor: Color,
        stringColor: Color,
        commentColor: Color,
        numberColor: Color,
        defaultColor: Color
    ): AnnotatedString = buildAnnotatedString {
        val lines = code.lines()
        lines.forEachIndexed { lineIdx, line ->
            val trimmed = line.trimStart()
            if (trimmed.startsWith("//") || trimmed.startsWith("#") || trimmed.startsWith("<!--")) {
                withStyle(SpanStyle(color = commentColor)) { append(line) }
            } else {
                val tokenRegex = Regex("(\"[^\"]*\"|'[^']*'|\\b\\d+(?:\\.\\d+)?\\b|\\b[A-Za-z_][A-Za-z0-9_]*\\b)")
                var idx = 0
                for (m in tokenRegex.findAll(line)) {
                    if (m.range.first > idx) {
                        withStyle(SpanStyle(color = defaultColor)) {
                            append(line.substring(idx, m.range.first))
                        }
                    }
                    val tok = m.value
                    val color = when {
                        tok.startsWith("\"") || tok.startsWith("'") -> stringColor
                        tok.first().isDigit() -> numberColor
                        tok in KEYWORDS -> keywordColor
                        else -> defaultColor
                    }
                    withStyle(SpanStyle(color = color, fontWeight = if (tok in KEYWORDS) FontWeight.SemiBold else FontWeight.Normal)) {
                        append(tok)
                    }
                    idx = m.range.last + 1
                }
                if (idx < line.length) {
                    withStyle(SpanStyle(color = defaultColor)) { append(line.substring(idx)) }
                }
            }
            if (lineIdx < lines.lastIndex) append('\n')
        }
    }
}

@Composable
fun RichAiMessageContent(
    text: String,
    onCopyCode: (String) -> Unit,
    onRunHtmlSandbox: ((String) -> Unit)? = null
) {
    val segments = remember(text) { UltronRichFormatter.parseSegments(text) }
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        segments.forEach { seg ->
            when (seg) {
                is RichSegment.TextBlock -> {
                    Text(
                        text = seg.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = onSurface
                    )
                }
                is RichSegment.MathBlock -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = primary.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = seg.expression,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Medium
                            ),
                            color = primary,
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
                is RichSegment.CodeBlock -> {
                    val isRunnableHtml = seg.language.lowercase() in setOf("html", "htm", "svg") ||
                        seg.code.contains("<!doctype html", ignoreCase = true) ||
                        seg.code.contains("<html", ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF0B1220),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = seg.language.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = primary
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isRunnableHtml && onRunHtmlSandbox != null) {
                                        TextButton(
                                            onClick = { onRunHtmlSandbox(seg.code) },
                                            modifier = Modifier.testTag("run_sandbox_code_button")
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Live Preview")
                                        }
                                    }
                                    IconButton(
                                        onClick = { onCopyCode(seg.code) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.ContentCopy,
                                            contentDescription = "Copy code",
                                            tint = Color(0xFF94A3B8),
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                            val highlighted = remember(seg.code) {
                                UltronRichFormatter.highlightCode(
                                    code = seg.code,
                                    keywordColor = Color(0xFF60A5FA),
                                    stringColor = Color(0xFF34D399),
                                    commentColor = Color(0xFF94A3B8),
                                    numberColor = Color(0xFFFBBF24),
                                    defaultColor = Color(0xFFE2E8F0)
                                )
                            }
                            Text(
                                text = highlighted,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
