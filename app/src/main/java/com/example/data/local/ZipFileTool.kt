package com.example.data.local

import android.content.Context
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ZipOperationResult(
    val archivePath: String,
    val targetPath: String,
    val entryCount: Int,
    val totalBytes: Long,
    val entries: List<String>
)

/**
 * Safe on-device ZIP archive creator and extractor with Zip Slip and zip-bomb protections.
 * Strictly scoped inside app-managed workspace directories (filesDir / cacheDir / externalFilesDir).
 */
class ZipFileTool(private val context: Context) {

    companion object {
        const val MAX_ENTRIES = 2000
        const val MAX_TOTAL_BYTES = 250L * 1024L * 1024L // 250 MB safety limit
        private const val BUFFER_SIZE = 8192
    }

    private val workspaceRoot: File
        get() = File(context.filesDir, "ai_workspace").apply { mkdirs() }

    private fun allowedRoots(): List<File> = buildList {
        add(workspaceRoot.canonicalFile)
        add(context.filesDir.canonicalFile)
        add(context.cacheDir.canonicalFile)
        context.getExternalFilesDir(null)?.canonicalFile?.let { add(it) }
    }

    fun resolveScopedPath(rawPath: String): File {
        val trimmed = rawPath.trim().replace('\\', '/')
        if (trimmed.isBlank()) throw IllegalArgumentException("Path must not be empty")
        if (trimmed.contains('\u0000')) throw IllegalArgumentException("Invalid path")
        val candidate = if (trimmed.startsWith("/")) {
            File(trimmed)
        } else {
            File(workspaceRoot, trimmed)
        }.canonicalFile

        val allowed = allowedRoots().any { root ->
            candidate.path == root.path || candidate.path.startsWith(root.path + File.separator)
        }
        if (!allowed) {
            throw SecurityException("Path escapes allowed AetherDeckAi workspace: $rawPath")
        }
        return candidate
    }

    fun compress(sourcePaths: List<String>, outputZipPath: String): ZipOperationResult {
        if (sourcePaths.isEmpty()) throw IllegalArgumentException("No source paths provided")
        val outFile = resolveScopedPath(
            if (outputZipPath.endsWith(".zip", ignoreCase = true)) outputZipPath else "$outputZipPath.zip"
        )
        outFile.parentFile?.mkdirs()

        var entryCount = 0
        var totalBytes = 0L
        val recordedEntries = mutableListOf<String>()

        ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
            val buffer = ByteArray(BUFFER_SIZE)
            for (rawSrc in sourcePaths) {
                val src = resolveScopedPath(rawSrc)
                if (!src.exists()) throw IllegalArgumentException("Source not found: $rawSrc")
                val baseDir = src.parentFile ?: workspaceRoot
                val files = if (src.isDirectory) {
                    src.walkTopDown().filter { it.isFile }.toList()
                } else {
                    listOf(src)
                }
                for (file in files) {
                    val canonicalFile = file.canonicalFile
                    if (canonicalFile == outFile.canonicalFile) continue
                    entryCount++
                    if (entryCount > MAX_ENTRIES) {
                        throw IllegalStateException("Archive exceeds max entry limit ($MAX_ENTRIES)")
                    }
                    totalBytes += canonicalFile.length()
                    if (totalBytes > MAX_TOTAL_BYTES) {
                        throw IllegalStateException("Archive input exceeds ${MAX_TOTAL_BYTES / (1024 * 1024)} MB limit")
                    }
                    val entryName = canonicalFile.relativeTo(baseDir).path.replace(File.separatorChar, '/')
                    zos.putNextEntry(ZipEntry(entryName))
                    BufferedInputStream(FileInputStream(canonicalFile)).use { bis ->
                        var read: Int
                        while (bis.read(buffer).also { read = it } != -1) {
                            zos.write(buffer, 0, read)
                        }
                    }
                    zos.closeEntry()
                    if (recordedEntries.size < 100) recordedEntries.add(entryName)
                }
            }
        }

        return ZipOperationResult(
            archivePath = outFile.relativeToOrSelf(workspaceRoot).path.ifBlank { outFile.name },
            targetPath = outFile.absolutePath,
            entryCount = entryCount,
            totalBytes = totalBytes,
            entries = recordedEntries
        )
    }

    fun extract(zipPath: String, destinationDir: String): ZipOperationResult {
        val zipFile = resolveScopedPath(zipPath)
        if (!zipFile.exists() || !zipFile.isFile) {
            throw IllegalArgumentException("ZIP file not found: $zipPath")
        }
        val destRoot = resolveScopedPath(destinationDir)
        destRoot.mkdirs()
        val destRootPath = destRoot.canonicalPath + File.separator

        var entryCount = 0
        var totalBytes = 0L
        val extracted = mutableListOf<String>()
        val buffer = ByteArray(BUFFER_SIZE)

        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val rawName = entry.name.replace('\\', '/')
                if (rawName.contains('\u0000') || rawName.startsWith("/") || rawName.split('/').any { it == ".." }) {
                    throw SecurityException("Zip Slip blocked: $rawName")
                }
                val outTarget = File(destRoot, rawName).canonicalFile
                if (outTarget.canonicalPath != destRoot.canonicalPath && !outTarget.canonicalPath.startsWith(destRootPath)) {
                    throw SecurityException("Zip Slip blocked (escapes destination): $rawName")
                }

                entryCount++
                if (entryCount > MAX_ENTRIES) {
                    throw IllegalStateException("ZIP exceeds max entry limit ($MAX_ENTRIES)")
                }

                if (entry.isDirectory) {
                    outTarget.mkdirs()
                } else {
                    outTarget.parentFile?.mkdirs()
                    BufferedOutputStream(FileOutputStream(outTarget)).use { bos ->
                        var read: Int
                        while (zis.read(buffer).also { read = it } != -1) {
                            totalBytes += read
                            if (totalBytes > MAX_TOTAL_BYTES) {
                                outTarget.delete()
                                throw IllegalStateException("ZIP extraction exceeds ${MAX_TOTAL_BYTES / (1024 * 1024)} MB limit")
                            }
                            bos.write(buffer, 0, read)
                        }
                    }
                    if (extracted.size < 100) extracted.add(rawName)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        return ZipOperationResult(
            archivePath = zipFile.relativeToOrSelf(workspaceRoot).path.ifBlank { zipFile.name },
            targetPath = destRoot.absolutePath,
            entryCount = extracted.size,
            totalBytes = totalBytes,
            entries = extracted
        )
    }

    fun listWorkspaceFiles(subDir: String = ""): List<String> {
        val dir = if (subDir.isBlank()) workspaceRoot else resolveScopedPath(subDir)
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles()
            ?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
            ?.take(200)
            ?.map { f ->
                val rel = f.relativeToOrSelf(workspaceRoot).path.replace(File.separatorChar, '/')
                if (f.isDirectory) "$rel/" else "$rel (${f.length()} B)"
            }
            ?: emptyList()
    }
}
