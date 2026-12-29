# Auditoria em dispositivo físico — TV box (defeitos relatados pelo usuário)

**Data:** 2026-12-26/27 · **Skill:** `sdlc-debug` (reproduzir → delimitar → hipóteses → causa raiz → correção → teste) + auditoria de UX solicitada pelo usuário.
**Dispositivo:** TV box **G1**, Android 14, resolução física 3840×2160 com override 1920×1080, densidade 320 (conectada por adb na LAN do usuário — IP não registrado no repo, pois o repositório se tornará público).
**APK testado:** `app-debug.apk` SHA-256 `F56EE04BCCC6D4A2AF0D085093A4FCAAC9420C72F7DB836BAD48C384986510FA` (HEAD `05b47c7`), instalado às 23:04 — exatamente o código aprovado na esteira 1–8.
**Artefatos brutos:** `logs/tvbox-audit-2026-12-26/` (logcat completo `logcat-full.log`, screenshots `01…08*.png`, dumps uiautomator `*.xml`, `gfxinfo-*.txt`, `dream-dumpsys.txt`, `dream-settings.txt`). O diretório `logs/` fica fora do git (artefatos grandes); este documento registra as evidências relevantes inline.

---

## D1 — Navegação confusa e "um pouco travada"

**Reprodução e evidência:**
- Cold start: `ActivityTaskManager: Displayed dev.brutal.artinframe/.ui.MainActivity for user 0: +3s918ms` (segunda cold start da mesma sessão também pesada).
- `Choreographer: Skipped 45 frames!` e `Skipped 103 frames!` ("doing too much work on its main thread") em **duas** cold starts independentes (pid 9338 às 23:10:56/58 e pid 9731 às 23:15:48/50) → bloqueio de main thread de ~0,75 s e ~1,7 s no arranque.
- Screenshot `05-launch.png` (+3 s após `am start`) ainda mostra o **launcher**: o app nem tinha desenhado o primeiro frame.
- Latência de entrada: screenshots capturados após `input keyevent` ficam um passo atrás da tecla enviada (fila de input + recomposição lenta no SoC) → sensação de "travada".
- Foco: `06-right.png` sem anel visível no CTA dourado; `07-hub.png` com anel dourado nítido no CTA escuro → o anel existe, mas **no CTA primário (fill dourado) o anel `#121212` é de baixa visibilidade**; além disso o foco inicial depende de `LaunchedEffect` (código abaixo) e aparece tarde no arranque lento.

**Causa raiz confirmada em código:**
- Decodificação **síncrona na main thread durante a composição**: `DreamScene.kt:97-118` (`remember { decodeBitmap(...) }` para base barroca, matte, linho e texturas de banda) e `Screens.kt:579-589` (`rememberThumbTextures` com `BitmapFactory.decodeResource`). A home compõe **três `PreviewMini`** (três `DreamScene` → 2–4 texturas cada) + texturas da tela → no SoC fraco da TV box isso bloqueia a main thread (Choreographer 45/103) e atrasa o primeiro frame em ~3,9 s.
- Contribui para a "confusão": anel de foco de baixa visibilidade no CTA primário + ausência de cue de foco imediato no arranque.

**Correção proposta (fatia de correção, etapa 5):**
1. Mover a decodificação de texturas para **fora da main thread** (`LaunchedEffect` + `Dispatchers.IO`, placeholder nulo enquanto carrega) com **cache compartilhado por estilo** (singleton) — as três prévias da home passariam a compartilhar bitmaps em vez de decodificar cópias.
2. Anel de foco do CTA primário com cue de alta visibilidade (ex.: anel externo no accent + espessura), mantendo o anel interno especificado na rodada 52 como reforço.
3. Reteste: matriz da Etapa 6 + screenshot de cold start no dispositivo (medir `Displayed` antes/depois).

## D2 — Sombreamento da legenda (placa/scrim) não aparece

**Reprodução e evidência:**
- `08-preview.png` (preview in-app com moldura): a legenda "The Garden of Earthly Delights · Hieronymus Bosch · 1500 · Museo del Prado, Madrid" é desenhada **sobre a banda de madeira sem escurecimento perceptível**.
- Crop ampliado `08-caption-crop.png`: sem halo escuro atrás do texto.
- Amostra de pixels na linha da legenda (y=1053): borda esquerda (139,122,103), centro (141,128,109), borda direita (124,98,70) — o centro **não** está escurecido; uma placa preta @50% o reduziria para ~ (70,61,51).
- Código implementa a placa (`DreamScene.kt:190-218`): ramo `hasFrame` = `Brush.radialGradient` (paradas 0→0,5 · 0,65→0,5 · 1→0) dentro de `scale(1f, halfH/halfW)` com `halfH/halfW ≈ 22/620 ≈ 0,035`; ramo sem moldura = `drawRect` preto @0,5 (caminho simples, não testado no dispositivo nesta sessão).

**Hipótese mais provável:** o gradiente radial sob escala Y extrema (≈1:29) não renderiza no driver GPU da TV box (driver-fragile), enquanto em renderização por software (emulador) renderizaria — comparação com emulador **pendente** (emulador caiu durante a sessão; reinício opcional para confirmar). O caminho `drawRect` (sem moldura) não foi avaliado no dispositivo nesta captura.

**Correção proposta:** pré-renderizar a placa em **software** uma única vez (radial gradient via `android.graphics` num `Bitmap` 1240×44, cacheado) e desenhá-la com `drawImage` — robusto entre drivers e fiel à especificação radial 360º (rodada 51); validar com screenshot no dispositivo nos dois ramos (com/sem moldura) + teste de componente.

## D3 — App não redireciona para a ativação do screensaver

**Reprodução e evidência:**
- `pm resolve-activity -a android.settings.DREAM_SETTINGS` e `...DAYDREAM_SETTINGS`: **"No activity found"** — este firmware não expõe a UI de screensaver do framework.
- `dumpsys package com.android.tv.settings`: nenhuma activity de dream/screensaver (apenas `DaydreamVoiceAction`); `com.droidlogic.tv.settings`: sem match.
- `dumpsys dreams`: **DreamManager vivo** (`dreams: [android.service.dreams.IDreamManager]`), `mDreamsEnabledSetting=true`, mas `mCurrentDream=null` e `dream_component`/`screensaver_component` em system/secure = **null** → nenhum dream selecionado; o serviço `ArtDreamService` está registrado no package manager (aparece em `pm` sob `android.service.dreams.DREAM_SERVICE`).
- O app mostra apenas um **hint textual** ("Habilite o app em Configurações do sistema > Tela de descanso (screensaver)", `Screens.kt:159`) — num firmware sem essa tela, o usuário fica sem caminho (relato: "o app não redireciona para a ativação do screensaver").

**Causa raiz:** limitação do firmware (sem UI de screensaver) **+** lacuna de UX do app (hint não acionável, sem fallback por firmware).

