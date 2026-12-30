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
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class DesktopHealthStatus(
    val ok: Boolean,
    val version: String,
    val accountEmail: String,
    val extensionConnected: Boolean,
    val platform: String,
    val error: String? = null
)

data class SyncedProviderPayload(
    val id: String,
    val name: String,
    val providerType: String,
    val baseUrl: String,
    val defaultModel: String,
    val models: List<String>,
    val apiKey: String? = null
)

object DesktopBridgeClient {
    private const val DEFAULT_PORT = 4789
    private const val MOBILE_VERSION = "2.4.0-bata"
    private const val MAX_SYNC_MODELS = 1000

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun Request.Builder.addBridgeHeaders(
        base: String,
        token: String,
        accountEmail: String
    ): Request.Builder {
        addHeader("Authorization", "Bearer ${token.trim()}")
        addHeader("X-AetherDeck-Mobile-Version", MOBILE_VERSION)
        if (accountEmail.isNotBlank()) {
            addHeader("X-AetherDeck-Account", accountEmail.trim())
        }
        if (base.contains("ngrok", ignoreCase = true)) {
            addHeader("ngrok-skip-browser-warning", "true")
        }
        return this
    }

    fun isRemoteHttpsUrl(raw: String): Boolean = normalizeUrl(raw).startsWith("https://", ignoreCase = true)

    fun normalizeUrl(raw: String): String {
        var clean = raw.trim()
        if (clean.isBlank()) return ""
        if (!clean.startsWith("http://", true) && !clean.startsWith("https://", true)) {
            clean = if (clean.contains(".trycloudflare.com", true) ||
                clean.contains(".ts.net", true) ||
                clean.contains(".ngrok", true)
            ) {
                "https://$clean"
            } else {
                "http://$clean"
            }
        }
        return runCatching {
            val uri = URI(clean)
            val host = uri.host
            if (!host.isNullOrBlank() && uri.port == -1 && uri.scheme.equals("http", true)) {
                val path = uri.rawPath.orEmpty().trimEnd('/')
                "http://$host:$DEFAULT_PORT$path"
            } else {
                clean.trimEnd('/')
            }
        }.getOrDefault(clean.trimEnd('/'))
    }

