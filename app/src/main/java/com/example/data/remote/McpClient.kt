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
            val firstResp = sendJsonRpc(
                url = url,
                method = "tools/list",
                params = JSONObject(),
                authToken = cleanToken,
                sessionId = null
            )

            // Handle auth required (401/403)
            if (firstResp.code == 401 || firstResp.code == 403) {
                val authUrl = resolveAuthUrl(
                    endpointUrl = url,
                    presetType = presetType,
                    wwwAuthenticate = firstResp.wwwAuthenticate,
                    responseBody = firstResp.body
                )
                return@withContext McpDiscoverResult.AuthRequired(
                    authUrl = authUrl,
                    message = "HTTP ${firstResp.code}: ${firstResp.message.ifBlank { "Authorization required" }}"
                )
            }

            // If server returns success, check for embedded auth_url or tools list
            if (firstResp.isSuccessful) {
                val embeddedAuth = extractAuthUrlFromJson(firstResp.body)
                if (embeddedAuth != null && !firstResp.body.contains("\"tools\"")) {
                    return@withContext McpDiscoverResult.AuthRequired(
                        authUrl = embeddedAuth,
                        message = "Web authorization required"
                    )
                }
                val parsed = parseToolsResponse(firstResp.body)
                return@withContext McpDiscoverResult.Success(parsed)
            }

            // Retry once with Streamable HTTP initialize handshake for servers needing Mcp-Session-Id
            if (firstResp.code in listOf(400, 404, 406, 415)) {
                val initParams = JSONObject()
                    .put("protocolVersion", "2025-03-26")
                    .put("capabilities", JSONObject())
                    .put(
                        "clientInfo",
                        JSONObject()
                            .put("name", "AetherDeckAi")
                            .put("version", "1.9.0-bata")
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
                        message = "HTTP ${initResp.code}: ${initResp.message.ifBlank { "Authorization required" }}"
                    )
                }
                if (initResp.isSuccessful) {
                    val sessionId = initResp.sessionId
                    val listResp = sendJsonRpc(
                        url = url,
                        method = "tools/list",
                        params = JSONObject(),
                        authToken = cleanToken,
                        sessionId = sessionId
                    )
                    if (listResp.isSuccessful) {
                        return@withContext McpDiscoverResult.Success(parseToolsResponse(listResp.body))
                    }
                    // Initialized cleanly even if server exposes no tools/list endpoint
                    return@withContext McpDiscoverResult.Success(emptyList())
                }
            }

            // Check if non-2xx body contains an auth link
            val bodyAuth = extractAuthUrlFromJson(firstResp.body)
            if (bodyAuth != null) {
                return@withContext McpDiscoverResult.AuthRequired(
                    authUrl = bodyAuth,
                    message = "HTTP ${firstResp.code}: ${firstResp.message}"
                )
            }

            McpDiscoverResult.Error("HTTP ${firstResp.code}: ${firstResp.message.ifBlank { "Connection failed" }}")
        } catch (e: Exception) {
            McpDiscoverResult.Error(e.localizedMessage ?: "Connection failed")
        }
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

    private fun resolveAuthUrl(
        endpointUrl: String,
        presetType: String,
        wwwAuthenticate: String?,
        responseBody: String
    ): String {
        // 1. Direct URL inside JSON response
        extractAuthUrlFromJson(responseBody)?.let { return it }

        // 2. Direct authorization_uri / auth_uri inside WWW-Authenticate header
        if (!wwwAuthenticate.isNullOrBlank()) {
            val directAuth = Regex("""(?:authorization_uri|auth_uri|authorization_url)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(wwwAuthenticate)?.groupValues?.getOrNull(1)
            if (isSafeWebUrl(directAuth)) return directAuth!!

            // 3. RFC 9728 resource_metadata URL in WWW-Authenticate header
            val metadataUrl = Regex("""resource_metadata=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(wwwAuthenticate)?.groupValues?.getOrNull(1)
            if (isSafeWebUrl(metadataUrl)) {
                discoverOAuthEndpointFromMetadata(metadataUrl!!)?.let { return it }
            }
        }

        // 4. Probe origin /.well-known/oauth-protected-resource
        val origin = extractOrigin(endpointUrl)
        if (origin != null) {
            discoverOAuthEndpointFromMetadata("$origin/.well-known/oauth-protected-resource")?.let { return it }
            fetchAuthorizationEndpointFromServer("$origin/.well-known/oauth-authorization-server")?.let { return it }
        }

        // 5. Well-known preset connect page or safe endpoint origin
        return fallbackConnectUrl(presetType, endpointUrl) ?: endpointUrl
    }

    private fun discoverOAuthEndpointFromMetadata(metadataUrl: String): String? {
        return try {
            val json = httpGetString(metadataUrl) ?: return null
            val obj = JSONObject(json)
            val direct = obj.optString("authorization_endpoint").trim()
            if (isSafeWebUrl(direct)) return direct

            val servers = obj.optJSONArray("authorization_servers")
            val firstServer = servers?.optString(0)?.trim()?.trimEnd('/')
            if (isSafeWebUrl(firstServer)) {
                fetchAuthorizationEndpointFromServer("$firstServer/.well-known/oauth-authorization-server")
                    ?.let { return it }
                fetchAuthorizationEndpointFromServer("$firstServer/.well-known/openid-configuration")
                    ?.let { return it }
                return firstServer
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
            if (isSafeWebUrl(authEp)) return authEp
            val regEp = obj.optString("registration_endpoint").trim()
            if (isSafeWebUrl(regEp)) return regEp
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
            candidates.firstOrNull { isSafeWebUrl(it.trim()) }?.trim()
        } catch (_: Exception) {
            null
        }
    }

    private fun extractJsonPayload(raw: String): String {
        return if (raw.contains("data:")) {
            raw.lines()
                .firstOrNull { it.trim().startsWith("data:") }
                ?.substringAfter("data:")
                ?.trim()
                ?: raw
        } else {
            raw
        }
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

        fun fallbackConnectUrl(presetType: String, endpointUrl: String): String? {
            val lower = endpointUrl.lowercase()
            return when {
                presetType == "github" || "github" in lower -> "https://github.com/settings/tokens"
                presetType == "supabase" || "supabase.com" in lower -> "https://supabase.com/dashboard/account/tokens"
                presetType == "vercel" || "vercel.com" in lower -> "https://vercel.com/account/tokens"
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
