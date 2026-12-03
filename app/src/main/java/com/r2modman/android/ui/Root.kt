package com.r2modman.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.r2modman.android.data.Games

/** The manager sub-views, matching r2modman's sidebar entries. */
enum class ManagerView { Online, Installed, Local, Config }

sealed interface Route {
    data object Games : Route
    data class Profiles(val gameId: String) : Route
    data object Manager : Route
    data class ConfigEditor(val path: String) : Route
    data object Settings : Route
    data object Help : Route
}

@Composable
fun RootScreen() {
    val vm: AppViewModel = viewModel()
    var route by remember { mutableStateOf<Route>(Route.Games) }
    val history = remember { mutableStateListOf<Route>() }
    var managerView by remember { mutableStateOf(ManagerView.Installed) }

    fun navigate(next: Route) {
        history.add(route)
        route = next
    }

    fun back() {
        if (history.isNotEmpty()) route = history.removeAt(history.lastIndex)
    }

    BackHandler(enabled = history.isNotEmpty()) { back() }

    ModmanTheme {
        when (val current = route) {
            Route.Games -> GameSelectionScreen(
                vm = vm,
                onOpenProfiles = { game ->
                    vm.selectGame(game)
                    navigate(Route.Profiles(game.id))
                },
                onOpenSettings = { navigate(Route.Settings) },
                onOpenHelp = { navigate(Route.Help) },
            )

            is Route.Profiles -> ProfilesScreen(
                vm = vm,
                game = Games.byId(current.gameId),
                onBack = { back() },
                onOpenManager = {
                    managerView = ManagerView.Installed
                    navigate(Route.Manager)
                },
            )

            Route.Manager -> ManagerScreen(
                vm = vm,
                view = managerView,
                onSelectView = { managerView = it },
                onOpenGames = { navigate(Route.Games) },
                onOpenProfiles = { navigate(Route.Profiles(vm.selectedGame.id)) },
                onOpenConfig = { file -> navigate(Route.ConfigEditor(file.absolutePath)) },
                onOpenSettings = { navigate(Route.Settings) },
                onOpenHelp = { navigate(Route.Help) },
            )

            is Route.ConfigEditor -> ConfigEditorScreen(
                vm = vm,
                path = current.path,
                onBack = { back() },
            )

            Route.Settings -> SettingsScreen(
                vm = vm,
                onBack = { back() },
                onOpenGames = { navigate(Route.Games) },
                onOpenHelp = { navigate(Route.Help) },
            )

            Route.Help -> HelpScreen(
                vm = vm,
                onBack = { back() },
                onOpenGames = { navigate(Route.Games) },
            )
        }
    }
}
