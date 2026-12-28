package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ProviderConfigEntity
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.RoseError
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TerminalEmerald
import com.example.ui.viewmodel.TestStatus

@Composable
fun ApiKeysScreen(
    providers: List<ProviderConfigEntity>,
    providerTestStatuses: Map<String, TestStatus>,
    hasKey: (ProviderConfigEntity) -> Boolean,
    getKey: (String) -> String,
    onSaveProvider: (String?, String, String, String, String, String, Boolean, String?) -> Unit,
    onDeleteProvider: (String) -> Unit,
    onTestProvider: (ProviderConfigEntity) -> Unit,
    onFetchOllamaModels: (ProviderConfigEntity) -> Unit,
    onFetchModelsForDialog: suspend (String, String, String) -> Result<List<String>>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val strings = LocalAppStrings.current
    val isThai = LocalAppLanguage.current == AppLanguage.TH
    var editingProvider by remember { mutableStateOf<ProviderConfigEntity?>(null) }
    var showProviderDialog by remember { mutableStateOf(false) }

    val readyCount = remember(providers) {
        providers.count { it.providerType == "ollama" || hasKey(it) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp)
        ) {
            // Clean header with back arrow + ready count + Add Provider button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("api_keys_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = strings.close
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.sectionProviders,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${strings.keyReadyLabel}: $readyCount / ${providers.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SkyCyan
                    )
                }
                Button(
                    onClick = {
                        editingProvider = null
                        showProviderDialog = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("add_provider_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.add, maxLines = 1)
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TerminalEmerald.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, TerminalEmerald.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Lock, null, tint = TerminalEmerald, modifier = Modifier.size(16.dp))
                    Text(
                        text = if (isThai) "API Key ทุกตัวถูกเข้ารหัสและเก็บในเครื่อง (Android Keystore) เท่านั้น"
                        else "All API keys are encrypted locally in Android Keystore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(providers, key = { it.id }) { provider ->
                    val keyReady = hasKey(provider)
                    val status = providerTestStatuses[provider.id] ?: TestStatus.Idle
                    val isOllama = provider.providerType == "ollama"

                    Card(
                        onClick = {
                            editingProvider = provider
                            showProviderDialog = true
                        },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (isOllama || keyReady) MaterialTheme.colorScheme.outline.copy(alpha = 0.9f)
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("provider_card_${provider.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isOllama) TerminalEmerald.copy(alpha = 0.14f)
                                    else if (keyReady) SkyCyan.copy(alpha = 0.14f)
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isOllama) Icons.Outlined.Computer else Icons.Outlined.Key,
                                        contentDescription = provider.name,
                                        tint = if (isOllama) TerminalEmerald
                                        else if (keyReady) SkyCyan
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(9.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = provider.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = provider.defaultModel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SkyCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = provider.baseUrl,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                StatusPill(
                                    text = when {
                                        isOllama -> strings.providerReadyOffline
                                        keyReady -> strings.providerKeySaved
                                        else -> strings.providerKeyMissing
                                    },
                                    dotColor = when {
                                        isOllama || keyReady -> TerminalEmerald
                                        else -> AmberWarning
                                    }
                                )
                            }

                            if (status is TestStatus.Success) {
                                Text(
                                    text = "✓ ${status.message}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TerminalEmerald
                                )
                            } else if (status is TestStatus.Error) {
                                Text(
                                    text = "✗ ${status.message}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RoseError
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (isOllama) onFetchOllamaModels(provider)
                                        else onTestProvider(provider)
                                    },
                                    enabled = status !is TestStatus.Testing,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    if (status is TestStatus.Testing) {
                                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Outlined.Refresh, null, Modifier.size(14.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isOllama) strings.fetchOllamaModels else strings.testConnection,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                                Row {
                                    IconButton(
                                        onClick = {
                                            editingProvider = provider
                                            showProviderDialog = true
                                        },
                                        modifier = Modifier.testTag("edit_provider_${provider.id}")
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = strings.edit)
                                    }
                                    if (provider.id.startsWith("custom_")) {
                                        IconButton(onClick = { onDeleteProvider(provider.id) }) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = strings.delete,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProviderDialog) {
        ProviderEditorDialog(
            initial = editingProvider,
            initialKey = editingProvider?.let { getKey(it.id) }.orEmpty(),
            onFetchModels = onFetchModelsForDialog,
            onDismiss = { showProviderDialog = false },
            onSave = { name, type, url, model, modelsCsv, requiresKey, key ->
                onSaveProvider(editingProvider?.id, name, type, url, model, modelsCsv, requiresKey, key)
                showProviderDialog = false
            }
        )
    }
}
