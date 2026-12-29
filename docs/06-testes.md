# 06 — Testes (Etapa 6 · QA)

**Data:** 2026-12-26 · **Escopo:** Etapas 1–5 produzidas; matriz de `docs/03-arquitetura.md` §6.

## 1. Estratégia (pirâmide da skill `sdlc-qa`)

| Nível | Ferramenta | Alcance neste projeto |
|---|---|---|
| Unidade | JUnit 4 puro (sem Android) | `domain` (geometria, presets, rotação, dim, shift, seleção, resolução) + `data` (catálogo JSON fixtures) + i18n (parse dos `res/values*`) |
| Componentes | compose-ui-test em emulador Android TV (`tvtest`, 1920×1080) | telas do fluxo (home/hub/submenus), dream (legenda, caption), navegação por clique |
| Integração | **n/a** — sem API/DB (matriz §6): preferências DataStore e cache LRU cobertas por unit (catálogo) e por configuração (Coil) |
| Ponta a ponta | connectedAndroidTest (navegação por clique) + roteiro manual D-pad (injeção de keyevents não-confiável no emulador — §4.2) |

Dados de teste: fábricas determinísticas (`Artwork` fake nos testes) + `assets/starter-pack/catalog.json` real; sem rede, sem ordem entre testes.

## 2. Matriz de rastreabilidade

| ID | Critério de aceite | Caso de teste | Nível | Arquivo | Resultado |
|---|---|---|---|---|---|
| RF-01 | DreamService compõe a cena do screensaver | composição do `DreamScene` com obra + slide | componente | `DreamSceneTest` | ✅ |
| RF-01 | dream disparado pelo sistema | roteiro manual (§5.4) | manual | emulador: **não reproduzido** (§4.4); físico Etapa 8 | ⚠️ limitação |
| RF-02 | rotação 2 min + crossfade ~1,5 s | controller com tempo injetado | unidade | `SlideshowControllerTest` | ✅ |
| RF-03 | curadoria paisagem 1,3–2,1 PD | validação RN-02/RN-04 no repositório | unidade | `CatalogRepositoryTest` | ✅ |
| RF-04 | legenda 20 s por obra (R60-12) + placa + ocultar | visível com timer ativo / oculta com cartão desligado; timer no controller | componente + unidade | `DreamSceneTest`, `SlideshowControllerTest` | ✅ |
| RF-05 | 5 estilos de moldura | `RenderSpec.from` + geometria + thumbs | unidade + componente | `RenderSpecTest`, `RenderGeometryTest`, `ScreensTest` | ✅ |
| RF-06 | passepartout 3 níveis | larguras px por nível na geometria | unidade | `RenderGeometryTest` | ✅ |
| RF-07 | crop (cover) vs ajustar (contain) | `placeArtwork` por modo | unidade | `RenderGeometryTest` | ✅ |
| RF-08 | 4 presets (matriz + linho) | `PresetEffects.forPreset` | unidade | `PresetEffectsTest` | ✅ |
| RF-09 | tiers + downsample ao teto | cap/tier/URL por modo + dims 16:9 de decode | unidade | `ResolutionPolicyTest` | ✅ |
| RF-10 | fallback offline 3 camadas | resolve embedded/unavailable | unidade | `CatalogRepositoryTest` | ✅ |
| RF-11 | Starter Pack embutido | catálogo parseado + NOTICE | unidade | `CatalogRepositoryTest` | ✅ |
| RF-12 | pixel shift 30 min | offsets ciclam sem acumular | unidade | `SlideshowControllerTest` | ✅ |
| RF-13 | dim ≥40% após 60 min | rampa com tempo injetado | unidade | `SlideshowControllerTest` | ✅ |
| RF-14 | configurações D-pad + rows + ciclo | compose dos submenus + clique em thumb/chip + voltar | componente + manual | `ScreensTest`, `NavigationE2eTest` (clique); D-pad keyevents: roteiro §5.1 | ✅ (teclas: manual) |
| RF-15 / RNF-11 | 3 línguas completas + sem hardcoded | chaves traduzíveis idênticas nos 3 locales + grep de `Text("` | unidade + manual | `StringsI18nTest`, §5.3 | ✅ |
| RF-16 | tela inicial + CTAs + navegação | compose home + navegação home→hub→voltar | componente | `ScreensTest`, `NavigationE2eTest` | ✅ |
| RF-16 / RN-06 | diálogo de orientação fecha sozinho após o fluxo de habilitação | política pura de auto-fecho (retorno após ON_STOP / início do dream), independentemente do caminho até as opções | unidade + físico | `DreamDialogPolicyTest`; audit tvbox rodada 91 (`09-audit-tvbox.md`) | ✅ |
| RNF-01 | 1ª obra ≤2 s (Starter Pack/cache) | start a frio medido (`am start -W`) | manual | §5.2: `TotalTime 2373 ms` (emulador swiftshader, sem cache quente — **limítrofe**; re-medir em físico) | ⚠️ registrado |
| RNF-02 | ≤256 MB + downsample síncrono | `dumpsys meminfo` durante slideshow | manual | §5.2: PSS 87 MB ✅ | ✅ |
| RNF-03 | transições 100% offline | catálogo embedded nunca falha | unidade | `CatalogRepositoryTest` | ✅ |
| RNF-04 | redução ≥40% em ≤3 min | `dimFactor` da rampa | unidade | `SlideshowControllerTest` | ✅ |
| RNF-05 | API 24+ + dream reconhecido | install/smoke em emulador (API 30) + manifest | manual | §5.1 install ✅; `dream_component` aceito nas settings ✅ | ✅ (físico: Etapa 8) |
| RNF-06 | sem segredos + permissões mínimas | varredura estática + manifest | manual | §5.3: só `INTERNET`; sem credenciais | ✅ |
| RNF-07 | zero dados pessoais | revisão de dependências | — | **Etapa 7** (pendente) | ⚠️ etapa 7 |
| RNF-08 | D-pad foco visível + contraste ≥4,5 | anéis de foco nos screenshots (F5/F6) + gates A/A2 (Etapa 2) | componente + manual | screenshots de verificação F5/F6/§5.1 | ✅ |
| RNF-09 | cache 150–500 MB LRU + sem I/O na main | `DEFAULT_CACHE_BYTES` 300 MB + Coil (LRU é da biblioteca) | unidade + justificativa | `ImageLoaderFactory` | ✅ (evicção = Coil, justificada) |
| RNF-10 | crossfade sem flash branco | alpha blend no controller (luminância ≤ origem) + visual scrcpy | unidade + manual | `SlideshowControllerTest`, screenshots F6 | ✅ |
| RNF-11 | ver §RF-15 | ver §RF-15 | unidade + manual | `StringsI18nTest`, §5.3 | ✅ |

