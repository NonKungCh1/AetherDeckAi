package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.Base64
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.StringReader
import java.nio.charset.Charset
import java.util.Locale
import java.util.zip.Inflater
import java.util.zip.ZipInputStream

data class ExtractedFileContent(
    val text: String?,
    val renderedPageImagesBase64: List<String> = emptyList(),
    val treatAsText: Boolean = false
)

/**
 * Safely extracts readable text or rendered preview pages from common document,
 * spreadsheet, presentation, archive, PDF, RTF, and unknown UTF-8/code files so
 * EVERY connected AI provider can inspect file contents (not just Gemini).
 */
object UniversalFileExtractor {
    private const val MAX_EXTRACTED_CHARS = 30_000
    private const val MAX_ENTRY_BYTES = 512 * 1024
    private const val MAX_ZIP_ENTRIES = 80
    private const val MAX_PDF_RENDER_PAGES = 2
    private const val MAX_PDF_RENDER_DIM = 1280

    fun extractOfficeOrArchive(
        context: Context,
        uri: Uri,
        name: String,
        mime: String
    ): ExtractedFileContent? {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        val lowerMime = mime.lowercase(Locale.US)
        return when {
            ext in setOf("docx", "docm") || lowerMime.contains("wordprocessingml") ->
                extractDocx(context, uri)?.let { ExtractedFileContent(it.take(MAX_EXTRACTED_CHARS), treatAsText = true) }

            ext in setOf("xlsx", "xlsm") || lowerMime.contains("spreadsheetml") ->
                extractXlsx(context, uri)?.let { ExtractedFileContent(it.take(MAX_EXTRACTED_CHARS), treatAsText = true) }

            ext in setOf("pptx", "pptm") || lowerMime.contains("presentationml") ->
                extractPptx(context, uri)?.let { ExtractedFileContent(it.take(MAX_EXTRACTED_CHARS), treatAsText = true) }

            ext in setOf("odt", "ods", "odp") || lowerMime.contains("opendocument") ->
                extractOpenDocument(context, uri, ext)?.let { ExtractedFileContent(it.take(MAX_EXTRACTED_CHARS), treatAsText = true) }

            ext == "epub" || lowerMime == "application/epub+zip" ->
                extractEpub(context, uri)?.let { ExtractedFileContent(it.take(MAX_EXTRACTED_CHARS), treatAsText = true) }

            ext == "rtf" || lowerMime == "application/rtf" || lowerMime == "text/rtf" ->
                extractRtf(context, uri)?.let { ExtractedFileContent(it.take(MAX_EXTRACTED_CHARS), treatAsText = true) }

            ext in setOf("zip", "jar", "apk", "aar", "whl") || lowerMime == "application/zip" ->
                summarizeArchive(context, uri, ext)?.let { ExtractedFileContent(it.take(MAX_EXTRACTED_CHARS)) }

            else -> null
        }
    }

