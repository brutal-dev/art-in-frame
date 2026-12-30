# ADR-0006 — Adapting the `sdlc-backend` skill to a pure-client project (no HTTP/DB)

**Date:** 2026-12-22 · **Status:** Accepted with user decision (2026-12-22)
**Context:** the `sdlc-backend` skill assumes a backend with HTTP routes, a database and authentication. The approved architecture (Stage 3, ADR-0003 + `docs/contrato-api.md`) is a **pure-client Android TV app**: it exposes no HTTP API, has no database (DataStore preferences + image LRU cache) and no accounts/roles. Moreover the development environment **had no Android SDK** (JDK 25 + Gradle 9.9.3 present).
**Decision (adapting the skill's steps):**
- Step 3 ("separate HTTP input, business rule and data access") → equivalent: **input** = JSON catalog parse/validation + preferences; **business rule** = pure `domain` (SlideshowController, SelectionPolicy, RenderSpec); **data access** = `data` (CatalogRepository, ImageRepository/Coil, SettingsRepository).
- Step 4 ("validate all input; parameterized queries") → equivalent: catalog schema validation at parse (aspect ratio 1.3–2.1, period/license enums, `schemaVersion`); no SQL (no database).
- Steps 5/7/8 (auth, secrets, migrations) → **n/a** by design: no routes (auth n/a); secrets only in the curation CI (RNF-06) without `.env` in the repo; migrations n/a (Stage 3 matrix).
- Step 2 ("set up CI before the first slice") → **full CI stays in Stage 8** (devops); in this stage the matrix commands run **locally** with real output shown (lint/test/coverage/build).
- Environment: the user decided (2026-12-22) to **install the Android SDK now** (commandlinetools + platforms;android-36 + build-tools;36.0.0), with a JDK 21 fallback if AGP does not accept JDK 25.
**Consequences:** the Stage 4 exit criterion becomes: slices F1–F3 completed, JVM unit/integration tests passing with real output, lint and Android build passing; catalog contract respected (`docs/contrato-api.md`).
