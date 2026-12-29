package com.example.data.remote

import com.example.data.local.AttachmentKind
import com.example.data.local.AttachmentManager
import com.example.data.local.ChatAttachment
import com.example.data.local.MessageEntity
import com.example.data.local.ProviderConfigEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

data class AiStreamResult(
    val fullText: String,
    val errorMessage: String? = null,
    val resolvedModelId: String? = null
)

class AiClient {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    fun normalizeGeminiBaseUrl(rawUrl: String): String {
        var base = rawUrl.trim().trimEnd('/').removeSuffix("/models").trimEnd('/')
        if (base.equals("https://generativelanguage.googleapis.com", ignoreCase = true) ||
            base.equals("http://generativelanguage.googleapis.com", ignoreCase = true)
        ) {
            base = "$base/v1beta"
        }
        return base
    }

    fun normalizeOllamaBaseUrl(rawUrl: String): String {
        var base = rawUrl.trim()
        if (base.isBlank()) return "http://10.0.2.2:11434"
        if (!base.startsWith("http://", ignoreCase = true) && !base.startsWith("https://", ignoreCase = true)) {
            base = "http://$base"
        }
        base = base.trimEnd('/')
            .removeSuffix("/api/chat")
            .removeSuffix("/api/tags")
            .removeSuffix("/v1")
            .trimEnd('/')
        // Auto-fix common typo "100.2.2" -> Android Emulator host loopback "10.0.2.2"
        if (base.contains("://100.2.2")) {
            base = base.replace("://100.2.2", "://10.0.2.2")
        }
        return base
    }

    private fun formatOllamaError(base: String, error: Throwable): String {
        val raw = error.localizedMessage ?: "Connection failed"
        return "$raw — URL ที่ใช้: $base | วิธีแก้: (1) บน Emulator ให้ใช้ http://10.0.2.2:11434 และเปิด OLLAMA_HOST=0.0.0.0 บนคอม (2) บนมือถือจริงให้ใส่ IP Wi-Fi ของคอม เช่น http://192.168.1.xxx:11434 (3) บน Termux ให้ใช้ http://127.0.0.1:11434"
    }

    suspend fun streamChat(
        provider: ProviderConfigEntity,
        modelId: String,
        apiKey: String?,
        history: List<MessageEntity>,
        systemPrompt: String,
        attachments: List<ChatAttachment> = emptyList(),
        onDelta: (String) -> Unit
    ): AiStreamResult = withContext(Dispatchers.IO) {
        val base = provider.baseUrl.trim().trimEnd('/')
        if (!base.startsWith("http://") && !base.startsWith("https://")) {
            return@withContext AiStreamResult("", "Invalid provider URL (must start with http:// or https://)")
        }
        val cleanKey = apiKey.orEmpty().trim()
        val inputChars = systemPrompt.length + history.sumOf { it.content.length } +
            attachments.sumOf { it.textContent?.length ?: 0 }
        val result = try {
            when (provider.providerType) {
                "anthropic" -> callAnthropic(provider.id, base, modelId, cleanKey, history, systemPrompt, attachments, onDelta)
                "gemini" -> callGemini(provider.id, normalizeGeminiBaseUrl(base), modelId, cleanKey, history, systemPrompt, attachments, onDelta)
                "ollama" -> callOllama(provider.id, normalizeOllamaBaseUrl(base), modelId, history, systemPrompt, attachments, onDelta)
                else -> callOpenAiCompatible(provider.id, base, modelId, cleanKey, history, systemPrompt, attachments, onDelta)
            }
        } catch (e: Exception) {
            val msg = if (provider.providerType == "ollama") {
                formatOllamaError(normalizeOllamaBaseUrl(base), e)
            } else {
                e.localizedMessage ?: "Network request failed"
            }
            AiStreamResult("", msg)
        }
        ProviderQuotaTracker.recordUsageEstimate(
            providerId = provider.id,
            modelId = result.resolvedModelId ?: modelId,
            inputChars = inputChars,
            outputChars = result.fullText.length,
            isError = result.errorMessage != null && result.fullText.isBlank()
        )
        return@withContext result
    }

