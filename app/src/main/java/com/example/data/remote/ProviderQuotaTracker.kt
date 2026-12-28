package com.example.data.remote

import com.example.data.local.ProviderConfigEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class ProviderBalanceInfo(
    val supported: Boolean = false,
    val currency: String = "USD",
    val remaining: Double? = null,
    val used: Double? = null,
    val total: Double? = null,
    val granted: Double? = null,
    val isAvailable: Boolean? = null,
    val limitResetLabel: String? = null,
    val note: String? = null,
    val fetchedAtMs: Long = 0L,
    val error: String? = null
)

data class ProviderQuotaState(
    val providerId: String,
    val lastHttpCode: Int? = null,
    val isRateLimited: Boolean = false,
    val isQuotaExhausted: Boolean = false,
    val lastErrorMessage: String? = null,
    val requestsLimit: Long? = null,
    val requestsRemaining: Long? = null,
    val requestsResetAtMs: Long? = null,
    val requestsResetRaw: String? = null,
    val tokensLimit: Long? = null,
    val tokensRemaining: Long? = null,
    val tokensResetAtMs: Long? = null,
    val tokensResetRaw: String? = null,
    val retryAfterMs: Long? = null,
    val resetAtEpochMs: Long? = null,
    val sessionRequests: Long = 0L,
    val sessionErrors: Long = 0L,
    val sessionInputTokensEst: Long = 0L,
    val sessionOutputTokensEst: Long = 0L,
    val lastRequestAtMs: Long = 0L,
    val lastModelUsed: String? = null,
    val balance: ProviderBalanceInfo? = null,
    val isRefreshingBalance: Boolean = false
) {
    val effectiveResetAtMs: Long?
        get() = listOfNotNull(resetAtEpochMs, requestsResetAtMs, tokensResetAtMs)
            .filter { it > 0L }
            .maxOrNull()
}

object ProviderQuotaTracker {
    private val _states = MutableStateFlow<Map<String, ProviderQuotaState>>(emptyMap())
    val states: StateFlow<Map<String, ProviderQuotaState>> = _states.asStateFlow()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun supportsLiveBalance(provider: ProviderConfigEntity): Boolean {
        val id = provider.id.lowercase(Locale.ROOT)
        val url = provider.baseUrl.lowercase(Locale.ROOT)
        return id == "openrouter" || url.contains("openrouter.ai") ||
            id == "deepseek" || url.contains("api.deepseek.com") ||
            id == "kimi" || url.contains("moonshot.ai") || url.contains("moonshot.cn") ||
            url.contains("siliconflow.")
    }

    fun billingDashboardUrl(provider: ProviderConfigEntity): String? {
        val id = provider.id.lowercase(Locale.ROOT)
        val url = provider.baseUrl.lowercase(Locale.ROOT)
        return when {
            id == "openai" || url.contains("api.openai.com") ->
                "https://platform.openai.com/settings/organization/billing/overview"
            id == "anthropic" || url.contains("api.anthropic.com") ->
                "https://console.anthropic.com/settings/billing"
            id == "gemini" || id == "antigravity" || url.contains("generativelanguage.googleapis.com") ->
                "https://aistudio.google.com/usage"
            id == "openrouter" || url.contains("openrouter.ai") ->
                "https://openrouter.ai/credits"
            id == "groq" || url.contains("api.groq.com") ->
                "https://console.groq.com/settings/limits"
            id == "deepseek" || url.contains("api.deepseek.com") ->
                "https://platform.deepseek.com/usage"
            id == "grok" || url.contains("api.x.ai") ->
                "https://console.x.ai"
            id == "qwen" || url.contains("dashscope") ->
                "https://dashscope.console.aliyun.com/billing"
            id == "kimi" || url.contains("moonshot.ai") ->
                "https://platform.moonshot.ai/console/pay"
            url.contains("moonshot.cn") ->
                "https://platform.moonshot.cn/console/pay"
            id == "opencode" || url.contains("opencode.ai") ->
                "https://opencode.ai"
            url.contains("siliconflow.") ->
                "https://cloud.siliconflow.cn/account/ak"
            else -> null
        }
    }