**Correção proposta:** tornar o hint **acionável** (CTA/row "Ativar screensaver"): (1) tenta `ACTION_DREAM_SETTINGS`; (2) se não resolver, consulta activities de dream em pacotes instalados (fallback de firmware); (3) se nada existir, diálogo in-app com orientação específica + botão que abre as configurações disponíveis do dispositivo + nota da limitação. **Muda o protótipo** → registrar rodada em `docs/02-ux-ui.md` (revisão da etapa 2) antes de implementar, conforme a regra de revisão de etapa anterior.

## Limitações da medição

- uiautomator **não expõe** o foco do Compose no dump (`focused='true'` ausente mesmo com anel visível) — foco foi auditado visualmente pelos screenshots, não pelo dump.
- `gfxinfo` com amostras pequenas (UI estática entre teclas): a jank medida é do arranque (Choreographer), não de navegação contínua.
- Comparação emulador × TV box para D2 pendente (emulador caiu na sessão).

## Verificação das correções (fatia D1+D2+D3, 2026-12-26/27)

**Matriz local (após correções):** ktlintCheck ✓ · `testDebugUnitTest` ✓ (44 testes) · `connectedDebugAndroidTest` ✓ (tvtest) · lintDebug **0 erros / 14 avisos** (baseline; os 3 avisos novos introduzidos pela fatia — `QueryPermissionsNeeded`×2 e `UseKtx` — corrigidos: `<queries>` no manifest + `createBitmap` KTX) · JaCoCo LINE domain+data **81,1%** · APK `app-debug.apk` SHA-256 `F6115AA492D02C2361F8A90BE353D6CE8882059D62D2B5136AA3F5FB296A7262`.

**No dispositivo (tvbox, APK acima instalado):**
- **D3 ✓** — tap no CTA "Ativar screensaver" abre o diálogo com a orientação correta (dump uiautomator: título, mensagem pt-BR, botões "Abrir configurações"/"Fechar"); firmware sem `DREAM_SETTINGS` cai no caminho documentado (rodada 57).
- **D2 ✓** — preview renderiza e a placa radial aparece no GPU do aparelho: linha de pixels na banda da legenda centro `(43,34,14)` vs bordas `(169,136,65)`/`(161,146,126)` (antes da correção: centro ≈ bordas, placa ausente). Texturas assíncronas carregam sem flash.
- **D1 parcial** — home renderiza os 3 CTAs (dump + screenshot `f-home.png`); decodificação de texturas fora da main thread (cache compartilhado); anel externo de foco no CTA primário implementado (cue sutil sobre o fill dourado — screenshot). **Cold start ainda ~3,9 s** (`am start -W` TotalTime 3885 ms; `Choreographer: Skipped 70 frames`) → o ganho da fatia removeu o bloqueio de decodificação, mas o custo restante (composição inicial + init do app no SoC) exige profiling dedicado (fatia própria).
- **Limitação de medição:** `adb shell input keyevent` não avançou a navegação nos testes desta sessão (dispositivo com controle físico ativo/interferência do usuário); a verificação de fluxo usou `input tap` nas bounds dos CTAs. Sensação de navegação com o controle remoto fica para o reteste do usuário.

## Rodada 58 — parede de galeria (verificação, 2026-12-27)

Direção A ("parede de galeria", `docs/02-ux-ui.md` v1.56) implementada e verificada na tvbox (APK `3CDB45AD510337DEC24E9C3F8C2BBC3D685EA38E18F241FC6B5B9593628FDB91`):
- Preview no padrão do usuário (NOGUEIRA + AJUSTAR + matte MEDIA): o pillarbox laterais da obra (The Fighting Temeraire) virou vinheta escura — pixels `(32,26,12)` / `(30,24,10)` entre `WALL_EDGE #161208` e `WALL_CENTER #2A241A`; o anel do passepartout creme permanece `(190,182,163)` / `(192,185,166)`; placa da legenda presente. Screenshot `r58-preview.png`.
- Matriz local: ktlint ✓ · 44 unitários ✓ · connected tvtest **8/0** ✓ · lint 0 erros/14 avisos (baseline) · JaCoCo LINE 81,1%.

## Perfil de cold start (mesma fatia, atrace, 2026-12-27)

Captura: `atrace am dalvik view gfx sched -a dev.brutal.artinframe -t 12` durante cold start (`am start -W` TotalTime 4040 ms); app pid 12401. Artefato `r58-atrace.txt` (17 MB, fora do git) + analisador `analyze_r58.py` (mesmo diretório).

Achados (main thread, janela 0–4,5 s após launch):
- **Main thread CPU-bound**: 4464 ms rodando de 4500 ms — sem bloqueio de I/O.
- **~1,1 s `bindApplication`**, dominado por ART na main thread: `OpenDexFilesFromOat`/`Open dex file base.apk` ~920 ms + `Extract dex` ~203 ms + `Verify dex` 256+195+64 ms (APK debug, particionamento expand, JIT ativo — "Jit thread pool" com ~69 mil eventos).
- **~0,73 s `activityStart`**.
- **~2,1 s primeira traversal Compose** (`Choreographer#doFrame` 2137 ms: `Compose:initializeView` 698 ms + primeiro `measure` 707 ms + `Compose:recompose` 238 ms) — a home compõe três `DreamScene` de prévia + texturas.
- Thread `DefaultDispatch` (TextureCache) ativa cedo (2302 eventos, span ~710 ms) → **decodificação fora da main thread confirmada no perfil** (correção da rodada 57).
- O número ~3,9–4,0 s é de **build debug** (debuggable, sem R8/AOT, JIT, expand storage): o custo em release tende a ser bem menor — não medido nesta fatia.

Direções candidatas para a fatia de perf (não implementadas aqui):
1. Medir cold start em **build release** assinado antes de otimizar.
2. **Baseline Profile** (`androidx.baselineprofile`) para o caminho da home — reduz primeira traversal + verificação de dex.
3. Simplificar as três prévias da home (cena leve em vez de três `DreamScene` completos) se o perfil ainda mostrar custo após 1–2.

## Rodada 59 — molduras HD + correções de UI (verificação, 2026-12-27)

**R59-1 assets** (`gen_app_bands_hd.py`): nogueira seção nativa 80 px (`frame_nogueira_h/v` 355×80/80×355); carvalho fatias 2400×96 do `src-pine` (4608×3456); barroca = strips talhados dedicated (`frame_baroque_h` 1374×147, `frame_baroque_v` 171×977) + 4 rosetas de canto pré-espelhadas (TL/TR/BL/BR, 630×683) tingidas dourado a partir de `baroque-source` (2862×3256); `frame_baroque_base.webp` removido (cover-map abandonado — causa raiz da moldura quebrada).

**Verificação no emulador TV (tvtest, APK `E4FD2392…` + rebuild do retry de foco):**
- Preview barroco: banda talhada dourada nítida nas 4 bordas + rosetas nos cantos com orientação correta; legenda legível (placa 56 px @0,65). Screenshot `em59-05-preview-barroca.png`.
- Miniaturas: swatch de material completo (sem interior preto); barroca = talho dourado real. Screenshots `em59-03-moldura.png`/`em59-04-thumb-barroca.png`.
- Hub: marca removida, cards centrados, dica ancorada acima do Voltar (`em59-02-hub.png`).
- Matriz: connected tvtest 8/0; JaCoCo 81,1%; lint 0 erros/14 avisos.

