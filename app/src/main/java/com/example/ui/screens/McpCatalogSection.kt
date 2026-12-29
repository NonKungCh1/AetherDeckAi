package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Api
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Biotech
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FolderShared
import androidx.compose.material.icons.outlined.GroupWork
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PrecisionManufacturing
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.outlined.ViewKanban
import androidx.compose.material.icons.outlined.Web
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.McpServerEntity
import com.example.data.remote.McpCatalog
import com.example.data.remote.McpCatalogItem
import com.example.data.remote.McpCategory

internal fun mcpVectorIconFor(
    presetType: String,
    category: McpCategory? = null,
    name: String = ""
): ImageVector {
    val p = presetType.lowercase()
    val n = name.lowercase()
    return when {
        p == "google_docs" || "docs" in n -> Icons.Outlined.Description
        p == "google_sheets" || "sheets" in n -> Icons.Outlined.TableChart
        p == "google_slides" || "slides" in n -> Icons.Outlined.Slideshow
        p == "google_drive" || "drive" in n -> Icons.Outlined.Cloud
        p == "google_calendar" || "calendar" in n -> Icons.Outlined.CalendarMonth
        p == "gmail" || "mail" in n -> Icons.Outlined.Mail
        p == "gemini_api" || "gemini" in n || "antigravity" in p -> Icons.Outlined.AutoAwesome
        p == "chrome_devtools" || "chrome" in n -> Icons.Outlined.BugReport
        p == "android_cli" || "android" in n -> Icons.Outlined.Android
        p == "firebase" -> Icons.Outlined.LocalFireDepartment
        p == "google_maps" || "maps" in n -> Icons.Outlined.Map
        p == "flutter" || "dart" in n || p == "expo" -> Icons.Outlined.PhoneAndroid
        p == "google_health" || "health" in n -> Icons.Outlined.FavoriteBorder
        p == "google_home" || "home" in n -> Icons.Outlined.Home
        p == "google_cloud" || p == "cloudflare" || p == "netlify" || p == "vercel" || p == "railway" || p == "spacefast" -> Icons.Outlined.CloudUpload
        p == "google_dev_knowledge" || p == "context7" || p == "modern_web_guidance" || p == "scientific_literature" -> Icons.Outlined.MenuBook
        p == "data_agent_kit" || p == "supabase" || p == "mongodb" || p == "neo4j" -> Icons.Outlined.Storage
        p == "wix" || p == "wordpress" || p == "base44" -> Icons.Outlined.Web
        p == "github" || p == "qodo" || p == "coderabbit" || p == "elephant_goldfish" -> Icons.Outlined.Code
        p == "postman" || p == "harness" || p == "leapwork" -> Icons.Outlined.Api
        p == "grafana" || p == "datadog" || p == "dynatrace" || p == "arize_ax" || p == "better_stack" || p == "incident_io" -> Icons.Outlined.Analytics
        p == "browserbase" || p == "keenable" || p == "keenable_select" || p == "parallel" -> Icons.Outlined.TravelExplore
        p == "auth0" || p == "clerk" || p == "pingone" -> Icons.Outlined.Lock
        p == "crowdstrike" || p == "exabeam" -> Icons.Outlined.Shield
        p == "endor_labs" -> Icons.Outlined.Security
        p == "notion" || p == "anydo" || p == "clickup" -> Icons.Outlined.TaskAlt
        p == "linear" || p == "trello" || p == "monday" -> Icons.Outlined.ViewKanban
        p == "atlassian" -> Icons.Outlined.GroupWork
        p == "dropbox" -> Icons.Outlined.FolderShared
        p == "docusign" || p == "pandadoc" -> Icons.Outlined.Draw
        p == "granola" -> Icons.Outlined.Mic
        p == "figma" || p == "stitch_design" -> Icons.Outlined.Palette
        p == "canva" -> Icons.Outlined.Brush
        p == "blender" || p == "cad_simulation" -> Icons.Outlined.ViewInAr
        p == "invideo" -> Icons.Outlined.Movie
        p == "kling_ai" -> Icons.Outlined.Image
        p == "mobbin" -> Icons.Outlined.Devices
        p == "robotics_overview" || p == "robotics_planning" || p == "mujoco" || p == "hri" -> Icons.Outlined.SmartToy
        p == "robotics_hardware" -> Icons.Outlined.PrecisionManufacturing
        p == "structural_biology" || p == "genomics" -> Icons.Outlined.Biotech
        p == "earth_science" -> Icons.Outlined.Public
        p == "science_overview" || p == "chemistry" || p == "mass_spectrometry" -> Icons.Outlined.Science
        category == McpCategory.GOOGLE_WORKSPACE -> Icons.Outlined.Cloud
        category == McpCategory.GOOGLE_DEV -> Icons.Outlined.Terminal
        category == McpCategory.CLOUD_WEB -> Icons.Outlined.Language
        category == McpCategory.PRODUCTIVITY -> Icons.Outlined.Checklist
        category == McpCategory.DESIGN_MEDIA -> Icons.Outlined.Palette
        category == McpCategory.DEV_INFRA -> Icons.Outlined.Dns
        category == McpCategory.DEVTOOLS_SECURITY -> Icons.Outlined.Security
        category == McpCategory.ROBOTICS_HARDWARE -> Icons.Outlined.SmartToy
        category == McpCategory.SCIENCE_RESEARCH -> Icons.Outlined.Science
        else -> Icons.Outlined.Extension
    }
}

