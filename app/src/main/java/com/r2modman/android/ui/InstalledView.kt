package com.r2modman.android.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.r2modman.android.data.InstalledMod

@Composable
fun InstalledView(vm: AppViewModel) {
    val profile = vm.activeProfile
    var sortDialog by remember { mutableStateOf(false) }
    var versionTarget by remember { mutableStateOf<InstalledMod?>(null) }
    val context = LocalContext.current

    if (profile == null) {
        Column(Modifier.fillMaxSize()) {
            EmptyState(
                icon = Icons.Filled.Warning,
                title = "No profile selected",
                subtitle = "Go back to the profiles screen and select one to see its mods.",
            )
            StatusLine(vm)
        }
        return
    }

    val updates = vm.modsWithUpdates
    val mods = vm.installedMods

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LabeledInput(
                label = "Search",
                value = vm.installedQuery,
                onValueChange = vm::updateInstalledQuery,
                placeholder = "Search installed mods",
                modifier = Modifier.weight(1f),
            )
            ModmanButton("Sort", onClick = { sortDialog = true })
        }

        if (updates.isNotEmpty()) {
            NotificationBar(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                warning = true,
            ) {
                Text(
                    "${updates.size} mod(s) can be updated.",
                    color = ModmanColors.Text,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "Update all",
                    color = ModmanColors.Link,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.clickable { vm.updateAllMods() },
                )
            }
        }

        StatusLine(vm)

        if (mods.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.Warning,
                title = "No mods installed",
                subtitle = "You haven't installed any mods yet. Open the Online view to add some.",
            )
            return@Column
        }

        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(mods, key = { it.fullName }) { mod ->
                InstalledModCard(
                    vm = vm,
                    mod = mod,
                    update = updates[mod.fullName],
                    onChangeVersion = { versionTarget = mod },
                    onOpenWebsite = { url ->
                        if (url.isNotBlank()) {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        }
                    },
                )
            }
        }
    }

    versionTarget?.let { mod ->
        VersionPickerDialog(
            vm = vm,
            title = mod.displayName,
            subtitle = "Change the version of ${mod.fullName}.",
            versions = vm.versionsFor(mod.fullName).asReversed(),
            installedVersion = mod.version,
            onDismiss = { versionTarget = null },
            onPick = { version ->
                versionTarget = null
                vm.installVersion(mod.fullName, version)
            },
        )
    }

    if (sortDialog) {
        ModmanDialog(
            title = "Sort by",
            onDismiss = { sortDialog = false },
            actions = {
                ModmanButton("Done", primary = true, onClick = { sortDialog = false })
            },
        ) {
            val options = listOf(AppViewModel.SORT_INSTALLED_NAME, AppViewModel.SORT_INSTALLED_DATE)
            options.forEach { option ->
                val active = vm.installedSort == option
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(if (active) ModmanColors.NavActive else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { vm.setInstalledSort(option, vm.installedSortAscending) }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        option,
                        modifier = Modifier.weight(1f),
                        color = if (active) androidx.compose.ui.graphics.Color.White else ModmanColors.Text,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (active) {
                        ModmanTag(if (vm.installedSortAscending) "Ascending" else "Descending", tone = TagTone.Info)
                    }
                }
            }
            ModmanButton(
                if (vm.installedSortAscending) "Sort descending" else "Sort ascending",
                fillWidth = true,
                onClick = { vm.setInstalledSort(vm.installedSort, !vm.installedSortAscending) },
            )
        }
    }
}

@Composable
private fun InstalledModCard(
    vm: AppViewModel,
    mod: InstalledMod,
    update: com.r2modman.android.data.TsVersion?,
    onChangeVersion: () -> Unit,
    onOpenWebsite: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val manifest = mod.manifest
    val owner = mod.fullName.substringBefore('-', "")

    ExpandableCard(
        expanded = expanded,
        onToggle = { expanded = !expanded },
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        mod.displayName,
                        color = if (mod.enabled) ModmanColors.TextStrong else ModmanColors.TextSecondary,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (update != null) {
                        ModmanTag("Update", tone = TagTone.Warning)
                    }
                    if (!mod.enabled) {
                        ModmanTag("Disabled", tone = TagTone.Light)
                    }
                }
                Text(
                    buildString {
                        append("v${mod.version}")
                        if (owner.isNotBlank() && !mod.fullName.startsWith(AppViewModel.LOCAL_PREFIX)) {
                            append(" · by ")
                            append(owner)
                        }
                        append(" · ")
                        append("${mod.files.size} file(s)")
                    },
                    color = ModmanColors.TextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        description = {
            manifest?.description?.takeIf { it.isNotBlank() }?.let { text ->
                Text(text, color = ModmanColors.Text, style = MaterialTheme.typography.bodySmall)
            }
            if (update != null) {
                Text(
                    "Version ${update.versionNumber} is available",
                    color = ModmanColors.Warning,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            val dependencies = manifest?.dependencies.orEmpty()
            if (dependencies.isNotEmpty()) {
                Text(
                    "Dependencies (${dependencies.size})",
                    color = ModmanColors.Text,
                    style = MaterialTheme.typography.labelSmall,
                )
                dependencies.take(8).forEach { dependency ->
                    Text(
                        "• $dependency",
                        color = ModmanColors.TextSecondary,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        },
        footer = {
            if (update != null) {
                ModmanButton("Update", primary = true, onClick = { vm.updateMod(mod.fullName) })
            }
            ModmanButton("Change version", onClick = onChangeVersion)
            ModmanButton("Uninstall", danger = true, onClick = { vm.uninstallMod(mod.fullName) })
            Spacer(Modifier.weight(1f))
            manifest?.websiteUrl?.takeIf { it.isNotBlank() }?.let { url ->
                Box(
                    Modifier
                        .clickable { onOpenWebsite(url) }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                ) {
                    Text("Website", color = ModmanColors.Link, style = MaterialTheme.typography.labelSmall)
                }
            }
        },
    )
}
