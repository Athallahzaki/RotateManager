# RotateManager (`android_rotation_app`)

An Android utility app for controlling screen rotation modes directly from a **Quick Settings tile** or the main app UI. It supports both **Shizuku** and standard **`WRITE_SETTINGS` (Modify System Settings)** backends, automatically choosing the best available method.

## Features

- **Quick Settings Tile (`RotationTileService`)**
  - Add the **Rotation** tile to your Quick Settings panel to toggle/control rotation from anywhere.
  - Long-press the tile to open the transparent rotation mode picker dialog (`TileMenuActivity`).
- **8 Rotation Modes (`RotationMode`)**
  - **Auto-Rotate** — Follows system auto-rotate behavior
  - **Portrait** — Locks to 0°
  - **Landscape** — Locks to 90°
  - **Reverse Portrait** — Locks to 180°
  - **Reverse Landscape** — Locks to 270°
  - **Sensor Portrait** — Dynamically flips between Portrait and Reverse Portrait using device orientation
  - **Sensor Landscape** — Dynamically flips between Landscape and Reverse Landscape using device orientation
  - **Full Sensor** — Dynamically rotates across all 4 orientations (0°/90°/180°/270°)
- **Dual Control Backend (`RotationController`)**
  1. **Shizuku** *(preferred)* — Runs `cmd window user-rotation` via Shizuku permission.
  2. **System Settings (`WRITE_SETTINGS`)** — Fallback that modifies system rotation settings directly without requiring Shizuku.
- **Sensor Foreground Service (`RotationService`)**
  - Keeps sensor-based modes (`Sensor Portrait`, `Sensor Landscape`, `Full Sensor`) responsive in the background.
- **Boot Persistence (`BootReceiver`)**
  - Automatically restores the active rotation state after device reboot.

## Requirements

### Development / Build
- **Android Studio** (recent version supporting AGP 8.13.2)
- **JDK 17**
- **Android SDK** with **API Level 34** (`compileSdk = 34`, `targetSdk = 34`)
- **Gradle**: Managed via the included Gradle Wrapper (`9.5.1`)

### Runtime (Android Device)
- **Android 8.0 (API 26) or higher** (`minSdk = 26`)
- **At least one control method enabled:**
  - **Shizuku** installed, running, and authorized for RotateManager, **or**
  - **Modify system settings** (`WRITE_SETTINGS`) granted to RotateManager in Android Settings.

## Project Structure

```text
app/src/main/
├── aidl/com/zaki/rotationapp/
│   └── IRotationService.aidl       # AIDL interface for Shizuku rotation service
├── java/com/zaki/rotationapp/
│   ├── BootReceiver.kt             # Restores rotation mode on device boot
│   ├── MainActivity.kt             # Main UI, status display, and permission setup
│   ├── PreferencesHelper.kt        # SharedPreferences persistence for rotation mode
│   ├── RotationController.kt       # Dispatcher selecting Shizuku vs. WRITE_SETTINGS
│   ├── RotationMode.kt             # Enum defining all 8 rotation modes
│   ├── RotationService.kt          # Foreground service for sensor-based rotation
│   ├── RotationTileService.kt      # Quick Settings tile integration
│   ├── SettingsHelper.kt           # WRITE_SETTINGS rotation backend
│   ├── ShizukuHelper.kt            # Shizuku rotation backend
│   └── TileMenuActivity.kt         # Picker dialog launched from QS tile long-press
├── res/                            # Icons, layouts, strings, themes
└── AndroidManifest.xml
```

## How to Build

### Using Android Studio
1. Clone this repository:
   ```bash
   git clone https://github.com/Athallahzaki/android_rotation_app.git
   ```
2. Open the project folder in **Android Studio**.
3. Let Gradle sync (it will automatically configure the Gradle wrapper and download dependencies).
4. Ensure your `local.properties` points to your local Android SDK (Android Studio generates this automatically).
5. Build and run on a connected device or emulator (`Run` ▶ or `Build > Build Bundle(s) / APK(s) > Build APK(s)`).

### Using the Command Line

**Windows (PowerShell / CMD):**
```powershell
.\gradlew.bat assembleDebug
```

**macOS / Linux:**
```bash
./gradlew assembleDebug
```

The generated debug APK will be located at:
```text
app/build/outputs/apk/debug/app-debug.apk
```

To install it directly onto a connected device via ADB:
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

To build a release APK:
```bash
./gradlew assembleRelease
```

## Usage

1. Open **RotateManager**.
2. Grant either **Shizuku** permission or **Modify system settings** access (the app shows the active method).
3. Swipe down to open **Quick Settings**, edit your tiles, and drag the **Rotation** tile into your active panel.
4. Tap or long-press the tile to switch between rotation modes.
