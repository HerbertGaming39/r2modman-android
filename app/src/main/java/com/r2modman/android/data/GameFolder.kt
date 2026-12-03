package com.r2modman.android.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.File

/**
 * Android replacement for r2modman's "select game folder / install into game" flow.
 *
 * A game folder is picked once through the Storage Access Framework (for example the
 * shared-storage folder a Winlator/GameNative install points at) and persisted, then a
 * profile's enabled mod files are copied into it.
 */
object GameFolder {
    private const val PREFS = "modman_settings"
    private const val KEY_PREFIX = "game_folder_"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(context: Context, gameId: String): Uri? =
        prefs(context).getString(KEY_PREFIX + gameId, null)?.let(Uri::parse)

    fun save(context: Context, gameId: String, uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        prefs(context).edit().putString(KEY_PREFIX + gameId, uri.toString()).apply()
    }

    fun clear(context: Context, gameId: String) {
        prefs(context).edit().remove(KEY_PREFIX + gameId).apply()
    }

    /** Copies [files] (paths relative to [baseDir]) into the tree at [tree]. Returns file count. */
    fun copyFiles(context: Context, tree: Uri, baseDir: File, files: List<File>): Int {
        val root = DocumentFile.fromTreeUri(context, tree)
            ?: throw IllegalStateException("That folder can no longer be opened — pick it again")
        var copied = 0

        for (file in files) {
            val relative = runCatching { file.relativeTo(baseDir).path }.getOrNull() ?: continue
            // Root-level files matter here: BepInEx needs winhttp.dll and
            // doorstop_config.ini next to the game executable.
            val segments = relative.split(File.separatorChar).filter { it.isNotBlank() }
            if (segments.isEmpty()) continue

            var current: DocumentFile = root
            for (segment in segments.dropLast(1)) {
                val existing = current.findFile(segment)
                current = when {
                    existing != null && existing.isDirectory -> existing
                    existing != null -> {
                        existing.delete()
                        current.createDirectory(segment) ?: return copied
                    }
                    else -> current.createDirectory(segment) ?: return copied
                }
            }

            val name = segments.last()
            val target = current.findFile(name)
                ?: current.createFile(mimeType(name), name)
                ?: continue
            val bytes = file.readBytes()
            val stream = context.contentResolver.openOutputStream(target.uri, "wt") ?: continue
            stream.use { it.write(bytes) }
            copied++
        }
        return copied
    }

    private fun mimeType(name: String): String = when {
        name.endsWith(".cfg", true) ||
            name.endsWith(".txt", true) ||
            name.endsWith(".json", true) ||
            name.endsWith(".md", true) -> "text/plain"
        name.endsWith(".png", true) -> "image/png"
        name.endsWith(".jpg", true) || name.endsWith(".jpeg", true) -> "image/jpeg"
        else -> "application/octet-stream"
    }
}