@Composable
internal fun McpCatalogMonogramIcon(
    monogram: String,
    accentHex: Long,
    sizeDp: Int = 42,
    presetType: String = "",
    category: McpCategory? = null,
    name: String = ""
) {
    val accent = Color(accentHex)
    val vectorIcon = remember(presetType, category, name, monogram) {
        if (presetType.isNotBlank() || category != null || name.isNotBlank()) {
            mcpVectorIconFor(presetType, category, name)
        } else {
            when (monogram.lowercase()) {
                "gh" -> Icons.Outlined.Code
                "sd", "sb", "mg", "n4" -> Icons.Outlined.Storage
                "fb" -> Icons.Outlined.LocalFireDepartment
                "gd" -> Icons.Outlined.Description
                "gs" -> Icons.Outlined.TableChart
                "sl" -> Icons.Outlined.Slideshow
                "dr" -> Icons.Outlined.Cloud
                "gm" -> Icons.Outlined.Mail
                "fg" -> Icons.Outlined.Palette
                "cv" -> Icons.Outlined.Brush
                "cf", "nl", "rw", "▲" -> Icons.Outlined.CloudUpload
                "pm" -> Icons.Outlined.Api
                else -> Icons.Outlined.Hub
            }
        }
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.size(sizeDp.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = vectorIcon,
                contentDescription = name.ifBlank { presetType.ifBlank { monogram } },
                tint = accent,
                modifier = Modifier.size((sizeDp * 0.54f).dp)
            )
        }
    }
}

@Composable
internal fun McpCategoryHeader(
    category: McpCategory,
    count: Int,
    isThai: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = Color(category.accentHex)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(16.dp)
                .background(accent, RoundedCornerShape(999.dp))
        )
        Text(
            text = if (isThai) category.titleTh else category.titleEn,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = accent.copy(alpha = 0.14f)
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
internal fun McpCatalogControls(
    query: String,
    onQueryChange: (String) -> Unit,
    selectedCategory: McpCategory?,
    onSelectCategory: (McpCategory?) -> Unit,
    isThai: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    if (isThai) "ค้นหาโปรแกรม เช่น Google Docs, Figma, Cloudflare..."
                    else "Search apps like Google Docs, Figma, Cloudflare...",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = if (isThai) "ล้างคำค้น" else "Clear",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mcp_catalog_search")
        )

        val categoryCounts = remember {
            McpCatalog.browseCategories.associateWith { cat ->
                McpCatalog.items.count { it.category == cat }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { onSelectCategory(null) },
                label = {
                    Text(
                        if (isThai) "ทั้งหมด (${McpCatalog.items.size})"
                        else "All (${McpCatalog.items.size})",
                        maxLines = 1
                    )
                },
                modifier = Modifier.testTag("mcp_cat_all")
            )
            McpCatalog.browseCategories.forEach { cat ->
                val count = categoryCounts[cat] ?: 0
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { onSelectCategory(if (selectedCategory == cat) null else cat) },
                    label = {
                        Text(
                            "${if (isThai) cat.titleTh else cat.titleEn} ($count)",
                            maxLines = 1
                        )
                    },
                    modifier = Modifier.testTag("mcp_cat_${cat.id}")
                )
            }
        }
    }
}

@Composable
internal fun McpCatalogItemRow(
    item: McpCatalogItem,
    isAdded: Boolean,
    isThai: Boolean,
    onAddOrOpen: () -> Unit
) {
    Surface(
        onClick = onAddOrOpen,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isAdded) Color(item.accentHex).copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("catalog_item_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            McpCatalogMonogramIcon(
                monogram = item.monogram,
                accentHex = item.accentHex,
                sizeDp = 40,
                presetType = item.presetType,
                category = item.category,
                name = item.name
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isThai) item.descriptionTh else item.descriptionEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(4.dp))
            if (isAdded) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(item.accentHex).copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, Color(item.accentHex).copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Check,
                            contentDescription = if (isThai) "เพิ่มแล้ว" else "Added",
                            tint = Color(item.accentHex),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isThai) "เปิด" else "Open",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(item.accentHex)
                        )
                    }
                }
            } else {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = if (isThai) "เพิ่ม ${item.name}" else "Add ${item.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

internal fun LazyListScope.addCategorizedCatalogItems(
    query: String,
    selectedCategory: McpCategory?,
    installedServers: List<McpServerEntity>,
    isThai: Boolean,
    onAddCatalogItem: (McpCatalogItem) -> Unit,
    onOpenServer: (McpServerEntity) -> Unit
) {
    val filtered = McpCatalog.search(query, selectedCategory)
    val grouped = McpCatalog.browseCategories.mapNotNull { cat ->
        val list = filtered.filter { it.category == cat }
        if (list.isEmpty()) null else cat to list
    }
    if (grouped.isEmpty()) {
        item(key = "catalog_empty") {
            Text(
                text = if (isThai) "ไม่พบโปรแกรมที่ตรงกับคำค้น ลองใช้ปุ่ม \"สร้างให้เลย\" ด้านบน"
                else "No matching apps found. Try \"Create it\" above.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        }
        return
    }

    val byPreset = installedServers.associateBy { it.presetType.lowercase() }
    val byName = installedServers.associateBy { it.name.lowercase() }
    grouped.forEach { (category, list) ->
        item(key = "catalog_header_${category.id}", contentType = "catalog_header") {
            McpCategoryHeader(category = category, count = list.size, isThai = isThai)
        }
        items(list, key = { "catalog_${it.id}" }, contentType = { "catalog_row" }) { catalogItem ->
            val existing = byPreset[catalogItem.presetType.lowercase()]
                ?: byName[catalogItem.name.lowercase()]
            McpCatalogItemRow(
                item = catalogItem,
                isAdded = existing != null,
                isThai = isThai,
                onAddOrOpen = {
                    if (existing != null) onOpenServer(existing)
                    else onAddCatalogItem(catalogItem)
                }
            )
        }
    }
}
