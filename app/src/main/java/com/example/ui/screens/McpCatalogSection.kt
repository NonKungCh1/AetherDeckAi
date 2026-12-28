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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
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

@Composable
internal fun McpCatalogMonogramIcon(
    monogram: String,
    accentHex: Long,
    sizeDp: Int = 42
) {
    val accent = Color(accentHex)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.size(sizeDp.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = monogram,
                color = accent,
                fontSize = if (monogram.length >= 2) 13.sp else 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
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
                sizeDp = 40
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
