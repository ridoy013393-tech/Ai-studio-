package com.example.utils

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.util.zip.ZipInputStream

sealed interface DocumentParseResult {
    data class TextExtracted(
        val fileName: String,
        val mimeType: String,
        val extractedText: String,
        val charCount: Int
    ) : DocumentParseResult

    data class PdfInlineBytes(
        val fileName: String,
        val bytes: ByteArray
    ) : DocumentParseResult

    data class Unsupported(
        val fileName: String,
        val reason: String
    ) : DocumentParseResult
}

object DocumentParser {
    private const val MAX_TEXT_CHARS = 35_000
    private const val MAX_PDF_BYTES = 18 * 1024 * 1024 // < 20MB inline Gemini limit

    private val textExtensions = setOf(
        "txt", "md", "csv", "json", "xml", "html", "htm", "css",
        "js", "ts", "tsx", "jsx", "py", "java", "kt", "kts", "dart",
        "c", "cpp", "h", "hpp", "cs", "php", "go", "rs", "sql",
        "yaml", "yml", "gradle", "properties", "sh", "bat", "toml"
    )

    fun parseUri(context: Context, uri: Uri): DocumentParseResult {
        val resolver = context.contentResolver
        val fileName = queryFileName(context, uri)
        val mimeType = resolver.getType(uri) ?: "application/octet-stream"
        val ext = fileName.substringAfterLast('.', "").lowercase()

        return try {
            when {
                ext == "pdf" || mimeType == "application/pdf" -> {
                    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: return DocumentParseResult.Unsupported(fileName, "Could not open PDF stream.")
                    if (bytes.size > MAX_PDF_BYTES) {
                        DocumentParseResult.Unsupported(
                            fileName,
                            "PDF exceeds 18MB inline multimodal analysis limit (${bytes.size / (1024 * 1024)}MB)."
                        )
                    } else {
                        DocumentParseResult.PdfInlineBytes(fileName, bytes)
                    }
                }
                ext in setOf("docx", "xlsx", "pptx") -> {
                    val extracted = extractOfficeXmlText(context, uri, ext)
                    if (extracted.isBlank()) {
                        DocumentParseResult.Unsupported(fileName, "No readable text found inside $ext archive.")
                    } else {
                        DocumentParseResult.TextExtracted(
                            fileName = fileName,
                            mimeType = mimeType,
                            extractedText = extracted.take(MAX_TEXT_CHARS),
                            charCount = extracted.length
                        )
                    }
                }
                ext in textExtensions || mimeType.startsWith("text/") || mimeType == "application/json" -> {
                    val text = resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                    if (text.isBlank()) {
                        DocumentParseResult.Unsupported(fileName, "File is empty.")
                    } else {
                        DocumentParseResult.TextExtracted(
                            fileName = fileName,
                            mimeType = mimeType,
                            extractedText = text.take(MAX_TEXT_CHARS),
                            charCount = text.length
                        )
                    }
                }
                else -> {
                    DocumentParseResult.Unsupported(
                        fileName,
                        "Unsupported binary format ($mimeType). Supported: PDF, DOCX, XLSX, PPTX, TXT, CSV, JSON, Markdown, and source code files."
                    )
                }
            }
        } catch (e: Exception) {
            DocumentParseResult.Unsupported(fileName, e.localizedMessage ?: "Failed to read file.")
        }
    }

    private fun extractOfficeXmlText(context: Context, uri: Uri, ext: String): String {
        val sb = StringBuilder()
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ZipInputStream(stream).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val name = entry.name
                    val matchesTarget = when (ext) {
                        "docx" -> name == "word/document.xml"
                        "xlsx" -> name.startsWith("xl/sharedStrings") || name.startsWith("xl/worksheets/sheet")
                        "pptx" -> name.startsWith("ppt/slides/slide") && name.endsWith(".xml")
                        else -> false
                    }
                    if (matchesTarget) {
                        val xml = zis.bufferedReader().readText()
                        val cleaned = xml
                            .replace(Regex("<[^>]+>"), " ")
                            .replace(Regex("\\s+"), " ")
                            .trim()
                        if (cleaned.isNotBlank()) {
                            sb.append(cleaned).append("\n\n")
                        }
                    }
                    zis.closeEntry()
                }
            }
        }
        return sb.toString().trim()
    }

    fun queryFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx) ?: "document"
            }
        }
        return uri.lastPathSegment ?: "document"
    }
}
