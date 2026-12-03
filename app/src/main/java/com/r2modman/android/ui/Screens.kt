package com.r2modman.android.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.r2modman.android.data.GameDefinition
import com.r2modman.android.data.Games
import com.r2modman.android.data.InstalledMod
import com.r2modman.android.data.ProfileEntry
import com.r2modman.android.data.TsPackage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val MAX_ONLINE_ROWS = 250

@Composable
fun ProfilesScreen(vm: AppViewModel, onOpenProfile: (String) -> Unit) {
    var showCreate by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ProfileEntry?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importProfile(uri)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ModmanTopBar("r2modman", "Android port · ${vm.profiles.size} profile(s)") },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            StatusLine(vm)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(onClick = { showCreate = true }, modifier = Modifier.weight(1f)) { Text("New profile") }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/zip", "*/*")) },
                    modifier = Modifier.weight(1f),
                ) { Text("Import zip") }
            }
            if (vm.profiles.isEmpty()) {
                EmptyHint("No profiles yet.\nCreate one to start managing mods.", Modifier.weight(1f))
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(vm.profiles, key = { it.name }) { profile ->
                        ProfileCard(
                            profile = profile,
                            onOpen = { onOpenProfile(profile.name) },
                            onDelete = { pendingDelete = profile },
                        )
                    }
                }
            }
        }
    }

    if (showCreate) {
        CreateProfileDialog(
            onDismiss = { showCreate = false },
            onCreate = { name, game ->
                showCreate = false
                vm.createProfile(name, game)
                onOpenProfile(name.trim())
            },
        )
    }

    pendingDelete?.let { profile ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete ${profile.name}?") },
            text = {
                Text("Removes the profile and its ${profile.mods.size} installed mod file set. Downloaded Thunderstore packages are unaffected.")
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    vm.deleteProfile(profile.name)
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ProfileCard(profile: ProfileEntry, onOpen: () -> Unit, onDelete: () -> Unit) {
    val enabled = profile.mods.count { it.enabled }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(profile.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${Games.byId(profile.gameId).name} · $enabled/${profile.mods.size} mods enabled",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onDelete) { Text("Delete") }
        }
    }
}

@Composable
private fun CreateProfileDialog(onDismiss: () -> Unit, onCreate: (String, GameDefinition) -> Unit) {
    var name by remember { mutableStateOf("") }
    var game by remember { mutableStateOf(Games.default) }
    var menuOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Profile name") },
                    singleLine = true,
                )
                Box {
                    OutlinedButton(onClick = { menuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(game.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        Games.all.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.name) },
                                onClick = {
                                    game = option
                                    menuOpen = false
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name, game) }, enabled = name.isNotBlank()) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ProfileScreen(
    vm: AppViewModel,
    profileName: String,
    onBack: () -> Unit,
    onOpenPackage: (String) -> Unit,
    onOpenConfig: (File) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var tab by remember { mutableStateOf(0) }
    val profile = vm.profiles.firstOrNull { it.name == profileName }

    val zipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.installLocalZip(uri)
    }

    LaunchedEffect(profileName) {
        vm.selectProfile(profileName)
        vm.loadOnline(false)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ModmanTopBar(
                title = profileName,
                subtitle = profile?.let {
                    "${Games.byId(it.gameId).name} · ${it.mods.count { mod -> mod.enabled }}/${it.mods.size} mods"
                },
                onBack = onBack,
                actions = { TextButton(onClick = onOpenSettings) { Text("Settings") } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(
                selectedTabIndex = tab,
                containerColor = MaterialTheme.colorScheme.background,
            ) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Installed") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Thunderstore") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Config") })
            }
            StatusLine(vm)
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> InstalledTab(
                        vm = vm,
                        profile = profile,
                        onInstallFromFile = { zipLauncher.launch(arrayOf("application/zip", "*/*")) },
                    )
                    1 -> OnlineTab(vm = vm, onOpenPackage = onOpenPackage)
                    else -> ConfigTab(vm = vm, profileName = profileName, onOpen = onOpenConfig)
                }
            }
        }
    }
}

