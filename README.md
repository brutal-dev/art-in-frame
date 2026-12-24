# Art in Frame

> [Português (BR)](README.pt-BR.md)

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Min API](https://img.shields.io/badge/minAPI-24%2B-brightgreen.svg)](https://developer.android.com/about/dashboards)
[![Platform](https://img.shields.io/badge/Platform-Android%20TV-3DDC84.svg)](https://developer.android.com/tv)
[![Language](https://img.shields.io/badge/Language-Kotlin-blue.svg)](https://kotlinlang.org)

Open-source **Android TV screensaver** that turns your TV into a digital art gallery:
public-domain paintings rendered inside realistic digital frames, with museum-style
captions, smooth crossfades and D-pad navigation.

## Features

- **Digital frames** — 5 styles (No frame, Black, Oak, Walnut, Baroque gold) plus a
  textured passe-partout (matte).
- **Screensaver slideshow** — artworks rotate every 2 minutes with a ~1.5 s crossfade,
  periodic pixel-shift and gradual dimming after inactivity.
- **Multilingual UI** — pt-BR, English and Español.
- **TV-first UX** — D-pad navigation, focus rings, a settings hub and submenus.
- **Privacy by design** — zero personal data; minimal permissions (network only for
  fetching artworks/metadata).

## Requirements

- JDK 17+
- Android SDK (compileSdk 37)
- Android TV device or emulator (API 24+)

## Build & run

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Then enable it as the system screensaver: **Settings → Screensaver (Dreams) → Art in Frame**.

## Tests

```bash
./gradlew testDebugUnitTest          # unit tests + JaCoCo coverage (domain/data >= 70%)
./gradlew connectedDebugAndroidTest  # component tests on a TV emulator
./gradlew lint
```

## Project layout

- `app/` — the Android app (Jetpack Compose for TV + `DreamService` screensaver)
- `docs/` — requirements, UX/UI spec, architecture and status

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Commits follow
[Conventional Commits](https://www.conventionalcommits.org).

## License & credits

MIT — see [LICENSE](LICENSE). Third-party assets and fonts (OFL, Iconoir ISC,
CC0/public-domain) are credited in [NOTICE.md](NOTICE.md).

Developed by [@brutal-dev](https://github.com/brutal-dev).