package com.example.data.remote

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val notes: String,
    val apkDownloadUrl: String?,
    val htmlUrl: String,
    val sizeBytes: Long
)

sealed interface UpdateCheckResult {
    data object UpToDate : UpdateCheckResult
    data class UpdateAvailable(val release: AppReleaseInfo) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

/**
 * Handles checking GitHub Releases for newer AetherDeckAi versions,
 * downloading verified APK assets safely to app cache, checking
 * unknown-app installation permission, and launching the system installer.
 */
class AppUpdateManager(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val extraDownloadHosts = java.util.concurrent.CopyOnWriteArraySet<String>()

    private val downloadClient = client.newBuilder()
        .addNetworkInterceptor { chain ->
            val reqUrl = chain.request().url.toString()
            if (!isAllowedHttpsUrl(reqUrl, ALLOWED_DOWNLOAD_HOSTS + extraDownloadHosts)) {
                throw SecurityException("Blocked redirect to untrusted host")
            }
            chain.proceed(chain.request())
        }
        .build()

    suspend fun checkForUpdates(sourceInput: String, currentVersion: String): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            val trimmed = sourceInput.trim()
            if (trimmed.isBlank()) {
                val manifestResult = checkWebsiteManifest(DEFAULT_UPDATE_MANIFEST_URL, currentVersion)
                if (manifestResult !is UpdateCheckResult.Error) {
                    return@withContext manifestResult
                }
                return@withContext checkGithubReleases(DEFAULT_GITHUB_REPO, currentVersion)
            }

            val manifestUrl = normalizeWebsiteManifestUrl(trimmed)
            if (manifestUrl != null) {
                return@withContext checkWebsiteManifest(manifestUrl, currentVersion)
            }

            val slug = normalizeRepoSlug(trimmed)
                ?: return@withContext UpdateCheckResult.Error("Invalid update source (use https:// website URL or GitHub owner/repo)")

            return@withContext checkGithubReleases("${slug.first}/${slug.second}", currentVersion)
        }

    private fun checkGithubReleases(repoSlug: String, currentVersion: String): UpdateCheckResult {
        val slug = normalizeRepoSlug(repoSlug)
            ?: return UpdateCheckResult.Error("Invalid GitHub repo")
        val apiUrl = "https://api.github.com/repos/${slug.first}/${slug.second}/releases?per_page=10"
        return runCatching {
            val req = Request.Builder()
                .url(apiUrl)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "AetherDeckAi-Updater/$currentVersion")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return when (resp.code) {
                        404 -> UpdateCheckResult.Error("ไม่พบเวอร์ชันใหม่ในเซิร์ฟเวอร์อัปเดต (404)")
                        403 -> UpdateCheckResult.Error("ถึงขีดจำกัดการตรวจสอบอัปเดตชั่วคราว (403)")
                        else -> UpdateCheckResult.Error("ตรวจสอบอัปเดตไม่สำเร็จ (HTTP ${resp.code})")
                    }
                }

                val body = resp.body?.string().orEmpty()
                if (body.length > MAX_JSON_BYTES) {
                    return UpdateCheckResult.Error("Release response too large")
                }

                val releases = JSONArray(body)
                var bestRelease: AppReleaseInfo? = null

                for (i in 0 until releases.length()) {
                    val obj = releases.optJSONObject(i) ?: continue
                    if (obj.optBoolean("draft", false)) continue
                    val tag = obj.optString("tag_name").trim()
                    if (tag.isBlank()) continue
                    val version = tag.removePrefix("v").removePrefix("V").trim()
                    if (compareVersions(currentVersion, version) <= 0) continue

                    val candidate = parseReleaseObject(obj, tag, version)
                    if (bestRelease == null || compareVersions(bestRelease.versionName, candidate.versionName) < 0) {
                        bestRelease = candidate
                    }
                }

