# ADR-0004 — Cache de imagens: Coil 3 com DiskCache LRU (vs OkHttp + cache próprio)

**Data:** 2026-12-22 · **Status:** Aceito (Etapa 3, aguardando aprovação do usuário)
**Contexto:** RNF-09 exige cache em disco persistente de 150–500 MB com evicção LRU e zero I/O na thread principal; RF-10 exige camadas de fallback offline; RNF-02 exige downsample no decode.
**Decisão:** **Coil 3** (`coil-compose`): `AsyncImage` com downsample automático ao tamanho de exibição (teto RF-09), `ImageLoader.Builder` com `DiskCache.Builder.maxSizeBytes` configurável (150–500 MB) e política LRU nativa; rede via módulo OkHttp do Coil em coroutines.
**Justificativa:** elimina camada própria de rede/cache (simplicidade); downsample e LRU já resolvem RNF-02/RNF-09; `cacheKey` por `id` da obra dá camada de fallback determinística (RF-10).
**Alternativa rejeitada:** OkHttp + cache LRU manual + Glide — mais código, mais superfície de bug em thread/evicção, sem ganho.
**Consequências:** limite de disco configurável via `SettingsRepository`; testes de evicção com fixture grande em `src/test/resources`; versão do Coil fixada no lockfile na Etapa 4.