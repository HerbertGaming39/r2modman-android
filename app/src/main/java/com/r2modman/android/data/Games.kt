package com.r2modman.android.data

/**
 * A game r2modman can manage. [community] is the Thunderstore community slug used
 * by the package API (`https://thunderstore.io/c/<community>/api/v1/package/`).
 */
data class GameDefinition(
    val id: String,
    val name: String,
    val community: String,
)

object Games {
    val all: List<GameDefinition> = listOf(
        GameDefinition("riskofrain2", "Risk of Rain 2", "riskofrain2"),
        GameDefinition("lethal-company", "Lethal Company", "lethal-company"),
        GameDefinition("valheim", "Valheim", "valheim"),
        GameDefinition("rounds", "ROUNDS", "rounds"),
        GameDefinition("content-warning", "Content Warning", "content-warning"),
        GameDefinition("palworld", "Palworld", "palworld"),
        GameDefinition("v-rising", "V Rising", "v-rising"),
        GameDefinition("timberborn", "Timberborn", "timberborn"),
        GameDefinition("sons-of-the-forest", "Sons of the Forest", "sons-of-the-forest"),
        GameDefinition("boneworks", "BONEWORKS", "boneworks"),
        GameDefinition("h3vr", "H3VR", "h3vr"),
        GameDefinition("gtfo", "GTFO", "gtfo"),
        GameDefinition("muck", "Muck", "muck"),
        GameDefinition("subnautica", "Subnautica", "subnautica"),
        GameDefinition("cities-skylines-ii", "Cities: Skylines II", "cities-skylines-ii"),
    )

    val default: GameDefinition = all.first()

    fun byId(id: String): GameDefinition = all.firstOrNull { it.id == id } ?: default
}
