package com.r2modman.android.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.r2modman.android.data.SortKeys
import com.r2modman.android.data.TsPackage
import com.r2modman.android.data.TsVersion

private const val CDN_BASE = "https://gcdn.thunderstore.io/assets/"

@Composable
fun OnlineView(vm: AppViewModel) {
    var sortDialog by remember { mutableStateOf(false) }
    var filterDialog by remember { mutableStateOf(false) }
    var versionTarget by remember { mutableStateOf<TsPackage?>(null) }
    val context = LocalContext.current

    fun open(url: String) {
        if (url.isBlank()) return
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LabeledInput(
                label = "Search",
                value = vm.onlineQuery,
                onValueChange = vm::updateOnlineQuery,
                placeholder = "Search for packages",
                modifier = Modifier.weight(1f),
            )
            ModmanButton(
                "Sort",
                onClick = { sortDialog = true },
            )
            ModmanButton(
                "Filter",
                primary = vm.onlineCategories.isNotEmpty(),
                onClick = { filterDialog = true },
            )
            IconAction(
                Icons.Filled.Refresh,
                contentDescription = "Refresh package list",
                onClick = { vm.loadOnline(force = true) },
            )
        }

        if (vm.onlineLoading) {
            LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
        }

        vm.onlineMessage?.let { message ->
            NotificationBar(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text(message, color = ModmanColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }

        StatusLine(vm)

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${vm.filteredPackages.size} package(s)",
                color = ModmanColors.TextSecondary,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.weight(1f),
            )
            Text(
                "Page ${vm.onlinePage} of ${vm.pageCount}",
                color = ModmanColors.TextSecondary,
                style = MaterialTheme.typography.labelSmall,
            )
        }

        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(vm.pagedPackages, key = { it.fullName }) { pkg ->
                OnlinePackageCard(
                    vm = vm,
                    pkg = pkg,
                    onInstall = { versionTarget = pkg },
                    onOpenWebsite = { open(pkg.packageUrl) },
                )
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ModmanButton(
                "Previous",
                enabled = vm.onlinePage > 1,
                onClick = { vm.goToPage(vm.onlinePage - 1) },
            )
            Text(
                "${vm.onlinePage} / ${vm.pageCount}",
                color = ModmanColors.TextSecondary,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.weight(1f),
            )
            ModmanButton(
                "Next",
                enabled = vm.onlinePage < vm.pageCount,
                onClick = { vm.goToPage(vm.onlinePage + 1) },
            )
        }
    }

    versionTarget?.let { pkg ->
        VersionPickerDialog(
            vm = vm,
            title = pkg.name,
            subtitle = "Choose a version of ${pkg.fullName} to install.",
            versions = vm.versionsFor(pkg.fullName).asReversed(),
            installedVersion = vm.installedVersion(pkg.fullName),
            onDismiss = { versionTarget = null },
            onPick = { version ->
                versionTarget = null
                vm.installVersion(pkg.fullName, version)
            },
        )
    }

    if (sortDialog) {
        SortDialog(vm, onDismiss = { sortDialog = false })
    }

    if (filterDialog) {
        FilterDialog(vm, onDismiss = { filterDialog = false })
    }
}

private fun iconUrl(raw: String): String? = when {
    raw.isBlank() -> null
    raw.startsWith("http") -> raw
    else -> CDN_BASE + raw
}

