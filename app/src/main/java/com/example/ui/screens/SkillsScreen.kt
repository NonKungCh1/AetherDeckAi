package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SkillEntity
import com.example.i18n.LocalAppStrings
import com.example.ui.components.StatusPill
import com.example.ui.theme.TerminalEmerald

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkillsScreen(
    skills: List<SkillEntity>,
    onToggleEnabled: (SkillEntity) -> Unit,
    onToggleInstalled: (SkillEntity) -> Unit,
    onSaveSkill: (String?, String, String, String, String, String) -> Unit,
    onImportMarkdown: (String) -> Unit,
    onDeleteSkill: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedCategory by remember { mutableStateOf("ALL") }
    var editingSkill by remember { mutableStateOf<SkillEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }

    val categories = remember(skills) {
        listOf("ALL") + skills.map { it.category }.distinct().sorted()
    }
    val filtered = remember(skills, selectedCategory) {
        if (selectedCategory == "ALL") skills
        else skills.filter { it.category == selectedCategory }
    }
    val activeCount = skills.count { it.isInstalled && it.isEnabled }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(strings.skillsTitle, style = MaterialTheme.typography.headlineMedium)
                Text(
                    strings.skillsSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(
                text = "${strings.skillsActiveCount}: $activeCount",
                dotColor = TerminalEmerald
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    editingSkill = null
                    showEditor = true
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("create_skill_button")
            ) {
                Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.createSkill, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = { showImport = true },
                modifier = Modifier
                    .weight(1f)
                    .testTag("import_skill_button")
            ) {
                Icon(Icons.Outlined.FileUpload, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.importMarkdown, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(if (cat == "ALL") strings.allCategories else cat) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(filtered, key = { it.id }) { skill ->
                SkillItemCard(
                    skill = skill,
                    onToggleEnabled = { onToggleEnabled(skill) },
                    onToggleInstalled = { onToggleInstalled(skill) },
                    onEdit = {
                        editingSkill = skill
                        showEditor = true
                    },
                    onDelete = { onDeleteSkill(skill.id) }
                )
            }
        }
    }

    if (showEditor) {
        SkillEditorDialog(
            initial = editingSkill,
            onDismiss = { showEditor = false },
            onSave = { name, desc, cat, instructions, tags ->
                onSaveSkill(editingSkill?.id, name, desc, cat, instructions, tags)
                showEditor = false
            }
        )
    }

    if (showImport) {
        SkillImportDialog(
            onDismiss = { showImport = false },
            onImport = { md ->
                onImportMarkdown(md)
                showImport = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SkillItemCard(
    skill: SkillEntity,
    onToggleEnabled: () -> Unit,
    onToggleInstalled: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (skill.isEnabled) MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("skill_card_${skill.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = skill.name,
                    tint = if (skill.isEnabled) TerminalEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(skill.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${skill.category} • ${if (skill.isBuiltIn) strings.skillBuiltInBadge else strings.skillCustomBadge}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (skill.isInstalled) {
                    Switch(
                        checked = skill.isEnabled,
                        onCheckedChange = { onToggleEnabled() },
                        modifier = Modifier.testTag("skill_toggle_${skill.id}")
                    )
                }
            }

            if (skill.description.isNotBlank()) {
                Text(
                    skill.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (skill.tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    skill.tags.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (skill.isInstalled) {
                    TextButton(onClick = onToggleInstalled) {
                        Text(strings.uninstallSkill, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Button(
                        onClick = onToggleInstalled,
                        modifier = Modifier.testTag("skill_install_${skill.id}")
                    ) {
                        Text(strings.installSkill)
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Outlined.Edit, contentDescription = strings.edit)
                    }
                    if (!skill.isBuiltIn) {
                        IconButton(onClick = onDelete) {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SkillImportDialog(
    isImporting: Boolean = false,
    onDismiss: () -> Unit,
    onImport: (String) -> Unit,
    onImportUri: (Uri) -> Unit = {},
    onImportGithubUrl: (String) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Paste, 1 = File/ZIP, 2 = GitHub
    var mdText by remember { mutableStateOf("") }
    var githubUrl by remember { mutableStateOf("") }

    val skillFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportUri(uri)
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isImporting) onDismiss() },
        title = { Text(strings.importMarkdown) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text(strings.importTabPaste, maxLines = 1) },
                        modifier = Modifier.testTag("skill_import_tab_paste")
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text(strings.importTabFileZip, maxLines = 1) },
                        modifier = Modifier.testTag("skill_import_tab_file")
                    )
                    FilterChip(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        label = { Text(strings.importTabGithub, maxLines = 1) },
                        modifier = Modifier.testTag("skill_import_tab_github")
                    )
                }

                when (selectedTab) {
                    0 -> {
                        OutlinedTextField(
                            value = mdText,
                            onValueChange = { mdText = it },
                            placeholder = { Text(strings.importPasteHint) },
                            minLines = 5,
                            maxLines = 10,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("skill_import_md_input")
                        )
                    }
                    1 -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Outlined.FolderZip,
                                    contentDescription = null,
                                    tint = TerminalEmerald,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = strings.skillFileSupportedHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = {
                                        skillFileLauncher.launch(
                                            arrayOf(
                                                "text/*",
                                                "application/json",
                                                "application/zip",
                                                "application/x-zip-compressed",
                                                "application/octet-stream",
                                                "*/*"
                                            )
                                        )
                                    },
                                    enabled = !isImporting,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("skill_import_pick_file_btn")
                                ) {
                                    if (isImporting) {
                                        CircularProgressIndicator(
                                            Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    } else {
                                        Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.pickSkillFileBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    else -> {
                        OutlinedTextField(
                            value = githubUrl,
                            onValueChange = { githubUrl = it },
                            label = { Text(strings.githubUrlLabel) },
                            placeholder = { Text(strings.githubUrlHint) },
                            leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                            singleLine = true,
                            enabled = !isImporting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("skill_import_github_input")
                        )
                        Text(
                            text = strings.githubUrlHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            when (selectedTab) {
                0 -> Button(
                    onClick = { onImport(mdText) },
                    enabled = mdText.isNotBlank() && !isImporting
                ) {
                    Text(strings.installSkill)
                }
                2 -> Button(
                    onClick = { onImportGithubUrl(githubUrl) },
                    enabled = githubUrl.trim().startsWith("http") && !isImporting,
                    modifier = Modifier.testTag("skill_import_github_submit")
                ) {
                    if (isImporting) {
                        CircularProgressIndicator(
                            Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(strings.importFetchBtn)
                }
                else -> Unit
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isImporting) { Text(strings.cancel) }
        }
    )
}

@Composable
internal fun SkillEditorDialog(
    initial: SkillEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var desc by remember { mutableStateOf(initial?.description.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category ?: "Custom") }
    var instructions by remember { mutableStateOf(initial?.systemInstructions.orEmpty()) }
    var tags by remember { mutableStateOf(initial?.tagsCsv.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) strings.createSkill else strings.editSkill) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.skillNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text(strings.skillDescLabel) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text(strings.skillCategoryLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text(strings.skillInstructionsLabel) },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text(strings.skillTagsLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, desc, category, instructions, tags) },
                enabled = name.isNotBlank() && instructions.isNotBlank()
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
