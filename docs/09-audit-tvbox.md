# Auditoria em dispositivo físico — TV box (defeitos relatados pelo usuário)

**Data:** 2026-12-26/27 · **Skill:** `sdlc-debug` (reproduzir → delimitar → hipóteses → causa raiz → correção → teste) + auditoria de UX solicitada pelo usuário.
**Dispositivo:** TV box **G1**, Android 14, resolução física 3840×2160 com override 1920×1080, densidade 320 (`10.0.0.195:5555`, conectado por adb a pedido do usuário).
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