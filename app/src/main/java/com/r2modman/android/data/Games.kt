package com.r2modman.android.data

import android.content.Context

/**
 * A game r2modman can manage. [community] is the Thunderstore community slug used
 * by the package API (`https://thunderstore.io/c/<community>/api/v1/package/`),
 * [coverUrl] is the 3:4 cover art shown on the game selection screen and
 * [server] marks dedicated-server instances (the "Servers" tab).
 */
data class GameDefinition(
    val id: String,
    val name: String,
    val community: String,
    val coverUrl: String = "",
    val iconUrl: String = "",
    val server: Boolean = false,
) {
    val initial: String get() = name.trim().take(1).uppercase()
}

/**
 * The game catalog. The full list (every visible Thunderstore game with cover art) is
 * generated into `assets/games.tsv` at build time from r2modman's ecosystem data, so it
 * is available offline without carrying a 100 KB source file. [fallback] keeps the app
 * usable if that asset is missing.
 */
object Games {
    private const val CDN = "https://gcdn.thunderstore.io/assets/"
    private const val ASSET = "games.tsv"

    @Volatile
    private var catalog: List<GameDefinition>? = null

    private val fallback: List<GameDefinition> = listOf(
        GameDefinition("riskofrain2", "Risk of Rain 2", "riskofrain2", CDN + "riskofrain2/riskofrain2-cover-360x480.webp", CDN + "riskofrain2/riskofrain2-icon-192x192.webp"),
        GameDefinition("lethal-company", "Lethal Company", "lethal-company", CDN + "lethal-company/lethal-company-cover-360x480.webp", CDN + "lethal-company/lethal-company-icon-192x192.webp"),
        GameDefinition("valheim", "Valheim", "valheim", CDN + "valheim/valheim-cover-360x480.webp", CDN + "valheim/valheim-icon-192x192.webp"),
        GameDefinition("rounds", "ROUNDS", "rounds", CDN + "rounds/rounds-cover-360x480.webp", CDN + "rounds/rounds-icon-192x192.webp"),
        GameDefinition("content-warning", "Content Warning", "content-warning", CDN + "content-warning/content-warning-cover-360x480.webp", CDN + "content-warning/content-warning-icon-192x192.webp"),
        GameDefinition("palworld", "Palworld", "palworld", CDN + "palworld/palworld-cover-360x480.webp", CDN + "palworld/palworld-icon-192x192.webp"),
        GameDefinition("v-rising", "V Rising", "v-rising", CDN + "v-rising/v-rising-cover-360x480.webp", CDN + "v-rising/v-rising-icon-192x192.webp"),
        GameDefinition("timberborn", "Timberborn", "timberborn", CDN + "timberborn/timberborn-cover-360x480.webp", CDN + "timberborn/timberborn-icon-192x192.webp"),
        GameDefinition("sons-of-the-forest", "Sons of the Forest", "sons-of-the-forest", CDN + "sons-of-the-forest/sons-of-the-forest-cover-360x480.webp", CDN + "sons-of-the-forest/sons-of-the-forest-icon-192x192.webp"),
        GameDefinition("boneworks", "BONEWORKS", "boneworks", CDN + "boneworks/boneworks-cover-360x480.webp", CDN + "boneworks/boneworks-icon-192x192.webp"),
        GameDefinition("h3vr", "H3VR", "h3vr", CDN + "h3vr/h3vr-cover-360x480.webp", CDN + "h3vr/h3vr-icon-192x192.webp"),
        GameDefinition("gtfo", "GTFO", "gtfo", CDN + "gtfo/gtfo-cover-360x480.webp", CDN + "gtfo/gtfo-icon-192x192.webp"),
        GameDefinition("muck", "Muck", "muck", CDN + "muck/muck-cover-360x480.webp", CDN + "muck/muck-icon-192x192.webp"),
        GameDefinition("subnautica", "Subnautica", "subnautica", CDN + "subnautica/subnautica-cover-360x480.webp", CDN + "subnautica/subnautica-icon-192x192.webp"),
        GameDefinition("cities-skylines-ii", "Cities: Skylines II", "cities-skylines-ii", CDN + "cities-skylines-ii/cities-skylines-ii-cover-360x480.webp", CDN + "cities-skylines-ii/cities-skylines-ii-icon-192x192.webp"),
    )

    /** Parses the generated catalog once; safe to call from the main thread. */
    @Synchronized
    fun load(context: Context) {
        if (catalog != null) return
        catalog = runCatching { parse(context) }.getOrNull()?.takeIf { it.isNotEmpty() } ?: fallback
    }

    val all: List<GameDefinition> get() = catalog ?: fallback

    val servers: List<GameDefinition> get() = all.filter { it.server }

    val default: GameDefinition = fallback.firstOrNull { it.id == "riskofrain2" } ?: fallback.first()

    fun byId(id: String?): GameDefinition =
        all.firstOrNull { it.id == id } ?: default

    fun sorted(favourites: Set<String>, query: String = "", servers: Boolean = false): List<GameDefinition> {
        val trimmed = query.trim()
        val source = if (servers) this.servers else all
        return source
            .filter { trimmed.isEmpty() || it.name.contains(trimmed, ignoreCase = true) }
            .sortedWith(compareByDescending<GameDefinition> { it.id in favourites }.thenBy { it.name.lowercase() })
    }

    /** `id<TAB>name<TAB>community<TAB>icon<TAB>server` per line, generated at build time. */
    private fun parse(context: Context): List<GameDefinition> {
        val text = context.assets.open(ASSET).bufferedReader().use { it.readText() }
        return text.lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split('\t')
                if (parts.size < 4) return@mapNotNull null
                val id = parts[0].trim()
                val name = parts[1].trim()
                val community = parts[2].trim()
                val icon = parts[3].trim()
                if (id.isEmpty() || name.isEmpty() || community.isEmpty()) return@mapNotNull null
                val cover = if (icon.isEmpty()) "" else CDN + icon
                GameDefinition(
                    id = id,
                    name = name,
                    community = community,
                    coverUrl = cover,
                    iconUrl = cover,
                    server = parts.getOrNull(4)?.trim() == "1",
                )
            }
            .toList()
    }
}
