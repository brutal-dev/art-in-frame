# 03 — Arquitetura: Art in Frame

**Versão:** 1.0 · **Data:** 2026-12-22 · **Status:** aguardando aprovação do usuário (critério de saída da Etapa 3)
**Entrada:** `docs/01-requisitos.md` v1.6 · `docs/02-ux-ui.md` v1.53 (aprovada com flag *temporário*) · Skill: `sdlc-arquitetura`

---

## 1. Plataforma

Única plataforma: **Android TV / Google TV** (RNF-05, API 21+). Não há segunda plataforma → a matriz de ferramentas (§6) é única e o contrato de API (§5 + `docs/contrato-api.md`) é único.

## 2. Stack (decisão + justificativa + alternativa)

| Camada | Escolha | Versão | Fonte |
|---|---|---|---|
| Linguagem | Kotlin | **2.5.0** | kotlinlang.org/docs/releases (oficial, 2026-12-02) |
| UI | Jetpack Compose (`compose.ui` / `compose.foundation` / `compose.runtime`) | **1.13.1** | developer.android.com/jetpack/androidx/versions (oficial, 2026-12-16) |
| UI TV | `androidx.tv:tv-material` · `androidx.tv:tv-foundation` | **1.1.0** · **1.0.0** | developer.android.com/jetpack/androidx/releases/tv (oficial, 2026-05-06) |
| Imagens | Coil 3 (`coil-compose`, `coil-core`) — `AsyncImage` + `DiskCache.Builder.maxSizeBytes` | 3.x (fixar lockfile etapa 4; **não verificado** nesta sessão) | coil-kt.github.io via Context7 |
| Preferências | DataStore Preferences | **1.3.0** | developer.android.com/jetpack/androidx/versions (oficial) |
| Build | Gradle Kotlin DSL + Android Gradle Plugin | **fixar no lockfile na Etapa 4** (**não verificado** nesta sessão) | — |
| JDK | OpenJDK (toolchain) | **fixar no lockfile na Etapa 4** (**não verificado** nesta sessão) | — |

**Justificativa:** perfil oficial da plataforma (skill `sdlc-arquitetura`): Compose for TV com `tv-material` dá foco D-pad de primeira classe (Surface/cards/chips/switch com indication), e Compose cobre dream e telas de configuração com uma única linguagem de UI. Coil 3 resolve decode com downsample (RNF-02) e cache em disco com limite de bytes (RNF-09) sem camada própria de rede. DataStore persiste preferências sem SQLite (simplicidade: RNF sem requisito de banco).

**Alternativa considerada:** **Views + Leanback** (`androidx.leanback` 1.2.0 estável, oficial) — só faria sentido em app existente que já usasse; foco/indication manuais e duas linguagens de UI (Views dream + Compose settings) aumentam superfície de erro. **Rejeitada.** KMP/Flutter: sem app mobile a reaproveitar; foco/D-pad exigem cuidado extra. **Rejeitada.**

**Riscos registrados (verificar na Etapa 4):**
- **minSdk 21 (RNF-05) vs AndroidX:** o padrão AndroidX atual é minSdk 24 para releases novos (nota oficial); artefatos já lançados podem suportar menos. `tv-material` 1.1.0 / Compose 1.13.1 em API 21: **a verificar** na Etapa 4. Fallback documentado: se alguma lib exigir minSdk maior, registrar desvio no RNF-05 com o usuário **antes** de subir o minSdk.
- **`DreamService` + ComposeView:** hospedar Compose na janela do dream é padrão suportado, mas o comportamento em TV antiga (API 21–23) é **a verificar** na Etapa 4.
- Versões de AGP/Gradle/JDK/Coil/OWASP: fixar no lockfile na Etapa 4 (marcadas "não verificado" acima).

## 3. Arquitetura (a mais simples que atende aos RNF)

**Módulo único** `app` (Gradle), com camadas internas e dependência unidirecional:

```
ui (Compose: home, hub, submenus, componentes) ─┐
dream (DreamService + DreamScreen) ─────────────┼─→ domain (Kotlin puro) ←─ data (repo/cache/preferências)
```

- **`domain`** (sem imports Android): `SlideshowController` (timers: rotação 2 min, pixel shift 30 min, escurecimento 60 min; crossfade 1,5 s), `SelectionPolicy` (filtro de tipo de obra + aleatório), `RenderSpec` (moldura, passepartout, preenchimento, preset, teto de resolução), legenda (20 s — R60-12; timer no `SlideshowController`, `CaptionTimer` não construída — desvio F4). Testável em JVM puro.
- **`data`**: `CatalogRepository` (JSON estático do CDN com cópia embutida no APK como fallback), `ImageRepository` (Coil: downsample ao teto de exibição, cache LRU em disco), `SettingsRepository` (DataStore).
- **`dream`**: `ArtDreamService` (RF-01) hospeda `DreamScreen` (Compose); encerra com qualquer tecla (comportamento nativo; RN-06).
- **`ui`**: `HomeScreen` (RF-16), hub + 4 submenus (RF-14/15), componentes com tokens `docs/02-ux-ui.md` §5.
- **`curation/`** (script Python offline, **não** parte do APK): pré-curadoria → `catalog.json` no CDN; adaptadores de fonte: Rijksmuseum API (ativa), The Met API (**descontinuada — HTTP 410**, registrada na Etapa 2 rodada 18), Art Institute of Chicago (API vazia na rodada 18) → curadoria manual de arquivos PD/CC0 (Wikimedia Commons e acervos diretos). Chaves de API de terceiros só no CI de curadoria (RNF-06), nunca no repositório.

