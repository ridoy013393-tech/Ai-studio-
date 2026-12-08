package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NexoraBlue
import com.example.ui.theme.NexoraCyan
import com.example.ui.theme.NexoraEmerald
import com.example.ui.theme.NexoraViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NexoraLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val radius = minOf(w, h) * 0.44f

        val hexPath = Path()
        for (i in 0 until 6) {
            val angle = (PI / 3.0 * i) - PI / 2.0
            val x = cx + (radius * cos(angle)).toFloat()
            val y = cy + (radius * sin(angle)).toFloat()
            if (i == 0) hexPath.moveTo(x, y) else hexPath.lineTo(x, y)
        }
        hexPath.close()

        val gradient = Brush.linearGradient(
            colors = listOf(NexoraCyan, NexoraBlue, NexoraViolet),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )

        drawPath(
            path = hexPath,
            color = Color(0xFF0E1324)
        )
        drawPath(
            path = hexPath,
            brush = gradient,
            style = Stroke(width = w * 0.065f, join = StrokeJoin.Round)
        )

        // Inner stylized neural N
        val nPath = Path().apply {
            moveTo(cx - radius * 0.38f, cy + radius * 0.36f)
            lineTo(cx - radius * 0.38f, cy - radius * 0.36f)
            lineTo(cx + radius * 0.38f, cy + radius * 0.36f)
            lineTo(cx + radius * 0.38f, cy - radius * 0.36f)
        }
        drawPath(
            path = nPath,
            brush = gradient,
            style = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawCircle(
            color = NexoraCyan,
            radius = w * 0.055f,
            center = Offset(cx - radius * 0.38f, cy - radius * 0.36f)
        )
        drawCircle(
            color = NexoraViolet,
            radius = w * 0.055f,
            center = Offset(cx + radius * 0.38f, cy + radius * 0.36f)
        )
    }
}

