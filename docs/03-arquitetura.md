# 03 — Architecture: Art in Frame

**Version:** 1.0 · **Date:** 2026-12-22 · **Status:** awaiting user approval (Stage 3 exit criteria)
**Input:** `docs/01-requisitos.md` v1.6 · `docs/02-ux-ui.md` v1.53 (approved with a *temporary* flag) · Skill: `sdlc-arquitetura`

---

## 1. Platform

Single platform: **Android TV / Google TV** (RNF-05, API 21+). There is no second platform → the tools matrix (§6) is single and the API contract (§5 + `docs/contrato-api.md`) is single.

## 2. Stack (decision + rationale + alternative)

| Layer | Choice | Version | Source |
|---|---|---|---|
| Language | Kotlin | **2.5.0** | kotlinlang.org/docs/releases (official, 2026-12-02) |
| UI | Jetpack Compose (`compose.ui` / `compose.foundation` / `compose.runtime`) | **1.13.1** | developer.android.com/jetpack/androidx/versions (official, 2026-12-16) |
| TV UI | `androidx.tv:tv-material` · `androidx.tv:tv-foundation` | **1.1.0** · **1.0.0** | developer.android.com/jetpack/androidx/releases/tv (official, 2026-05-06) |
| Images | Coil 3 (`coil-compose`, `coil-core`) — `AsyncImage` + `DiskCache.Builder.maxSizeBytes` | 3.x (pin in lockfile stage 4; **not verified** in this session) | coil-kt.github.io via Context7 |
| Preferences | DataStore Preferences | **1.3.0** | developer.android.com/jetpack/androidx/versions (official) |
| Build | Gradle Kotlin DSL + Android Gradle Plugin | **pin in lockfile in Stage 4** (**not verified** in this session) | — |
| JDK | OpenJDK (toolchain) | **pin in lockfile in Stage 4** (**not verified** in this session) | — |

**Rationale:** the platform's official profile (`sdlc-arquitetura` skill): Compose for TV with `tv-material` gives first-class D-pad focus (Surface/cards/chips/switch with indication), and Compose covers dream and settings screens with a single UI language. Coil 3 solves decode with downsample (RNF-02) and disk cache with a byte limit (RNF-09) without a custom network layer. DataStore persists preferences without SQLite (simplicity: RNF with no database requirement).

**Alternative considered:** **Views + Leanback** (`androidx.leanback` 1.2.0 stable, official) — would only make sense in an existing app already using it; manual focus/indication and two UI languages (Views dream + Compose settings) increase the error surface. **Rejected.** KMP/Flutter: no mobile app to reuse; focus/D-pad require extra care. **Rejected.**

**Recorded risks (verify in Stage 4):**
- **minSdk 21 (RNF-05) vs AndroidX:** the current AndroidX standard is minSdk 24 for new releases (official note); already-released artifacts may support less. `tv-material` 1.1.0 / Compose 1.13.1 on API 21: **to verify** in Stage 4. Documented fallback: if any library requires a higher minSdk, record the deviation in RNF-05 with the user **before** raising the minSdk.
- **`DreamService` + ComposeView:** hosting Compose in the dream window is a supported pattern, but behavior on old TVs (API 21–23) is **to verify** in Stage 4.
- AGP/Gradle/JDK/Coil/OWASP versions: pin in the lockfile in Stage 4 (marked "not verified" above).

## 3. Architecture (the simplest one that meets the RNFs)

**Single module** `app` (Gradle), with internal layers and unidirectional dependency:

```
ui (Compose: home, hub, submenus, components) ─┐
dream (DreamService + DreamScreen) ─────────────┼─→ domain (pure Kotlin) ←─ data (repo/cache/preferences)
```

- **`domain`** (no Android imports): `SlideshowController` (timers: 2-min rotation, 30-min pixel shift, 60-min dimming; 1.5 s crossfade), `SelectionPolicy` (artwork type filter + random), `RenderSpec` (frame, passe-partout, fill, preset, resolution ceiling), caption (20 s — R60-12; timer in `SlideshowController`, `CaptionTimer` not built — F4 deviation). JVM-pure testable.
- **`data`**: `CatalogRepository` (static JSON from the CDN with a copy embedded in the APK as fallback), `ImageRepository` (Coil: downsample to the display ceiling, LRU disk cache), `SettingsRepository` (DataStore).
- **`dream`**: `ArtDreamService` (RF-01) hosts `DreamScreen` (Compose); exits on any key (native behavior; RN-06).
- **`ui`**: `HomeScreen` (RF-16), hub + 4 submenus (RF-14/15), components with tokens from `docs/02-ux-ui.md` §5.
- **`curation/`** (offline Python script, **not** part of the APK): pre-curation → `catalog.json` on the CDN; source adapters: Rijksmuseum API (active), The Met API (**discontinued — HTTP 410**, recorded in Stage 2 round 18), Art Institute of Chicago (empty API in round 18) → manual curation of PD/CC0 files (Wikimedia Commons and direct collections). Third-party API keys only in the curation CI (RNF-06), never in the repository.

