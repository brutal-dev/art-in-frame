# 01 — Requirements: Art in Frame

**Version:** 1.10 · **Date:** 2026-12-29 · **Status:** ✅ Approved by the user up to **v1.8** (revisions v1.9–v1.10 **pending approval** — rounds 91–92)
**Revision:** v1.1 fixes the interface language — covers **pt-BR, English and Spanish** (previously it said "English only"). **v1.2 (2026-12-22, user request in Stage 2):** RF-04 rewritten (discrete museum-label-style caption, without covering the artwork); RF-14 adjusted (settings accessed via the home screen); new **RF-16 — Home screen (entry hub)**. **v1.3 (2026-12-22, user request in round 30):** RF-14 extended with an **artwork type selector** (single selection; default "All (random)"; main periods: Renaissance, Baroque, Romanticism and 19th-century Landscape). **v1.4 (2026-12-22, round 32):** RF-14 — **Modernism** period added to the artwork type list; **visible back control** required in hub and submenus (bottom-left button). **v1.5 (2026-12-22, round 34, audit):** RF-14 — "19th-century Landscape" **removed** from the period list (non-parallel taxonomy: subject/century mixed with movements; decided by the user in the §10 audit); **dependency rule**: with fill mode = "Fill screen (crop)", the passe-partout row is **disabled**. **v1.6 (2026-12-22, round 53, user request):** RF-14 — **"About"** row in the System theme with **development credits** ("Developed by @brutal-dev"). **v1.7 (2026-12-23, Stage 4):** RNF-05 — minimum API **21 → 24** (deviations approved by the user: `tv-material` 1.1.0 requires minSdk 23; `coil-compose-android` 3.7.0 requires minSdk 24; ADR-0005 revised). **v1.8 (2026-12-25, F5 bug):** RF-14 — artwork type period with no works in the current collection: chip disabled + effective filter falls back to "All (random)" (never an empty opening; direction approved by the user). **v1.9 (2026-12-29, round 91, user request):** RF-04 — caption timer 10 → **20 s** per artwork (the code already ran at 20 s since R60-12; config labels and docs aligned in this round). **v1.10 (2026-12-29, round 92, user request):** new **RF-17 — Adapt frame to artwork**: opt-in switch in the Artwork submenu; the framed set (band + passe-partout + artwork) now follows the artwork's aspect ratio, centered on the screen, with the leftover space in **absolute black**; "Fill" disabled in adapted mode (RF-14 v1.5 pattern); passe-partout keeps the configured level; user interface decisions (interview 2026-12-29).

---

## 1. Overview

**Art in Frame** is an open-source screensaver (daydream) app for **Android TV and Google TV**, designed to turn the television into a physical art gallery canvas: landscape-mode paintings from public-domain collections of the world's greatest museums, digitally framed with passe-partout and processed with physical texture and color calibration ("canvas effect").

- **Platform:** Android TV / Google TV (API 21+)
- **Core feature:** native screensaver via `DreamService`
- **Model:** **open source, 100% free** — no in-app purchases, no ads, no tracking. *The freemium/paid model was removed from scope by user decision (2026-12-22).*
- **Language:** multilingual interface in **pt-BR, English and Spanish** — default: follows the TV system language if supported (fallback: English), with manual selection in settings
- **Navigation:** remote-control D-Pad (Leanback UI or Jetpack Compose for TV — decision in Stage 3)

## 2. Users and Context

| Profile | Description |
|---|---|
| Viewers / TV owners | People with Android TV or Google TV who want a screensaver with a physical art gallery look |
| Open-source community | Users who install via APK/sideload, audit the code and contribute to the project |

**Usage context:** the TV is idle; the app runs as the system screensaver, displaying framed artworks in rotation. Any remote-control button ends the screensaver; the settings screen is accessed by opening the app from the launcher.

## 3. Scope

### 3.1 In scope (MVP)

1. Native screensaver via `DreamService`, selectable in the system screensaver settings.
2. Display of curated horizontal artworks (aspect ratio 1.3:1–2.1:1) from public-domain collections (Art Institute of Chicago, The Met, Rijksmuseum).
3. Artwork rotation every 2 minutes with smooth crossfade.
4. Discrete info card (title, artist, year, museum) with timer and permanent-hide option.
5. 5 digital frame styles + adjustable passe-partout + fill modes (smart crop / fit without cuts).
6. 4 color presets / canvas effect (Original, Matte Screen, Warm Light, High Contrast).
7. Adaptive resolution: 720p, 1080p, 2160p and Automatic (TV native, 4K ceiling).
8. Offline resilience with 3-layer fallback (embedded Starter Pack → LRU disk cache → decision flow without internet).
9. Burn-in protection: pixel shifting (30 min), smooth transitions, gradual dimming (60 min, configurable).
10. Home screen (hub) and settings screen navigable by D-Pad, with preference persistence.
11. Multilingual interface (pt-BR, English, Spanish): system language detection + manual selection in settings; fallback to English.

