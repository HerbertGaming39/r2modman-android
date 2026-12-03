package com.r2modman.android.ui

import android.app.Application
import android.net.Uri
import android.util.Base64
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
import com.r2modman.android.data.InstalledMod
import com.r2modman.android.data.ModManifest
import com.r2modman.android.data.Paths
import com.r2modman.android.data.ProfileEntry
import com.r2modman.android.data.ProfileRepository
import com.r2modman.android.data.ThunderstoreApi
import com.r2modman.android.data.TsPackage
import com.r2modman.android.data.TsVersion
import com.r2modman.android.data.SortKeys
import com.r2modman.android.data.UserPrefs
import com.r2modman.android.data.Versions
import com.r2modman.android.data.ZipArchive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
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
    private val prefs = UserPrefs(context)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    // ---------------------------------------------------------------- selection

    var favourites by mutableStateOf(prefs.favourites)
        private set

    var defaultGameId by mutableStateOf(prefs.defaultGameId)
        private set

    var gameQuery by mutableStateOf("")
        private set

    var showServers by mutableStateOf(false)
        private set

    var gameListMode by mutableStateOf(prefs.gameListMode)
        private set

    var selectedGame by mutableStateOf(Games.byId(prefs.lastGameId ?: prefs.defaultGameId))
        private set

    val gameList: List<GameDefinition>
        get() = Games.sorted(favourites, gameQuery, showServers)

    // ---------------------------------------------------------------- profiles

    var profiles by mutableStateOf<List<ProfileEntry>>(emptyList())
        private set

    var activeProfileName by mutableStateOf<String?>(null)
        private set

    val activeProfile: ProfileEntry? get() = profiles.firstOrNull { it.name == activeProfileName }

    val selectedGameProfiles: List<ProfileEntry>
        get() = profiles.filter { it.gameId == selectedGame.id }

    // ----------------------------------------------------------------- online

    var onlinePackages by mutableStateOf<List<TsPackage>>(emptyList())
        private set

    var onlineQuery by mutableStateOf("")
        private set

    var onlineLoading by mutableStateOf(false)
        private set

    var onlineMessage by mutableStateOf<String?>(null)
        private set

    var onlineSort by mutableStateOf(prefs.onlineSort)
        private set

    var onlineSortAscending by mutableStateOf(prefs.onlineSortAscending)
        private set

    var onlineCategories by mutableStateOf<Set<String>>(emptySet())
        private set

    var showDeprecated by mutableStateOf(false)
        private set

    var onlinePage by mutableStateOf(1)
        private set

    private var latestByName by mutableStateOf<Map<String, TsVersion>>(emptyMap())

    val categoryList: List<String>
        get() = onlinePackages.flatMap { it.categories }.distinct().sortedBy { it.lowercase() }

    val filteredPackages: List<TsPackage>
        get() {
            val query = onlineQuery.trim().lowercase()
            val categories = onlineCategories
            val result = onlinePackages.filter { pkg ->
                if (!showDeprecated && pkg.isDeprecated) return@filter false
                if (categories.isNotEmpty() && pkg.categories.none { categories.contains(it) }) return@filter false
                query.isEmpty() ||
                    pkg.fullName.lowercase().contains(query) ||
                    pkg.owner.lowercase().contains(query) ||
                    pkg.name.lowercase().contains(query) ||
                    pkg.latest?.description?.lowercase()?.contains(query) == true
            }
            return result.sortedWith(
                compareBy<TsPackage> { pkg ->
                    when (onlineSort) {
                        SortKeys.NAME -> pkg.name.lowercase()
                        SortKeys.AUTHOR -> pkg.owner.lowercase()
                        SortKeys.UPDATED -> pkg.dateUpdated
                        SortKeys.RATING -> pkg.ratingScore.toString().padStart(10, '0')
                        else -> pkg.totalDownloads.toString().padStart(12, '0')
                    }
                }.let { if (onlineSortAscending) it else it.reversed() },
            )
        }

    val pageCount: Int
        get() = ((filteredPackages.size + PAGE_SIZE - 1) / PAGE_SIZE).coerceAtLeast(1)

    val pagedPackages: List<TsPackage>
        get() {
            val from = (onlinePage - 1) * PAGE_SIZE
            val to = (from + PAGE_SIZE).coerceAtMost(filteredPackages.size)
            if (from >= filteredPackages.size) return emptyList()
            return filteredPackages.subList(from, to)
        }

    // ------------------------------------------------------------ installed

    var installedQuery by mutableStateOf("")
        private set

    var installedSort by mutableStateOf(SORT_INSTALLED_NAME)
        private set

    var installedSortAscending by mutableStateOf(true)
        private set

    val installedMods: List<InstalledMod>
        get() {
            val mods = activeProfile?.mods.orEmpty()
            val filtered = if (installedQuery.isBlank()) {
                mods
            } else {
                val query = installedQuery.trim().lowercase()
                mods.filter { mod ->
                    mod.fullName.lowercase().contains(query) ||
                        mod.displayName.lowercase().contains(query)
                }
            }
            return filtered.sortedWith(
                compareBy<InstalledMod> { mod ->
                    when (installedSort) {
                        SORT_INSTALLED_DATE -> mod.installedAt.toString().padStart(16, '0')
                        else -> mod.displayName.lowercase()
                    }
                }.let { if (installedSortAscending) it else it.reversed() },
            )
        }

    val localMods: List<InstalledMod>
        get() = activeProfile?.mods.orEmpty().filter { it.fullName.startsWith(LOCAL_PREFIX) }

    /** Latest available version for each installed mod that is out of date. */
    val modsWithUpdates: Map<String, TsVersion>
        get() {
            val installed = activeProfile?.mods.orEmpty()
            val out = LinkedHashMap<String, TsVersion>()
            installed.forEach { mod ->
                if (mod.fullName.startsWith(LOCAL_PREFIX)) return@forEach
                val latest = latestByName[mod.fullName] ?: return@forEach
                if (latest.isActive && Versions.isNewer(mod.version, latest.versionNumber)) {
                    out[mod.fullName] = latest
                }
            }
            return out
        }

    // --------------------------------------------------------------- status

    var busy by mutableStateOf<String?>(null)
        private set

    var status by mutableStateOf<String?>(null)
        private set

    var gameFolder by mutableStateOf<Uri?>(null)
        private set

    init {
        Games.load(context)
        refresh()
        activeProfile?.let { gameFolder = GameFolder.load(context, it.gameId) }
    }

    // ------------------------------------------------------------- selection

    fun updateGameQuery(query: String) {
        gameQuery = query
    }

    fun setServerTab(servers: Boolean) {
        showServers = servers
    }

    fun toggleGameListMode() {
        gameListMode = !gameListMode
        prefs.gameListMode = gameListMode
    }

    fun selectGame(game: GameDefinition) {
        selectedGame = game
        prefs.lastGameId = game.id
        activeProfileName = null
        gameFolder = GameFolder.load(context, game.id)
    }

    fun setDefaultGame(game: GameDefinition) {
        defaultGameId = game.id
        prefs.defaultGameId = game.id
        prefs.lastGameId = game.id
        status = "${game.name} is now the default game"
    }

    fun toggleFavourite(game: GameDefinition) {
        favourites = prefs.toggleFavourite(game.id)
    }

    // -------------------------------------------------------------- profiles

    fun refresh() {
        profiles = repo.readIndex().profiles
        activeProfile?.let { profile ->
            selectedGame = Games.byId(profile.gameId)
            gameFolder = GameFolder.load(context, profile.gameId)
        }
    }

    fun selectProfile(name: String) {
        activeProfileName = name
        onlineMessage = null
        profiles.firstOrNull { it.name == name }?.let { profile ->
            selectedGame = Games.byId(profile.gameId)
            gameFolder = GameFolder.load(context, profile.gameId)
        }
    }

    fun createProfile(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        profiles = repo.createProfile(clean, selectedGame.id).profiles
        selectProfile(clean)
        status = "Created profile $clean"
    }

    fun renameProfile(from: String, to: String) {
        val clean = to.trim()
        if (clean.isEmpty() || clean == from) return
        profiles = repo.renameProfile(from, clean).profiles
        if (activeProfileName == from) activeProfileName = clean
        status = "Renamed $from to $clean"
    }

    fun deleteProfile(name: String) {
        profiles = repo.deleteProfile(name).profiles
        if (activeProfileName == name) {
            activeProfileName = null
        }
        status = "Deleted profile $name"
    }

    fun setGame(game: GameDefinition) {
        selectedGame = game
        prefs.lastGameId = game.id
        val profile = activeProfile ?: return
        profiles = repo.updateProfile(profile.copy(gameId = game.id)).profiles
        gameFolder = GameFolder.load(context, game.id)
        loadOnline(force = false)
    }

    // ---------------------------------------------------------------- online

    fun updateOnlineQuery(query: String) {
        onlineQuery = query
        onlinePage = 1
    }

    fun setOnlineSort(sort: String, ascending: Boolean) {
        onlineSort = sort
        onlineSortAscending = ascending
        prefs.onlineSort = sort
        prefs.onlineSortAscending = ascending
        onlinePage = 1
    }

    fun applyCategoryFilter(categories: Set<String>) {
        onlineCategories = categories
        onlinePage = 1
    }

    fun setDeprecatedVisible(show: Boolean) {
        showDeprecated = show
        onlinePage = 1
    }

    fun goToPage(page: Int) {
        onlinePage = page.coerceIn(1, pageCount)
    }

    fun loadOnline(force: Boolean = false) {
        val game = selectedGame
        if (game.server) {
            onlinePackages = emptyList()
            onlineMessage = "Dedicated servers have no mod list from this screen."
            return
        }
        viewModelScope.launch {
            onlineLoading = true
            onlineMessage = null
            try {
                val list = api.packages(game.community, force)
                onlinePackages = list
                latestByName = list.mapNotNull { pkg -> pkg.latest?.let { pkg.fullName to it } }.toMap()
                onlinePage = 1
            } catch (t: Throwable) {
                onlineMessage = "Could not load ${game.name} packages: ${t.message ?: t.javaClass.simpleName}"
            } finally {
                onlineLoading = false
            }
        }
    }

    fun versionsFor(fullName: String): List<TsVersion> =
        onlinePackages.firstOrNull { it.fullName.equals(fullName, ignoreCase = true) }?.versions.orEmpty()

    fun installedVersion(fullName: String): String? =
        activeProfile?.mods?.firstOrNull { it.fullName == fullName }?.version

    fun isInstalled(fullName: String): Boolean = installedVersion(fullName) != null

    fun latestVersion(fullName: String): TsVersion? = latestByName[fullName]

    // ------------------------------------------------------------------ mods

    fun installVersion(fullName: String, version: TsVersion?) {
        val profile = activeProfile
        if (profile == null) {
            status = "Create or select a profile first"
            return
        }
        if (version == null) return
        viewModelScope.launch {
            try {
                busy = "Preparing $fullName…"
                val summary = installChain(profile.name, fullName, version)
                refresh()
                status = "$summary into ${profile.name}"
            } catch (t: Throwable) {
                status = "Install failed: ${t.message ?: t.javaClass.simpleName}"
            } finally {
                busy = null
            }
        }
    }

    fun updateMod(fullName: String) {
        val latest = latestByName[fullName] ?: return
        installVersion(fullName, latest)
    }

    fun updateAllMods() {
        val profile = activeProfile ?: return
        val pending = modsWithUpdates.toList()
        if (pending.isEmpty()) {
            status = "Every mod is up to date"
            return
        }
        viewModelScope.launch {
            var updated = 0
            var failed = 0
            try {
                pending.forEachIndexed { index, (fullName, version) ->
                    busy = "Updating ${index + 1}/${pending.size}: $fullName…"
                    runCatching { installChain(profile.name, fullName, version) }
                        .onSuccess { updated++ }
                        .onFailure { failed++ }
                }
            } finally {
                busy = null
                refresh()
                status = if (failed == 0) {
                    "Updated $updated mod(s)"
                } else {
                    "Updated $updated mod(s), $failed failed"
                }
            }
        }
    }

    private suspend fun installChain(
        profileName: String,
        rootFullName: String,
        rootVersion: TsVersion,
    ): String {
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
                val fullName = manifest?.name?.takeIf { it.isNotBlank() }?.let { "$LOCAL_PREFIX$it" }
                    ?: "$LOCAL_PREFIX${file.nameWithoutExtension}"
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

    fun updateInstalledQuery(query: String) {
        installedQuery = query
    }

    fun setInstalledSort(sort: String, ascending: Boolean) {
        installedSort = sort
        installedSortAscending = ascending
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
        val folder = gameFolder ?: run { status = "Choose a game folder first"; return }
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

    fun exportProfileZip(uri: Uri) {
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

    fun importProfileZip(uri: Uri) {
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
                    repo.importProfile(temp, uniqueName(taken, name), selectedGame.id)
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

    /** r2modman "export profile code": base64 of `{profileName, mods:[{name, version}]}`. */
    fun exportProfileCode(): String? {
        val profile = activeProfile ?: return null
        val payload = buildJsonObject {
            put("profileName", profile.name)
            put(
                "mods",
                buildJsonArray {
                    profile.mods.forEach { mod ->
                        val (major, minor, patch) = semverParts(mod.version)
                        add(
                            buildJsonObject {
                                put("name", mod.fullName)
                                put(
                                    "version",
                                    buildJsonObject {
                                        put("major", major)
                                        put("minor", minor)
                                        put("patch", patch)
                                    },
                                )
                            },
                        )
                    }
                },
            )
        }
        return Base64.encodeToString(payload.toString().toByteArray(), Base64.NO_WRAP)
    }

    fun importProfileCode(code: String) {
        val trimmed = code.trim()
        if (trimmed.isEmpty()) {
            status = "Paste a profile code first"
            return
        }
        val decoded = runCatching {
            String(Base64.decode(trimmed, Base64.DEFAULT))
        }.getOrNull()
        if (decoded == null) {
            status = "That profile code could not be read"
            return
        }
        val payload = runCatching { json.parseToJsonElement(decoded).jsonObject }.getOrNull()
        if (payload == null) {
            status = "That profile code could not be read"
            return
        }
        viewModelScope.launch {
            busy = "Importing profile code…"
            try {
                if (onlinePackages.isEmpty()) {
                    onlinePackages = api.packages(selectedGame.community, false)
                    latestByName = onlinePackages.mapNotNull { pkg -> pkg.latest?.let { pkg.fullName to it } }.toMap()
                }
                val baseName = payload["profileName"]?.jsonPrimitive?.content?.trim().orEmpty()
            val wanted = payload["mods"]?.jsonArray.orEmpty()
                val name = uniqueName(profiles.map { it.name }, baseName.ifEmpty { "Imported code" })
                profiles = repo.createProfile(name, selectedGame.id).profiles
                selectProfile(name)
                var installed = 0
                var missing = 0
                wanted.forEach { element ->
                    val mod = element.jsonObject
                    val fullName = mod["name"]?.jsonPrimitive?.content ?: return@forEach
                    val listed = onlinePackages.firstOrNull { it.fullName.equals(fullName, ignoreCase = true) }
                    if (listed == null) {
                        missing++
                        return@forEach
                    }
                    val versionObject = mod["version"]?.jsonObject
                    val requested = versionObject?.let {
                        "${it["major"]?.jsonPrimitive?.int ?: 0}." +
                            "${it["minor"]?.jsonPrimitive?.int ?: 0}." +
                            "${it["patch"]?.jsonPrimitive?.int ?: 0}"
                    }
                    val version = listed.versions.firstOrNull { it.versionNumber == requested }
                        ?: listed.latest
                    if (version == null) {
                        missing++
                        return@forEach
                    }
                    runCatching { installChain(name, listed.fullName, version) }
                        .onSuccess { installed++ }
                        .onFailure { missing++ }
                }
                refresh()
                selectProfile(name)
                status = "Imported code: $installed package(s)" +
                    if (missing > 0) ", $missing unavailable" else ""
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

    // ---------------------------------------------------------------- config

    fun configFiles(): List<File> {
        val profile = activeProfile ?: return emptyList()
        return configs.listConfigFiles(repo.profileFolder(profile.name))
    }

    fun relativeName(file: File): String {
        val profile = activeProfile ?: return file.name
        val root = repo.profileFolder(profile.name)
        return runCatching { file.relativeTo(root).path }.getOrDefault(file.name)
    }

    fun loadConfig(file: File): List<CfgSection> = runCatching { configs.parse(file) }.getOrDefault(emptyList())

    fun saveConfig(file: File, edits: Map<Int, String>) {
        val saved = configs.save(file, edits)
        status = if (saved) "Saved ${file.name}" else "Could not save ${file.name}"
    }

    fun clearStatus() {
        status = null
    }

    private fun semverParts(version: String): Triple<Int, Int, Int> {
        val core = version.trim().substringBefore('-').substringBefore('+')
        val parts = core.split('.').map { it.takeWhile { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }
        return Triple(
            parts.getOrElse(0) { 0 },
            parts.getOrElse(1) { 0 },
            parts.getOrElse(2) { 0 },
        )
    }

    companion object {
        const val PAGE_SIZE = 40
        const val LOCAL_PREFIX = "local-"
        const val SORT_INSTALLED_NAME = "Name"
        const val SORT_INSTALLED_DATE = "Installed"
    }
}