    fun recordResponse(
        providerId: String,
        modelId: String,
        httpCode: Int,
        headers: Headers,
        errorMessage: String? = null
    ) {
        val now = System.currentTimeMillis()
        val reqLimit = parseLongHeader(headers, "x-ratelimit-limit-requests", "anthropic-ratelimit-requests-limit")
        val reqRem = parseLongHeader(headers, "x-ratelimit-remaining-requests", "anthropic-ratelimit-requests-remaining")
        val reqResetRaw = firstHeader(headers, "x-ratelimit-reset-requests", "anthropic-ratelimit-requests-reset")
        val reqResetMs = reqResetRaw?.let { parseResetToEpochMs(it, now) }

        val tokLimit = parseLongHeader(headers, "x-ratelimit-limit-tokens", "anthropic-ratelimit-tokens-limit")
        val tokRem = parseLongHeader(headers, "x-ratelimit-remaining-tokens", "anthropic-ratelimit-tokens-remaining")
        val tokResetRaw = firstHeader(headers, "x-ratelimit-reset-tokens", "anthropic-ratelimit-tokens-reset")
        val tokResetMs = tokResetRaw?.let { parseResetToEpochMs(it, now) }

        val retryAfterRaw = firstHeader(headers, "retry-after")
        val retryAfterEpochMs = retryAfterRaw?.let { parseResetToEpochMs(it, now) }
        val retryAfterDeltaMs = retryAfterEpochMs?.let { (it - now).coerceAtLeast(0L) }

        val parsedErrorResetMs = errorMessage?.let { extractResetFromErrorText(it, now) }
        val rateLimited = httpCode == 429 || (reqRem == 0L) || (tokRem == 0L)
        val exhausted = httpCode == 402 ||
            (errorMessage?.contains("insufficient", ignoreCase = true) == true) ||
            (errorMessage?.contains("quota", ignoreCase = true) == true && httpCode in listOf(402, 429)) ||
            (errorMessage?.contains("credit", ignoreCase = true) == true && httpCode == 402)

        val bestResetMs = listOfNotNull(
            retryAfterEpochMs,
            parsedErrorResetMs,
            if (reqRem == 0L) reqResetMs else null,
            if (tokRem == 0L) tokResetMs else null,
            if (rateLimited) reqResetMs ?: tokResetMs else null
        ).maxOrNull()

        _states.update { current ->
            val prev = current[providerId] ?: ProviderQuotaState(providerId = providerId)
            val isError = httpCode !in 200..299
            current + (providerId to prev.copy(
                lastHttpCode = httpCode,
                isRateLimited = rateLimited,
                isQuotaExhausted = exhausted,
                lastErrorMessage = if (isError) errorMessage?.take(240) else null,
                requestsLimit = reqLimit ?: prev.requestsLimit,
                requestsRemaining = reqRem ?: prev.requestsRemaining,
                requestsResetAtMs = reqResetMs ?: prev.requestsResetAtMs,
                requestsResetRaw = reqResetRaw ?: prev.requestsResetRaw,
                tokensLimit = tokLimit ?: prev.tokensLimit,
                tokensRemaining = tokRem ?: prev.tokensRemaining,
                tokensResetAtMs = tokResetMs ?: prev.tokensResetAtMs,
                tokensResetRaw = tokResetRaw ?: prev.tokensResetRaw,
                retryAfterMs = if (isError) retryAfterDeltaMs else null,
                resetAtEpochMs = if (isError || rateLimited) bestResetMs ?: prev.resetAtEpochMs else null,
                lastRequestAtMs = now,
                lastModelUsed = modelId
            ))
        }
    }

    fun recordUsageEstimate(
        providerId: String,
        modelId: String,
        inputChars: Int,
        outputChars: Int,
        isError: Boolean
    ) {
        val now = System.currentTimeMillis()
        val inTok = (inputChars / 4L).coerceAtLeast(if (inputChars > 0) 1L else 0L)
        val outTok = (outputChars / 4L).coerceAtLeast(if (outputChars > 0) 1L else 0L)
        _states.update { current ->
            val prev = current[providerId] ?: ProviderQuotaState(providerId = providerId)
            current + (providerId to prev.copy(
                sessionRequests = prev.sessionRequests + 1L,
                sessionErrors = prev.sessionErrors + if (isError) 1L else 0L,
                sessionInputTokensEst = prev.sessionInputTokensEst + inTok,
                sessionOutputTokensEst = prev.sessionOutputTokensEst + outTok,
                lastRequestAtMs = now,
                lastModelUsed = modelId
            ))
        }
    }

