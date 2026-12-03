package com.r2modman.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.r2modman.android.data.GameDefinition

@Composable
fun GameSelectionScreen(
    vm: AppViewModel,
    onOpenProfiles: (GameDefinition) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHelp: () -> Unit,
) {
    var pending by remember { mutableStateOf<GameDefinition?>(null) }
    val games = vm.gameList

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "r2modman",
                color = ModmanColors.TextStrong,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.weight(1f))
            IconAction(Icons.Filled.HelpOutline, contentDescription = "Help", onClick = onOpenHelp)
            IconAction(Icons.Filled.Settings, contentDescription = "Settings", onClick = onOpenSettings)
        }

        Hero(
            title = if (vm.showServers) "Select a server" else "Select a game",
            subtitle = if (vm.showServers) {
                "Select the dedicated server you'd like to manage."
            } else {
                "Select the game you'd like to manage."
            },
            warning = vm.showServers,
        )

        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
            LabeledInput(
                label = "Search",
                value = vm.gameQuery,
                onValueChange = vm::updateGameQuery,
                placeholder = if (vm.showServers) "Search for a dedicated server" else "Search for a game",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TabLabel("Games", !vm.showServers) { vm.setServerTab(false) }
                    TabLabel("Servers", vm.showServers) { vm.setServerTab(true) }
                }
                IconAction(
                    if (vm.gameListMode) Icons.Filled.GridView else Icons.Filled.List,
                    contentDescription = if (vm.gameListMode) "Show game card view" else "Show game list view",
                    onClick = { vm.toggleGameListMode() },
                )
            }
        }

        HorizontalRule()

        if (games.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Text(
                    "No results. Try a different search.",
                    modifier = Modifier.padding(24.dp),
                    color = ModmanColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            return@Column
        }

        if (vm.gameListMode) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(games, key = { it.id }) { game ->
                    GameListRow(
                        game = game,
                        favourited = game.id in vm.favourites,
                        isDefault = vm.defaultGameId == game.id,
                        onOpen = { pending = game },
                        onToggleFavourite = { vm.toggleFavourite(game) },
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(112.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(games, key = { it.id }) { game ->
                    GameCard(
                        game = game,
                        favourited = game.id in vm.favourites,
                        isDefault = vm.defaultGameId == game.id,
                        onOpen = { pending = game },
                        onToggleFavourite = { vm.toggleFavourite(game) },
                    )
                }
            }
        }
    }

    pending?.let { game ->
        ModmanDialog(
            title = game.name,
            subtitle = if (vm.defaultGameId == game.id) {
                "This is your default game."
            } else {
                "Select this game to manage its mods, or set it as the default."
            },
            onDismiss = { pending = null },
            actions = {
                ModmanButton("Cancel", onClick = { pending = null })
                if (vm.defaultGameId != game.id) {
                    ModmanButton("Set as default", onClick = {
                        vm.setDefaultGame(game)
                        pending = null
                    })
                }
                ModmanButton("Select", primary = true, onClick = {
                    pending = null
                    onOpenProfiles(game)
                })
            },
        ) {}
    }
}

@Composable
private fun TabLabel(text: String, active: Boolean, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick)) {
        Text(
            text,
            color = if (active) ModmanColors.Link else ModmanColors.Text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
        )
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (active) ModmanColors.Link else androidx.compose.ui.graphics.Color.Transparent),
        )
    }
}

/** 3:4 cover card with the name and favourite star underneath. */
@Composable
private fun GameCard(
    game: GameDefinition,
    favourited: Boolean,
    isDefault: Boolean,
    onOpen: () -> Unit,
    onToggleFavourite: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .clip(RoundedCornerShape(4.dp))
                .background(ModmanColors.BorderSecondary)
                .clickable(onClick = onOpen),
            contentAlignment = Alignment.Center,
        ) {
            if (game.coverUrl.isNotEmpty()) {
                AsyncImage(
                    model = game.coverUrl,
                    contentDescription = game.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    game.initial,
                    color = ModmanColors.TextStrong,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (isDefault) {
                Box(Modifier.fillMaxSize().padding(6.dp), contentAlignment = Alignment.TopEnd) {
                    ModmanTag("Default", tone = TagTone.Info)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                game.name,
                modifier = Modifier.weight(1f),
                color = ModmanColors.Text,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                Modifier
                    .widthIn(min = 32.dp)
                    .clickable(onClick = onToggleFavourite)
                    .padding(4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (favourited) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (favourited) "Remove from favourites" else "Add to favourites",
                    tint = if (favourited) ModmanColors.Warning else ModmanColors.TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun GameListRow(
    game: GameDefinition,
    favourited: Boolean,
    isDefault: Boolean,
    onOpen: () -> Unit,
    onToggleFavourite: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onOpen)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(ModmanColors.BorderSecondary),
            contentAlignment = Alignment.Center,
        ) {
            if (game.coverUrl.isNotEmpty()) {
                AsyncImage(
                    model = game.coverUrl,
                    contentDescription = game.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(game.initial, color = ModmanColors.TextStrong, fontWeight = FontWeight.Bold)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(game.name, color = ModmanColors.Text, style = MaterialTheme.typography.bodyLarge)
            if (isDefault) {
                Text("Default game", color = ModmanColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
            } else if (favourited) {
                Text("Favourite", color = ModmanColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
            }
        }
        Box(Modifier.clickable(onClick = onToggleFavourite).padding(6.dp)) {
            Icon(
                if (favourited) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = null,
                tint = if (favourited) ModmanColors.Warning else ModmanColors.TextSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