                if (bestRelease != null) {
                    UpdateCheckResult.UpdateAvailable(bestRelease)
                } else {
                    UpdateCheckResult.UpToDate
                }
            }
        }.getOrElse { e ->
            UpdateCheckResult.Error(e.localizedMessage ?: "Network error while checking updates")
        }
    }

    private fun checkWebsiteManifest(manifestUrl: String, currentVersion: String): UpdateCheckResult {
        return runCatching {
            val req = Request.Builder()
                .url(manifestUrl)
                .header("Accept", "application/json")
                .header("Cache-Control", "no-cache")
                .header("User-Agent", "AetherDeckAi-Updater/$currentVersion")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return when (resp.code) {
                        404 -> UpdateCheckResult.Error("Update manifest not found at updates.json (404)")
                        else -> UpdateCheckResult.Error("Website update check failed (HTTP ${resp.code})")
                    }
                }
                val body = resp.body?.string().orEmpty()
                if (body.length > MAX_JSON_BYTES) {
                    return UpdateCheckResult.Error("Update manifest response too large")
                }

                val root = JSONObject(body)
                val androidObj = root.optJSONObject("android")
                    ?: return UpdateCheckResult.Error("Manifest is missing 'android' section")
                val latestVersion = androidObj.optString("version").removePrefix("v").removePrefix("V").trim()
                if (latestVersion.isBlank()) {
                    return UpdateCheckResult.Error("Manifest is missing 'android.version'")
                }
                if (compareVersions(currentVersion, latestVersion) <= 0) {
                    return UpdateCheckResult.UpToDate
                }

                val manifestHost = Uri.parse(manifestUrl).host?.lowercase().orEmpty()
                val allowedHosts = if (manifestHost.isNotBlank()) {
                    ALLOWED_DOWNLOAD_HOSTS + manifestHost
                } else {
                    ALLOWED_DOWNLOAD_HOSTS
                }

                val resolvedApkUrl = resolveRelativeHttpsUrl(manifestUrl, androidObj.optString("downloadUrl"))
                    ?.takeIf { isAllowedHttpsUrl(it, allowedHosts) }
                val resolvedPageUrl = resolveRelativeHttpsUrl(manifestUrl, androidObj.optString("pageUrl"))
                    ?.takeIf { isAllowedHttpsUrl(it, allowedHosts + ALLOWED_PAGE_HOSTS) }
                    ?: resolveRelativeHttpsUrl(manifestUrl, "./")
                    ?: manifestUrl

                if (resolvedApkUrl != null) {
                    Uri.parse(resolvedApkUrl).host?.lowercase()?.let { extraDownloadHosts.add(it) }
                }

                UpdateCheckResult.UpdateAvailable(
                    AppReleaseInfo(
                        tagName = "v$latestVersion",
                        versionName = latestVersion,
                        notes = androidObj.optString("notes").trim().take(2000),
                        apkDownloadUrl = resolvedApkUrl,
                        htmlUrl = resolvedPageUrl,
                        sizeBytes = androidObj.optLong("sizeBytes", 0L).coerceAtLeast(0L)
                    )
                )
            }
        }.getOrElse { e ->
            UpdateCheckResult.Error(e.localizedMessage ?: "Network error while checking website updates")
        }
    }

    private fun parseReleaseObject(obj: JSONObject, tag: String, version: String): AppReleaseInfo {
        val rawNotes = obj.optString("body").trim().take(2000)
        val htmlUrl = obj.optString("html_url").trim().takeIf { isAllowedHttpsUrl(it, ALLOWED_PAGE_HOSTS) }
            .orEmpty()
        var apkUrl: String? = null
        var apkSize = 0L

        val assets = obj.optJSONArray("assets") ?: JSONArray()
        for (j in 0 until assets.length()) {
            val asset = assets.optJSONObject(j) ?: continue
            val name = asset.optString("name").lowercase()
            if (!name.endsWith(".apk")) continue
            val downloadUrl = asset.optString("browser_download_url").trim()
            if (!isAllowedHttpsUrl(downloadUrl, ALLOWED_DOWNLOAD_HOSTS)) continue
            apkUrl = downloadUrl
            apkSize = asset.optLong("size", 0L).coerceAtLeast(0L)
            break
        }

        return AppReleaseInfo(
            tagName = tag,
            versionName = version,
            notes = rawNotes,
            apkDownloadUrl = apkUrl,
            htmlUrl = htmlUrl,
            sizeBytes = apkSize
        )
    }

    suspend fun downloadApk(
        downloadUrl: String,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val allowedHosts = ALLOWED_DOWNLOAD_HOSTS + extraDownloadHosts
        if (!isAllowedHttpsUrl(downloadUrl, allowedHosts)) {
            return@withContext Result.failure(SecurityException("Blocked untrusted download URL"))
        }

        runCatching {
            val updatesDir = File(context.cacheDir, UPDATES_DIR_NAME).apply { mkdirs() }
            val targetFile = File(updatesDir, UPDATE_APK_NAME)
            val tempFile = File(updatesDir, "$UPDATE_APK_NAME.part")
            if (tempFile.exists()) tempFile.delete()

            val req = Request.Builder()
                .url(downloadUrl)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "AetherDeckAi-Updater")
                .build()

            downloadClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Download failed (HTTP ${resp.code})")
                }
                val finalUrl = resp.request.url.toString()
                if (!isAllowedHttpsUrl(finalUrl, allowedHosts)) {
                    throw SecurityException("Blocked redirect to untrusted host")
                }

                val body = resp.body ?: throw IllegalStateException("Empty download response")
                val totalBytes = body.contentLength()
                if (totalBytes > MAX_APK_BYTES) {
                    throw IllegalStateException("APK exceeds safe size limit")
                }

                var downloaded = 0L
                var lastEmitTime = 0L
                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            downloaded += read
                            if (downloaded > MAX_APK_BYTES) {
                                throw IllegalStateException("APK exceeds safe size limit")
                            }
                            output.write(buffer, 0, read)
                            val now = System.currentTimeMillis()
                            if (totalBytes > 0 && now - lastEmitTime >= 80L) {
                                onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                                lastEmitTime = now
                            }
                        }
                        output.flush()
                    }
                }
            }

            if (!isLikelyApkZip(tempFile)) {
                tempFile.delete()
                throw IllegalStateException("Downloaded file is not a valid APK archive")
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            onProgress(1f)
            targetFile
        }
    }

    fun getCachedUpdateFile(): File? {
        val file = File(File(context.cacheDir, UPDATES_DIR_NAME), UPDATE_APK_NAME)
        return file.takeIf { it.exists() && it.length() > 1024L && isLikelyApkZip(it) }
    }

    fun canInstallUnknownApps(): Boolean {
        return Companion.canInstallUnknownApps(context)
    }

    fun openInstallUnknownAppsSettings() {
        Companion.openInstallUnknownAppsSettings(context)
    }

    fun installApk(apkFile: File): Result<Unit> {
        return runCatching {
            val updatesDir = File(context.cacheDir, UPDATES_DIR_NAME).canonicalFile
            val canonicalApk = apkFile.canonicalFile
            if (!canonicalApk.path.startsWith(updatesDir.path + File.separator)) {
                throw SecurityException("APK path outside updates directory")
            }
            if (!canonicalApk.exists()) {
                throw IllegalStateException("Update APK file missing")
            }
            if (!canInstallUnknownApps()) {
                throw IllegalStateException("Permission to install unknown apps is required")
            }

            val authority = "${context.packageName}.fileprovider"
            val apkUri = FileProvider.getUriForFile(context, authority, canonicalApk)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    private fun isLikelyApkZip(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        return runCatching {
            file.inputStream().use { input ->
                val header = ByteArray(4)
                val read = input.read(header)
                read == 4 &&
                    header[0] == 0x50.toByte() && // 'P'
                    header[1] == 0x4B.toByte() && // 'K'
                    (header[2] == 0x03.toByte() || header[2] == 0x05.toByte() || header[2] == 0x07.toByte())
            }
        }.getOrDefault(false)
    }

    companion object {
        const val DEFAULT_UPDATE_MANIFEST_URL = "https://nonkungch.github.io/AetherDeckAi/updates.json"
        const val DEFAULT_GITHUB_REPO = "NonKungCh/AetherDeckAi"
        private const val UPDATES_DIR_NAME = "updates"
        private const val UPDATE_APK_NAME = "AetherDeckAi-update.apk"
        private const val MAX_JSON_BYTES = 2 * 1024 * 1024
        private const val MAX_APK_BYTES = 250L * 1024L * 1024L

        private val SLUG_SEGMENT_REGEX = Regex("^[A-Za-z0-9_.-]+$")
        private val ALLOWED_PAGE_HOSTS = setOf("github.com")
        private val ALLOWED_DOWNLOAD_HOSTS = setOf(
            "github.com",
            "api.github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com",
            ".githubusercontent.com"
        )

        /**
         * Accepts either "owner/repo" or "https://github.com/owner/repo(/...)".
         * Returns null when the input is blank or fails strict validation.
         */
        fun normalizeRepoSlug(raw: String): Pair<String, String>? {
            val trimmed = raw.trim().removeSuffix("/")
            if (trimmed.isBlank()) return null

            val pathPart = when {
                trimmed.startsWith("https://github.com/", ignoreCase = true) ->
                    trimmed.substringAfter("github.com/").substringBefore("?").substringBefore("#")
                trimmed.startsWith("http://github.com/", ignoreCase = true) ->
                    trimmed.substringAfter("github.com/").substringBefore("?").substringBefore("#")
                trimmed.startsWith("github.com/", ignoreCase = true) ->
                    trimmed.substringAfter("github.com/").substringBefore("?").substringBefore("#")
                trimmed.contains("://") -> return null
                else -> trimmed
            }

            val segments = pathPart.split("/").filter { it.isNotBlank() }
            if (segments.size < 2) return null
            val owner = segments[0]
            val repo = segments[1].removeSuffix(".git")
            if (owner == "." || owner == ".." || repo == "." || repo == "..") return null
            if (!SLUG_SEGMENT_REGEX.matches(owner) || !SLUG_SEGMENT_REGEX.matches(repo)) return null
            return owner to repo
        }

        /**
         * Accepts either an HTTPS website URL (auto-resolving updates.json) or a GitHub owner/repo slug.
         */
        fun normalizeUpdateSource(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return null
            val manifest = normalizeWebsiteManifestUrl(trimmed)
            if (manifest != null) return manifest
            val slug = normalizeRepoSlug(trimmed) ?: return null
            return "${slug.first}/${slug.second}"
        }

        /**
         * Converts a website URL (e.g. "https://owner.github.io/repo" or "https://example.com/updates.json")
         * into a strict HTTPS manifest URL. Returns null for GitHub repo links or invalid URLs.
         */
        fun normalizeWebsiteManifestUrl(raw: String): String? {
            val trimmed = raw.trim()
            if (!trimmed.startsWith("https://", ignoreCase = true)) return null
            val parsed = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
            val host = parsed.host?.lowercase() ?: return null
            if (host == "github.com" || host == "www.github.com") return null
            val path = parsed.encodedPath.orEmpty()
            return if (path.endsWith(".json", ignoreCase = true)) {
                trimmed
            } else {
                val base = trimmed.substringBefore("#").substringBefore("?").trimEnd('/')
                "$base/updates.json"
            }
        }

        private fun resolveRelativeHttpsUrl(baseManifestUrl: String, candidate: String): String? {
            val trimmed = candidate.trim()
            if (trimmed.isBlank()) return null
            return runCatching {
                val resolved = java.net.URI(baseManifestUrl).resolve(trimmed).toString()
                resolved.takeIf { it.startsWith("https://", ignoreCase = true) }
            }.getOrNull()
        }

        fun isAllowedHttpsUrl(rawUrl: String, allowedHosts: Set<String>): Boolean {
            if (rawUrl.isBlank()) return false
            val parsed = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return false
            if (!parsed.scheme.equals("https", ignoreCase = true)) return false
            val host = parsed.host?.lowercase() ?: return false
            return allowedHosts.any { allowed ->
                if (allowed.startsWith(".")) host.endsWith(allowed) else host == allowed
            }
        }

        /**
         * Compares two version strings (e.g., "1.8.0-bata" vs "v1.9.0-beta" or "1.10.0").
         * Returns:
         *  > 0 when [candidate] is newer than [current]
         *  = 0 when equivalent
         *  < 0 when [candidate] is older than [current]
         */
        fun compareVersions(current: String, candidate: String): Int {
            val curParsed = parseVersion(current)
            val candParsed = parseVersion(candidate)

            val maxCore = maxOf(curParsed.core.size, candParsed.core.size)
            for (i in 0 until maxCore) {
                val c = curParsed.core.getOrElse(i) { 0 }
                val n = candParsed.core.getOrElse(i) { 0 }
                if (n != c) return n.compareTo(c)
            }

            val curPre = curParsed.preRelease
            val candPre = candParsed.preRelease
            if (curPre.isEmpty() && candPre.isEmpty()) return 0
            // Stable release is newer than a pre-release with the same core numbers
            if (curPre.isNotEmpty() && candPre.isEmpty()) return 1
            if (curPre.isEmpty() && candPre.isNotEmpty()) return -1

            val maxPre = maxOf(curPre.size, candPre.size)
            for (i in 0 until maxPre) {
                val cTok = curPre.getOrNull(i) ?: return 1
                val nTok = candPre.getOrNull(i) ?: return -1
                val cNum = cTok.toIntOrNull()
                val nNum = nTok.toIntOrNull()
                val cmp = when {
                    cNum != null && nNum != null -> nNum.compareTo(cNum)
                    else -> nTok.compareTo(cTok, ignoreCase = true)
                }
                if (cmp != 0) return cmp
            }
            return 0
        }

        private data class ParsedVersion(val core: List<Int>, val preRelease: List<String>)

        private fun parseVersion(raw: String): ParsedVersion {
            val clean = raw.trim().removePrefix("v").removePrefix("V").substringBefore("+")
            val dashIndex = clean.indexOf('-')
            val corePart = if (dashIndex >= 0) clean.substring(0, dashIndex) else clean
            val prePart = if (dashIndex >= 0) clean.substring(dashIndex + 1) else ""

            val core = corePart.split('.')
                .map { token -> token.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
                .ifEmpty { listOf(0) }

            val pre = if (prePart.isBlank()) {
                emptyList()
            } else {
                prePart.split('.', '-', '_').filter { it.isNotBlank() }
            }
            return ParsedVersion(core, pre)
        }

        fun canInstallUnknownApps(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
            } else {
                true
            }
        }

        fun openInstallUnknownAppsSettings(context: Context) {
            runCatching {
                val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    )
                } else {
                    Intent(Settings.ACTION_SECURITY_SETTINGS)
                }.apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }
}
