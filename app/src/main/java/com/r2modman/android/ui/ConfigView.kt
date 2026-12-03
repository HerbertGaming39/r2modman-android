package com.r2modman.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.r2modman.android.data.CfgSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ConfigView(vm: AppViewModel, onOpen: (File) -> Unit) {
    val profile = vm.activeProfile
    val modCount = profile?.mods?.size ?: 0
    var files by remember { mutableStateOf<List<File>>(emptyList()) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(profile?.name, modCount) {
        files = withContext(Dispatchers.IO) { vm.configFiles() }
    }

    val visible = if (query.isBlank()) {
        files
    } else {
        files.filter { it.name.contains(query.trim(), ignoreCase = true) }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            LabeledInput(
                label = "Search",
                value = query,
                onValueChange = { query = it },
                placeholder = "Search config files",
                modifier = Modifier.weight(1f),
            )
        }

        StatusLine(vm)

        if (visible.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.Edit,
                title = "No config files",
                subtitle = "They appear once a mod that ships a BepInEx config is enabled.",
            )
            return@Column
        }

        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(visible, key = { it.absolutePath }) { file ->
                ExpandableCard(
                    expanded = false,
                    onToggle = { onOpen(file) },
                    title = {
                        Column {
                            Text(
                                file.nameWithoutExtension,
                                color = ModmanColors.TextStrong,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                vm.relativeName(file),
                                color = ModmanColors.TextSecondary,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
fun ConfigEditorScreen(vm: AppViewModel, path: String, onBack: () -> Unit) {
    val file = remember(path) { File(path) }
    var sections by remember(path) { mutableStateOf<List<CfgSection>>(emptyList()) }
    var edits by remember(path) { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var loaded by remember(path) { mutableStateOf(false) }

    LaunchedEffect(path) {
        sections = withContext(Dispatchers.IO) { vm.loadConfig(file) }
        loaded = true
    }

    Column(Modifier.fillMaxSize()) {
        PageTopBar(
            title = file.name,
            subtitle = vm.relativeName(file),
            onBack = onBack,
            actions = {
                ModmanButton(
                    "Save",
                    primary = true,
                    enabled = edits.isNotEmpty(),
                    onClick = { vm.saveConfig(file, edits) },
                )
            },
        )

        StatusLine(vm)

        if (loaded && sections.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.Edit,
                title = "Nothing to edit",
                subtitle = "This config file has no sections or keys yet.",
            )
            return@Column
        }

        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            sections.forEach { section ->
                item(key = "section-${section.name}-${section.entries.size}") {
                    Text(
                        section.name,
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                items(section.entries, key = { "line-${it.lineIndex}" }) { entry ->
                    LabeledInput(
                        label = entry.key,
                        value = edits[entry.lineIndex] ?: entry.value,
                        onValueChange = { value -> edits = edits + (entry.lineIndex to value) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
