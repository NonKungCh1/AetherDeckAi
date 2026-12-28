package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ProviderConfigEntity
import com.example.data.remote.ProviderQuotaState
import com.example.data.remote.ProviderQuotaTracker
import com.example.i18n.LocalAppLanguage
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TerminalEmerald
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProviderCreditsSheet(
    providers: List<ProviderConfigEntity>,
    activeProviderId: String?,
    hasKeyForProvider: (ProviderConfigEntity) -> Boolean,
    quotas: Map<String, ProviderQuotaState>,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onRefreshProvider: (ProviderConfigEntity) -> Unit,
    onRefreshAll: () -> Unit,
    onOpenBillingUrl: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val isThai = LocalAppLanguage.current.name == "TH"
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Tick every second only while there is an active countdown reset timer
    val hasActiveCountdown = remember(quotas) {
        val now = System.currentTimeMillis()
        quotas.values.any { (it.effectiveResetAtMs ?: 0L) > now }
    }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(hasActiveCountdown) {
        while (hasActiveCountdown) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val orderedProviders = remember(providers, activeProviderId, quotas) {
        providers
            .filter { p -> p.providerType != "ollama" && (hasKeyForProvider(p) || p.id == activeProviderId || (quotas[p.id]?.sessionRequests ?: 0L) > 0L) }
            .sortedWith(
                compareByDescending<ProviderConfigEntity> { it.id == activeProviderId }
                    .thenByDescending { ProviderQuotaTracker.supportsLiveBalance(it) }
                    .thenBy { it.name.lowercase() }
            )
    }

    val cardBg = if (isDark) Color(0xFF141B26) else Color(0xFFF3F6FA)
    val cardBorder = if (isDark) Color(0xFF243041) else Color(0xFFD5DFEB)
    val mutedText = if (isDark) Color(0xFF8C97A8) else Color(0xFF64748B)

    // Auto-fetch live balance for supported ready providers on open
    LaunchedEffect(Unit) {
        onRefreshAll()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (isDark) Color(0xFF0D131C) else Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = TerminalEmerald.copy(alpha = 0.14f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccountBalanceWallet,
                            contentDescription = null,
                            tint = TerminalEmerald,
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (isThai) "เครดิต & โควต้าผู้ให้บริการ AI" else "AI Credits & Quota",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isThai) "ข้อมูลจริงจาก API ผู้ให้บริการ และเวลารีเซ็ตเมื่อหมดโควต้า"
                            else "Live API balances, rate-limit headers & reset timers",
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRefreshAll,
                        modifier = Modifier.testTag("credits_refresh_all_button")
                    ) {
                        Icon(
                            Icons.Outlined.Refresh,
                            contentDescription = if (isThai) "รีเฟรชยอดเครดิต" else "Refresh balances",
                            tint = SkyCyan
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("credits_close_button")
                    ) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = if (isThai) "ปิด" else "Close",
                            tint = mutedText
                        )
                    }
                }
            }

            if (orderedProviders.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isThai) "ยังไม่ได้เชื่อม API Key ของผู้ให้บริการ AI"
                            else "No AI provider API keys configured yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = {
                                onDismiss()
                                onOpenSettings()
                            },
                            modifier = Modifier.testTag("credits_open_settings_empty")
                        ) {
                            Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isThai) "ไปที่ตั้งค่าเพื่อใส่ API Key" else "Open Settings to add API Key")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(orderedProviders, key = { it.id }) { provider ->
                        val quota = quotas[provider.id]
                        val isActive = provider.id == activeProviderId
                        val hasKey = hasKeyForProvider(provider)
                        ProviderCreditCard(
                            provider = provider,
                            quota = quota,
                            isActive = isActive,
                            hasKey = hasKey,
                            nowMs = nowMs,
                            isThai = isThai,
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            mutedText = mutedText,
                            onRefresh = { onRefreshProvider(provider) },
                            onOpenBillingUrl = onOpenBillingUrl
                        )
                    }
                }
            }

            HorizontalDivider(color = cardBorder.copy(alpha = 0.6f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isThai) "หมายเหตุ: บางผู้ให้บริการไม่เปิด API เช็คยอดเงิน ให้กดดูหน้า Billing โดยตรง"
                    else "Some providers don't expose a balance API; open Billing directly.",
                    style = MaterialTheme.typography.labelSmall,
                    color = mutedText,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenSettings()
                    },
                    modifier = Modifier.testTag("credits_go_settings_button")
                ) {
                    Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isThai) "ตั้งค่า" else "Settings")
                }
            }
        }
    }
}