### 3.2 Out of scope (MVP)

| Item | Reason |
|---|---|
| In-app purchases, freemium, premium frames/curations/presets, any monetization | User decision (2026-12-22): open-source app, everything free |
| Languages beyond pt-BR, English and Spanish (e.g.: French, German) | Language scope fixed at 3 (user decision, 2026-12-22) |
| User accounts, cloud sync, artwork upload by the user | Does not exist in the MVP |
| Vertical or square artworks | Curation strictly landscape |
| Ads, analytics, telemetry | Open-source app without tracking |
| Interactivity during the screensaver (beyond ending it with a button) | Native `DreamService` behavior |
| Other platforms (mobile, desktop, iOS) | Android TV focus |
| Gradual dimming with its own "time until dim" timer longer than 60 min | Fixed at 60 min (on/off configurable) |

## 4. Functional Requirements (RF)

> Format: ID · description · priority (**Mandatory** / **Important** / **Desirable**) · acceptance criteria in Given / When / Then format.

### RF-01 — Native screensaver via `DreamService` · Mandatory
The app must expose a `DreamService` selectable as the system screensaver on supported Android TV / Google TV platforms.

- **Given** the app installed, **when** the user accesses the system screensaver/daydream settings, **then** "Art in Frame" appears in the list and can be selected.
- **Given** "Art in Frame" selected as the screensaver, **when** the TV becomes idle (system rules), **then** the screensaver starts displaying a framed artwork.
- **Given** the screensaver active, **when** the user presses any remote-control button, **then** the screensaver is ended and the system returns to the previous screen; the app stays active until the next interaction.

### RF-02 — Artwork rotation every 2 minutes · Mandatory
With the screensaver active, the app must transition to the next artwork every 2 minutes of continuous display, using a smooth crossfade (fade-out/fade-in), without white-light flashes.

- **Given** the screensaver displaying an artwork, **when** 2 minutes of continuous display elapse, **then** the next artwork is displayed via crossfade, without an intermediate white-light frame.
- **Given** the network unavailable or failing/timing out, **when** the 2-minute transition occurs, **then** the next artwork comes from the local cache or the Starter Pack, without interrupting the slideshow or the frame.
- **Given** the app just started as screensaver, **when** the first artwork is loaded, **then** the slideshow starts normally (the 2-minute timer counts from the artwork display).

### RF-03 — Curation strictly landscape from public-domain collections · Mandatory
The app must display only horizontal artworks (width > height, aspect ratio between 1.3:1 and 2.1:1) coming from public-domain collections (Art Institute of Chicago, The Met, Rijksmuseum).

- **Given** the artwork catalog, **when** an artwork has an aspect ratio outside the 1.3–2.1 range or is vertical/square, **then** it is excluded from the slideshow.
- **Given** a displayed artwork, **when** its metadata is queried, **then** it includes a declared source as public domain/CC0 of the origin collection.
- **Given** the catalog, **when** the image resolution is chosen, **then** only resolutions available in the origin collection up to the configured ceiling are requested.

### RF-04 — Discrete artwork caption (museum-label style) · Important
The app must display a discrete caption with the artwork's title, artist, year and museum, **without covering the painting**: in framed modes, the caption is a single line positioned over the frame band; in "No frame" mode, it uses a translucent band over the artwork. With a timer to disappear and a permanent-hide option in settings.

- **Given** the caption enabled (default) and a framed mode, **when** an artwork is displayed, **then** title, artist, year and museum appear in a single line over the frame band, without covering the painting area.
- **Given** the "No frame" mode, **when** an artwork is displayed, **then** the caption uses a translucent band over the artwork (opacity ≤ 0.6), keeping the painting readable behind.
- **Given** the caption visible, **when** the default 20 s per-artwork timer elapses (Q2; R60-12/v1.9), **then** the caption disappears until the next artwork.
- **Given** the "hide permanently" option active in settings, **when** any artwork is displayed, **then** the caption is not shown.
- **Given** the gradual dimming state (RF-13), **when** the caption is displayed, **then** it keeps contrast ≥ 4.5:1 with its effective background.