Sem microsserviços, filas ou cache adicional: o único cache é o disco do Coil (justificado por RF-10/RNF-09). MVVM + fluxo unidirecional (ViewModel → StateFlow → Compose), conforme perfil.

## 4. Modelo de dados

Entidades (sem banco — JSON em runtime + preferências):

| Entidade | Campos | Observações |
|---|---|---|
| `Artwork` | `id`, `title`, `artist`, `year`, `museum`, `period` (enum: RENASCIMENTO · BARROCO · ROMANTISMO · MODERNISMO), `license` (PD/CC0 + crédito), `aspectRatio` (float), `images` {`720`, `1080`, `2160`} (URLs), `source` | RN-02/RN-04: só paisagem 1,3–2,1 e PD/CC0; validado na curadoria e revalidado no parse |
| `Catalog` | `schemaVersion`, `generatedAt`, `artworks[]` | Documento único; sem paginação (tamanho curado limitado) |
| `Settings` | `frameStyle`, `preset`, `fillMode`, `matteEnabled`, `matteWidth`, `resolution`, `captionVisible`, `captionTimerSec`, `dimEnabled`, `workType`, `language` | DataStore; regra RF-14 v1.5: `matteEnabled` ignorado quando `fillMode = CROP` |
| `CacheEntry` | bytes de imagem + metadado de acesso (LRU) | Só bytes de imagem; **nenhum dado pessoal** (RNF-07) |

**Retenção de dados pessoais:** nenhuma coleta (RNF-07 / §7 LGPD dos requisitos). Cache = imagens públicas; preferências = no dispositivo; sem telemetria.

**Índices/relações:** n/a (lista em memória a partir do JSON; lookup por `id` em mapa). 

## 5. Contrato de API

O app **não expõe API HTTP** (cliente puro) → **OpenAPI: n/a** (motivo: não há servidor no produto). O contrato do produto é o **JSON do catálogo** + URLs de imagem + adaptadores de curadoria, definidos em **`docs/contrato-api.md`** (schema, exemplo, versionamento `schemaVersion`, semântica de erro/fallback, paginação n/a).

## 6. Matriz de ferramentas e comandos

| Item | Ferramenta | Versão | Comando exato |
|---|---|---|---|
| Runtime e gerenciador de pacotes | OpenJDK (toolchain Gradle) + Gradle Kotlin DSL wrapper | fixar lockfile etapa 4 (não verificado) | `./gradlew build` |
| Lint e formatação | Android Lint + ktlint | fixar lockfile etapa 4 (não verificado) | `./gradlew lint` e `./gradlew ktlintCheck` |
| Testes de unidade | JUnit 4 + kotlinx-coroutines-test | fixar lockfile etapa 4 (não verificado) | `./gradlew test` |
| Testes de componentes (interface) | compose-ui-test em emulador Android TV | 1.13.1 (junto do Compose) | `./gradlew connectedAndroidTest` |
| Testes de integração (API e banco) | JUnit + fixtures JSON (`src/test/resources`); banco: **n/a** (sem banco de dados — preferências DataStore e cache LRU sem schema) | fixar lockfile etapa 4 | `./gradlew test` |
| Testes ponta a ponta | connectedAndroidTest no emulador TV (smoke dream + navegação D-pad) | 1.13.1 | `./gradlew connectedAndroidTest` |
| Cobertura (com meta) | JaCoCo — meta **≥70%** em `domain`+`data`; UI medida por smoke E2E | plugin padrão AGP (fixar etapa 4) | `./gradlew jacocoTestReport` |
| Dados de teste e banco de teste | Fixtures: `catalog-sample.json` + imagens fake em `src/test/resources`; banco de teste **n/a** (motivo: sem banco) | — | — |
| Build | Gradle — AAB para distribuição (TV-G1), APK para sideload | fixar lockfile etapa 4 | `./gradlew bundleRelease` / `./gradlew assembleDebug` |
| Auditoria de dependências | OWASP Dependency-Check | fixar lockfile etapa 4 (não verificado) | `./gradlew dependencyCheckAnalyze` |
| Migrações | **n/a** — motivo: sem banco de dados; preferências via DataStore 1.3.0 e cache LRU sem schema migração | — | — |

