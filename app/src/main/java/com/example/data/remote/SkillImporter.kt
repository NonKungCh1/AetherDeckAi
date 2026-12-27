package com.example.data.remote

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

data class ImportedSkillDraft(
    val name: String,
    val description: String,
    val category: String,
    val instructions: String,
    val tagsCsv: String
)

class SkillImporter(private val context: Context) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    suspend fun importFromUri(uri: Uri): Result<List<ImportedSkillDraft>> = withContext(Dispatchers.IO) {
        runCatching {
            val cr = context.contentResolver
            var name = "skill.md"
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) name = c.getString(idx)?.takeIf { it.isNotBlank() } ?: name
                }
            }
            val mime = cr.getType(uri)?.lowercase().orEmpty()
            val lower = name.lowercase()
            if (lower.endsWith(".zip") || mime == "application/zip" || mime == "application/x-zip-compressed") {
                val input = cr.openInputStream(uri) ?: error("Cannot open ZIP file")
                input.use { parseZipSkills(it, "zip,imported") }
            } else {
                val bytes = cr.openInputStream(uri)?.use { readCapped(it, MAX_SINGLE_FILE_BYTES) }
                    ?: error("Cannot read file")
                val text = bytes.toString(Charsets.UTF_8).trim()
                if (text.isEmpty()) error("File is empty")
                if (lower.endsWith(".json")) {
                    parseJsonSkills(text, name.substringBeforeLast('.'), "json,imported")
                } else {
                    listOf(parseMarkdownSkill(text, name.substringBeforeLast('.'), "file,imported"))
                }
            }
        }
    }

    suspend fun importFromGithubUrl(rawUrl: String): Result<List<ImportedSkillDraft>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = rawUrl.trim()
            if (!McpClient.isSafeWebUrl(url)) error("URL must start with https:// or http://")
            val parsed = URI(url)
            val host = parsed.host?.lowercase().orEmpty()
            if (host != "github.com" && host != "www.github.com" && host != "raw.githubusercontent.com") {
                // Allow direct raw markdown/json/zip HTTPS URLs too
                return@runCatching fetchSingleRemoteUrl(url)
            }

            if (host == "raw.githubusercontent.com") {
                return@runCatching fetchSingleRemoteUrl(url)
            }

            val segments = parsed.path.trim('/').split('/').filter { it.isNotBlank() }
            if (segments.size < 2) error("Invalid GitHub URL (expected github.com/owner/repo)")
            val owner = segments[0]
            val repo = segments[1].removeSuffix(".git")

            when {
                // Direct file blob URL -> convert to raw.githubusercontent.com
                segments.size >= 4 && segments[2] == "blob" -> {
                    val branch = segments[3]
                    val filePath = segments.drop(4).joinToString("/")
                    val raw = "https://raw.githubusercontent.com/$owner/$repo/$branch/$filePath"
                    fetchSingleRemoteUrl(raw)
                }
                // Folder tree URL -> query GitHub Contents API for skill files
                segments.size >= 4 && segments[2] == "tree" -> {
                    val branch = segments[3]
                    val dirPath = segments.drop(4).joinToString("/")
                    fetchGithubDirectorySkills(owner, repo, branch, dirPath)
                }
                // Repo root URL -> check root / skills/ via GitHub API, fallback to README.md
                else -> {
                    val fromApi = runCatching {
                        val rootFiles = fetchGithubDirectorySkills(owner, repo, null, "")
                        if (rootFiles.isNotEmpty()) rootFiles else fetchGithubDirectorySkills(owner, repo, null, "skills")
                    }.getOrNull().orEmpty()
                    if (fromApi.isNotEmpty()) fromApi
                    else {
                        val fallbackZip = "https://codeload.github.com/$owner/$repo/zip/HEAD"
                        fetchZipFromUrl(fallbackZip, "github,zip,imported")
                    }
                }
            }
        }
    }

    private fun fetchSingleRemoteUrl(url: String): List<ImportedSkillDraft> {
        val lower = url.substringBefore('?').lowercase()
        if (lower.endsWith(".zip")) {
            return fetchZipFromUrl(url, "github,zip,imported")
        }
        val bytes = httpGetBytes(url, MAX_SINGLE_FILE_BYTES)
        val text = bytes.toString(Charsets.UTF_8).trim()
        if (text.isEmpty()) error("Remote file is empty")
        val fallbackName = url.substringBefore('?').substringAfterLast('/').substringBeforeLast('.')
        return if (lower.endsWith(".json")) {
            parseJsonSkills(text, fallbackName, "github,json,imported")
        } else {
            listOf(parseMarkdownSkill(text, fallbackName, "github,imported"))
        }
    }

    private fun fetchZipFromUrl(url: String, defaultTags: String): List<ImportedSkillDraft> {
        val req = Request.Builder()
            .url(url)
            .addHeader("Accept", "application/zip, application/octet-stream")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}: ${resp.message}")
            val body = resp.body?.byteStream() ?: error("Empty ZIP response")
            return parseZipSkills(body, defaultTags)
        }
    }

    private fun fetchGithubDirectorySkills(
        owner: String,
        repo: String,
        branch: String?,
        dirPath: String
    ): List<ImportedSkillDraft> {
        val cleanPath = dirPath.trim('/')
        val query = if (!branch.isNullOrBlank()) "?ref=$branch" else ""
        val apiUrl = if (cleanPath.isEmpty()) {
            "https://api.github.com/repos/$owner/$repo/contents$query"
        } else {
            "https://api.github.com/repos/$owner/$repo/contents/$cleanPath$query"
        }
        val json = httpGetBytes(apiUrl, MAX_SINGLE_FILE_BYTES).toString(Charsets.UTF_8)
        val trimmed = json.trim()
        if (trimmed.startsWith("{")) {
            val obj = JSONObject(trimmed)
            val dl = obj.optString("download_url")
            if (McpClient.isSafeWebUrl(dl)) return fetchSingleRemoteUrl(dl)
            return emptyList()
        }
        val arr = JSONArray(trimmed)
        val drafts = mutableListOf<ImportedSkillDraft>()
        val preferred = mutableListOf<JSONObject>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val type = item.optString("type")
            val name = item.optString("name").lowercase()
            if (type == "file" && isSkillFileName(name)) {
                preferred.add(item)
            }
        }
        // Prioritize SKILL.md first
        val sorted = preferred.sortedBy { obj ->
            val n = obj.optString("name").lowercase()
            when {
                n == "skill.md" -> 0
                n.endsWith(".json") -> 1
                n.endsWith(".md") && n != "readme.md" -> 2
                else -> 3
            }
        }
        for (item in sorted.take(10)) {
            val dl = item.optString("download_url")
            if (!McpClient.isSafeWebUrl(dl)) continue
            runCatching {
                drafts.addAll(fetchSingleRemoteUrl(dl))
            }
        }
        return drafts
    }

    private fun parseZipSkills(inputStream: InputStream, defaultTags: String): List<ImportedSkillDraft> {
        val drafts = mutableListOf<ImportedSkillDraft>()
        var totalBytesRead = 0
        var entriesVisited = 0

        ZipInputStream(inputStream).use { zis ->
            while (entriesVisited < MAX_ZIP_ENTRIES && totalBytesRead < MAX_ZIP_TOTAL_BYTES && drafts.size < MAX_IMPORTED_SKILLS) {
                val entry = zis.nextEntry ?: break
                entriesVisited++
                val entryName = entry.name.replace('\\', '/')
                // Zip-slip and metadata guards
                if (entry.isDirectory || entryName.contains("..") || entryName.startsWith("/") || entryName.contains("__MACOSX")) {
                    zis.closeEntry()
                    continue
                }
                val fileName = entryName.substringAfterLast('/')
                if (!isSkillFileName(fileName.lowercase())) {
                    zis.closeEntry()
                    continue
                }
                val bytes = readCapped(zis, minOf(MAX_SINGLE_FILE_BYTES, MAX_ZIP_TOTAL_BYTES - totalBytesRead))
                totalBytesRead += bytes.size
                val text = bytes.toString(Charsets.UTF_8).trim()
                if (text.isNotEmpty()) {
                    val baseName = fileName.substringBeforeLast('.')
                        .let { if (it.equals("SKILL", true) || it.equals("README", true)) entryName.substringBeforeLast('/').substringAfterLast('/').ifBlank { it } else it }
                    if (fileName.lowercase().endsWith(".json")) {
                        runCatching { drafts.addAll(parseJsonSkills(text, baseName, defaultTags)) }
                    } else {
                        drafts.add(parseMarkdownSkill(text, baseName, defaultTags))
                    }
                }
                zis.closeEntry()
            }
        }
        if (drafts.isEmpty()) error("No skill files (.md, .txt, .json) found in ZIP")
        return drafts
    }

    private fun parseJsonSkills(jsonText: String, fallbackName: String, tags: String): List<ImportedSkillDraft> {
        val trimmed = jsonText.trim()
        return if (trimmed.startsWith("[")) {
            val arr = JSONArray(trimmed)
            (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.let { jsonObjToDraft(it, "$fallbackName ${i + 1}", tags) }
            }
        } else {
            val obj = JSONObject(trimmed)
            val nested = obj.optJSONArray("skills")
            if (nested != null && nested.length() > 0) {
                (0 until nested.length()).mapNotNull { i ->
                    nested.optJSONObject(i)?.let { jsonObjToDraft(it, "$fallbackName ${i + 1}", tags) }
                }
            } else {
                listOf(jsonObjToDraft(obj, fallbackName, tags))
            }
        }.filter { it.instructions.isNotBlank() }
    }

    private fun jsonObjToDraft(obj: JSONObject, fallbackName: String, defaultTags: String): ImportedSkillDraft {
        val name = obj.optString("name").ifBlank { obj.optString("title") }.ifBlank { fallbackName }
        val desc = obj.optString("description").take(300)
        val cat = obj.optString("category").ifBlank { "Imported" }
        val instructions = obj.optString("systemInstructions")
            .ifBlank { obj.optString("instructions") }
            .ifBlank { obj.optString("prompt") }
            .ifBlank { obj.optString("content") }
            .take(8000)
        val tags = when {
            obj.has("tags") && obj.optJSONArray("tags") != null -> {
                val arr = obj.optJSONArray("tags")!!
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { t -> t.isNotBlank() } }.joinToString(",")
            }
            obj.optString("tagsCsv").isNotBlank() -> obj.optString("tagsCsv")
            else -> defaultTags
        }
        return ImportedSkillDraft(
            name = name.take(100),
            description = desc,
            category = cat.take(50),
            instructions = instructions,
            tagsCsv = tags
        )
    }

    private fun parseMarkdownSkill(markdown: String, fallbackName: String, defaultTags: String): ImportedSkillDraft {
        var body = markdown.trim()
        var frontName = ""
        var frontDesc = ""
        var frontCat = "Imported"
        var frontTags = defaultTags

        // Support YAML frontmatter (--- ... ---) common in GitHub SKILL.md repos
        if (body.startsWith("---")) {
            val endIdx = body.indexOf("\n---", startIndex = 3)
            if (endIdx > 3) {
                val front = body.substring(3, endIdx)
                body = body.substring(endIdx + 4).trim()
                front.lines().forEach { line ->
                    val k = line.substringBefore(':').trim().lowercase()
                    val v = line.substringAfter(':', "").trim().trim('"', '\'')
                    when (k) {
                        "name", "title" -> if (v.isNotBlank()) frontName = v
                        "description", "desc" -> if (v.isNotBlank()) frontDesc = v
                        "category" -> if (v.isNotBlank()) frontCat = v
                        "tags" -> if (v.isNotBlank()) frontTags = v.trim('[', ']')
                    }
                }
            }
        }
        val lines = body.lines()
        val firstHeading = lines.firstOrNull { it.trim().startsWith("#") }
            ?.trimStart('#', ' ')?.trim().orEmpty()
        val name = frontName.ifBlank { firstHeading }.ifBlank { fallbackName }.ifBlank { "Imported Skill" }
        val desc = frontDesc.ifBlank {
            lines.firstOrNull { it.isNotBlank() && !it.trim().startsWith("#") }?.take(160).orEmpty()
        }
        return ImportedSkillDraft(
            name = name.take(100),
            description = desc.take(500),
            category = frontCat.take(50),
            instructions = body.take(8000),
            tagsCsv = frontTags
        )
    }

    private fun httpGetBytes(url: String, maxBytes: Int): ByteArray {
        val req = Request.Builder()
            .url(url)
            .addHeader("Accept", "application/vnd.github+json, text/plain, */*")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}: ${resp.message}")
            val stream = resp.body?.byteStream() ?: error("Empty response")
            return readCapped(stream, maxBytes)
        }
    }

    private fun readCapped(input: InputStream, maxBytes: Int): ByteArray {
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

    private fun isSkillFileName(lowerName: String): Boolean =
        lowerName.endsWith(".md") ||
            lowerName.endsWith(".markdown") ||
            lowerName.endsWith(".txt") ||
            lowerName.endsWith(".json") ||
            lowerName.endsWith(".yaml") ||
            lowerName.endsWith(".yml")

    companion object {
        private const val MAX_SINGLE_FILE_BYTES = 512 * 1024 // 512 KB
        private const val MAX_ZIP_TOTAL_BYTES = 2 * 1024 * 1024 // 2 MB
        private const val MAX_ZIP_ENTRIES = 60
        private const val MAX_IMPORTED_SKILLS = 15
    }
}