@Composable
private fun ProviderCreditCard(
    provider: ProviderConfigEntity,
    quota: ProviderQuotaState?,
    isActive: Boolean,
    hasKey: Boolean,
    nowMs: Long,
    isThai: Boolean,
    cardBg: Color,
    cardBorder: Color,
    mutedText: Color,
    onRefresh: () -> Unit,
    onOpenBillingUrl: (String) -> Unit
) {
    val supportsBalance = ProviderQuotaTracker.supportsLiveBalance(provider)
    val billingUrl = ProviderQuotaTracker.billingDashboardUrl(provider)
    val balance = quota?.balance
    val resetAtMs = quota?.effectiveResetAtMs
    val isExhausted = quota?.isQuotaExhausted == true
    val isRateLimited = quota?.isRateLimited == true
    val statusColor = when {
        isExhausted || balance?.isAvailable == false -> MaterialTheme.colorScheme.error
        isRateLimited -> AmberWarning
        hasKey -> TerminalEmerald
        else -> mutedText
    }
    val statusLabel = when {
        isExhausted || balance?.isAvailable == false -> if (isThai) "เครดิต/โควต้าหมด" else "Exhausted"
        isRateLimited -> if (isThai) "ติดลิมิตชั่วคราว (429)" else "Rate limited"
        hasKey -> if (isThai) "พร้อมใช้งาน" else "Active"
        else -> if (isThai) "ยังไม่ใส่ Key" else "No key"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) SkyCyan.copy(alpha = 0.65f) else cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("credit_card_${provider.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Row: Name + Active badge + Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = provider.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isActive) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = SkyCyan.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (isThai) "ใช้งานอยู่" else "Active",
                                style = MaterialTheme.typography.labelSmall,
                                color = SkyCyan,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Live Reset Countdown Banner (if exhausted or rate-limited or reset header present)
            if (resetAtMs != null && (resetAtMs > nowMs || isRateLimited || isExhausted)) {
                val countdownText = ProviderQuotaTracker.formatCountdown(resetAtMs, nowMs, isThai)
                val exactTime = ProviderQuotaTracker.formatExactTime(resetAtMs)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AmberWarning.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = AmberWarning,
                            modifier = Modifier.size(16.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = countdownText,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = AmberWarning
                            )
                            Text(
                                text = if (isThai) "เวลาคาดว่าจะรีเซ็ต: $exactTime" else "Expected reset at: $exactTime",
                                style = MaterialTheme.typography.labelSmall,
                                color = mutedText
                            )
                        }
                    }
                }
            } else if (!quota?.lastErrorMessage.isNullOrBlank() && (isExhausted || isRateLimited)) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = AmberWarning,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = quota!!.lastErrorMessage!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Live Balance API block
            if (supportsBalance) {
                when {
                    quota?.isRefreshingBalance == true -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp),
                                color = SkyCyan
                            )
                            Text(
                                text = if (isThai) "กำลังดึงยอดเครดิตจากผู้ให้บริการ..." else "Fetching live balance...",
                                style = MaterialTheme.typography.bodySmall,
                                color = mutedText
                            )
                        }
                    }
                    balance != null && balance.error == null && balance.remaining != null -> {
                        val remStr = ProviderQuotaTracker.formatMoney(balance.remaining, balance.currency)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isThai) "เครดิตคงเหลือ" else "Remaining credits",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = mutedText
                                )
                                Text(
                                    text = remStr,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (balance.remaining > 0.0) TerminalEmerald else MaterialTheme.colorScheme.error
                                )
                            }
                            if (balance.used != null && balance.total != null && balance.total > 0.0) {
                                val pct = (balance.remaining / balance.total).toFloat().coerceIn(0f, 1f)
                                LinearProgressIndicator(
                                    progress = { pct },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = if (pct > 0.2f) TerminalEmerald else AmberWarning,
                                    trackColor = cardBorder
                                )
                                Text(
                                    text = if (isThai) {
                                        "ใช้ไปแล้ว ${ProviderQuotaTracker.formatMoney(balance.used, balance.currency)} / ทั้งหมด ${ProviderQuotaTracker.formatMoney(balance.total, balance.currency)}"
                                    } else {
                                        "Used ${ProviderQuotaTracker.formatMoney(balance.used, balance.currency)} of ${ProviderQuotaTracker.formatMoney(balance.total, balance.currency)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = mutedText
                                )
                            }
                            if (!balance.limitResetLabel.isNullOrBlank()) {
                                Text(
                                    text = if (isThai) "รอบรีเซ็ตลิมิตของคีย์: ${balance.limitResetLabel}"
                                    else "Key limit reset cycle: ${balance.limitResetLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SkyCyan
                                )
                            }
                        }
                    }
                    balance?.error == "missing_key" -> {
                        Text(
                            text = if (isThai) "ใส่ API Key ในตั้งค่าเพื่อเช็คยอดคงเหลือจริง"
                            else "Add an API key in Settings to query live balance.",
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedText
                        )
                    }
                    balance?.error != null -> {
                        Text(
                            text = if (isThai) "ดึงยอดเครดิตไม่สำเร็จ: ${balance.error}"
                            else "Could not fetch balance: ${balance.error}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberWarning
                        )
                    }
                    else -> {
                        Text(
                            text = if (isThai) "กดรีเฟรชเพื่อเช็คยอดเครดิตล่าสุดจาก API"
                            else "Tap refresh to query live balance from API.",
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedText
                        )
                    }
                }
            } else {
                Text(
                    text = if (isThai) "ผู้ให้บริการนี้ไม่เปิด API แจ้งยอดเงินคงเหลือ — แสดงโควต้าจาก HTTP Header & การใช้งานในรอบนี้แทน"
                    else "No public balance API — showing live HTTP rate-limit headers & session usage.",
                    style = MaterialTheme.typography.labelSmall,
                    color = mutedText
                )
            }

            // Rate-limit headers (Requests & Tokens remaining)
            val hasReqHdr = quota?.requestsLimit != null || quota?.requestsRemaining != null
            val hasTokHdr = quota?.tokensLimit != null || quota?.tokensRemaining != null
            if (hasReqHdr || hasTokHdr) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (hasReqHdr) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isThai) "โควต้าคำขอคงเหลือ" else "Requests left",
                                style = MaterialTheme.typography.labelSmall,
                                color = mutedText
                            )
                            Text(
                                text = "${quota?.requestsRemaining ?: "-"} / ${quota?.requestsLimit ?: "-"}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    if (hasTokHdr) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isThai) "โทเคนคงเหลือ/รอบ" else "Tokens left",
                                style = MaterialTheme.typography.labelSmall,
                                color = mutedText
                            )
                            Text(
                                text = "${quota?.tokensRemaining ?: "-"} / ${quota?.tokensLimit ?: "-"}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Real Session Usage row
            val sessReqs = quota?.sessionRequests ?: 0L
            val sessIn = quota?.sessionInputTokensEst ?: 0L
            val sessOut = quota?.sessionOutputTokensEst ?: 0L
            Text(
                text = if (isThai) {
                    "รอบนี้: $sessReqs คำขอ • ~${sessIn + sessOut} โทเคน (เข้า $sessIn / ออก $sessOut)"
                } else {
                    "Session: $sessReqs reqs • ~${sessIn + sessOut} tokens (in $sessIn / out $sessOut)"
                },
                style = MaterialTheme.typography.labelSmall,
                color = mutedText
            )

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (supportsBalance && hasKey) {
                    OutlinedButton(
                        onClick = onRefresh,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SkyCyan),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("credit_refresh_${provider.id}")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isThai) "เช็คยอด" else "Refresh", maxLines = 1)
                    }
                }
                if (billingUrl != null) {
                    OutlinedButton(
                        onClick = { onOpenBillingUrl(billingUrl) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("credit_billing_${provider.id}")
                    ) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isThai) "หน้า Billing" else "Billing", maxLines = 1)
                    }
                }
            }
        }
    }
}
