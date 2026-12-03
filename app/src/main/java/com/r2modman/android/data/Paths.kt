package com.r2modman.android.data

import android.content.Context
import java.io.File

/**
 * App-private storage layout (the Android equivalent of r2modman's
 * `%APPDATA%/r2modman` profile dir):
 *
 * ```
 * files/modman/
 *   profiles.json
 *   profiles/<profile>/
 *     BepInEx/...
 *     _disabled/<Owner-Name>/...
 * ```
 */
object Paths {
    fun root(context: Context): File = File(context.filesDir, "modman").apply { mkdirs() }

    fun profilesRoot(context: Context): File = File(root(context), "profiles").apply { mkdirs() }

    fun profileDir(context: Context, profile: String): File =
        File(profilesRoot(context), sanitize(profile)).apply { mkdirs() }

    fun indexFile(context: Context): File = File(root(context), "profiles.json")

    fun downloadCache(context: Context): File =
        File(context.cacheDir, "modman-downloads").apply { mkdirs() }

    /** Keeps profile names filesystem-safe while remaining readable. */
    fun sanitize(name: String): String =
        name.replace(Regex("[^A-Za-z0-9 ._-]"), "_").trim().ifEmpty { "profile" }
}
