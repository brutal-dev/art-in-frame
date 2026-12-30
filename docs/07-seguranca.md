# Stage 7 — Security

**Date:** 2026-12-26 · **Skill:** `sdlc-seguranca` · **Inputs:** `docs/03-arquitetura.md` §7 (STRIDE), `docs/01-requisitos.md` (RNF-06/RNF-07), **OWASP Top 10:2025** (top10.owasp.org, checked on 2026-12-26), ASVS as review checklist.

**App nature:** pure Android client (TV screensaver) — **no server, no HTTP API, no accounts, no database**. Server items (CORS, rate limiting, HTTP headers, session/authentication) are **N/A** and justified in §4. Malicious-input tests were executed **only in the owned environment** (repository + `tvtest` emulator), per the skill rule.

---

## 1. Scope and method

1. Verification of each STRIDE modeling mitigation (`docs/03-arquitetura.md` §7) — §3.
2. Code review against OWASP Top 10:2025 with ASVS as checklist — §4.
3. Vulnerable dependencies (RNF-07) + secrets in code and history — §2.
4. Malicious-input testing in the authorized (owned) environment — §6.
5. Findings record with severity, evidence, fix and re-test — §5.

## 2. Collected evidence (commands and real output, 2026-12-26)

| Verification | Command / source | Result |
|---|---|---|
| Dependency vulnerabilities | `POST https://api.osv.dev/v1/query` (`Android` and `Maven` ecosystems) for the **12 direct dependencies** of `app/build.gradle.kts` | **0 vulnerabilities** in all (table §2.1) |
| Dependabot alerts (GitHub) | `gh api repos/brutal-dev/art-in-frame/dependabot/alerts?state=open` | **HTTP 403 — "Dependabot alerts are disabled for this repository"** → alert disabled on the repo; OSV used as alternative (§5 F-03) |
| OWASP dependency-check | User decision 2026-12-26 (deferred to this stage). Official docs (github.com/dependency-check/DependencyCheck): since **9.0.0 (jan/2024)** it uses the **NVD API**; API key **"Highly Recommended"**; without a key, rate limit ≈ 1 request/8 s → initial sync unviable | **Not executed without NVD key** (§5 F-03); OSV alternative + recommendations |
| Secrets in history | `git grep -I -n -E "(AKIA[0-9A-Z]{16}\|ghp_[A-Za-z0-9]{36}\|github_pat_[A-Za-z0-9_]{20}\|sk-[A-Za-z0-9]{20}\|BEGIN (RSA\|EC\|OPENSSH )?PRIVATE KEY)" $(git rev-list --all)` | **0 occurrences** in all revisions |
| Key files in tree | `git ls-files \| grep -E "\.(jks\|keystore\|pem\|p12\|pfx\|key)$"` | **0 files** |
| Logs in app | `grep -E "Log\.\|println\|print\(\|Timber\|android\.util\.Log" app/src/main` | **0 occurrences** (RNF-07: nothing leaks; A09 N/A) |
| Permissions and exports | `app/src/main/AndroidManifest.xml` | Only **`INTERNET`** (RNF-06); minimal exports (§3) |

### 2.1 OSV — direct dependencies (all with 0 vulns)

| Dependency | Version | OSV (Android/Maven) |
|---|---|---|
| androidx.core:core-ktx | 1.13.1 | 0 / 0 |
| androidx.activity:activity-compose | 1.9.2 | 0 / 0 |
| androidx.compose.ui:ui | 1.13.1 | 0 / 0 |
| androidx.compose.foundation:foundation | 1.13.1 | 0 / 0 |
| androidx.compose.material3:material3 | 1.5.0 | 0 / 0 |
| androidx.tv:tv-material | 1.1.0 | 0 / 0 |
| androidx.tv:tv-foundation | 1.0.0 | 0 / 0 |
| io.coil-kt.coil3:coil-compose | 3.7.0 | 0 / 0 |
| io.coil-kt.coil3:coil-network-okhttp | 3.7.0 | 0 / 0 |
| org.jetbrains.kotlinx:kotlinx-serialization-json | 1.13.0 | 0 / 0 |
| org.jetbrains.kotlinx:kotlinx-coroutines-android | 1.11.0 | 0 / 0 |
| androidx.datastore:datastore-preferences | 1.3.0 | 0 / 0 |

