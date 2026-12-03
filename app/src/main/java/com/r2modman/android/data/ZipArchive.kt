package com.r2modman.android.data

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * Extracts Thunderstore package zips into a profile directory.
 *
 * Packages are inconsistent in two ways:
 *  - some ship `BepInEx/plugins/...`, others a bare `plugins/` / `patchers/` tree;
 *  - many (notably BepInExPack) wrap the whole tree in a single folder such as
 *    `BepInExPack/BepInEx/...`.
 *
 * Both shapes are normalised to a root-level `BepInEx/...` tree, which is what the
 * game folder needs.
 */
object ZipArchive {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

    private val metadataNames = setOf("manifest.json", "icon.png", "readme.md", "changelog.md", "readme.txt")

    private val bepInExSubdirs = listOf("plugins/", "patchers/", "monomod/", "core/", "config/")

    /** Directories that are already the real root and must never be stripped. */
    private val rootDirs = setOf("bepinex", "plugins", "patchers", "monomod", "core", "config")

    fun readManifest(zip: File): ModManifest? = runCatching {
        ZipFile(zip).use { archive ->
            val entry = archive.getEntry("manifest.json") ?: return null
            val text = archive.getInputStream(entry).bufferedReader().use { it.readText() }
            json.decodeFromString<ModManifest>(text)
        }
    }.getOrNull()

    /**
     * @param normalize apply wrapper stripping, BepInEx path normalisation and drop package
     *   metadata files (used for profile import to keep the tree verbatim).
     * @return the relative paths written, sorted for stable output.
     */
    fun extract(zip: File, target: File, normalize: Boolean = true): List<String> {
        val written = ArrayList<String>()
        ZipFile(zip).use { archive ->
            val entries = ArrayList<ZipEntry>()
            val iterator = archive.entries()
            while (iterator.hasMoreElements()) {
                val entry = iterator.nextElement()
                if (!entry.isDirectory) entries.add(entry)
            }

            val wrapper = if (normalize) detectWrapper(entries.map { it.name }) else null

            entries.forEach { entry ->
                val name = mapEntry(entry.name, wrapper, normalize) ?: return@forEach
                val destination = File(target, name)
                destination.parentFile?.mkdirs()
                archive.getInputStream(entry).use { input ->
                    destination.outputStream().use { output -> input.copyTo(output) }
                }
                written.add(name)
            }
        }
        written.sort()
        return written
    }

    private fun mapEntry(raw: String, wrapper: String?, normalize: Boolean): String? {
        var name = safeName(raw) ?: return null

        if (wrapper != null) {
            if (name.equals(wrapper, ignoreCase = true)) return null
            if (name.startsWith("$wrapper/", ignoreCase = true)) {
                name = name.substring(wrapper.length + 1)
                if (name.isBlank()) return null
            }
        }

        if (!normalize) return name

        val fileName = name.substringAfterLast('/')
        if (!name.contains('/') && fileName.lowercase() in metadataNames) return null
        if (fileName.startsWith("._")) return null
        if (name.startsWith("BepInEx/")) return name
        if (bepInExSubdirs.any { name.startsWith(it) }) return "BepInEx/$name"
        return name
    }

    /**
     * Detects a single wrapper directory that contains every real file, e.g.
     * `BepInExPack/` in BepInExPack zips. Root-level metadata files are ignored.
     */
    private fun detectWrapper(rawNames: List<String>): String? {
        val candidates = rawNames
            .mapNotNull { safeName(it) }
            .filter { it.contains('/') }
            .map { it.substringBefore('/') }
            .filter { it.lowercase() !in rootDirs }
        if (candidates.isEmpty()) return null
        val first = candidates.first()
        return if (candidates.all { it == first }) first else null
    }

    private fun safeName(raw: String): String? {
        val name = raw.replace('\\', '/').trimStart('/')
        if (name.isBlank() || name.endsWith("/")) return null
        if (name.startsWith("__MACOSX") || name.contains("/__MACOSX/")) return null
        if (name.split('/').any { it == ".." || it.isBlank() }) return null
        return name
    }
}