    suspend fun refreshLiveBalance(
        provider: ProviderConfigEntity,
        apiKey: String?
    ): ProviderBalanceInfo = withContext(Dispatchers.IO) {
        val pid = provider.id
        if (!supportsLiveBalance(provider)) {
            val info = ProviderBalanceInfo(
                supported = false,
                note = "unsupported",
                fetchedAtMs = System.currentTimeMillis()
            )
            updateBalance(pid, info, refreshing = false)
            return@withContext info
        }
        val cleanKey = apiKey.orEmpty().trim()
        if (cleanKey.isBlank()) {
            val info = ProviderBalanceInfo(
                supported = true,
                error = "missing_key",
                fetchedAtMs = System.currentTimeMillis()
            )
            updateBalance(pid, info, refreshing = false)
            return@withContext info
        }

        _states.update { current ->
            val prev = current[pid] ?: ProviderQuotaState(providerId = pid)
            current + (pid to prev.copy(isRefreshingBalance = true))
        }

        val info = runCatching {
            val id = provider.id.lowercase(Locale.ROOT)
            val base = provider.baseUrl.trim().trimEnd('/')
            val url = base.lowercase(Locale.ROOT)
            when {
                id == "openrouter" || url.contains("openrouter.ai") ->
                    fetchOpenRouterBalance(cleanKey)
                id == "deepseek" || url.contains("api.deepseek.com") ->
                    fetchDeepSeekBalance(cleanKey)
                id == "kimi" || url.contains("moonshot.ai") || url.contains("moonshot.cn") ->
                    fetchMoonshotBalance(base, cleanKey)
                url.contains("siliconflow.") ->
                    fetchSiliconFlowBalance(base, cleanKey)
                else -> ProviderBalanceInfo(supported = false, fetchedAtMs = System.currentTimeMillis())
            }
        }.getOrElse { e ->
            ProviderBalanceInfo(
                supported = true,
                error = e.localizedMessage?.take(180) ?: "Request failed",
                fetchedAtMs = System.currentTimeMillis()
            )
        }
        updateBalance(pid, info, refreshing = false)
        info
    }

    private fun updateBalance(providerId: String, info: ProviderBalanceInfo, refreshing: Boolean) {
        _states.update { current ->
            val prev = current[providerId] ?: ProviderQuotaState(providerId = providerId)
            current + (providerId to prev.copy(balance = info, isRefreshingBalance = refreshing))
        }
    }

    private fun fetchOpenRouterBalance(apiKey: String): ProviderBalanceInfo {
        val now = System.currentTimeMillis()
        val creditsReq = Request.Builder()
            .url("https://openrouter.ai/api/v1/credits")
            .addHeader("Authorization", "Bearer $apiKey")
            .get()
            .build()
        var totalCredits: Double? = null
        var totalUsage: Double? = null
        var creditsErr: String? = null

        httpClient.newCall(creditsReq).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (resp.isSuccessful) {
                val data = JSONObject(raw).optJSONObject("data")
                if (data != null) {
                    totalCredits = data.optDoubleOrNull("total_credits")
                    totalUsage = data.optDoubleOrNull("total_usage")
                }
            } else {
                creditsErr = "HTTP ${resp.code}"
            }
        }

