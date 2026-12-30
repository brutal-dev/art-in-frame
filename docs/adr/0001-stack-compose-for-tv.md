# ADR-0001 — Stack: Kotlin + Jetpack Compose for TV (vs Views + Leanback)

**Date:** 2026-12-22 · **Status:** Accepted (Stage 3, pending user approval)
**Context:** Android TV / Google TV with dream service + D-pad-navigable settings screens; the platform's official profile recommends Compose for TV (`tv-material`/`tv-foundation`); Leanback (Views) is the legacy alternative.
**Decision:** Kotlin 2.5.0 + Compose 1.13.1 + `androidx.tv:tv-material` 1.1.0 / `tv-foundation` 1.0.0; MVVM + unidirectional flow; Gradle Kotlin DSL.
**Rationale:** first-class D-pad focus and indication (Surface/cards/chips/switch); a single UI language for dream and settings; Coil 3 and DataStore integrate without a custom layer; profiles/versions verified against official sources (developer.android.com, kotlinlang.org).
**Rejected alternatives:** Views + Leanback 1.2.0 (two UI languages, manual focus — would only make sense in an existing app); KMP/Flutter (no mobile app to reuse; focus/D-pad risky).
**Consequences:** minSdk 21 risk (RNF-05) vs modern AndroidX to be verified in Stage 4 (ADR-0005); AGP/Gradle/JDK versions pinned in the lockfile in Stage 4.
