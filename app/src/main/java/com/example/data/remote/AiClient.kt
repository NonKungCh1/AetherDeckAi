package com.example.data.remote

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
    val errorMessage: String? = null
)

class AiClient {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun streamChat(
        provider: ProviderConfigEntity,
        modelId: String,
        apiKey: String?,
        history: List<MessageEntity>,
        systemPrompt: String,
        onDelta: (String) -> Unit
    ): AiStreamResult = withContext(Dispatchers.IO) {
        val base = provider.baseUrl.trimEnd('/')
        if (!base.startsWith("http://") && !base.startsWith("https://")) {
            return@withContext AiStreamResult("", "Invalid provider URL (must start with http:// or https://)")
        }
        return@withContext try {
            when (provider.providerType) {
                "anthropic" -> callAnthropic(base, modelId, apiKey.orEmpty(), history, systemPrompt, onDelta)
                "gemini" -> callGemini(base, modelId, apiKey.orEmpty(), history, systemPrompt, onDelta)
                "ollama" -> callOllama(base, modelId, history, systemPrompt, onDelta)
                else -> callOpenAiCompatible(base, modelId, apiKey.orEmpty(), history, systemPrompt, onDelta)
            }
        } catch (e: Exception) {
            AiStreamResult("", e.localizedMessage ?: "Network request failed")
        }
    }

    suspend fun testConnection(
        provider: ProviderConfigEntity,
        apiKey: String?
    ): Result<String> = withContext(Dispatchers.IO) {
        val base = provider.baseUrl.trimEnd('/')
        if (!base.startsWith("http://") && !base.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("Base URL must start with http:// or https://"))
        }
        try {
            val request = when (provider.providerType) {
                "ollama" -> Request.Builder().url("$base/api/tags").get().build()
                "gemini" -> Request.Builder()
                    .url("$base/models?key=${apiKey.orEmpty()}")
                    .get().build()
                "anthropic" -> {
                    val body = JSONObject()
                        .put("model", provider.defaultModel)
                        .put("max_tokens", 8)
                        .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "ping")))
                    Request.Builder()
                        .url("$base/messages")
                        .addHeader("x-api-key", apiKey.orEmpty())
                        .addHeader("anthropic-version", "2023-06-01")
                        .post(body.toString().toRequestBody(jsonMedia))
                        .build()
                }
                else -> Request.Builder()
                    .url("$base/models")
                    .apply { if (!apiKey.isNullOrBlank()) addHeader("Authorization", "Bearer $apiKey") }
                    .get()
                    .build()
            }
            httpClient.newCall(request).execute().use { resp ->
                if (resp.isSuccessful) {
                    Result.success("OK (${resp.code})")
                } else {
                    Result.failure(RuntimeException("HTTP ${resp.code}: ${resp.message}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchOllamaModels(baseUrl: String): Result<List<String>> = withContext(Dispatchers.IO) {
        val base = baseUrl.trimEnd('/')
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
            Result.failure(e)
        }
    }

    private fun callOpenAiCompatible(
        base: String,
        modelId: String,
        apiKey: String,
        history: List<MessageEntity>,
        systemPrompt: String,
        onDelta: (String) -> Unit
    ): AiStreamResult {
        val messages = JSONArray()
        if (systemPrompt.isNotBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        }
        history.filter { it.role == "user" || it.role == "assistant" }.forEach { m ->
            messages.put(JSONObject().put("role", m.role).put("content", m.content))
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
                return AiStreamResult("", "HTTP ${resp.code}: ${parseError(errBody, resp.message)}")
            }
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
        base: String,
        modelId: String,
        apiKey: String,
        history: List<MessageEntity>,
        systemPrompt: String,
        onDelta: (String) -> Unit
    ): AiStreamResult {
        val messages = JSONArray()
        history.filter { it.role == "user" || it.role == "assistant" }.forEach { m ->
            messages.put(JSONObject().put("role", m.role).put("content", m.content))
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
                return AiStreamResult("", "HTTP ${resp.code}: ${parseError(raw, resp.message)}")
            }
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

    private fun callGemini(
        base: String,
        modelId: String,
        apiKey: String,
        history: List<MessageEntity>,
        systemPrompt: String,
        onDelta: (String) -> Unit
    ): AiStreamResult {
        val contents = JSONArray()
        history.filter { it.role == "user" || it.role == "assistant" }.forEach { m ->
            val role = if (m.role == "assistant") "model" else "user"
            contents.put(
                JSONObject()
                    .put("role", role)
                    .put("parts", JSONArray().put(JSONObject().put("text", m.content)))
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
        val cleanModel = modelId.removePrefix("models/")
        val req = Request.Builder()
            .url("$base/models/$cleanModel:generateContent?key=$apiKey")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return AiStreamResult("", "HTTP ${resp.code}: ${parseError(raw, resp.message)}")
            }
            val text = JSONObject(raw)
                .optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                .orEmpty()
            if (text.isNotEmpty()) onDelta(text)
            return AiStreamResult(text)
        }
    }

    private fun callOllama(
        base: String,
        modelId: String,
        history: List<MessageEntity>,
        systemPrompt: String,
        onDelta: (String) -> Unit
    ): AiStreamResult {
        val messages = JSONArray()
        if (systemPrompt.isNotBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        }
        history.filter { it.role == "user" || it.role == "assistant" }.forEach { m ->
            messages.put(JSONObject().put("role", m.role).put("content", m.content))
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
                return AiStreamResult("", "HTTP ${resp.code}: ${parseError(errBody, resp.message)}")
            }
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
