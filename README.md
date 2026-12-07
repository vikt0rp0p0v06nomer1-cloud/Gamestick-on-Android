# GameStick for Android

Native Android frontend for a multi-platform game library.

## Current foundation
- Kotlin Android application, landscape-friendly responsive layout.
- Import a game directory with Android's Storage Access Framework.
- Scan common ROM/game file extensions recursively.
- Add/edit display names and cover images.
- Detect connected USB/Bluetooth game controllers and read controller input events.
- Platform library architecture prepared for emulator-core adapters.

## Build
Open with Android Studio (recent stable version) or run:
`gradle :app:assembleDebug`

The GitHub Actions workflow builds a debug APK on pushes and pull requests.

## Emulator status
The frontend and library management are implemented independently of emulator cores. A platform is not marked playable until its compatible core is integrated and tested. Emulator cores and game BIOS/firmware are not bundled.


## Notes
- Android CI pins Gradle 8.9 to match Android Gradle Plugin 8.7.3.
- Controller support currently covers Android input discovery and event reception; per-game remapping and touch-overlay editing are follow-up work.

## Implemented in the current prototype
- Persistent game library stored locally on the device.
- Recursive folder scan with duplicate protection and common ROM/disc extensions.
- Manual file import, editable display names, removable library entries, and per-game cover images.
- Platform filtering and a platform overview.
- Per-platform graphics preference profiles (renderer, internal scale, frame skip, VSync).
- USB/Bluetooth controller discovery through Android input APIs, key assignment profiles, and analog input diagnostics.
- Optional automatic rescan of the previously selected folder on app start.

## Not yet integrated
The UI preference profiles are saved by the launcher but do not alter an emulator until a compatible engine/core is integrated. The repository currently does not contain emulator core binaries, so game execution, in-game touch controls, per-game button remapping, and automatic hiding of touch controls are not claimed as working features. Core integration must use redistributable builds and respect each emulator/core license; proprietary firmware/BIOS files are not bundled.