    fun extractPdfInfo(context: Context, uri: Uri, pdfBytes: ByteArray): ExtractedFileContent {
        val textExtracted = runCatching { extractPdfTextOperators(pdfBytes) }.getOrDefault("")
            .trim()
            .take(MAX_EXTRACTED_CHARS)

        var pageCount = 0
        val renderedPages = mutableListOf<String>()

        runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    pageCount = renderer.pageCount
                    // Render first 1-2 pages for vision models if selectable text is missing/sparse (scanned or Thai font-encoded PDFs)
                    if (textExtracted.length < 180) {
                        val toRender = minOf(renderer.pageCount, MAX_PDF_RENDER_PAGES)
                        for (i in 0 until toRender) {
                            renderer.openPage(i).use { page ->
                                val scale = minOf(
                                    1.6f,
                                    MAX_PDF_RENDER_DIM.toFloat() / maxOf(page.width, page.height).coerceAtLeast(1)
                                )
                                val w = (page.width * scale).toInt().coerceAtLeast(1)
                                val h = (page.height * scale).toInt().coerceAtLeast(1)
                                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val baos = ByteArrayOutputStream()
                                bmp.compress(Bitmap.CompressFormat.JPEG, 80, baos)
                                bmp.recycle()
                                renderedPages += Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                            }
                        }
                    }
                }
            }
        }

        val summary = buildString {
            if (pageCount > 0) appendLine("PDF pages: $pageCount")
            if (textExtracted.isNotBlank()) {
                if (isNotEmpty()) appendLine()
                append(textExtracted)
            } else if (renderedPages.isNotEmpty()) {
                append("(No direct selectable text found — attached ${renderedPages.size} rendered page image(s) for visual reading.)")
            } else if (pageCount > 0) {
                append("(PDF could not be text-extracted on-device; native PDF binary attached for supporting models.)")
            }
        }.trim().takeIf { it.isNotBlank() }

        return ExtractedFileContent(
            text = summary,
            renderedPageImagesBase64 = renderedPages
        )
    }

    /**
     * Checks if raw bytes look like human-readable text (UTF-8, UTF-16 BOM, ASCII, or Thai TIS-620/Windows-874).
     */
    fun decodeIfLikelyText(bytes: ByteArray): String? {
        if (bytes.isEmpty()) return ""
        if (bytes.size >= 2) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            if (b0 == 0xFF && b1 == 0xFE) {
                return runCatching { String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE) }.getOrNull()?.take(MAX_EXTRACTED_CHARS)
            }
            if (b0 == 0xFE && b1 == 0xFF) {
                return runCatching { String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE) }.getOrNull()?.take(MAX_EXTRACTED_CHARS)
            }
        }
        val sampleLen = minOf(bytes.size, 4096)
        var nulCount = 0
        var ctrlCount = 0
        for (i in 0 until sampleLen) {
            val b = bytes[i].toInt() and 0xFF
            if (b == 0) nulCount++
            else if (b < 0x09 || (b in 0x0E..0x1F && b != 0x1B)) ctrlCount++
        }
        if (nulCount > 0) return null
        if (ctrlCount.toFloat() / sampleLen > 0.03f) return null

        val utf8 = String(bytes, Charsets.UTF_8)
        val replacementCount = utf8.count { it == '\uFFFD' }
        val decoded = if (replacementCount > utf8.length * 0.05) {
            runCatching { String(bytes, Charset.forName("windows-874")) }.getOrElse { utf8 }
        } else {
            utf8
        }
        return decoded.take(MAX_EXTRACTED_CHARS)
    }

    fun inspectBinaryFallback(bytes: ByteArray, name: String, mime: String, sizeBytes: Long): String {
        val signature = detectMagicSignature(bytes)
        val asciiStrings = extractPrintableStrings(bytes, maxChars = 2_400)
        return buildString {
            appendLine("Binary file: $name ($mime, ${AttachmentManager.formatSize(sizeBytes)})")
            if (signature != null) appendLine("Detected format: $signature")
            if (asciiStrings.isNotBlank()) {
                appendLine("Readable strings preview:")
                append(asciiStrings)
            } else {
                append("(No readable text found inside this binary file.)")
            }
        }.trim()
    }

    private fun extractDocx(context: Context, uri: Uri): String? = runCatching {
        val parts = linkedMapOf<String, String>()
        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zis ->
                var entries = 0
                while (entries++ < MAX_ZIP_ENTRIES) {
                    val entry = zis.nextEntry ?: break
                    val en = entry.name.lowercase(Locale.US)
                    if (!entry.isDirectory && (en == "word/document.xml" || en.startsWith("word/header") || en.startsWith("word/footer"))) {
                        val xml = readStreamCapped(zis, MAX_ENTRY_BYTES).toString(Charsets.UTF_8)
                        val text = extractXmlTextByTags(xml, breakTags = setOf("p", "br", "tr", "tab"))
                        if (text.isNotBlank()) parts[entry.name] = text
                    }
                    zis.closeEntry()
                }
            }
        }
        val ordered = buildString {
            parts.entries
                .sortedBy { if (it.key.equals("word/document.xml", true)) 0 else 1 }
                .forEach { (k, v) ->
                    if (isNotEmpty()) appendLine("\n")
                    if (!k.equals("word/document.xml", true)) appendLine("[${k.substringAfterLast('/')}]")
                    append(v)
                }
        }.trim()
        ordered.takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun extractXlsx(context: Context, uri: Uri): String? = runCatching {
        var sharedStrings = emptyList<String>()
        val sheets = linkedMapOf<String, ByteArray>()
        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zis ->
                var entries = 0
                while (entries++ < MAX_ZIP_ENTRIES) {
                    val entry = zis.nextEntry ?: break
                    val en = entry.name.lowercase(Locale.US)
                    if (!entry.isDirectory) {
                        when {
                            en == "xl/sharedstrings.xml" -> {
                                val xml = readStreamCapped(zis, MAX_ENTRY_BYTES).toString(Charsets.UTF_8)
                                sharedStrings = parseXlsxSharedStrings(xml)
                            }
                            en.startsWith("xl/worksheets/sheet") && en.endsWith(".xml") && sheets.size < 8 -> {
                                sheets[entry.name.substringAfterLast('/').removeSuffix(".xml")] =
                                    readStreamCapped(zis, MAX_ENTRY_BYTES)
                            }
                        }
                    }
                    zis.closeEntry()
                }
            }
        }
        if (sheets.isEmpty()) return@runCatching null
        buildString {
            sheets.entries.sortedBy { it.key }.forEach { (sheetName, data) ->
                val sheetText = parseXlsxSheet(data.toString(Charsets.UTF_8), sharedStrings)
                if (sheetText.isNotBlank()) {
                    appendLine("### Sheet: $sheetName")
                    appendLine(sheetText)
                    appendLine()
                }
            }
        }.trim().takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun extractPptx(context: Context, uri: Uri): String? = runCatching {
        val slides = mutableListOf<Pair<Int, String>>()
        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zis ->
                var entries = 0
                while (entries++ < MAX_ZIP_ENTRIES) {
                    val entry = zis.nextEntry ?: break
                    val match = Regex("^ppt/slides/slide(\\d+)\\.xml$", RegexOption.IGNORE_CASE).matchEntire(entry.name)
                    if (!entry.isDirectory && match != null) {
                        val num = match.groupValues[1].toIntOrNull() ?: 0
                        val xml = readStreamCapped(zis, MAX_ENTRY_BYTES).toString(Charsets.UTF_8)
                        val text = extractXmlTextByTags(xml, breakTags = setOf("p", "br"))
                        if (text.isNotBlank()) slides += num to text
                    }
                    zis.closeEntry()
                }
            }
        }
        if (slides.isEmpty()) return@runCatching null
        slides.sortedBy { it.first }.joinToString("\n\n") { (num, text) ->
            "### Slide $num\n$text"
        }
    }.getOrNull()

    private fun extractOpenDocument(context: Context, uri: Uri, ext: String): String? = runCatching {
        var contentText: String? = null
        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zis ->
                var entries = 0
                while (entries++ < MAX_ZIP_ENTRIES) {
                    val entry = zis.nextEntry ?: break
                    if (!entry.isDirectory && entry.name.equals("content.xml", true)) {
                        val xml = readStreamCapped(zis, MAX_ENTRY_BYTES).toString(Charsets.UTF_8)
                        contentText = extractXmlTextByTags(xml, breakTags = setOf("p", "h", "table-row", "line-break"))
                        break
                    }
                    zis.closeEntry()
                }
            }
        }
        contentText?.takeIf { it.isNotBlank() }?.let { "[$ext document]\n$it" }
    }.getOrNull()

    private fun extractEpub(context: Context, uri: Uri): String? = runCatching {
        val chapters = mutableListOf<Pair<String, String>>()
        var usedChars = 0
        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zis ->
                var entries = 0
                while (entries++ < MAX_ZIP_ENTRIES && chapters.size < 12 && usedChars < MAX_EXTRACTED_CHARS) {
                    val entry = zis.nextEntry ?: break
                    val lower = entry.name.lowercase(Locale.US)
                    if (!entry.isDirectory && (lower.endsWith(".xhtml") || lower.endsWith(".html") || lower.endsWith(".htm"))) {
                        val html = readStreamCapped(zis, 128 * 1024).toString(Charsets.UTF_8)
                        val text = html
                            .replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), " ")
                            .replace(Regex("(?i)<br\\s*/?>|</p>|</div>|</h[1-6]>"), "\n")
                            .replace(Regex("<[^>]+>"), " ")
                            .replace(Regex("[ \\t]+"), " ")
                            .replace(Regex("\\n{3,}"), "\n\n")
                            .trim()
                        if (text.isNotBlank()) {
                            val chunk = text.take(4000)
                            chapters += entry.name.substringAfterLast('/') to chunk
                            usedChars += chunk.length
                        }
                    }
                    zis.closeEntry()
                }
            }
        }
        if (chapters.isEmpty()) return@runCatching null
        chapters.joinToString("\n\n") { (ch, txt) -> "### $ch\n$txt" }
    }.getOrNull()

    private fun extractRtf(context: Context, uri: Uri): String? = runCatching {
        val raw = context.contentResolver.openInputStream(uri)?.use { readStreamCapped(it, 256 * 1024) }
            ?: return@runCatching null
        val s = String(raw, Charsets.ISO_8859_1)
        val out = StringBuilder()
        var i = 0
        var braceDepth = 0
        while (i < s.length && out.length < MAX_EXTRACTED_CHARS) {
            when (val ch = s[i]) {
                '{' -> { braceDepth++; i++ }
                '}' -> { braceDepth = (braceDepth - 1).coerceAtLeast(0); i++ }
                '\\' -> {
                    if (i + 1 >= s.length) break
                    val next = s[i + 1]
                    when (next) {
                        '\'' -> {
                            if (i + 3 < s.length) {
                                val hex = s.substring(i + 2, i + 4).toIntOrNull(16)
                                if (hex != null) out.append(String(byteArrayOf(hex.toByte()), Charset.forName("windows-874")))
                                i += 4
                            } else i += 2
                        }
                        '\\', '{', '}' -> { out.append(next); i += 2 }
                        '\n', '\r' -> { out.append('\n'); i += 2 }
                        else -> {
                            var j = i + 1
                            while (j < s.length && s[j].isLetter()) j++
                            val word = s.substring(i + 1, j)
                            while (j < s.length && (s[j].isDigit() || s[j] == '-')) j++
                            if (j < s.length && s[j] == ' ') j++
                            if (word == "par" || word == "line") out.append('\n')
                            else if (word == "tab") out.append('\t')
                            i = j
                        }
                    }
                }
                '\r', '\n' -> i++
                else -> {
                    if (braceDepth <= 1) out.append(ch)
                    i++
                }
            }
        }
        out.toString().replace(Regex("\\n{3,}"), "\n\n").trim().takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun summarizeArchive(context: Context, uri: Uri, ext: String): String? = runCatching {
        val names = mutableListOf<String>()
        val snippets = mutableListOf<String>()
        var totalSnippetChars = 0
        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zis ->
                while (names.size < MAX_ZIP_ENTRIES) {
                    val entry = zis.nextEntry ?: break
                    if (!entry.isDirectory && !entry.name.startsWith("__MACOSX") && !entry.name.contains("..")) {
                        names.add(entry.name)
                        val kind = AttachmentManager.classifyKind(AttachmentManager.guessMimeFromName(entry.name), entry.name)
                        if (kind == AttachmentKind.TEXT && snippets.size < 10 && totalSnippetChars < 24_000) {
                            val bytes = readStreamCapped(zis, 6_144)
                            val text = decodeIfLikelyText(bytes)?.trim()?.take(3_000).orEmpty()
                            if (text.isNotEmpty()) {
                                snippets.add("### ${entry.name}\n$text")
                                totalSnippetChars += text.length
                            }
                        }
                    }
                    zis.closeEntry()
                }
            }
        }
        if (names.isEmpty()) null
        else buildString {
            appendLine("${ext.uppercase(Locale.US)} archive contents (${names.size} files listed):")
            names.forEach { appendLine("- $it") }
            if (snippets.isNotEmpty()) {
                appendLine("\nReadable file excerpts inside archive:")
                append(snippets.joinToString("\n\n"))
            }
        }
    }.getOrNull()

    private fun extractXmlTextByTags(xml: String, breakTags: Set<String>): String {
        val sb = StringBuilder()
        runCatching {
            val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
            val parser = factory.newPullParser().apply { setInput(StringReader(xml)) }
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT && sb.length < MAX_EXTRACTED_CHARS) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val local = parser.name.substringAfter(':').lowercase(Locale.US)
                        if (local == "tab") sb.append('\t')
                        else if (local == "br" || local == "line-break") sb.append('\n')
                    }
                    XmlPullParser.TEXT -> {
                        val t = parser.text
                        if (!t.isNullOrEmpty()) sb.append(t)
                    }
                    XmlPullParser.END_TAG -> {
                        val local = parser.name.substringAfter(':').lowercase(Locale.US)
                        if (local in breakTags && sb.isNotEmpty() && sb.last() != '\n') sb.append('\n')
                    }
                }
                event = parser.next()
            }
        }
        return sb.toString().replace(Regex("[ \\t]+\\n"), "\n").replace(Regex("\\n{3,}"), "\n\n").trim()
    }

    private fun parseXlsxSharedStrings(xml: String): List<String> {
        val list = mutableListOf<String>()
        runCatching {
            val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
            val parser = factory.newPullParser().apply { setInput(StringReader(xml)) }
            var inSi = false
            val current = StringBuilder()
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT && list.size < 10_000) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        if (parser.name.substringAfter(':') == "si") {
                            inSi = true
                            current.clear()
                        }
                    }
                    XmlPullParser.TEXT -> if (inSi) current.append(parser.text.orEmpty())
                    XmlPullParser.END_TAG -> {
                        if (parser.name.substringAfter(':') == "si") {
                            list += current.toString()
                            inSi = false
                        }
                    }
                }
                event = parser.next()
            }
        }
        return list
    }

    private fun parseXlsxSheet(xml: String, sharedStrings: List<String>): String {
        val out = StringBuilder()
        runCatching {
            val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
            val parser = factory.newPullParser().apply { setInput(StringReader(xml)) }
            val rowCells = mutableListOf<String>()
            var cellType = ""
            var inV = false
            var inInlineT = false
            val cellVal = StringBuilder()
            var rowCount = 0
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT && rowCount < 150 && out.length < MAX_EXTRACTED_CHARS) {
                when (event) {
                    XmlPullParser.START_TAG -> when (parser.name.substringAfter(':')) {
                        "row" -> rowCells.clear()
                        "c" -> {
                            cellType = parser.getAttributeValue(null, "t").orEmpty()
                            cellVal.clear()
                        }
                        "v" -> inV = true
                        "t" -> inInlineT = true
                    }
                    XmlPullParser.TEXT -> if (inV || inInlineT) cellVal.append(parser.text.orEmpty())
                    XmlPullParser.END_TAG -> when (parser.name.substringAfter(':')) {
                        "v" -> inV = false
                        "t" -> inInlineT = false
                        "c" -> {
                            val raw = cellVal.toString().trim()
                            val value = if (cellType == "s") {
                                raw.toIntOrNull()?.let { idx -> sharedStrings.getOrNull(idx) } ?: raw
                            } else raw
                            if (value.isNotEmpty() || rowCells.isNotEmpty()) rowCells += value
                        }
                        "row" -> {
                            if (rowCells.any { it.isNotBlank() }) {
                                out.appendLine(rowCells.joinToString(" | "))
                                rowCount++
                            }
                        }
                    }
                }
                event = parser.next()
            }
        }
        return out.toString().trim()
    }

    private fun extractPdfTextOperators(pdfBytes: ByteArray): String {
        val rawStr = String(pdfBytes, Charsets.ISO_8859_1)
        val out = StringBuilder()

        fun harvestBlock(content: String) {
            // Match (...) Tj
            Regex("\\(((?:\\\\.|[^\\\\)])*)\\)\\s*Tj").findAll(content).forEach { m ->
                val s = unescapePdfString(m.groupValues[1])
                if (s.isNotBlank()) out.append(s).append(' ')
            }
            // Match [(...) -20 (...)] TJ
            Regex("\\[(.*?)]\\s*TJ", setOf(RegexOption.DOT_MATCHES_ALL)).findAll(content).forEach { m ->
                Regex("\\(((?:\\\\.|[^\\\\)])*)\\)").findAll(m.groupValues[1]).forEach { part ->
                    val s = unescapePdfString(part.groupValues[1])
                    if (s.isNotBlank()) out.append(s)
                }
                out.append('\n')
            }
        }

        // First scan uncompressed text blocks
        harvestBlock(rawStr)

        // Then inflate FlateDecode streams safely (bounded) to read standard compressed PDFs
        val streamStartMarker = "stream"
        val endStreamMarker = "endstream"
        var pos = 0
        var inflatedCount = 0
        while (pos < rawStr.length && out.length < MAX_EXTRACTED_CHARS && inflatedCount < 40) {
            val sIdx = rawStr.indexOf(streamStartMarker, pos)
            if (sIdx < 0) break
            var dataStart = sIdx + streamStartMarker.length
            if (dataStart < pdfBytes.size && pdfBytes[dataStart] == '\r'.code.toByte()) dataStart++
            if (dataStart < pdfBytes.size && pdfBytes[dataStart] == '\n'.code.toByte()) dataStart++
            val eIdx = rawStr.indexOf(endStreamMarker, dataStart)
            if (eIdx < 0) break
            var dataEnd = eIdx
            while (dataEnd > dataStart && (pdfBytes[dataEnd - 1] == '\n'.code.toByte() || pdfBytes[dataEnd - 1] == '\r'.code.toByte())) {
                dataEnd--
            }
            val headerSlice = rawStr.substring((sIdx - 220).coerceAtLeast(0), sIdx)
            if (headerSlice.contains("FlateDecode") && dataEnd > dataStart && (dataEnd - dataStart) < 2 * 1024 * 1024) {
                inflatedCount++
                val inflated = tryInflate(pdfBytes, dataStart, dataEnd - dataStart, maxOut = 256 * 1024)
                if (inflated != null) {
                    val text = String(inflated, Charsets.ISO_8859_1)
                    if (text.contains("Tj") || text.contains("TJ")) harvestBlock(text)
                }
            }
            pos = eIdx + endStreamMarker.length
        }

        return out.toString()
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun tryInflate(src: ByteArray, offset: Int, len: Int, maxOut: Int): ByteArray? {
        return runCatching {
            val inflater = Inflater()
            inflater.setInput(src, offset, len)
            val baos = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (!inflater.finished() && baos.size() < maxOut) {
                val n = inflater.inflate(buf)
                if (n <= 0) break
                baos.write(buf, 0, n)
            }
            inflater.end()
            baos.toByteArray()
        }.getOrNull()
    }

    private fun unescapePdfString(s: String): String {
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                when (val n = s[i + 1]) {
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    '(', ')', '\\' -> sb.append(n)
                    else -> sb.append(n)
                }
                i += 2
            } else {
                sb.append(c)
                i++
            }
        }
        return sb.toString()
    }

    private fun detectMagicSignature(bytes: ByteArray): String? {
        if (bytes.size < 4) return null
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF
        val head = String(bytes, 0, minOf(bytes.size, 16), Charsets.ISO_8859_1)
        return when {
            head.startsWith("SQLite format 3") -> "SQLite Database"
            b0 == 0x7F && b1 == 'E'.code && b2 == 'L'.code && b3 == 'F'.code -> "Linux ELF Binary"
            b0 == 'M'.code && b1 == 'Z'.code -> "Windows PE / EXE / DLL"
            b0 == 0xD0 && b1 == 0xCF && b2 == 0x11 && b3 == 0xE0 -> "Legacy Microsoft Office (OLE2 DOC/XLS/PPT)"
            b0 == 0x1F && b1 == 0x8B -> "GZIP Compressed Archive"
            head.startsWith("7z") -> "7-Zip Archive"
            head.startsWith("Rar!") -> "RAR Archive"
            head.contains("ftyp") -> "MP4 / QuickTime / HEIC Media Container"
            b0 == 0x1A && b1 == 0x45 && b2 == 0xDF && b3 == 0xA3 -> "MKV / WebM Video Container"
            else -> null
        }
    }

    private fun extractPrintableStrings(bytes: ByteArray, maxChars: Int): String {
        val sb = StringBuilder()
        val cur = StringBuilder()
        val limit = minOf(bytes.size, 32 * 1024)
        for (i in 0 until limit) {
            val b = bytes[i].toInt() and 0xFF
            if (b in 0x20..0x7E) {
                cur.append(b.toChar())
            } else {
                if (cur.length >= 6) {
                    if (sb.isNotEmpty()) sb.append(" | ")
                    sb.append(cur)
                    if (sb.length >= maxChars) break
                }
                cur.clear()
            }
        }
        return sb.toString().take(maxChars)
    }

    private fun readStreamCapped(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (total < maxBytes) {
            val n = input.read(buf, 0, minOf(buf.size, maxBytes - total))
            if (n <= 0) break
            out.write(buf, 0, n)
            total += n
        }
        return out.toByteArray()
    }
}
