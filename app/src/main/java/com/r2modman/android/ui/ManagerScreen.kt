package com.r2modman.android.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManagerScreen(
    vm: AppViewModel,
    view: ManagerView,
    onSelectView: (ManagerView) -> Unit,
    onOpenGames: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenConfig: (File) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHelp: () -> Unit,
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val wide = LocalConfiguration.current.screenWidthDp >= 720
    val clipboard = LocalClipboardManager.current

    var exportMenu by remember { mutableStateOf(false) }
    var codeDialog by remember { mutableStateOf(false) }
    var codeValue by remember { mutableStateOf("") }

    val zipExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) vm.exportProfileZip(uri)
    }

    LaunchedEffect(view) {
        if (view == ManagerView.Online && vm.onlinePackages.isEmpty() && !vm.onlineLoading) {
            vm.loadOnline()
        }
    }

    val game = vm.selectedGame
    val profile = vm.activeProfile

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // ---------------------------------------------------------- activity bar
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!wide) {
                IconAction(Icons.Filled.Menu, contentDescription = "Open menu", onClick = {
                    scope.launch { drawerState.open() }
                })
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onOpenGames)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(20.dp).clip(RoundedCornerShape(2.dp)).background(ModmanColors.BorderSecondary),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (game.coverUrl.isNotEmpty()) {
                            AsyncImage(
                                model = game.coverUrl,
                                contentDescription = game.name,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        game.name,
                        color = ModmanColors.Text,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text("/", color = ModmanColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
            Box(
                Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onOpenProfiles)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Layers,
                        contentDescription = "Profile",
                        tint = ModmanColors.TextSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        profile?.name ?: "Select profile",
                        color = if (profile != null) ModmanColors.Text else ModmanColors.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Box {
                IconAction(Icons.Filled.Share, contentDescription = "Export profile", onClick = {
                    exportMenu = true
                })
                DropdownMenu(expanded = exportMenu, onDismissRequest = { exportMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Export as code") },
                        onClick = {
                            exportMenu = false
                            codeValue = vm.exportProfileCode().orEmpty()
                            codeDialog = true
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Export as file") },
                        onClick = {
                            exportMenu = false
                            val name = profile?.name ?: "profile"
                            zipExport.launch("${name.replace(Regex("[^A-Za-z0-9 ._-]"), "_")}.zip")
                        },
                    )
                }
            }
        }
        HorizontalRule()

        // --------------------------------------------------------------- layout
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                SideMenu(
                    vm = vm,
                    view = view,
                    onSelectView = onSelectView,
                    onOpenSettings = onOpenSettings,
                    onOpenHelp = onOpenHelp,
                )
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    ManagerContent(vm, view, onOpenConfig)
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(drawerContainerColor = ModmanColors.Background) {
                        SideMenu(
                            vm = vm,
                            view = view,
                            onSelectView = { next ->
                                onSelectView(next)
                                scope.launch { drawerState.close() }
                            },
                            onOpenSettings = {
                                scope.launch { drawerState.close() }
                                onOpenSettings()
                            },
                            onOpenHelp = {
                                scope.launch { drawerState.close() }
                                onOpenHelp()
                            },
                        )
                    }
                },
            ) {
                Box(Modifier.fillMaxSize()) {
                    ManagerContent(vm, view, onOpenConfig)
                }
            }
        }
    }

    if (codeDialog) {
        ModmanDialog(
            title = "Export as code",
            subtitle = "Share this profile code, or paste it on another device.",
            onDismiss = { codeDialog = false },
            actions = {
                ModmanButton("Close", onClick = { codeDialog = false })
                ModmanButton("Copy", primary = true, enabled = codeValue.isNotEmpty(), onClick = {
                    clipboard.setText(AnnotatedString(codeValue))
                    codeDialog = false
                })
            },
        ) {
            Text(
                codeValue.ifEmpty { "Select a profile first." },
                color = ModmanColors.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 8,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ManagerContent(vm: AppViewModel, view: ManagerView, onOpenConfig: (File) -> Unit) {
    when (view) {
        ManagerView.Online -> OnlineView(vm)
        ManagerView.Installed -> InstalledView(vm)
        ManagerView.Local -> LocalView(vm)
        ManagerView.Config -> ConfigView(vm, onOpenConfig)
    }
}

@Composable
private fun SideMenu(
    vm: AppViewModel,
    view: ManagerView,
    onSelectView: (ManagerView) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHelp: () -> Unit,
) {
    val profile = vm.activeProfile
    Column(
        Modifier
            .width(238.dp)
            .fillMaxHeight()
            .background(ModmanColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SectionLabel(vm.selectedGame.name)

        ModmanButton(
            text = if (profile == null) "Select a profile" else "Copy to game folder",
            primary = true,
            fillWidth = true,
            onClick = {
                if (profile == null) {
                    onSelectView(ManagerView.Installed)
                } else {
                    vm.pushToGameFolder()
                }
            },
        )
        Text(
            vm.gameFolder?.let { "Game folder selected" } ?: "No game folder selected",
            color = ModmanColors.TextSecondary,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
        )

        Spacer(Modifier.height(4.dp))
        HorizontalRule()
        Spacer(Modifier.height(4.dp))

        SectionLabel("Mods")
        MenuEntry(
            icon = Icons.Filled.Folder,
            label = "Installed",
            count = profile?.mods?.size ?: 0,
            selected = view == ManagerView.Installed,
            onClick = { onSelectView(ManagerView.Installed) },
        )
        MenuEntry(
            icon = Icons.Filled.Public,
            label = "Online",
            count = vm.filteredPackages.size,
            selected = view == ManagerView.Online,
            onClick = { onSelectView(ManagerView.Online) },
        )
        MenuEntry(
            icon = Icons.Filled.Edit,
            label = "Local",
            count = vm.localMods.size,
            selected = view == ManagerView.Local,
            onClick = { onSelectView(ManagerView.Local) },
        )

        Spacer(Modifier.height(4.dp))
        HorizontalRule()
        Spacer(Modifier.height(4.dp))

        SectionLabel("Other")
        MenuEntry(
            icon = Icons.Filled.Edit,
            label = "Config editor",
            count = null,
            selected = view == ManagerView.Config,
            onClick = { onSelectView(ManagerView.Config) },
        )
        MenuEntry(
            icon = Icons.Filled.Settings,
            label = "Settings",
            count = null,
            selected = false,
            onClick = onOpenSettings,
        )
        MenuEntry(
            icon = Icons.Filled.HelpOutline,
            label = "Help",
            count = null,
            selected = false,
            onClick = onOpenHelp,
        )

        Spacer(Modifier.height(8.dp))
        if (profile == null) {
            NotificationBar(Modifier.padding(top = 4.dp)) {
                Text(
                    "Pick a profile in the Installed view to install mods.",
                    color = ModmanColors.TextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun MenuEntry(
    icon: ImageVector,
    label: String,
    count: Int?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) ModmanColors.NavActive else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (selected) Color.White else ModmanColors.MenuItem,
            modifier = Modifier.size(18.dp),
        )
        Text(
            label,
            modifier = Modifier.weight(1f),
            color = if (selected) Color.White else ModmanColors.MenuItem,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (count != null) {
            ModmanTag(count.toString(), tone = if (selected) TagTone.Light else TagTone.Inactive)
        }
    }
}