@Composable
private fun InstalledTab(
    vm: AppViewModel,
    profile: ProfileEntry?,
    onInstallFromFile: () -> Unit,
) {
    if (profile == null) {
        EmptyHint("This profile no longer exists.")
        return
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = onInstallFromFile, modifier = Modifier.weight(1f)) { Text("Install file") }
            Button(onClick = { vm.pushToGameFolder() }, modifier = Modifier.weight(1f)) { Text("Copy to game") }
        }
        Text(
            vm.gameFolder?.let { "Game folder: ${vm.folderLabel()}" } ?: "No game folder selected",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (profile.mods.isEmpty()) {
            EmptyHint(
                "No mods installed.\nOpen the Thunderstore tab to add some.",
                Modifier.padding(top = 24.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(profile.mods, key = { it.fullName }) { mod ->
                    ModCard(
                        mod = mod,
                        onToggle = { vm.toggleMod(mod.fullName) },
                        onUninstall = { vm.uninstallMod(mod.fullName) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ModCard(mod: InstalledMod, onToggle: () -> Unit, onUninstall: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    mod.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${mod.fullName} · v${mod.version}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${mod.files.size} file(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Switch(checked = mod.enabled, onCheckedChange = { onToggle() })
                TextButton(onClick = { confirm = true }) { Text("Remove") }
            }
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Remove ${mod.displayName}?") },
            text = { Text("Deletes this mod's files from the profile. Shared files are left to whichever mod still tracks them.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    onUninstall()
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun OnlineTab(vm: AppViewModel, onOpenPackage: (String) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = vm.onlineQuery,
            onValueChange = { vm.updateOnlineQuery(it) },
            label = { Text("Search ${vm.onlineGame.name}") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${vm.visiblePackages.size} package(s)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { vm.loadOnline(true) }) { Text("Reload") }
        }
        if (vm.onlineLoading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        vm.onlineMessage?.let { message ->
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        val packages = vm.visiblePackages
        if (packages.isEmpty() && !vm.onlineLoading && vm.onlineMessage == null) {
            EmptyHint("No packages to show.", Modifier.padding(top = 24.dp))
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(packages.take(MAX_ONLINE_ROWS), key = { it.fullName }) { pkg ->
                PackageCard(pkg = pkg, onClick = { onOpenPackage(pkg.fullName) })
            }
        }
    }
}

@Composable
private fun PackageCard(pkg: TsPackage, onClick: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    pkg.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (pkg.isPinned) {
                    Badge("pinned")
                }
                Text(
                    pkg.owner,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            val latest = pkg.latest
            Text(
                buildString {
                    append("v${latest?.versionNumber ?: "?"}")
                    append(" · ${pkg.downloadCountText} downloads")
                    val dependencies = latest?.dependencies.orEmpty()
                    if (dependencies.isNotEmpty()) append(" · ${dependencies.size} deps")
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            latest?.description?.takeIf { it.isNotBlank() }?.let { description ->
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ConfigTab(vm: AppViewModel, profileName: String, onOpen: (File) -> Unit) {
    var files by remember(profileName) { mutableStateOf<List<File>>(emptyList()) }
    val modCount = vm.profiles.firstOrNull { it.name == profileName }?.mods?.size ?: 0

    LaunchedEffect(profileName, modCount) {
        files = withContext(Dispatchers.IO) { vm.configFiles() }
    }

    if (files.isEmpty()) {
        EmptyHint("No BepInEx config files yet.\nThey appear once a mod that ships a config is enabled.")
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(files, key = { it.absolutePath }) { file ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    Modifier.fillMaxWidth().clickable { onOpen(file) }.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(file.nameWithoutExtension, style = MaterialTheme.typography.titleSmall)
                    Text(
                        vm.relativeName(file),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