## 3. STRIDE verification (`docs/03-arquitetura.md` §7)

| Threat | Planned mitigation | Verification in code (evidence) |
|---|---|---|
| **S**poofing (CDN ↔ app) | HTTPS only; schema validation; embedded fallback | **Validated + hardened (F-02):** `CatalogModels.toDomainOrNull` now restricts image references to `res:` or `https://` (rejects `file://`, `content://`, `http://`); `CatalogRepository.parseCatalog` validates schemaVersion and excludes invalid artworks individually (RN-02/RN-04); RF-10/RN-07 fallback tested (`CatalogRepositoryTest`). Remote CDN fetch = Stage 8 (scheme already hardened). |
| **T**ampering (APK; cache) | Release signing in CI; schema + decode limit; LRU | **Partial:** release signing = Stage 8 (F-04, debug keystore until then); decode limited by `ImageRequest.size` (RF-09, F6) and LRU cache with ceiling (`ImageLoaderFactory` 300 MB default); cache stores **only public image bytes**. |
| **R**epudiation | No telemetry/server | **Validated:** 0 logs in code (§2); no analytics/telemetry dependency in `build.gradle.kts`. |
| **I**nformation disclosure | Secrets only in the CI manager; cache only public bytes; minimal permission | **Validated:** secrets scan in history and tree = 0 (§2); cache in `cacheDir` with image bytes only; manifest with `INTERNET` only. |
| **D**enial of service | 3 fallback layers (RF-10/RNF-03) | **Validated:** `CatalogRepository.resolve` (Remote → Embedded → Unavailable) covered by unit test; parse failure never crashes the app (A10). |
| **E**levation of privilege | Sandbox; no root; `INTERNET` + dream/launcher | **Validated:** manifest exports only `ArtDreamService` (protected by system permission `BIND_DREAM_SERVICE`) and `MainActivity` (mandatory launcher); no content provider; `allowBackup=false`. |

## 4. OWASP Top 10:2025 — review with ASVS as checklist

| # | Risk | Status | Evidence / justification |
|---|---|---|---|
| A01 | Broken Access Control | **OK** | Minimal exports (§3); no provider/intent with sensitive data; app data isolated in the sandbox (no storage permission). |
| A02 | Security Misconfiguration | **Fixed (F-01)** | `allowBackup=false`; **`usesCleartextTraffic="false"` added** (API 24–27 allowed cleartext by default; 28+ already blocks at targetSdk 36). No unnecessary `networkSecurityConfig`. |
| A03 | Software Supply Chain Failures | **Accepted limitation (F-03)** | Exact versions pinned in `build.gradle.kts`; OSV 0 vulns; `NOTICE.md` for assets. Gaps: Dependabot disabled on the repo; dependency-check without NVD key unviable now → Stage 8 (CI + Dependabot/key). |
| A04 | Cryptographic Failures | **N/A OK** | App stores no secrets nor sensitive data; cache = public bytes; DataStore stores only UI preferences (RNF-09). No custom cryptography needed. |
| A05 | Injection | **Fixed (F-02) + limited** | No SQL/WebView/code eval; typed JSON parse + domain validation; **image scheme whitelist** (`res:`/`https://`) with regression test. Remote fetch response size limit = Stage 8 (F-05). |
| A06 | Insecure Design | **OK** | STRIDE model (§3); layered fallbacks; **zero personal data** by design (RNF-07/LGPD). |
| A07 | Authentication Failures | **N/A** | No accounts, no server, no session. |
| A08 | Software or Data Integrity Failures | **Partial (F-04)** | schemaVersion gate + per-artwork validation at parse; **release signing pending (Stage 8)** — debug keystore until then. |
| A09 | Security Logging and Alerting Failures | **N/A OK** | No logs (nothing leaks); offline client with no server to alert. |
| A10 | Mishandling of Exceptional Conditions | **OK** | Parse/catalog failure → fallback chain, never an error screen (tested: malformed/future/null); image load failure does not interrupt the slideshow (RF-09 "no visible error"). |

