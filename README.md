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
