package com.r2modman.android.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.r2modman.android.data.Games

@Composable
fun SettingsScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenHelp: () -> Unit,
) {
    val profile = vm.activeProfile
    val clipboard = LocalClipboardManager.current
    var codeDialog by remember { mutableStateOf(false) }
    var codeValue by remember { mutableStateOf("") }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.chooseGameFolder(uri)
    }
    val zipExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) vm.exportProfileZip(uri)
    }

    Column(Modifier.fillMaxSize()) {
        PageTopBar(title = "Settings", onBack = onBack)

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            SettingsSection("Game") {
                Text(
                    Games.byId(vm.selectedGame.id).name,
                    color = ModmanColors.TextStrong,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModmanButton("Change game", onClick = onOpenGames)
                    if (vm.defaultGameId != vm.selectedGame.id) {
                        ModmanButton("Set as default", onClick = { vm.setDefaultGame(vm.selectedGame) })
                    }
                }
                SettingsHint("Selects the Thunderstore community this profile installs from.")
            }

            SettingsSection("Game folder") {
                Text(
                    vm.folderLabel() ?: "Not selected",
                    color = ModmanColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModmanButton("Choose folder", onClick = { folderPicker.launch(null) })
                    ModmanButton("Copy mods", enabled = profile != null, onClick = { vm.pushToGameFolder() })
                    if (vm.gameFolder != null) {
                        ModmanButton("Forget", onClick = { vm.clearGameFolder() })
                    }
                }
                SettingsHint(
                    "Pick the folder the modded game reads — for example the shared-storage folder a " +
                        "Winlator / GameNative / GameHub install uses. Enabled mod files are copied into it.",
                )
            }

            SettingsSection("Profile") {
                Text(
                    profile?.name ?: "No profile selected",
                    color = ModmanColors.TextStrong,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModmanButton("Export as code", enabled = profile != null, onClick = {
                        codeValue = vm.exportProfileCode().orEmpty()
                        codeDialog = true
                    })
                    ModmanButton("Export as file", enabled = profile != null, onClick = {
                        zipExport.launch("${(profile?.name ?: "profile")}.zip")
                    })
                }
                SettingsHint("The code can be pasted on another device under Profiles → Import.")
            }

            SettingsSection("Storage") {
                Text(
                    "files/modman/profiles/${profile?.name ?: "<profile>"}",
                    color = ModmanColors.TextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModmanButton("Refresh online list", onClick = { vm.loadOnline(force = true) })
                    ModmanButton("Refresh profiles", onClick = { vm.refresh() })
                }
                SettingsHint("App-private path holding the real BepInEx tree for each profile.")
            }

            SettingsSection("About") {
                Text("r2modman for Android 0.1.0", color = ModmanColors.TextStrong)
                Text(
                    "An unofficial Android port of r2modman by ebkr, MIT licensed.",
                    color = ModmanColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                ModmanButton("Open help", onClick = onOpenHelp)
            }

            Spacer(Modifier.height(12.dp))
        }

        StatusLine(vm)
    }

    if (codeDialog) {
        ModmanDialog(
            title = "Export as code",
            subtitle = "Copy this code and paste it under Profiles → Import on another device.",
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
                maxLines = 10,
            )
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, color = ModmanColors.TextStrong, style = MaterialTheme.typography.titleSmall)
        content()
    }
}

@Composable
private fun SettingsHint(text: String) {
    Text(
        text,
        color = ModmanColors.TextSecondary,
        style = MaterialTheme.typography.labelSmall,
    )
}

@Composable
fun HelpScreen(vm: AppViewModel, onBack: () -> Unit, onOpenGames: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(Modifier.fillMaxSize()) {
        PageTopBar(title = "Help", onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            HelpBlock(
                "How it works",
                "Pick a game, then a profile. A profile keeps its own BepInEx tree, so every game " +
                    "and load order stays separate. Installed mods are downloaded from Thunderstore " +
                    "and unpacked into the profile.",
            )
            HelpBlock(
                "Getting mods into the game",
                "Choose the game folder in Settings, then press Copy to game folder. Enabled mod " +
                    "files are copied there. BepInEx itself has to come from the game's own mod " +
                    "installer, for example BepInExPack from Thunderstore.",
            )
            HelpBlock(
                "Sharing profiles",
                "Profiles → Import accepts a profile code or an exported .zip. Settings → Profile " +
                    "exports the current profile either way.",
            )
            HelpBlock(
                "Online packages",
                "The Online view lists the Thunderstore community for the selected game. Install a " +
                    "version and its dependencies are resolved automatically.",
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModmanButton("Back to games", onClick = onOpenGames)
                ModmanButton("Upstream wiki", onClick = {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("https://github.com/ebkr/r2modmanPlus/wiki"),
                            ),
                        )
                    }
                })
            }
            StatusLine(vm)
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun HelpBlock(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = ModmanColors.TextStrong, style = MaterialTheme.typography.titleSmall)
        Text(body, color = ModmanColors.Text, style = MaterialTheme.typography.bodySmall)
    }
}