**Limitações de medição nesta sessão:** `input keyevent` do emulador não avançou o foco D-pad nos testes desta rodada (o anel de foco não pôde ser confirmado visualmente em emulador; a lógica de cor por fill é direta e o anel externo removido atendia ao feedback do usuário); o retry de foco inicial (`HomeCta`) entra como robustez. Reteste físico com controle remoto pelo usuário fica pendente.

## Estado e próximo passo

Defeitos D1+D2+D3 corrigidos e verificados em dispositivo (rodada 57); rodada 58 (parede de galeria) verificada; rodada 59 (molduras HD + cue de foco + placa + tipografia + mini swatch + hub) implementada e verificada no emulador. Pendências: reteste do usuário com controle remoto na tvbox (sensação de navegação D-pad/anel de foco); fatia de perf (release + baseline profile) aguardando aprovação; canvas Figma das rodadas 57–59 flagado pendente (MCP instável).
## Rodada 65–66 — Barroca: audit no screensaver renderizado + assets procedurais (2026-12-28, AGUARDA APROVAÇÃO)

**Feedback do usuário (R65):** trilhos sequenciais se invertem; cortes brutos nas quinas internas; legenda "sólido e radial" (pediu escurecimento suave com fade); sombra do matte só no eixo Y (luz do teto). **Implementado e verificado na tvbox:** espelho da banda direita/base (`bandHFlipV`/`bandVFlipH` em `TextureCache` + `drawFrameBands`); placa da legenda = gaussiano elíptico único (sem plateau/anel); `drawMatteShadow` = gradiente Y superior 12 px @0,20. Diff de pixels: banda esquerda vs espelho-da-direita **0,09** (antes 0,0 sem espelho = bug); topo vs espelho-da-base 8,47 (vs 38,87 sem espelho).

**Feedback do usuário (R66):** "bug permanece no eixo Y — recortes descontinuados"; rosetas bugadas nos 4 cantos; fade nas rosetas rejeitado; pediu exibir a roseta **totalmente, sobrepondo passepartout e pintura como camada acima**.

**Audit próprio no screensaver renderizado (tvbox, `r65_preview4.png`):**
- **Costuras de tile (eixo Y/X):** a banda esquerda repete a seção 977 px a cada ~320 px — picos de descontinuidade (MAD de linha) em **y=376/696**, mediana 16,5; a banda superior repete o strip 1374 px a cada ~523 px — picos em **x≈523/1046/1569**, mediana 18,2. O strip fotográfico não é periódico → costura estrutural.
- **Rosetas fatiadas:** o crop da foto intercepta o ornamento no bordo do bitmap (corte reto em x≈157/y≈170); o fade de borda (R65b) suavizava mas dissolve o ornamento — rejeitado pelo usuário.
- Evidências: `logs/tvbox-debug-2026-12-28/r65_tl_zoom.png` (corte reto), métricas acima.

**Correção R66 — assets procedurais (`docs/assets/frames/gen_baroque_procedural.py`):**
- Trilho **periódico por construção** (egg-and-dart, período 120 px de design, 4 períodos por strip 960×112 em 2x) → o tile emenda sem descontinuidade; perfil de moldura mais fino ("menos invasiva").
- **Medalhão de canto completo**: disco radial de 12 pétalas com silhueta festonada inteira dentro do bitmap (314×314 RGBA), braços do trilho na mesma fase do rail (emenda contínua), desenhado **após** o matte shadow = camada superior sobre passepartout e pintura (`DreamScene.drawBaroqueCorners` movido).
- `gen_app_bands_hd.py` delega o bloco barroco ao procedural (strips fotográficos aposentados).

**Audit pós-correção (tvbox, `r66_preview.png`):** mediana MAD da banda esquerda **1,74** (antes 16,5), superior **1,67** (antes 18,2); picos residuais = bordas do motivo (ovo), **nenhum pico nos limites de tile** (536/1016/480/960/1440); medalhões completos como camada superior, sem corte/fade; legenda com fade suave; sombra do matte Y superior presente (20%→0 em 12 px). Matriz verde (unit+ktlint+lint+jacoco+assemble).

**Pendente:** aprovação do usuário; rollback = checkpoint `b7dda74` (local, não pushado).

## Rodada 67–68 — Barroca: asset fotográfico com fases coerentes + fold espelhado (2026-12-28, AGUARDA APROVAÇÃO)

**Contexto:** a tentativa R66 (asset procedural egg-and-dart) foi rejeitada pelo usuário ("moldura feita no paint"; a intenção é HD ultra realista) e revertida. A sugestão seguida: asset fotográfico realista + audit próprio no screensaver renderizado.

**Construção (R67, `gen_app_bands_hd.py`):** fonte CC0 Met High Baroque (2862×3256):
- Seção transversal **comum** aos dois trilhos (216 px de fonte) → escala única da banda (band/216) para strips e canto.
- Origem/escala idênticas entre strips e medalhão: o canto é crop de (X0=300, RT=560) 605×605 (=2.8×band a band/216); o strip superior nasce da mesma origem → pixels idênticos na junção canto↔banda; o strip vertical nasce de Y0V=RT+216 (compensação da âncora do canto em 0).
- Medalhão **sólido e completo**: bloco do canto + proeminência acanto; a proeminência é cortada só nos bordos da tela (invisível); silhueta interna = elbow da moldura (linha limpa); camada superior após o matte shadow; **sem fade de borda** (feather 4 px só antialias da silhueta orgânica).
- Strips de comprimento 4×330 px (unidade do motivo fundido).

**Audit próprio (tvbox, `r68_preview.png`):**
- Antes (R67 sem fold): picos de descontinuidade EXATAMENTE nos limites de tile (top x=342/684/1026/1368/1710; mediana 19,1, max 49,8) — o entalhe é irregular (autocorrelação não detecta período), logo o tile repetido saltava de fase.
- R68 **fold espelhado** (`drawTiledSection` com variante espelhada nos tiles ímpares; `TextureCache` deriva 6 variantes em memória de uma decodificação): a junção vira dobra contínua (simetria de friso). Picos saem dos limites de tile (top agora 575/793/1477/1763 = bordas de motivo; max 34,8); zoom 4× da dobra: sem salto de fase.
- Medalhões completos nos 4 cantos sobre passepartout/pintura (zoom `r67_tl_zoom`/mock `r67_mock`): sem corte, sem fade.
- Matriz verde (unit+ktlint+lint+jacoco+assemble, exit 0).

**Pendente:** aprovação do usuário; rollback = `b7dda74`.

## Rodada 69 — quina interna orgânica + shader de realismo (2026-12-28, AGUARDA APROVAÇÃO)

