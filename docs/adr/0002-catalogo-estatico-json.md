# ADR-0002 — Q4: static JSON catalog on a CDN (vs direct integration with museum APIs)

**Date:** 2026-12-22 · **Status:** Accepted (Stage 3, pending user approval) — resolves the Q4 question from `docs/01-requisitos.md` §9
**Context:** requirements premise P1 recommends an offline pre-curation script generating a static JSON catalog on a CDN; the alternative is the app integrating directly with the 3 APIs (Art Institute of Chicago, The Met, Rijksmuseum) at runtime.
**Decision:** **static JSON catalog on a CDN** + a copy embedded in the APK as fallback; offline curation script (`curation/`) with source adapters; the app never calls a museum API at runtime.
**Rationale:** (1) The Met API is **discontinued (HTTP 410)** and the AIC API came back **empty** in the Stage 2 verification (round 18) — direct integration is born broken; (2) latency and bandwidth on TV (RNF-01/09) are lower with a curated document; (3) offline curation guarantees RN-02/RN-04 (PD/CC0 + aspect ratio 1.3–2.1) before publication; (4) offline-first: the 3-layer fallback (RF-10) is trivial with a single document + embedded copy; (5) no API key in the app (RNF-06).
**Rejected alternative:** direct API integration at runtime — depends on dead/empty APIs, exposes keys in the client and violates the simplicity principle (custom cache + retry queue without a requirement).
**Consequences:** catalog update = new `catalog.json` deploy on the CDN (curation process in Stage 8); versioned schema (`schemaVersion`) for non-breaking evolution.