## 5. Findings, fixes and re-test

| ID | Severity | Finding | Fix | Re-test |
|---|---|---|---|---|
| **F-01** | Low | Cleartext HTTP allowed by default on API 24–27 (minSdk 24); future target could downgrade to HTTP | `android:usesCleartextTraffic="false"` in the manifest | Build + 44 unit tests + connected green (§6) |
| **F-02** | Low | Unrestricted image URL scheme at parse: a malicious/compromised remote catalog could point Coil to `file://`, `content://` or `http://` | Whitelist `res:`/`https://` in `ArtworkDto.toDomainOrNull`; artwork with an unsafe scheme is excluded | New test `catalogo_rejeita_obras_com_esquema_de_imagem_nao_seguro` (file/content/http rejected; https accepted) — 44/44 green |
| **F-03** | Info (limitation) | OWASP dependency-check unviable without NVD key (initial sync with rate limit ~8 s/request); Dependabot disabled on the repo | Alternative executed: OSV (0 vulns, §2.1). Recommendations: **enable Dependabot alerts** (user, Security tab) or **NVD key in CI (Stage 8)** | — (risk acceptance pending user) |
| **F-04** | Info (limitation) | Release signed with **debug** keystore until Stage 8 (STRIDE T) | Stage 8: release key in CI secrets + AAB signing | — (Stage 8) |
| **F-05** | Info (limitation) | Remote catalog fetch (CDN) does not exist yet (`resolve(null, embedded)`); when enabling in Stage 8: require HTTPS on the catalog URL + response size limit | Image-side hardening already anticipated (F-02) | — (Stage 8) |
| **F-06** | Info (fixture fix) | Fixture `catalog-embedded.json` used `asset://`, a scheme the app **never resolved** (dead data); the real embedded catalog uses `res:` | Fixture aligned with the real catalog (`res:starter_temeraire`) | `resolve_prefere_remoto_e_cai_para_embutido` green |

**Consolidated re-test (post-fixes, 2026-12-26):** `testDebugUnitTest` **44 tests, 0 failures** (43 previous + 1 new); `connectedDebugAndroidTest` green on `tvtest(AVD) - 11`; `lintDebug` **0 errors / 14 warnings** (same Stage 6 baseline, none from app code); debug APK reinstalled on the emulator after connected.

## 6. Malicious-input testing (authorized environment = own)

- **Malicious image schemes** (`file://`, `content://`, `http://`): rejected at parse — regression unit test (§5 F-02).
- **Malformed JSON / future schemaVersion / null:** layered fallback without visible error — existing tests (`json_malformado_e_fatal_para_fallback`, `schema_version_futuro_e_fatal_para_fallback`, `resolve_prefere_remoto_e_cai_para_embutido`).
- **Individually invalid artwork** (aspect ratio, period, license outside PD/CC0): excluded without taking down the catalog — `parse_valido_mantem_obras_validas_e_exclui_invalidas`.
- **Access to another user's resources:** no provider/storage permission; cache isolated in `cacheDir`; `allowBackup=false` — verified via manifest (§3).
- Not executed: attacks on third parties, DoS, remote fuzzing (CDN fetch = Stage 8).

## 7. Remaining risks (user acceptance pending)

1. **F-03** — no NVD-based SCA running locally (Dependabot disabled; dependency-check without NVD key). Partial mitigation: OSV clean today + recommendations for Stage 8.
2. **F-04** — debug release signing until Stage 8.
3. **F-05** — remote catalog fetch pending (Stage 8), with hardening already prepared.
4. Verifications on **physical device** (RNF-01, system dream, advanced D-pad) = Stage 8, as in Stage 6.

## 8. Mandatory note

> This review was conducted by AI with checklists (OWASP Top 10:2025, ASVS, STRIDE) and reproducible evidence. **It does not replace a professional pentest** before public publication of the repository/apk.

## Exit criteria

- No open **high or critical** failure: ✔ (F-01/F-02 fixed and re-tested; other findings = recorded limitations/risks).
- Remaining risks accepted by the user: **pending approval in this session** (§7).