@Composable
fun NexoraGlassCard(
    modifier: Modifier = Modifier,
    accentBorder: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val borderBrush = if (accentBorder) {
        Brush.linearGradient(listOf(NexoraCyan.copy(alpha = 0.5f), NexoraViolet.copy(alpha = 0.5f)))
    } else {
        Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            )
        )
    }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, borderBrush, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    NexoraGlassCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SyntaxHighlightedCodeBlock(
    code: String,
    language: String,
    modifier: Modifier = Modifier,
    showLineNumbers: Boolean = true
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(code) { mutableStateOf(false) }

    val highlighted = remember(code, language) { highlightSyntax(code) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0B0F1D))
            .border(1.dp, Color(0xFF26314E), RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF131A2F))
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = language.ifBlank { "code" }.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = NexoraCyan
            )
            IconButton(
                onClick = {
                    clipboard.setText(AnnotatedString(code))
                    copied = true
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = "Copy code",
                    tint = if (copied) NexoraEmerald else Color(0xFF94A3B8),
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(12.dp)
        ) {
            if (showLineNumbers) {
                val linesCount = code.lines().size.coerceAtLeast(1)
                val numbers = (1..linesCount).joinToString("\n")
                Text(
                    text = numbers,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = Color(0xFF475569),
                    modifier = Modifier.padding(end = 12.dp)
                )
            }
            Text(
                text = highlighted,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
    }
}

private val CODE_KEYWORDS = setOf(
    "fun", "val", "var", "class", "interface", "object", "data", "sealed", "enum",
    "import", "package", "return", "if", "else", "when", "for", "while", "try", "catch",
    "suspend", "override", "private", "public", "internal", "const", "true", "false", "null",
    "def", "async", "await", "function", "export", "default", "from", "let", "type",
    "struct", "impl", "fn", "pub", "use", "SELECT", "FROM", "WHERE", "INSERT", "UPDATE", "void",
    "int", "string", "bool", "float", "double", "final", "static", "new", "extends", "implements"
)

fun highlightSyntax(code: String): AnnotatedString {
    return buildAnnotatedString {
        val lines = code.lines()
        lines.forEachIndexed { idx, line ->
            val trimmed = line.trimStart()
            if (trimmed.startsWith("//") || trimmed.startsWith("#") || trimmed.startsWith("/*")) {
                withStyle(SpanStyle(color = Color(0xFF64748B))) { append(line) }
            } else {
                var i = 0
                while (i < line.length) {
                    val ch = line[i]
                    if (ch == '"' || ch == '\'') {
                        val quote = ch
                        var j = i + 1
                        while (j < line.length && line[j] != quote) {
                            if (line[j] == '\\' && j + 1 < line.length) j += 2 else j++
                        }
                        if (j < line.length) j++
                        withStyle(SpanStyle(color = Color(0xFF34D399))) {
                            append(line.substring(i, j))
                        }
                        i = j
                    } else if (ch.isLetter() || ch == '_' || ch == '@') {
                        var j = i + 1
                        while (j < line.length && (line[j].isLetterOrDigit() || line[j] == '_')) j++
                        val word = line.substring(i, j)
                        val color = when {
                            word.startsWith("@") -> Color(0xFFFBBF24)
                            word in CODE_KEYWORDS -> Color(0xFFC084FC)
                            word.firstOrNull()?.isUpperCase() == true -> Color(0xFF38BDF8)
                            else -> Color(0xFFE2E8F0)
                        }
                        withStyle(SpanStyle(color = color)) { append(word) }
                        i = j
                    } else if (ch.isDigit()) {
                        var j = i + 1
                        while (j < line.length && (line[j].isDigit() || line[j] == '.')) j++
                        withStyle(SpanStyle(color = Color(0xFFF472B6))) {
                            append(line.substring(i, j))
                        }
                        i = j
                    } else {
                        withStyle(SpanStyle(color = Color(0xFF94A3B8))) { append(ch) }
                        i++
                    }
                }
            }
            if (idx < lines.lastIndex) append("\n")
        }
    }
}

@Composable
fun MarkdownMessageText(
    markdown: String,
    textColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val segments = remember(markdown) { parseMarkdownSegments(markdown) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        segments.forEach { seg ->
            when (seg) {
                is MarkdownSegment.Code -> {
                    SyntaxHighlightedCodeBlock(
                        code = seg.code,
                        language = seg.language,
                        showLineNumbers = false
                    )
                }
                is MarkdownSegment.Text -> {
                    val annotated = remember(seg.text, textColor) { formatInlineMarkdown(seg.text, textColor) }
                    Text(
                        text = annotated,
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor
                    )
                }
            }
        }
    }
}

private sealed interface MarkdownSegment {
    data class Text(val text: String) : MarkdownSegment
    data class Code(val language: String, val code: String) : MarkdownSegment
}

private fun parseMarkdownSegments(input: String): List<MarkdownSegment> {
    val result = mutableListOf<MarkdownSegment>()
    val regex = Regex("```([a-zA-Z0-9_+-]*)\\n([\\s\\S]*?)```")
    var lastIndex = 0
    for (match in regex.findAll(input)) {
        if (match.range.first > lastIndex) {
            val textPart = input.substring(lastIndex, match.range.first).trim()
            if (textPart.isNotEmpty()) result.add(MarkdownSegment.Text(textPart))
        }
        val lang = match.groupValues[1].ifBlank { "text" }
        val code = match.groupValues[2].trimEnd()
        result.add(MarkdownSegment.Code(lang, code))
        lastIndex = match.range.last + 1
    }
    if (lastIndex < input.length) {
        val rem = input.substring(lastIndex).trim()
        if (rem.isNotEmpty()) result.add(MarkdownSegment.Text(rem))
    }
    if (result.isEmpty() && input.isNotBlank()) {
        result.add(MarkdownSegment.Text(input))
    }
    return result
}

private fun formatInlineMarkdown(text: String, baseColor: Color): AnnotatedString {
    return buildAnnotatedString {
        val lines = text.lines()
        lines.forEachIndexed { idx, rawLine ->
            val line = when {
                rawLine.startsWith("### ") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, color = NexoraCyan)) {
                        append(rawLine.removePrefix("### "))
                    }
                    null
                }
                rawLine.startsWith("## ") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 18.sp, color = NexoraCyan)) {
                        append(rawLine.removePrefix("## "))
                    }
                    null
                }
                rawLine.startsWith("# ") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp, color = NexoraCyan)) {
                        append(rawLine.removePrefix("# "))
                    }
                    null
                }
                rawLine.startsWith("- ") || rawLine.startsWith("* ") -> "• " + rawLine.drop(2)
                else -> rawLine
            }

            if (line != null) {
                var i = 0
                while (i < line.length) {
                    if (line.startsWith("**", i)) {
                        val end = line.indexOf("**", i + 2)
                        if (end > i + 2) {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = baseColor)) {
                                append(line.substring(i + 2, end))
                            }
                            i = end + 2
                            continue
                        }
                    }
                    if (line[i] == '`') {
                        val end = line.indexOf('`', i + 1)
                        if (end > i + 1) {
                            withStyle(
                                SpanStyle(
                                    fontFamily = JetBrainsMonoFamily,
                                    background = Color(0xFF1E293B),
                                    color = NexoraCyan
                                )
                            ) {
                                append(" ${line.substring(i + 1, end)} ")
                            }
                            i = end + 1
                            continue
                        }
                    }
                    append(line[i])
                    i++
                }
            }
            if (idx < lines.lastIndex) append("\n")
        }
    }
}

@Composable
fun StatMetricPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f),
        modifier = modifier.border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
