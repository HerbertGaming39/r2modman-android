package com.r2modman.android.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.r2modman.android.data.GameDefinition

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfilesScreen(
    vm: AppViewModel,
    game: GameDefinition,
    onBack: () -> Unit,
    onOpenManager: () -> Unit,
) {
    var showCreate by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<String?>(null) }
    var showImport by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<String?>(null) }
    var codeInput by remember { mutableStateOf("") }

    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importProfileZip(uri)
    }

    LaunchedEffect(game.id) {
        if (vm.selectedGame.id != game.id) vm.selectGame(game)
    }

    val profiles = vm.selectedGameProfiles
    val active = vm.activeProfileName

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Hero("Select a profile", "Select the profile you'd like to use.")

        NotificationBar(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                "← Back to game selection",
                color = ModmanColors.Link,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.clickable(onClick = onBack),
            )
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (profiles.isEmpty()) {
                Text(
                    "No profiles yet.\nCreate one to start managing mods.",
                    color = ModmanColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(20.dp),
                )
            }
            profiles.forEach { profile ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable { vm.selectProfile(profile.name) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Text(
                        profile.name,
                        color = if (active == profile.name) ModmanColors.Link else ModmanColors.Text,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (active == profile.name) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${profile.mods.count { it.enabled }}/${profile.mods.size} mods enabled",
                        color = ModmanColors.TextSecondary,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                HorizontalRule(Modifier.padding(horizontal = 16.dp))
            }
        }

        HorizontalRule()
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ModmanButton("Select", primary = true, enabled = active != null, onClick = onOpenManager)
            ModmanButton(
                "Rename",
                enabled = active != null && active != "Default",
                onClick = { renameTarget = active },
            )
            ModmanButton("Create", onClick = { showCreate = true })
            ModmanButton("Import", onClick = { showImport = true })
            ModmanButton("Delete", danger = true, enabled = active != null, onClick = { deleteTarget = active })
        }
        StatusLine(vm)
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        ModmanDialog(
            title = "Create a profile",
            subtitle = "Profiles keep their own mod list for ${game.name}.",
            onDismiss = { showCreate = false },
            actions = {
                ModmanButton("Cancel", onClick = { showCreate = false })
                ModmanButton("Create", primary = true, enabled = name.isNotBlank(), onClick = {
                    vm.createProfile(name)
                    showCreate = false
                })
            },
        ) {
            LabeledInput("Profile name", name, { name = it }, placeholder = "My profile")
            Text(game.name, color = ModmanColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
        }
    }

    renameTarget?.let { target ->
        var name by remember(target) { mutableStateOf(target) }
        ModmanDialog(
            title = "Rename $target",
            onDismiss = { renameTarget = null },
            actions = {
                ModmanButton("Cancel", onClick = { renameTarget = null })
                ModmanButton("Rename", primary = true, enabled = name.isNotBlank(), onClick = {
                    vm.renameProfile(target, name)
                    renameTarget = null
                })
            },
        ) {
            LabeledInput("Profile name", name, { name = it })
        }
    }

    if (showImport) {
        ModmanDialog(
            title = "Import a profile",
            subtitle = "Paste a profile code, or pick an exported profile .zip.",
            onDismiss = { showImport = false },
            actions = {
                ModmanButton("Cancel", onClick = { showImport = false })
                ModmanButton("Import .zip", onClick = {
                    showImport = false
                    zipPicker.launch(arrayOf("application/zip", "*/*"))
                })
                ModmanButton("Import code", primary = true, enabled = codeInput.isNotBlank(), onClick = {
                    vm.importProfileCode(codeInput)
                    codeInput = ""
                    showImport = false
                })
            },
        ) {
            LabeledInput(
                "Profile code",
                codeInput,
                { codeInput = it },
                placeholder = "eyJwcm9maWxlTmFtZSI6...",
                singleLine = false,
            )
        }
    }

    deleteTarget?.let { target ->
        ModmanDialog(
            title = "Delete $target?",
            subtitle = "Removes the profile and its installed mod files. Downloaded Thunderstore packages are kept.",
            onDismiss = { deleteTarget = null },
            actions = {
                ModmanButton("Cancel", onClick = { deleteTarget = null })
                ModmanButton("Delete", danger = true, onClick = {
                    vm.deleteProfile(target)
                    deleteTarget = null
                })
            },
        ) {
            Box(Modifier.height(4.dp))
        }
    }
}