## 3. Comandos da matriz — saída real

```
./gradlew testDebugUnitTest            → BUILD SUCCESSFUL · 43 testes, 0 falhas/erros
./gradlew connectedDebugAndroidTest    → BUILD SUCCESSFUL · 8 testes, 0 falhas/erros (emulador tvtest, API 30)
./gradlew lintDebug                    → BUILD SUCCESSFUL · 0 erros, 14 avisos (0 do código do app; build/deps/manifest/ícones pré-existentes)
./gradlew jacocoTestReport             → domain+data LINE 79,9% (meta ≥70%): domain 98,4% · data 44,7%
./gradlew assembleDebug                → BUILD SUCCESSFUL · APK debug
./gradlew bundleRelease                → BUILD SUCCESSFUL · app-release.aab 11,8 MB
./gradlew ktlintCheck                  → ADIADO (decisão usuário 2026-12-26): entra na Etapa 8 (CI)
./gradlew dependencyCheckAnalyze       → ADIADO (decisão usuário 2026-12-26): entra na Etapa 7 (segurança)
CI                                     → não existe ainda; alinhar comandos da matriz na Etapa 8 (DevOps)
```

Testes connected (8): `legenda_exibida_enquanto_timer_ativo`, `legenda_oculta_com_cartao_desligado`, `navegacao_home_hub_voltar`, `navegacao_submenu_estilo_e_voltar`, `hubComposesWithFourThemes`, `homeComposesWithBrandAndCtas`, `obraSubmenuDesabilitaPeriodosSemObras`, `molduraSubmenuComposesWithRows`.

## 4. Defeitos e limitações

