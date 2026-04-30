# CAG-Emergency Action Messenger v0.2.0

Best-effort Grok-structure merge build.

## Main changes in v0.2.0
- Moved app shell to `ui/CagEamApp.kt` using `Scaffold` + bottom `NavigationBar`.
- Split screens into separate files under `ui/screens/`.
- `SendEamScreen` uses `LazyColumn`, not nested `verticalScroll`, to avoid Compose infinite-height crashes.
- Preserved local Room entities/repository/ViewModel from the earlier CAG app skeleton.
- Preserved EAM numbering at send time through Room settings.
- Preserved newest-first sent/received logs.
- Preserved SMS receiver filtering for messages starting with `CAG-EAM`.

## Android Studio use
Open this folder directly as the Gradle project, let Gradle sync, then run on an Android 10+ device/emulator.

## Note
This package was assembled in a sandbox without internet access, so Gradle could not be run here because the wrapper distribution could not be downloaded. It is source-normalized for Android Studio import.
