package com.r2modman.android.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** On-disk profile index: `<files>/modman/profiles.json`. */
@Serializable
data class ProfileFile(
    val version: Int = 1,
    val profiles: List<ProfileEntry> = emptyList(),
)

@Serializable
data class ProfileEntry(
    val name: String,
    val gameId: String = "riskofrain2",
    val created: Long = 0L,
    val mods: List<InstalledMod> = emptyList(),
)

/**
 * A mod installed into a profile. [files] are paths relative to the profile root
 * (for example `BepInEx/plugins/Foo.dll`), which is what makes enable/disable
 * and uninstall possible without re-downloading anything.
 */
@Serializable
data class InstalledMod(
    val fullName: String,
    val version: String,
    val enabled: Boolean = true,
    val files: List<String> = emptyList(),
    val manifest: ModManifest? = null,
    val installedAt: Long = 0L,
) {
    val displayName: String get() = manifest?.name?.takeIf { it.isNotBlank() } ?: fullName
}

/** `manifest.json` shipped inside a Thunderstore package zip. */
@Serializable
data class ModManifest(
    val name: String = "",
    @SerialName("version_number") val versionNumber: String = "",
    @SerialName("website_url") val websiteUrl: String = "",
    val description: String = "",
    val dependencies: List<String> = emptyList(),
)

@Serializable
data class TsVersion(
    val name: String = "",
    @SerialName("full_name") val fullName: String = "",
    val description: String = "",
    val icon: String = "",
    @SerialName("version_number") val versionNumber: String = "",
    val dependencies: List<String> = emptyList(),
    @SerialName("download_url") val downloadUrl: String = "",
    val downloads: Long = 0,
    @SerialName("website_url") val websiteUrl: String = "",
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("date_created") val dateCreated: String = "",
)

@Serializable
data class TsPackage(
    val name: String = "",
    @SerialName("full_name") val fullName: String = "",
    val owner: String = "",
    @SerialName("package_url") val packageUrl: String = "",
    @SerialName("date_updated") val dateUpdated: String = "",
    @SerialName("rating_score") val ratingScore: Int = 0,
    @SerialName("is_pinned") val isPinned: Boolean = false,
    @SerialName("is_deprecated") val isDeprecated: Boolean = false,
    @SerialName("total_downloads") val totalDownloads: Long = 0,
    val categories: List<String> = emptyList(),
    val versions: List<TsVersion> = emptyList(),
) {
    val latest: TsVersion?
        get() = versions.lastOrNull { it.isActive } ?: versions.lastOrNull()

    val downloadCountText: String
        get() {
            val count = totalDownloads
            return when {
                count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000.0)
                count >= 1_000 -> String.format("%.1fk", count / 1_000.0)
                else -> count.toString()
            }
        }
}

/** Resolved dependency reference parsed from `Owner-Name-1.2.3`. */
data class DependencyRef(
    val namespace: String,
    val name: String,
    val version: String,
) {
    val fullName: String get() = "$namespace-$name"

    companion object {
        fun parse(raw: String): DependencyRef? {
            val parts = raw.trim().split("-")
            if (parts.size < 3) return null
            val version = parts.last()
            val namespace = parts.first()
            val name = parts.subList(1, parts.size - 1).joinToString("-")
            if (namespace.isBlank() || name.isBlank() || version.isBlank()) return null
            return DependencyRef(namespace, name, version)
        }
    }
}

/** Config editor model for a BepInEx `.cfg` file. */
data class CfgEntry(
    val lineIndex: Int,
    val key: String,
    val value: String,
)

data class CfgSection(
    val name: String,
    val entries: List<CfgEntry>,
)
