package com.r2modman.android.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.r2modman.android.data.CfgSection
import com.r2modman.android.data.Games
import com.r2modman.android.data.Paths
import java.io.File

@Composable
fun PackageDetailScreen(vm: AppViewModel, fullName: String, onBack: () -> Unit) {
    LaunchedEffect(fullName) { vm.loadDetail(fullName) }

    val detail = vm.detail
    var chosenVersion by remember(fullName) { mutableStateOf<String?>(null) }
    var versionMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val versions = remember(detail) { detail?.versions.orEmpty().asReversed() }
    val activeVersion = versions.firstOrNull { it.versionNumber == chosenVersion }
        ?: detail?.latest
        ?: versions.firstOrNull()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ModmanTopBar(
                title = detail?.name ?: fullName.substringAfter('-'),
                subtitle = detail?.owner ?: fullName.substringBefore('-'),
                onBack = onBack,
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            StatusLine(vm)

            if (detail == null) {
                if (vm.detailLoading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    EmptyHint("Loading package…")
                } else {
                    EmptyHint("Could not load this package.\nCheck your connection and try again from the Thunderstore tab.")
                }
                return@Column
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                detail.fullName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            if (detail.isPinned) Badge("pinned")
                        }
                        Text(
                            "${detail.downloadCountText} downloads · ${versions.size} version(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        activeVersion?.description?.takeIf { it.isNotBlank() }?.let { description ->
                            Text(description, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { versionMenu = true },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = versions.isNotEmpty(),
                            ) {
                                Text(activeVersion?.versionNumber ?: "No versions")
                            }
                            DropdownMenu(expanded = versionMenu, onDismissRequest = { versionMenu = false }) {
                                versions.forEach { version ->
                                    DropdownMenuItem(
                                        text = {
                                            Text("${version.versionNumber}${if (version.isActive) "" else " (inactive)"}")
                                        },
                                        onClick = {
                                            chosenVersion = version.versionNumber
                                            versionMenu = false
                                        },
                                    )
                                }
                            }
                        }
                        Button(onClick = { vm.installVersion(fullName, activeVersion) }) { Text("Install") }
                    }
                }

                item {
                    val dependencies = activeVersion?.dependencies.orEmpty()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Dependencies (${dependencies.size})", style = MaterialTheme.typography.titleSmall)
                        if (dependencies.isEmpty()) {
                            Text(
                                "None",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            dependencies.forEach { dependency ->
                                Text(
                                    "• $dependency",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            "Install resolves these automatically.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                item {
                    val url = detail.packageUrl.ifBlank {
                        "https://thunderstore.io/package/${detail.owner}/${detail.name}/"
                    }
                    TextButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                    }) { Text("Open on Thunderstore") }
                }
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
        sections = vm.loadConfig(file)
        loaded = true
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ModmanTopBar(
                title = file.name,
                subtitle = vm.relativeName(file),
                onBack = onBack,
                actions = {
                    TextButton(onClick = { vm.saveConfig(file, edits) }, enabled = edits.isNotEmpty()) {
                        Text("Save")
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            StatusLine(vm)
            if (loaded && sections.isEmpty()) {
                EmptyHint("This config file has no sections or keys yet.")
                return@Column
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 48.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                sections.forEach { section ->
                    item(key = "section-${section.name}") {
                        Text(
                            section.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    items(section.entries, key = { "line-${it.lineIndex}" }) { entry ->
                        OutlinedTextField(
                            value = edits[entry.lineIndex] ?: entry.value,
                            onValueChange = { value -> edits = edits + (entry.lineIndex to value) },
                            label = { Text(entry.key) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel, profileName: String, onBack: () -> Unit) {
    val profile = vm.profiles.firstOrNull { it.name == profileName }
    var gameMenu by remember { mutableStateOf(false) }
    var confirmForget by remember { mutableStateOf(false) }

    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.chooseGameFolder(uri)
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) vm.exportProfile(uri)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ModmanTopBar(title = "Profile settings", subtitle = profileName, onBack = onBack) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            StatusLine(vm)
            if (profile == null) {
                EmptyHint("This profile no longer exists.")
                return@Column
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                item {
                    SettingsBlock("Game") {
                        Box {
                            OutlinedButton(
                                onClick = { gameMenu = true },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(Games.byId(profile.gameId).name) }
                            DropdownMenu(expanded = gameMenu, onDismissRequest = { gameMenu = false }) {
                                Games.all.forEach { game ->
                                    DropdownMenuItem(
                                        text = { Text(game.name) },
                                        onClick = {
                                            gameMenu = false
                                            vm.setGame(game)
                                        },
                                    )
                                }
                            }
                        }
                        SettingsHint("Selects the Thunderstore community this profile installs from.")
                    }
                }

                item {
                    SettingsBlock("Game folder") {
                        Text(
                            vm.gameFolder?.let { vm.folderLabel() ?: it.toString() } ?: "Not selected",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { folderLauncher.launch(null) },
                                modifier = Modifier.weight(1f),
                            ) { Text("Choose folder") }
                            OutlinedButton(
                                onClick = { vm.pushToGameFolder() },
                                modifier = Modifier.weight(1f),
                            ) { Text("Copy mods") }
                        }
                        if (vm.gameFolder != null) {
                            TextButton(onClick = { confirmForget = true }) { Text("Forget folder") }
                        }
                        SettingsHint(
                            "Pick the folder the modded game reads — for example the shared-storage folder a " +
                                "Winlator/GameNative install uses. Enabled mod files are copied into it.",
                        )
                    }
                }

                item {
                    SettingsBlock("Transfer") {
                        OutlinedButton(
                            onClick = { exportLauncher.launch("${Paths.sanitize(profile.name)}.zip") },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Export profile .zip") }
                        SettingsHint("Exports the profile manifest plus every installed mod file, so it can be imported again.")
                    }
                }

                item {
                    SettingsBlock("Storage") {
                        Text(
                            "files/modman/profiles/${Paths.sanitize(profile.name)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SettingsHint("App-private path holding the real BepInEx tree for this profile.")
                    }
                }
            }
        }
    }

    if (confirmForget) {
        AlertDialog(
            onDismissRequest = { confirmForget = false },
            title = { Text("Forget game folder?") },
            text = { Text("Installed mods are not touched; only the saved folder permission is dropped.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmForget = false
                    vm.clearGameFolder()
                }) { Text("Forget") }
            },
            dismissButton = { TextButton(onClick = { confirmForget = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SettingsBlock(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        content()
    }
}

@Composable
private fun SettingsHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