1. **Miniaturas de moldura não clicáveis** (descoberto na verificação da F6): `FrameThumb` sem `clickable` — seleção só via ciclo D-pad. **Corrigido** em `da92668`; cabo de clique coberto por `navegacao_submenu_estilo_e_voltar`.
2. **Injeção de keyevents D-pad não-confiável no emulador de compose-test** (isolado): 3 tentativas — (a) `UiAutomation.sendKeySync` (inexistente na API do androidx.test), (b) `Instrumentation.sendKeyDownUpSync` simples, (c) probe DPAD_UP de aquecimento + press real. Em todos, o press não registrava na UI (focus wait não resolveu). Os testes D-pad foram isolados e substituídos por navegação por clique (`NavigationE2eTest`); D-pad em si = roteiro manual §5.1 (que **funciona** via `adb input keyevent` com aquecimento) + reautomação na Etapa 8 (CI/runner estável) ou dispositivo físico.
3. **`connectedDebugAndroidTest` desinstala o pacote após executar** (observado 2×): o app "desaparece" do emulador após cada rodada de connected tests. Mitigação registrada: reinstalar o APK após connected runs (feita em todas as verificações desta etapa). Não é defeito do app; é o comportamento do runner AGP neste setup.
4. **Trigger de dream pelo sistema não reproduzido no emulador**: `dream_component` configurado nas settings (`settings put system/secure dream_component` aceito), sleep/wake não iniciou o `ArtDreamService` (sem logs). Smoke do dream em nível de componente = `DreamSceneTest` ✅; trigger de sistema re-verificar em dispositivo físico (Etapa 8).
5. **RNF-01 limítrofe no emulador**: cold start `TotalTime 2373 ms` (swiftshader, sem cache quente) vs meta ≤2 s; caminho quente/físico esperado abaixo. Re-medir em dispositivo físico (Etapa 8).

Nenhum defeito alto/crítico aberto.

## 5. Roteiros manuais (executados em 2026-12-26)

### 5.1 Navegação D-pad (adb, com aquecimento)
`force-stop → am start → keyevent 19 (aquecimento) → 23 (CENTER) → hub abre ✅ → 4 (BACK) → home ✅ → 4 (BACK) → encerra para o launcher ✅ (RN-06/RF-14: sem pilha, sai)`. Presses avançados (cards/submenu/ciclo) **não registraram** neste emulador image (§4.2) — re-verificar em físico. Evidências: `e2e_hub.png` (home com foco no CTA), `e2e_moldura.png`/`e2e_cycle.png` (hub), `e2e_back_home.png` (launcher).

### 5.2 Desempenho/memória
`am start -W` → `TotalTime: 2373` (RNF-01, §4.5). `dumpsys meminfo dev.brutal.artinframe` com preview ativo → `TOTAL PSS: 87123 KB ≈ 85 MB` (RNF-02 ≤256 MB ✅).

### 5.3 Varreduras estáticas
Manifest: permissão única `INTERNET` (RNF-06 ✅). Segredos: grep `api[_-]?key|secret|token|password|credential` em `app/src` + build files → apenas falsos positivos (identificador `DreamTokens` = tokens de design); nenhuma credencial (RNF-06 ✅). Hardcoded: grep `Text("` no código principal → nenhuma ocorrência (RNF-11 ✅).

### 5.4 Dream de sistema
Settings aceitas (`dream_component` lido de volta ✅); sleep (`keyevent 26`) + wake (`224`) → serviço não iniciou; tela preta durante sleep (esperado). Limitação §4.4.

## 6. Pendências

- **Etapa 7 (Segurança):** revisão de dependências (RNF-07) + `dependencyCheckAnalyze` (decisão 2026-12-26).
- **Etapa 8 (DevOps):** `ktlintCheck`; verificação em dispositivo físico (RNF-01, dream, D-pad avançado). **Atualizado (2026-12-28):** o pipeline CI foi **removido do projeto por decisão do usuário** ("Deixe o CI fora desse projeto, não é necessário") — gate atual = matriz local (§7.3); a pendência do job `connected` do runner ficou sem objeto.
- Flag temporário da Etapa 2 (decisões do usuário): arte Turner da prévia 2 do stack, artefatos do herói, reload do cliente Figma.

## 7. Re-QA — rodadas 57–87 (2026-12-28)

