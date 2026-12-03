package com.r2modman.android.data

import android.content.Context

/**
 * Small key/value store for the bits of r2modman state that survive restarts:
 * the default game, favourites, the last opened game and list display settings.
 */
class UserPrefs(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var defaultGameId: String?
        get() = prefs.getString(KEY_DEFAULT_GAME, null)
        set(value) = prefs.edit().putString(KEY_DEFAULT_GAME, value).apply()

    var lastGameId: String?
        get() = prefs.getString(KEY_LAST_GAME, null)
        set(value) = prefs.edit().putString(KEY_LAST_GAME, value).apply()

    /** Games the user starred on the game selection screen. */
    var favourites: Set<String>
        get() = prefs.getStringSet(KEY_FAVOURITES, emptySet()).orEmpty()
        set(value) = prefs.edit().putStringSet(KEY_FAVOURITES, value).apply()

    /** r2modman shows the game grid by default and remembers a list view toggle. */
    var gameListMode: Boolean
        get() = prefs.getBoolean(KEY_GAME_LIST_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_GAME_LIST_MODE, value).apply()

    /** "Expand cards by default" mirrors the installed-mod card setting. */
    var expandedCards: Boolean
        get() = prefs.getBoolean(KEY_EXPANDED_CARDS, false)
        set(value) = prefs.edit().putBoolean(KEY_EXPANDED_CARDS, value).apply()

    var onlineSort: String
        get() = prefs.getString(KEY_ONLINE_SORT, SortKeys.DOWNLOADS) ?: SortKeys.DOWNLOADS
        set(value) = prefs.edit().putString(KEY_ONLINE_SORT, value).apply()

    var onlineSortAscending: Boolean
        get() = prefs.getBoolean(KEY_ONLINE_SORT_ASC, false)
        set(value) = prefs.edit().putBoolean(KEY_ONLINE_SORT_ASC, value).apply()

    fun toggleFavourite(gameId: String): Set<String> {
        val updated = favourites.toMutableSet()
        if (!updated.add(gameId)) updated.remove(gameId)
        favourites = updated
        return updated
    }

    companion object {
        private const val FILE = "r2modman"
        private const val KEY_DEFAULT_GAME = "default_game"
        private const val KEY_LAST_GAME = "last_game"
        private const val KEY_FAVOURITES = "favourite_games"
        private const val KEY_GAME_LIST_MODE = "game_list_mode"
        private const val KEY_EXPANDED_CARDS = "expanded_cards"
        private const val KEY_ONLINE_SORT = "online_sort"
        private const val KEY_ONLINE_SORT_ASC = "online_sort_asc"
    }
}

/** Sort keys shown in r2modman's sort modal. */
object SortKeys {
    const val NAME = "Name"
    const val AUTHOR = "Author"
    const val UPDATED = "Last updated"
    const val DOWNLOADS = "Downloads"
    const val RATING = "Rating"

    val all = listOf(NAME, AUTHOR, UPDATED, DOWNLOADS, RATING)
}
