package com.example.data.local

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipInputStream

enum class AttachmentKind { IMAGE, AUDIO, TEXT, PDF, BINARY }

data class ChatAttachment(
    val id: String = "att_${UUID.randomUUID().toString().replace("-", "").take(10)}",
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val kind: AttachmentKind,
    val base64Data: String? = null,
    val textContent: String? = null,
    val renderedPageImagesBase64: List<String> = emptyList(),
    val fromAuthorizedFolder: Boolean = false
)

data class FolderFileEntry(
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long
)

class AttachmentManager(private val context: Context) {

    fun takePersistableTreePermission(treeUri: Uri): Boolean {
        return runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            true
        }.getOrDefault(false)
    }

    fun releaseTreePermission(treeUriString: String) {
        if (treeUriString.isBlank()) return
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                Uri.parse(treeUriString),
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            false
        }
    }

    fun getFolderDisplayName(treeUriString: String): String {
        if (hasAllFilesAccess() && treeUriString.isBlank()) return "ทั้งเครื่อง (/storage/emulated/0)"
        if (treeUriString.isBlank()) return ""
        return runCatching {
            val uri = Uri.parse(treeUriString)
            val docId = DocumentsContract.getTreeDocumentId(uri)
            val lastPart = docId.substringAfterLast(':').substringAfterLast('/')
            lastPart.ifBlank { docId }
        }.getOrDefault("Folder")
    }

    private fun listAllDeviceFiles(maxFiles: Int = 120): List<FolderFileEntry> {
        if (!hasAllFilesAccess()) return emptyList()
        val root = runCatching { Environment.getExternalStorageDirectory() }.getOrNull() ?: return emptyList()
        val skipDirs = setOf("Android", ".thumbnails", ".cache", ".git", "node_modules", "build", ".gradle")
        val results = mutableListOf<FolderFileEntry>()
        val queue = ArrayDeque<Pair<File, Int>>()
        queue.add(root to 0)
        while (queue.isNotEmpty() && results.size < maxFiles) {
            val (dir, depth) = queue.removeFirst()
            if (depth > 3) continue
            val children = runCatching { dir.listFiles() }.getOrNull() ?: continue
            for (child in children) {
                if (results.size >= maxFiles) break
                val name = child.name
                if (name.startsWith(".")) continue
                if (child.isDirectory) {
                    if (name !in skipDirs && depth < 3) queue.add(child to (depth + 1))
                } else if (child.isFile && child.canRead()) {
                    val mime = guessMimeFromName(name)
                    results.add(
                        FolderFileEntry(
                            uriString = Uri.fromFile(child).toString(),
                            displayName = name,
                            mimeType = mime,
                            sizeBytes = child.length()
                        )
                    )
                }
            }
        }
        return results
    }

    suspend fun loadAttachment(
        uri: Uri,
        fromAuthorizedFolder: Boolean = false
    ): Result<ChatAttachment> = withContext(Dispatchers.IO) {
        runCatching {
            val cr = context.contentResolver
            var name = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')?.takeIf { it.isNotBlank() } ?: "file"
            var size = 0L
            runCatching {
                cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) name = c.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: name
                        if (sizeIdx >= 0 && !c.isNull(sizeIdx)) size = c.getLong(sizeIdx)
                    }
                }
            }
            val rawMime = runCatching { cr.getType(uri)?.trim().orEmpty() }.getOrDefault("")
            val mime = rawMime.ifBlank { guessMimeFromName(name) }
            val kind = classifyKind(mime, name)

            when (kind) {
                AttachmentKind.IMAGE -> {
                    val encoded = encodeImageBase64(uri)
                    ChatAttachment(
                        uriString = uri.toString(),
                        displayName = name,
                        mimeType = "image/jpeg",
                        sizeBytes = if (size > 0) size else (encoded?.length?.toLong() ?: 0L) * 3 / 4,
                        kind = kind,
                        base64Data = encoded,
                        fromAuthorizedFolder = fromAuthorizedFolder
                    )
                }
                AttachmentKind.AUDIO -> {
                    val bytes = readCappedBytes(uri, MAX_AUDIO_BYTES)
                    val encoded = if (bytes.isNotEmpty()) {
                        Base64.encodeToString(bytes, Base64.NO_WRAP)
                    } else null
                    ChatAttachment(
                        uriString = uri.toString(),
                        displayName = name,
                        mimeType = if (mime.startsWith("audio/")) mime else "audio/mpeg",
                        sizeBytes = if (size > 0) size else bytes.size.toLong(),
                        kind = kind,
                        base64Data = encoded,
                        fromAuthorizedFolder = fromAuthorizedFolder
                    )
                }
                AttachmentKind.PDF -> {
                    val bytes = readCappedBytes(uri, MAX_PDF_BYTES)
                    val encoded = if (bytes.isNotEmpty()) {
                        Base64.encodeToString(bytes, Base64.NO_WRAP)
                    } else null
                    val extracted = UniversalFileExtractor.extractPdfInfo(context, uri, bytes)
                    ChatAttachment(
                        uriString = uri.toString(),
                        displayName = name,
                        mimeType = "application/pdf",
                        sizeBytes = if (size > 0) size else bytes.size.toLong(),
                        kind = kind,
                        base64Data = encoded,
                        textContent = extracted.text,
                        renderedPageImagesBase64 = extracted.renderedPageImagesBase64,
                        fromAuthorizedFolder = fromAuthorizedFolder
                    )
                }
                AttachmentKind.TEXT -> {
                    val bytes = readCappedBytes(uri, MAX_TEXT_BYTES)
                    val text = UniversalFileExtractor.decodeIfLikelyText(bytes)
                        ?: bytes.toString(Charsets.UTF_8).take(MAX_TEXT_CHARS)
                    ChatAttachment(
                        uriString = uri.toString(),
                        displayName = name,
                        mimeType = mime,
                        sizeBytes = if (size > 0) size else bytes.size.toLong(),
                        kind = kind,
                        textContent = text,
                        fromAuthorizedFolder = fromAuthorizedFolder
                    )
                }
                AttachmentKind.BINARY -> {
                    val structured = UniversalFileExtractor.extractOfficeOrArchive(context, uri, name, mime)
                    if (structured != null) {
                        ChatAttachment(
                            uriString = uri.toString(),
                            displayName = name,
                            mimeType = mime,
                            sizeBytes = size,
                            kind = if (structured.treatAsText) AttachmentKind.TEXT else AttachmentKind.BINARY,
                            textContent = structured.text,
                            fromAuthorizedFolder = fromAuthorizedFolder
                        )
                    } else {
                        val bytes = readCappedBytes(uri, MAX_TEXT_BYTES)
                        val asText = UniversalFileExtractor.decodeIfLikelyText(bytes)
                        if (asText != null && asText.isNotBlank()) {
                            ChatAttachment(
                                uriString = uri.toString(),
                                displayName = name,
                                mimeType = "text/plain",
                                sizeBytes = if (size > 0) size else bytes.size.toLong(),
                                kind = AttachmentKind.TEXT,
                                textContent = asText,
                                fromAuthorizedFolder = fromAuthorizedFolder
                            )
                        } else {
                            val fallbackSummary = UniversalFileExtractor.inspectBinaryFallback(
                                bytes = bytes,
                                name = name,
                                mime = mime,
                                sizeBytes = if (size > 0) size else bytes.size.toLong()
                            )
                            ChatAttachment(
                                uriString = uri.toString(),
                                displayName = name,
                                mimeType = mime,
                                sizeBytes = if (size > 0) size else bytes.size.toLong(),
                                kind = AttachmentKind.BINARY,
                                textContent = fallbackSummary,
                                fromAuthorizedFolder = fromAuthorizedFolder
                            )
                        }
                    }
                }
            }
        }
    }

    suspend fun listAuthorizedFolderFiles(
        treeUriString: String,
        maxFiles: Int = 100
    ): List<FolderFileEntry> = withContext(Dispatchers.IO) {
        if (treeUriString.isBlank()) return@withContext emptyList()
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return@withContext emptyList()
        val results = mutableListOf<FolderFileEntry>()
        runCatching {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            scanDirectory(treeUri, rootDocId, depth = 0, maxDepth = 3, maxFiles = maxFiles, out = results)
        }
        results
    }

    private fun scanDirectory(
        treeUri: Uri,
        parentDocId: String,
        depth: Int,
        maxDepth: Int,
        maxFiles: Int,
        out: MutableList<FolderFileEntry>
    ) {
        if (depth > maxDepth || out.size >= maxFiles) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { c ->
                while (c.moveToNext() && out.size < maxFiles) {
                    val docId = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    val mime = c.getString(2) ?: "application/octet-stream"
                    val size = if (!c.isNull(3)) c.getLong(3) else 0L
                    if (name.startsWith(".")) continue
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        scanDirectory(treeUri, docId, depth + 1, maxDepth, maxFiles, out)
                    } else {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        out.add(
                            FolderFileEntry(
                                uriString = docUri.toString(),
                                displayName = name,
                                mimeType = mime,
                                sizeBytes = size
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun findMatchingFolderContext(
        treeUriString: String,
        userPrompt: String
    ): Pair<List<FolderFileEntry>, List<ChatAttachment>> = withContext(Dispatchers.IO) {
        val entries = when {
            hasAllFilesAccess() -> listAllDeviceFiles(maxFiles = 120)
            treeUriString.isNotBlank() -> listAuthorizedFolderFiles(treeUriString, maxFiles = 100)
            else -> return@withContext emptyList<FolderFileEntry>() to emptyList()
        }
        if (entries.isEmpty()) return@withContext entries to emptyList()

        val lowerPrompt = userPrompt.lowercase()
        val directMatches = entries.filter { entry ->
            val fname = entry.displayName.lowercase()
            val stem = fname.substringBeforeLast('.')
            (fname.length >= 2 && lowerPrompt.contains(fname)) ||
                (stem.length >= 3 && lowerPrompt.contains(stem))
        }

        val broadReadKeywords = listOf(
            "อ่านไฟล์", "ดูไฟล์", "ไฟล์ทั้งหมด", "ในโฟลเดอร์", "ไฟล์ด้านใน", "สรุปไฟล์", "วิเคราะห์ไฟล์",
            "โค้ด", "โปรเจกต์", "เว็บไซต์", "เว็บ", "html", "css", "js",
            "read file", "read all", "inspect", "folder", "project", "summarize", "analyze", "code", "website"
        )
        val wantsGeneralRead = broadReadKeywords.any { lowerPrompt.contains(it) }

        val targets = if (directMatches.isNotEmpty()) {
            directMatches.take(6)
        } else if (wantsGeneralRead) {
            entries.filter { entry ->
                val effectiveMime = entry.mimeType.ifBlank { guessMimeFromName(entry.displayName) }
                val kind = classifyKind(effectiveMime, entry.displayName)
                val ext = entry.displayName.substringAfterLast('.', "").lowercase()
                kind == AttachmentKind.TEXT ||
                    kind == AttachmentKind.PDF ||
                    ext in setOf("zip", "docx", "docm", "xlsx", "xlsm", "pptx", "pptm", "odt", "ods", "odp", "epub", "rtf")
            }.sortedBy { it.sizeBytes.takeIf { s -> s > 0 } ?: Long.MAX_VALUE }
                .take(6)
        } else {
            emptyList()
        }

        val loaded = targets.mapNotNull { entry ->
            loadAttachment(Uri.parse(entry.uriString), fromAuthorizedFolder = true).getOrNull()
        }
        entries to loaded
    }

    private fun readCappedBytes(uri: Uri, maxBytes: Int): ByteArray {
        return context.contentResolver.openInputStream(uri)?.use { input ->
            readStreamCapped(input, maxBytes)
        } ?: ByteArray(0)
    }

    private fun readStreamCapped(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (total < maxBytes) {
            val read = input.read(buf, 0, minOf(buf.size, maxBytes - total))
            if (read <= 0) break
            out.write(buf, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    private fun encodeImageBase64(uri: Uri): String? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sampleSize = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > MAX_IMAGE_DIM) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null
            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, baos)
            bitmap.recycle()
            Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        }.getOrNull()
    }

    private fun summarizeZipEntries(uri: Uri): String? {
        return runCatching {
            val names = mutableListOf<String>()
            val snippets = mutableListOf<String>()
            var totalSnippetChars = 0
            context.contentResolver.openInputStream(uri)?.use { raw ->
                ZipInputStream(raw).use { zis ->
                    while (names.size < 60) {
                        val entry = zis.nextEntry ?: break
                        if (!entry.isDirectory && !entry.name.startsWith("__MACOSX")) {
                            names.add(entry.name)
                            val kind = classifyKind(guessMimeFromName(entry.name), entry.name)
                            if (kind == AttachmentKind.TEXT && snippets.size < 6 && totalSnippetChars < 12_000) {
                                val bytes = readStreamCapped(zis, 4096)
                                val text = bytes.toString(Charsets.UTF_8).trim().take(2000)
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
                appendLine("ZIP archive contents (${names.size} files):")
                names.forEach { appendLine("- $it") }
                if (snippets.isNotEmpty()) {
                    appendLine("\nReadable file excerpts inside ZIP:")
                    append(snippets.joinToString("\n\n"))
                }
            }
        }.getOrNull()
    }

    companion object {
        private const val MAX_IMAGE_DIM = 1280
        private const val MAX_AUDIO_BYTES = 8 * 1024 * 1024 // 8 MB
        private const val MAX_PDF_BYTES = 8 * 1024 * 1024   // 8 MB
        private const val MAX_TEXT_BYTES = 128 * 1024       // 128 KB
        private const val MAX_TEXT_CHARS = 30_000

        fun formatSize(bytes: Long): String = when {
            bytes <= 0 -> ""
            bytes < 1024 -> "${bytes} B"
            bytes < 1024 * 1024 -> "${bytes / 1024} KB"
            else -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
        }

        fun guessMimeFromName(name: String): String {
            val ext = name.substringAfterLast('.', "").lowercase()
            return when (ext) {
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                "mp3" -> "audio/mpeg"
                "wav" -> "audio/wav"
                "m4a" -> "audio/mp4"
                "ogg" -> "audio/ogg"
                "flac" -> "audio/flac"
                "aac" -> "audio/aac"
                "pdf" -> "application/pdf"
                "md", "markdown" -> "text/markdown"
                "txt", "log" -> "text/plain"
                "json" -> "application/json"
                "csv" -> "text/csv"
                "html", "htm" -> "text/html"
                "xml" -> "application/xml"
                "yaml", "yml" -> "application/yaml"
                "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                "odt" -> "application/vnd.oasis.opendocument.text"
                "ods" -> "application/vnd.oasis.opendocument.spreadsheet"
                "odp" -> "application/vnd.oasis.opendocument.presentation"
                "epub" -> "application/epub+zip"
                "rtf" -> "application/rtf"
                "svg" -> "image/svg+xml"
                "heic" -> "image/heic"
                "heif" -> "image/heif"
                "zip", "jar", "apk", "aar", "whl" -> "application/zip"
                "kt", "java", "py", "js", "ts", "tsx", "jsx", "rs", "go", "c", "cpp", "h", "sh", "sql", "css",
                "scss", "sass", "less", "vue", "svelte", "astro", "dart", "swift", "scala", "lua", "r",
                "tex", "bat", "ps1", "graphql", "proto", "tf", "hcl", "zig", "nim", "tsv", "jsonl", "ndjson" -> "text/plain"
                else -> "application/octet-stream"
            }
        }

        fun classifyKind(mime: String, name: String): AttachmentKind {
            val m = mime.lowercase()
            val lowerName = name.lowercase()
            val ext = lowerName.substringAfterLast('.', "")
            val textExts = setOf(
                "txt", "md", "markdown", "json", "jsonl", "ndjson", "csv", "tsv", "html", "htm", "xhtml", "svg",
                "xml", "yaml", "yml", "log", "ini", "cfg", "conf", "toml", "env", "properties", "gradle", "kts",
                "kt", "java", "py", "js", "mjs", "cjs", "ts", "tsx", "jsx", "rs", "go", "c", "cpp", "cc", "h", "hpp",
                "cs", "php", "rb", "sh", "bash", "zsh", "fish", "bat", "cmd", "ps1", "sql", "css", "scss", "sass",
                "less", "vue", "svelte", "astro", "dart", "swift", "scala", "lua", "r", "tex", "graphql", "gql",
                "proto", "tf", "hcl", "zig", "nim", "cmake", "lock", "gitignore", "dockerfile", "editorconfig"
            )
            val specialTextNames = setOf("makefile", "dockerfile", "readme", "license", "changelog", "jenkinsfile", "procfile")
            return when {
                ext == "svg" || m == "image/svg+xml" -> AttachmentKind.TEXT
                m.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif") -> AttachmentKind.IMAGE
                m.startsWith("audio/") || ext in setOf("mp3", "wav", "m4a", "ogg", "flac", "aac", "opus", "amr") -> AttachmentKind.AUDIO
                m == "application/pdf" || ext == "pdf" -> AttachmentKind.PDF
                m.startsWith("text/") ||
                    m in setOf("application/json", "application/xml", "application/yaml", "application/javascript", "application/x-yaml", "application/toml", "application/sql") ||
                    ext in textExts ||
                    lowerName in specialTextNames -> AttachmentKind.TEXT
                else -> AttachmentKind.BINARY
            }
        }
    }
}