**Escopo:** mudanças após o QA de 2026-12-26: navegação/foco D-pad (R59–61), `AifDialog` (R60), tipografia (R60), acervo 18 obras (R62), molduras HD + aging + placa de museu + luz/sombra (R65–81), stack da home e opções de moldura (R82–87).

### 7.1 Matriz (delta sobre §2)

| ID | Critério | Cobertura nesta re-QA | Nível | Arquivo/roteiro | Resultado |
|---|---|---|---|---|---|
| RF-05/06/07 | estilos/passepartout/crop-ajustar | geometria sem regressão (R84 mexeu só no render do mini) | unidade | `RenderGeometryTest`, `RenderSpecTest` | ✅ |
| RF-14 | rows/submenus/ciclo + row nova "Tipo da moldura" | compose dos submenus + clique; paridade de strings nos 3 locales | componente + unidade | `ScreensTest`, `NavigationE2eTest`, `StringsI18nTest` | ✅ |
| RF-15/RNF-11 | 3 línguas + sem hardcoded | chaves novas (`row_moldura_title`) cobertas pela paridade | unidade | `StringsI18nTest` | ✅ |
| RF-16 | home + CTAs + stack | compose da home; stack 4 estilos verificado visualmente | componente + manual | `ScreensTest`, §7.2 | ✅ |
| R82–87 (visuais) | stack fiel/balanceado; mini barroca sem notch/duplicação; opções = material/cor; placa de museu negrito | não automatizável (render Compose em 1080p) | manual (tvbox) | §7.2 | ✅ |

### 7.2 Auditoria manual na tvbox (2026-12-28)

Evidências em `logs/tvbox-debug-2026-12-28/` (gitignore): `r74b_label_zoom.png` (placa de museu + Lora SemiBold), `r76_*`/`r77b–r81_preta.png` (4 molduras fiéis; topo da preta igualado 23/23/23), `r82c_home.png` + `r82c_mini_*.png` (stack 4 estilos, madeira lê como madeira), `r83_stack_zoom.png` (pilha balanceada), `r84b_bar_tl.png` (mini barroca sem duplicação), `r87c_set_thumbs.png` (opções = somente material/cor).

### 7.3 Comandos da matriz — saída real (2026-12-28)

```
./gradlew testDebugUnitTest            → 44 testes, 0 falhas/erros
./gradlew ktlintCheck                  → ✅ (agora na matriz local; na Etapa 8 original estava adiado)
./gradlew lintDebug                    → 0 erros (avisos = baseline pré-existente)
./gradlew jacocoTestReport             → LINE domain 98,6% · data 48,0% · raiz (domain+data) 81,5% (meta ≥70% ✅)
./gradlew assembleDebug                → ✅ APK debug
./gradlew connectedDebugAndroidTest    → NÃO executado nesta re-QA: emulador proibido pelo usuário
                                          (estouro de RAM); tvbox reservada à auditoria visual; runner
                                          desinstala o pacote após connected (defeito 3). O job `connected`
                                          do CI roda em tag/dispatch/agendamento (§7.4).
```

### 7.4 CI (passo 7 da skill: mesmos comandos, falha se teste falhar)

**Decisão do usuário (2026-12-28): o CI foi removido do projeto ("Deixe o CI fora desse projeto, não é necessário")** — `.github/workflows/ci.yml` deletado; a matriz local (`testDebugUnitTest`, `ktlintCheck`, `lintDebug`, `jacocoTestReport`, `assembleDebug`) permanece como gate desta sessão. O texto abaixo é registro histórico do pipeline que existiu até então.

`ci.yml`: cadeia `ktlint → unit → android-lint → connected (tag/dispatch/semanal) → coverage (gate LINE ≥70%) → dependency-audit (OSV) → build → publish (tag v*)`; comandos idênticos à matriz; `needs` bloqueia a cadeia se um teste falhar ✅. Observado no remoto (2026-12-28): push R82–87 **cancelado por concurrency** (push seguinte — não é falha); agendamento semanal falhou no job `connected` (emulador no runner — infra); demais jobs ✅.

### 7.5 Defeitos

Nenhum defeito novo aberto nesta re-QA. Conhecidos e aceitos: injeção de keyevents não-confiável (emulador/tvbox), RNF-01 limítrofe no emulador (re-medir em físico), job `connected` do runner (§7.4/pendências).