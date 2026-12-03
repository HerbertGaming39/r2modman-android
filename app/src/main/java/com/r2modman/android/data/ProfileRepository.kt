package com.r2modman.android.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Profile storage engine: the Android equivalent of r2modman's profile manager.
 *
 * Each profile owns a folder with the real `BepInEx/...` tree. Disabling a mod moves
 * its files to `_disabled/<Owner-Name>/...` so nothing is downloaded twice, and the
 * profile JSON records exactly which relative paths belong to which mod.
 */
class ProfileRepository(private val context: Context) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private val lock = Mutex()

    // ---------------------------------------------------------------- index

    fun readIndex(): ProfileFile {
        val file = Paths.indexFile(context)
        if (!file.isFile) return ProfileFile()
        return runCatching { json.decodeFromString<ProfileFile>(file.readText()) }
            .getOrElse { ProfileFile() }
    }

    private fun writeIndex(index: ProfileFile) {
        val target = Paths.indexFile(context)
        val temp = File(target.parentFile, target.name + ".tmp")
        temp.writeText(json.encodeToString(index))
        if (target.exists()) target.delete()
        temp.renameTo(target)
    }

    fun createProfile(name: String, gameId: String): ProfileFile {
        val index = readIndex()
        val clean = name.trim()
        if (clean.isEmpty()) return index
        if (index.profiles.any { it.name.equals(clean, ignoreCase = true) }) return index
        Paths.profileDir(context, clean)
        val profile = ProfileEntry(name = clean, gameId = gameId, created = System.currentTimeMillis())
        val updated = index.copy(profiles = index.profiles + profile)
        writeIndex(updated)
        return updated
    }

    fun renameProfile(from: String, to: String): ProfileFile {
        val index = readIndex()
        val profile = index.profiles.firstOrNull { it.name == from } ?: return index
        val clean = to.trim()
        if (clean.isEmpty() || index.profiles.any { it.name.equals(clean, ignoreCase = true) }) return index

        val oldDir = Paths.profileDir(context, from)
        val newDir = File(Paths.profilesRoot(context), Paths.sanitize(clean))

        if (!oldDir.renameTo(newDir)) {
            oldDir.copyRecursively(newDir, overwrite = true)
            oldDir.deleteRecursively()
        }

        val renamed = profile.copy(name = clean)
        val updated = index.copy(profiles = index.profiles.map { if (it.name == from) renamed else it })
        writeIndex(updated)
        return updated
    }

    fun deleteProfile(name: String): ProfileFile {
        val index = readIndex()
        if (index.profiles.none { it.name == name }) return index
        Paths.profileDir(context, name).deleteRecursively()
        val updated = index.copy(profiles = index.profiles.filterNot { it.name == name })
        writeIndex(updated)
        return updated
    }

    fun updateProfile(profile: ProfileEntry): ProfileFile {
        val index = readIndex()
        val updated = index.copy(profiles = index.profiles.map { if (it.name == profile.name) profile else it })
        writeIndex(updated)
        return updated
    }

    // --------------------------------------------------------------- install

    suspend fun installFromZip(
        profileName: String,
        zip: File,
        fullName: String,
        version: String,
        manifest: ModManifest? = null,
    ): ProfileEntry = lock.withLock {
        withContext(Dispatchers.IO) {
            val index = readIndex()
            val profile = index.profiles.firstOrNull { it.name == profileName }
                ?: throw IllegalStateException("Profile \"$profileName\" no longer exists")
            val dir = Paths.profileDir(context, profileName)
            val previous = profile.mods.firstOrNull { it.fullName == fullName }

            // If the mod was disabled, put its old files back before overwriting them.
            if (previous != null && !previous.enabled) restoreDisabled(dir, previous)

            val extracted = ZipArchive.extract(zip, dir)

            // Files shared with another package now belong to this one.
            val others = profile.mods
                .filter { it.fullName != fullName }
                .map { other ->
                    val remaining = other.files.filterNot { extracted.contains(it) }
                    if (remaining.size == other.files.size) other else other.copy(files = remaining)
                }

            val files = LinkedHashSet<String>()
            previous?.files?.let { files.addAll(it) }
            files.addAll(extracted)

            val mod = InstalledMod(
                fullName = fullName,
                version = version,
                enabled = true,
                files = files.toList().sorted(),
                manifest = manifest ?: previous?.manifest,
                installedAt = System.currentTimeMillis(),
            )

            val mods = (others + mod).sortedBy { it.fullName.lowercase() }
            val updatedProfile = profile.copy(mods = mods)
            writeIndex(index.copy(profiles = index.profiles.map { if (it.name == profileName) updatedProfile else it }))
            updatedProfile
        }
    }

    suspend fun setEnabled(profileName: String, fullName: String, enabled: Boolean): ProfileEntry = lock.withLock {
        withContext(Dispatchers.IO) {
            val index = readIndex()
            val profile = index.profiles.firstOrNull { it.name == profileName }
                ?: throw IllegalStateException("Profile not found")
            val mod = profile.mods.firstOrNull { it.fullName == fullName } ?: return@withContext profile
            if (mod.enabled == enabled) return@withContext profile

            val dir = Paths.profileDir(context, profileName)
            if (enabled) {
                restoreDisabled(dir, mod)
            } else {
                val disabledRoot = disabledDir(dir, mod)
                mod.files.forEach { rel ->
                    val from = File(dir, rel)
                    if (from.isFile) {
                        val to = File(disabledRoot, rel)
                        to.parentFile?.mkdirs()
                        from.copyTo(to, overwrite = true)
                        from.delete()
                    }
                }
                cleanEmptyDirs(dir)
            }

            val updatedMod = mod.copy(enabled = enabled)
            val updatedProfile = profile.copy(mods = profile.mods.map { if (it.fullName == fullName) updatedMod else it })
            writeIndex(index.copy(profiles = index.profiles.map { if (it.name == profileName) updatedProfile else it }))
            updatedProfile
        }
    }

    suspend fun uninstall(profileName: String, fullName: String): ProfileEntry = lock.withLock {
        withContext(Dispatchers.IO) {
            val index = readIndex()
            val profile = index.profiles.firstOrNull { it.name == profileName }
                ?: throw IllegalStateException("Profile not found")
            val mod = profile.mods.firstOrNull { it.fullName == fullName } ?: return@withContext profile

            val dir = Paths.profileDir(context, profileName)
            val disabledRoot = disabledDir(dir, mod)
            mod.files.forEach { rel ->
                File(dir, rel).takeIf { it.isFile }?.delete()
                File(disabledRoot, rel).takeIf { it.isFile }?.delete()
            }
            cleanEmptyDirs(dir)
            disabledRoot.deleteRecursively()

            val updatedProfile = profile.copy(mods = profile.mods.filterNot { it.fullName == fullName })
            writeIndex(index.copy(profiles = index.profiles.map { if (it.name == profileName) updatedProfile else it }))
            updatedProfile
        }
    }

    // --------------------------------------------------------------- export

    suspend fun exportProfile(profileName: String, out: OutputStream) = withContext(Dispatchers.IO) {
        val index = readIndex()
        val profile = index.profiles.firstOrNull { it.name == profileName }
            ?: throw IllegalStateException("Profile not found")
        val dir = Paths.profileDir(context, profileName)
        ZipOutputStream(out.buffered()).use { zos ->
            zos.putNextEntry(ZipEntry("profile.json"))
            zos.write(json.encodeToString(profile).toByteArray())
            zos.closeEntry()
            dir.walkTopDown().filter { it.isFile }.forEach { file ->
                val rel = file.relativeTo(dir).invariantSeparatorsPath
                if (rel == "profile.json") return@forEach
                zos.putNextEntry(ZipEntry(rel))
                file.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
    }

    suspend fun importProfile(zip: File, desiredName: String, gameId: String): ProfileEntry = lock.withLock {
        withContext(Dispatchers.IO) {
            val name = desiredName.trim().ifEmpty { "Imported profile" }
            val dir = Paths.profileDir(context, name)
            dir.mkdirs()
            ZipArchive.extract(zip, dir, normalize = false)

            val metaFile = File(dir, "profile.json")
            val meta = runCatching { json.decodeFromString<ProfileEntry>(metaFile.readText()) }.getOrNull()
            metaFile.delete()

            val profile = ProfileEntry(
                name = name,
                gameId = gameId,
                created = System.currentTimeMillis(),
                mods = meta?.mods ?: emptyList(),
            )
            val index = readIndex()
            val updated = index.copy(profiles = index.profiles.filterNot { it.name == name } + profile)
            writeIndex(updated)
            profile
        }
    }

    // -------------------------------------------------------------- helpers

    fun profileFolder(profileName: String): File = Paths.profileDir(context, profileName)

    fun enabledFiles(profile: ProfileEntry): List<File> {
        val dir = profileFolder(profile.name)
        return profile.mods
            .filter { it.enabled }
            .flatMap { mod -> mod.files.map { File(dir, it) } }
            .filter { it.isFile }
    }

    private fun disabledDir(profileDir: File, mod: InstalledMod): File =
        File(File(profileDir, DISABLED_DIR), Paths.sanitize(mod.fullName))

    private fun restoreDisabled(profileDir: File, mod: InstalledMod) {
        val root = disabledDir(profileDir, mod)
        mod.files.forEach { rel ->
            val from = File(root, rel)
            if (from.isFile) {
                val to = File(profileDir, rel)
                to.parentFile?.mkdirs()
                from.copyTo(to, overwrite = true)
                from.delete()
            }
        }
        cleanEmptyDirs(root)
    }

    private fun cleanEmptyDirs(root: File) {
        if (!root.isDirectory) return
        root.walkBottomUp().forEach { file ->
            if (file != root && file.isDirectory && file.listFiles()?.isEmpty() == true) file.delete()
        }
    }

    companion object {
        const val DISABLED_DIR = "_disabled"
    }
}
