# r2modman for Android

A native Android port of [r2modman](https://github.com/ebkr/r2modmanPlus) — the Thunderstore mod
manager for Risk of Rain 2, Lethal Company, Valheim and friends.

Upstream r2modman is an Electron app: a React renderer talking to a Node main process that
downloads zips, unpacks `BepInEx/` trees, moves files around and launches the game through Steam.
None of that runtime exists on Android, so this port re-implements the mod-manager core in Kotlin
and puts a Compose UI on top instead of shipping a browser engine and a Node server.

* Kotlin + Jetpack Compose (Material 3), single activity, min SDK 26
* Thunderstore package browsing and install, dependency resolution included
* Real `BepInEx/` profile trees with enable/disable/uninstall
* `.cfg` config editor
* Storage Access Framework game-folder copy (Winlator / GameNative / shared storage)

## Status

This is the first pass: the app builds and the mod-manager core is ported. Everything listed under
"Ported" runs on Android; "Not ported yet" still needs work.

### Ported

| r2modman feature | Android implementation |
| --- | --- |
| Game selection (15 communities) | `data/Games.kt` |
| Profile create / delete / switch | `data/ProfileRepository.kt`, `profiles.json` index |
| Thunderstore package list, search, pin/deprecated flags | `data/ThunderstoreApi.kt` (v1 API, 10 min in-memory cache) |
| Package detail: versions, dependencies, download counts, website link | `data/ThunderstoreApi.kt` (experimental API) |
| Install mod + dependencies recursively | `AppViewModel.installChain` |
| Zip install with BepInEx path normalisation (`plugins/` → `BepInEx/plugins/`, single wrapper folders like `BepInExPack/` stripped) | `data/ZipArchive.kt` |
| Enable / disable mods without re-downloading | files move to `_disabled/<Owner-Name>/…` |
| Uninstall mod, shared-file ownership transfer | `ProfileRepository.installFromZip` / `uninstall` |
| Install a local mod zip from device storage | `AppViewModel.installLocalZip` |
| BepInEx `.cfg` browsing and value editing (comments preserved) | `data/ConfigService.kt`, `ConfigEditorScreen` |
| Profile export / import as zip | `ProfileRepository.exportProfile` / `importProfile` |
| Install profile into a game folder | SAF tree + `data/GameFolder.kt` |

### Not ported yet

* Launching the game with the selected profile (no Steam/doorstop launch path on Android)
* Steam game auto-detection (`steamapps/libraryfolders.vdf` scanning)
* Symlink-based installs (`--profile` doorstop mode); the copy path is used instead
* Profile sharing codes, modpack import from the Thunderstore "modpacks" community
* Drag-and-drop mod ordering, mod update badges, local mod development/watch mode
* Settings transfer between installs, online mod database toggle
* Mod icons in lists (list rows use text only so the APK stays lean)

## Storage layout

App-private storage, the Android equivalent of r2modman's `%APPDATA%/r2modman`:

```
files/modman/
  profiles.json                 # index: profiles, games, installed mods + tracked files
  profiles/<profile>/
    BepInEx/plugins/...         # real mod files, copied into the game folder as-is
    BepInEx/config/...          # editable .cfg files
    _disabled/<Owner-Name>/...  # files of disabled mods
```

`profiles.json` records which relative paths belong to which mod, so toggling a mod never
re-downloads it and uninstalling never deletes another mod's files.

## Game folder

Android has no free-form filesystem access, so the game folder is picked once through the Storage
Access Framework and the permission is persisted (`GameFolder.save`). "Copy mods" then writes the
enabled files into that tree, creating the `BepInEx/...` directories as needed. This is the part
that matters for Winlator / GameNative setups, where the game itself lives in shared storage.

## Build

Requirements: JDK 17, Android SDK with platform 34 and build-tools 34.0.0.

The Gradle wrapper jar is a binary and is not committed, so either open the project in
Android Studio (it supplies its own Gradle) or generate the wrapper once:

```bash
gradle wrapper --gradle-version 8.7
export ANDROID_HOME=/path/to/android-sdk
./gradlew :app:assembleDebug
```

With Gradle 8.7 on the PATH, `gradle :app:assembleDebug` works without the wrapper too.

The debug APK lands in `app/build/outputs/apk/debug/app-debug.apk`; install it with
`adb install -r app/build/outputs/apk/debug/app-debug.apk`.

## Licence

MIT — see [LICENSE](LICENSE). This is an independent Android port inspired by
[r2modman / r2modmanPlus](https://github.com/ebkr/r2modmanPlus) (MIT, © ebkr and
contributors). It contains no upstream code; the mod-manager behaviour is re-implemented
in Kotlin against the public Thunderstore API.

## Layout

```
app/src/main/java/com/r2modman/android/
  MainActivity.kt
  data/
    Models.kt            # profile + Thunderstore serializable models
    Games.kt             # supported communities
    Paths.kt             # storage layout
    ZipArchive.kt        # extraction + BepInEx path normalisation
    ThunderstoreApi.kt   # package list / detail / download
    ProfileRepository.kt # install, enable/disable, uninstall, export, import
    ConfigService.kt     # .cfg read/write
    GameFolder.kt        # SAF game folder copy
  ui/
    Root.kt              # screen stack + back handling
    AppViewModel.kt      # state and coroutines
    Screens.kt           # profiles, profile tabs (installed / Thunderstore / config)
    DetailScreens.kt     # package detail, config editor, profile settings
    Components.kt        # top bar, status line, badges
    Theme.kt
```