@Composable
private fun OnlinePackageCard(
    vm: AppViewModel,
    pkg: TsPackage,
    onInstall: () -> Unit,
    onOpenWebsite: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val latest = pkg.latest
    val installed = vm.installedVersion(pkg.fullName)
    val update = vm.modsWithUpdates[pkg.fullName]

    ExpandableCard(
        expanded = expanded,
        onToggle = { expanded = !expanded },
        imageUrl = iconUrl(latest?.icon ?: ""),
        title = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (pkg.isPinned) ModmanTag("Pinned", tone = TagTone.Info)
                    if (pkg.isDeprecated) ModmanTag("Deprecated", tone = TagTone.Danger)
                    if (pkg.isDeprecated) {
                        Text(
                            pkg.name,
                            color = ModmanColors.TextSecondary,
                            style = MaterialTheme.typography.titleSmall,
                            textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Text(
                            pkg.name,
                            color = ModmanColors.TextStrong,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    "by ${pkg.owner}",
                    color = ModmanColors.Link,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                )
            }
        },
        otherIcons = {
            if (installed != null) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = "Installed",
                    tint = ModmanColors.Success,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
        },
        description = {
            latest?.description?.takeIf { it.isNotBlank() }?.let { text ->
                Text(
                    text,
                    color = ModmanColors.Text,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = if (expanded) 6 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                buildString {
                    append("Last updated: ")
                    append(pkg.dateUpdated.take(10).ifEmpty { "unknown" })
                },
                color = ModmanColors.TextSecondary,
                style = MaterialTheme.typography.labelSmall,
            )
            if (pkg.categories.isNotEmpty()) {
                Text(
                    "Categories: ${pkg.categories.joinToString(", ")}",
                    color = ModmanColors.TextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            if (installed != null) {
                Text(
                    if (update != null) "Installed v$installed · update available" else "Installed v$installed",
                    color = if (update != null) ModmanColors.Warning else ModmanColors.Success,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        },
        footer = {
            ModmanButton(if (installed != null) "Change version" else "Install", primary = true, onClick = onInstall)
            ModmanButton("Website", onClick = onOpenWebsite)
            Spacer(Modifier.weight(1f))
            StatChip(Icons.Filled.Download, pkg.downloadCountText)
            StatChip(Icons.Filled.ThumbUp, pkg.ratingScore.toString())
        },
    )
}

@Composable
private fun StatChip(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = ModmanColors.TextSecondary, modifier = Modifier.size(14.dp))
        Text(text, color = ModmanColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun VersionPickerDialog(
    vm: AppViewModel,
    title: String,
    subtitle: String,
    versions: List<TsVersion>,
    installedVersion: String? = null,
    onDismiss: () -> Unit,
    onPick: (TsVersion) -> Unit,
) {
    ModmanDialog(
        title = title,
        subtitle = subtitle,
        onDismiss = onDismiss,
        actions = {
            ModmanButton("Cancel", onClick = onDismiss)
        },
    ) {
        if (versions.isEmpty()) {
            Text(
                "No versions available. Refresh the package list and try again.",
                color = ModmanColors.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
            return@ModmanDialog
        }
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            versions.forEach { version ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onPick(version) }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "v${version.versionNumber}" + if (version.isActive) "" else " (inactive)",
                            color = if (version.isActive) ModmanColors.Text else ModmanColors.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "${version.dependencies.size} dependencies",
                            color = ModmanColors.TextSecondary,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    ModmanButton("Install", onClick = { onPick(version) })
                }
            }
        }
        if (installedVersion != null) {
            Text(
                "Installed version: $installedVersion",
                color = ModmanColors.TextSecondary,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SortDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    ModmanDialog(
        title = "Sort by",
        onDismiss = onDismiss,
        actions = {
            ModmanButton("Cancel", onClick = onDismiss)
            ModmanButton("Apply", primary = true, onClick = onDismiss)
        },
    ) {
        SortKeys.all.forEach { option ->
            val active = vm.onlineSort == option
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (active) ModmanColors.NavActive else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable { vm.setOnlineSort(option, vm.onlineSortAscending) }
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
                    ModmanTag(if (vm.onlineSortAscending) "Ascending" else "Descending", tone = TagTone.Info)
                }
            }
        }
        ModmanButton(
            if (vm.onlineSortAscending) "Sort descending" else "Sort ascending",
            fillWidth = true,
            onClick = { vm.setOnlineSort(vm.onlineSort, !vm.onlineSortAscending) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    val categories = vm.categoryList
    ModmanDialog(
        title = "Categories",
        subtitle = "Show packages in any of the selected categories.",
        onDismiss = onDismiss,
        actions = {
            ModmanButton("Clear", enabled = vm.onlineCategories.isNotEmpty(), onClick = {
                vm.applyCategoryFilter(emptySet())
            })
            ModmanButton("Done", primary = true, onClick = onDismiss)
        },
    ) {
        if (categories.isEmpty()) {
            Text(
                "No categories loaded yet. Open the Online view first.",
                color = ModmanColors.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    categories.forEach { category ->
                        val selected = vm.onlineCategories.contains(category)
                        Box(Modifier.clickable {
                            val updated = vm.onlineCategories.toMutableSet()
                            if (!updated.add(category)) updated.remove(category)
                            vm.applyCategoryFilter(updated)
                        }.padding(vertical = 2.dp)) {
                            ModmanTag(category, tone = if (selected) TagTone.Info else TagTone.Light)
                        }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModmanButton(
                if (vm.showDeprecated) "Hide deprecated" else "Show deprecated",
                onClick = { vm.setDeprecatedVisible(!vm.showDeprecated) },
            )
            Text(
                "${vm.onlineCategories.size} selected",
                color = ModmanColors.TextSecondary,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Normal,
            )
        }
    }
}