## 7. Modelo de ameaças (STRIDE)

| Ameaça | Ativo / fronteira | Mitigação |
|---|---|---|
| **S**poofing | CDN do catálogo ↔ app | HTTPS somente; validação de schema no parse; fallback para cópia embutida (RF-10) |
| **T**ampering | APK assinado; cache em disco | Assinatura de release no CI (Etapa 8); schema + limite de tamanho no decode; LRU evict |
| **R**epudiation | n/a | Sem telemetria/servidor (RNF-07); nada a repudiar no cliente |
| **I**nformation disclosure | Segredos de build (chave de release; chave Rijksmuseum no CI de curadoria); cache | Segredos só em gerenciador de segredos do CI, nunca no repo (RNF-06); cache só bytes de imagem pública; permissão mínima `INTERNET` |
| **D**enial of service | CDN indisponível; API de museu fora | 3 camadas de fallback (RF-10/RNF-03): Starter Pack → cache → transição silenciosa |
| **E**levation of privilege | Processo do app | Sandbox Android; sem root; apenas `INTERNET` + intent de dream/leanback launcher |

## 8. RF → componente → fatia; RNF → decisão

| RF | Componente | Fatia (etapa) |
|---|---|---|
| RF-01 | `dream/ArtDreamService` + manifest | F1 (4) |
| RF-02 | `domain/SlideshowController` + `ui`/`dream` crossfade | F3 (4) |
| RF-03 | `data/CatalogRepository` + validação RN-04 | F2 (4) |
| RF-04 | `domain/CaptionTimer` + legenda (ui/dream) | F6 (5) |
| RF-05 | `domain/RenderSpec` + `ui` FrameRenderer (5 estilos) | F4 (5) |
| RF-06 | `RenderSpec` matte + row passepartout | F4/F5 (5) |
| RF-07 | `RenderSpec` fillMode + crop inteligente | F4 (5) |
| RF-08 | `RenderSpec` preset + `ColorMatrixColorFilter` | F4 (5) |
| RF-09 | `RenderSpec` resolução + `ImageRepository` downsample | F6 (4) |
| RF-10 | `ImageRepository` fallback + `CatalogRepository` embutido | F2 (4) |
| RF-11 | Starter Pack em `assets/` | F2 (4) |
| RF-12 | `SlideshowController` pixel shift | F3 (4) |
| RF-13 | `SlideshowController` dim + scrim | F3 (4) |
| RF-14 | `ui/settings` hub + submenus | F5 (5) |
| RF-15 | `ui` i18n (3 locales) | F5 (5) |
| RF-16 | `ui/home` | F5 (5) |

| RNF | Decisão que o atende |
|---|---|
| RNF-01 | Coil com memória+disco; starter pack embutido; decode downsample síncrono ao teto |
| RNF-02 | Downsample no Coil ao teto de exibição; nunca decodificar acima de 2160p |
| RNF-03 | 3 camadas de fallback (§3); nenhuma tela de erro (RN-07) |
| RNF-04 | `SlideshowController` dim: rampa 2–3 min até ~50% |
| RNF-05 | minSdk 21 + verificação de libs na Etapa 4 (§2 risco) |
| RNF-06 | Segredos só no CI (§7); manifest mínimo |
| RNF-07 | Zero coleta; permissão única `INTERNET` |
| RNF-08 | Tokens/tipografia do `docs/02-ux-ui.md` §5; foco D-pad via tv-material |
| RNF-09 | Coil `DiskCache.maxSizeBytes` 150–500 MB configurável; I/O em coroutines |
| RNF-10 | Crossfade 1,5 s no `SlideshowController` (sem flash branco) |
| RNF-11 | Strings em `res/values*` (3 locales); lint sem hardcoded |

## 9. Fatias de implementação (ordem)

1. **F1** — esqueleto do projeto + manifest (dream service, `CATEGORY_LEANBACK_LAUNCHER`) + smoke em emulador TV (RF-01).
2. **F2** — schema do catálogo + `CatalogRepository` + Coil cache LRU + Starter Pack + fluxo de fallback (RF-03/10/11).
3. **F3** — `SlideshowController`: timers 2/30/60 min, crossfade 1,5 s, pixel shift, dim (RF-02/12/13) + testes de unidade.
4. **F4** — `RenderSpec` + renderização de molduras/passepartout/preenchimento/presets (RF-05…08).
5. **F5** — home + hub + submenus + i18n + foco D-pad (RF-14/15/16).
6. **F6** — legenda (timer 20 s — R60-12, placa, ocultar) + resolução adaptativa/downsample (RF-04/09).

Etapa 4 = F1, F2, F3 (+ lógica de resolução de F6). Etapa 5 = F4, F5 (+ UI de F6).

---

*Etapa 3 da esteira SDLC, v1.0. Saída: este documento + `docs/contrato-api.md` + `docs/adr/`. Aguardando aprovação do usuário.*