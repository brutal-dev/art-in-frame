# Physical-device audit — TV box (user-reported defects)

**Date:** 2026-12-26/27 · **Skill:** `sdlc-debug` (reproduce → scope → hypotheses → root cause → fix → test) + UX audit requested by the user.
**Device:** TV box **G1**, Android 14, physical resolution 3840×2160 with a 1920×1080 override, density 320 (connected over adb on the user's LAN — the IP is not recorded in the repo, since the repository will become public).
**Tested APK:** `app-debug.apk` SHA-256 `F56EE04BCCC6D4A2AF0D085093A4FCAAC9420C72F7DB836BAD48C384986510FA` (HEAD `05b47c7`), installed at 23:04 — exactly the code approved in pipeline 1–8.
**Raw artifacts:** `logs/tvbox-audit-2026-12-26/` (full logcat `logcat-full.log`, screenshots `01…08*.png`, uiautomator dumps `*.xml`, `gfxinfo-*.txt`, `dream-dumpsys.txt`, `dream-settings.txt`). The `logs/` directory stays outside git (large artifacts); this document records the relevant evidence inline.

---

## D1 — Confusing navigation and "a bit laggy"

**Reproduction and evidence:**
- Cold start: `ActivityTaskManager: Displayed dev.brutal.artinframe/.ui.MainActivity for user 0: +3s918ms` (a second cold start of the same session was also heavy).
- `Choreographer: Skipped 45 frames!` and `Skipped 103 frames!` ("doing too much work on its main thread") on **two** independent cold starts (pid 9338 at 23:10:56/58 and pid 9731 at 23:15:48/50) → a main-thread block of ~0.75 s and ~1.7 s at startup.
- Screenshot `05-launch.png` (+3 s after `am start`) still shows the **launcher**: the app had not even drawn its first frame.
- Input latency: screenshots captured after `input keyevent` lag one step behind the key sent (input queue + slow recomposition on the SoC) → the "laggy" feel.
- Focus: `06-right.png` has no visible ring on the gold CTA; `07-hub.png` has a crisp gold ring on the dark CTA → the ring exists, but **on the primary CTA (gold fill) the `#121212` ring is low-visibility**; moreover the initial focus depends on `LaunchedEffect` (code below) and appears late on a slow start.

**Root cause confirmed in code:**
- **Synchronous decoding on the main thread during composition**: `DreamScene.kt:97-118` (`remember { decodeBitmap(...) }` for the baroque base, matte, linen and band textures) and `Screens.kt:579-589` (`rememberThumbTextures` with `BitmapFactory.decodeResource`). The home composes **three `PreviewMini`** (three `DreamScene` → 2–4 textures each) + screen textures → on the TV box's weak SoC this blocks the main thread (Choreographer 45/103) and delays the first frame by ~3.9 s.
- Contributes to the "confusion": low-visibility focus ring on the primary CTA + absence of an immediate focus cue at startup.

**Proposed fix (fix slice, Stage 5):**
1. Move texture decoding **off the main thread** (`LaunchedEffect` + `Dispatchers.IO`, null placeholder while loading) with a **style-shared cache** (singleton) — the three home previews would share bitmaps instead of decoding copies.
2. Primary-CTA focus ring with a high-visibility cue (e.g.: outer ring in the accent + thickness), keeping the inner ring specified in round 52 as reinforcement.
3. Retest: Stage 6 matrix + cold-start screenshot on the device (measure `Displayed` before/after).

## D2 — Caption shading (plaque/scrim) does not appear

**Reproduction and evidence:**
- `08-preview.png` (in-app preview with frame): the caption "The Garden of Earthly Delights · Hieronymus Bosch · 1500 · Museo del Prado, Madrid" is drawn **over the wood band with no perceptible darkening**.
- Enlarged crop `08-caption-crop.png`: no dark halo behind the text.
- Pixel sample on the caption line (y=1053): left edge (139,122,103), center (141,128,109), right edge (124,98,70) — the center is **not** darkened; a black plaque @50% would reduce it to ~ (70,61,51).
- Code implements the plaque (`DreamScene.kt:190-218`): `hasFrame` branch = `Brush.radialGradient` (stops 0→0.5 · 0.65→0.5 · 1→0) inside `scale(1f, halfH/halfW)` with `halfH/halfW ≈ 22/620 ≈ 0.035`; no-frame branch = `drawRect` black @0.5 (simple path, not tested on the device this session).

**Most likely hypothesis:** the radial gradient under extreme Y-scale (≈1:29) does not render on the TV box's GPU driver (driver-fragile), while it would render in software rendering (emulator) — comparison with the emulator **pending** (the emulator crashed during the session; optional restart to confirm). The `drawRect` path (no frame) was not evaluated on the device in this capture.

**Proposed fix:** pre-render the plaque in **software** once (radial gradient via `android.graphics` into a 1240×44 `Bitmap`, cached) and draw it with `drawImage` — robust across drivers and faithful to the 360º radial spec (round 51); validate with a device screenshot on both branches (with/without frame) + a component test.

## D3 — App does not redirect to screensaver activation

**Reproduction and evidence:**
- `pm resolve-activity -a android.settings.DREAM_SETTINGS` and `...DAYDREAM_SETTINGS`: **"No activity found"** — this firmware does not expose the framework's screensaver UI.
- `dumpsys package com.android.tv.settings`: no dream/screensaver activity (only `DaydreamVoiceAction`); `com.droidlogic.tv.settings`: no match.
- `dumpsys dreams`: **DreamManager alive** (`dreams: [android.service.dreams.IDreamManager]`), `mDreamsEnabledSetting=true`, but `mCurrentDream=null` and `dream_component`/`screensaver_component` in system/secure = **null** → no dream selected; the `ArtDreamService` service is registered in the package manager (appears in `pm` under `android.service.dreams.DREAM_SERVICE`).
- The app shows only a **text hint** ("Enable the app in System settings > Screen saver", `Screens.kt:159`) — on firmware without that screen, the user has no path (report: "the app does not redirect to screensaver activation").

**Root cause:** firmware limitation (no screensaver UI) **+** app UX gap (hint not actionable, no per-firmware fallback).

**Proposed fix:** make the hint **actionable** (CTA/row "Activate screensaver"): (1) try `ACTION_DREAM_SETTINGS`; (2) if it does not resolve, query dream activities in installed packages (firmware fallback); (3) if nothing exists, an in-app dialog with specific guidance + a button that opens the device's available settings + a note about the limitation. **Changes the prototype** → record a round in `docs/02-ux-ui.md` (Stage 2 revision) before implementing, per the previous-stage review rule.

## Measurement limitations

- uiautomator **does not expose** Compose focus in the dump (`focused='true'` absent even with a visible ring) — focus was audited visually via screenshots, not via the dump.
- `gfxinfo` with small samples (static UI between keys): the measured jank is from startup (Choreographer), not continuous navigation.
- Emulator × TV box comparison for D2 pending (the emulator crashed during the session).

## Verification of the fixes (slice D1+D2+D3, 2026-12-26/27)

**Local matrix (after fixes):** ktlintCheck ✓ · `testDebugUnitTest` ✓ (44 tests) · `connectedDebugAndroidTest` ✓ (tvtest) · lintDebug **0 errors / 14 warnings** (baseline; the 3 new warnings introduced by the slice — `QueryPermissionsNeeded`×2 and `UseKtx` — fixed: `<queries>` in the manifest + `createBitmap` KTX) · JaCoCo LINE domain+data **81.1%** · APK `app-debug.apk` SHA-256 `F6115AA492D02C2361F8A90BE353D6CE8882059D62D2B5136AA3F5FB296A7262`.

**On the device (tvbox, APK above installed):**
- **D3 ✓** — tapping the "Activate screensaver" CTA opens the dialog with the correct guidance (uiautomator dump: title, pt-BR message, buttons "Open settings"/"Close"); firmware without `DREAM_SETTINGS` falls back to the documented path (round 57).
- **D2 ✓** — preview renders and the radial plaque appears on the device's GPU: pixel line on the caption band, center `(43,34,14)` vs edges `(169,136,65)`/`(161,146,126)` (before the fix: center ≈ edges, plaque absent). Textures load asynchronously without flash.
- **D1 partial** — home renders the 3 CTAs (dump + screenshot `f-home.png`); texture decoding off the main thread (shared cache); outer focus ring on the primary CTA implemented (subtle cue over the gold fill — screenshot). **Cold start still ~3.9 s** (`am start -W` TotalTime 3885 ms; `Choreographer: Skipped 70 frames`) → the slice's gain removed the decoding block, but the remaining cost (initial composition + app init on the SoC) requires dedicated profiling (its own slice).
- **Measurement limitation:** `adb shell input keyevent` did not advance navigation in this session's tests (device with an active physical remote/user interference); flow verification used `input tap` on the CTA bounds. The navigation feel with the remote control is left for the user's retest.

## Round 58 — gallery wall (verification, 2026-12-27)

Direction A ("gallery wall", `docs/02-ux-ui.md` v1.56) implemented and verified on tvbox (APK `3CDB45AD510337DEC24E9C3F8C2BBC3D685EA38E18F241FC6B5B9593628FDB91`):
- Preview in the user's pattern (NOGUEIRA + AJUSTAR + matte MEDIA): the artwork's side pillarbox (The Fighting Temeraire) became a dark vignette — pixels `(32,26,12)` / `(30,24,10)` between `WALL_EDGE #161208` and `WALL_CENTER #2A241A`; the cream passe-partout ring remains `(190,182,163)` / `(192,185,166)`; caption plaque present. Screenshot `r58-preview.png`.
- Local matrix: ktlint ✓ · 44 unit ✓ · connected tvtest **8/0** ✓ · lint 0 errors/14 warnings (baseline) · JaCoCo LINE 81.1%.

## Cold-start profile (same slice, atrace, 2026-12-27)

Capture: `atrace am dalvik view gfx sched -a dev.brutal.artinframe -t 12` during cold start (`am start -W` TotalTime 4040 ms); app pid 12401. Artifact `r58-atrace.txt` (17 MB, outside git) + analyzer `analyze_r58.py` (same directory).

Findings (main thread, 0–4.5 s window after launch):
- **Main thread CPU-bound**: 4464 ms running out of 4500 ms — no I/O blocking.
- **~1.1 s `bindApplication`**, dominated by ART on the main thread: `OpenDexFilesFromOat`/`Open dex file base.apk` ~920 ms + `Extract dex` ~203 ms + `Verify dex` 256+195+64 ms (debug APK, expand partitioning, JIT active — "Jit thread pool" with ~69k events).
- **~0.73 s `activityStart`**.
- **~2.1 s first Compose traversal** (`Choreographer#doFrame` 2137 ms: `Compose:initializeView` 698 ms + first `measure` 707 ms + `Compose:recompose` 238 ms) — the home composes three preview `DreamScene` + textures.
- `DefaultDispatch` thread (TextureCache) active early (2302 events, span ~710 ms) → **decoding off the main thread confirmed in the profile** (round 57 fix).
- The ~3.9–4.0 s number is from a **debug build** (debuggable, no R8/AOT, JIT, expand storage): the cost in release tends to be much lower — not measured in this slice.

Candidate directions for the perf slice (not implemented here):
1. Measure cold start in a signed **release build** before optimizing.
2. **Baseline Profile** (`androidx.baselineprofile`) for the home path — reduces first traversal + dex verification.
3. Simplify the three home previews (light scene instead of three full `DreamScene`) if the profile still shows cost after 1–2.

## Round 59 — HD frames + UI fixes (verification, 2026-12-27)

**R59-1 assets** (`gen_app_bands_hd.py`): walnut native section 80 px (`frame_nogueira_h/v` 355×80/80×355); oak slices 2400×96 from `src-pine` (4608×3456); baroque = dedicated carved strips (`frame_baroque_h` 1374×147, `frame_baroque_v` 171×977) + 4 pre-mirrored corner rosettes (TL/TR/BL/BR, 630×683) tinted gold from `baroque-source` (2862×3256); `frame_baroque_base.webp` removed (cover-map abandoned — root cause of the broken frame).

**Verification on the TV emulator (tvtest, APK `E4FD2392…` + focus-retry rebuild):**
- Baroque preview: crisp gold carved band on all 4 edges + rosettes at the corners with correct orientation; caption legible (plaque 56 px @0.65). Screenshot `em59-05-preview-barroca.png`.
- Thumbnails: full-material swatch (no black interior); baroque = real gold carving. Screenshots `em59-03-moldura.png`/`em59-04-thumb-barroca.png`.
- Hub: brand removed, cards centered, hint anchored above Back (`em59-02-hub.png`).
- Matrix: connected tvtest 8/0; JaCoCo 81.1%; lint 0 errors/14 warnings.

**Measurement limitations this session:** the emulator's `input keyevent` did not advance D-pad focus in this round's tests (the focus ring could not be confirmed visually on the emulator; the per-fill color logic is direct and the removed outer ring met the user's feedback); the initial focus retry (`HomeCta`) goes in as robustness. Physical retest with the remote control by the user remains pending.

## State and next step

Defects D1+D2+D3 fixed and verified on device (round 57); round 58 (gallery wall) verified; round 59 (HD frames + focus cue + plaque + typography + mini swatch + hub) implemented and verified on the emulator. Pending: user retest with the remote control on tvbox (D-pad navigation feel/focus ring); perf slice (release + baseline profile) awaiting approval; Figma canvas for rounds 57–59 flagged pending (MCP unstable).
## Rounds 65–66 — Baroque: audit on the rendered screensaver + procedural assets (2026-12-28, AWAITING APPROVAL)

**User feedback (R65):** sequential rails invert; raw cuts at the inner corners; caption "solid and radial" (asked for soft darkening with fade); matte shadow only on the Y axis (ceiling light). **Implemented and verified on tvbox:** mirroring of the right/bottom band (`bandHFlipV`/`bandVFlipH` in `TextureCache` + `drawFrameBands`); caption plaque = single elliptical Gaussian (no plateau/ring); `drawMatteShadow` = top Y gradient 12 px @0.20. Pixel diff: left band vs mirror-of-right **0.09** (before 0.0 without mirror = bug); top vs mirror-of-bottom 8.47 (vs 38.87 without mirror).

**User feedback (R66):** "bug remains on the Y axis — discontinuous cuts"; rosettes buggy at all 4 corners; fade on the rosettes rejected; asked to display the rosete **fully, overlaying passe-partout and painting as a layer above**.

**Self-audit on the rendered screensaver (tvbox, `r65_preview4.png`):**
- **Tile seams (Y/X axis):** the left band repeats the 977 px section every ~320 px — discontinuity peaks (per-line MAD) at **y=376/696**, median 16.5; the top band repeats the 1374 px strip every ~523 px — peaks at **x≈523/1046/1569**, median 18.2. The photographic strip is not periodic → structural seam.
- **Sliced rosettes:** the photo crop intercepts the ornament at the bitmap edge (straight cut at x≈157/y≈170); the edge fade (R65b) softened but dissolved the ornament — rejected by the user.
- Evidence: `logs/tvbox-debug-2026-12-28/r65_tl_zoom.png` (straight cut), metrics above.

**R66 fix — procedural assets (`docs/assets/frames/gen_baroque_procedural.py`):**
- Rail **periodic by construction** (egg-and-dart, 120 px design period, 4 periods per 960×112 strip at 2x) → the tile joins without discontinuity; thinner frame profile ("less invasive").
- **Complete corner medallion**: 12-petal radial disc with a full scalloped silhouette inside the bitmap (314×314 RGBA), rail arms in the same phase as the rail (continuous join), drawn **after** the matte shadow = top layer over passe-partout and painting (`DreamScene.drawBaroqueCorners` moved).
- `gen_app_bands_hd.py` delegates the baroque block to the procedural (photographic strips retired).

**Post-fix audit (tvbox, `r66_preview.png`):** median MAD of the left band **1.74** (was 16.5), top **1.67** (was 18.2); residual peaks = motif edges (egg), **no peak at tile boundaries** (536/1016/480/960/1440); complete medallions as a top layer, no cut/fade; caption with soft fade; top matte shadow present (20%→0 over 12 px). Matrix green (unit+ktlint+lint+jacoco+assemble).

**Pending:** user approval; rollback = checkpoint `b7dda74` (local, not pushed).

## Rounds 67–68 — Baroque: photographic asset with coherent phases + mirrored fold (2026-12-28, AWAITING APPROVAL)

**Context:** the R66 attempt (procedural egg-and-dart asset) was rejected by the user ("frame made in paint"; the intent is ultra-realistic HD) and reverted. The suggestion followed: realistic photographic asset + self-audit on the rendered screensaver.

**Construction (R67, `gen_app_bands_hd.py`):** CC0 Met High Baroque source (2862×3256):
- Cross-section **shared** by the two rails (216 px from source) → single band scale (band/216) for strips and corner.
- Identical origin/scale between strips and medallion: the corner is a crop of (X0=300, RT=560) 605×605 (=2.8×band at band/216); the top strip is born from the same origin → identical pixels at the corner↔band junction; the vertical strip is born from Y0V=RT+216 (corner anchor compensation at 0).
- **Solid and complete medallion**: corner block + acanthus prominence; the prominence is cut only at the screen edges (invisible); inner silhouette = frame elbow (clean line); top layer after the matte shadow; **no edge fade** (4 px feather only for the organic silhouette's antialiasing).
- Strips of length 4×330 px (fused-motif unit).

**Self-audit (tvbox, `r68_preview.png`):**
- Before (R67 without fold): discontinuity peaks EXACTLY at tile boundaries (top x=342/684/1026/1368/1710; median 19.1, max 49.8) — the notch is irregular (autocorrelation detects no period), so the repeated tile jumped phase.
- R68 **mirrored fold** (`drawTiledSection` with a mirrored variant on odd tiles; `TextureCache` derives 6 variants in memory from one decode): the join becomes a continuous fold (frieze symmetry). Peaks leave the tile boundaries (top now 575/793/1477/1763 = motif edges; max 34.8); 4× zoom of the fold: no phase jump.
- Complete medallions at all 4 corners over passe-partout/painting (zoom `r67_tl_zoom`/mock `r67_mock`): no cut, no fade.
- Matrix green (unit+ktlint+lint+jacoco+assemble, exit 0).

**Pending:** user approval; rollback = `b7dda74`.

## Round 69 — organic inner corner + realism shader (2026-12-28, AWAITING APPROVAL)

**Persisting complaint:** frame inner corners with a straight cut (the 605 px medallion cut the inner notch flow at the crop edge, slicing matte/painting with a straight line).

**Fix:** medallion enlarged to 1200×1200 px from source — the complete inner notch (hanging flow from the elbow, organic tip ~1090 px; sprays ~1370 px) ends INSIDE the crop; outer prominence cut only at the screen edges (invisible). `drawBaroqueCorners` draws the piece at `band / RenderGeometry.BARROQUE_CROSS_PX` (216) — same scale/phase as the bands. Origins: corner = strips = outer rail edge (CL=490, RT=560; Y0V=776).

**Realism shader (decision + application):** (1) inner ambient occlusion baked into the medallion — dark ring ~10 px inside the silhouette (RGB ×(1−0.28·ring), ring = alpha−blur(alpha)) = contact shadow that seats the ornament against the passe-partout; (2) ceiling light on the rails (`drawFrameLighting`): top +6% white, bottom −10% black — same direction as the matte shadow (R65). No GL shader: Brush/gradients + offline bake.

**Audit (tvbox, `r69_preview.png` / zoom `r69_inner_tl.png`):** organic inner corner (photo elbow, no straight cut), medallion as a top layer over matte/painting, continuous rail, matrix green (exit 0). Pending: approval; rollback `b7dda74`.

## Rounds 70–72 — corrected shadow model + medallion scale + patina (2026-12-28, AWAITING APPROVAL)

**R70 (user correction):** "the shadow is from the passe-partout to the screen, not from the frame to the screen" → `drawMatteShadow` (frame→matte) REMOVED; `drawOpeningShadow` rewritten = Y-only (ceiling) gradient over the artwork (passe-partout→screen), t=12·band/56 @0.20; ceiling light on the rails kept (`drawFrameLighting`: top +6% white, bottom −10% black).

**R71 (home stack bug):** cream tabs/notches on the baroque mini. Causes and fixes:
1. Medallion scale rounded independently of the band tiles (`round(1200·s)` vs `round(1320·s)`) → phase misalignment at the junction (visible only on mini). Fix: `tileScale` derived from the ENTIRE tile scale (`BARROQUE_STRIP_PX=1320`).
2. The 216 px section included the photo's **white background line** on the mold's inner side → cream sliver on the bottom/right band (adjacent to the matte on other bands, invisible there). Fix: CROSS=210 (real mold; `BARROQUE_CROSS_PX` updated).
3. Flood-fill did not reach white pockets closed by the ornament → cream tabs. Fix: filter (brightness>205 + local variance<15) **restricted to the elbow** (x,y≥CROSS) — medallion arms stay solid (holes in them expose the mirrored phase behind at tr/bl/br).

**R72 (user request):** "shader to apparent time oxidation" → bake on the asset (`patina()` in the generator): recesses → oxidized brown (blend 32%), reliefs → lightening/desaturation by wear (16%), time spotting (10%). No GL (weak tvbox); tested on tvbox and approved as a direction by the user.

**Audit (tvbox, `r72_preview.png` / `r72_home.png`):** patina visible (aged gold leaf, not flat), ceiling shadow over the artwork (Y), clean matte (no frame shadow), continuous rail, organic corners, clean home stack at real size. Honest remainder: at 3× zoom, 1–2 px tabs remain at the medallion edges (photo defects at the fold) — invisible at real size. Matrix green (exit 0). Pending: approval; rollback `b7dda74`.

## Round 74 — museum plaque on the caption + SemiBold weight (2026-12-28, AWAITING APPROVAL)

**User feedback:** "the descriptive-text part of the artworks still has no solution" + "I believe the reading will be better if the text is bold". In an interview, the chosen direction was a **museum plaque**.

**Implementation (R74):** `CaptionLayer` (DreamScene) with a frame now draws an **ivory card** that embraces the text — vertical gradient `#F6F1E4→#E7DFC9`, radius 6 design, height 44 (< band 56: the notch appears above/below the card), brass hairline `#7A5C2E` @~45%, soft shadow (elevation 5 dp) that seats it on the relief, sepia ink `#2B2013` in **Lora SemiBold** (weight requested by the user), one line with ellipsis, max width 1240 design, centered on the bottom band. Without frame: translucent scrim ≤0.6 kept. R60 fade kept. Removed: `TextureCache.plate` (radial bitmap baked R45–R65) and `captionPlaque` token; new tokens `captionLabelBgTop/BgBottom/Ink/Edge`.

**R73 (recorded, no code):** attempt to render on the `tvtest` emulator for visual audit — abandoned at the user's request (excessive RAM consumption; emulator dead, RAM freed). Verification continues on tvbox.

**Audit (tvbox, `r74_preview.png` / `r74b_preview.png` + zoom `r74b_label_zoom.png`):** label reads as a real gallery plaque (light card, dark ink in strong weight), no smudge over the gold notch; contrast guaranteed by design (sepia ink on ivory). Matrix green (unit + ktlint + lint + jacoco + assemble, exit 0). Pending: approval; rollback `b7dda74`.

## Round 75 — HD photographic material + aging on the other 3 frames (2026-12-28, AWAITING APPROVAL)

**User request:** "what we did on the baroque frame, let's try to do on the other 3: apply a material-specific shader; keep it high resolution". Emulator again discarded at the user's request (RAM overflow) — verification only on TV.

**Assets (`gen_app_bands_hd.py`, helpers `age`/`tone`/`bevel`):** Walnut = memling CC0 rail 64×435 + antique-walnut aging; Oak = CC0 pine 4096×96 + chamfer + weathered aging; Black = ebonized macro CC BY 2.0 Auckland (leaves the procedural) + ebonized aging. Baroque unchanged (R72 patina via `age` with gold parameters). NOTICE.md updated.

**Render (`DreamScene.drawFrameBands`):** full section + mirrored fold now on ALL styles (before only baroque; the other 1:1 tiles cut the section and repeated the grain without a fold).

**Audit (tvbox, `r75b_*.png` + zooms `r75b_zoomtop_*`):** black = ebonized beads with silver wear; oak = weathered light grain with chamfer; walnut = aged brown grain; baroque = gold with patina (unchanged). Style navigation: RIGHT = next in the enum (wrap); the 1st keyevent after launch is consumed (DPAD_UP warmup). Matrix green (unit + ktlint + lint + jacoco + assemble, exit 0). Pending: approval; rollback `b7dda74`.

## Round 76 — previous bases + 3D on black (2026-12-28, AWAITING APPROVAL)

**R75 feedback:** "Walnut looks better in the previous style applying the new shaders; Oak still has very low visual quality; black is all buggy, the previous one might look better but with the adjustments from back there." Then, on the reverted black: "it lacks a 3d texturing... that gives a notion of real material".

**Implementation:** bases reverted to the previously approved style (walnut crop 80×355 + WALNUT; oak slice 2400×96 without chamfer + soft OAK; 1:1 mirrored render back to wood — baroque keeps section+fold). Black: bake `ebonized_3d()` (ogee + egg-and-dart 96 px heightmap, normals + ceiling light + varnish sheen + groove AO + wear/dust), 2400×112.

**Audit (tvbox, `r76_*.png` + `r76b_preta.png` + zooms):** black with legible 3D carved relief; oak crisp 1:1; walnut previous + aging; baroque unchanged. Matrix green. Pending: approval; rollback `b7dda74`.

## Round 77 — crisp varnish relief on black (2026-12-28, AWAITING APPROVAL)

**R76 feedback:** "The black turned out very bad. What can be improved on the previous one?" → interview: direction **crisp varnish relief**.

**Implementation:** `ebonized_3d()` rewritten — cross=56 (full band section, no crop/seam), crisp smoothstep turned profile (chamfer/bojo/groove/bojo), egg-and-dart 96 px, ceiling light with X tilt (the carving needs shadow), black varnish sheen, groove AO, wear fleck only on the crests, fiber. 2400×56.

**Audit (tvbox, `r77b_preta.png` + `r77b_zoomtop.png`):** carved relief legible at 1:1; ebony with varnish (not flat, not brown smear). Keyevent navigation untrustworthy (1 capture came out with the wrong style; recaptured). Matrix green. Pending: approval; rollback `b7dda74`.

## Round 78 — black softened + neutralized (2026-12-28, AWAITING APPROVAL)

**R77 feedback:** "The texturing got too aggressive and the black is pulling toward brown."

**Fix:** fleck 0.25→0.10 (almost neutral), fiber 0.05→0.02, egg-and-dart reduced, sheen 0.35→0.22 neutral (168,166,160), neutral ebony albedo (13,13,13), neutral groove dust. Measured RGB mean: 25.2/25.3/25.0.

**Process:** assets regenerated without a rebuild captured the old package (the first R78 capture came out with the old package) — APK rebuild mandatory before install.

**Audit (tvbox, `r78b_preta.png` + `r78b_zoomtop.png`):** neutral black with soft relief. Matrix green (assembleDebug exit 0). Pending: approval; rollback `b7dda74`.

## Round 79 — black with minimalist brush effect (2026-12-28, USER TEST)

**Request:** "Researching on the internet, I liked the black color with a minimalist brush effect. Let's test it."

**Implementation:** `brushed_black()` (new bake, replaces the R77/R78 carved relief on black): neutral black (RGB mean 15.8/15.8/15.8), micro-striae along the rail (per-line smoothed threads + microring), occasional long striae, soft low-amplitude ogee, subtle neutral sheen; no carving/fleck/dust.

**Audit (tvbox, `r79_preta.png` + `r79_zoomtop.png`):** clean black band with subtle brush — minimalist look. APK rebuild before install (R78 lesson). Matrix green. Pending: user judgment; rollback `b7dda74`.

## Round 80 — black with more contrast + more detailed brush (2026-12-28, USER TEST)

**Request:** "Test the black with higher contrast and the brush with more details."

**Implementation:** `brushed_black()`: diffuse 0.22+1.10 (measured range 8–49, neutral mean 22.9), sheen 0.22, medium ogee; brush: fine threads + coarse ~8 px striae + microring + light/dark long striae.

**Audit (tvbox, `r80_preta.png` + `r80_zoomtop.png`):** black with vivid contrast and detailed brush legible at 1:1. Matrix green. Pending: judgment; rollback `b7dda74`.

## Round 81 — top of black equalized to the other sides (2026-12-28, AWAITING APPROVAL)

**R80 feedback:** "That's the point, the only however is the top part of the frame that is grayed out. Try to equalize it with the other sides."

**Fix:** `drawFrameLighting` called TWICE (duplicate) doubled the ceiling overlay; and the top white (+6%/call) grayed the black. Now: single call + `drawFrameLighting(layout, style)` skips the overlay on BLACK (texture already carries the ceiling light; other styles keep R68/R72).

**tvbox measurement:** top/left/right = 23.0/23.0/23.0 (equal; before the fix: top higher). `r81_preta.png` + `r81_zoomtop.png`. Matrix green. Pending: approval; rollback `b7dda74`.

## Round 82 — home stacked previews faithfully rendered (2026-12-28, AWAITING APPROVAL)

**Remaining bug:** "The only bug left is the stacked artworks. Update the displayed frames according to what was approved. Make sure they are perfectly rendered."

**Fix:** `miniatureFrame` in `DreamScene` + `drawTiledApproved()` (faithful miniature of the approved 1:1 look: section cropped to BAND_PX lines, scaled by k=band/BAND_PX); home stack now has the 4 approved styles (black added). Full screen unchanged.

**Audit (tvbox, `r82c_home.png` + `r82c_mini_*.png`):** walnut reads as walnut, oak as oak, baroque gold with medallions, black black; the baroque mini's "notch" was oak-card occlusion (stacking by design). Matrix green. ✅ Approved (commit of rounds 82-87, 2026-12-28).

## Round 83 — clean baroque mini + rebalanced stack (2026-12-28, AWAITING APPROVAL)

**R82 feedback:** "The thumbnail that uses the Baroque frame is buggy, fix it. Improve the positioning of the frame stack relative to the rest of the components."

**Fixes:** (1) 10× zoom on the baroque mini's right edge: the notch was the corner medallion (76 px over a 13 px band) exposing matte in a step — `drawBaroqueCorners` skipped when `miniatureFrame` (detail is the hero's at full screen); continuous gold bands. (2) stack stuck to the right edge (~10 px) and fell below the column; new geometry: H step 90 / V 120, start (1094,230) — right margin ≈100 px, cascade centered.

**Audit (tvbox, `r83_home.png` + `r83_home_half.png` + `r83_stack_zoom.png`):** baroque clean; 4 faithful styles; stack balanced relative to the left column. Matrix green. ✅ Approved (commit of rounds 82-87, 2026-12-28).

## Round 84 — band duplication on the baroque mini fixed (2026-12-28, AWAITING APPROVAL)

**R83 feedback:** "the bug is visible here. The top and the left side of the frame are duplicated, taking the passe-partout's space."

**Root cause (pixel probe):** on the mini `band=13,4`; `drawTiledSection` rounded the tile to 13 → 13 < 13.4 → second row/column invaded the matte (top/left duplicated). Full screen `band=56` exact never had the problem.

**Fix:** cross-dim covers the full band (`ceil(span)`: mini 14, full screen 56 identical to approved); same care in `drawTiledApproved` (0.4 px gap). Full screen `band=56` exact never had the problem.

**Audit (tvbox):** probe band 13 px → ivory matte 13 px → artwork; zoom `r84b_bar_tl.png` clean corner. Matrix green. ✅ Approved (commit of rounds 82-87, 2026-12-28).

## Round 86 — options = corner zoom + "Frame type" row (2026-12-28, AWAITING APPROVAL)

**R85 feedback:** "The frames should be displayed [in] the options, as they were before, taking a small piece of the width and 100 or 80% of the height." Interview: corner zoom (L) displaying only part of the frame; "Without the full-screen preview, this does not make sense" (full preview lives on the home). Row does not repeat the submenu title → "Frame type".

**Implementation:** `frameZoom` new `DreamScene` parameter (band/matte ×F; default 1 = approved geometry); swatch uses `frameZoom=4` (small rails on the width, ~100% of the height + matte + piece of the artwork, same code as the home). Overflow+clip via Box abandoned (`size` coerced; centered window). Strings `row_moldura_title` in the 3 locales.

**Audit (tvbox, `r87_settings.png` + `r87_row_title.png`):** 5 swatches at corner zoom (baroque with visible gold frieze); row "Frame type". Matrix green. ✅ Approved (commit of rounds 82-87, 2026-12-28).

## Round 87 — Frame options = ONLY material/color (2026-12-28, AWAITING APPROVAL)

**R86 feedback:** "It's terrible. The picture got reduced in scale to fit the preview. The preview should display ONLY THE MATERIAL/COLOR of the frame, to make the difference easy, for the user."

**Implementation:** options swatch = 1:1 tile of the frame's material (no artwork; "no frame" = ivory matte); `frameZoom` removed from `DreamScene` (approved geometry R84); `FrameThumb` without artwork/imageLoader; `TextureCache.thumbHorizontal` cached. Full-screen preview stays on the home; "Frame type" row kept (R86).

**Audit (tvbox, `r87c_set_thumbs.png`):** 5 distinguishable material swatches (ivory, brushed black, oak, walnut, baroque gold). Matrix green. ✅ Approved (commit of rounds 82-87, 2026-12-28).

## Round 88 — collection 18→50 artworks (2026-12-28/29, AWAITING APPROVAL)

**User request:** "We missed making the changes to increase the number of artworks the app displays." + 2 interviews: target ~50–60 artworks, **everything embedded in the APK** (4,000+ unviable: ~1.2 GB); **RN-04 kept strict** (landscape 1.3–2.1); most famous artworks in landscape.

**Curation:** 4 batches via Wikimedia Commons (42+16+12+2 candidates); PD/CC0 + RN-04 filters + scoring + copy markers fixed; `DIRECT_TITLES` for slugs whose search rate-limited; human review + visual contact sheet + metadata (title/museum/year/AR) verified one by one. **32 new artworks → total 50; 10 rejected** (9 copies/sketch/crop/divergences + Hiroshige "Sudden Shower" vertical AR ~0.65 — `NOTICE.md` + `BAD_IDS`). Taxonomy: "Great Wave" → ROMANTISMO. Wiring: catalog.json (50) + DreamTokens (32 lines) + NOTICE (32 credits).

**Audit (tvbox, `r88_50_home.png`):** home displays **"Acervo: 50 obras"**; faithful stack (4 styles); catalog loads without crash. Device-state note: after `install -r`, the app task can go zombie (`am start` delivers the intent to the "top-most instance" without starting the process); reliable launch via `monkey -p dev.brutal.artinframe -c android.intent.category.LAUNCHER 1`. Matrix green (44 unit 0 failures; lint 0 errors; assembleDebug). ✅ Approved by the user (2026-12-29); committed.

## Round 89 — "Screen Saver" does not list the app (2026-12-29, AWAITING APPROVAL)

**User feedback:** "Art in Frame does not appear as a selectable option in 'Screen Saver'" (the box's system settings); the screen lists other apps, but not ours.

**Diagnosis evidence (`sdlc-debug`):** `dumpsys package dev.brutal.artinframe` + `cmd package query-services -a android.service.dreams.DREAM_SERVICE` → `ArtDreamService` resolved and the device's **only** dream service; `pm resolve-activity` of `android.settings.DREAM_SETTINGS` and `android.settings.DAYDREAM_SETTINGS` → "No activity found" (SDMC G1/Android 14 firmware without a system screensaver screen); the vendor "Screen Saver" screen lists other apps → does not query the dreams framework (would query only ours); `settings list secure/system/global | grep dream` → empty. Conclusion: firmware limitation (vendor list does not accept third-party apps + no system picker); the app's registration is correct and will appear on TVs with the system selector.

**Fix (copy only):** new `dream_dialog_message` in pt-BR/en/es of the D3 dialog (round 57), displayed when `DREAM_SETTINGS` does not resolve.

**Audit (tvbox, `r89_dialog.png`):** "Activate screensaver" CTA → dialog with precise guidance + buttons "Open settings"/"Close" with focus ring; home behind with "Acervo: 50 obras". Matrix green. ✅ Approved by the user (2026-12-29); committed. **Later correction (round 90):** this round's "vendor-only list" hypothesis was refuted — the real root cause was the wrong DreamService action in the manifest (see round 90 below); dialog copy and home hint rewritten in round 90.

## Round 90 — root cause: wrong DreamService action in the manifest (2026-12-29, AWAITING APPROVAL)

**2nd user feedback:** "The app still does not appear in the Screen Saver option. Check." Reopened the investigation with direct reproduction: the picker is `com.android.tv.settings/.device.display.daydream.DaydreamActivity` (internal activity, no intent filter — hence absent from the resolver table); opened via `am start`, the list showed "Turn off screen / Background / Colors / Jellyfin" — Art in Frame absent.

**Root cause confirmed by evidence:** the AndroidManifest declared the wrong dream-service action: `android.service.dreams.DREAM_SERVICE` (uppercase with underscore). The real constant is `DreamService.SERVICE_INTERFACE` = `android.service.dreams.DreamService`. Evidence: `dumpsys package` shows Jellyfin and `com.android.dreams.basic/.Colors` (which appear in the picker) with the correct action and ours with the wrong one; the "mirrored" anomaly between `cmd package query-services` (returned only ours) and the picker (returned only the others) is explained by them querying different actions. Reboot test (authorized by the user) did not change the list → persistent exclusion, not stale cache. Hypotheses discarded in this investigation: vendor-only list (R89), boot cache, permission/exported (correct), `Category DEFAULT` (jellyfin/Colors have it, but it is not the block — the action is).

**Fix:** manifest → action `android.service.dreams.DreamService` + `<category android:name="android.intent.category.DEFAULT"/>` (convention of dreams that work); D3 dialog copy and home hint rewritten in the 3 locales (removed R89's refuted claims: "vendor-only list" and "reboot updates the list"); home hint now cites "Screen saver / Daydream".

**Audit (tvbox):** `cmd package query-services -a android.service.dreams.DreamService` returns 4 dream services including ours; picker (`r90b_list.png` + `uiautomator dump`) lists **Art in Frame**; end-to-end: dream opened full-screen rendering the collection ("Garden of Delights" with BLACK frame + matte, `r90_now.png` — native RN-06 working); selection restored to the user's original value ("Background"); new home hint rendered (`r90_main.png`). Matrix green. ✅ Approved by the user (2026-12-29); committed. **Later correction (round 91):** this line's "dream end-to-end / native RN-06 working" claim was **wrong** — the native dream **crashed** on every trigger on this box (`ViewTreeLifecycleOwner not found from ComposeView`; reproduced with the HEAD APK identical to the 08:45 one → pre-existing, not a regression). The `r90_now.png` capture was the **in-app preview** (`PreviewScreen` renders the same `DreamScene` full-screen). The native dream only started actually rendering in round 91 (fixing the `DreamActivity` view-tree owners — see Round 91 below).

## Round 91 — final adjustments for the 1.0.0 release + native dream fixed (2026-12-29, AWAITING APPROVAL)

**User requests:** (1) display icon on the TV Box with **3 squares** (frame, passe-partout, screen) + name "Art in Frame" in the home font; (2) "Activate screensaver" dialog with the **verified** screen-saver path + disappearing after Art in Frame becomes the default daydream; (3) screen-description display time **10s → 20s**; (4) removal of the **passe-partout→screen shadow** ("it didn't turn out good"). During verification the user also reported: "when I click 'start now' Art in Frame does not start the screen saver" and "the artwork's descriptive text had its font increased without being asked... overflowing the frame height".

**Structural discovery (R90 correction):** the native dream **never rendered** on this box — the service crashed on every trigger (`ViewTreeLifecycleOwner not found from ComposeView`; resolving the first owner revealed the second required one: `doesn't propagate ViewTreeSavedStateRegistryOwner`): the `DreamActivity` window does not load the view-tree owners and compose-ui aborts during composition. Reproduced with the HEAD APK (0.1.0, `install -r -d`) **and** with the R91 build → pre-existing, not a regression of the round.

**Fix 1 — native dream (view-tree owners):** `ArtDreamService` now owns the three owners ComposeView requires — `LifecycleOwner` (LifecycleRegistry driven to RESUMED on attach / CREATED on detach), `SavedStateRegistryOwner` (via `SavedStateRegistryController.create(this)` — `SavedStateRegistry`'s public ctor requires the internal impl) and `ViewModelStoreOwner` (ViewModelStore) — recorded as **tags on the ComposeView itself** with the library R ids (`androidx.lifecycle.runtime.R.id.view_tree_lifecycle_owner`, `androidx.savedstate.R.id.view_tree_saved_state_registry_owner`, `androidx.lifecycle.viewmodel.R.id.view_tree_view_model_store_owner`; non-final fields → getstatic resolved at runtime). The official `ViewTree*.set()` helpers **do not compile** in this project: lifecycle-runtime 2.10 references `androidx.core.viewtree.ViewTree`, **absent from core 1.13.1** (verified in the raw core AAR + the `lifecycle-runtime-api.jar` transform on the compile classpath) — and the runtime would also break (`NoClassDefFoundError` on the walk). The workaround is safe: `findViewTree*`/`ViewTree*.get()` check the view itself first, so the `ViewTree` walk never runs. Result: `dumpsys dreams` → `mCurrentDream=ArtDreamService`; dream renders the collection full-screen without crash (`r91_dream2.png`: Turner "The Fighting Temeraire" — baroque + matte + full caption).

**Fix 2 — caption overflowing the frame (typography scale):** tvbox = physical panel 3840×2160 @ **density 320** + `wm size` override 1920×1080 → the app sees 960×540 **dp**. Home/preview compose inside `AifSurface` (typography scaled by `altura_dp/1080` = 0.5 → caption 12sp = 24px, plaque 44px); the dream composed `DreamScene` **without** `AifSurface` → `LocalAifType` at the default scale (1.0) → caption 24sp = **48px** on a 44px plaque (measured line-box: 61px) → band overflow + ellipsis on the museum. Fix: `ArtDreamContent` — the dream's production content extracted for a regression test — composes inside `AifSurface` (the dream becomes structurally identical to the approved preview; mini/preview untouched). **Regression test** `DreamSceneTest.legenda_dream_cabe_na_placa` (connected): reproduces the production path and **failed before the fix** with `legenda (61.0px) deve caber na placa (44.0px)`; passes after. tvbox verification post-fix: full caption ("The Fighting Temeraire · J. M. W. Turner · 1839 · National Gallery, London" — no ellipsis) inside the plaque, no overflow (`r91_caption_zoom3.png`).

**User adjustments (items 1–4):** (1) **Branding**: what the TV launcher renders on the tile is the **banner** (`android:banner="@drawable/tv_banner"` — 320×180; the old "gold/black/orange" tile was the old banner, not the icon): `tv_banner.png` regenerated in the approved design — 3 concentric rectangles (gold frame → ivory passe-partout → dark screen) + "Art in Frame" in **Cinzel Bold** gold; `ic_launcher` regenerated in the 5 densities with the same design (square). Tile verified after `am force-stop com.google.android.tvlauncher` (`r91_tile_zoom6.png`). (2) **D3 dialog**: copy with the verified path ("System settings > Screen saver") in the 3 locales + **auto-close**: (a) ON_RESUME when returning to the app after opening settings from the dialog and (b) `ArtDreamService.dreaming` (StateFlow) when our dream starts — the SDK's public API does not expose reading the selected dream (stubs bring only `DreamService`; IDreamManager is system-only). (3) **Caption 20s**: the timer **was already 20s** since R60-12 (`captionTimerSeconds=20`, test green); what was outdated was the config **row label** ("Hides after 10 s") and the docs — aligned to 20s (3 locales + 01-requisitos v1.9 + 02/03/06). (4) **Shadow removed**: `drawOpeningShadow` (R70) eliminated from `DreamScene` — clean opening (`r91_dream2_topzoom.png`).

**Box infrastructure notes:** after `install -r` the TV launcher can retain the old banner in cache (launcher restart + re-scroll of the row via `input swipe` to re-verify); `wm size` has a 1920×1080 override over a 4K panel @ density 320 (context for fix 2); D-pad keyevents unstable — navigation via `uiautomator dump` + `input tap`; picker opened via component (`com.android.tv.settings/.device.display.daydream.DaydreamActivity`); dream triggered by the picker's "Start now" button.

**Bugfix in the same round — "Activate screensaver" dialog did not auto-close (user report, 2026-12-29):** the user activated Art in Frame in the screen-saver options (selection confirmed: `settings get secure screensaver_components` = `dev.brutal.artinframe/dev.brutal.artinframe.dream.ArtDreamService`) and, on returning to the app, the dialog remained open (`r91_dialog_bug.png`). Reproduced on tvbox with the R91 build: dialog → remote HOME → activate in the picker → return to app → **dialog visible**. Root cause: the `settingsOpenedFromDialog` flag was only armed by the dialog's "Open settings" button; via the other paths (remote HOME following the hint, or direct access to settings) the flag stayed `false` and the resume did not close the dialog. `ArtDreamService.dreaming` also does not cover the selection: it only becomes `true` when the dream **actually runs** (trigger by inactivity) and the public API does not read the selected dream (IDreamManager is system-only). **Fix:** pure policy `domain/DreamDialogPolicy` — the dialog closes when the user returns to the app after leaving it (ON_STOP → ON_RESUME), **regardless of the path** used to reach the options; `dreaming` kept as a secondary signal; the flag was removed (subsumed). **Tests:** +4 unit (`DreamDialogPolicyTest`: closes on return without button; does not close on first resume; one close per exit; convergence of multiple stops) — matrix now with **48 unit** 0 failures. **Audit (tvbox, fixed build):** HOME path (user flow): dialog → HOME → return → **dialog gone**, home behind (`r91_dialog_fixed2.png`); button path: dialog → "Open settings" → return → gone. Navigation note: D-pad keyevents unstable on this box — focus checked by ring screenshot (`foc_a/b/c_cta.png`: Settings → Preview → Activate) and stabilization waits ≥1.2 s between keys; the initial "false negatives" (dialog not opening) were key loss by timing, not code.

**Rounds 92–96 (2026-12-29, approved by the user):** round evidence on the box. **R95 baroque cut on the right:** root cause = last tile of each band without clip (`drawImage` does not clip); fix `clipRect` to the band's rectangle; framebuffer measurement: gold of the top/bottom bands stopped going to x=1916 → ~1696/1700 (`r95_fix.png`, `ab_topright.png`, `ab_bottomright.png`). **R96 active CTA:** DroidLogic firmware records the choice in `settings secure screensaver_components` (`dream_components` = null on the box) — old detection read the AOSP path and always returned inactive; fix reads both keys + `screensaver_enabled`; verified: home renders "Screensaver ativo" (`r96_home7_ctas.png`). **Plaque always displayed** + HD silver-steel texture + reflections (`r96_placa_zoom.png`; gate A 6.07/13.42:1 over the texture extremes). **Icon/banner:** geometric versions rejected by the user ("looks like AI") → art = The Great Wave (Hokusai, PD) posterized 6 colors + solid frame/passe-partout; sheets `icon_sheet3/4/5.png` + zooms; launcher cache discarded with a **reboot** of the box (authorized by the user). **Passe-partout UX (D-pad bug):** tiny switch never reachable by the arrows → row internal-selection model (arrows select options including on/off; off → only "turn on"; OK applies); dump `uia2.xml` + tap picker "Start now" to capture the **native dream** (`r96_dream2.png`: baroque + silver plaque with full caption) — trigger by `screen_off_timeout` did NOT fire the dream on this firmware; the picker + tap worked. **Matrix green** on all builds (54 unit 0 failures) + connected `DreamSceneTest` green (3 tests).

## Debugging — screensaver does not start on idle (2026-12-29, diagnosis complete — AWAITING user verification)
**User report:** "the screensaver is not kicking in after I wait for the selected start time on the TV Box (e.g.: 5 minutes)".
**Root cause (confirmed by evidence; NOT an app bug):** the `global/stay_on_while_plugged_in=1` setting ("do not turn off screen while connected" — developer option) combined with the box being always powered → `PowerManagerService.updateStayOnLocked` → `mStayOn=true` → `isBeingKeptAwakeLocked()=true` → the screen never sleeps → the "sandman" (screen timeout) is never summoned → `handleSandman` never runs → the dream never starts on its own. Sources (AOSP android-14.0.0_r1): `PowerManagerService.java` (lines 1534-1535 setting read; 2662-2675 `updateStayOnLocked`; 3271-3278 `isBeingKeptAwakeLocked`; 3336-3367 `handleSandman`; 3474-3502 `canDreamLocked`) and `ScreenUndimDetector.java`. **Secondary factors observed on the box:** (1) `UndimDetectorWakeLock` — `ScreenUndimDetector` holds the screen for 10 min (`keep_screen_on_for_millis` default) after 2 "undims" in 5 min (DeviceConfig `attention_manager_service/keep_screen_on_enabled` default true); (2) `SCREEN_BRIGHT` wake locks from running apps (YouTube TV with `FLAG_KEEP_SCREEN_ON` during playback) — all set the `WAKE_LOCK_STAY_AWAKE` bit (0x20) in `mWakeLockSummary` and block the sandman.
**Evidence chain:** (1) `settings get global stay_on_while_plugged_in` = `1`; `dumpsys power`: `mStayOn=true`, `mIsPowered=true`, `mPlugType=1`. (2) With `screen_off_timeout=6000` + 60 s without interaction + launcher in foreground + zero wake locks: `mState=ON`, `mWakefulness=Awake`, `mCurrentDream=null`, zero dream/sleep logs — the timeout was ignored while `mStayOn=true`. (3) **Decisive test:** `settings put global stay_on_while_plugged_in 0` (→ `mStayOn=false`) + `UndimDetectorWakeLock` expiry (`REL` log at 17:08:09) → **10 s later**: `mWakefulness=Dreaming`, `mCurrentDream=DreamRecord{... name=ComponentInfo{dev.brutal.artinframe/dev.brutal.artinframe.dream.ArtDreamService}}` and logcat 17:08:19: `DreamManagerService: Entering dreamland` → `PowerManagerService: Dreaming...` → `DreamController: Starting dream: ... reason='power manager request'` → `DreamActivity` shown at +192 ms. Dream-screen capture: `logs/tvbox-debug-2026-12-29/dream-auto-start-evidence.png` (gitignored).
**Confirmation by idle polling (2026-12-29):** after the device fix, a background poller (every 30 s, ≤14×) observed the box go idle and the dream **start automatically** after ~390 s of polling — `mCurrentDream` matched `ArtDreamService` and the screen was captured to `logs/tvbox-debug-2026-12-29/dream-5min-proof.png` (gitignored). This confirms end-to-end that, with `stay_on_while_plugged_in=0`, the idle timeout summons the dream on its own. User confirmation (leaving the box idle) remains the final gate before commit.
**Fix applied (device state; no app code change):** `settings put global stay_on_while_plugged_in 0` on the box. The box was left in the functional state: `stay_on_while_plugged_in=0`, `screen_off_timeout=300000` (5 min — the user's choice in the picker), `screensaver_components` unchanged (`dev.brutal.artinframe/...ArtDreamService`). The app did not change: the service is correct in the manifest and starts immediately when the system summons it (`reason='power manager request'`). No new suite test — there was no code change; the verification is the decisive on-device test above. YouTube TV was force-stopped during the tests (it held a screen wake lock); it restarts when the user opens it.
**Supersede of the R92–96 partial note:** the claim "trigger by `screen_off_timeout` did NOT fire the dream on this firmware" was incomplete — the firmware does fire the dream on idle **yes**; the trigger was blocked by stay-on + wake locks, not by a firmware limitation.
**Implication for support/documentation:** when the screensaver does not start on idle, check (1) "do not turn off screen while connected" (developer option / `stay_on_while_plugged_in`) and (2) apps holding a screen wake lock (e.g.: YouTube TV during playback — expected behavior of video apps). Candidate for a troubleshooting note in the README (English as the primary language — see the language-cleanup pending item in `docs/STATUS.md`).
**Encoding finding (fixed in this session):** the "Rounds 92–96" paragraph at the end of this file had mojibake (corrupted characters, e.g. "usuârio" instead of "usuário") — recorded with the wrong encoding in a previous session; repaired to clean UTF-8 alongside the language normalization (4 `→` arrows restored; no content changed).

## Rounds 97–98 — idle confirmation + adapt-mode shift + baroque fold symmetry (2026-12-30, approved by the user)

**Idle verification — user confirmed (2026-12-30):** "tested, it worked this time" — with `stay_on_while_plugged_in=0` the dream starts on its own after idle; closes the 2026-12-29 debug (evidence above + `dream-5min-proof.png`).

**Round 97 — adapt mode exposed the RF-12 pixel shift (user report: "with the frame adapted to the artwork, every artwork has its left side badly cut, showing the black background"):** reproduced on tvbox with adapt ON (`logs/tvbox-debug-2026-12-30/adapt-current.png`): a flat (22,17,8) stripe = `WALL_EDGE` (0xFF161208) runs the full height of the opening's left edge (x=88–90) while the right edge has the painting touching the clip exactly (x=1831); top/bottom clean. Mechanism: `ArtworkLayer` offsets the artwork ±3 px (`SHIFT_OFFSETS`, first cycle `dx=+3`) inside the opening; in adapt the opening is exactly the artwork rectangle, so the strip left behind shows the gallery-wall edge. The 16:9 comparison (`169-current.png`) shows the same mechanism as a 7 px pillarbox asymmetry (left 267 px vs right 260 px). **Fix (user chose "pause the shift in adapt"):** pure policy `SlideshowState.effectivePixelShift(adaptActive)` gates the shift in `ArtworkLayer`; unit test `pixel_shift_paused_while_frame_adaptation_is_on`; matrix **55 unit 0 failures** (ktlint/lint/assemble green).

**Round 98 — baroque fold asymmetric about the rail mirror axis in 16:9 (user report: "the more protruding details of the frame, located more toward the center"):** pixel analysis of the top rail (`169-toprail.png`): mirror about x=960 — band mean diff **27.12/255**, max 67.41 (x=528); seams at 352/704/1056/1408/1760 have no mirrored counterparts (1920 px = 5.454 tiles → last tile cut mid-motif). In adapt it looked symmetric only when the assembly width happened to be an integer multiple of the tile. **Fix (user approved "anchor the fold at the rail center"):** `drawTiledSection` tiles from the rail center outward on both sides; the half beyond the center uses the flipped variants with swapped parity (`flip(flip(x)) == x`); fold continuity and axis symmetry preserved in every geometry. **Measurement after** (`169-toprail-after.png`): mean **0.62/255**, max 2.20; luminance protrusions self-mirrored; comparison sheet `fold-compare-center.png`. Release APK (both fixes) installed on tvbox; user approved 2026-12-30; version bumped to 1.0.1 (versionCode 3).

**Device caveat found in rounds 97–98 (not an app bug):** the app holds no wake lock (grep: no `PowerManager` use). However the system `UndimDetectorWakeLock` (uid 1000, system_server) **leaks** when a dream is interrupted mid-run (activity launch / force-stop), keeping the screen bright and blocking subsequent idle triggers (`mWakefulness=Awake`, no `Entering dreamland` in logcat); cleared by **rebooting the box** (verified: 0 locks after reboot, trigger works again). Recorded in the READMEs' troubleshooting sections (EN + pt-BR).