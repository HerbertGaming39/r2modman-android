package com.r2modman.android.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.r2modman.android.data.InstalledMod

@Composable
fun LocalView(vm: AppViewModel) {
    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.installLocalZip(uri)
    }
    var expandedName by remember { mutableStateOf<String?>(null) }
    val mods = vm.localMods

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Local mods are installed from a .zip file instead of Thunderstore.",
                color = ModmanColors.TextSecondary,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            ModmanButton("Import local mod", primary = true, onClick = {
                zipPicker.launch(arrayOf("application/zip", "*/*"))
            })
        }

        StatusLine(vm)

        if (mods.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.Warning,
                title = "No local mods",
                subtitle = "Import a local mod by picking a Thunderstore-style .zip file.",
            )
            return@Column
        }

        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(mods, key = { it.fullName }) { mod ->
                LocalModCard(
                    vm = vm,
                    mod = mod,
                    expanded = expandedName == mod.fullName,
                    onToggle = {
                        expandedName = if (expandedName == mod.fullName) null else mod.fullName
                    },
                )
            }
        }
    }
}

@Composable
private fun LocalModCard(
    vm: AppViewModel,
    mod: InstalledMod,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    ExpandableCard(
        expanded = expanded,
        onToggle = onToggle,
        leading = {
            Checkbox(
                checked = mod.enabled,
                onCheckedChange = { vm.toggleMod(mod.fullName) },
                colors = CheckboxDefaults.colors(
                    checkedColor = MaterialTheme.colorScheme.primary,
                    uncheckedColor = ModmanColors.Border,
                ),
            )
        },
        imageUrl = null,
        title = {
            Column {
                Text(
                    mod.displayName,
                    color = if (mod.enabled) ModmanColors.TextStrong else ModmanColors.TextSecondary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "v${mod.version} · ${mod.files.size} file(s) · local",
                    color = ModmanColors.TextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        description = {
            mod.manifest?.description?.takeIf { it.isNotBlank() }?.let { text ->
                Text(text, color = ModmanColors.Text, style = MaterialTheme.typography.bodySmall)
            }
            mod.files.take(6).forEach { file ->
                Text(file, color = ModmanColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
            }
        },
        footer = {
            ModmanButton(
                if (mod.enabled) "Disable" else "Enable",
                onClick = { vm.toggleMod(mod.fullName) },
            )
            ModmanButton("Uninstall", danger = true, onClick = { vm.uninstallMod(mod.fullName) })
        },
    )
}
