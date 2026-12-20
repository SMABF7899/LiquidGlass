# Liquid Glass Icon Engine

An Android app whose only job is to render iOS-inspired Liquid Glass versions of the icons already installed on the phone, preview them live, and export them as images or as an icon-pack project.

It does not replace the launcher, draw overlays, use Accessibility Services, need root, or touch animations, transitions, gestures, system UI or notifications. It requests no permissions.

## Read this first: what has and has not been verified

| Item | Status |
|---|---|
| Glass rendering algorithm | Implemented and checked in `reference/` (Python, numpy/OpenCV). Four synthetic icons were rendered and measured: logo correlation 0.94 to 0.998, lit rim brighter than the opposite rim, visible edge effect. Preview: `docs/reference-preview.png` |
| Kotlin sources (all six modules) | Written as a direct port of the reference. **Not compiled**: the environment this was written in had no Kotlin compiler, JDK compiler, Gradle, Android SDK or network access |
| Unit tests | Written (`icon-engine`, `icon-processing`). **Not run**, for the same reason. Their thresholds were taken from the Python reference results |
| APK | **Not built.** Build it with one of the three options below |
| Phase 6 (Android 16 / Nothing Phone 2 testing) | **Not done.** Needs a device |
| Nothing Launcher icon-pack behaviour | Researched from public sources only, **not tested on a device** |

Expect to fix a few compile errors on the first build. Run the build, paste any errors back, and they can be corrected quickly.

## Building the APK

1. Android Studio (recommended): open this folder, accept the Gradle sync, run the `app` configuration. Android Studio creates the Gradle wrapper on first sync.
2. Terminal: set `ANDROID_HOME`, install Gradle 8.13 or run `gradle wrapper --gradle-version 8.13`, then `./build-apk.sh`. The APK lands in `app/build/outputs/apk/debug/`.
3. GitHub: push the folder to a repository. `.github/workflows/build.yml` runs the tests and uploads the debug APK as a build artifact.

Requirements: JDK 17 or newer, Android SDK platform 36, minSdk 26 (Android 8.0).

## Modules

| Module | Type | Responsibility |
|---|---|---|
| `icon-engine` | Pure Kotlin/JVM | The renderer. Works on a float RGBA `Raster`, no Android classes, fully unit-testable |
| `core` | Pure Kotlin/JVM | Shared models: `AppEntry`, `ImageFormat` |
| `icon-processing` | Android library | PackageManager icon loading (adaptive and legacy), Bitmap/Raster conversion, memory and disk cache, PNG/WebP export, icon-pack project writer |
| `data` | Android library | Launchable-app query, DataStore settings and applied set |
| `ui` | Android library, Compose | Theme, in-app glass surfaces, gallery, comparison panel, settings sheet, ViewModel |
| `app` | Application | Manifest, `Application`, `MainActivity`, resources |

## How the glass is made

Every step runs inside a rounded-rectangle distance field, so it is resolution independent and the same code produces the preview, the cache and the exports.

1. Load the icon. Adaptive icons are drawn background plus foreground on the full 108 dp canvas and the visible 72 dp window is kept, so the original shape and colours are preserved and the system mask is not applied. Legacy icons with transparency are fitted at 70 percent onto a tinted glass plate.
2. Refraction: near the edge, each colour channel is sampled from slightly further inside along the edge normal, with a small per-channel difference for dispersion. The centre is untouched, which keeps the logo sharp.
3. Frost: a three-pass box blur approximating a Gaussian is blended in toward the rim only.
4. Transparency: the plate alpha drops toward the edge and stays high in the middle so the logo keeps contrast.
5. Light: a thin specular rim on the side facing the light, a weaker bounce rim opposite, an inner glow, an inner shadow on the far side, a soft gloss ellipse, and a fine inner stroke.
6. Output is premultiplied float RGBA, converted to a straight-alpha Bitmap at the end.

