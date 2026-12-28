package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.McpServerEntity
import com.example.data.local.SkillEntity
import com.example.data.remote.McpCatalog
import com.example.data.remote.McpCategory
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TerminalEmerald
import com.example.ui.viewmodel.TestStatus

@Composable
fun ExtensionsScreen(
    servers: List<McpServerEntity>,
    mcpTestStatuses: Map<String, TestStatus>,
    hasMcpToken: (String) -> Boolean,
    getMcpToken: (String) -> String,
    onToggleMcpEnabled: (McpServerEntity) -> Unit,
    onDiscoverMcpTools: (McpServerEntity) -> Unit,
    onSaveMcpServer: (String?, String, String, String, String, String?) -> Unit,
    onDeleteMcpServer: (String) -> Unit,
    skills: List<SkillEntity>,
    onToggleSkillEnabled: (SkillEntity) -> Unit,
    onToggleSkillInstalled: (SkillEntity) -> Unit,
    onSaveSkill: (String?, String, String, String, String, String) -> Unit,
    onImportSkillMarkdown: (String) -> Unit,
    onDeleteSkill: (String) -> Unit,
    initialSection: Int = 0,
    onOpenMcpUrl: (String) -> Unit = {},
    isImportingSkill: Boolean = false,
    onImportSkillUri: (Uri, () -> Unit) -> Unit = { _, _ -> },
    onImportSkillGithubUrl: (String, () -> Unit) -> Unit = { _, _ -> },
    onSaveMcpTokenAndConnect: (McpServerEntity, String) -> Unit = { _, _ -> },
    onCallMcpTool: suspend (McpServerEntity, String, String) -> Result<String> = { _, _, _ -> Result.failure(IllegalStateException("Not wired")) },
    onCreateSmartMcp: (String, String, String, String, String?, (String) -> Unit) -> Unit = { _, _, _, _, _, _ -> }
) {
    val strings = LocalAppStrings.current
    val isThai = com.example.i18n.LocalAppLanguage.current == com.example.i18n.AppLanguage.TH
    // 0 = All (MCP & Skills separated into clear sections), 1 = MCP only, 2 = Skills only
    var selectedSection by remember { mutableIntStateOf(initialSection) }
    LaunchedEffect(initialSection) {
        selectedSection = initialSection
    }

    var selectedSkillCategory by remember { mutableStateOf("ALL") }
    var catalogQuery by remember { mutableStateOf("") }
    var selectedMcpCatalogCategory by remember { mutableStateOf<McpCategory?>(null) }
    var selectedMcpId by remember { mutableStateOf<String?>(null) }
    var selectedMcpInitialTab by remember { mutableIntStateOf(0) }

    var editingServer by remember { mutableStateOf<McpServerEntity?>(null) }
    var showMcpDialog by remember { mutableStateOf(false) }
    var showSmartMcpCreator by remember { mutableStateOf(false) }

    var editingSkill by remember { mutableStateOf<SkillEntity?>(null) }
    var showSkillEditor by remember { mutableStateOf(false) }
    var showSkillImport by remember { mutableStateOf(false) }

    val selectedMcp = remember(servers, selectedMcpId) {
        selectedMcpId?.let { id -> servers.firstOrNull { it.id == id } }
    }
    if (selectedMcp != null) {
        McpDetailScreen(
            server = selectedMcp,
            skills = skills,
            status = mcpTestStatuses[selectedMcp.id] ?: TestStatus.Idle,
            hasToken = hasMcpToken(selectedMcp.id),
            initialToken = getMcpToken(selectedMcp.id),
            onBack = {
                selectedMcpId = null
                selectedMcpInitialTab = 0
            },
            onToggleEnabled = { onToggleMcpEnabled(selectedMcp) },
            onDiscoverTools = { onDiscoverMcpTools(selectedMcp) },
            onSaveTokenAndConnect = { token -> onSaveMcpTokenAndConnect(selectedMcp, token) },
            onSaveEndpoint = { name, preset, url, desc, token ->
                onSaveMcpServer(selectedMcp.id, name, preset, url, desc, token)
            },
            onCallTool = onCallMcpTool,
            onDelete = { onDeleteMcpServer(selectedMcp.id) },
            onOpenUrl = onOpenMcpUrl,
            initialTab = selectedMcpInitialTab
        )
        return
    }

    val activeMcpCount = remember(servers) { servers.count { it.isEnabled } }
    val activeSkillsCount = remember(skills) { skills.count { it.isInstalled && it.isEnabled } }

    val skillCategories = remember(skills) {
        listOf("ALL") + skills.map { it.category }.distinct().sorted()
    }
    val filteredSkills = remember(skills, selectedSkillCategory) {
        if (selectedSkillCategory == "ALL") skills
        else skills.filter { it.category == selectedSkillCategory }
    }
    val groupedServers = remember(servers) {
        val buckets = servers.groupBy {
            McpCatalog.categoryForServer(it.presetType, it.name, it.endpointUrl)
        }
        McpCategory.entries.mapNotNull { cat ->
            val list = buckets[cat].orEmpty()
            if (list.isEmpty()) null else cat to list
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(8.dp))

            // Compact subtitle & local-security indicator (avoids repeating TopAppBar title)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = strings.toolsSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = TerminalEmerald.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, TerminalEmerald.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = strings.mcpSecurityNote,
                            tint = TerminalEmerald,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${activeMcpCount + activeSkillsCount}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = TerminalEmerald
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Sleek Segmented Switcher Bar (All / MCP / Skills)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SegmentTabButton(
                        label = strings.sectionAll,
                        selected = selectedSection == 0,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { selectedSection = 0 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tools_filter_all")
                    )
                    SegmentTabButton(
                        label = "${strings.navMcp} ($activeMcpCount)",
                        icon = Icons.Outlined.Hub,
                        selected = selectedSection == 1,
                        accent = SkyCyan,
                        onClick = { selectedSection = 1 },
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("tools_filter_mcp")
                    )
                    SegmentTabButton(
                        label = "${strings.navSkills} ($activeSkillsCount)",
                        icon = Icons.Outlined.AutoAwesome,
                        selected = selectedSection == 2,
                        accent = TerminalEmerald,
                        onClick = { selectedSection = 2 },
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("tools_filter_skills")
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // SECTION 1: MCP SERVERS
                if (selectedSection == 0 || selectedSection == 1) {
                    item(key = "header_mcp") {
                        SectionHeaderCard(
                            icon = Icons.Outlined.Hub,
                            accent = SkyCyan,
                            title = strings.sectionMcp,
                            subtitle = "${strings.mcpConnectedCount}: $activeMcpCount / ${servers.size}",
                            action = {
                                Button(
                                    onClick = {
                                        editingServer = null
                                        showMcpDialog = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("add_mcp_button")
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.add)
                                }
                            }
                        )
                    }

                    if (servers.isEmpty()) {
                        item(key = "empty_mcp") {
                            EmptySectionCard(
                                icon = Icons.Outlined.Hub,
                                message = strings.mcpSubtitle
                            )
                        }
                    } else {
                        groupedServers.forEach { (category, list) ->
                            item(key = "mcp_group_header_${category.id}") {
                                McpCategoryHeader(
                                    category = category,
                                    count = list.size,
                                    isThai = isThai
                                )
                            }
                            items(list, key = { "mcp_${it.id}" }) { server ->
                                McpServerCard(
                                    server = server,
                                    status = mcpTestStatuses[server.id] ?: TestStatus.Idle,
                                    onClick = {
                                        selectedMcpInitialTab = 0
                                        selectedMcpId = server.id
                                    }
                                )
                            }
                        }
                    }

                    // Smart Custom MCP Creator entry card ("Tell us which MCP you want")
                    item(key = "smart_mcp_creator_card") {
                        Surface(
                            onClick = { showSmartMcpCreator = true },
                            shape = RoundedCornerShape(16.dp),
                            color = TerminalEmerald.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, TerminalEmerald.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_smart_mcp_creator")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = TerminalEmerald.copy(alpha = 0.16f),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoAwesome,
                                        contentDescription = null,
                                        tint = TerminalEmerald,
                                        modifier = Modifier.padding(9.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = if (isThai) "ไม่พบ MCP ที่ต้องการ? สร้างให้เลย" else "Missing an MCP? Create it",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isThai) "บอกชื่อบริการ เช่น Notion, Stripe, Figma แล้วใส่ API Key หรือเข้าสู่ระบบ"
                                        else "Enter a service like Notion, Stripe, or a URL to connect with API key or login.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = null,
                                    tint = TerminalEmerald
                                )
                            }
                        }
                    }

                    // Categorized 86-app MCP Catalog
                    if (selectedSection == 0) {
                        item(key = "open_catalog_banner") {
                            Surface(
                                onClick = { selectedSection = 1 },
                                shape = RoundedCornerShape(16.dp),
                                color = SkyCyan.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("open_mcp_catalog_button")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = if (isThai) "คลังโปรแกรม & MCP (${McpCatalog.items.size} ตัว)"
                                            else "App & MCP Directory (${McpCatalog.items.size} apps)",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (isThai) "ดูทั้งหมด →" else "Browse all →",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = SkyCyan
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        McpCatalog.browseCategories.forEach { cat ->
                                            FilterChip(
                                                selected = false,
                                                onClick = {
                                                    selectedMcpCatalogCategory = cat
                                                    selectedSection = 1
                                                },
                                                label = {
                                                    Text(
                                                        if (isThai) cat.titleTh else cat.titleEn,
                                                        maxLines = 1
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        item(key = "catalog_section_header") {
                            Column(
                                modifier = Modifier.padding(top = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                SectionHeaderCard(
                                    icon = Icons.Outlined.Hub,
                                    accent = SkyCyan,
                                    title = if (isThai) "คลังโปรแกรม & MCP ตามหมวดหมู่" else "Categorized App & MCP Directory",
                                    subtitle = if (isThai) "${McpCatalog.items.size} โปรแกรม • ${McpCatalog.browseCategories.size} หมวดหมู่"
                                    else "${McpCatalog.items.size} apps • ${McpCatalog.browseCategories.size} categories"
                                )
                                McpCatalogControls(
                                    query = catalogQuery,
                                    onQueryChange = { catalogQuery = it },
                                    selectedCategory = selectedMcpCatalogCategory,
                                    onSelectCategory = { selectedMcpCatalogCategory = it },
                                    isThai = isThai
                                )
                            }
                        }

                        addCategorizedCatalogItems(
                            query = catalogQuery,
                            selectedCategory = selectedMcpCatalogCategory,
                            installedServers = servers,
                            isThai = isThai,
                            onAddCatalogItem = { item ->
                                onCreateSmartMcp(
                                    item.name,
                                    item.presetType,
                                    item.endpointUrl,
                                    if (isThai) item.descriptionTh else item.descriptionEn,
                                    null
                                ) { newId ->
                                    selectedMcpInitialTab = 1
                                    selectedMcpId = newId
                                }
                            },
                            onOpenServer = { existing ->
                                selectedMcpInitialTab = 0
                                selectedMcpId = existing.id
                            }
                        )
                    }
                }

                // Clear Divider between MCP and Skills when viewing both
                if (selectedSection == 0) {
                    item(key = "section_divider") {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        )
                    }
                }

                // SECTION 2: AI SKILLS
                if (selectedSection == 0 || selectedSection == 2) {
                    item(key = "header_skills") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionHeaderCard(
                                icon = Icons.Outlined.AutoAwesome,
                                accent = TerminalEmerald,
                                title = strings.sectionSkills,
                                subtitle = "${strings.skillsActiveCount}: $activeSkillsCount / ${skills.size}"
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        editingSkill = null
                                        showSkillEditor = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("create_skill_button")
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.createSkill, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { showSkillImport = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("import_skill_button")
                                ) {
                                    Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.importMarkdown, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                skillCategories.forEach { cat ->
                                    FilterChip(
                                        selected = selectedSkillCategory == cat,
                                        onClick = { selectedSkillCategory = cat },
                                        label = {
                                            Text(
                                                text = if (cat == "ALL") strings.allCategories else cat,
                                                maxLines = 1
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (filteredSkills.isEmpty()) {
                        item(key = "empty_skills") {
                            EmptySectionCard(
                                icon = Icons.Outlined.AutoAwesome,
                                message = strings.skillsSubtitle
                            )
                        }
                    } else {
                        items(filteredSkills, key = { "skill_${it.id}" }) { skill ->
                            SkillItemCard(
                                skill = skill,
                                onToggleEnabled = { onToggleSkillEnabled(skill) },
                                onToggleInstalled = { onToggleSkillInstalled(skill) },
                                onEdit = {
                                    editingSkill = skill
                                    showSkillEditor = true
                                },
                                onDelete = { onDeleteSkill(skill.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showMcpDialog) {
        McpEditorDialog(
            initial = editingServer,
            initialToken = editingServer?.let { getMcpToken(it.id) }.orEmpty(),
            onDismiss = { showMcpDialog = false },
            onSave = { name, preset, url, desc, token ->
                onSaveMcpServer(editingServer?.id, name, preset, url, desc, token)
                showMcpDialog = false
            },
            onOpenUrl = onOpenMcpUrl
        )
    }

    if (showSmartMcpCreator) {
        SmartMcpCreatorDialog(
            onDismiss = { showSmartMcpCreator = false },
            onCreate = { name, preset, url, desc, token ->
                showSmartMcpCreator = false
                onCreateSmartMcp(name, preset, url, desc, token) { newId ->
                    selectedMcpInitialTab = if (token.isNullOrBlank()) 1 else 0
                    selectedMcpId = newId
                }
            },
            onOpenUrl = onOpenMcpUrl
        )
    }

    if (showSkillEditor) {
        SkillEditorDialog(
            initial = editingSkill,
            onDismiss = { showSkillEditor = false },
            onSave = { name, desc, cat, instructions, tags ->
                onSaveSkill(editingSkill?.id, name, desc, cat, instructions, tags)
                showSkillEditor = false
            }
        )
    }

    if (showSkillImport) {
        SkillImportDialog(
            isImporting = isImportingSkill,
            onDismiss = { showSkillImport = false },
            onImport = { md ->
                onImportSkillMarkdown(md)
                showSkillImport = false
            },
            onImportUri = { uri ->
                onImportSkillUri(uri) { showSkillImport = false }
            },
            onImportGithubUrl = { url ->
                onImportSkillGithubUrl(url) { showSkillImport = false }
            }
        )
    }
}

@Composable
private fun SegmentTabButton(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.16f) else Color.Transparent,
        label = "seg_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "seg_fg"
    )
    val border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.4f)) else null

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = border,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionHeaderCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    action: (@Composable () -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.padding(8.dp)
                    )
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1
                    )
                }
            }
            if (action != null) {
                Spacer(Modifier.width(8.dp))
                action()
            }
        }
    }
}

@Composable
private fun EmptySectionCard(
    icon: ImageVector,
    message: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
