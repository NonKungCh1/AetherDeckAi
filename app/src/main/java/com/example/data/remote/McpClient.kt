package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit

data class McpTool(
    val name: String,
    val description: String
)

sealed interface McpDiscoverResult {
    data class Success(val tools: List<McpTool>) : McpDiscoverResult
    data class AuthRequired(val authUrl: String, val message: String) : McpDiscoverResult
    data class Error(val message: String) : McpDiscoverResult
}

class McpClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun discoverTools(
        endpointUrl: String,
        authToken: String?,
        presetType: String = "custom"
    ): McpDiscoverResult = withContext(Dispatchers.IO) {
        val url = endpointUrl.trim()
        if (!isSafeWebUrl(url)) {
            return@withContext McpDiscoverResult.Error("Endpoint must start with http:// or https://")
        }
        val cleanToken = authToken?.trim()?.takeIf { it.isNotEmpty() }

        try {
            // 1. Streamable HTTP handshake: initialize -> notifications/initialized -> tools/list
            val initParams = JSONObject()
                .put("protocolVersion", "2025-03-26")
                .put("capabilities", JSONObject())
                .put(
                    "clientInfo",
                    JSONObject()
                        .put("name", "AetherDeckAi")
                        .put("version", "2.3.1-bata")
                )
            val initResp = sendJsonRpc(
                url = url,
                method = "initialize",
                params = initParams,
                authToken = cleanToken,
                sessionId = null
            )

            if (initResp.code == 401 || initResp.code == 403) {
                val authUrl = resolveAuthUrl(
                    endpointUrl = url,
                    presetType = presetType,
                    wwwAuthenticate = initResp.wwwAuthenticate,
                    responseBody = initResp.body
                )
                return@withContext McpDiscoverResult.AuthRequired(
                    authUrl = authUrl,
                    message = "HTTP ${initResp.code}: ${extractErrorMessage(initResp.body).ifBlank { initResp.message.ifBlank { "Authorization required" } }}"
                )
            }

            if (initResp.isSuccessful) {
                val initErr = extractRpcErrorMessage(initResp.body)
                if (initErr != null && isAuthErrorText(initErr)) {
                    return@withContext McpDiscoverResult.AuthRequired(
                        authUrl = resolveAuthUrl(url, presetType, initResp.wwwAuthenticate, initResp.body),
                        message = initErr
                    )
                }
                val embeddedAuth = extractAuthUrlFromJson(initResp.body)
                if (embeddedAuth != null && !initResp.body.contains("\"serverInfo\"") && !initResp.body.contains("\"capabilities\"")) {
                    return@withContext McpDiscoverResult.AuthRequired(
                        authUrl = embeddedAuth,
                        message = "Token or web authorization required"
                    )
                }

                val sessionId = initResp.sessionId
                // Best-effort initialized notification required by MCP Streamable HTTP spec
                runCatching {
                    sendNotification(
                        url = url,
                        method = "notifications/initialized",
                        authToken = cleanToken,
                        sessionId = sessionId
                    )
                }

                val listResp = sendJsonRpc(
                    url = url,
                    method = "tools/list",
                    params = JSONObject(),
                    authToken = cleanToken,
                    sessionId = sessionId
                )
                if (listResp.code == 401 || listResp.code == 403) {
                    return@withContext McpDiscoverResult.AuthRequired(
                        authUrl = resolveAuthUrl(url, presetType, listResp.wwwAuthenticate, listResp.body),
                        message = "HTTP ${listResp.code}: ${listResp.message.ifBlank { "Authorization required" }}"
                    )
                }
                if (listResp.isSuccessful) {
                    val rpcErr = extractRpcErrorMessage(listResp.body)
                    if (rpcErr != null) {
                        if (isAuthErrorText(rpcErr)) {
                            return@withContext McpDiscoverResult.AuthRequired(
                                authUrl = resolveAuthUrl(url, presetType, listResp.wwwAuthenticate, listResp.body),
                                message = rpcErr
                            )
                        }
                        return@withContext McpDiscoverResult.Error(rpcErr)
                    }
                    return@withContext McpDiscoverResult.Success(parseToolsResponse(listResp.body))
                }
                return@withContext McpDiscoverResult.Error(
                    "tools/list failed: HTTP ${listResp.code} ${extractErrorMessage(listResp.body).ifBlank { listResp.message }}"
                )
            }

            // 2. Fallback for stateless MCP servers that expect direct tools/list without initialize
            val firstResp = sendJsonRpc(
                url = url,
                method = "tools/list",
                params = JSONObject(),
                authToken = cleanToken,
                sessionId = null
            )
            if (firstResp.code == 401 || firstResp.code == 403) {
                val authUrl = resolveAuthUrl(
                    endpointUrl = url,
                    presetType = presetType,
                    wwwAuthenticate = firstResp.wwwAuthenticate,
                    responseBody = firstResp.body
                )
                return@withContext McpDiscoverResult.AuthRequired(
                    authUrl = authUrl,
                    message = "HTTP ${firstResp.code}: ${extractErrorMessage(firstResp.body).ifBlank { firstResp.message.ifBlank { "Authorization required" } }}"
                )
            }
            if (firstResp.isSuccessful) {
                val rpcErr = extractRpcErrorMessage(firstResp.body)
                if (rpcErr != null) {
                    return@withContext if (isAuthErrorText(rpcErr)) {
                        McpDiscoverResult.AuthRequired(
                            authUrl = resolveAuthUrl(url, presetType, firstResp.wwwAuthenticate, firstResp.body),
                            message = rpcErr
                        )
                    } else {
                        McpDiscoverResult.Error(rpcErr)
                    }
                }
                val embeddedAuth = extractAuthUrlFromJson(firstResp.body)
                if (embeddedAuth != null && !firstResp.body.contains("\"tools\"")) {
                    return@withContext McpDiscoverResult.AuthRequired(
                        authUrl = embeddedAuth,
                        message = "Web authorization required"
                    )
                }
                return@withContext McpDiscoverResult.Success(parseToolsResponse(firstResp.body))
            }

            val bodyAuth = extractAuthUrlFromJson(initResp.body) ?: extractAuthUrlFromJson(firstResp.body)
            if (bodyAuth != null && isUsableConnectUrl(bodyAuth)) {
                return@withContext McpDiscoverResult.AuthRequired(
                    authUrl = bodyAuth,
                    message = "HTTP ${initResp.code}: ${initResp.message}"
                )
            }

            val detail = extractErrorMessage(initResp.body).ifBlank {
                extractErrorMessage(firstResp.body).ifBlank {
                    initResp.message.ifBlank { "Connection failed" }
                }
            }
            McpDiscoverResult.Error("HTTP ${initResp.code}: $detail")
        } catch (e: Exception) {
            McpDiscoverResult.Error(e.localizedMessage ?: "Connection failed")
        }
    }

    suspend fun callTool(
        endpointUrl: String,
        authToken: String?,
        toolName: String,
        argumentsJson: String = "{}"
    ): Result<String> = withContext(Dispatchers.IO) {
        val url = endpointUrl.trim()
        if (!isSafeWebUrl(url)) {
            return@withContext Result.failure(IllegalArgumentException("Endpoint must start with http:// or https://"))
        }
        val cleanName = toolName.trim()
        if (cleanName.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Tool name is required"))
        }
        val cleanToken = authToken?.trim()?.takeIf { it.isNotEmpty() }
        val argsObj = runCatching {
            val raw = argumentsJson.trim()
            if (raw.isEmpty()) JSONObject() else JSONObject(raw)
        }.getOrElse {
            return@withContext Result.failure(IllegalArgumentException("Arguments must be valid JSON object"))
        }

        runCatching {
            // Negotiate session if supported
            val initParams = JSONObject()
                .put("protocolVersion", "2025-03-26")
                .put("capabilities", JSONObject())
                .put(
                    "clientInfo",
                    JSONObject()
                        .put("name", "AetherDeckAi")
                        .put("version", "2.3.1-bata")
                )
            val initResp = runCatching {
                sendJsonRpc(url, "initialize", initParams, cleanToken, null)
            }.getOrNull()
            val sessionId = if (initResp != null && initResp.isSuccessful) initResp.sessionId else null
            if (initResp != null && initResp.isSuccessful) {
                runCatching {
                    sendNotification(url, "notifications/initialized", cleanToken, sessionId)
                }
            }

            val callParams = JSONObject()
                .put("name", cleanName)
                .put("arguments", argsObj)
            val resp = sendJsonRpc(url, "tools/call", callParams, cleanToken, sessionId)
            if (!resp.isSuccessful) {
                val detail = extractErrorMessage(resp.body).ifBlank { resp.message }
                error("HTTP ${resp.code}: $detail")
            }
            val rpcErr = extractRpcErrorMessage(resp.body)
            if (rpcErr != null) error(rpcErr)
            formatToolCallResult(resp.body)
        }
    }

    private fun formatToolCallResult(raw: String): String {
        val text = extractJsonPayload(raw).trim()
        if (!text.startsWith("{")) return raw.ifBlank { "(empty result)" }
        return runCatching {
            val root = JSONObject(text)
            val result = root.optJSONObject("result") ?: return text
            val isErr = result.optBoolean("isError", false)
            val contentArr = result.optJSONArray("content")
            val formatted = if (contentArr != null && contentArr.length() > 0) {
                buildString {
                    for (i in 0 until contentArr.length()) {
                        val item = contentArr.optJSONObject(i) ?: continue
                        val t = item.optString("text")
                        if (t.isNotBlank()) {
                            if (isNotEmpty()) appendLine("\n")
                            append(t)
                        } else if (item.has("resource")) {
                            if (isNotEmpty()) appendLine("\n")
                            append(item.optJSONObject("resource")?.toString(2).orEmpty())
                        } else {
                            if (isNotEmpty()) appendLine("\n")
                            append(item.toString(2))
                        }
                    }
                }.ifBlank { result.toString(2) }
            } else {
                result.toString(2)
            }
            if (isErr) "⚠️ Tool returned error:\n$formatted" else formatted
        }.getOrElse { raw }
    }

    private data class RpcHttpResponse(
        val code: Int,
        val message: String,
        val isSuccessful: Boolean,
        val body: String,
        val wwwAuthenticate: String?,
        val sessionId: String?
    )

    private fun sendJsonRpc(
        url: String,
        method: String,
        params: JSONObject,
        authToken: String?,
        sessionId: String?
    ): RpcHttpResponse {
        val rpcBody = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", 1)
            .put("method", method)
            .put("params", params)

        val req = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "application/json, text/event-stream")
            .apply {
                if (!authToken.isNullOrBlank()) {
                    addHeader("Authorization", "Bearer $authToken")
                }
                if (!sessionId.isNullOrBlank()) {
                    addHeader("Mcp-Session-Id", sessionId)
                }
            }
            .post(rpcBody.toString().toRequestBody(jsonMedia))
            .build()

        return client.newCall(req).execute().use { resp ->
            RpcHttpResponse(
                code = resp.code,
                message = resp.message,
                isSuccessful = resp.isSuccessful,
                body = resp.body?.string().orEmpty(),
                wwwAuthenticate = resp.header("WWW-Authenticate"),
                sessionId = resp.header("Mcp-Session-Id")
            )
        }
    }

    private fun sendNotification(
        url: String,
        method: String,
        authToken: String?,
        sessionId: String?
    ) {
        val rpcBody = JSONObject()
            .put("jsonrpc", "2.0")
            .put("method", method)
        val req = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "application/json, text/event-stream")
            .apply {
                if (!authToken.isNullOrBlank()) {
                    addHeader("Authorization", "Bearer $authToken")
                }
                if (!sessionId.isNullOrBlank()) {
                    addHeader("Mcp-Session-Id", sessionId)
                }
            }
            .post(rpcBody.toString().toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { /* consume & close */ }
    }

    private fun isAuthErrorText(message: String): Boolean {
        val lower = message.lowercase()
        return "unauthorized" in lower || "unauthenticated" in lower || "forbidden" in lower ||
            "invalid token" in lower || "bad credentials" in lower || "401" in lower || "403" in lower ||
            "missing token" in lower || "access token" in lower
    }

    private fun extractRpcErrorMessage(raw: String): String? {
        val text = extractJsonPayload(raw).trim()
        if (!text.startsWith("{")) return null
        return runCatching {
            val root = JSONObject(text)
            val err = root.optJSONObject("error") ?: return null
            err.optString("message").ifBlank { err.toString() }
        }.getOrNull()
    }

    private fun extractErrorMessage(raw: String): String {
        val text = extractJsonPayload(raw).trim()
        if (text.isEmpty()) return ""
        if (text.startsWith("{")) {
            val msg = runCatching {
                val obj = JSONObject(text)
                obj.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                    ?: obj.optString("message").takeIf { it.isNotBlank() }
                    ?: obj.optString("error_description").takeIf { it.isNotBlank() }
                    ?: obj.optString("error").takeIf { it.isNotBlank() && !it.startsWith("{") }
            }.getOrNull()
            if (!msg.isNullOrBlank()) return msg.take(180)
        }
        return text.replace(Regex("\\s+"), " ").take(140)
    }

    private fun resolveAuthUrl(
        endpointUrl: String,
        presetType: String,
        wwwAuthenticate: String?,
        responseBody: String
    ): String {
        extractAuthUrlFromJson(responseBody)?.takeIf { isUsableConnectUrl(it) }?.let { return it }

        if (!wwwAuthenticate.isNullOrBlank()) {
            val directAuth = Regex("""(?:authorization_uri|auth_uri|authorization_url)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(wwwAuthenticate)?.groupValues?.getOrNull(1)
            if (isUsableConnectUrl(directAuth)) return directAuth!!

            val metadataUrl = Regex("""resource_metadata=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(wwwAuthenticate)?.groupValues?.getOrNull(1)
            if (isSafeWebUrl(metadataUrl)) {
                discoverOAuthEndpointFromMetadata(metadataUrl!!)?.takeIf { isUsableConnectUrl(it) }?.let { return it }
            }
        }

        return fallbackConnectUrl(presetType, endpointUrl) ?: endpointUrl
    }

    private fun isUsableConnectUrl(url: String?): Boolean {
        if (!isSafeWebUrl(url)) return false
        val clean = url!!.trim().lowercase()
        if (clean.contains("/oauth/authorize") || clean.contains("/oauth2/authorize")) {
            return clean.contains("client_id=")
        }
        return true
    }

    private fun discoverOAuthEndpointFromMetadata(metadataUrl: String): String? {
        return try {
            val json = httpGetString(metadataUrl) ?: return null
            val obj = JSONObject(json)
            val direct = obj.optString("authorization_endpoint").trim()
            if (isUsableConnectUrl(direct)) return direct

            val servers = obj.optJSONArray("authorization_servers")
            val firstServer = servers?.optString(0)?.trim()?.trimEnd('/')
            if (isSafeWebUrl(firstServer)) {
                fetchAuthorizationEndpointFromServer("$firstServer/.well-known/oauth-authorization-server")
                    ?.takeIf { isUsableConnectUrl(it) }?.let { return it }
                fetchAuthorizationEndpointFromServer("$firstServer/.well-known/openid-configuration")
                    ?.takeIf { isUsableConnectUrl(it) }?.let { return it }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchAuthorizationEndpointFromServer(wellKnownUrl: String): String? {
        return try {
            val json = httpGetString(wellKnownUrl) ?: return null
            val obj = JSONObject(json)
            val authEp = obj.optString("authorization_endpoint").trim()
            if (isUsableConnectUrl(authEp)) return authEp
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun httpGetString(url: String): String? {
        if (!isSafeWebUrl(url)) return null
        return try {
            val req = Request.Builder()
                .url(url)
                .addHeader("Accept", "application/json")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractAuthUrlFromJson(raw: String): String? {
        val text = extractJsonPayload(raw).trim()
        if (!text.startsWith("{")) return null
        return try {
            val root = JSONObject(text)
            val candidates = listOf(
                root.optString("authorization_url"),
                root.optString("auth_url"),
                root.optString("authUrl"),
                root.optString("login_url"),
                root.optString("loginUrl"),
                root.optString("connect_url"),
                root.optString("connectUrl"),
                root.optJSONObject("error")?.optString("authorization_url").orEmpty(),
                root.optJSONObject("error")?.optString("auth_url").orEmpty(),
                root.optJSONObject("error")?.optString("url").orEmpty(),
                root.optJSONObject("result")?.optString("authorization_url").orEmpty(),
                root.optJSONObject("result")?.optString("authUrl").orEmpty()
            )
            candidates.firstOrNull { isUsableConnectUrl(it.trim()) }?.trim()
        } catch (_: Exception) {
            null
        }
    }

    private fun extractJsonPayload(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) return trimmed
        if (!raw.contains("data:")) return raw
        val dataLines = raw.lines()
            .map { it.trim() }
            .filter { it.startsWith("data:") }
            .map { it.removePrefix("data:").trim() }
            .filter { it.isNotEmpty() && it != "[DONE]" && it.startsWith("{") }
        if (dataLines.isEmpty()) return raw
        return dataLines.lastOrNull {
            it.contains("\"tools\"") || it.contains("\"result\"") || it.contains("\"error\"")
        } ?: dataLines.last()
    }

    private fun parseToolsResponse(raw: String): List<McpTool> {
        val jsonText = extractJsonPayload(raw).trim()
        if (jsonText.isEmpty() || !jsonText.startsWith("{")) return emptyList()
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
        fun isSafeWebUrl(url: String?): Boolean {
            if (url.isNullOrBlank()) return false
            val trimmed = url.trim()
            return try {
                val uri = URI(trimmed)
                val scheme = uri.scheme?.lowercase()
                (scheme == "https" || scheme == "http") && !uri.host.isNullOrBlank()
            } catch (_: Exception) {
                false
            }
        }

        fun extractOrigin(url: String): String? {
            return try {
                val uri = URI(url.trim())
                val scheme = uri.scheme?.lowercase() ?: return null
                val host = uri.host ?: return null
                if (scheme != "https" && scheme != "http") return null
                val port = if (uri.port != -1) ":${uri.port}" else ""
                "$scheme://$host$port"
            } catch (_: Exception) {
                null
            }
        }

        fun presetEndpoint(presetType: String): String? = when (presetType.lowercase()) {
            "github" -> "https://api.githubcopilot.com/mcp/"
            "supabase" -> "https://mcp.supabase.com/mcp"
            "vercel" -> "https://mcp.vercel.com"
            else -> null
        }

        fun commandSlug(name: String, presetType: String): String {
            return when (presetType.lowercase()) {
                "github", "supabase", "vercel" -> presetType.lowercase()
                else -> name.lowercase()
                    .replace(Regex("[^a-z0-9]+"), "-")
                    .trim('-')
                    .ifBlank { "mcp" }
                    .take(20)
            }
        }

        fun skillCommandSlug(name: String): String {
            val ascii = name.trim().lowercase()
                .replace(Regex("\\s+"), "-")
                .replace(Regex("[^a-z0-9ก-๙_-]+"), "")
                .trim('-', '_')
            return ascii.ifBlank { "skill" }.take(24)
        }

        fun estimateTokens(text: String): Int = (text.length / 4).coerceAtLeast(if (text.isBlank()) 0 else 1)

        data class SuggestedMcpTemplate(
            val name: String,
            val presetType: String,
            val endpointUrl: String,
            val description: String,
            val authGuideUrl: String?,
            val authHint: String,
            val isRecognized: Boolean
        )

        val popularMcpCatalog: List<SuggestedMcpTemplate> = listOf(
            SuggestedMcpTemplate(
                name = "Notion MCP",
                presetType = "notion",
                endpointUrl = "https://mcp.notion.com/mcp",
                description = "อ่าน/ค้นหา/สร้างหน้าและฐานข้อมูลใน Notion ของคุณ",
                authGuideUrl = "https://www.notion.so/profile/integrations",
                authHint = "เข้าสู่ระบบ Notion หรือสร้าง Internal Integration Token",
                isRecognized = true
            ),
            SuggestedMcpTemplate(
                name = "Linear MCP",
                presetType = "linear",
                endpointUrl = "https://mcp.linear.app/mcp",
                description = "จัดการ issues, projects และ sprint ใน Linear",
                authGuideUrl = "https://linear.app/settings/api",
                authHint = "เข้าสู่ระบบ Linear แล้วสร้าง Personal API Key",
                isRecognized = true
            ),
            SuggestedMcpTemplate(
                name = "Stripe MCP",
                presetType = "stripe",
                endpointUrl = "https://mcp.stripe.com",
                description = "ดูข้อมูลลูกค้า รายการชำระเงิน และสร้างลิงก์จ่ายเงิน Stripe",
                authGuideUrl = "https://dashboard.stripe.com/apikeys",
                authHint = "เข้าสู่ระบบ Stripe Dashboard เพื่อคัดลอก API Key",
                isRecognized = true
            ),
            SuggestedMcpTemplate(
                name = "Figma MCP",
                presetType = "figma",
                endpointUrl = "https://mcp.figma.com/mcp",
                description = "อ่านโครงสร้างไฟล์ดีไซน์ คอมโพเนนต์ และสไตล์จาก Figma",
                authGuideUrl = "https://www.figma.com/developers/api#access-tokens",
                authHint = "เข้าสู่ระบบ Figma แล้วสร้าง Personal Access Token",
                isRecognized = true
            ),
            SuggestedMcpTemplate(
                name = "Sentry MCP",
                presetType = "sentry",
                endpointUrl = "https://mcp.sentry.dev/mcp",
                description = "ตรวจสอบ error, issue และ stack trace จาก Sentry",
                authGuideUrl = "https://sentry.io/settings/account/api/auth-tokens/",
                authHint = "เข้าสู่ระบบ Sentry เพื่อสร้าง Auth Token",
                isRecognized = true
            ),
            SuggestedMcpTemplate(
                name = "Cloudflare MCP",
                presetType = "cloudflare",
                endpointUrl = "https://docs.mcp.cloudflare.com/mcp",
                description = "จัดการ Workers, KV, R2, DNS และเอกสาร Cloudflare",
                authGuideUrl = "https://dash.cloudflare.com/profile/api-tokens",
                authHint = "เข้าสู่ระบบ Cloudflare แล้วสร้าง API Token (หรือใช้แบบ Docs ได้เลย)",
                isRecognized = true
            ),
            SuggestedMcpTemplate(
                name = "Hugging Face MCP",
                presetType = "huggingface",
                endpointUrl = "https://huggingface.co/mcp",
                description = "ค้นหาโมเดล, datasets และ Spaces บน Hugging Face",
                authGuideUrl = "https://huggingface.co/settings/tokens",
                authHint = "เข้าสู่ระบบ Hugging Face แล้วสร้าง Access Token",
                isRecognized = true
            ),
            SuggestedMcpTemplate(
                name = "Context7 MCP",
                presetType = "context7",
                endpointUrl = "https://mcp.context7.com/mcp",
                description = "ดึงเอกสารไลบรารีและโค้ดเวอร์ชันล่าสุดให้ AI",
                authGuideUrl = "https://context7.com",
                authHint = "ใช้งานได้ทันที หรือใส่ API Key จาก Context7 หากต้องการโควต้าเพิ่ม",
                isRecognized = true
            ),
            SuggestedMcpTemplate(
                name = "Atlassian MCP",
                presetType = "atlassian",
                endpointUrl = "https://mcp.atlassian.com/v1/mcp",
                description = "เชื่อม Jira และ Confluence เพื่อค้นหาและจัดการงาน",
                authGuideUrl = "https://id.atlassian.com/manage-profile/security/api-tokens",
                authHint = "เข้าสู่ระบบ Atlassian แล้วสร้าง API Token",
                isRecognized = true
            ),
            SuggestedMcpTemplate(
                name = "Slack MCP",
                presetType = "slack",
                endpointUrl = "https://mcp.slack.com/mcp",
                description = "อ่านและส่งข้อความในช่อง Slack ของทีม",
                authGuideUrl = "https://api.slack.com/apps",
                authHint = "เข้าสู่ระบบ Slack API เพื่อสร้าง Bot/User Token",
                isRecognized = true
            ),
            SuggestedMcpTemplate(
                name = "PostHog MCP",
                presetType = "posthog",
                endpointUrl = "https://mcp.posthog.com/mcp",
                description = "ดูข้อมูล Analytics, Events และ Feature Flags จาก PostHog",
                authGuideUrl = "https://app.posthog.com/settings/user-api-keys",
                authHint = "เข้าสู่ระบบ PostHog เพื่อสร้าง Personal API Key",
                isRecognized = true
            ),
            SuggestedMcpTemplate(
                name = "Firecrawl MCP",
                presetType = "firecrawl",
                endpointUrl = "https://mcp.firecrawl.dev/mcp",
                description = "ดึงข้อมูลเว็บไซต์และแปลงเป็น Markdown ให้ AI อ่าน",
                authGuideUrl = "https://www.firecrawl.dev/app/api-keys",
                authHint = "เข้าสู่ระบบ Firecrawl แล้วสร้าง API Key",
                isRecognized = true
            ),
            SuggestedMcpTemplate(
                name = "Tavily MCP",
                presetType = "tavily",
                endpointUrl = "https://mcp.tavily.com/mcp",
                description = "ค้นหาเว็บแบบเรียลไทม์สำหรับ AI Agent",
                authGuideUrl = "https://app.tavily.com/home",
                authHint = "เข้าสู่ระบบ Tavily เพื่อคัดลอก API Key",
                isRecognized = true
            ),
            SuggestedMcpTemplate(
                name = "Exa Search MCP",
                presetType = "exa",
                endpointUrl = "https://mcp.exa.ai/mcp",
                description = "ค้นหาข้อมูลเชิงความหมายจากเว็บด้วย Exa AI",
                authGuideUrl = "https://dashboard.exa.ai/api-keys",
                authHint = "เข้าสู่ระบบ Exa Dashboard เพื่อสร้าง API Key",
                isRecognized = true
            ),
            SuggestedMcpTemplate(
                name = "PayPal MCP",
                presetType = "paypal",
                endpointUrl = "https://mcp.paypal.com/mcp",
                description = "ดูรายการธุรกรรม ใบแจ้งหนี้ และยอดขาย PayPal",
                authGuideUrl = "https://developer.paypal.com/dashboard/applications",
                authHint = "เข้าสู่ระบบ PayPal Developer เพื่อรับ Access Token",
                isRecognized = true
            ),
            SuggestedMcpTemplate(
                name = "GitHub MCP",
                presetType = "github",
                endpointUrl = "https://api.githubcopilot.com/mcp/",
                description = "จัดการ repos, PRs, issues และ GitHub Actions",
                authGuideUrl = "https://github.com/settings/tokens/new?description=AetherDeckAi+MCP&scopes=repo,read:org",
                authHint = "สร้าง GitHub Personal Access Token (PAT)",
                isRecognized = true
            ),
            SuggestedMcpTemplate(
                name = "Supabase MCP",
                presetType = "supabase",
                endpointUrl = "https://mcp.supabase.com/mcp",
                description = "จัดการฐานข้อมูล SQL, Auth และ Storage บน Supabase",
                authGuideUrl = "https://supabase.com/dashboard/account/tokens",
                authHint = "เข้าสู่ระบบ Supabase แล้วสร้าง Access Token",
                isRecognized = true
            ),
            SuggestedMcpTemplate(
                name = "Vercel MCP",
                presetType = "vercel",
                endpointUrl = "https://mcp.vercel.com",
                description = "จัดการ Deployments, Projects และ Logs บน Vercel",
                authGuideUrl = "https://vercel.com/account/settings/tokens",
                authHint = "เข้าสู่ระบบ Vercel แล้วสร้าง Access Token",
                isRecognized = true
            )
        )

        fun suggestMcpFromQuery(rawInput: String): SuggestedMcpTemplate {
            val trimmed = rawInput.trim()
            val cleaned = trimmed
                .replace(Regex("(อยากเชื่อม|ต้องการเชื่อม|เชื่อม|สร้าง|เพิ่ม|ใช้|ต่อ|mcp|server|ตัวนี้|ให้หน่อย|please|connect|add|create)", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            val lower = trimmed.lowercase()

            // If user pasted a direct http(s) URL
            val urlMatch = Regex("https?://[^\\s]+", RegexOption.IGNORE_CASE).find(trimmed)?.value?.trimEnd('.', ',', ')')
            if (urlMatch != null && isSafeWebUrl(urlMatch)) {
                val host = runCatching { URI(urlMatch).host.orEmpty() }.getOrDefault("")
                val byHost = popularMcpCatalog.firstOrNull { tpl ->
                    val tplHost = runCatching { URI(tpl.endpointUrl).host.orEmpty() }.getOrDefault("")
                    tplHost.isNotBlank() && host.contains(tplHost.removePrefix("mcp."), ignoreCase = true)
                }
                val label = byHost?.name ?: host.removePrefix("www.").removePrefix("mcp.")
                    .substringBefore('.').replaceFirstChar { it.uppercase() }.ifBlank { "Custom" } + " MCP"
                return SuggestedMcpTemplate(
                    name = label,
                    presetType = byHost?.presetType ?: "custom",
                    endpointUrl = urlMatch,
                    description = byHost?.description ?: "เซิร์ฟเวอร์ MCP แบบกำหนดเอง ($host)",
                    authGuideUrl = byHost?.authGuideUrl ?: extractOrigin(urlMatch),
                    authHint = byHost?.authHint ?: "ใส่ API Key / Bearer Token (ถ้าเซิร์ฟเวอร์ต้องการยืนยันตัวตน)",
                    isRecognized = byHost != null
                )
            }

            // Match known catalog entries by keyword (check popularMcpCatalog then full McpCatalog)
            val matched = popularMcpCatalog.firstOrNull { tpl ->
                val p = tpl.presetType.lowercase()
                p in lower ||
                    tpl.name.removeSuffix(" MCP").lowercase() in lower ||
                    (p == "atlassian" && ("jira" in lower || "confluence" in lower)) ||
                    (p == "huggingface" && ("hf" in lower.split(" ") || "hugging" in lower)) ||
                    (p == "exa" && "exa" in lower)
            }
            if (matched != null) return matched

            val catMatch = McpCatalog.items.firstOrNull { item ->
                val p = item.presetType.lowercase().replace('_', ' ')
                item.name.lowercase() in lower ||
                    (p.length >= 3 && p in lower) ||
                    item.presetType.lowercase() in lower
            }
            if (catMatch != null) {
                return SuggestedMcpTemplate(
                    name = catMatch.name,
                    presetType = catMatch.presetType,
                    endpointUrl = catMatch.endpointUrl,
                    description = catMatch.descriptionTh,
                    authGuideUrl = catMatch.authGuideUrl,
                    authHint = catMatch.authHintTh,
                    isRecognized = true
                )
            }

            // Fallback: build a ready-to-customize template for ANY requested service
            val displayName = cleaned.ifBlank { trimmed }.take(36).ifBlank { "Custom" }
                .replaceFirstChar { it.uppercase() }
            val safeHostSlug = displayName.lowercase()
                .replace(Regex("[^a-z0-9]+"), "")
                .ifBlank { "custom" }
                .take(24)
            val searchQuery = java.net.URLEncoder.encode("$displayName MCP server endpoint api key", "UTF-8")
            return SuggestedMcpTemplate(
                name = if (displayName.endsWith("MCP", ignoreCase = true)) displayName else "$displayName MCP",
                presetType = "custom",
                endpointUrl = "https://mcp.$safeHostSlug.com/mcp",
                description = "MCP ที่สร้างเองสำหรับ $displayName — ตรวจสอบ URL ปลายทางและใส่ API Key หรือเข้าสู่ระบบ",
                authGuideUrl = "https://www.google.com/search?q=$searchQuery",
                authHint = "กดค้นหา URL / Token Page ของ $displayName แล้วใส่ Endpoint และ API Key",
                isRecognized = false
            )
        }

        fun fallbackConnectUrl(presetType: String, endpointUrl: String): String? {
            val lower = endpointUrl.lowercase()
            McpCatalog.findMatch(presetType, "", endpointUrl)?.authGuideUrl?.let { return it }
            popularMcpCatalog.firstOrNull {
                (presetType != "custom" && it.presetType.equals(presetType, ignoreCase = true)) ||
                    (it.presetType != "custom" && it.presetType in lower)
            }?.authGuideUrl?.let { return it }
            return when {
                presetType == "github" || "github" in lower ->
                    "https://github.com/settings/tokens/new?description=AetherDeckAi+MCP&scopes=repo,read:org"
                presetType == "supabase" || "supabase.com" in lower ->
                    "https://supabase.com/dashboard/account/tokens"
                presetType == "vercel" || "vercel.com" in lower ->
                    "https://vercel.com/account/settings/tokens"
                else -> extractOrigin(endpointUrl)?.takeIf { isSafeWebUrl(it) }
            }
        }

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
