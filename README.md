<div align="center">

<img src="icon.png" alt="Art in Frame app icon" width="120" />

# Art in Frame

Open-source **Android TV screensaver** that turns your TV into a digital art
gallery: public-domain paintings rendered inside realistic digital frames,
with museum-style captions, smooth crossfades and D-pad navigation.

[![Release](https://img.shields.io/github/v/release/brutal-dev/art-in-frame?label=release&color=D4AF37)](https://github.com/brutal-dev/art-in-frame/releases/tag/v1.0.0)
[![License: MIT](https://img.shields.io/badge/license-MIT-yellow)](LICENSE)
[![Min API](https://img.shields.io/badge/minAPI-24%2B-brightgreen)](https://developer.android.com/about/dashboards)
[![Platform](https://img.shields.io/badge/platform-Android%20TV-3DDC84)](https://developer.android.com/tv)
[![Language](https://img.shields.io/badge/language-Kotlin-blue)](https://kotlinlang.org)
[![Privacy](https://img.shields.io/badge/privacy-zero%20personal%20data-brightgreen)](#what-the-app-offers)

[Português (BR)](README.pt-BR.md) · [Release 1.0.0](https://github.com/brutal-dev/art-in-frame/releases/tag/v1.0.0) · [Credits](NOTICE.md) · [Contributing](CONTRIBUTING.md)

</div>

---

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/home.png" alt="Home screen" width="100%" /><br /><em>Home — identity, dynamic summary, stacked previews and CTAs</em></td>
    <td align="center"><img src="docs/screenshots/screensaver.png" alt="Screensaver (dream)" width="100%" /><br /><em>Screensaver — baroque gold frame, passe-partout and museum plaque caption</em></td>
  </tr>
</table>

---

## What the app offers

| Area | What you get |
| --- | --- |
| **Digital frames** | 5 styles (No frame, Black, Oak, Walnut, Baroque gold) with photographic / 3D-baked materials, textured passe-partout (width levels, on/off) and a gallery-wall vignette where the artwork doesn't cover. |
| **Frame adaptation** | The framed set follows the painting's aspect ratio (letterbox in absolute black) instead of the screen's. |
| **Slideshow** | 50 curated public-domain works (strict landscape 1.3–2.1), rotating every 2 minutes with ~1.5 s crossfade, periodic pixel-shift and gradual dimming after inactivity. |
| **Museum plaque caption** | Brushed-steel plaque with the full line `title · artist · year · museum`, visible ~20 s per work, fade in/out, hideable. |
| **Color presets** | Original, Matte screen, Warm light, High contrast (color matrix + linen overlay). |
| **Resolution** | Auto (TV native, up to 4K), 720p, 1080p, 2160p. |
| **Languages** | pt-BR, English and Español (system + manual selection). |
| **TV-first UX** | D-pad navigation everywhere, visible focus rings, settings hub with 4 submenus (Frame, Screen, Artwork, System), home with stacked frame previews and full screensaver preview. |
| **Offline-first (fallback)** | The screensaver runs with **no internet**: the 50-work catalog and all images ship inside the APK (`res:` assets); if a remote catalog is ever configured, fetch failure falls back to the embedded copy (RN-07); zero runtime network calls by default. |
| **Privacy by design** | Zero personal data; minimal permissions; catalog bundled in the APK (no remote fetch by default). |

---

## Install on your Android TV

The app is not on the Play Store — sideload it. The easiest cable-free path is
**LocalSend** (open-source local file sharing over your Wi-Fi/LAN, no internet):

1. Install **LocalSend** on the TV/box (its Android APK lives on
   [localsend.org](https://localsend.org); if the TV has no file picker yet,
   bootstrap it once via the USB path below).
2. On the PC/phone that downloaded `app-release.apk` from
   [Release v1.0.0](https://github.com/brutal-dev/art-in-frame/releases/tag/v1.0.0),
   open LocalSend and send the file to the TV.
3. On the TV, open the received `app-release.apk` (file manager or the
   download notification) and allow "install unknown apps" for it.
4. Enable it as the system screensaver: **Settings → Screensaver (Dreams) →
   Art in Frame**. The home shows "Screensaver active" once selected.

Alternative paths: **USB pendrive** (copy the APK, open with the TV's file
manager) or **adb over the local network** (`adb connect <tv-ip>:5555`, then
`adb install -r app-release.apk`).

## Troubleshooting

- **The screensaver does not start after idle:** before suspecting the app, check
  two device states — (1) `settings get global stay_on_while_plugged_in` must be
  `0` (with `1` the screen never sleeps and the dream is never summoned);
  (2) no screen-bright wakelock is held (`dumpsys power`): the system's
  `UndimDetectorWakeLock` can leak after an interrupted dream and block later
  triggers — reboot the box to clear it.

## Requirements

- JDK 17+
- Android SDK (compileSdk 37)
- Android TV device or emulator (API 24+)

## Build & run

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Then enable it as the system screensaver: **Settings → Screensaver (Dreams) →
Art in Frame**. The home shows "Screensaver active" once the app is selected.

## Tests

```bash
./gradlew testDebugUnitTest          # unit tests + JaCoCo coverage (domain/data >= 70%)
./gradlew connectedDebugAndroidTest  # component tests on a TV device/emulator
./gradlew lint ktlintCheck           # lint + ktlint
```

## Project layout

| Path | Contents |
| --- | --- |
| `app/` | The Android app (Jetpack Compose for TV + `DreamService` screensaver) |
| `docs/` | Requirements, UX/UI spec, architecture, audits and status |
| `docs/screenshots/` | Home and screensaver captures used here |
| `icon.png` | Current app icon (generated by `docs/assets/gen_icon.py`) |

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Commits follow
[Conventional Commits](https://www.conventionalcommits.org).

## License & credits

MIT — see [LICENSE](LICENSE). Third-party assets and fonts (OFL, Iconoir ISC,
CC0/public-domain) are credited in [NOTICE.md](NOTICE.md).

Developed by [@brutal-dev](https://github.com/brutal-dev).