    suspend fun checkStatus(
        baseUrl: String,
        token: String,
        accountEmail: String
    ): DesktopHealthStatus = withContext(Dispatchers.IO) {
        val base = normalizeUrl(baseUrl)
        if (base.isBlank()) {
            return@withContext DesktopHealthStatus(false, "", "", false, "", "ยังไม่ได้กรอก URL ของคอม")
        }
        if (token.isBlank()) {
            return@withContext DesktopHealthStatus(false, "", "", false, "", "กรุณาใส่ Pairing Token (ad_...) จากโปรแกรมคอม")
        }
        runCatching {
            val req = Request.Builder()
                .url("$base/api/status")
                .addBridgeHeaders(base, token, accountEmail)
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val err = runCatching { JSONObject(raw).optString("error") }.getOrNull().orEmpty()
                        .ifBlank { "HTTP ${resp.code}" }
                    return@withContext DesktopHealthStatus(false, "", "", false, "", err)
                }
                val json = JSONObject(raw)
                DesktopHealthStatus(
                    ok = json.optBoolean("ok", true),
                    version = json.optString("version", "unknown"),
                    accountEmail = json.optString("accountEmail", ""),
                    extensionConnected = json.optBoolean("extensionConnected", false),
                    platform = json.optString("platform", "")
                )
            }
        }.getOrElse { e ->
            val msg = e.localizedMessage ?: "เชื่อมต่อไม่สำเร็จ"
            val isRemote = base.startsWith("https://", ignoreCase = true)
            val friendly = when {
                msg.contains("failed to connect", true) || msg.contains("timeout", true) || msg.contains("refused", true) || msg.contains("Unable to resolve host", true) ->
                    if (isRemote) {
                        "ต่อไม่ถึง Remote Tunnel $base — ตรวจว่าเปิดโปรแกรมคอมและเปิด Remote Tunnel (Cloudflare/Tailscale/ngrok) อยู่"
                    } else {
                        "ต่อไม่ถึง $base — ตรวจว่าเปิดโปรแกรมคอมแล้ว, มือถืออยู่ Wi-Fi เดียวกัน, หรือใช้ Remote Tunnel HTTPS หากอยู่คนละเน็ต"
                    }
                else -> msg
            }
            DesktopHealthStatus(false, "", "", false, "", friendly)
        }
    }

    suspend fun pushAiSync(
        baseUrl: String,
        token: String,
        accountEmail: String,
        activeProviderId: String,
        activeModelId: String,
        providers: List<SyncedProviderPayload>
    ): Result<Int> = withContext(Dispatchers.IO) {
        val base = normalizeUrl(baseUrl)
        if (base.isBlank() || token.isBlank()) {
            return@withContext Result.failure(IllegalStateException("ยังไม่ได้ตั้งค่า PC Companion"))
        }
        runCatching {
            val provArray = JSONArray()
            providers.forEach { p ->
                val obj = JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("providerType", p.providerType)
                    .put("baseUrl", p.baseUrl)
                    .put("defaultModel", p.defaultModel)
                    .put("models", JSONArray(p.models.distinct().take(MAX_SYNC_MODELS)))
                if (!p.apiKey.isNullOrBlank()) {
                    obj.put("apiKey", p.apiKey.trim())
                }
                provArray.put(obj)
            }
            val payload = JSONObject()
                .put("mobileVersion", MOBILE_VERSION)
                .put("activeProviderId", activeProviderId)
                .put("activeModelId", activeModelId)
                .put("providers", provArray)

            val req = Request.Builder()
                .url("$base/api/sync/ai")
                .addBridgeHeaders(base, token, accountEmail)
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val err = runCatching { JSONObject(raw).optString("error") }.getOrNull().orEmpty()
                        .ifBlank { "HTTP ${resp.code}" }
                    error(err)
                }
                val totalModels = runCatching { JSONObject(raw).optInt("modelCount", 0) }.getOrDefault(0)
                totalModels
            }
        }
    }

    suspend fun executeCommand(
        baseUrl: String,
        token: String,
        accountEmail: String,
        action: String,
        args: JSONObject
    ): Result<String> = withContext(Dispatchers.IO) {
        val base = normalizeUrl(baseUrl)
        if (base.isBlank() || token.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Desktop Bridge URL or Pairing Token is missing"))
        }
        runCatching {
            val act = action.trim().lowercase()
            val reqBuilder = when (act) {
                "search_files" -> {
                    val q = URLEncoder.encode(args.optString("query").ifBlank { args.optString("q") }, "UTF-8")
                    Request.Builder().url("$base/api/files/search?q=$q").get()
                }
                "read_file" -> {
                    val p = URLEncoder.encode(args.optString("path"), "UTF-8")
                    Request.Builder().url("$base/api/files/read?path=$p").get()
                }
                "write_file" -> {
                    val body = JSONObject()
                        .put("path", args.optString("path"))
                        .put("content", args.optString("content"))
                    Request.Builder().url("$base/api/files/write")
                        .post(body.toString().toRequestBody(jsonMedia))
                }
                "zip_files", "zip" -> {
                    val body = JSONObject()
                        .put("sources", args.optJSONArray("sources") ?: JSONArray().apply {
                            val single = args.optString("source").ifBlank { args.optString("path") }
                            if (single.isNotBlank()) put(single)
                        })
                        .put("output", args.optString("output").ifBlank { args.optString("zipPath") })
                    Request.Builder().url("$base/api/files/zip")
                        .post(body.toString().toRequestBody(jsonMedia))
                }
                "unzip_file", "unzip", "extract_zip" -> {
                    val body = JSONObject()
                        .put("zipPath", args.optString("zipPath").ifBlank { args.optString("path") })
                        .put("destDir", args.optString("destDir").ifBlank { args.optString("output") })
                    Request.Builder().url("$base/api/files/unzip")
                        .post(body.toString().toRequestBody(jsonMedia))
                }
                "open_url" -> {
                    val body = JSONObject().put("url", args.optString("url"))
                    Request.Builder().url("$base/api/open-url")
                        .post(body.toString().toRequestBody(jsonMedia))
                }
                "open_app" -> {
                    val body = JSONObject().put("app", args.optString("app").ifBlank { args.optString("name") })
                    Request.Builder().url("$base/api/open-app")
                        .post(body.toString().toRequestBody(jsonMedia))
                }
                "browser", "browser_command" -> {
                    Request.Builder().url("$base/api/browser/command")
                        .post(args.toString().toRequestBody(jsonMedia))
                }
                else -> error("Unknown desktop action: $action")
            }
            reqBuilder.addBridgeHeaders(base, token, accountEmail)
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val err = runCatching { JSONObject(raw).optString("error") }.getOrNull().orEmpty()
                        .ifBlank { "HTTP ${resp.code}" }
                    error(err)
                }
                raw.take(6_000)
            }
        }
    }
}