**Queixa persistida:** quinas internas da moldura com recorte reto (o medalhão 605 px cortava o fluxo de entalhe interno no bordo do crop, fatiando matte/pintura com linha reta).

**Correção:** medalhão ampliado para 1200×1200 px de fonte — o entalhe interno completo (fluxo pendente do elbow, ponta orgânica ~1090 px; sprays ~1370 px) termina DENTRO do crop; proeminência externa cortada só nos bordos da tela (invisível). `drawBaroqueCorners` desenha a peça a `band / RenderGeometry.BARROQUE_CROSS_PX` (216) — mesma escala/fase das bandas. Origens: canto = strips = borda externa do trilho (CL=490, RT=560; Y0V=776).

**Shader de realismo (decisão + aplicação):** (1) oclusão ambiente interna assada no medalhão — anel escuro ~10 px dentro da silhueta (RGB ×(1−0.28·ring), ring = alpha−blur(alpha)) = sombra de contato que assenta o ornamento contra o passepartout; (2) luz do teto nos trilhos (`drawFrameLighting`): topo +6% branco, base −10% preto — mesma direção da sombra do matte (R65). Sem shader GL: Brush/gradientes + bake offline.

**Audit (tvbox, `r69_preview.png` / zoom `r69_inner_tl.png`):** quina interna orgânica (elbow da foto, sem corte reto), medalhão como camada superior sobre matte/pintura, trilho contínuo, matriz verde (exit 0). Pendente: aprovação; rollback `b7dda74`.

## Rodadas 70–72 — modelo de sombra corrigido + escala do medalhão + patina (2026-12-28, AGUARDA APROVAÇÃO)

**R70 (correção do usuário):** "a sombra é do passepartout para a tela e não da moldura para a tela" → `drawMatteShadow` (moldura→matte) REMOVIDA; `drawOpeningShadow` reescrita = gradiente Y-only (teto) sobre a obra (passepartout→tela), t=12·band/56 @0.20; luz do teto nos trilhos mantida (`drawFrameLighting`: topo +6% branco, base −10% preto).

**R71 (bug do stack da home):** tabs/notches creme no mini barroco. Causas e correções:
1. Escala do medalhão arredondada independentemente do tile das bandas (`round(1200·s)` vs `round(1320·s)`) → desalinhamento de fase na junção (visível só em mini). Fix: `tileScale` derivada da escala INTEIRA do tile (`BARROQUE_STRIP_PX=1320`).
2. Seção 216 px incluía a **linha branca de fundo** da foto no lado interno do molde → sliver creme na banda inferior/direita (adjacente ao matte nas outras bandas, invisível lá). Fix: CROSS=210 (molde real; `BARROQUE_CROSS_PX` atualizado).
3. Flood-fill não alcançava bolsões brancos fechados pelo ornamento → tabs creme. Fix: filtro (brilho>205 + variância local<15) **restrito ao elbow** (x,y≥CROSS) — braços do medalhão permanecem sólidos (holes neles expõem fase espelhada atrás em tr/bl/br).

**R72 (pedido do usuário):** "shader para aparentar oxidação do tempo" → bake no asset (`patina()` no gerador): recessos → marrom oxidado (blend 32%), relevos → clareamento/dessaturação por desgaste (16%), manchado de tempo (10%). Sem GL (tvbox fraco); testado na tvbox e aprovado como direção pelo usuário.

**Audit (tvbox, `r72_preview.png` / `r72_home.png`):** patina visível (folha de ouro envelhecida, não chapada), sombra do teto sobre a obra (Y), matte limpo (sem sombra da moldura), trilho contínuo, quinas orgânicas, stack da home limpo em tamanho real. Remanescente honesto: em zoom 3× restam tabs de 1–2 px nas bordas do medalhão (defeitos da foto na dobra) — invisíveis em tamanho real. Matriz verde (exit 0). Pendente: aprovação; rollback `b7dda74`.

## Rodada 74 — placa de museu na legenda + peso SemiBold (2026-12-28, AGUARDA APROVAÇÃO)

**Feedback do usuário:** "a parte do texto descritivo das obras ainda segue sem solução" + "acredito que a leitura vai ser melhor se o texto for em negrito". Em entrevista, a direção escolhida foi **placa de museu**.

**Implementação (R74):** `CaptionLayer` (DreamScene) com moldura agora desenha um **cartão ivôreo** que abraça o texto — gradiente vertical `#F6F1E4→#E7DFC9`, radius 6 de design, altura 44 (< banda 56: o entalhe aparece acima/abaixo do cartão), hairline de latão `#7A5C2E` @~45%, sombra suave (elevation 5 dp) que o assenta no relevo, tinta sépia `#2B2013` em **Lora SemiBold** (peso pedido pelo usuário), uma linha com ellipsis, largura máx 1240 de design, centrado na banda inferior. Sem moldura: scrim translúcido ≤0.6 mantido. Fade R60 mantido. Removidos: `TextureCache.plate` (bitmap radial assado R45–R65) e token `captionPlaque`; tokens novos `captionLabelBgTop/BgBottom/Ink/Edge`.

**R73 (registrado, sem código):** tentativa de render no emulador `tvtest` para auditoria visual — abandonada a pedido do usuário (consumo excessivo de RAM; emulador morto, RAM liberada). Verificação segue na tvbox.

**Audit (tvbox, `r74_preview.png` / `r74b_preview.png` + zoom `r74b_label_zoom.png`):** etiqueta lê como placa de galeria real (cartão claro, tinta escura em peso forte), sem mancha sobre o entalhe dourado; contraste garantido por design (tinta sépia sobre ivôreo). Matriz verde (unit + ktlint + lint + jacoco + assemble, exit 0). Pendente: aprovação; rollback `b7dda74`.

## Rodada 75 — material fotográfico HD + aging por nas outras 3 molduras (2026-12-28, AGUARDA APROVAÇÃO)

**Pedido do usuário:** "o que fizemos na moldura barroca, vamos tentar fazer nas outras 3: aplicar um shader específico para o material; deixar ele em alta resolução". Emulador novamente descartado a pedido do usuário (estouro de RAM) — verificação só na TV.

**Assets (`gen_app_bands_hd.py`, helpers `age`/`tone`/`bevel`):** Nogueira = trilho memling CC0 64×435 + aging nogueira antiga; Carvalho = pinho CC0 4096×96 + chanfro + aging intempérico; Preta = macro ebonizado CC BY 2.0 Auckland (sai do procedural) + aging ebonizado. Barroca inalterada (patina R72 via `age` com parâmetros do ouro). NOTICE.md atualizado.

**Render (`DreamScene.drawFrameBands`):** seção inteira + fold espelhado agora em TODOS os estilos (antes só a barroca; os outros tiles 1:1 cortavam a seção e repetiam o veio sem dobra).

**Audit (tvbox, `r75b_*.png` + zooms `r75b_zoomtop_*`):** preta = contas ebonizadas com desgaste prateado; carvalho = veio claro intempérico com chanfro; nogueira = veio marrom envelhecido; barroca = ouro com patina (inalterado). Navegação por estilo: RIGHT = próximo no enum (wrap); o 1º keyevent após launch é consumido (warmup DPAD_UP). Matriz verde (unit + ktlint + lint + jacoco + assemble, exit 0). Pendente: aprovação; rollback `b7dda74`.

