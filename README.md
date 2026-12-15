<p align="center">
  <img src="fastlane/metadata/android/en-US/images/icon.png" width="15%" alt="KTLauncher logo" />
</p>
<h1 align="center">KTLauncher</h1>
<p align="center">
<b>Open-source launcher for Android TV</b>, a native Kotlin port of
<a href="https://gitlab.com/flauncher/flauncher">FLauncher</a>.
<br />
Get it from <a href="https://github.com/MatthieuTinnes/KTLauncher/releases">Releases</a>.
</p>

<p align="center">
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/MatthieuTinnes/KTLauncher">
    <img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" height="90" alt="Get it on Obtainium" />
  </a>
</p>

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/tvScreenshots/1.png" width="49%" alt="Home screen: app banners in categories, shown as rows and as a grid" />
  <img src="fastlane/metadata/android/en-US/images/tvScreenshots/2.png" width="49%" alt="Settings of a category: name, sort, type and number of columns" />
  <img src="fastlane/metadata/android/en-US/images/tvScreenshots/3.png" width="49%" alt="App panel: open, reorder, hide, remove from the category, app info, uninstall" />
  <img src="fastlane/metadata/android/en-US/images/tvScreenshots/5.png" width="49%" alt="Wallpaper: the gradients of the launcher" />
</p>

## Features

- No ads, no account, no trackers
- Customizable categories, shown as a row or as a grid (row height, number of columns)
- Alphabetical or manual order of the apps, reorder apps with the remote
- Reorder, rename and delete categories
- Support for non-TV (sideloaded) apps
- Hide apps
- Wallpapers: gradients, an image from the device, or online photos (Bing, Wikimedia Commons)
- Open "Android Settings", "App info", uninstall an app
- Clock, 12 or 24-hour format
- Highlight animation of the selected app
- Back on the home screen starts the screensaver when KTLauncher is the home app
- English and French