No microservices, queues or additional cache: the only cache is Coil's disk (justified by RF-10/RNF-09). MVVM + unidirectional flow (ViewModel → StateFlow → Compose), per the profile.

## 4. Data model

Entities (no database — JSON at runtime + preferences):

| Entity | Fields | Notes |
|---|---|---|
| `Artwork` | `id`, `title`, `artist`, `year`, `museum`, `period` (enum: RENASCIMENTO · BARROCO · ROMANTISMO · MODERNISMO), `license` (PD/CC0 + credit), `aspectRatio` (float), `images` {`720`, `1080`, `2160`} (URLs), `source` | RN-02/RN-04: landscape 1.3–2.1 and PD/CC0 only; validated in curation and revalidated at parse |
| `Catalog` | `schemaVersion`, `generatedAt`, `artworks[]` | Single document; no pagination (curated limited size) |
| `Settings` | `frameStyle`, `preset`, `fillMode`, `matteEnabled`, `matteWidth`, `resolution`, `captionVisible`, `captionTimerSec`, `dimEnabled`, `workType`, `language` | DataStore; RF-14 v1.5 rule: `matteEnabled` ignored when `fillMode = CROP` |
| `CacheEntry` | image bytes + access metadata (LRU) | Only image bytes; **no personal data** (RNF-07) |

**Personal data retention:** no collection (RNF-07 / §7 LGPD of the requirements). Cache = public images; preferences = on the device; no telemetry.

**Indexes/relations:** n/a (in-memory list from the JSON; lookup by `id` in a map).

## 5. API contract

The app **exposes no HTTP API** (pure client) → **OpenAPI: n/a** (reason: there is no server in the product). The product contract is the **catalog JSON** + image URLs + curation adapters, defined in **`docs/contrato-api.md`** (schema, example, `schemaVersion` versioning, error/fallback semantics, pagination n/a).

## 6. Tools and commands matrix

| Item | Tool | Version | Exact command |
|---|---|---|---|
| Runtime and package manager | OpenJDK (Gradle toolchain) + Gradle Kotlin DSL wrapper | pin lockfile stage 4 (not verified) | `./gradlew build` |
| Lint and formatting | Android Lint + ktlint | pin lockfile stage 4 (not verified) | `./gradlew lint` and `./gradlew ktlintCheck` |
| Unit tests | JUnit 4 + kotlinx-coroutines-test | pin lockfile stage 4 (not verified) | `./gradlew test` |
| Component tests (UI) | compose-ui-test on Android TV emulator | 1.13.1 (with Compose) | `./gradlew connectedAndroidTest` |
| Integration tests (API and database) | JUnit + JSON fixtures (`src/test/resources`); database: **n/a** (no database — DataStore preferences and schema-less LRU cache) | pin lockfile stage 4 | `./gradlew test` |
| End-to-end tests | connectedAndroidTest on the TV emulator (dream smoke + D-pad navigation) | 1.13.1 | `./gradlew connectedAndroidTest` |
| Coverage (with target) | JaCoCo — target **≥70%** in `domain`+`data`; UI measured by E2E smoke | default AGP plugin (pin stage 4) | `./gradlew jacocoTestReport` |
| Test data and test database | Fixtures: `catalog-sample.json` + fake images in `src/test/resources`; test database **n/a** (reason: no database) | — | — |
| Build | Gradle — AAB for distribution (TV-G1), APK for sideload | pin lockfile stage 4 | `./gradlew bundleRelease` / `./gradlew assembleDebug` |
| Dependency audit | OWASP Dependency-Check | pin lockfile stage 4 (not verified) | `./gradlew dependencyCheckAnalyze` |
| Migrations | **n/a** — reason: no database; preferences via DataStore 1.3.0 and schema-less LRU cache need no migration | — | — |

## 7. Threat model (STRIDE)

