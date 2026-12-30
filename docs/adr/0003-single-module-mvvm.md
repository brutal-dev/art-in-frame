# ADR-0003 — Single Gradle module with internal layers (vs multi-module)

**Date:** 2026-12-22 · **Status:** Accepted (Stage 3, pending user approval)
**Context:** the project is a mid-size TV app (dream + home + hub + 4 submenus + data/cache). The skill requires "the simplest architecture that meets the RNFs".
**Decision:** **single module** `app` with packages `ui`, `dream`, `domain`, `data` (+ `curation/` outside the APK). Unidirectional dependency: `ui`/`dream` → `domain` ← `data`; `domain` in pure Kotlin (JVM-testable).
**Rationale:** no requirement for reuse in other apps or independent build variants; multi-module would add build/graph overhead without MVP gain; internal layers already provide testability (unit tests of `domain`/`data` on JVM) and clear dependency direction.
**Rejected alternatives:** multi-module (`:core`, `:data`, `:ui`, `:dream`) — build complexity without a requirement; monolithic single module without layers — would lose `domain` testability.
**Consequences:** if the project grows (new apps/platforms), extract modules with boundaries already defined by the packages.