Compared to FLauncher, KTLauncher drops Firebase (Analytics, Crashlytics, Remote Config), and
replaces Unsplash, which needs an API key, with Bing and Wikimedia Commons, which don't (see
[Online photos](#online-photos)).

## Set KTLauncher as default launcher

### Method 1: remap the Home button

This is the "safer" and easiest way. Use
[Button Mapper](https://play.google.com/store/apps/details?id=flar2.homebutton) to remap the Home
button of the remote to launch KTLauncher.

### Method 2: disable the default launcher

> [!WARNING]
> You are doing this at your own risk, and you'll be responsible in any case of malfunction on
> your device.

The following commands have been tested by FLauncher on Chromecast with Google TV only. This may
be different on other devices.

Once the default launcher is disabled, press the Home button on the remote, and you'll be
prompted by the system to choose which app to set as default.

```bash
# Disable com.google.android.apps.tv.launcherx, the default launcher on Chromecast with Google TV
adb shell pm disable-user --user 0 com.google.android.apps.tv.launcherx
# com.google.android.tungsten.setupwraith is then used as a fallback and re-enables the default
# launcher: disable it as well
adb shell pm disable-user --user 0 com.google.android.tungsten.setupwraith
```

To re-enable the default launcher:

```bash
adb shell pm enable com.google.android.apps.tv.launcherx
adb shell pm enable com.google.android.tungsten.setupwraith
```

On Chromecast with Google TV (maybe others), the "YouTube" remote button stops working when the
default launcher is disabled. As a workaround, remap it with Button Mapper.

## Wallpaper

Because Android's `WallpaperManager` is not available on some Android TV devices, KTLauncher keeps
its own wallpaper. Picking an image requires a file explorer on the device.

### Online photos

- **Random**: one of the
  [Bing pictures of the day](https://www.bing.com/HPImageArchive.aspx?format=js&idx=0&n=8) of
  the last 8 days, a [picture of the day](https://commons.wikimedia.org/wiki/Commons:Picture_of_the_day)
  of Wikimedia Commons since 2010, or a
  [featured picture](https://commons.wikimedia.org/wiki/Commons:Featured_pictures) of a topic.
- **Search**: the featured and quality images of Wikimedia Commons (search in English).

Only landscape images at least 1920 pixels wide are kept. The photo's author and licence are
credited on the wallpaper page, with a link to its page. Bing's pictures are copyrighted: Bing
offers them as wallpapers, but does not license them for anything else.

## Tech stack

- **Kotlin** + **Jetpack Compose** (Material 3), driven with the D-pad of the remote
- **MVVM**: repositories (`AppsRepository`, `WallpaperRepository`) → `LauncherViewModel` → `Composable`
- **SQLite** (`SQLiteOpenHelper`) for the apps and categories, with FLauncher's schema
- **DataStore Preferences** for the settings
- **LauncherApps** callbacks to follow installed, updated and removed apps
- **OkHttp** + **kotlinx.serialization** for the Bing and Wikimedia Commons APIs
- minSdk 26 · targetSdk 37 · compileSdk 37

## Requirements

- Recent Android Studio (AGP 9.5, Kotlin 2.4)
- JDK 17+ (the JBR bundled with Android Studio works)
- An Android TV device or emulator to run it

## Build

```bash
./gradlew assembleDebug
```

On Windows (PowerShell), make sure `JAVA_HOME` points to the Android Studio JBR before calling
`gradlew`:

```powershell
$env:JAVA_HOME = "<path to Android Studio>\jbr"
.\gradlew.bat assembleDebug
```

## Tests

```bash
./gradlew test
```

The database and repository tests run on the JVM with Robolectric.

The store screenshots and feature graphic in `fastlane/metadata/android/*/images/` are generated
from the real screens by a separate Robolectric test, excluded from `test`:

```bash
./gradlew :app:testDebugUnitTest -PstoreScreenshots
```

See [docs/store-screenshots.md](docs/store-screenshots.md).

## Project structure

```
app/src/main/java/app/matthieu/ktlauncher/
├── data/          AppsRepository, WallpaperRepository, gradients, models (model/),
│                  SQLite database and settings store (local/), installed apps (system/),
│                  Bing and Wikimedia Commons clients (remote/)
└── ui/            Compose screens and LauncherViewModel
    ├── home/          Home screen, categories (row and grid), app cards
    ├── settings/      Settings panel and its pages
    ├── dialogs/       App panel, category dialogs, about
    ├── components/    Shared building blocks (panels, focusable rows)
    └── theme/         Colours and gradient brushes
```

Services are created once in `AppContainer` (`KtLauncherApp.kt`) and handed to the ViewModel.

## Releases

Releases are built by the **Release** workflow (Actions → Release → Run workflow): it bumps
`VERSION_NAME`/`VERSION_CODE` in `gradle.properties`, writes the release notes from the
conventional commits (`cliff.toml`), signs the APK and publishes it as a GitHub release. A dry run
builds everything without pushing anything. The **CI** workflow runs the unit tests and builds the
debug APK on every push and pull request.

## License

KTLauncher is free software, licensed under the
[GNU General Public License v3.0](LICENSE), like FLauncher it is derived from.

## Credits

- **[FLauncher](https://gitlab.com/flauncher/flauncher)** by Étienne Fesser: the Flutter launcher
  KTLauncher is ported from, its design, gradients and wallpaper icons.
- **[Wikimedia Commons](https://commons.wikimedia.org)** and **[Bing](https://www.bing.com)**: online
  wallpaper photos, credited to their authors.
- **[Manrope](https://github.com/google/fonts/tree/main/ofl/manrope)**: used only in the store
  screenshots, licensed under the
  [SIL Open Font License 1.1](https://openfontlicense.org/open-font-license-official-text/).
- **[Roborazzi](https://github.com/takahirom/roborazzi)** with Robolectric: generates the store
  screenshots from the app's real screens (see [docs/store-screenshots.md](docs/store-screenshots.md)).