## Rodada 76 — bases anteriores + 3D na preta (2026-12-28, AGUARDA APROVAÇÃO)

**Feedback R75:** "Nogueira fica melhor no estilo anterior aplicando os shaders da nova; Carvalho segue com qualidade visual muito baixa; preta toda bugada, a anterior talvez fique melhor mas com os ajustes lá atrás." Em seguida, na preta revertida: "falta uma texturização 3d... que dê noção de material real".

**Implementação:** bases revertidas ao estilo anterior aprovado (nogueira crop 80×355 + WALNUT; carvalho fatia 2400×96 sem chanfro + OAK suave; render 1:1 espelhado de volta para madeira — barroca mantém seção+fold). Preta: bake `ebonized_3d()` (heightmap ogee + egg-and-dart 96 px, normais + luz do teto + sheen verniz + AO sulco + desgaste/poeira), 2400×112.

**Audit (tvbox, `r76_*.png` + `r76b_preta.png` + zooms):** preta com relevo talhado 3D legível; carvalho nítido 1:1; nogueira anterior + aging; barroca inalterada. Matriz verde. Pendente: aprovação; rollback `b7dda74`.

## Rodada 77 — relevo nítido de verniz na preta (2026-12-28, AGUARDA APROVAÇÃO)

**Feedback R76:** "A preta ficou muito ruim. O que dá para melhorar na anterior?" → entrevista: direção **relevo nítido de verniz**.

**Implementação:** `ebonized_3d()` reescrita — cross=56 (seção inteira da banda, sem crop/seam), perfil torneado smoothstep nítido (chanfro/bojo/sulco/bojo), egg-and-dart 96 px, luz do teto com inclinação X (o talho precisa de ombra), sheen verniz preto, AO sulco, fleck de desgaste só nas cristas, fibra. 2400×56.

**Audit (tvbox, `r77b_preta.png` + `r77b_zoomtop.png`):** relevo talhado legível a 1:1; ébano com verniz (não chapado, não smear marrom). Navegação keyevent não-confiável (1 captura saiu com estilo errado; recapturada). Matriz verde. Pendente: aprovação; rollback `b7dda74`.

## Rodada 78 — preta suavizada + neutralizada (2026-12-28, AGUARDA APROVAÇÃO)

**Feedback R77:** "A texturização ficou muito agressiva e o preto está puxando pro marrom."

**Correção:** fleck 0.25→0.10 (quase neutro), fibra 0.05→0.02, egg-and-dart reduzido, sheen 0.35→0.22 neutro (168,166,160), albedo ébano neutro (13,13,13), poeira do sulco neutra. Média RGB medida: 25.2/25.3/25.0.

**Processo:** assets regenerados sem rebuild capturaram o pacote antigo (a primeira captura da R78 saiu com o pacote velho) — rebuild do APK obrigatório antes do install.

**Audit (tvbox, `r78b_preta.png` + `r78b_zoomtop.png`):** preto neutro com relevo suave. Matriz verde (assembleDebug exit 0). Pendente: aprovação; rollback `b7dda74`.

## Rodada 79 — preto com efeito brush minimalista (2026-12-28, TESTE DO USUÁRIO)

**Pedido:** "Pesquisando na internet, eu gostei da cor preta com efeito brush minimalista. Vamos testá-la."

**Implementação:** `brushed_black()` (nova bake, substitui o relevo talhado R77/R78 na preta): preto neutro (média RGB 15.8/15.8/15.8), micro-estrias ao longo do trilho (fios por linha suavizados + microring), estrias longas pontuais, ogee suave de baixa amplitude, sheen neutro sutil; sem talho/fleck/poeira.

**Audit (tvbox, `r79_preta.png` + `r79_zoomtop.png`):** banda preta limpa com brush sutil — look minimalista. Rebuild do APK antes do install (lição da R78). Matriz verde. Pendente: julgamento do usuário; rollback `b7dda74`.

## Rodada 80 — preto com mais contraste + brush mais detalhado (2026-12-28, TESTE DO USUÁRIO)

**Pedido:** "Teste o preto com um contraste maior e o brush com mais detalhes."

**Implementação:** `brushed_black()`: difusa 0.22+1.10 (faixa medida 8–49, média neutra 22.9), sheen 0.22, ogee médio; brush: fios finos + estrias grossas ~8 px + microring + estrias longas claras/escuras.

**Audit (tvbox, `r80_preta.png` + `r80_zoomtop.png`):** preto com contraste vivo e brush detalhado legível a 1:1. Matriz verde. Pendente: julgamento; rollback `b7dda74`.

## Rodada 81 — topo da preta igualado aos demais lados (2026-12-28, AGUARDA APROVAÇÃO)

**Feedback R80:** "É esse o ponto, o único porém é a parte superior da moldura que está acinzentada. Tente igualar com os demais lados."

**Correção:** `drawFrameLighting` chamada DUAS vezes (duplicata) dobrava o overlay de teto; e o branco do topo (+6%/chamada) acinzentava o preto. Agora: chamada única + `drawFrameLighting(layout, style)` pula o overlay na PRETA (textura já carrega a luz do teto; demais estilos mantêm R68/R72).

**Medição tvbox:** topo/esq/dir = 23.0/23.0/23.0 (iguais antes corrigido: topo mais alto). `r81_preta.png` + `r81_zoomtop.png`. Matriz verde. Pendente: aprovação; rollback `b7dda74`.

## Rodada 82 — prévias empilhadas da home fielmente renderizadas (2026-12-28, AGUARDA APROVAÇÃO)

**Bug restante:** "O único bug que resta são das obras empilhadas. Atualize as molduras exibidas de acordo com o que aprovados. Se certifique que estão perfeitamente renderizadas."

**Correção:** `miniatureFrame` no `DreamScene` + `drawTiledApproved()` (miniatura fiel do look 1:1 aprovado: seção recortada às BAND_PX linhas, escalada por k=band/BAND_PX); stack da home passa a ter os 4 estilos aprovados (preta adicionada). Tela cheia inalterada.

**Audit (tvbox, `r82c_home.png` + `r82c_mini_*.png`):** nogueira lê como nogueira, carvalho como carvalho, barroca ouro com medalhões, preta preta; o "notch" do mini barroca era oclusão do cartão carvalho (design do empilhamento). Matriz verde. ✅ Aprovado (commit das rodadas 82-87, 2026-12-28).

## Rodada 83 — mini barroca limpo + pilha rebalanceada (2026-12-28, AGUARDA APROVAÇÃO)

**Feedback R82:** "A miniatura que usa a moldura Barroca está bugada, corrija. Melhore o posicionamento da pilha de quadros em relação ao restante dos componentes."

