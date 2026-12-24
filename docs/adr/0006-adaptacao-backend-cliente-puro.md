# ADR-0006 — Adaptação da skill `sdlc-backend` a um projeto cliente puro (sem HTTP/DB)

**Data:** 2026-12-22 · **Status:** Aceito com decisão do usuário (2026-12-22)
**Contexto:** a skill `sdlc-backend` assume um backend com rotas HTTP, banco de dados e autenticação. A arquitetura aprovada (Etapa 3, ADR-0003 + `docs/contrato-api.md`) é um **app Android TV cliente puro**: não expõe API HTTP, não tem banco (preferências DataStore + cache LRU de imagens) e não tem contas/roles. Além disso o ambiente de desenvolvimento **não tinha Android SDK** (JDK 25 + Gradle 9.9.3 presentes).
**Decisão (adaptação dos passos da skill):**
- Passo 3 ("separe entrada HTTP, regra de negócio e acesso a dados") → equivalente: **entrada** = parse/validação do catálogo JSON + preferências; **regra de negócio** = `domain` puro (SlideshowController, SelectionPolicy, RenderSpec); **acesso a dados** = `data` (CatalogRepository, ImageRepository/Coil, SettingsRepository).
- Passo 4 ("valide toda entrada; consultas parametrizadas") → equivalente: validação de schema do catálogo no parse (proporção 1,3–2,1, enums de período/licença, `schemaVersion`); sem SQL (sem banco).
- Passos 5/7/8 (auth, segredos, migrações) → **n/a** por design: sem rotas (auth n/a); segredos só no CI de curadoria (RNF-06) sem `.env` no repo; migrações n/a (matriz da Etapa 3).
- Passo 2 ("configure CI antes da primeira fatia") → **CI completo fica na Etapa 8** (devops); nesta etapa os comandos da matriz rodam **localmente** com saída real mostrada (lint/test/coverage/build).
- Ambiente: usuário decidiu (2026-12-22) **instalar o Android SDK agora** (commandlinetools + platforms;android-36 + build-tools;36.0.0), com fallback de JDK 21 se o AGP não aceitar JDK 25.
**Consequências:** o critério de saída da Etapa 4 passa a ser: fatias F1–F3 concluídas, testes de unidade/integração JVM passando com saída real, lint e build Android passando; contrato do catálogo respeitado (`docs/contrato-api.md`).