# ADR-0004 — Image cache: Coil 3 with LRU DiskCache (vs OkHttp + custom cache)

**Date:** 2026-12-22 · **Status:** Accepted (Stage 3, pending user approval)
**Context:** RNF-09 requires a persistent 150–500 MB disk cache with LRU eviction and zero I/O on the main thread; RF-10 requires offline fallback layers; RNF-02 requires downsample at decode.
**Decision:** **Coil 3** (`coil-compose`): `AsyncImage` with automatic downsample to display size (RF-09 cap), `ImageLoader.Builder` with configurable `DiskCache.Builder.maxSizeBytes` (150–500 MB) and native LRU policy; networking via Coil's OkHttp module on coroutines.
**Rationale:** eliminates a custom network/cache layer (simplicity); downsample and LRU already solve RNF-02/RNF-09; `cacheKey` per artwork `id` gives a deterministic fallback layer (RF-10).
**Rejected alternative:** OkHttp + manual LRU cache + Glide — more code, more bug surface in threading/eviction, no gain.
**Consequences:** disk limit configurable via `SettingsRepository`; eviction tests with a large fixture in `src/test/resources`; Coil version pinned in the lockfile in Stage 4.