> Note: metadata values (title, artist, year, museum) are those provided by the collection source; only interface labels are localized (RF-15).

### RF-05 — Digital frames (5 styles) · Mandatory
The app must offer 5 frame styles overlaid on the image (9-patch `.9.png` or transparent WebP with inner shading): No Frame, Minimalist Black, Light Wood, Dark Wood and Classic Gold.

- **Given** the settings screen, **when** the user selects a frame style, **then** the selection is persisted and applied to the screensaver (preview visible on the settings screen).
- **Given** a selected frame, **when** an artwork is displayed, **then** the frame is rendered over the image with inner shading, without distorting the artwork's aspect ratio.
- **Given** the "No Frame" style, **when** an artwork is displayed, **then** the image fills the display area without a frame (combines with RF-07).

### RF-06 — Passe-partout (inner mat) · Important
The app must offer a passe-partout option (textured beige/off-white mat) with adjustable width, giving a museum look and avoiding cuts on artworks with smaller proportions.

- **Given** the passe-partout option enabled, **when** an artwork is displayed, **then** a textured beige/off-white mat appears between the image and the frame.
- **Given** the passe-partout enabled, **when** the user adjusts the width on the settings screen, **then** the mat is updated and persisted.
- **Given** the passe-partout disabled, **when** an artwork is displayed, **then** there is no inner mat (frame only, if selected).

### RF-07 — Screen fill modes · Mandatory
The app must offer two fill modes: **Fill Screen (smart crop)** and **Fit with Passe-partout (no cuts)**.

- **Given** the "Fill Screen" mode, **when** an artwork with a different aspect ratio than the screen is displayed, **then** the image is smartly cropped (centering the composition focus) to fill the screen, without black bars.
- **Given** the "Fit with Passe-partout" mode, **when** an artwork is displayed, **then** the artwork appears whole, without cuts, with the passe-partout mat filling the excess space.

### RF-08 — Color presets and canvas effect · Important
The app must offer 4 presets applied in real time via `ColorMatrixColorFilter` + subtle texture overlay: **Original (Museum)**, **Matte Screen (Canvas)**, **Warm Light / Night Mode** and **High Contrast / Gallery**.

- **Given** the settings screen, **when** the user selects a preset, **then** the selection is persisted and applied to the screensaver.
- **Given** the "Matte Screen" preset, **when** applied, **then** contrast is softened, the brightness peak slightly reduced, the tone slightly warmed (~5000K) and a micro linen/fabric texture is overlaid on the image.
- **Given** the "Warm Light / Night Mode" preset, **when** applied, **then** blue light and brightness are markedly reduced for dark environments.
- **Given** the "High Contrast / Gallery" preset, **when** applied, **then** saturation and sharpness are optimized for very lit rooms.
- **Given** the "Original" preset, **when** applied, **then** the image is displayed with maximum fidelity to the collection's official photo (no color filter nor texture).

### RF-09 — Adaptive resolution · Important
The app must offer resolution modes: HD (720p), Full HD (1080p), 4K (2160p) and **Automatic** (default), where Automatic uses the display's native resolution with a 2160p ceiling, without network bandwidth measurement.

- **Given** the "Automatic" mode, **when** the screensaver starts on a 4K TV, **then** artworks are requested/displayed at up to 2160p; on a 1080p TV, up to 1080p; on a 720p TV, up to 720p.
- **Given** the user forces 720p, **when** the screensaver runs, **then** only resolutions up to 720p are requested (data/bandwidth savings).
- **Given** the collection does not provide the requested resolution, **when** the download occurs, **then** the largest available resolution below the ceiling is used, without a visible error to the user.

### RF-10 — 3-layer offline fallback · Mandatory
The app must never display a black screen or connection error. The decision flow without internet is: (1) embedded Starter Pack, (2) local LRU disk cache (150–500 MB), (3) silent transition to locally available artworks without interrupting the slideshow or the frame.

- **Given** the internet unavailable (or a request timing out/failing), **when** the slideshow needs an artwork, **then** the app transitions to artworks from the local cache or the Starter Pack, keeping frame and transitions.
- **Given** an artwork already downloaded in a previous session and present in the LRU cache, **when** it is selected, **then** it is served from the cache without network access.
- **Given** the cache exceeding the configured limit (150–500 MB), **when** new artworks are downloaded, **then** the least recently used artworks are removed (LRU policy).

