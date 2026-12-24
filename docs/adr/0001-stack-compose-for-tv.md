# ADR-0001 — Stack: Kotlin + Jetpack Compose for TV (vs Views + Leanback)

**Data:** 2026-12-22 · **Status:** Aceito (Etapa 3, aguardando aprovação do usuário)
**Contexto:** Android TV / Google TV com dream service + telas de configuração navegáveis por D-pad; perfil oficial da plataforma recomenda Compose for TV (`tv-material`/`tv-foundation`); Leanback (Views) é a alternativa legada.
**Decisão:** Kotlin 2.5.0 + Compose 1.13.1 + `androidx.tv:tv-material` 1.1.0 / `tv-foundation` 1.0.0; MVVM + fluxo unidirecional; Gradle Kotlin DSL.
**Justificativa:** foco D-pad e indication de primeira classe (Surface/cards/chips/switch); uma única linguagem de UI para dream e settings; Coil 3 e DataStore integram sem camada própria; perfis/versões verificados em fonte oficial (developer.android.com, kotlinlang.org).
**Alternativas rejeitadas:** Views + Leanback 1.2.0 (duas linguagens de UI, foco manual — só faria sentido em app existente); KMP/Flutter (sem app mobile a reaproveitar; foco/D-pad arriscado).
**Consequências:** risco minSdk 21 (RNF-05) vs AndroidX moderno a verificar na Etapa 4 (ADR-0005); versões de AGP/Gradle/JDK fixadas no lockfile na Etapa 4.