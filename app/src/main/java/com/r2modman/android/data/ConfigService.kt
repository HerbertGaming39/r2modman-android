package com.r2modman.android.data

import java.io.File

/**
 * Minimal BepInEx `.cfg` reader/writer: sections (`[Section]`), `key = value` pairs,
 * `#`/`;` comments. Edits rewrite only the value on the affected line, so formatting
 * and comments in the file survive untouched.
 */
class ConfigService {

    fun listConfigFiles(profileDir: File): List<File> {
        val dir = File(profileDir, "BepInEx/config")
        if (!dir.isDirectory) return emptyList()
        return dir.walkTopDown()
            .filter { it.isFile && it.extension.equals("cfg", ignoreCase = true) }
            .sortedBy { it.relativeTo(profileDir).path }
            .toList()
    }

    fun parse(file: File): List<CfgSection> {
        val sections = mutableListOf<CfgSection>()
        var sectionName: String? = null
        var entries = mutableListOf<CfgEntry>()

        file.readLines().forEachIndexed { index, raw ->
            val line = raw.trim()
            when {
                line.isEmpty() -> Unit
                line.startsWith("[") && line.endsWith("]") -> {
                    sectionName?.let { sections.add(CfgSection(it, entries.toList())) }
                    sectionName = line.substring(1, line.length - 1).trim()
                    entries = mutableListOf()
                }
                line.startsWith("#") || line.startsWith(";") -> Unit
                line.contains("=") -> {
                    val current = sectionName ?: return@forEachIndexed
                    val separator = raw.indexOf('=')
                    entries.add(
                        CfgEntry(
                            lineIndex = index,
                            key = raw.substring(0, separator).trim(),
                            value = raw.substring(separator + 1).trim(),
                        )
                    )
                    if (current.isBlank()) sectionName = "General"
                }
            }
        }
        sectionName?.let { sections.add(CfgSection(it, entries.toList())) }
        return sections
    }

    /** Applies value edits keyed by line index and writes the file back. */
    fun save(file: File, edits: Map<Int, String>): Boolean = runCatching {
        if (edits.isEmpty()) return true
        val lines = file.readLines().toMutableList()
        edits.forEach { (index, value) ->
            if (index in lines.indices) {
                val raw = lines[index]
                val separator = raw.indexOf('=')
                if (separator >= 0) {
                    lines[index] = raw.substring(0, separator + 1) + " " + sanitizeValue(value)
                }
            }
        }
        file.writeText(lines.joinToString("\n"))
    }.isSuccess

    private fun sanitizeValue(value: String): String = value.replace("\r", "").replace("\n", " ")
}
