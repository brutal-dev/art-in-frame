# Stage 8 — Deploy (DevOps)

**Date:** 2026-12-26 · **Skill:** `sdlc-devops` · **Inputs:** `docs/03-arquitetura.md`, `docs/06-testes.md` (matrix §3), `docs/07-seguranca.md`, profile `sdlc-arquitetura/stacks/android-tv.md` §"Distribution".

**Nature:** pure Android TV client (open source, no server). "Deploy" here = **artifact publication** (GitHub Release); there is no own server to deploy. **Update 2026-12-28:** the CI pipeline was **removed from the project and the CI/CD track was declared NOT applicable by user decision** ("leave CI out of this project, it's not needed") — publication becomes **manual** (§3) and the quality gate is the local test matrix (§1 / `docs/06-testes.md` §7.3). Skill rule: **no production/deploy action without user confirmation** — that's why no Release was created in this stage (pending §6).

---

## 1. Pipeline (`.github/workflows/ci.yml`)

> **Removed on 2026-12-28 (user decision):** the workflow no longer exists; the table below is a historical record of the pipeline that existed until then. Current gate = local matrix (`testDebugUnitTest`, `ktlintCheck`, `lintDebug`, `jacocoTestReport`, `assembleDebug`).

Matrix order (`docs/06-testes.md` §3), with failure at any step blocking the following ones (`needs`):

| # | Job | Command | When it runs |
|---|---|---|---|
| 1 | `ktlint` | `./gradlew ktlintCheck` | push/PR/tag |
| 2 | `unit` | `./gradlew testDebugUnitTest` | push/PR/tag |
| 3 | `android-lint` | `./gradlew lintDebug` | push/PR/tag |
| 4 | `connected` | `./gradlew connectedDebugAndroidTest` (TV emulator 1080p API 30, `ReactiveCircus/android-emulator-runner@v2`) | **tag / dispatch / weekly schedule** (not on push/PR — minutes budget; KVM only on larger runners) |
| 5 | `coverage` | `./gradlew jacocoTestReport` + **LINE gate domain+data ≥ 70%** | push/PR/tag |
| 6 | `dependency-audit` | `python3 scripts/osv-audit.py` (OSV; replaces dependency-check without NVD key — `docs/07-seguranca.md` F-03) | push/PR/tag |
| 7 | `build` | `assembleDebug` + `bundleRelease` (signed **if** key secrets present; otherwise unsigned) + artifact upload (14-day retention) | push/PR/tag |
| 8 | `publish` | GitHub Release with APK+AAB via `gh release create` | **tag `v*` only** |

- Java 17 (Temurin), Gradle cache (`gradle/actions/setup-gradle@v5`), checkout `@v6`.
- `concurrency` cancels obsolete runs of the same ref.
- Minimal permissions: `contents: read` by default; `contents: write` only in the `publish` job.

## 2. Cost (before creating resources — skill rule)

- **CI removed (2026-12-28, user decision):** no Actions cost (no workflow exists); gate = local matrix (developer machine) + manual OSV audit (`scripts/osv-audit.py`). Historical record below (pipeline that existed until 2026-12-28):
- **GitHub Free, private repository:** 2,000 Actions min/month + 500 MB artifacts (github.com/pricing). Jobs 1–3, 5–7 ≈ 3–6 min each with cache; job 4 ≈ 10–15 min.
- If the repo becomes **public**, minutes and storage are unlimited (larger Linux runners available).
- No external infrastructure created in this stage (no server, no paid CDN). Remote catalog (F-05) = decision §6.

## 3. How to publish

1. **Release signing (F-04):** the key **never** enters the repository. With CI removed (2026-12-28), signing uses **local gradle properties** (`app/build.gradle.kts`: `AIF_KEYSTORE` = keystore path, `AIF_KEYSTORE_PASSWORD`, `AIF_KEY_ALIAS`, `AIF_KEY_PASSWORD`), passed via local `gradle.properties` (gitignored) or `-P` on the command line. Without the properties, `bundleRelease` comes out **unsigned** — acceptable for a debug sideload APK, **not** for Play.
   - Generate the key locally (outside the repo): `keytool -genkeypair -v -keystore release.jks -alias art-in-frame -keyalg RSA -keysize 2048 -validity 10000`. **Never commit `release.jks`** (verified in Stage 7: history scan = 0 key files).
2. **Tag and Release (manual after CI removal, 2026-12-28):** run the local matrix (§1) + `python scripts/osv-audit.py` (dependency audit — replaces the OSV job of the removed CI; see `docs/07-seguranca.md` §9.3) → `git tag v0.x.y && git push origin v0.x.y` → create the GitHub Release manually (`gh release create v0.x.y <apk> <aab>` or GitHub UI) with `app-debug.apk` + `app-release.aab`.
3. **Rollback:** `gh release delete v0.x.y --cleanup-tag` + delete the tag (`git push origin :refs/tags/v0.x.y`); for code: `git revert` + new tag. Artifact: rebuild from the previous tag (local matrix + `bundleRelease`) or re-upload the previous artifact, if available locally (no CI artifact retention after 2026-12-28).
4. **Restoration test:** clone the clean repo (`git clone`), run `./gradlew testDebugUnitTest bundleRelease` and compare the AAB SHA-256 with the one recorded in the **release notes** (manual — there is no pipeline log anymore). **Pending:** first real Release (production action — requires user confirmation, §6).

