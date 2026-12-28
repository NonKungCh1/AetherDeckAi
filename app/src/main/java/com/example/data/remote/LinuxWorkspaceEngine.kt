package com.example.data.remote

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class VirtualFile(
    val path: String,
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val name: String get() = path.substringAfterLast('/')
    val isPreviewableHtml: Boolean
        get() = name.endsWith(".html", true) || name.endsWith(".htm", true) || name.endsWith(".svg", true)
}

data class CommandExecutionResult(
    val output: String,
    val isError: Boolean,
    val previewHtml: String? = null,
    val openBrowserUrl: String? = null
)

class LinuxWorkspaceEngine(private val context: Context? = null) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private val workspaceRootDir: File? = context?.let { ctx ->
        File(ctx.filesDir, "workspace").apply { mkdirs() }
    }

    private val _files = MutableStateFlow<List<VirtualFile>>(emptyList())
    val files: StateFlow<List<VirtualFile>> = _files.asStateFlow()

    private val _previewHtml = MutableStateFlow<String?>(SAMPLE_DASHBOARD_HTML)
    val previewHtml: StateFlow<String?> = _previewHtml.asStateFlow()

    private val _requestedBrowserUrl = MutableStateFlow<String?>(null)
    val requestedBrowserUrl: StateFlow<String?> = _requestedBrowserUrl.asStateFlow()

    fun consumeBrowserUrl() {
        _requestedBrowserUrl.value = null
    }

    init {
        val loaded = loadFilesFromDisk()
        if (loaded.isNotEmpty()) {
            _files.value = loaded
            loaded.firstOrNull { it.isPreviewableHtml }?.let { _previewHtml.value = it.content }
        } else {
            val defaults = listOf(
                VirtualFile(
                    path = "/workspace/README.md",
                    content = "# AetherDeckAi Linux Workspace\nCreated by NonKungCh\n\nPersistent local workspace stored safely inside the app sandbox.\nAI models can read and save code/website files here, and you can connect a remote Linux Mint PC for full OS shell access."
                ),
                VirtualFile(
                    path = "/workspace/demo.html",
                    content = SAMPLE_DASHBOARD_HTML
                )
            )
            defaults.forEach { writeFileToDisk(it.path, it.content) }
            _files.value = defaults.sortedBy { it.path }
        }
    }

    private fun normalizeWorkspacePath(rawPath: String): String? {
        val stripped = rawPath.trim().replace('\\', '/')
        if (stripped.isEmpty()) return null
        val relative = when {
            stripped == "/workspace" || stripped == "/workspace/" -> return null
            stripped.startsWith("/workspace/") -> stripped.removePrefix("/workspace/")
            stripped.startsWith("/") -> stripped.removePrefix("/")
            stripped.startsWith("./") -> stripped.removePrefix("./")
            else -> stripped
        }.trimStart('/')
        if (relative.isEmpty()) return null
        val segments = relative.split('/').filter { it.isNotEmpty() && it != "." }
        if (segments.isEmpty() || segments.any { it == ".." }) return null
        return "/workspace/${segments.joinToString("/")}"
    }

    private fun resolveSafeDiskFile(workspacePath: String): File? {
        val root = workspaceRootDir ?: return null
        val normalized = normalizeWorkspacePath(workspacePath) ?: return null
        val relative = normalized.removePrefix("/workspace/")
        return runCatching {
            val rootCanonical = root.canonicalPath
            val candidate = File(root, relative)
            val candidateCanonical = candidate.canonicalPath
            if (candidateCanonical.startsWith(rootCanonical + File.separator)) candidate else null
        }.getOrNull()
    }

    private fun writeFileToDisk(workspacePath: String, content: String) {
        val target = resolveSafeDiskFile(workspacePath) ?: return
        runCatching {
            target.parentFile?.mkdirs()
            target.writeText(content, Charsets.UTF_8)
        }
    }

    private fun deleteFileFromDisk(workspacePath: String): Boolean {
        val target = resolveSafeDiskFile(workspacePath) ?: return false
        return runCatching { target.exists() && target.delete() }.getOrDefault(false)
    }

    private fun loadFilesFromDisk(): List<VirtualFile> {
        val root = workspaceRootDir ?: return emptyList()
        if (!root.exists()) return emptyList()
        return runCatching {
            val rootCanonical = root.canonicalPath
            root.walkTopDown()
                .maxDepth(4)
                .filter { it.isFile && it.length() <= MAX_PERSISTED_READ_BYTES }
                .take(MAX_WORKSPACE_FILES)
                .mapNotNull { file ->
                    val canonical = runCatching { file.canonicalPath }.getOrNull() ?: return@mapNotNull null
                    if (!canonical.startsWith(rootCanonical + File.separator)) return@mapNotNull null
                    val rel = canonical.removePrefix(rootCanonical + File.separator).replace(File.separatorChar, '/')
                    val content = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return@mapNotNull null
                    VirtualFile(
                        path = "/workspace/$rel",
                        content = content,
                        updatedAt = file.lastModified()
                    )
                }
                .sortedBy { it.path }
                .toList()
        }.getOrDefault(emptyList())
    }

    fun refreshFromDisk() {
        if (workspaceRootDir != null) {
            _files.value = loadFilesFromDisk()
        }
    }

    fun setPreviewHtml(html: String, filename: String = "/workspace/ai_preview.html") {
        upsertFile(filename, html)
        _previewHtml.value = html
    }

    fun upsertFile(path: String, content: String) {
        val normalized = normalizeWorkspacePath(path) ?: return
        writeFileToDisk(normalized, content)
        val current = _files.value.toMutableList()
        val idx = current.indexOfFirst { it.path == normalized }
        val file = VirtualFile(normalized, content, System.currentTimeMillis())
        if (idx >= 0) current[idx] = file else current.add(file)
        _files.value = current.sortedBy { it.path }
        if (file.isPreviewableHtml) _previewHtml.value = content
    }

    fun deleteFile(path: String): Boolean {
        val target = _files.value.firstOrNull { it.path == path || it.name == path } ?: return false
        deleteFileFromDisk(target.path)
        _files.value = _files.value.filterNot { it.path == target.path }
        return true
    }

    fun readFileText(pathOrName: String): String? {
        val normalized = normalizeWorkspacePath(pathOrName)
        return _files.value.firstOrNull {
            (normalized != null && it.path == normalized) || it.name.equals(pathOrName.trim(), ignoreCase = true)
        }?.content
    }

    fun buildWorkspaceContextPrompt(userPrompt: String, maxChars: Int = 12_000): String {
        val currentFiles = _files.value
        if (currentFiles.isEmpty()) return ""
        val lowerPrompt = userPrompt.lowercase(Locale.US)
        val generalReadRequested = GENERAL_FILE_KEYWORDS.any { lowerPrompt.contains(it) }
        val matched = currentFiles.filter { f ->
            val nameLower = f.name.lowercase(Locale.US)
            val stemLower = nameLower.substringBeforeLast('.')
            lowerPrompt.contains(nameLower) ||
                lowerPrompt.contains(f.path.lowercase(Locale.US)) ||
                (stemLower.length >= 3 && lowerPrompt.contains(stemLower))
        }
        val toInclude = when {
            matched.isNotEmpty() -> (matched + if (generalReadRequested) currentFiles.filterNot { it in matched } else emptyList())
                .take(5)
            generalReadRequested -> currentFiles.sortedBy { it.content.length }.take(4)
            else -> emptyList()
        }

        return buildString {
            appendLine("### Persistent Linux Workspace (/workspace)")
            appendLine("Stored files on device (read-ready). When generating a website, wrap code in fenced ```html / ```css / ```js blocks with a filename comment like `<!-- index.html -->` so the app saves it into /workspace automatically.")
            currentFiles.take(40).forEach { f ->
                appendLine("- ${f.path} (${f.content.length} chars)")
            }
            var used = 0
            toInclude.forEach { f ->
                if (used >= maxChars) return@forEach
                val budget = (maxChars - used).coerceAtMost(4_500)
                if (budget <= 0) return@forEach
                val body = if (f.content.length > budget) {
                    f.content.take(budget) + "\n... [truncated]"
                } else {
                    f.content
                }
                appendLine("\n--- ${f.path} ---")
                appendLine(body)
                used += body.length
            }
        }.trim()
    }

    suspend fun execute(
        command: String,
        mode: String,
        remoteUrl: String,
        bearerToken: String?
    ): CommandExecutionResult {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return CommandExecutionResult("", false)
        val cmdLower = trimmed.substringBefore(' ').lowercase(Locale.US)
        if (mode != "remote" || remoteUrl.isBlank()) {
            when (cmdLower) {
                "curl", "fetch", "wget" -> return executeWebFetch(trimmed)
                "search", "web" -> return executeWebSearch(trimmed.substringAfter(' ', "").trim())
                "browse", "open" -> return executeOpenBrowser(trimmed.substringAfter(' ', "").trim())
            }
        }
        return if (mode == "remote" && remoteUrl.isNotBlank()) {
            executeRemote(trimmed, remoteUrl, bearerToken)
        } else {
            executeLocalSandbox(trimmed)
        }
    }

    private fun normalizeWebTarget(raw: String): String {
        val trimmed = raw.trim().trim('"', '\'')
        if (trimmed.isEmpty()) return "https://duckduckgo.com"
        val lower = trimmed.lowercase(Locale.US)
        if (lower.startsWith("http://") || lower.startsWith("https://")) return trimmed
        val looksLikeDomain = !trimmed.contains(' ') &&
            trimmed.contains('.') &&
            !trimmed.startsWith('.') &&
            !trimmed.endsWith('.') &&
            Regex("^[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}(/.*)?$").matches(trimmed)
        return if (looksLikeDomain) {
            "https://$trimmed"
        } else {
            "https://duckduckgo.com/?q=${URLEncoder.encode(trimmed, "UTF-8")}"
        }
    }

    private fun executeOpenBrowser(targetArg: String): CommandExecutionResult {
        val url = normalizeWebTarget(targetArg)
        _requestedBrowserUrl.value = url
        return CommandExecutionResult(
            output = "Opening in AetherBrowser: $url",
            isError = false,
            openBrowserUrl = url
        )
    }

    private fun stripHtmlToText(html: String): String {
        return html
            .replace(Regex("(?is)<(script|style|noscript)[^>]*>.*?</\\1>"), " ")
            .replace(Regex("(?i)<br\\s*/?>|</p>|</div>|</li>|</h[1-6]>"), "\n")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private suspend fun executeWebFetch(command: String): CommandExecutionResult = withContext(Dispatchers.IO) {
        val parts = command.split(Regex("\\s+")).drop(1)
        var outputFile: String? = null
        var rawUrl: String? = null
        var i = 0
        while (i < parts.size) {
            val token = parts[i]
            when {
                (token == "-o" || token == "-O") && i + 1 < parts.size -> {
                    outputFile = parts[i + 1]
                    i += 2
                }
                token.startsWith("-") -> i++
                rawUrl == null -> {
                    rawUrl = token
                    i++
                }
                else -> i++
            }
        }
        val target = rawUrl?.let { normalizeWebTarget(it) }
            ?: return@withContext CommandExecutionResult("usage: curl <https://url> [-o file.html]", true)
        if (!target.startsWith("http://") && !target.startsWith("https://")) {
            return@withContext CommandExecutionResult("curl: only http:// and https:// URLs are allowed", true)
        }
        try {
            val req = Request.Builder()
                .url(target)
                .header("User-Agent", "AetherDeckAi/2.0 (Android Linux Browser)")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty().take(MAX_WEB_FETCH_CHARS)
                if (!resp.isSuccessful) {
                    return@withContext CommandExecutionResult("HTTP ${resp.code} ${resp.message} ($target)", true)
                }
                val contentType = resp.header("Content-Type").orEmpty()
                if (!outputFile.isNullOrBlank()) {
                    val savedPath = normalizeWorkspacePath(outputFile)
                        ?: return@withContext CommandExecutionResult("curl: invalid output path '$outputFile'", true)
                    upsertFile(savedPath, raw)
                    return@withContext CommandExecutionResult(
                        "Saved ${raw.length} chars from $target -> $savedPath (HTTP ${resp.code})",
                        false,
                        previewHtml = if (savedPath.endsWith(".html", true)) raw else null
                    )
                }
                val previewText = if (contentType.contains("html", true)) {
                    stripHtmlToText(raw)
                } else {
                    raw
                }.take(3_500)
                CommandExecutionResult(
                    output = "HTTP ${resp.code} • $target\n\n$previewText",
                    isError = false
                )
            }
        } catch (e: Exception) {
            CommandExecutionResult("curl error: ${e.localizedMessage ?: "network unreachable"}", true)
        }
    }

    private suspend fun executeWebSearch(query: String): CommandExecutionResult = withContext(Dispatchers.IO) {
        if (query.isBlank()) {
            return@withContext CommandExecutionResult("usage: search <query>", true)
        }
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val apiUrl = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
            val req = Request.Builder()
                .url(apiUrl)
                .header("User-Agent", "AetherDeckAi/2.0")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext CommandExecutionResult("search error: HTTP ${resp.code}", true)
                }
                val json = runCatching { JSONObject(raw) }.getOrNull()
                    ?: return@withContext CommandExecutionResult("search: invalid response", true)
                val lines = mutableListOf<String>()
                lines += "Search: $query"
                val heading = json.optString("Heading").trim()
                val abstractText = json.optString("AbstractText").trim()
                val abstractUrl = json.optString("AbstractURL").trim()
                if (abstractText.isNotBlank()) {
                    lines += ""
                    if (heading.isNotBlank()) lines += "[$heading]"
                    lines += abstractText
                    if (abstractUrl.isNotBlank()) lines += abstractUrl
                }
                val related = json.optJSONArray("RelatedTopics")
                var count = 0
                if (related != null) {
                    for (i in 0 until related.length()) {
                        if (count >= 6) break
                        val item = related.optJSONObject(i) ?: continue
                        val text = item.optString("Text").trim()
                        val firstUrl = item.optString("FirstURL").trim()
                        if (text.isNotBlank()) {
                            if (count == 0) lines += ""
                            count++
                            lines += "$count. $text"
                            if (firstUrl.isNotBlank()) lines += "   $firstUrl"
                        }
                    }
                }
                val browseUrl = "https://duckduckgo.com/?q=$encoded"
                if (abstractText.isBlank() && count == 0) {
                    lines += ""
                    lines += "No instant summary returned. Opening full web results in AetherBrowser..."
                    lines += "Tip: use 'browse $query' to view live results in the Browser tab."
                    _requestedBrowserUrl.value = browseUrl
                    return@withContext CommandExecutionResult(lines.joinToString("\n"), false, openBrowserUrl = browseUrl)
                }
                lines += ""
                lines += "Tip: run 'browse $query' for full page results."
                CommandExecutionResult(lines.joinToString("\n"), false)
            }
        } catch (e: Exception) {
            CommandExecutionResult("search error: ${e.localizedMessage ?: "network unreachable"}", true)
        }
    }

    private suspend fun executeRemote(
        command: String,
        remoteUrl: String,
        bearerToken: String?
    ): CommandExecutionResult = withContext(Dispatchers.IO) {
        val base = remoteUrl.trim().trimEnd('/')
        if (!base.startsWith("http://") && !base.startsWith("https://")) {
            return@withContext CommandExecutionResult("Invalid remote URL (use http:// or https://)", true)
        }
        val endpoint = if (base.endsWith("/exec")) base else "$base/exec"
        try {
            val body = JSONObject().put("command", command)
            val req = Request.Builder()
                .url(endpoint)
                .addHeader("Content-Type", "application/json")
                .apply {
                    if (!bearerToken.isNullOrBlank()) {
                        addHeader("Authorization", "Bearer $bearerToken")
                    }
                }
                .post(body.toString().toRequestBody(jsonMedia))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext CommandExecutionResult("HTTP ${resp.code}: ${raw.ifBlank { resp.message }}", true)
                }
                val json = try { JSONObject(raw) } catch (_: Exception) { null }
                val stdout = json?.optString("stdout")?.ifBlank { null } ?: json?.optString("output").orEmpty()
                val stderr = json?.optString("stderr").orEmpty()
                val out = buildString {
                    if (stdout.isNotBlank()) append(stdout)
                    if (stderr.isNotBlank()) {
                        if (isNotEmpty()) append("\n")
                        append(stderr)
                    }
                    if (isEmpty()) append(raw.ifBlank { "(exit 0)" })
                }
                CommandExecutionResult(out, stderr.isNotBlank() && stdout.isBlank())
            }
        } catch (e: Exception) {
            CommandExecutionResult("Remote error: ${e.localizedMessage ?: "unreachable"}", true)
        }
    }

    private fun executeLocalSandbox(command: String): CommandExecutionResult {
        val parts = command.split(Regex("\\s+"))
        val cmd = parts.firstOrNull().orEmpty()
        val args = parts.drop(1)
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date())

        return when (cmd) {
            "help" -> CommandExecutionResult(
                """
                AetherDeckAi Persistent Workspace Commands:
                  ls, ls -la         List workspace files (saved on device)
                  find .             Show all files in /workspace
                  pwd                Print working directory
                  cat <file>         Display file contents
                  touch <file>       Create empty file
                  mkdir <dir>        Create folder in /workspace
                  write <file> <txt> Write content to a file
                  rm <file>          Remove file from workspace
                  uname -a           Workspace & sandbox info
                  whoami             Current workspace user
                  date               Current timestamp
                  git status         Workspace file count summary
                  search <query>     Search the web (DuckDuckGo summary)
                  browse <url|query> Open website/search in AetherBrowser
                  curl <url> [-o f]  Fetch URL text or save HTML to /workspace
                  demo               Regenerate demo.html dashboard preview
                  clear              Clear terminal output
                (Connect a Remote Linux Mint PC in Settings for full bash/apt/python/node.)
                """.trimIndent(),
                false
            )
            "pwd" -> CommandExecutionResult("/workspace", false)
            "whoami" -> CommandExecutionResult("aetherdeck-local (nonkungch)", false)
            "uname" -> CommandExecutionResult(
                "AetherDeckAi Persistent Workspace (Android Sandbox) • Remote bridge ready for Linux Mint",
                false
            )
            "date" -> CommandExecutionResult(now, false)
            "ls", "dir" -> {
                refreshFromDisk()
                val list = _files.value
                val output = if (args.contains("-la") || args.contains("-l")) {
                    buildString {
                        appendLine("total ${list.size}")
                        list.forEach { f ->
                            val rel = f.path.removePrefix("/workspace/")
                            appendLine("-rw-r--r-- 1 aether dev ${f.content.length.toString().padStart(6)} $rel")
                        }
                    }.trimEnd()
                } else {
                    list.joinToString("  ") { it.path.removePrefix("/workspace/") }
                }
                CommandExecutionResult(output.ifBlank { "(empty workspace)" }, false)
            }
            "find" -> {
                refreshFromDisk()
                CommandExecutionResult(_files.value.joinToString("\n") { it.path }.ifBlank { "(empty)" }, false)
            }
            "cat" -> {
                val target = args.firstOrNull()
                    ?: return CommandExecutionResult("cat: missing file operand", true)
                val normalized = normalizeWorkspacePath(target)
                val file = _files.value.firstOrNull {
                    it.name == target || it.path == target || (normalized != null && it.path == normalized)
                } ?: return CommandExecutionResult("cat: $target: No such file", true)
                CommandExecutionResult(file.content, false, if (file.isPreviewableHtml) file.content else null)
            }
            "touch" -> {
                val target = args.firstOrNull()
                    ?: return CommandExecutionResult("touch: missing filename", true)
                val normalized = normalizeWorkspacePath(target)
                    ?: return CommandExecutionResult("touch: invalid path '$target'", true)
                upsertFile(normalized, "")
                CommandExecutionResult("created $normalized", false)
            }
            "mkdir" -> {
                val target = args.firstOrNull()
                    ?: return CommandExecutionResult("mkdir: missing directory name", true)
                val normalized = normalizeWorkspacePath(target)
                    ?: return CommandExecutionResult("mkdir: invalid path '$target'", true)
                val dir = resolveSafeDiskFile(normalized)
                    ?: return CommandExecutionResult("mkdir: invalid path '$target'", true)
                val ok = runCatching { dir.mkdirs() || dir.exists() }.getOrDefault(false)
                if (ok) CommandExecutionResult("created directory $normalized", false)
                else CommandExecutionResult("mkdir: failed to create '$normalized'", true)
            }
            "write" -> {
                if (args.size < 2) {
                    return CommandExecutionResult("usage: write <filename> <content>", true)
                }
                val target = args.first()
                val normalized = normalizeWorkspacePath(target)
                    ?: return CommandExecutionResult("write: invalid path '$target'", true)
                val text = command.substringAfter(target).trim()
                upsertFile(normalized, text)
                CommandExecutionResult("wrote ${text.length} bytes to $normalized", false)
            }
            "rm" -> {
                val target = args.firstOrNull()
                    ?: return CommandExecutionResult("rm: missing filename", true)
                if (!deleteFile(target)) {
                    CommandExecutionResult("rm: cannot remove '$target': No such file", true)
                } else {
                    CommandExecutionResult("removed $target", false)
                }
            }
            "echo" -> CommandExecutionResult(args.joinToString(" ").trim('"', '\''), false)
            "git" -> CommandExecutionResult(
                "On branch main\nPersisted workspace files: ${_files.value.size}\nworking tree ready",
                false
            )
            "env" -> CommandExecutionResult(
                "WORKSPACE=${workspaceRootDir?.absolutePath ?: "/workspace"}\nMODE=PERSISTENT_LOCAL\nAPP=AetherDeckAi\nAUTHOR=NonKungCh\nLINUX_MINT_REF=$LINUX_MINT_EDITION_URL",
                false
            )
            "demo" -> {
                upsertFile("/workspace/demo.html", SAMPLE_DASHBOARD_HTML)
                CommandExecutionResult("Generated /workspace/demo.html — open Preview tab to view.", false, SAMPLE_DASHBOARD_HTML)
            }
            else -> CommandExecutionResult(
                "sh: $cmd: not available in local sandbox. Connect a Remote Linux Mint PC for full shell commands, or run 'help'.",
                true
            )
        }
    }

    companion object {
        const val LINUX_MINT_EDITION_URL = "https://www.linuxmint.com/edition.php?id=329"
        private const val MAX_PERSISTED_READ_BYTES = 512L * 1024L
        private const val MAX_WEB_FETCH_CHARS = 200_000
        private const val MAX_WORKSPACE_FILES = 100
        private val GENERAL_FILE_KEYWORDS = listOf(
            "ไฟล์", "อ่านไฟล์", "โฟลเดอร์", "โค้ด", "เว็บ", "เว็บไซต์", "โปรเจกต์", "หน้าเว็บ",
            "file", "files", "read", "folder", "workspace", "code", "website", "web", "html", "css", "js", "project", "inspect"
        )

        val SAMPLE_DASHBOARD_HTML = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<style>
  * { box-sizing: border-box; margin: 0; padding: 0; }
  body {
    background: #0B0F14;
    color: #E6EDF3;
    font-family: -apple-system, system-ui, sans-serif;
    padding: 20px;
  }
  .card {
    background: linear-gradient(145deg, #111821, #0E151E);
    border: 1px solid #243040;
    border-radius: 16px;
    padding: 18px;
    margin-bottom: 14px;
  }
  .badge {
    display: inline-block;
    background: rgba(16, 185, 129, 0.16);
    color: #6EE7B7;
    border: 1px solid rgba(16, 185, 129, 0.35);
    padding: 4px 10px;
    border-radius: 999px;
    font-size: 11px;
    font-weight: 600;
    margin-bottom: 10px;
  }
  h1 { font-size: 20px; margin-bottom: 6px; color: #38BDF8; }
  p { color: #8B9BB0; font-size: 13px; line-height: 1.5; }
  .grid { display: flex; gap: 10px; margin-top: 12px; }
  .stat {
    flex: 1;
    background: #16202B;
    border: 1px solid #243040;
    border-radius: 12px;
    padding: 12px;
  }
  .val { font-size: 18px; font-weight: 700; color: #E6EDF3; }
  .lbl { font-size: 11px; color: #8B9BB0; margin-top: 2px; }
  .bar { height: 6px; background: #1D2938; border-radius: 999px; margin-top: 12px; overflow: hidden; }
  .fill { height: 100%; width: 72%; background: linear-gradient(90deg, #38BDF8, #10B981); border-radius: 999px; }
</style>
</head>
<body>
  <div class="card">
    <span class="badge">● AetherDeckAi Live Preview</span>
    <h1>Linux Workspace Ready</h1>
    <p>HTML/CSS artifacts generated by any connected AI model render right here in a sandboxed preview pane.</p>
    <div class="bar"><div class="fill"></div></div>
  </div>
  <div class="grid">
    <div class="stat"><div class="val">BYOK</div><div class="lbl">Multi-Model</div></div>
    <div class="stat"><div class="val">MCP</div><div class="lbl">Tool Bridge</div></div>
    <div class="stat"><div class="val">100%</div><div class="lbl">Offline Ready</div></div>
  </div>
</body>
</html>
        """.trimIndent()
    }
}