        // Also query /api/v1/key for per-key limit & reset cadence
        var limit: Double? = null
        var limitRemaining: Double? = null
        var limitReset: String? = null
        var usage: Double? = null
        val keyReq = Request.Builder()
            .url("https://openrouter.ai/api/v1/key")
            .addHeader("Authorization", "Bearer $apiKey")
            .get()
            .build()
        runCatching {
            httpClient.newCall(keyReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val data = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")
                    if (data != null) {
                        limit = data.optDoubleOrNull("limit")
                        limitRemaining = data.optDoubleOrNull("limit_remaining")
                        usage = data.optDoubleOrNull("usage")
                        limitReset = data.optString("limit_reset").takeIf { it.isNotBlank() && it != "null" }
                    }
                } else if (creditsErr != null) {
                    creditsErr = "HTTP ${resp.code}"
                }
            }
        }

        val computedTotal = totalCredits ?: limit
        val computedUsed = totalUsage ?: usage
        val computedRem = limitRemaining ?: if (totalCredits != null && totalUsage != null) {
            (totalCredits - totalUsage).coerceAtLeast(0.0)
        } else null

        if (computedTotal == null && computedUsed == null && computedRem == null) {
            return ProviderBalanceInfo(
                supported = true,
                error = creditsErr ?: "No credit fields returned",
                fetchedAtMs = now
            )
        }

        return ProviderBalanceInfo(
            supported = true,
            currency = "USD",
            remaining = computedRem,
            used = computedUsed,
            total = computedTotal,
            isAvailable = computedRem?.let { it > 0.0 },
            limitResetLabel = limitReset,
            fetchedAtMs = now
        )
    }

    private fun fetchDeepSeekBalance(apiKey: String): ProviderBalanceInfo {
        val now = System.currentTimeMillis()
        val req = Request.Builder()
            .url("https://api.deepseek.com/user/balance")
            .addHeader("Authorization", "Bearer $apiKey")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return ProviderBalanceInfo(supported = true, error = "HTTP ${resp.code}", fetchedAtMs = now)
            }
            val json = JSONObject(raw)
            val isAvail = json.optBoolean("is_available", true)
            val arr = json.optJSONArray("balance_infos")
            val first = arr?.optJSONObject(0)
            val currency = first?.optString("currency").orEmpty().ifBlank { "USD" }
            val totalBal = first?.optString("total_balance")?.toDoubleOrNull()
            val grantedBal = first?.optString("granted_balance")?.toDoubleOrNull()
            val toppedUp = first?.optString("topped_up_balance")?.toDoubleOrNull()
            return ProviderBalanceInfo(
                supported = true,
                currency = currency,
                remaining = totalBal,
                total = if (grantedBal != null && toppedUp != null) grantedBal + toppedUp else totalBal,
                granted = grantedBal,
                isAvailable = isAvail,
                fetchedAtMs = now
            )
        }
    }

    private fun fetchMoonshotBalance(base: String, apiKey: String): ProviderBalanceInfo {
        val now = System.currentTimeMillis()
        val endpoint = "${base.trimEnd('/')}/users/me/balance"
        val req = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer $apiKey")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return ProviderBalanceInfo(supported = true, error = "HTTP ${resp.code}", fetchedAtMs = now)
            }
            val data = JSONObject(raw).optJSONObject("data")
            val avail = data?.optDoubleOrNull("available_balance")
            val voucher = data?.optDoubleOrNull("voucher_balance")
            val cash = data?.optDoubleOrNull("cash_balance")
            val currency = if (base.contains(".cn", ignoreCase = true)) "CNY" else "USD"
            return ProviderBalanceInfo(
                supported = true,
                currency = currency,
                remaining = avail,
                granted = voucher,
                total = if (cash != null && voucher != null) cash + voucher else avail,
                isAvailable = avail?.let { it > 0.0 },
                fetchedAtMs = now
            )
        }
    }

    private fun fetchSiliconFlowBalance(base: String, apiKey: String): ProviderBalanceInfo {
        val now = System.currentTimeMillis()
        val endpoint = "${base.trimEnd('/')}/user/info"
        val req = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer $apiKey")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return ProviderBalanceInfo(supported = true, error = "HTTP ${resp.code}", fetchedAtMs = now)
            }
            val data = JSONObject(raw).optJSONObject("data")
            val totalBal = data?.optString("totalBalance")?.toDoubleOrNull()
                ?: data?.optString("balance")?.toDoubleOrNull()
            val granted = data?.optString("balance")?.toDoubleOrNull()
            return ProviderBalanceInfo(
                supported = true,
                currency = "CNY",
                remaining = totalBal,
                granted = granted,
                isAvailable = totalBal?.let { it > 0.0 },
                fetchedAtMs = now
            )
        }
    }

    private fun firstHeader(headers: Headers, vararg names: String): String? {
        for (name in names) {
            val v = headers[name]?.trim()
            if (!v.isNullOrBlank()) return v
        }
        return null
    }

    private fun parseLongHeader(headers: Headers, vararg names: String): Long? {
        val raw = firstHeader(headers, *names) ?: return null
        return raw.toLongOrNull() ?: raw.toDoubleOrNull()?.toLong()
    }

    private fun JSONObject.optDoubleOrNull(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val v = optDouble(key, Double.NaN)
        return if (v.isNaN() || v.isInfinite()) null else v
    }

    internal fun parseResetToEpochMs(raw: String, nowMs: Long): Long? {
        val value = raw.trim()
        if (value.isEmpty()) return null

        // 1. Plain numeric seconds (e.g. "retry-after: 42" or unix epoch >= 1_000_000_000)
        value.toDoubleOrNull()?.let { num ->
            return if (num >= 1_000_000_000.0) {
                (num * 1000.0).toLong()
            } else {
                nowMs + (num * 1000.0).toLong().coerceAtLeast(0L)
            }
        }

        // 2. Duration strings like "1h23m45s", "6m0s", "500ms", "12.5s"
        val durRegex = Regex("""(?:(\d+)d)?(?:(\d+)h)?(?:(\d+)m(?!s))?(?:(\d+(?:\.\d+)?)s)?(?:(\d+)ms)?""")
        val match = durRegex.matchEntire(value.lowercase(Locale.ROOT).replace(" ", ""))
        if (match != null && match.value.isNotEmpty()) {
            val days = match.groupValues[1].toLongOrNull() ?: 0L
            val hours = match.groupValues[2].toLongOrNull() ?: 0L
            val mins = match.groupValues[3].toLongOrNull() ?: 0L
            val secs = match.groupValues[4].toDoubleOrNull() ?: 0.0
            val ms = match.groupValues[5].toLongOrNull() ?: 0L
            val totalMs = days * 86_400_000L + hours * 3_600_000L + mins * 60_000L + (secs * 1000.0).toLong() + ms
            if (totalMs > 0L) return nowMs + totalMs
        }

        // 3. ISO-8601 UTC timestamp (e.g. Anthropic "2026-12-28T13:15:00Z")
        val isoPatterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssX"
        )
        for (pattern in isoPatterns) {
            runCatching {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                fmt.parse(value)?.time
            }.getOrNull()?.let { return it }
        }

        // 4. HTTP-date (RFC 1123, e.g. "Wed, 21 Oct 2015 07:28:00 GMT")
        runCatching {
            val fmt = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US)
            fmt.parse(value)?.time
        }.getOrNull()?.let { return it }

        return null
    }

    private fun extractResetFromErrorText(msg: String, nowMs: Long): Long? {
        val secMatch = Regex("""(?:try again in|retry in|reset in|retry after)\s+([0-9]+(?:\.[0-9]+)?)\s*(ms|s|sec|seconds|m|min|minutes|h|hr|hours)""", RegexOption.IGNORE_CASE)
            .find(msg) ?: return null
        val amount = secMatch.groupValues[1].toDoubleOrNull() ?: return null
        val unit = secMatch.groupValues[2].lowercase(Locale.ROOT)
        val mult = when {
            unit == "ms" -> 1L
            unit.startsWith("s") -> 1_000L
            unit.startsWith("m") -> 60_000L
            unit.startsWith("h") -> 3_600_000L
            else -> 1_000L
        }
        return nowMs + (amount * mult).toLong()
    }

    fun formatCountdown(targetEpochMs: Long, nowMs: Long, isThai: Boolean): String {
        val diffMs = targetEpochMs - nowMs
        if (diffMs <= 0L) return if (isThai) "รีเซ็ตแล้ว — ลองส่งอีกครั้งได้" else "Reset — ready to retry"
        val totalSec = (diffMs + 999L) / 1000L
        val days = totalSec / 86400
        val hours = (totalSec % 86400) / 3600
        val mins = (totalSec % 3600) / 60
        val secs = totalSec % 60
        val parts = buildList {
            if (days > 0) add(if (isThai) "${days} วัน" else "${days}d")
            if (hours > 0) add(if (isThai) "${hours} ชม." else "${hours}h")
            if (mins > 0) add(if (isThai) "${mins} นาที" else "${mins}m")
            if (days == 0L && hours == 0L) add(if (isThai) "${secs} วินาที" else "${secs}s")
        }
        val joined = parts.joinToString(" ")
        return if (isThai) "รีเซ็ตในอีก $joined" else "Resets in $joined"
    }

    fun formatExactTime(epochMs: Long): String {
        val fmt = SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault())
        return fmt.format(epochMs)
    }

    fun formatMoney(amount: Double, currency: String): String {
        val symbol = when (currency.uppercase(Locale.ROOT)) {
            "USD" -> "$"
            "CNY", "RMB" -> "¥"
            "EUR" -> "€"
            "THB" -> "฿"
            else -> "$currency "
        }
        return "$symbol${String.format(Locale.US, if (kotlin.math.abs(amount) < 0.1) "%.4f" else "%.2f", amount)}"
    }
}