## 4. Backup

- **Code/history:** GitHub itself (remote repo) is the backup; annotated tag `v0.1.0` already published (points to the root `d8e1102`, valid after the history rewrite to English on 2026-12-28 — the remote is the source of truth).
- **Artifacts:** GitHub Release assets (permanent — manual upload; no CI artifact retention after the pipeline removal on 2026-12-28).
- **Secrets:** only outside the repo (local release keystore, gitignored); nothing in the repo (verified in Stage 7: rewritten history scan = 0).

## 5. Monitoring and alerts

- **No telemetry in the app** (RNF-07 zero personal data — product decision): no server health check nor embedded crash reporting.
- Active monitoring = **GitHub** (repo Releases/tags + notifications); no CI/CD after 2026-12-28 (no workflows whose failures could alert).
- HTTPS/abuse: when the remote catalog (F-05) exists, host it on a CDN with HTTPS by default (GitHub Pages/raw are already HTTPS); no WAF needed (public static file, no mutation).

## 6. User decisions (2026-12-26, together with the Stage 8 approval)

> **Update 2026-12-28:** the decisions below remain valid, except the CI part — the pipeline was **removed and the CI/CD track declared NOT applicable** to the project; the repository will become **public** (personal portfolio — user decision).

1. **Distribution channel: GitHub Releases** (sideload APK — open-source standard, free; manual publication §3 after the CI removal). Play (AAB + dev account + testing tracks) and F-Droid stay as future options.
2. **Repo: will be made public** (user decision 2026-12-28 — personal portfolio). Rename (repo/package) is a future user decision.
3. **Release key: keep unsigned for now.** Procedure to activate when it makes sense: §3.1 (generate `release.jks` outside the repo + local gradle properties).
4. **Remote catalog (F-05): blocked by the private repo** — release asset and `raw.githubusercontent` require authentication the app doesn't have; GitHub Pages requires a public repo. Deferred until the repo becomes public (or the user provides a host). App-side hardening already prepared in Stage 7 (`res:`/`https://` whitelist).
5. **Verification on physical device** (RNF-01 re-measurement, system dream trigger, advanced D-pad): runbook §7, execution on the user's device.
6. **Real rollback: first Release** (production action with separate confirmation — user approved deferring the test to that moment).

## 7. Physical-device verification runbook (user)

```bash
adb connect <TV-IP>:5555                # or USB
adb install -r app/build/outputs/apk/debug/app-debug.apk
# 1. Launcher: app appears on the TV home (LEANBACK_LAUNCHER) and opens in landscape.
# 2. Dream: System settings > Screen saver > "Art in Frame"; wait for one cycle.
# 3. D-pad: home → hub → submenus → Back navigation with the physical remote.
# 4. RNF-01: time the opening of the 1st artwork (network) and the next switch (cache); matrix target.
# 5. RF-13/RF-04: caption and scrim visible at 3 m; pixel-shift after 30 min; dim after 60 min.
```

## 8. First real pipeline execution (2026-12-26)

Run **52040509815** (commit `b0c8a21`, push to `main`), real output:

| Job | Result | Duration |
|---|---|---|
| `ktlint` | ✓ | 37 s |
| `unit` | ✓ (44 tests) | 56 s |
| `coverage` | ✓ LINE gate ≥ 70% | 47 s |
| `android-lint` | ✓ | 45 s |
| `dependency-audit` | ✓ OSV 0 vulns | 10 s |
| `build` | ✓ APK + AAB **unsigned** (`::notice::` expected without secrets) | 5 m 43 s |
| `connected` | — skipped on push (by design: tag/dispatch/weekly) | — |
| `publish` | — skipped on push (tag `v*` only) | — |

Recorded iterations (real failures fixed in the pipeline):
- Run 51899406415: `ktlintCheck` exit 126 — `gradlew` without the execution bit in git → fixed in `429122f` (`git update-index --chmod=+x gradlew`).
- Run 52039800852: coverage gate `FileNotFoundError` — the JaCoCo XML comes out as `jacocoTestReport.xml` (task name), not `report.xml` → fixed in `b0c8a21` (gate accepts both names).

## 9. Stage exit criteria

- Repeatable deploy from the repository: ✔ pipeline **green in a real execution** (§8: run 52040509815 — ktlint, unit, coverage, lint, OSV, build) + matrix commands green locally.
- Rollback tested: **procedure documented (§3.3–3.4); real test pending the first Release** (production action — awaits user confirmation; no Release created in this stage).
- Active monitoring: ✔ pipeline + GitHub notifications; no telemetry in the app by RNF-07 decision.
- `docs/08-deploy.md` published: ✔.
