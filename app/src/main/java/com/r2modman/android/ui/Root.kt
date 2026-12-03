package com.r2modman.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel

sealed interface Screen {
    data object Profiles : Screen
    data class Profile(val name: String) : Screen
    data class Package(val fullName: String) : Screen
    data class Config(val profileName: String, val path: String) : Screen
    data class Settings(val profileName: String) : Screen
}

@Composable
fun RootScreen() {
    val vm: AppViewModel = viewModel()
    val stack = remember { mutableStateListOf<Screen>(Screen.Profiles) }

    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    BackHandler(enabled = stack.size > 1) { pop() }

    when (val current = stack.last()) {
        Screen.Profiles -> ProfilesScreen(
            vm = vm,
            onOpenProfile = { name ->
                vm.selectProfile(name)
                stack.add(Screen.Profile(name))
            },
        )

        is Screen.Profile -> ProfileScreen(
            vm = vm,
            profileName = current.name,
            onBack = { pop() },
            onOpenPackage = { fullName -> stack.add(Screen.Package(fullName)) },
            onOpenConfig = { file -> stack.add(Screen.Config(current.name, file.absolutePath)) },
            onOpenSettings = { stack.add(Screen.Settings(current.name)) },
        )

        is Screen.Package -> PackageDetailScreen(
            vm = vm,
            fullName = current.fullName,
            onBack = { pop() },
        )

        is Screen.Config -> ConfigEditorScreen(
            vm = vm,
            path = current.path,
            onBack = { pop() },
        )

        is Screen.Settings -> SettingsScreen(
            vm = vm,
            profileName = current.profileName,
            onBack = { pop() },
        )
    }
}