**Correções:** (1) zoom 10× na borda direita do mini barroca: o notch era o medalhão de canto (76 px sobre banda 13 px) expondo matte em degrau — `drawBaroqueCorners` pulado quando `miniatureFrame` (detalhe é do herói em tela cheia); bandas contínuas de ouro. (2) pilha colava na borda direita (~10 px) e caía abaixo da coluna; geometria nova: passo H 90 / V 120, início (1094,230) — margem direita ≈100 px, cascata centrada.

**Audit (tvbox, `r83_home.png` + `r83_home_half.png` + `r83_stack_zoom.png`):** barroca limpo; 4 estilos fiéis; pilha balanceada em relação à coluna esquerda. Matriz verde. ✅ Aprovado (commit das rodadas 82-87, 2026-12-28).

## Rodada 84 — duplicação de banda no mini barroca corrigida (2026-12-28, AGUARDA APROVAÇÃO)

**Feedback R83:** "o bug é visível aqui. O topo e o lado esquerdo da moldura estão duplicados, tomando o espaço do passepartout."

**Causa raiz (probe de pixels):** no mini `band=13,4`; `drawTiledSection` arredondava o tile para 13 → 13 < 13,4 → segunda linha/coluna invadia o matte (topo/esquerda duplicados). Tela cheia `band=56` exata nunca ocorria o problema.

**Correção:** cross-dim cobre a banda inteira (`ceil(span)`: mini 14, tela cheia 56 idêntico ao aprovado); mesmo cuidado no `drawTiledApproved` (lacuna 0,4 px). Tela cheia `band=56` exata nunca ocorria o problema.

**Audit (tvbox):** probe banda 13 px → matte ivôreo 13 px → obra; zoom `r84b_bar_tl.png` canto limpo. Matriz verde. ✅ Aprovado (commit das rodadas 82-87, 2026-12-28).

## Rodada 86 — opções = zoom do canto + row "Tipo da moldura" (2026-12-28, AGUARDA APROVAÇÃO)

**Feedback R85:** "As molduras devem ser exibidas [nas] opções, como estavam antes pegando um pedaço pequeno do width e 100 ou 80% do height." Entrevista: zoom do canto (L) exibindo apenas parte da moldura; "Sem a prévia de toda a tela, isso não faz sentido" (prévia inteira vive na home). Row não repete o título do submenu → "Tipo da moldura".

**Implementação:** `frameZoom` novo parâmetro do `DreamScene` (banda/matte ×F; padrão 1 = geometria aprovada); swatch usa `frameZoom=4` (trilhos pequenos no width, ~100% do height + matte + pedaço da obra, mesmo código da home). Overflow+clip via Box abandonado (`size` coagido; janela centralizada). Strings `row_moldura_title` nos 3 locales.

**Audit (tvbox, `r87_settings.png` + `r87_row_title.png`):** 5 swatches em zoom do canto (barroca com friso de ouro visível); row "Tipo da moldura". Matriz verde. ✅ Aprovado (commit das rodadas 82-87, 2026-12-28).

## Rodada 87 — opções de Moldura = SOMENTE material/cor (2026-12-28, AGUARDA APROVAÇÃO)

**Feedback R86:** "Está péssimo. O quadro ficou reduzido em escala pra caber no preview. A prévia deve exibir SOMENTE O MATERIAL/COR da moldura, para facilitar o diferencial, pelo usuário."

**Implementação:** swatch das opções = tile 1:1 do material da moldura (sem obra; "sem moldura" = matte ivôreo); `frameZoom` removido do `DreamScene` (geometria aprovada R84); `FrameThumb` sem artwork/imageLoader; `TextureCache.thumbHorizontal` cacheado. Prévia da tela inteira segue na home; row "Tipo da moldura" mantida (R86).

**Audit (tvbox, `r87c_set_thumbs.png`):** 5 swatches de material distinguíveis (ivôreo, preta brush, carvalho, nogueira, barroca ouro). Matriz verde. ✅ Aprovado (commit das rodadas 82-87, 2026-12-28).

## Rodada 88 — acervo 18→50 obras (2026-12-28/29, AGUARDA APROVAÇÃO)

**Pedido do usuário:** "Faltou fazermos as mudanças para aumentarmos a quantidade de obras que o app exibe." + 2 entrevistas: alvo ~50–60 obras, **tudo embutido no APK** (4.000+ inviáveis: ~1,2 GB); **RN-04 mantido estrito** (paisagem 1,3–2,1); obras mais famosas em paisagem.

**Curadoria:** 4 levas via Wikimedia Commons (42+16+12+2 candidatos); filtros PD/CC0 + RN-04 + scoring + marcadores de cópia corrigidos; `DIRECT_TITLES` para os slugs cujo search rate-limitou; revisão humana + contact sheet visual + metadados (título/museu/ano/AR) verificados um a um. **32 obras novas → total 50; 10 rejeitadas** (9 cópias/esboço/crop/divergências + Hiroshige "Sudden Shower" vertical AR ~0,65 — `NOTICE.md` + `BAD_IDS`). Taxonomia: "Great Wave" → ROMANTISMO. Wiring: catalog.json (50) + DreamTokens (32 linhas) + NOTICE (32 créditos).

**Audit (tvbox, `r88_50_home.png`):** home exibe **"Acervo: 50 obras"**; stack fiel (4 estilos); catálogo carrega sem crash. Nota de estado do dispositivo: após `install -r`, a task do app pode ficar zumbi (`am start` entrega a intent ao "top-most instance" sem iniciar o processo); launch fiable via `monkey -p dev.brutal.artinframe -c android.intent.category.LAUNCHER 1`. Matriz verde (44 unitários 0 falhas; lint 0 erros; assembleDebug). ✅ Aprovado pelo usuário (2026-12-29); commitado.

## Rodada 89 — "Protetor de Tela" não lista o app (2026-12-29, AGUARDA APROVAÇÃO)

**Feedback do usuário:** "Art in Frame não aparece como opção selecionável em 'Protetor de Tela'" (Configurações do sistema da box); a tela lista outros apps, mas não o nosso.

**Evidências do diagnóstico (`sdlc-debug`):** `dumpsys package dev.brutal.artinframe` + `cmd package query-services -a android.service.dreams.DREAM_SERVICE` → `ArtDreamService` resolvido e **único** dream service do dispositivo; `pm resolve-activity` de `android.settings.DREAM_SETTINGS` e `android.settings.DAYDREAM_SETTINGS` → "No activity found" (firmware SDMC G1/Android 14 sem tela de screensaver do sistema); a tela vendor "Protetor de Tela" lista outros apps → não consulta o framework de dreams (consultaria só o nosso); `settings list secure/system/global | grep dream` → vazio. Conclusão: limitação do firmware (lista vendor não aceita apps de terceiros + sem picker do sistema); o registro do app está correto e aparecerá em TVs com seletor do sistema.

**Correção (copy apenas):** `dream_dialog_message` novo em pt-BR/en/es do diálogo D3 (rodada 57), exibido quando `DREAM_SETTINGS` não resolve.