Geometry (distance, normals, coverage) is cached per size and corner radius, and renders are limited to two at a time on `Dispatchers.Default`. Bitmaps are cached in an `LruCache` and exports are also cached on disk (64 MB budget, oldest removed first). Live-preview renders stay in memory only.

Settings: glass intensity, transparency, refraction, highlight, blur, light direction (0 to 360 degrees, 315 is top-left) and corner radius. Changing any of them re-renders visible icons immediately and saves after 400 ms of inactivity.

## What "Apply" means

Android does not let an ordinary app change icons in another launcher. "Apply" marks icons as glass inside this app (shown with a dot) and makes them the default export set. Nothing on the home screen changes until a launcher loads an icon pack built from the export. The app says this on screen and never claims otherwise.

## Launcher compatibility

Two export routes are implemented.

**Image export.** PNG, or WebP (lossless on Android 11 and later), written into a ZIP at 256 px with transparency. Works with anything that accepts custom icons.

**Icon pack export.** Android loads icon packs only from an installed APK whose resources are compiled in. Generating and signing an APK on the phone needs aapt2 and apksigner, which were not feasible here, so the export is an Android Studio project ZIP that builds into the pack with one command. It contains:

- `appfilter.xml` in `res/xml` and in `assets`, mapping each app's launcher component to its glass drawable
- `drawable.xml` for launchers that show an icon picker
- a manifest declaring the intent actions launchers use to discover packs: `org.adw.launcher.THEMES`, `com.novalauncher.THEME`, `com.anddoes.launcher.THEME`, `com.fede.launcher.THEME_ICONPACK`, `com.gau.go.launcherex.theme`
- a README with the build steps

Nova, Lawnchair, Niagara and similar launchers read this format. Stock Pixel, One UI and other launchers that do not support third-party packs will ignore it.

**Nothing Launcher.** Public sources say it supports third-party icon packs from the Play Store, selected under Wallpaper and Styles, Icon Pack, and that Nothing's own monochrome pack is a separate system feature on Phone (2). One community report describes some icons from a third-party pack not applying correctly on an older Nothing OS 2.x build. I found no source confirming the exact behaviour on Nothing OS 4.0 (Android 16) or with a locally built pack, so support here is expected but unverified. Test with the exported pack before relying on it.

## Deviations from the brief

- Gradle/AGP/Compose versions are pinned to a known-compatible set (AGP 8.13.0, Gradle 8.13, Kotlin 2.2.20, Compose BOM 2025.09.00, compileSdk 36). Newer releases exist (the Compose docs now reference BOM 2026.09.00, and Compose 1.12 requires AGP 9 and compileSdk 37), but I could not verify their exact coordinates offline. Bump `gradle/libs.versions.toml` when ready.
- Rendering is CPU-based. RenderEffect and AGSL were not used, because I could not run a shader to check it, and a shader that fails to compile crashes at runtime. The CPU path works on every Android version and every GPU and is what the exports use.
- DataStore is used for settings. Room and Coil were not needed.
- Themed (monochrome) icons from Android 13 are not read. Apps without a launcher activity do not appear.

## Tests

- `icon-engine`: valid premultiplied output, transparent corners, logo centre stays opaque and bright, visible edge effect, light direction moves the highlight, highlight and corner-radius parameters, intensity 0 reproduces the source, legacy glyph plate, determinism, parameter clamping and fingerprint, ARGB round trip, extreme settings, tiny sizes.
- `icon-processing`: valid resource names, `appfilter.xml` contents and escaping, manifest actions, ZIP layout and bytes, package-id fallback, empty-pack rejection.

Run with `gradle :icon-engine:test :icon-processing:testDebugUnitTest`.

## Phases

1. Project and engine: written, uncompiled.
2. Rendering pipeline: written and algorithm validated in Python.
3. Gallery and live preview: written, uncompiled.
4. Image and icon-pack export: written, uncompiled.
5. Settings, caching, performance work: written, uncompiled.
6. Device testing: not done.