### RF-11 — Embedded Starter Pack · Mandatory
The APK must include 5 to 8 public-domain masterpieces in optimized WebP (in `res/drawable-nodpi/` or `assets/`), usable even on first install without internet.

- **Given** first install without internet, **when** the screensaver starts, **then** at least one Starter Pack artwork is displayed, without error or black screen.
- **Given** the Starter Pack, **when** the artworks are selected, **then** all are horizontal (RF-03), public domain/CC0 and attributed per the source terms (RN-02).

### RF-12 — Pixel shifting against burn-in · Important
Every 30 minutes of continuous running, the app must imperceptibly shift the displayed image (2–4 px horizontally and/or vertically), cycling between positions, without interrupting the artwork.

- **Given** the screensaver running continuously for 30 minutes, **when** the cycle occurs, **then** the image is shifted 2–4 px, imperceptibly, keeping the artwork and frame visible.
- **Given** several consecutive cycles, **when** the positions repeat, **then** the shift cycles among a set of positions (it does not accumulate displacement indefinitely off-screen).

### RF-13 — Gradual dimming after 60 minutes · Important
With the option on (default), after 60 minutes of continuous screensaver running without interaction, the app must gradually dim the image to ~50% brightness over 2–3 minutes. Any button press ends the screensaver normally; the next run starts with normal brightness.

- **Given** the option on (default) and 60 minutes of continuous running without interaction, **when** the timer fires, **then** brightness drops gradually to ~50% over 2–3 minutes.
- **Given** the option off in settings, **when** the screensaver runs for any duration, **then** brightness remains constant.
- **Given** dimming occurred, **when** the user presses any button, **then** the screensaver ends; on the next run brightness restarts at 100% (cycle reset).

### RF-14 — Settings screen (D-Pad) · Mandatory
The app must provide a settings screen accessed **from the home screen (RF-16)**, navigable by remote-control D-Pad, covering: frame selector, color preset, fill mode, passe-partout (on/off + width; **disabled when the fill mode is "Fill screen (crop)"**), resolution, info card (timer + hide permanently), gradual dimming (on/off), **adapt frame to artwork (on/off switch, RF-17)**, **artwork type selector** (single selection: "All (random)" as default + main periods — Renaissance, Baroque, Romanticism, Modernism; **period with no works in the current collection: chip disabled and filter falls back to "All (random)" — never an empty opening, RN-07**), **language selector** (pt-BR / English / Spanish), **"About" row with development credits** (System theme) and **visible back control** (bottom-left button, in hub and submenus).

- **Given** the user opens the app from the launcher and triggers "Settings" on the home screen (RF-16), **when** the settings screen loads, **then** all options above are present and navigable by D-Pad, with visible focus state.
- **Given** the user changes any setting, **when** they leave the screen, **then** the change is persisted and applied on the next screensaver run.
- **Given** the user presses "back/exit", **when** there is no more navigation stack, **then** the app closes without altering anything pending.
- **Given** the selected period has no works in the current collection (e.g.: "Baroque" in the Starter Pack, which only covers Renaissance + Romanticism), **when** the screensaver or the preview runs, **then** the filter falls back to "All (random)" (RN-07 safety net: never an empty opening) and, on the settings screen, the empty period chip appears **disabled** (not selectable; standard disabled visual state).

### RF-15 — Multilingual interface: pt-BR, English and Spanish · Mandatory
All interface texts (settings, cards, messages, preset descriptions) must be available in **Portuguese (pt-BR), English and Spanish**. The default language follows the TV system language when one of the three is supported (fallback: English); the user can choose the language manually in settings.

- **Given** the TV system language is one of the three supported and the user never chose a language manually, **when** the app is displayed, **then** the interface appears in that language.
- **Given** the system language is not supported (e.g.: French), **when** the app is displayed without a manual choice, **then** the interface appears in English (fallback).
- **Given** the user selects a language manually in settings, **when** the choice is persisted, **then** the interface uses the chosen language, regardless of the system language.
- **Given** any app screen or element, **when** displayed, **then** all visible text is in the active language (artwork metadata values follow the collection source — RN-05).

### RF-16 — Home screen (entry hub) · Mandatory
The app must provide a home screen accessed from the launcher, **before the settings screen (RF-14)**, navigable by D-Pad, containing: app identity (name + tagline), current configuration summary, primary action "Settings", secondary action "Preview screensaver" (triggers the `DreamService` immediately) and a hint about enabling it in the system screen-saver settings.

