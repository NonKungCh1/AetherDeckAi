package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.remote.LinuxWorkspaceEngine
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppLanguage
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TerminalEmerald
import org.json.JSONTokener
import java.util.Locale

private data class BrowserBookmark(
    val title: String,
    val subtitle: String,
    val url: String
)

private val DEFAULT_BOOKMARKS = listOf(
    BrowserBookmark("DuckDuckGo", "ค้นหาเว็บแบบส่วนตัว", "https://duckduckgo.com"),
    BrowserBookmark("Wikipedia TH", "สารานุกรมภาษาไทย", "https://th.wikipedia.org"),
    BrowserBookmark("GitHub", "คลังโค้ด & โอเพนซอร์ส", "https://github.com"),
    BrowserBookmark("MDN Web Docs", "คู่มือ HTML / CSS / JS", "https://developer.mozilla.org"),
    BrowserBookmark("Linux Mint", "หน้า Edition id=329", LinuxWorkspaceEngine.LINUX_MINT_EDITION_URL),
    BrowserBookmark("Stack Overflow", "ถาม-ตอบโปรแกรมมิง", "https://stackoverflow.com")
)

private fun isSafeHttpUrl(raw: String): Boolean {
    val uri = runCatching { Uri.parse(raw.trim()) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase(Locale.US) ?: return false
    return (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
}

internal fun resolveBrowserInput(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return "https://duckduckgo.com"
    val lower = trimmed.lowercase(Locale.US)
    if (lower.startsWith("http://") || lower.startsWith("https://")) {
        return if (isSafeHttpUrl(trimmed)) trimmed
        else "https://duckduckgo.com/?q=${Uri.encode(trimmed)}"
    }
    val looksLikeDomain = !trimmed.contains(' ') &&
        trimmed.contains('.') &&
        !trimmed.startsWith('.') &&
        !trimmed.endsWith('.') &&
        Regex("^[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}(/.*)?$").matches(trimmed)
    return if (looksLikeDomain) {
        "https://$trimmed"
    } else {
        "https://duckduckgo.com/?q=${Uri.encode(trimmed)}"
    }
}

private fun decodeJsStringResult(raw: String?): String {
    if (raw.isNullOrBlank() || raw == "null") return ""
    return runCatching {
        val parsed = JSONTokener(raw).nextValue()
        parsed?.toString().orEmpty()
    }.getOrElse { raw.trim('"') }
}

private fun buildSnapshotFilename(url: String, title: String): String {
    val rawSlug = (title.ifBlank { Uri.parse(url).host.orEmpty() })
        .lowercase(Locale.US)
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .take(28)
        .ifBlank { "page" }
    return "/workspace/web_${rawSlug}.md"
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppLinuxBrowser(
    initialUrl: String? = null,
    onSavePageToWorkspace: (String, String) -> Unit,
    onOpenExternalUrl: (String) -> Unit = {},
    onUrlConsumed: () -> Unit = {},
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isThai = LocalAppLanguage.current == AppLanguage.TH
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var showHome by remember { mutableStateOf(initialUrl.isNullOrBlank()) }
    var currentUrl by remember { mutableStateOf(initialUrl?.takeIf { isSafeHttpUrl(it) }.orEmpty()) }
    var currentTitle by remember { mutableStateOf("") }
    var addressInput by remember { mutableStateOf(currentUrl) }
    var isLoading by remember { mutableStateOf(false) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    fun navigateTo(raw: String) {
        val target = resolveBrowserInput(raw)
        if (!isSafeHttpUrl(target)) {
            statusNotice = if (isThai) "อนุญาตเฉพาะลิงก์ http:// และ https://" else "Only http:// and https:// URLs are allowed"
            return
        }
        statusNotice = null
        currentUrl = target
        addressInput = target
        showHome = false
        webViewRef?.loadUrl(target)
    }

    LaunchedEffect(initialUrl) {
        if (!initialUrl.isNullOrBlank()) {
            navigateTo(initialUrl)
            onUrlConsumed()
        }
    }

    BackHandler(enabled = !showHome && canGoBack) {
        webViewRef?.goBack()
    }

    Surface(
        shape = RoundedCornerShape(if (compact) 0.dp else 16.dp),
        color = Color(0xFF0A0F16),
        border = if (compact) null else BorderStroke(1.dp, Color(0xFF243244)),
        modifier = modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Address & Search Bar Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF121A24))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = { showHome = true; statusNotice = null },
                    modifier = Modifier.testTag("linux_browser_home")
                ) {
                    Icon(
                        Icons.Outlined.Home,
                        contentDescription = if (isThai) "หน้าแรก" else "Home",
                        tint = if (showHome) TerminalEmerald else Color(0xFF9FB0C3),
                        modifier = Modifier.size(19.dp)
                    )
                }

                OutlinedTextField(
                    value = addressInput,
                    onValueChange = { addressInput = it },
                    placeholder = {
                        Text(
                            text = if (isThai) "ค้นหาหรือพิมพ์ URL..." else "Search or enter URL...",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (currentUrl.startsWith("https://") && !showHome) {
                                Icons.Outlined.Lock
                            } else {
                                Icons.Outlined.Search
                            },
                            contentDescription = null,
                            tint = if (currentUrl.startsWith("https://") && !showHome) TerminalEmerald else SkyCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    trailingIcon = {
                        if (addressInput.isNotEmpty()) {
                            IconButton(onClick = { addressInput = "" }) {
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = if (isThai) "ล้าง" else "Clear",
                                    tint = Color(0xFF8B9BB0),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        color = Color(0xFFE6EDF3)
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { navigateTo(addressInput) }),
                    shape = RoundedCornerShape(999.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TerminalEmerald.copy(alpha = 0.7f),
                        unfocusedBorderColor = Color(0xFF283648),
                        focusedContainerColor = Color(0xFF0A0F16),
                        unfocusedContainerColor = Color(0xFF0A0F16)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("linux_browser_address_input")
                )

                IconButton(
                    onClick = {
                        if (isLoading) webViewRef?.stopLoading()
                        else if (showHome && addressInput.isNotBlank()) navigateTo(addressInput)
                        else webViewRef?.reload()
                    },
                    modifier = Modifier.testTag("linux_browser_refresh")
                ) {
                    Icon(
                        if (isLoading) Icons.Outlined.Close else Icons.Outlined.Refresh,
                        contentDescription = if (isLoading) {
                            if (isThai) "หยุดโหลด" else "Stop"
                        } else {
                            if (isThai) "โหลดใหม่" else "Reload"
                        },
                        tint = Color(0xFFE6EDF3),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Navigation & Save-to-Workspace Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0E151F))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = { webViewRef?.goBack() },
                    enabled = !showHome && canGoBack,
                    modifier = Modifier.testTag("linux_browser_back")
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = if (isThai) "ย้อนกลับ" else "Back",
                        tint = if (!showHome && canGoBack) Color(0xFFE6EDF3) else Color(0xFF4B596A),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = { webViewRef?.goForward() },
                    enabled = !showHome && canGoForward,
                    modifier = Modifier.testTag("linux_browser_forward")
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = if (isThai) "ไปข้างหน้า" else "Forward",
                        tint = if (!showHome && canGoForward) Color(0xFFE6EDF3) else Color(0xFF4B596A),
                        modifier = Modifier.size(18.dp)
                    )
                }
                AssistChip(
                    onClick = {
                        val wv = webViewRef ?: return@AssistChip
                        if (showHome || currentUrl.isBlank()) return@AssistChip
                        val capturedUrl = currentUrl
                        val capturedTitle = currentTitle
                        wv.evaluateJavascript("(function(){return (document.body&&document.body.innerText||'').slice(0,12000);})();") { raw ->
                            val text = decodeJsStringResult(raw).trim()
                            val path = buildSnapshotFilename(capturedUrl, capturedTitle)
                            val md = buildString {
                                appendLine("# ${capturedTitle.ifBlank { capturedUrl }}")
                                appendLine("Source: $capturedUrl")
                                appendLine()
                                append(text.ifBlank { "(empty page text)" })
                            }
                            onSavePageToWorkspace(path, md)
                            statusNotice = if (isThai) {
                                "บันทึกข้อมูลไว้ที่ $path แล้ว (ให้ AI อ่านได้ทันที)"
                            } else {
                                "Saved to $path for AI reading"
                            }
                        }
                    },
                    enabled = !showHome && currentUrl.isNotBlank(),
                    leadingIcon = { Icon(Icons.Outlined.Save, null, Modifier.size(15.dp), tint = TerminalEmerald) },
                    label = {
                        Text(
                            if (isThai) "บันทึกให้ AI อ่าน" else "Save for AI",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    modifier = Modifier.testTag("linux_browser_save_page")
                )
                if (!showHome && currentUrl.isNotBlank() && isSafeHttpUrl(currentUrl)) {
                    IconButton(
                        onClick = { onOpenExternalUrl(currentUrl) },
                        modifier = Modifier.testTag("linux_browser_open_external")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = if (isThai) "เปิดในเบราว์เซอร์ภายนอก" else "Open externally",
                            tint = SkyCyan,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            if (isLoading && !showHome) {
                LinearProgressIndicator(
                    progress = { (loadProgress.coerceIn(5, 100)) / 100f },
                    color = TerminalEmerald,
                    trackColor = Color(0xFF182230),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                )
            }

            statusNotice?.let { notice ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TerminalEmerald.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.labelSmall,
                        color = TerminalEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (isThai) "ปิด" else "OK",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable { statusNotice = null }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Keep WebView alive inside Box so switching to Home and back preserves session/history
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setBackgroundColor(android.graphics.Color.parseColor("#0A0F16"))
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = false
                                allowFileAccess = false
                                allowContentAccess = false
                                @Suppress("DEPRECATION")
                                allowFileAccessFromFileURLs = false
                                @Suppress("DEPRECATION")
                                allowUniversalAccessFromFileURLs = false
                                javaScriptCanOpenWindowsAutomatically = false
                                setSupportMultipleWindows(false)
                                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                builtInZoomControls = true
                                displayZoomControls = false
                                cacheMode = WebSettings.LOAD_DEFAULT
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    currentTitle = title.orEmpty()
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val url = request?.url?.toString().orEmpty()
                                    if (isSafeHttpUrl(url)) {
                                        return false
                                    }
                                    statusNotice = if (isThai) {
                                        "บล็อกลิงก์ที่ไม่ปลอดภัย: ${request?.url?.scheme ?: "unknown"}"
                                    } else {
                                        "Blocked unsupported URL scheme"
                                    }
                                    return true
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    isLoading = true
                                    if (!url.isNullOrBlank() && isSafeHttpUrl(url)) {
                                        currentUrl = url
                                        addressInput = url
                                    }
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                    if (!url.isNullOrBlank() && isSafeHttpUrl(url)) {
                                        currentUrl = url
                                        addressInput = url
                                    }
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                }
                            }
                            webViewRef = this
                            if (currentUrl.isNotBlank() && isSafeHttpUrl(currentUrl)) {
                                loadUrl(currentUrl)
                            }
                        }
                    },
                    onRelease = { webView ->
                        webView.stopLoading()
                        webView.destroy()
                        if (webViewRef === webView) webViewRef = null
                    }
                )

                if (showHome) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF0A0F16))
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Public, null, tint = TerminalEmerald, modifier = Modifier.size(22.dp))
                            Column {
                                Text(
                                    text = if (isThai) "AetherBrowser ในตัว Linux" else "AetherBrowser (In-App)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFFE6EDF3),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isThai) {
                                        "เข้าเว็บหาข้อมูลได้ในแอปทันที แล้วกด \"บันทึกให้ AI อ่าน\" เพื่อเก็บลง /workspace"
                                    } else {
                                        "Browse inside the app and tap \"Save for AI\" to store page text in /workspace."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF8B9BB0)
                                )
                            }
                        }

                        Spacer(Modifier.height(2.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.BookmarkBorder, null, tint = SkyCyan, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (isThai) "ทางลัดค้นหา & เอกสาร" else "Quick Bookmarks",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFE6EDF3)
                            )
                        }

                        DEFAULT_BOOKMARKS.chunked(2).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { bm ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF121A24),
                                        border = BorderStroke(1.dp, Color(0xFF243244)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { navigateTo(bm.url) }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = bm.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = TerminalEmerald,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = bm.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF8B9BB0),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (rowItems.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF0E1713),
                            border = BorderStroke(1.dp, TerminalEmerald.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (isThai) "คำสั่งค้นหาใน Terminal" else "Terminal Web Commands",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TerminalEmerald,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "search <คำค้น>   •   curl <https://...>\nbrowse <คำค้นหรือ URL>   •   curl <url> -o page.html",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFB7C9C0)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