    suspend fun testConnection(
        provider: ProviderConfigEntity,
        apiKey: String?
    ): Result<String> = withContext(Dispatchers.IO) {
        val base = when (provider.providerType) {
            "gemini" -> normalizeGeminiBaseUrl(provider.baseUrl)
            "ollama" -> normalizeOllamaBaseUrl(provider.baseUrl)
            else -> provider.baseUrl.trim().trimEnd('/')
        }
        if (!base.startsWith("http://") && !base.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("Base URL must start with http:// or https://"))
        }
        val cleanKey = apiKey.orEmpty().trim()
        try {
            val request = when (provider.providerType) {
                "ollama" -> Request.Builder().url("$base/api/tags").get().build()
                "gemini" -> Request.Builder()
                    .url("$base/models?pageSize=50")
                    .apply { if (cleanKey.isNotBlank()) addHeader("x-goog-api-key", cleanKey) }
                    .get().build()
                "anthropic" -> {
                    val body = JSONObject()
                        .put("model", provider.defaultModel)
                        .put("max_tokens", 8)
                        .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "ping")))
                    Request.Builder()
                        .url("$base/messages")
                        .addHeader("x-api-key", cleanKey)
                        .addHeader("anthropic-version", "2023-06-01")
                        .post(body.toString().toRequestBody(jsonMedia))
                        .build()
                }
                else -> Request.Builder()
                    .url("$base/models")
                    .apply { if (cleanKey.isNotBlank()) addHeader("Authorization", "Bearer $cleanKey") }
                    .get()
                    .build()
            }
            httpClient.newCall(request).execute().use { resp ->
                if (resp.isSuccessful) {
                    ProviderQuotaTracker.recordResponse(provider.id, provider.defaultModel, resp.code, resp.headers)
                    Result.success("OK (${resp.code})")
                } else {
                    val errBody = resp.body?.string().orEmpty().take(300)
                    val parsedMsg = parseError(errBody, resp.message)
                    ProviderQuotaTracker.recordResponse(provider.id, provider.defaultModel, resp.code, resp.headers, parsedMsg)
                    Result.failure(RuntimeException("HTTP ${resp.code}: $parsedMsg"))
                }
            }
        } catch (e: Exception) {
            if (provider.providerType == "ollama") {
                Result.failure(RuntimeException(formatOllamaError(base, e), e))
            } else {
                Result.failure(e)
            }
        }
    }

    suspend fun fetchGeminiModels(baseUrl: String, apiKey: String): Result<List<String>> = withContext(Dispatchers.IO) {
        val base = normalizeGeminiBaseUrl(baseUrl)
        val cleanKey = apiKey.trim()
        if (!base.startsWith("http://") && !base.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("URL must start with http:// or https://"))
        }
        try {
            val excluded = listOf("embedding", "embed-", "imagen", "veo-", "tts", "aqa", "whisper", "sora")
            val names = mutableListOf<String>()
            var pageToken: String? = null
            var pages = 0
            while (pages < 12) {
                pages++
                val tokenParam = if (!pageToken.isNullOrBlank()) "&pageToken=${java.net.URLEncoder.encode(pageToken, "UTF-8")}" else ""
                val req = Request.Builder()
                    .url("$base/models?pageSize=200$tokenParam")
                    .apply { if (cleanKey.isNotBlank()) addHeader("x-goog-api-key", cleanKey) }
                    .get()
                    .build()
                val rawBody = httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(RuntimeException("HTTP ${resp.code}: ${parseError(raw, resp.message)}"))
                    }
                    raw
                }
                val root = JSONObject(rawBody)
                val arr = root.optJSONArray("models") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val methods = obj.optJSONArray("supportedGenerationMethods")
                    if (methods != null && methods.length() > 0) {
                        var supportsGenerate = false
                        for (m in 0 until methods.length()) {
                            if (methods.optString(m) == "generateContent") {
                                supportsGenerate = true
                                break
                            }
                        }
                        if (!supportsGenerate) continue
                    }
                    val id = obj.optString("name").removePrefix("models/").trim()
                    if (id.isBlank() || excluded.any { id.contains(it, ignoreCase = true) }) continue
                    names.add(id)
                }
                pageToken = root.optString("nextPageToken").takeIf { it.isNotBlank() }
                if (pageToken == null) break
            }
            val prioritized = names.distinct().sortedBy { id ->
                when {
                    id == "gemini-flash-latest" -> 0
                    id == "gemini-2.5-flash" -> 1
                    id.contains("flash-lite") -> 2
                    id.contains("flash") && !id.contains("preview") && !id.contains("exp") -> 3
                    id.contains("flash") -> 4
                    id.startsWith("gemma") -> 5
                    id == "gemini-pro-latest" -> 6
                    id.contains("pro") && !id.contains("preview") -> 7
                    else -> 8
                }
            }
            Result.success(prioritized.take(MAX_FETCHED_MODELS))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchModelsForProvider(
        providerType: String,
        baseUrl: String,
        apiKey: String
    ): Result<List<String>> {
        return when (providerType) {
            "gemini" -> fetchGeminiModels(baseUrl, apiKey)
            "ollama" -> fetchOllamaModels(baseUrl)
            "anthropic" -> fetchAnthropicModels(baseUrl, apiKey)
            else -> fetchOpenAiCompatibleModels(baseUrl, apiKey, providerType)
        }
    }

    suspend fun fetchOpenAiCompatibleModels(
        baseUrl: String,
        apiKey: String,
        providerType: String = "openai"
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        val rawBase = baseUrl.trim().trimEnd('/')
        if (!rawBase.startsWith("http://") && !rawBase.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("URL must start with http:// or https://"))
        }
        val cleanKey = apiKey.trim()
        val isOpenCode = rawBase.contains("opencode.ai", ignoreCase = true)
        val candidates = buildList {
            add("$rawBase/models")
            if (!rawBase.endsWith("/v1")) add("$rawBase/v1/models")
            if (rawBase.endsWith("/v1")) add(rawBase.removeSuffix("/v1") + "/models")
            if (isOpenCode) {
                add("https://opencode.ai/zen/v1/models")
                add("https://opencode.ai/api/v1/models")
                add("https://opencode.ai/models")
            }
        }.distinct()

        var lastError: Exception? = null
        val excluded = listOf("embedding", "embed-", "whisper", "tts-", "-tts", "dall-e", "moderation", "imagen", "veo-", "sora")

        for (baseEndpoint in candidates) {
            try {
                val freeIds = mutableSetOf<String>()
                val names = mutableListOf<String>()
                var cursor: String? = null
                var pages = 0
                var succeeded = false

                while (pages < 10) {
                    pages++
                    val url = if (!cursor.isNullOrBlank()) {
                        val sep = if (baseEndpoint.contains("?")) "&" else "?"
                        "$baseEndpoint${sep}after_id=${java.net.URLEncoder.encode(cursor, "UTF-8")}&limit=1000"
                    } else {
                        baseEndpoint
                    }
                    val req = Request.Builder()
                        .url(url)
                        .apply {
                            if (cleanKey.isNotBlank()) addHeader("Authorization", "Bearer $cleanKey")
                            addHeader("Accept", "application/json")
                        }
                        .get()
                        .build()

                    val pageRaw = httpClient.newCall(req).execute().use { resp ->
                        val raw = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            lastError = RuntimeException("HTTP ${resp.code}: ${parseError(raw, resp.message)}")
                            if (resp.code == 404 || resp.code == 405) return@use null
                            if (pages == 1 && !succeeded) {
                                return@withContext Result.failure(lastError!!)
                            }
                            return@use null
                        }
                        raw
                    } ?: break

                    succeeded = true
                    val extracted = extractModelEntries(pageRaw)
                    if (extracted.isEmpty() && pages == 1) {
                        // Try next candidate URL in case endpoint returned unexpected payload
                        succeeded = false
                        break
                    }
                    val beforeCount = names.size
                    extracted.forEach { entry ->
                        val id = entry.id
                        if (id.isBlank()) return@forEach
                        if (excluded.any { id.contains(it, ignoreCase = true) }) return@forEach
                        if (isFreeModel(providerType, rawBase, id, entry.pricing, entry.cost, entry.explicitFree)) {
                            freeIds.add(id)
                        }
                        names.add(id)
                    }

                    val rootObj = runCatching { JSONObject(pageRaw.trim()) }.getOrNull()
                    val hasMore = rootObj?.optBoolean("has_more", false) == true
                    val nextCursor = rootObj?.let { r ->
                        r.optString("last_id").takeIf { it.isNotBlank() }
                            ?: r.optString("next_cursor").takeIf { it.isNotBlank() }
                            ?: r.optString("nextPageToken").takeIf { it.isNotBlank() }
                    }
                    if (hasMore && !nextCursor.isNullOrBlank() && names.size > beforeCount && nextCursor != cursor) {
                        cursor = nextCursor
                    } else {
                        break
                    }
                }

                if (succeeded && names.isNotEmpty()) {
                    val prioritized = names.distinct().sortedWith(
                        compareBy<String>(
                            { if (it in freeIds) 0 else 1 },
                            { id ->
                                when {
                                    id.endsWith(":free", ignoreCase = true) || id.contains("-free", ignoreCase = true) -> 0
                                    id.contains("gpt-5-nano", ignoreCase = true) || id.equals("big-pickle", ignoreCase = true) -> 1
                                    id.contains("gpt-4.1-mini") || id.contains("gpt-4o-mini") -> 2
                                    id.contains("gemini") && id.contains("flash") -> 3
                                    id.contains("deepseek") || id.contains("qwen") -> 4
                                    id.contains("llama-3.3") || id.contains("llama-3.1") -> 5
                                    id.contains("gpt-4.1") || id.contains("gpt-4o") -> 6
                                    id.contains("claude") -> 7
                                    else -> 8
                                }
                            },
                            { it.lowercase() }
                        )
                    )
                    return@withContext Result.success(prioritized.take(MAX_FETCHED_MODELS))
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        Result.failure(lastError ?: RuntimeException("Could not fetch models from $rawBase"))
    }

    suspend fun fetchAnthropicModels(baseUrl: String, apiKey: String): Result<List<String>> = withContext(Dispatchers.IO) {
        val base = baseUrl.trim().trimEnd('/')
        if (!base.startsWith("http://") && !base.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("URL must start with http:// or https://"))
        }
        val cleanKey = apiKey.trim()
        val endpoint = if (base.endsWith("/v1")) "$base/models" else "$base/v1/models"
        try {
            val names = mutableListOf<String>()
            var afterId: String? = null
            var pages = 0
            while (pages < 10) {
                pages++
                val url = buildString {
                    append(endpoint)
                    append("?limit=1000")
                    if (!afterId.isNullOrBlank()) {
                        append("&after_id=").append(java.net.URLEncoder.encode(afterId, "UTF-8"))
                    }
                }
                val req = Request.Builder()
                    .url(url)
                    .addHeader("x-api-key", cleanKey)
                    .addHeader("anthropic-version", "2023-06-01")
                    .get()
                    .build()
                val rawBody = httpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(RuntimeException("HTTP ${resp.code}: ${parseError(raw, resp.message)}"))
                    }
                    raw
                }
                val root = JSONObject(rawBody)
                val arr = root.optJSONArray("data") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val id = arr.optJSONObject(i)?.optString("id")?.trim().orEmpty()
                    if (id.isNotBlank()) names.add(id)
                }
                val hasMore = root.optBoolean("has_more", false)
                val lastId = root.optString("last_id").takeIf { it.isNotBlank() }
                if (hasMore && lastId != null && lastId != afterId) {
                    afterId = lastId
                } else {
                    break
                }
            }
            Result.success(names.distinct().take(MAX_FETCHED_MODELS))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private data class ParsedModelEntry(
        val id: String,
        val pricing: JSONObject? = null,
        val cost: JSONObject? = null,
        val explicitFree: Boolean = false
    )

    private fun extractModelEntries(raw: String): List<ParsedModelEntry> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()
        val entries = mutableListOf<ParsedModelEntry>()
        fun readArray(arr: JSONArray) {
            for (i in 0 until arr.length()) {
                val item = arr.opt(i)
                when (item) {
                    is String -> if (item.isNotBlank()) entries.add(ParsedModelEntry(item.trim()))
                    is JSONObject -> {
                        val id = item.optString("id")
                            .ifBlank { item.optString("name") }
                            .ifBlank { item.optString("model") }
                            .trim()
                        if (id.isNotBlank()) {
                            val tierFree = item.optString("tier").equals("free", ignoreCase = true) ||
                                item.optString("access").equals("free", ignoreCase = true)
                            val boolFree = item.optBoolean("free", false) ||
                                item.optBoolean("is_free", false) ||
                                item.optBoolean("isFree", false)
                            entries.add(
                                ParsedModelEntry(
                                    id = id,
                                    pricing = item.optJSONObject("pricing") ?: item.optJSONObject("price"),
                                    cost = item.optJSONObject("cost"),
                                    explicitFree = boolFree || tierFree
                                )
                            )
                        }
                    }
                }
            }
        }
        if (trimmed.startsWith("[")) {
            runCatching { readArray(JSONArray(trimmed)) }
            return entries
        }
        val root = runCatching { JSONObject(trimmed) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("data")
            ?: root.optJSONArray("models")
            ?: root.optJSONArray("items")
            ?: root.optJSONObject("result")?.optJSONArray("data")
            ?: root.optJSONArray("result")
        if (arr != null) {
            readArray(arr)
            return entries
        }
        // Handle object map format (e.g. { "data": { "model-id": { ... } } } or { "models": { ... } })
        val mapObj = root.optJSONObject("data") ?: root.optJSONObject("models")
        if (mapObj != null) {
            val keys = mapObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val obj = mapObj.optJSONObject(k)
                val id = obj?.optString("id")?.ifBlank { k }?.trim() ?: k.trim()
                if (id.isNotBlank()) {
                    val boolFree = obj?.optBoolean("free", false) == true || obj?.optBoolean("is_free", false) == true
                    val tierFree = obj?.optString("tier").equals("free", ignoreCase = true)
                    entries.add(
                        ParsedModelEntry(
                            id = id,
                            pricing = obj?.optJSONObject("pricing") ?: obj?.optJSONObject("price"),
                            cost = obj?.optJSONObject("cost"),
                            explicitFree = boolFree || tierFree
                        )
                    )
                }
            }
        }
        return entries
    }

    companion object {
        const val MAX_FETCHED_MODELS = 1000

        private fun isZeroPrice(obj: JSONObject?, keys: List<String>): Boolean {
            if (obj == null) return false
            var foundAny = false
            for (k in keys) {
                if (!obj.has(k)) continue
                val v = obj.optString(k).trim()
                val n = v.toDoubleOrNull() ?: return false
                foundAny = true
                if (n != 0.0) return false
            }
            return foundAny
        }

        fun isFreeModel(
            providerType: String,
            baseUrl: String,
            modelId: String,
            pricing: JSONObject? = null,
            cost: JSONObject? = null,
            explicitFree: Boolean = false
        ): Boolean {
            if (explicitFree) return true
            val typeLow = providerType.lowercase()
            val urlLow = baseUrl.lowercase()
            val idLow = modelId.lowercase()
            if (typeLow == "ollama") return true
            if (idLow.contains(":free") || idLow.endsWith("-free") || idLow.endsWith("_free") ||
                idLow.contains("(free)") || idLow.contains("/free") || idLow == "big-pickle" ||
                idLow == "gpt-5-nano" || idLow == "grok-code"
            ) return true
            if (isZeroPrice(pricing, listOf("prompt", "completion")) ||
                isZeroPrice(pricing, listOf("input", "output")) ||
                isZeroPrice(cost, listOf("input", "output"))
            ) return true
            if (typeLow == "gemini" && (idLow.contains("flash") || idLow.startsWith("gemma"))) return true
            if (typeLow == "groq" && (idLow.contains("llama") || idLow.contains("gemma") || idLow.contains("qwen") || idLow.contains("mixtral") || idLow.contains("deepseek"))) return true
            if (urlLow.contains("opencode.ai") && (
                    idLow.contains("free") ||
                        idLow.contains("big-pickle") ||
                        idLow.contains("gpt-5-nano") ||
                        idLow.contains("mimo-") ||
                        idLow.contains("nemotron-") ||
                        idLow.contains("trinity-")
                    )
            ) return true
            return false
        }
    }

    suspend fun fetchOllamaModels(baseUrl: String): Result<List<String>> = withContext(Dispatchers.IO) {
        val base = normalizeOllamaBaseUrl(baseUrl)
        if (!base.startsWith("http://") && !base.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("URL must start with http:// or https://"))
        }
        try {
            val req = Request.Builder().url("$base/api/tags").get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(RuntimeException("HTTP ${resp.code}: ${resp.message}"))
                }
                val raw = resp.body?.string().orEmpty()
                val arr = JSONObject(raw).optJSONArray("models") ?: JSONArray()
                val names = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val name = arr.optJSONObject(i)?.optString("name").orEmpty()
                    if (name.isNotBlank()) names.add(name)
                }
                Result.success(names)
            }
        } catch (e: Exception) {
            Result.failure(RuntimeException(formatOllamaError(base, e), e))
        }
    }

    private fun buildTextAttachmentsBlock(attachments: List<ChatAttachment>): String {
        val lines = mutableListOf<String>()
        attachments.forEach { att ->
            when (att.kind) {
                AttachmentKind.TEXT -> {
                    if (!att.textContent.isNullOrBlank()) {
                        val src = if (att.fromAuthorizedFolder) "authorized folder" else "uploaded"
                        lines.add("\n\n--- File ($src): ${att.displayName} ---\n${att.textContent}\n--- End File ---")
                    }
                }
                AttachmentKind.PDF -> {
                    if (!att.textContent.isNullOrBlank()) {
                        val src = if (att.fromAuthorizedFolder) "authorized folder" else "uploaded"
                        lines.add("\n\n--- PDF ($src): ${att.displayName} ---\n${att.textContent}\n--- End PDF ---")
                    }
                }
                AttachmentKind.BINARY -> {
                    val info = "Attached file: ${att.displayName} (${att.mimeType}, ${AttachmentManager.formatSize(att.sizeBytes)})"
                    val extra = att.textContent?.let { "\n$it" }.orEmpty()
                    lines.add("\n\n[$info]$extra")
                }
                else -> Unit
            }
        }
        return lines.joinToString("")
    }

    private fun callOpenAiCompatible(
        providerId: String,
        base: String,
        modelId: String,
        apiKey: String,
        history: List<MessageEntity>,
        systemPrompt: String,
        attachments: List<ChatAttachment>,
        onDelta: (String) -> Unit
    ): AiStreamResult {
        val messages = JSONArray()
        if (systemPrompt.isNotBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        }
        val filtered = history.filter { it.role == "user" || it.role == "assistant" }
        val lastUserIdx = filtered.indexOfLast { it.role == "user" }
        filtered.forEachIndexed { idx, m ->
            if (idx == lastUserIdx && attachments.isNotEmpty()) {
                val textBlock = m.content + buildTextAttachmentsBlock(attachments)
                val images = attachments.filter { it.kind == AttachmentKind.IMAGE && !it.base64Data.isNullOrBlank() }
                    .map { it.mimeType to it.base64Data!! } +
                    attachments.filter { it.kind == AttachmentKind.PDF }
                        .flatMap { it.renderedPageImagesBase64 }
                        .map { "image/jpeg" to it }
                val nonImageBinaryNotes = attachments.filter {
                    it.kind == AttachmentKind.AUDIO || (it.kind == AttachmentKind.PDF && it.textContent.isNullOrBlank() && it.renderedPageImagesBase64.isEmpty())
                }.joinToString("") { "\n[Attached ${it.kind.name.lowercase()}: ${it.displayName} (${it.mimeType}, ${AttachmentManager.formatSize(it.sizeBytes)})]" }
                if (images.isNotEmpty()) {
                    val parts = JSONArray()
                    parts.put(JSONObject().put("type", "text").put("text", textBlock + nonImageBinaryNotes))
                    images.forEach { (imgMime, imgB64) ->
                        parts.put(
                            JSONObject()
                                .put("type", "image_url")
                                .put(
                                    "image_url",
                                    JSONObject().put("url", "data:$imgMime;base64,$imgB64")
                                )
                        )
                    }
                    messages.put(JSONObject().put("role", m.role).put("content", parts))
                } else {
                    messages.put(JSONObject().put("role", m.role).put("content", textBlock + nonImageBinaryNotes))
                }
            } else {
                messages.put(JSONObject().put("role", m.role).put("content", m.content))
            }
        }
        val payload = JSONObject()
            .put("model", modelId)
            .put("messages", messages)
            .put("stream", true)

        val req = Request.Builder()
            .url("$base/chat/completions")
            .apply {
                if (apiKey.isNotBlank()) addHeader("Authorization", "Bearer $apiKey")
                addHeader("Content-Type", "application/json")
            }
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        val sb = StringBuilder()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                val errBody = resp.body?.string().orEmpty().take(300)
                val errMsg = parseError(errBody, resp.message)
                ProviderQuotaTracker.recordResponse(providerId, modelId, resp.code, resp.headers, errMsg)
                return AiStreamResult("", "HTTP ${resp.code}: $errMsg")
            }
            ProviderQuotaTracker.recordResponse(providerId, modelId, resp.code, resp.headers)
            val body = resp.body ?: return AiStreamResult("", "Empty response body")
            BufferedReader(InputStreamReader(body.byteStream())).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    val trimmed = line.trim()
                    if (!trimmed.startsWith("data:")) continue
                    val data = trimmed.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    try {
                        val json = JSONObject(data)
                        val delta = json.optJSONArray("choices")
                            ?.optJSONObject(0)
                            ?.optJSONObject("delta")
                            ?.optString("content")
                            .orEmpty()
                        if (delta.isNotEmpty()) {
                            sb.append(delta)
                            onDelta(sb.toString())
                        }
                    } catch (_: Exception) {
                    }
                }
            }
        }
        return AiStreamResult(sb.toString())
    }

    private fun callAnthropic(
        providerId: String,
        base: String,
        modelId: String,
        apiKey: String,
        history: List<MessageEntity>,
        systemPrompt: String,
        attachments: List<ChatAttachment>,
        onDelta: (String) -> Unit
    ): AiStreamResult {
        val messages = JSONArray()
        val filtered = history.filter { it.role == "user" || it.role == "assistant" }
        val lastUserIdx = filtered.indexOfLast { it.role == "user" }
        filtered.forEachIndexed { idx, m ->
            if (idx == lastUserIdx && attachments.isNotEmpty()) {
                val contentArr = JSONArray()
                val textBlock = m.content + buildTextAttachmentsBlock(attachments) +
                    attachments.filter { it.kind == AttachmentKind.AUDIO }
                        .joinToString("") { "\n[Attached ${it.kind.name.lowercase()}: ${it.displayName} (${it.mimeType})]" }
                val visualBlocks = attachments.filter { it.kind == AttachmentKind.IMAGE && !it.base64Data.isNullOrBlank() }
                    .map { it.mimeType to it.base64Data!! } +
                    attachments.filter { it.kind == AttachmentKind.PDF }
                        .flatMap { it.renderedPageImagesBase64 }
                        .map { "image/jpeg" to it }
                visualBlocks.forEach { (imgMime, imgB64) ->
                    contentArr.put(
                        JSONObject()
                            .put("type", "image")
                            .put(
                                "source",
                                JSONObject()
                                    .put("type", "base64")
                                    .put("media_type", imgMime)
                                    .put("data", imgB64)
                            )
                    )
                }
                contentArr.put(JSONObject().put("type", "text").put("text", textBlock))
                messages.put(JSONObject().put("role", m.role).put("content", contentArr))
            } else {
                messages.put(JSONObject().put("role", m.role).put("content", m.content))
            }
        }
        val payload = JSONObject()
            .put("model", modelId)
            .put("max_tokens", 4096)
            .put("messages", messages)
            .apply { if (systemPrompt.isNotBlank()) put("system", systemPrompt) }

        val req = Request.Builder()
            .url("$base/messages")
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val errMsg = parseError(raw, resp.message)
                ProviderQuotaTracker.recordResponse(providerId, modelId, resp.code, resp.headers, errMsg)
                return AiStreamResult("", "HTTP ${resp.code}: $errMsg")
            }
            ProviderQuotaTracker.recordResponse(providerId, modelId, resp.code, resp.headers)
            val contentArr = JSONObject(raw).optJSONArray("content") ?: JSONArray()
            val sb = StringBuilder()
            for (i in 0 until contentArr.length()) {
                val part = contentArr.optJSONObject(i)
                if (part?.optString("type") == "text") {
                    sb.append(part.optString("text"))
                }
            }
            val text = sb.toString()
            if (text.isNotEmpty()) onDelta(text)
            return AiStreamResult(text)
        }
    }

    private suspend fun callGemini(
        providerId: String,
        base: String,
        modelId: String,
        apiKey: String,
        history: List<MessageEntity>,
        systemPrompt: String,
        attachments: List<ChatAttachment>,
        onDelta: (String) -> Unit
    ): AiStreamResult {
        val contents = JSONArray()
        val filtered = history.filter { it.role == "user" || it.role == "assistant" }
        val lastUserIdx = filtered.indexOfLast { it.role == "user" }
        filtered.forEachIndexed { idx, m ->
            val role = if (m.role == "assistant") "model" else "user"
            val parts = JSONArray()
            if (idx == lastUserIdx && attachments.isNotEmpty()) {
                val textBlock = m.content + buildTextAttachmentsBlock(attachments)
                parts.put(JSONObject().put("text", textBlock))
                attachments.forEach { att ->
                    if ((att.kind == AttachmentKind.IMAGE || att.kind == AttachmentKind.AUDIO || att.kind == AttachmentKind.PDF) &&
                        !att.base64Data.isNullOrBlank()
                    ) {
                        parts.put(
                            JSONObject().put(
                                "inlineData",
                                JSONObject()
                                    .put("mimeType", att.mimeType)
                                    .put("data", att.base64Data)
                            )
                        )
                    }
                }
            } else {
                parts.put(JSONObject().put("text", m.content))
            }
            contents.put(
                JSONObject()
                    .put("role", role)
                    .put("parts", parts)
            )
        }
        val payload = JSONObject().put("contents", contents).apply {
            if (systemPrompt.isNotBlank()) {
                put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                )
            }
        }
        val cleanModel = modelId.removePrefix("models/").trim().ifBlank { "gemini-flash-latest" }
        val firstAttempt = executeGeminiGenerate(providerId, base, cleanModel, apiKey, payload)
        if (firstAttempt.errorCode != 404) {
            if (firstAttempt.text.isNotEmpty()) onDelta(firstAttempt.text)
            return AiStreamResult(firstAttempt.text, firstAttempt.errorMessage)
        }

        // Auto-recover from HTTP 404 (deprecated/retired model) by fetching live models for this key
        val liveModels = fetchGeminiModels(base, apiKey).getOrNull().orEmpty()
        val fallbackModel = liveModels.firstOrNull { it != cleanModel }
            ?: return AiStreamResult("", firstAttempt.errorMessage)

        val retryAttempt = executeGeminiGenerate(providerId, base, fallbackModel, apiKey, payload)
        if (retryAttempt.text.isNotEmpty()) onDelta(retryAttempt.text)
        return AiStreamResult(
            fullText = retryAttempt.text,
            errorMessage = retryAttempt.errorMessage,
            resolvedModelId = if (retryAttempt.errorMessage == null) fallbackModel else null
        )
    }

    private data class GeminiCallOutcome(
        val text: String,
        val errorMessage: String? = null,
        val errorCode: Int? = null
    )

    private fun executeGeminiGenerate(
        providerId: String,
        base: String,
        cleanModel: String,
        apiKey: String,
        payload: JSONObject
    ): GeminiCallOutcome {
        val req = Request.Builder()
            .url("$base/models/$cleanModel:generateContent")
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val errMsg = parseError(raw, resp.message)
                ProviderQuotaTracker.recordResponse(providerId, cleanModel, resp.code, resp.headers, errMsg)
                return GeminiCallOutcome(
                    text = "",
                    errorMessage = "HTTP ${resp.code}: $errMsg",
                    errorCode = resp.code
                )
            }
            ProviderQuotaTracker.recordResponse(providerId, cleanModel, resp.code, resp.headers)
            val json = JSONObject(raw)
            val parts = json.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
            val sb = StringBuilder()
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    if (part.optBoolean("thought", false)) continue
                    val chunk = part.optString("text")
                    if (chunk.isNotEmpty()) sb.append(chunk)
                }
            }
            val text = sb.toString()
            if (text.isBlank()) {
                val blockReason = json.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
                if (blockReason.isNotBlank()) {
                    return GeminiCallOutcome("", "Blocked by safety filter: $blockReason")
                }
            }
            return GeminiCallOutcome(text)
        }
    }

    private fun callOllama(
        providerId: String,
        base: String,
        modelId: String,
        history: List<MessageEntity>,
        systemPrompt: String,
        attachments: List<ChatAttachment>,
        onDelta: (String) -> Unit
    ): AiStreamResult {
        val messages = JSONArray()
        if (systemPrompt.isNotBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        }
        val filtered = history.filter { it.role == "user" || it.role == "assistant" }
        val lastUserIdx = filtered.indexOfLast { it.role == "user" }
        filtered.forEachIndexed { idx, m ->
            if (idx == lastUserIdx && attachments.isNotEmpty()) {
                val textBlock = m.content + buildTextAttachmentsBlock(attachments) +
                    attachments.filter { it.kind == AttachmentKind.AUDIO }
                        .joinToString("") { "\n[Attached ${it.kind.name.lowercase()}: ${it.displayName}]" }
                val msgObj = JSONObject().put("role", m.role).put("content", textBlock)
                val images = attachments.filter { it.kind == AttachmentKind.IMAGE && !it.base64Data.isNullOrBlank() }
                    .map { it.base64Data!! } +
                    attachments.filter { it.kind == AttachmentKind.PDF }
                        .flatMap { it.renderedPageImagesBase64 }
                if (images.isNotEmpty()) {
                    val imgArr = JSONArray()
                    images.forEach { imgArr.put(it) }
                    msgObj.put("images", imgArr)
                }
                messages.put(msgObj)
            } else {
                messages.put(JSONObject().put("role", m.role).put("content", m.content))
            }
        }
        val payload = JSONObject()
            .put("model", modelId)
            .put("messages", messages)
            .put("stream", true)

        val req = Request.Builder()
            .url("$base/api/chat")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        val sb = StringBuilder()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                val errBody = resp.body?.string().orEmpty().take(300)
                val errMsg = parseError(errBody, resp.message)
                ProviderQuotaTracker.recordResponse(providerId, modelId, resp.code, resp.headers, errMsg)
                return AiStreamResult("", "HTTP ${resp.code}: $errMsg")
            }
            ProviderQuotaTracker.recordResponse(providerId, modelId, resp.code, resp.headers)
            val body = resp.body ?: return AiStreamResult("", "Empty response from Ollama")
            BufferedReader(InputStreamReader(body.byteStream())).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    val trimmed = line.trim()
                    if (trimmed.isEmpty()) continue
                    try {
                        val json = JSONObject(trimmed)
                        val chunk = json.optJSONObject("message")?.optString("content").orEmpty()
                        if (chunk.isNotEmpty()) {
                            sb.append(chunk)
                            onDelta(sb.toString())
                        }
                        if (json.optBoolean("done", false)) break
                    } catch (_: Exception) {
                    }
                }
            }
        }
        return AiStreamResult(sb.toString())
    }

    private fun parseError(rawBody: String, fallback: String): String {
        return try {
            val json = JSONObject(rawBody)
            json.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: json.optString("error").takeIf { it.isNotBlank() }
                ?: json.optString("message").takeIf { it.isNotBlank() }
                ?: fallback
        } catch (_: Exception) {
            rawBody.ifBlank { fallback }
        }
    }
}
