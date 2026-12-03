package com.r2modman.android.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.r2modman.android.data.CfgSection
import com.r2modman.android.data.ConfigService
import com.r2modman.android.data.DependencyRef
import com.r2modman.android.data.GameDefinition
import com.r2modman.android.data.GameFolder
import com.r2modman.android.data.Games
import com.r2modman.android.data.ModManifest
import com.r2modman.android.data.Paths
import com.r2modman.android.data.ProfileEntry
import com.r2modman.android.data.ProfileRepository
import com.r2modman.android.data.ThunderstoreApi
import com.r2modman.android.data.TsPackage
import com.r2modman.android.data.TsVersion
import com.r2modman.android.data.ZipArchive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val context get() = getApplication<Application>()

    private val repo = ProfileRepository(context)
    private val api = ThunderstoreApi(Paths.downloadCache(context))
    private val configs = ConfigService()

    var profiles by mutableStateOf<List<ProfileEntry>>(emptyList())
        private set

    var activeProfileName by mutableStateOf<String?>(null)
        private set

    var onlineGame by mutableStateOf(Games.default)
        private set

    var onlinePackages by mutableStateOf<List<TsPackage>>(emptyList())
        private set

    var onlineQuery by mutableStateOf("")
        private set

    var onlineLoading by mutableStateOf(false)
        private set

    var onlineMessage by mutableStateOf<String?>(null)
        private set

    var detail by mutableStateOf<TsPackage?>(null)
        private set

    var detailLoading by mutableStateOf(false)
        private set

    var busy by mutableStateOf<String?>(null)
        private set

    var status by mutableStateOf<String?>(null)
        private set

    var gameFolder by mutableStateOf<Uri?>(null)
        private set

    val activeProfile: ProfileEntry? get() = profiles.firstOrNull { it.name == activeProfileName }

    val activeGame: GameDefinition get() = activeProfile?.let { Games.byId(it.gameId) } ?: onlineGame

    val visiblePackages: List<TsPackage>
        get() {
            val base = onlinePackages.filter { !it.isDeprecated }
            val query = onlineQuery.trim().lowercase()
            if (query.isEmpty()) return base
            return base.filter { pkg ->
                pkg.fullName.lowercase().contains(query) ||
                    pkg.owner.lowercase().contains(query) ||
                    pkg.name.lowercase().contains(query) ||
                    (pkg.latest?.description?.lowercase()?.contains(query) == true)
            }
        }

    init {
        profiles = repo.readIndex().profiles
        activeProfileName = profiles.firstOrNull()?.name
        gameFolder = activeProfile?.let { GameFolder.load(context, it.gameId) }
    }

    // ------------------------------------------------------------- profiles

    fun refresh() {
        profiles = repo.readIndex().profiles
        activeProfile?.let { profile ->
            onlineGame = Games.byId(profile.gameId)
            gameFolder = GameFolder.load(context, profile.gameId)
        }
    }

    fun selectProfile(name: String) {
        activeProfileName = name
        onlinePackages = emptyList()
        onlineQuery = ""
        onlineMessage = null
        profiles.firstOrNull { it.name == name }?.let { profile ->
            onlineGame = Games.byId(profile.gameId)
            gameFolder = GameFolder.load(context, profile.gameId)
        }
    }

    fun createProfile(name: String, game: GameDefinition) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        profiles = repo.createProfile(clean, game.id).profiles
        onlineGame = game
        selectProfile(clean)
        status = "Created profile $clean"
    }

    fun deleteProfile(name: String) {
        profiles = repo.deleteProfile(name).profiles
        if (activeProfileName == name) {
            activeProfileName = profiles.firstOrNull()?.name
            detail = null
            onlinePackages = emptyList()
        }
        status = "Deleted profile $name"
    }

    fun setGame(game: GameDefinition) {
        onlineGame = game
        onlinePackages = emptyList()
        onlineQuery = ""
        val profile = activeProfile ?: return
        profiles = repo.updateProfile(profile.copy(gameId = game.id)).profiles
        gameFolder = GameFolder.load(context, game.id)
        loadOnline(false)
    }

    // --------------------------------------------------------- thunderstore

    fun updateOnlineQuery(query: String) {
        onlineQuery = query
    }

    fun loadOnline(force: Boolean = false) {
        val game = onlineGame
        viewModelScope.launch {
            onlineLoading = true
            onlineMessage = null
            try {
                onlinePackages = api.packages(game.community, force)
            } catch (t: Throwable) {
                onlineMessage = "Could not load ${game.name} packages: ${t.message ?: t.javaClass.simpleName}"
            } finally {
                onlineLoading = false
            }
        }
    }

    fun loadDetail(fullName: String) {
        val summary = onlinePackages.firstOrNull { it.fullName.equals(fullName, ignoreCase = true) }
        detail = summary
        detailLoading = true
        viewModelScope.launch {
            try {
                val namespace = summary?.owner ?: fullName.substringBefore('-')
                val name = summary?.name ?: fullName.substringAfter('-')
                // The detail endpoint only returns the latest version, so the full version
                // list has to come from the community package list.
                api.packageDetail(namespace, name)?.let { remote ->
                    detail = remote.copy(versions = remote.versions.ifEmpty { summary?.versions.orEmpty() })
                }
            } finally {
                detailLoading = false
            }
        }
    }

    fun clearDetail() {
        detail = null
    }

    // --------------------------------------------------------------- mods

    fun installVersion(fullName: String, version: TsVersion?) {
        val profile = activeProfile
            ?: run { status = "Create or pick a profile first"; return }
        val target = version ?: return
        viewModelScope.launch {
            try {
                busy = "Preparing $fullName…"
                val summary = installChain(profile.name, fullName, target)
                refresh()
                status = "$summary into ${profile.name}"
            } catch (t: Throwable) {
                status = "Install failed: ${t.message ?: t.javaClass.simpleName}"
            } finally {
                busy = null
            }
        }
    }

    private suspend fun installChain(profileName: String, rootFullName: String, rootVersion: TsVersion): String {
        val queue = ArrayDeque<Pair<String, TsVersion>>()
        val queued = linkedSetOf(rootFullName.lowercase())
        queue.add(rootFullName to rootVersion)
        var installed = 0
        var unresolved = 0

        while (queue.isNotEmpty()) {
            val (fullName, version) = queue.removeFirst()
            busy = "Downloading $fullName ${version.versionNumber}…"
            val zip = File(Paths.downloadCache(context), "pkg-${System.currentTimeMillis()}.zip")
            try {
                api.download(version.downloadUrl, zip)
                val manifest: ModManifest? = withContext(Dispatchers.IO) { ZipArchive.readManifest(zip) }
                busy = "Installing $fullName ${version.versionNumber}…"
                withContext(Dispatchers.IO) {
                    repo.installFromZip(profileName, zip, fullName, version.versionNumber, manifest)
                }
                installed++
            } finally {
                zip.delete()
            }

            for (raw in version.dependencies) {
                val dependency = DependencyRef.parse(raw) ?: continue
                if (!queued.add(dependency.fullName.lowercase())) continue
                val resolved = resolveVersion(dependency)
                if (resolved == null) {
                    unresolved++
                    continue
                }
                queue.add(dependency.fullName to resolved)
            }
        }

        return if (unresolved == 0) {
            "Installed $installed package(s)"
        } else {
            "Installed $installed package(s), $unresolved dependency(ies) not found"
        }
    }

    /**
     * Resolves against the already-loaded community list, which carries every version and its
     * dependencies. The experimental detail endpoint only exposes the latest version.
     */
    private fun resolveVersion(dependency: DependencyRef): TsVersion? {
        val listed = onlinePackages.firstOrNull { it.fullName.equals(dependency.fullName, ignoreCase = true) }
            ?: return null
        return listed.versions.firstOrNull { it.versionNumber == dependency.version }
            ?: listed.latest
            ?: listed.versions.lastOrNull()
    }

    fun installLocalZip(uri: Uri) {
        val profile = activeProfile
            ?: run { status = "Create or pick a profile first"; return }
        viewModelScope.launch {
            busy = "Reading local mod…"
            try {
                val file = withContext(Dispatchers.IO) {
                    val temp = File(Paths.downloadCache(context), "local-${System.currentTimeMillis()}.zip")
                    val input = context.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Could not read the selected file")
                    input.use { source -> temp.outputStream().use { target -> source.copyTo(target) } }
                    temp
                }
                val manifest = withContext(Dispatchers.IO) { ZipArchive.readManifest(file) }
                val fullName = manifest?.name?.takeIf { it.isNotBlank() }?.let { "local-$it" }
                    ?: "local-${file.nameWithoutExtension}"
                val version = manifest?.versionNumber?.takeIf { it.isNotBlank() } ?: "1.0.0"
                withContext(Dispatchers.IO) {
                    repo.installFromZip(profile.name, file, fullName, version, manifest)
                }
                file.delete()
                refresh()
                status = "Installed $fullName"
            } catch (t: Throwable) {
                status = "Install failed: ${t.message ?: t.javaClass.simpleName}"
            } finally {
                busy = null
            }
        }
    }

    fun toggleMod(modName: String) {
        val profile = activeProfile ?: return
        val mod = profile.mods.firstOrNull { it.fullName == modName } ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { repo.setEnabled(profile.name, modName, !mod.enabled) }
                refresh()
                status = if (mod.enabled) "Disabled ${mod.displayName}" else "Enabled ${mod.displayName}"
            } catch (t: Throwable) {
                status = "Could not update ${mod.displayName}: ${t.message ?: t.javaClass.simpleName}"
            }
        }
    }

    fun uninstallMod(modName: String) {
        val profile = activeProfile ?: return
        viewModelScope.launch {
            try {
                val updated = withContext(Dispatchers.IO) { repo.uninstall(profile.name, modName) }
                refresh()
                status = "Removed $modName (${updated.mods.size} mods left)"
            } catch (t: Throwable) {
                status = "Could not remove $modName: ${t.message ?: t.javaClass.simpleName}"
            }
        }
    }

    // ---------------------------------------------------------- game folder

    fun chooseGameFolder(uri: Uri) {
        val profile = activeProfile
            ?: run { status = "Create or pick a profile first"; return }
        runCatching { GameFolder.save(context, profile.gameId, uri) }
        gameFolder = uri
        status = "Game folder set for ${Games.byId(profile.gameId).name}"
    }

    fun clearGameFolder() {
        val profile = activeProfile ?: return
        GameFolder.clear(context, profile.gameId)
        gameFolder = null
        status = "Game folder cleared"
    }

    fun folderLabel(): String? = gameFolder?.let { uri ->
        runCatching { URLDecoder.decode(uri.lastPathSegment ?: "", "UTF-8") }.getOrNull()
    }

    fun pushToGameFolder() {
        val profile = activeProfile ?: return
        val folder = gameFolder
            ?: run { status = "Choose a game folder first"; return }
        viewModelScope.launch {
            busy = "Copying ${profile.mods.count { it.enabled }} mod(s) into the game folder…"
            try {
                val copied = withContext(Dispatchers.IO) {
                    GameFolder.copyFiles(context, folder, repo.profileFolder(profile.name), repo.enabledFiles(profile))
                }
                status = if (copied == 0) {
                    "Nothing to copy — enable a mod first"
                } else {
                    "Copied $copied file(s) into the game folder"
                }
            } catch (t: Throwable) {
                status = "Copy failed: ${t.message ?: t.javaClass.simpleName}"
            } finally {
                busy = null
            }
        }
    }

    // ------------------------------------------------------------- transfer

    fun exportProfile(uri: Uri) {
        val profile = activeProfile ?: return
        viewModelScope.launch {
            busy = "Exporting ${profile.name}…"
            try {
                withContext(Dispatchers.IO) {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: throw IllegalStateException("Could not write to the selected file")
                    out.use { repo.exportProfile(profile.name, it) }
                }
                status = "Exported ${profile.name}.zip"
            } catch (t: Throwable) {
                status = "Export failed: ${t.message ?: t.javaClass.simpleName}"
            } finally {
                busy = null
            }
        }
    }

    fun importProfile(uri: Uri) {
        viewModelScope.launch {
            busy = "Importing profile…"
            try {
                val temp = withContext(Dispatchers.IO) {
                    val file = File(Paths.downloadCache(context), "import-${System.currentTimeMillis()}.zip")
                    val input = context.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Could not read the selected file")
                    input.use { source -> file.outputStream().use { target -> source.copyTo(target) } }
                    file
                }
                val name = "Imported " + SimpleDateFormat("MMM d HH:mm", Locale.US).format(Date())
                val imported = withContext(Dispatchers.IO) {
                    val taken = repo.readIndex().profiles.map { it.name }
                    repo.importProfile(temp, uniqueName(taken, name), onlineGame.id)
                }
                temp.delete()
                refresh()
                selectProfile(imported.name)
                status = "Imported ${imported.name} (${imported.mods.size} mods)"
            } catch (t: Throwable) {
                status = "Import failed: ${t.message ?: t.javaClass.simpleName}"
            } finally {
                busy = null
            }
        }
    }

    private fun uniqueName(existing: List<String>, base: String): String {
        if (existing.none { it.equals(base, ignoreCase = true) }) return base
        var counter = 2
        while (existing.any { it.equals("$base ($counter)", ignoreCase = true) }) counter++
        return "$base ($counter)"
    }

    // --------------------------------------------------------------- config

    fun configFiles(): List<File> {
        val profile = activeProfile ?: return emptyList()
        return configs.listConfigFiles(repo.profileFolder(profile.name))
    }

    fun relativeName(file: File): String {
        val profile = activeProfile ?: return file.name
        return runCatching { file.relativeTo(repo.profileFolder(profile.name)).path }.getOrDefault(file.name)
    }

    suspend fun loadConfig(file: File): List<CfgSection> = withContext(Dispatchers.IO) { configs.parse(file) }

    fun saveConfig(file: File, edits: Map<Int, String>) {
        if (edits.isEmpty()) {
            status = "No changes to save"
            return
        }
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { configs.save(file, edits) }
            status = if (saved) "Saved ${file.name}" else "Could not save ${file.name}"
        }
    }

    fun clearStatus() {
        status = null
    }
}