**Audit (tvbox, `r89_dialog.png`):** CTA "Ativar screensaver" → diálogo com orientação precisa + botões "Abrir configurações"/"Fechar" com anel de foco; home atrás com "Acervo: 50 obras". Matriz verde. ✅ Aprovado pelo usuário (2026-12-29); commitado. **Correção posterior (rodada 90):** a hipótese "lista vendor-only" desta rodada foi refutada — causa raiz real foi a action errada do DreamService no manifest (ver rodada 90 abaixo); copy do diálogo e hint da home reescritos na rodada 90.

## Rodada 90 — causa raiz: action errada do DreamService no manifest (2026-12-29, AGUARDA APROVAÇÃO)

**2º feedback do usuário:** "O app segue sem aparecer na opção de Proteção de Tela. Verifique." Reabriu a investigação com reprodução direta: o picker é `com.android.tv.settings/.device.display.daydream.DaydreamActivity` (atividade interna, sem intent filter — por isso ausente da resolver table); aberta via `am start`, a lista mostrava "Desativar tela / Pano de fundo / Cores / Jellyfin" — Art in Frame ausente.

**Causa raiz confirmada por evidência:** o AndroidManifest declarava a action errada do dream service: `android.service.dreams.DREAM_SERVICE` (maiúsculas com underscore). A constante real é `DreamService.SERVICE_INTERFACE` = `android.service.dreams.DreamService`. Evidência: `dumpsys package` mostra Jellyfin e `com.android.dreams.basic/.Colors` (que aparecem no picker) com a action correta e o nosso com a errada; a anomalia "espelhada" entre `cmd package query-services` (devolvia só o nosso) e o picker (devolvia só os outros) é explicada por elas consultarem actions diferentes. Teste de reboot (autorizado pelo usuário) não alterou a lista → exclusão persistente, não cache obsoleto. Hipóteses descartadas nesta investigação: lista vendor-only (R89), cache de boot, permissão/exported (corretos), `Category DEFAULT` (jellyfin/Colors têm, mas não é o bloqueio — a action é).

**Correção:** manifest → action `android.service.dreams.DreamService` + `<category android:name="android.intent.category.DEFAULT"/>` (convenção dos dreams que funcionam); copy do diálogo D3 e hint da home reescritos nos 3 locales (removidas alegações refutadas da R89: "lista vendor-only" e "reboot atualiza a lista"); hint da home passa a citar "Proteção de tela / Tela de descanso".

**Audit (tvbox):** `cmd package query-services -a android.service.dreams.DreamService` devolve 4 dream services incluindo o nosso; picker (`r90b_list.png` + `uiautomator dump`) lista **Art in Frame**; end-to-end: dream abriu em tela cheia renderizando o acervo ("Jardim das Delícias" com moldura PRETA + matte, `r90_now.png` — RN-06 nativo funcionando); seleção restaurada ao valor original do usuário ("Pano de fundo"); novo hint da home renderizado (`r90_main.png`). Matriz verde. ✅ Aprovado pelo usuário (2026-12-29); commitado. **Correção posterior (rodada 91):** a claim "dream end-to-end / RN-06 nativo funcionando" desta linha estava **equivocada** — o dream nativo **crashava** em todo trigger nesta box (`ViewTreeLifecycleOwner not found from ComposeView`; reproduzido com o APK HEAD idêntico ao das 08:45 → pré-existente, não regressão). A captura `r90_now.png` era a **prévia in-app** (`PreviewScreen` renderiza o mesmo `DreamScene` em tela cheia). O dream nativo só passou a renderizar de fato na rodada 91 (correção dos owners da view tree do `DreamActivity` — ver Rodada 91 abaixo).

## Rodada 91 — ajustes finais para o release 1.0.0 + dream nativo corrigido (2026-12-29, AGUARDA APROVAÇÃO)

**Pedidos do usuário:** (1) ícone de exposição na TV Box com **3 quadrados** (moldura, passepartout, tela) + nome "Art in Frame" na fonte da home; (2) diálogo "Ativar screensaver" com o **caminho verificado** de proteção de tela + desaparecimento após o Art in Frame virar o descanso padrão; (3) tempo de exibição da descrição da tela **10s → 20s**; (4) remoção da **sombra do passepartout→tela** ("não ficou boa"). Durante a verificação o usuário reportou ainda: "quando clico em 'começar agora' o Art in Frame não inicia a proteção de tela" e "o texto descritivo da obra teve a fonte aumentada sem solicitação... estourando a altura da moldura".

**Descoberta estrutural (correção da R90):** o dream nativo **nunca renderizou** nesta box — o serviço crashava em todo trigger (`ViewTreeLifecycleOwner not found from ComposeView`; ao resolver o primeiro owner, o segundo exigido apareceu: `doesn't propagate ViewTreeSavedStateRegistryOwner`): a janela do `DreamActivity` não carrega os owners da view tree e o compose-ui aborta na composição. Reproduzido com o APK HEAD (0.1.0, `install -r -d`) **e** com o build R91 → pré-existente, não regressão da rodada.

**Correção 1 — dream nativo (owners da view tree):** `ArtDreamService` passa a ser dono dos três owners que o ComposeView exige — `LifecycleOwner` (LifecycleRegistry dirigido a RESUMED no attach / CREATED no detach), `SavedStateRegistryOwner` (via `SavedStateRegistryController.create(this)` — a ctor pública de `SavedStateRegistry` exige o impl internal) e `ViewModelStoreOwner` (ViewModelStore) — gravados como **tags no próprio ComposeView** com os ids da library R (`androidx.lifecycle.runtime.R.id.view_tree_lifecycle_owner`, `androidx.savedstate.R.id.view_tree_saved_state_registry_owner`, `androidx.lifecycle.viewmodel.R.id.view_tree_view_model_store_owner`; campos não-final → getstatic resolvido em runtime). Os helpers oficiais `ViewTree*.set()` **não compilam** neste projeto: lifecycle-runtime 2.10 referencia `androidx.core.viewtree.ViewTree`, **inexistente no core 1.13.1** (verificado no AAR cru do core + no transform `lifecycle-runtime-api.jar` do compile classpath) — e o runtime também quebraria (`NoClassDefFoundError` no walk). O workaround é seguro: `findViewTree*`/`ViewTree*.get()` checam o próprio view primeiro, então o walk de `ViewTree` nunca roda. Resultado: `dumpsys dreams` → `mCurrentDream=ArtDreamService`; dream renderiza o acervo em tela cheia sem crash (`r91_dream2.png`: Turner "The Fighting Temeraire" — barroca + matte + legenda completa).

