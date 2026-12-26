package com.example.data.remote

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
    val previewHtml: String? = null
)

class LinuxWorkspaceEngine {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private val _files = MutableStateFlow(
        listOf(
            VirtualFile(
                path = "/workspace/README.md",
                content = "# AetherDeckAi Linux Workspace\nCreated by NonKungCh\n\nUse this sandbox to inspect AI-generated code, run shell commands, or preview HTML live."
            ),
            VirtualFile(
                path = "/workspace/demo.html",
                content = SAMPLE_DASHBOARD_HTML
            )
        )
    )
    val files: StateFlow<List<VirtualFile>> = _files.asStateFlow()

    private val _previewHtml = MutableStateFlow<String?>(SAMPLE_DASHBOARD_HTML)
    val previewHtml: StateFlow<String?> = _previewHtml.asStateFlow()

    fun setPreviewHtml(html: String, filename: String = "/workspace/ai_preview.html") {
        upsertFile(filename, html)
        _previewHtml.value = html
    }

    fun upsertFile(path: String, content: String) {
        val normalized = if (path.startsWith("/")) path else "/workspace/$path"
        val current = _files.value.toMutableList()
        val idx = current.indexOfFirst { it.path == normalized }
        val file = VirtualFile(normalized, content, System.currentTimeMillis())
        if (idx >= 0) current[idx] = file else current.add(file)
        _files.value = current.sortedBy { it.path }
        if (file.isPreviewableHtml) _previewHtml.value = content
    }

    suspend fun execute(
        command: String,
        mode: String,
        remoteUrl: String,
        bearerToken: String?
    ): CommandExecutionResult {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return CommandExecutionResult("", false)
        return if (mode == "remote" && remoteUrl.isNotBlank()) {
            executeRemote(trimmed, remoteUrl, bearerToken)
        } else {
            executeLocalSandbox(trimmed)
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
                AetherDeckAi Local Sandbox Commands:
                  ls, ls -la         List workspace files
                  find .             Show all files in /workspace
                  pwd                Print working directory
                  cat <file>         Display file contents
                  touch <file>       Create empty file
                  write <file> <txt> Write content to a file
                  rm <file>          Remove file from workspace
                  uname -a           Kernel & sandbox info
                  whoami             Current sandbox user
                  date               Current timestamp
                  git status         Simulated repo status
                  demo               Regenerate demo.html dashboard preview
                  clear              Clear terminal output
                """.trimIndent(),
                false
            )
            "pwd" -> CommandExecutionResult("/workspace", false)
            "whoami" -> CommandExecutionResult("omniai-sandbox (nonkungch)", false)
            "uname" -> CommandExecutionResult(
                "Linux omniai-sandbox 6.8.0-sandbox #1 SMP x86_64 GNU/Linux (Local Mode)",
                false
            )
            "date" -> CommandExecutionResult(now, false)
            "ls", "dir" -> {
                val list = _files.value
                val output = if (args.contains("-la") || args.contains("-l")) {
                    buildString {
                        appendLine("total ${list.size}")
                        list.forEach { f ->
                            appendLine("-rw-r--r-- 1 omniai dev ${f.content.length.toString().padStart(6)} ${f.name}")
                        }
                    }.trimEnd()
                } else {
                    list.joinToString("  ") { it.name }
                }
                CommandExecutionResult(output, false)
            }
            "find" -> CommandExecutionResult(_files.value.joinToString("\n") { it.path }, false)
            "cat" -> {
                val target = args.firstOrNull()
                    ?: return CommandExecutionResult("cat: missing file operand", true)
                val file = _files.value.firstOrNull { it.name == target || it.path == target }
                    ?: return CommandExecutionResult("cat: $target: No such file", true)
                CommandExecutionResult(file.content, false, if (file.isPreviewableHtml) file.content else null)
            }
            "touch" -> {
                val target = args.firstOrNull()
                    ?: return CommandExecutionResult("touch: missing filename", true)
                upsertFile(target, "")
                CommandExecutionResult("created /workspace/${target.substringAfterLast('/')}", false)
            }
            "write" -> {
                if (args.size < 2) {
                    return CommandExecutionResult("usage: write <filename> <content>", true)
                }
                val target = args.first()
                val text = command.substringAfter(target).trim()
                upsertFile(target, text)
                CommandExecutionResult("wrote ${text.length} bytes to /workspace/${target.substringAfterLast('/')}", false)
            }
            "rm" -> {
                val target = args.firstOrNull()
                    ?: return CommandExecutionResult("rm: missing filename", true)
                val before = _files.value.size
                _files.value = _files.value.filterNot { it.name == target || it.path == target }
                if (_files.value.size == before) {
                    CommandExecutionResult("rm: cannot remove '$target': No such file", true)
                } else {
                    CommandExecutionResult("removed $target", false)
                }
            }
            "echo" -> CommandExecutionResult(args.joinToString(" ").trim('"', '\''), false)
            "git" -> CommandExecutionResult(
                "On branch main\nTracked files: ${_files.value.size}\nnothing to commit, working tree clean",
                false
            )
            "env" -> CommandExecutionResult(
                "WORKSPACE=/workspace\nMODE=LOCAL_SANDBOX\nAPP=AetherDeckAi\nAUTHOR=NonKungCh\nSHELL=/bin/omniai-sh",
                false
            )
            "demo" -> {
                upsertFile("/workspace/demo.html", SAMPLE_DASHBOARD_HTML)
                CommandExecutionResult("Generated /workspace/demo.html — open Preview tab to view.", false, SAMPLE_DASHBOARD_HTML)
            }
            else -> CommandExecutionResult(
                "sh: $cmd: not found in Local Sandbox. Switch to Remote Linux for full OS shell, or run 'help'.",
                true
            )
        }
    }

    companion object {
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
