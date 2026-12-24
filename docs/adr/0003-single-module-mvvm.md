# ADR-0003 — Módulo único Gradle com camadas internas (vs multi-módulo)

**Data:** 2026-12-22 · **Status:** Aceito (Etapa 3, aguardando aprovação do usuário)
**Contexto:** o projeto é um app TV de porte médio (dream + home + hub + 4 submenus + data/cache). A skill exige "a arquitetura mais simples que atenda aos RNF".
**Decisão:** **módulo único** `app` com pacotes `ui`, `dream`, `domain`, `data` (+ `curation/` fora do APK). Dependência unidirecional: `ui`/`dream` → `domain` ← `data`; `domain` em Kotlin puro (testável em JVM).
**Justificativa:** sem requisito de reuso em outros apps ou de build variants independentes; multi-módulo adicionaria overhead de build/grafico sem ganho no MVP; camadas internas já dão testabilidade (unit tests de `domain`/`data` em JVM) e direção de dependência clara.
**Alternativas rejeitadas:** multi-módulo (`:core`, `:data`, `:ui`, `:dream`) — complexidade de build sem requisito; módulo único monolítico sem camadas — perderia testabilidade de `domain`.
**Consequências:** se o projeto crescer (novos apps/platforms), extrair módulos com fronteira já definida pelos pacotes.