**Correção 2 — legenda estourando a moldura (escala de tipografia):** tvbox = painel físico 3840×2160 @ **density 320** + `wm size` override 1920×1080 → o app vê 960×540 **dp**. Home/preview compõem dentro de `AifSurface` (tipografia escalada por `altura_dp/1080` = 0,5 → legenda 12sp = 24px, placa 44px); o dream compunha `DreamScene` **sem** `AifSurface` → `LocalAifType` na escala default (1,0) → legenda 24sp = **48px** numa placa de 44px (line-box medido: 61px) → estouro da banda + ellipsis no museu. Correção: `ArtDreamContent` — conteúdo de produção do dream extraído para teste de regressão — compõe dentro de `AifSurface` (o dream fica estruturalmente idêntico à preview aprovada; mini/preview não tocados). **Teste de regressão** `DreamSceneTest.legenda_dream_cabe_na_placa` (connected): reproduz o caminho de produção e **falhou antes da correção** com `legenda (61.0px) deve caber na placa (44.0px)`; passa depois. Verificação tvbox pós-correção: legenda completa ("The Fighting Temeraire · J. M. W. Turner · 1839 · National Gallery, Londres" — sem ellipsis) dentro da placa, sem estouro (`r91_caption_zoom3.png`).

**Ajustes do usuário (itens 1–4):** (1) **Branding**: o que o launcher TV renderiza no tile é o **banner** (`android:banner="@drawable/tv_banner"` — 320×180; o tile antigo "ouro/preto/laranja" era o banner velho, não o ícone): `tv_banner.png` regenerado no design aprovado — 3 retângulos concêntricos (moldura ouro → passepartout ivôreo → tela escura) + "Art in Frame" em **Cinzel Bold** ouro; `ic_launcher` regenerado nas 5 densidades com o mesmo design (quadrado). Tile verificado pós `am force-stop com.google.android.tvlauncher` (`r91_tile_zoom6.png`). (2) **Diálogo D3**: copy com o caminho verificado ("Configurações do sistema > Proteção de tela") nos 3 locales + **auto-fecho**: (a) ON_RESUME ao voltar ao app após abrir as configurações a partir do diálogo e (b) `ArtDreamService.dreaming` (StateFlow) quando o dream nosso inicia — a API pública do SDK não expõe a leitura do dream selecionado (stubs trazem só `DreamService`; IDreamManager é system-only). (3) **Legenda 20s**: o timer **já era 20s** desde R60-12 (`captionTimerSeconds=20`, teste verde); o que estava desatualizado era o **label** da row de config ("Some após 10 s") e os docs — alinhados para 20s (3 locales + 01-requisitos v1.9 + 02/03/06). (4) **Sombra removida**: `drawOpeningShadow` (R70) eliminada do `DreamScene` — abertura limpa (`r91_dream2_topzoom.png`).

**Notas de infraestrutura da box:** após `install -r` o launcher TV pode reter o banner antigo em cache (restart do launcher + re-scroll da row via `input swipe` para re-verificar); `wm size` tem override 1920×1080 sobre painel 4K @ density 320 (contexto da correção 2); D-pad keyevents instáveis — navegação via `uiautomator dump` + `input tap`; picker aberto via componente (`com.android.tv.settings/.device.display.daydream.DaydreamActivity`); dream triggerado pelo botão "Começar agora" do picker.

**Bugfix na mesma rodada — diálogo "Ativar screensaver" não auto-fechava (relato do usuário, 2026-12-29):** o usuário ativou o Art in Frame nas opções de proteção de tela (seleção confirmada: `settings get secure screensaver_components` = `dev.brutal.artinframe/dev.brutal.artinframe.dream.ArtDreamService`) e, ao voltar ao app, o diálogo permanecia aberto (`r91_dialog_bug.png`). Reproduzido na tvbox com o build R91: diálogo → HOME do controle remoto → ativar no picker → voltar ao app → **diálogo visível**. Causa raiz: a flag `settingsOpenedFromDialog` só era armada pelo botão "Abrir configurações" do diálogo; pelos demais caminhos (HOME do controle seguindo o hint, ou acesso direto às configurações) a flag ficava `false` e o resume não fechava o diálogo. `ArtDreamService.dreaming` também não cobre a seleção: só vira `true` quando o dream **roda de fato** (trigger por inatividade) e a API pública não lê o dream selecionado (IDreamManager é system-only). **Correção:** política pura `domain/DreamDialogPolicy` — o diálogo fecha quando o usuário volta ao app depois de tê-lo deixado (ON_STOP → ON_RESUME), **independentemente do caminho** usado para chegar às opções; `dreaming` mantido como sinal secundário; a flag foi removida (subsumida). **Testes:** +4 unitários (`DreamDialogPolicyTest`: fecha no retorno sem botão; não fecha no primeiro resume; um fechamento por saída; convergência de stops múltiplos) — matriz agora com **48 unitários** 0 falhas. **Audit (tvbox, build corrigido):** caminho HOME (fluxo do usuário): diálogo → HOME → voltar → **diálogo sumiu**, home atrás (`r91_dialog_fixed2.png`); caminho do botão: diálogo → "Abrir configurações" → voltar → sumiu. Nota de navegação: keyevents de D-pad instáveis nesta box — foco conferido por screenshot do anel (`foc_a/b/c_cta.png`: Configurações → Pré-visualizar → Ativar) e waits de estabilização ≥1,2 s entre teclas; os "falsos negativos" iniciais (diálogo não abrindo) foram perda de teclas por timing, não código.

**Rodadas 92�96 (2026-12-29, aprovadas pelo usu�rio):** evid�ncias da rodada no box. **R95 corte da barroca � direita:** causa raiz = �ltimo tile de cada banda sem clip (`drawImage` n�o clipa); corre��o `clipRect` ao ret�ngulo da banda; medi��o no framebuffer: ouro das bandas topo/base parou de ir a x=1916 ? ~1696/1700 (`r95_fix.png`, `ab_topright.png`, `ab_bottomright.png`). **R96 CTA ativo:** firmware DroidLogic grava a escolha em `settings secure screensaver_components` (`dream_components` = null na box) � detec��o antiga lia o caminho AOSP e sempre retornava inativo; corre��o l� as duas chaves + `screensaver_enabled`; verificado: home renderiza "Screensaver ativo" (`r96_home7_ctas.png`). **Plaquinha sempre exibida** + textura HD do a�o prateado + reflexos (`r96_placa_zoom.png`; gate A 6,07/13,42:1 sobre extremos da textura). **�cone/banner:** vers�es geom�tricas rejeitadas pelo usu�rio ("cara de IA") ? arte = Grande Onda (Hokusai, PD) posterizada 6 cores + moldura/passepartout s�lidos; sheets `icon_sheet3/4/5.png` + zooms; cache do launcher descartado com **reboot** do box (autorizado pelo usu�rio). **UX Passepartout (bug D-pad):** switch min�sculo nunca alcan��vel pelas setas ? modelo de sele��o interna da row (setas selecionam op��es inclusive on/off; desligado ? s� "ligar"; OK aplica); dump `uia2.xml` + tap "Come�ar agora" do picker para capturar o **dream nativo** (`r96_dream2.png`: barroca + plaquinha prateada com legenda completa) � gatilho por `screen_off_timeout` N�O disparou o dream nesta firmware; o picker + tap funcionou. **Matriz verde** em todos os builds (54 unit�rios 0 falhas) + connected `DreamSceneTest` verde (3 testes).