- **Given** the user opens the app from the launcher, **when** the app loads, **then** the home screen is displayed (not the settings screen), with initial focus on the primary action "Settings".
- **Given** the home screen, **when** the user triggers "Settings", **then** the settings screen (RF-14) is displayed.
- **Given** the home screen, **when** the user triggers "Preview screensaver", **then** the `DreamService` starts immediately with the RF-01 composition.
- **Given** the home screen, **when** displayed, **then** it shows the current configuration summary (frame, preset, resolution) and the hint about enabling it as the system screen saver.
- **Given** the home screen, **when** navigated by D-Pad, **then** all actions are reachable with visible focus and coherent directional order.

### RF-17 — Adapt frame to artwork · Important
The app must provide an **opt-in** option (switch on the "Adapt frame to artwork" row of the Artwork submenu, RF-14): when on, the framed set (frame band + passe-partout + artwork) follows the **artwork's aspect ratio**, centered on the screen and scaled to fit entirely in it; the leftover space around the set is filled with **absolute black (#000000)** — like a painting hanging on a black wall. The artwork appears **whole, without cropping and without distortion** (RF-05).

- **Given** adaptation on and the artwork's aspect ratio different from the screen's, **when** the screensaver or the preview runs, **then** the framed set keeps the artwork's aspect ratio, centered on the screen, and the leftover area is filled with absolute black (pillarbox or letterbox as appropriate).
- **Given** adaptation on and the artwork's aspect ratio equal to the **available** opening's ratio (screen minus band and passe-partout), **when** the opening runs, **then** the set occupies the whole screen (no leftover). Since band/passe-partout thicknesses are fixed (R64/R74 approvals), leftover appears on the non-limiting axes: sides for artworks narrower than the available opening, top/bottom for wider ones.
- **Given** adaptation on, **when** the settings screen is displayed, **then** the "Fill" row appears **disabled** (with the opening at the artwork's ratio, crop and fit coincide — RF-14 v1.5 disabled pattern) and reactivates when adaptation is turned off.
- **Given** adaptation on and "No frame" style, **when** the opening runs, **then** the set is passe-partout + artwork (band = 0) and the passe-partout keeps the configured level (user decision, round 92).
- **Given** adaptation on and gradual dimming (RF-13) active, **when** dimming runs, **then** it dims only the artwork area; the absolute black leftover is not affected.

## 5. Non-Functional Requirements (RNF)

| ID | Requirement | Measurement |
|---|---|---|
| RNF-01 | Startup performance: first artwork fully visible | ≤ 2 s from Starter Pack/cache; ≤ 5 s (P95) from the network |
| RNF-02 | Memory stability: no OOM/ANR during the slideshow; images decoded with downsample to the display resolution (never decode the original above the 2160p ceiling) | Process footprint ≤ 256 MB RSS during the slideshow; zero OOM crashes in a 1080p TV test |
| RNF-03 | Offline availability: 100% of slideshow transitions succeed without internet | No black screen or connection error message shown to the user with the network off |
| RNF-04 | Panel protection: luminance reduction via gradual dimming | ≥ 40% luminance reduction in ≤ 3 minutes after the 60-min timer (option on) |
| RNF-05 | Compatibility: installable and functional on Android TV / Google TV from API **24** onward (**v1.7**, 2026-12-23: deviation from API 21 approved by the user — `androidx.tv:tv-material:1.1.0` requires minSdk 23 and `coil-compose-android:3.7.0` requires minSdk 24; ADR-0005 revised); `DreamService` recognized by the system on supported versions | Install + screensaver smoke test on an API 24 emulator and on the newest available physical device |
| RNF-06 | Security: no secrets in the repository (service API keys, like Rijksmuseum's, injected at build time via configuration/CI, never committed); minimal permissions (only what is necessary for network and cache) | Static repository scan without credentials; `AndroidManifest.xml` without permissions beyond the justified ones |
| RNF-07 | Privacy: zero personal data collection — no analytics, no ads, no accounts; the only network traffic is to art/metadata sources | No third-party data-collecting SDK in the app; dependency review in Stage 7 (security) |
| RNF-08 | TV accessibility and usability: all screens navigable by D-Pad with visible focus; info-card and settings texts with contrast ≥ 4.5:1 (WCAG 2.2 AA) | Contrast audit in Stage 2 (Gates A/A2) and review in Stage 5 |
| RNF-09 | Cache: persistent 150–500 MB disk with LRU eviction; image loading never on the main thread | Configurable limit respected in a stress test; zero ANR from main-thread I/O |
| RNF-10 | Smooth transitions: crossfade between artworks without white-light flashes | Crossfade duration ~1.5 s (⚠ Q3); no intermediate frame with luminance above the source images |
| RNF-11 | Internationalization: all UI strings externalized in string resources (no hardcoded string); 3 complete languages (pt-BR, en, es) | Static review without hardcoded strings; 100% translation coverage of keys across the 3 locale files |

## 6. Business Rules (RN)

| ID | Rule |
|---|---|
| RN-01 | The app is open source and 100% free: there are no in-app purchases, ads, plans or paid features. (Freemium removed from scope by user decision on 2026-12-22.) |
| RN-02 | Only public-domain/CC0 artworks from official collections (Art Institute of Chicago, The Met, Rijksmuseum) enter the catalog; attribution/credits preserved per each source's terms (the info card already displays museum and artist). |
| RN-03 | Fixed MVP intervals: artwork swap every 2 minutes; pixel shifting every 30 minutes; gradual dimming after 60 minutes of continuous running (on/off option). |
| RN-04 | Curation strictly landscape: width > height and aspect ratio between 1.3:1 and 2.1:1. |
| RN-05 | Interface language: pt-BR, English and Spanish in the MVP; default = TV system language if supported (English fallback), with manual selection in settings. Artwork metadata values (title, artist, museum) are those provided by the collection source; only UI labels are localized. |
| RN-06 | The screensaver stays active until the user presses any button; there is no automatic timer-based ending (gradual dimming does not end the screensaver, it only reduces brightness). |
| RN-07 | The app never shows a black screen or connection error to the user: network failures are always resolved by the fallback layers (RF-10, RF-11). |

## 7. Personal Data (LGPD)

- **The app does not collect, store or transmit personal data.** There are no user accounts, registration, analytics, telemetry or ads.
- The network permission (`INTERNET`) is used exclusively to fetch artworks and metadata from the collections.
- There is no payment data processing (purchases removed from scope — RN-01).
- Third-party API keys (e.g.: Rijksmuseum) are service credentials, not personal data, and must not be committed to the repository (RNF-06).
- If analytics/crash reporting is added in a future version, it will require user notice and minimization/anonymization (out of MVP).

## 8. Assumptions

| ID | Assumption |
|---|---|
| P1 | The MVP follows the scope engineering note: an offline pre-curation script generates a static JSON catalog hosted on a CDN (e.g.: Cloudflare R2 / GitHub Pages) with only verified horizontal artworks, reducing latency and API consumption on the TV. Final decision (static catalog vs. direct API integration) in Stage 3 (Architecture). |
| P2 | The 5–8 Starter Pack artworks are selected by the development team from CC0 collections, in optimized WebP. |
| P3 | The info card timer is 20 s per artwork by default (Q2; R60-12/v1.9). |
| P4 | Target devices: Android TV / Google TV (API 21+); development with Android Studio, emulator and/or physical TV. Leanback UI vs. Compose for TV is a Stage 3 decision. |
| P5 | The crossfade duration is ~1.5 s (⚠ Q3). |
| P6 | Distribution: APK sideload and/or open app store (define in Stage 8 — DevOps); there is no Google Play Billing requirement (RN-01). |

## 9. Open Questions (⚠)

> No question below blocks mandatory items. Q2 and Q3 were confirmed by the user (2026-12-22).

| ID | Question | Status |
|---|---|---|
| Q1 | What is the code's open-source license? | **Open (non-blocking)** — decide before publication (Stage 8). Candidates: MIT or Apache-2.0. The artworks from the sources remain CC0/public domain, regardless of the code license. |
| Q2 | Info card default timer | ✅ Confirmed: 10 s per artwork; **updated to 20 s** in code (R60-12) — docs/labels aligned in round 91 (v1.9) |
| Q3 | Crossfade duration between artworks | ✅ Confirmed: ~1.5 s (RNF-10) |
| Q4 | MVP catalog strategy: static JSON on CDN (recommended by the engineering note) vs. direct integration with the 3 APIs | Decision in Stage 3 (Architecture), based on P1 |

---

*Document generated in Stage 1 of the SDLC pipeline (skill `sdlc-requisitos`). Stage 1 approved on 2026-12-22. Next stage: Stage 2 — UX/UI + prototype.*