| Threat | Asset / boundary | Mitigation |
|---|---|---|
| **S**poofing | Catalog CDN ↔ app | HTTPS only; schema validation at parse; fallback to embedded copy (RF-10) |
| **T**ampering | Signed APK; disk cache | Release signing in CI (Stage 8); schema + size limit at decode; LRU evict |
| **R**epudiation | n/a | No telemetry/server (RNF-07); nothing to repudiate in the client |
| **I**nformation disclosure | Build secrets (release key; Rijksmuseum key in the curation CI); cache | Secrets only in the CI secret manager, never in the repo (RNF-06); cache only public image bytes; minimal permission `INTERNET` |
| **D**enial of service | CDN unavailable; museum API down | 3 fallback layers (RF-10/RNF-03): Starter Pack → cache → silent transition |
| **E**levation of privilege | App process | Android sandbox; no root; only `INTERNET` + dream/leanback launcher intent |

## 8. RF → component → slice; RNF → decision

| RF | Component | Slice (stage) |
|---|---|---|
| RF-01 | `dream/ArtDreamService` + manifest | F1 (4) |
| RF-02 | `domain/SlideshowController` + `ui`/`dream` crossfade | F3 (4) |
| RF-03 | `data/CatalogRepository` + RN-04 validation | F2 (4) |
| RF-04 | `domain/CaptionTimer` + caption (ui/dream) | F6 (5) |
| RF-05 | `domain/RenderSpec` + `ui` FrameRenderer (5 styles) | F4 (5) |
| RF-06 | `RenderSpec` matte + passe-partout row | F4/F5 (5) |
| RF-07 | `RenderSpec` fillMode + smart crop | F4 (5) |
| RF-08 | `RenderSpec` preset + `ColorMatrixColorFilter` | F4 (5) |
| RF-09 | `RenderSpec` resolution + `ImageRepository` downsample | F6 (4) |
| RF-10 | `ImageRepository` fallback + embedded `CatalogRepository` | F2 (4) |
| RF-11 | Starter Pack in `assets/` | F2 (4) |
| RF-12 | `SlideshowController` pixel shift | F3 (4) |
| RF-13 | `SlideshowController` dim + scrim | F3 (4) |
| RF-14 | `ui/settings` hub + submenus | F5 (5) |
| RF-15 | `ui` i18n (3 locales) | F5 (5) |
| RF-16 | `ui/home` | F5 (5) |

| RNF | Decision that meets it |
|---|---|
| RNF-01 | Coil with memory+disk; embedded starter pack; synchronous downsample decode to the ceiling |
| RNF-02 | Downsample in Coil to the display ceiling; never decode above 2160p |
| RNF-03 | 3 fallback layers (§3); no error screen (RN-07) |
| RNF-04 | `SlideshowController` dim: 2–3 min ramp up to ~50% |
| RNF-05 | minSdk 21 + library verification in Stage 4 (§2 risk) |
| RNF-06 | Secrets only in CI (§7); minimal manifest |
| RNF-07 | Zero collection; single permission `INTERNET` |
| RNF-08 | Tokens/typography from `docs/02-ux-ui.md` §5; D-pad focus via tv-material |
| RNF-09 | Coil `DiskCache.maxSizeBytes` 150–500 MB configurable; I/O on coroutines |
| RNF-10 | 1.5 s crossfade in `SlideshowController` (no white flash) |
| RNF-11 | Strings in `res/values*` (3 locales); lint without hardcoded |

## 9. Implementation slices (order)

1. **F1** — project skeleton + manifest (dream service, `CATEGORY_LEANBACK_LAUNCHER`) + smoke on TV emulator (RF-01).
2. **F2** — catalog schema + `CatalogRepository` + Coil LRU cache + Starter Pack + fallback flow (RF-03/10/11).
3. **F3** — `SlideshowController`: 2/30/60 min timers, 1.5 s crossfade, pixel shift, dim (RF-02/12/13) + unit tests.
4. **F4** — `RenderSpec` + frame/passe-partout/fill/preset rendering (RF-05…08).
5. **F5** — home + hub + submenus + i18n + D-pad focus (RF-14/15/16).
6. **F6** — caption (20 s timer — R60-12, plaque, hide) + adaptive resolution/downsample (RF-04/09).

Stage 4 = F1, F2, F3 (+ F6 resolution logic). Stage 5 = F4, F5 (+ F6 UI).

---

*Stage 3 of the SDLC pipeline, v1.0. Output: this document + `docs/contrato-api.md` + `docs/adr/`. Awaiting user approval.*