---

## 9. Re-review — 2026-12-28 (deltas: R57–87, CI removal, history rewrite, public repo)

**Scope:** changes since the 2026-12-26 review — rounds R57–87 (D-pad focus, `AifDialog`, HD frames, home stack, material options), 18-artwork catalog (R62), HD assets (R59/R65–81), **CI removal** (user decision: "leave CI out of this project, it's not needed"), **commit history rewrite to English** + force-push, repository becoming **public** (personal portfolio).

### 9.1 Evidence (commands and real output, 2026-12-28)

| Verification | Command / source | Result |
|---|---|---|
| Strict secrets scan on the **rewritten** history (43 commits) | `git grep -I -n -E "(AKIA…\|ghp_…\|github_pat_…\|sk-…\|xox…\|BEGIN … PRIVATE KEY\|AIza…\|ya29.)"` on each rev of `git rev-list main` | **0 occurrences** |
| References to secret **names** (not secrets) | `AIF_KEYSTORE` (gradle property check in `build.gradle.kts`) and `secrets.AIF_KEYSTORE_BASE64` (`ci.yml` already removed, present in history) | **Harmless** — names only; values never committed (standard practice) |
| Key files in tree | `git ls-files \| grep -E "\.(jks\|keystore\|pem\|p12\|pfx\|key)$"` | **0 files** |
| Logs in app (case-sensitive) | `Select-String -CaseSensitive "Log\.[dviwe]\(\|println\(\|Timber\|android\.util\.Log"` in `app/src/main` | **0 occurrences** (RNF-07/A09 valid) |
| Manifest | no change since the review | only `INTERNET`; `allowBackup=false`; `usesCleartextTraffic=false`; dream = `BIND_DREAM_SERVICE`; `MainActivity` = launcher |
| R62 catalog (18 artworks) | parse of `assets/starter-pack/catalog.json` | schemes **100% `res:`**; licenses **100% PD**; F-02 whitelist intact (`isSafeImageRef` — `CatalogModels.kt:77`) |
| Dependencies | `git log -- app/build.gradle.kts` | **unchanged** since the review (§2.1 table still valid) |
| OSV **manual** (replaces the removed CI job) | `python scripts/osv-audit.py` | **0 vulnerabilities** in the 13 direct dependencies |
| LAN IP in committed files | `git grep -E "10\.0\.0\.[0-9]+\|192\.168\.[0-9]+\|172\.(16-31)\.[0-9]+"` | **1 occurrence** → fixed (**F-07**) |

### 9.2 Re-review finding

| ID | Severity | Finding | Fix | Re-test |
|---|---|---|---|---|
| **F-07** | Low → **fixed** | LAN IP of the tvbox (masked here: `10.0.0.x:5555`) committed in `docs/09-audit-tvbox.md` — the repository will become public (portfolio) | Replaced by a generic description ("connected via adb on the user's LAN — IP not recorded in the repo"); the IP was also masked in this table | IP-range scan in the working tree = **0** (after masking this table) |

### 9.3 Impact of the CI removal on the findings

- **F-03:** the "NVD key in CI" recommendation lost its object; `scripts/osv-audit.py` remains for **manual** execution (re-run on 2026-12-28 = 0 vulns). Risk acceptance unchanged.
- **F-04:** release signing via CI secrets → **manual** procedure (`docs/08-deploy.md` §3); keystore stays outside the repo; debug keystore until signing.
- **A03 (supply chain):** the automatic OSV gate in CI no longer exists → manual audit enters the **Release checklist** (`docs/08-deploy.md` §3 step 2).
- **A08 (integrity):** unchanged (partial, F-04).

### 9.4 Re-review exit criteria

- No open **high or critical** failure: ✔ (F-07 fixed and re-tested; R57–87 deltas are UI/render — no new network/permission surface; manifest, whitelist and parse unchanged).
- Remaining risks: F-03/F-04/F-05 (acceptance unchanged) + F-07 (fixed). **Pending user approval.**
- §8 note in force: AI review **does not replace a professional pentest** — more relevant now that the repo becomes public.
