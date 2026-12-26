package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class McpTool(
    val name: String,
    val description: String
)

class McpClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun discoverTools(
        endpointUrl: String,
        authToken: String?
    ): Result<List<McpTool>> = withContext(Dispatchers.IO) {
        val url = endpointUrl.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("Endpoint must start with http:// or https://"))
        }
        try {
            val rpcBody = JSONObject()
                .put("jsonrpc", "2.0")
                .put("id", 1)
                .put("method", "tools/list")
                .put("params", JSONObject())

            val req = Request.Builder()
                .url(url)
                .addHeader("Content-Type", "application/json")
                .addHeader("Accept", "application/json, text/event-stream")
                .apply {
                    if (!authToken.isNullOrBlank()) {
                        addHeader("Authorization", "Bearer $authToken")
                    }
                }
                .post(rpcBody.toString().toRequestBody(jsonMedia))
                .build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(RuntimeException("HTTP ${resp.code}: ${resp.message}"))
                }
                val parsed = parseToolsResponse(raw)
                Result.success(parsed)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseToolsResponse(raw: String): List<McpTool> {
        val jsonText = if (raw.contains("data:")) {
            raw.lines()
                .firstOrNull { it.trim().startsWith("data:") }
                ?.substringAfter("data:")
                ?.trim()
                ?: raw
        } else {
            raw
        }
        val root = JSONObject(jsonText)
        val toolsArray = root.optJSONObject("result")?.optJSONArray("tools")
            ?: root.optJSONArray("tools")
            ?: JSONArray()
        val list = mutableListOf<McpTool>()
        for (i in 0 until toolsArray.length()) {
            val obj = toolsArray.optJSONObject(i) ?: continue
            val name = obj.optString("name").trim()
            if (name.isNotEmpty()) {
                list.add(McpTool(name = name, description = obj.optString("description")))
            }
        }
        return list
    }

    companion object {
        fun encodeToolsJson(tools: List<McpTool>): String {
            val arr = JSONArray()
            tools.forEach { t ->
                arr.put(JSONObject().put("name", t.name).put("description", t.description))
            }
            return arr.toString()
        }

        fun decodeToolsJson(json: String): List<McpTool> {
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val name = o.optString("name")
                    if (name.isBlank()) null else McpTool(name, o.optString("description"))
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}
