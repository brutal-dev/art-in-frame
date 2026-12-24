# NOTICE — Art in Frame

Materiais de terceiros usados no protótipo e (futuramente) no produto. A textura
procedural própria (`docs/assets/frames/gen_textures.py`) é do projeto (open
source) e não requer crédito.

## CC BY 2.0 — Auckland Museum Collections (Auckland, Aotearoa New Zealand)

- Obra: "Picture frames" (amostras de molduras de madeira), Wikimedia Commons.
- Uso nos crops: `crop-black-rail.jpg` (estilo Preta), `crop-bronze-rail.jpg`
  (estilo Nogueira).
- Ajustes aplicados: rotação do conjunto para alinhar os trilhos, recorte, e
  atenuação de cor (toning) do brilho (sheen) na moldura preta — ajuste de cor,
  não estilização.
- Fonte: https://commons.wikimedia.org/wiki/File:Picture_frames_(51369474157).jpg
- Licença: https://creativecommons.org/licenses/by/2.0/

## CC0 — Kurt Kaiser

- Obra: "Pressed pine wood grain and texture close up", Wikimedia Commons.
- Uso: strips por-banda do estilo Carvalho (`strip-carv-top.jpg`,
  `strip-carv-left.jpg`, v1.20–v1.21) cortadas do original em resolução
  total (4608×3456).
- Fonte: https://commons.wikimedia.org/wiki/File:Pressed_pine_wood_grain_and_texture_close_up.jpg
- Licença: https://creativecommons.org/publicdomain/zero/1.0/

## CC0 — Royal Collection Trust (via Wikimedia Commons)

- Obra: "Gallery of Painting RCW Roslin" (retrato com moldura talhada escura).
- Uso no crop: `cand-preta.jpg` (estilo Preta) — canto escurecido/dessaturado
  (ajuste de cor) simulando moldura ebonizada talhada.
- Fonte: https://commons.wikimedia.org/wiki/File:Gallery_of_Painting_RCW_Roslin.jpg
- Domínio público.

## CC0 — Hans Memling

- Obra: "Portrait of Tommaso di Folco Portinari" (ca. 1470), Wikimedia Commons.
- Uso no crop: `cand-memling.jpg` (estilo Nogueira) — canto do quadro espelhado
  horizontalmente para L à esquerda; a mesma imagem exata (upload `51a65f8f…`)
  é usada no herói do screensaver em frames de clip por banda (v1.24).
- Fonte: https://commons.wikimedia.org/wiki/File:Hans_Memling_-_Portrait_of_Tommaso_di_Folco_Portinari_(ca._1470).jpg
- Domínio público.

## Public domain — Bode-Museum (Staatliche Museen zu Berlin)

- Obra: fotografia do painel com acanto dourado em folha de ouro
  (DSC02426), Wikimedia Commons.
- Uso no crop: `crop-baroque-base.jpg` (estilo "Dourada barroca").
- Fonte: https://commons.wikimedia.org/wiki/File:Portrait_of_the_Painter_Georg_Dillis_by_Johann_Peter_Melchior_(1741-1825),_alabaster_in_a_wooden_frame_-_Bode-Museum-_DSC02426.JPG
- Domínio público.

## Public domain — J. M. W. Turner e John Constable (via Wikimedia Commons)

- Obras: "The Fighting Téméraire tugged to her last Berth to be broken" (1839, Turner) e "The Hay Wain" (1821, Constable), National Gallery — domínios públicos por prazo expirado.
- Uso: artes das prévias empilhadas da tela inicial (rodada 40): `Prévia/Screensaver 2` (Turner) e `Prévia/Screensaver 3` (Constable); thumbnails 1600 px.
- Fontes: https://commons.wikimedia.org/wiki/File:Turner,_J._M._W._-_The_Fighting_T%C3%A9m%C3%A9raire_tugged_to_her_last_Berth_to_be_broken.jpg e https://commons.wikimedia.org/wiki/File:John_Constable_-_The_Hay_Wain_(1821).jpg
- Domínio público (crédito opcional; registrado por transparência).

## Domínio público — Starter Pack (Etapa 4, `app/src/main/res/drawable-nodpi/`)

- Obras (todas PD por prazo expirado, via Wikimedia Commons; WebP q80 1280 px próprio):
  - "The Fighting Téméraire" (1839, J. M. W. Turner) — `starter_temeraire.webp` (também creditado acima para as prévias).
  - "The Hay Wain" (1821, John Constable) — `starter_haywain.webp` (também creditado acima).
  - "Flatford Mill (Scene on a Navigable River)" (1816, John Constable) — `starter_flatford.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Flatford-Mill.jpg
  - "The Garden of Earthly Delights" (c. 1500, Hieronymus Bosch) — `starter_garden.webp`. Fonte: https://commons.wikimedia.org/wiki/File:The_Garden_of_earthly_delights.jpg
  - "The Great Wave off Kanagawa" (c. 1831, Katsushika Hokusai) — `starter_greatwave.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Tsunami_by_hokusai_19th_century.jpg
- Ajustes: redimensionamento para 1280 px de largura + conversão WebP (qualidade 80) — ajuste de formato/tamanho, não estilização.
- Metadados (período/museu) no catálogo embutido `app/src/main/assets/starter-pack/catalog.json`; períodos da taxonomia do app (RF-14 v1.5) por era.

## Uso no produto (Etapa 5, fatia F4 — `app/src/main/res/drawable-nodpi/`)

- Texturas de banda geradas por `docs/assets/frames/gen_app_bands.py` (recortes e
  redimensionamentos das fontes acima; conversão WebP — ajuste de formato/tamanho, não
  estilização):
  - `frame_carvalho_h.webp` / `frame_carvalho_v.webp` — fatias do veio de pinho
    (CC0 Kurt Kaiser, creditado acima).
  - `frame_nogueira_h.webp` / `frame_nogueira_v.webp` — crop da face do trilho esquerdo de
    `cand-memling.jpg` (CC0 Memling, creditado acima); as bandas top/bottom usam a mesma
    região rotacionada 90° (veio ao longo da banda).
  - `frame_baroque_base.webp` — `crop-baroque-base.jpg` (PD Bode-Museum, creditado acima)
    como camada-base única mapeada ao anel da moldura (sem tile, continuo no canto).
  - `frame_preta_h.webp` / `frame_preta_v.webp` — textura procedural própria do projeto
    (`black.png`, `gen_textures.py`; sheen ebonizado): sem crédito de terceiros.
  - `matte_texture.webp` (papel do passepartout) e `linen_texture.webp` (linho do preset
    "Tela Matte") — texturas procedurais próprias do projeto.

## Referência histórica (não usada no protótipo)

- `docs/assets/frames/baroque-source.jpg` — foto CC0 do Metropolitan Museum of
  Art (moldura barroca), mantida como referência histórica das rodadas 8–9.
