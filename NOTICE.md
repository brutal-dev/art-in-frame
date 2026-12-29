# NOTICE — Art in Frame

Materiais de terceiros usados no protótipo e (futuramente) no produto. A textura
procedural própria (`docs/assets/frames/gen_textures.py`) é do projeto (open
source) e não requer crédito.

## CC BY 2.0 — Auckland Museum Collections (Auckland, Aotearoa New Zealand)

- Obra: "Picture frames" (amostras de molduras de madeira), Wikimedia Commons.
- Uso nos crops: `crop-black-rail.jpg` (estilo Preta), `crop-bronze-rail.jpg`
  (estilo Nogueira). **R76:** não usados no produto (preta voltou ao procedural + aging;
  nogueira usa Memling CC0) — mantidos como referência histórica.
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

### Rodada 62 (2026-12-28) — expansão do Starter Pack (13 obras, WebP q90 1280 px próprio)

Curadoria PD via Wikimedia Commons (pipeline `docs/assets/artworks/gen_starter_pack.py`;
verificação de licença + filtro RN-04 paisagem 1,3–2,1 + revisão humana das candidatas;
relatório em `docs/assets/artworks/starter_pack_report.json`). Todas **domínio público por
prazo expirado**; ajustes apenas de redimensionamento (≤1280 px de largura) e conversão
WebP q90 — formato/tamanho, não estilização. Períodos: Renascimento 3, Barroco 4,
Romantismo 2, Modernismo 3 (catálogo total: 18 obras nos 4 períodos).

- "The Birth of Venus" (1485, Sandro Botticelli) — `starter_birth_venus.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Sandro_Botticelli_-_La_nascita_di_Venere_-_Google_Art_Project_-_edited.jpg
- "The School of Athens" (1511, Raphael) — `starter_school_athens.webp`. Fonte: https://commons.wikimedia.org/wiki/File:%22School_of_Athens%22_by_Raphael,_Raphael_Rooms,_Vatican_Museum_(48466167851).jpg
- "The Creation of Adam" (1512, Michelangelo) — `starter_creation_adam.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Michelangelo_Bonarroti_-_The_Creation_of_Adam,_ceiling_(unrestored).jpg
- "The Last Supper" (1498, Leonardo da Vinci) — `starter_last_supper.webp`. Fonte: https://commons.wikimedia.org/wiki/File:The_Last_Supper_-_Leonardo_Da_Vinci_-_High_Resolution_32x16.jpg
- "The Rokeby Venus" (1647, Diego Velázquez) — `starter_rokeby.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Diego_Vel%C3%A1squez_-_Rokeby_Venus.jpg
- "The Triumph of Bacchus" (1629, Diego Velázquez) — `starter_triumph_bacchus.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Diego_Vel%C3%A1squez_-_The_Triumph_of_Bacchus_(Los_Borrachos,_The_Topers)_-_WGA24375.jpg
- "The Syndics" (1662, Rembrandt) — `starter_syndics.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Rembrandt_-_De_Staalmeesters-._het_college_van_staalmeesters_(waardijns)_van_het_Amsterdamse_lakenbereidersgilde_-_Google_Art_Project.jpg
- "Embarkation of the Queen of Sheba" (1648, Claude Lorrain) — `starter_embarkation_sheba.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Claude_Lorrain_-_Seaport_with_the_Embarkation_of_the_Queen_of_Sheba_-_WGA05002.jpg
- "Fine Wind, Clear Morning (Red Fuji)" (c. 1831, Katsushika Hokusai) — `starter_red_fuji.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Katsushika_Hokusai_-_Fine_Wind,_Clear_Morning_(Gaif%C5%AB_kaisei)_-_Google_Art_Project.jpg
- "The Raft of the Medusa" (1819, Théodore Géricault) — `starter_raft_medusa.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Th%C3%A9odore_G%C3%A9ricault_-_The_Raft_of_the_Medusa_-_WGA08630.jpg
- "Impression, Sunrise" (1872, Claude Monet) — `starter_impression_sunrise.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Claude_Monet,_Impression,_soleil_levant,_1872.jpg
- "Water Lilies — Reflections of Weeping Willows" (1916, Claude Monet) — `starter_water_lilies.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Water_Lilies,_Reflections_of_Weeping_Willows_(1916)_Claude_Monet_-_NMWA,_Tokyo_(W_1971).jpg
- "Luncheon of the Boating Party" (1881, Pierre-Auguste Renoir) — `starter_luncheon_boating.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Pierre-Auguste_Renoir_-_Luncheon_of_the_Boating_Party_-_Google_Art_Project.jpg
- "View of Delft" (1660, Johannes Vermeer) — `starter_view_delft.webp`. Fonte: https://commons.wikimedia.org/wiki/File:View%20of%20Delft%20-%20Jan%20Vermeer%20van%20Delft.png (PD).
- "Drunkenness of Noah" (1510, Michelangelo) — `starter_noah_drunkenness.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Michelangelo%2C%20Drunkenness%20of%20Noah%2000.jpg (PD).
- "Creation of Eve" (1510, Michelangelo) — `starter_sist_eve.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Michelangelo%2C%20Creation%20of%20Eve%2000.jpg (PD).
- "The Flagellation of Christ" (1460, Piero della Francesca) — `starter_flagellation_piero.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Piero%20della%20Francesca%20-%20The%20Flagellation%20-%20WGA17600.jpg (PD).
- "The Avenue at Middelharnis" (1689, Meindert Hobbema) — `starter_middelharnis.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Hobbema%20Het%20laantje%20van%20Middelharnis.jpg (PD).
- "Snow Storm - Steam-Boat off a Harbour's Mouth" (1842, J. M. W. Turner) — `starter_snow_storm.webp`. Fonte: https://commons.wikimedia.org/wiki/File:J.M.W.%20Turner%20%E2%80%93%20Snow%20Storm%20-%20Steam-Boat%20off%20a%20Harbour%27s%20Mouth.jpg (PD).
- "Ulysses Deriding Polyphemus" (1829, J. M. W. Turner) — `starter_ulysses_polyphemus.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Turner%20-%20Ulysses%20deriding%20Polyphemus%201829.jpg (PD).
- "The Second of May 1808" (1814, Francisco Goya) — `starter_second_may.webp`. Fonte: https://commons.wikimedia.org/wiki/File:The%20Second%20of%20May%201808%2C%20Francisco%20de%20Goya.jpg (PD).
- "Regatta at Argenteuil" (1872, Claude Monet) — `starter_monet_regatta.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Claude%20Monet%20-%20Regattas%20at%20Argenteuil%20-%20Google%20Art%20Project.jpg (PD).
- "Meadows near Greifswald" (1822, Carl Friedrich) — `starter_friedrich_greifswald.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Caspar%20David%20Friedrich%20-%20Meadows%20near%20Greifswald%20-%20WGA8267.jpg (PD).
- "The Jewish Cemetery" (1655, Jacob van Ruisdael) — `starter_ruisdael_jewish_cemetery.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Jewish%20Cemetery%20Ruisdael.jpg (PD).
- "The Chalk Cliffs on Rügen" (1818, Carl Friedrich) — `starter_friedrich_rugen.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Kreidefelsen%20auf%20R%C3%BCgen%20%28Caspar%20David%20Friedrich%29-WUS03299.jpg (PD).
- "Abbey in the Oakwood" (1810, Carl Friedrich) — `starter_friedrich_abby.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Caspar%20David%20Friedrich%20-%20Abtei%20im%20Eichwald%20-%20Google%20Art%20Project.jpg (PD).
- "Wheat Field with Cypresses" (1889, Vincent van Gogh) — `starter_vangogh_cypresses.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Wheat%20Field%20with%20Cypresses%20MET%20LC-EP%201993%20132%20suppl%20CH-001.jpg (CC0).
- "The Regents of the Oude Mannenhuis" (1664, Frans Hals) — `starter_hals_regents.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Hals%2C%20Frans%20-%20Regentessen-van-het-oudemannenhuis.jpg (PD).
- "Two Horsemen near a Fountain" (1650, Philips Wouwerman) — `starter_wouwerman_landscape.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Wouwerman%2C%20Philips%20-%20Two%20Horsemen%20near%20a%20Fountain%20-%20Google%20Art%20Project.jpg (PD).
- "Dedham Vale" (1810, John Constable) — `starter_constable_dedham.webp`. Fonte: https://commons.wikimedia.org/wiki/File:%27Dedham%20Vale%27%20by%20John%20Constable%2C%20Dayton.jpg (PD).
- "The Massacre of the Innocents" (1638, Peter Paul Rubens) — `starter_rubens_massacre.webp`. Fonte: https://commons.wikimedia.org/wiki/File:The%20Massacre%20of%20the%20Innocents%20by%20Rubens%20%281638%29%20-%20Alte%20Pinakothek%20-%20Munich%20-%20Germany%202017.jpg (PD).
- "Primavera" (1482, Sandro Botticelli) — `starter_primavera.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Sandro%20Botticelli%20-%20La%20Primavera%20-%20Google%20Art%20Project.jpg (PD).
- "Landscape with a Windmill" (1646, Jacob van Ruisdael) — `starter_ruisdael_windmill.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Jacob%20van%20Ruisdael%20-%20Landscape%20with%20a%20Windmill%20-%201967.19%20-%20Cleveland%20Museum%20of%20Art.tiff (PD).
- "River Landscape with Fishing Boats" (1634, Jan van Goyen) — `starter_vangoyen_river.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Jan%20van%20Goyen%20-%20River%20Landscape%20with%20Fishing%20Boats%20-%201969.55%20-%20Fogg%20Museum.jpg (PD).
- "A Distant View of Dordrecht" (1650, Aelbert Cuyp) — `starter_cuyp_dortrecht.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Aelbert%20Cuyp%20-%20A%20Distant%20View%20of%20Dordrecht%2C%20with%20a%20Sleeping%20Herdsman%20and%20Five%20Cows%20%28%27The%20Small%20Dort%27%29%20NG%20NG%20NG962.jpg (PD).
- "Italian Landscape with a View of a Harbor" (1650, Jan Both) — `starter_both_italian.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Italian%20Landscape%20with%20a%20View%20of%20a%20Harbor%20by%20Jan%20Both%20Rijksmuseum%20Amsterdam%20SK-A-49.jpg (PD).
- "The Fighting Temeraire" (1839, J. M. W. Turner) — `starter_fight_temeraire.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Turner%2C%20J.%20M.%20W.%20-%20The%20Fighting%20T%C3%A9m%C3%A9raire%20tugged%20to%20her%20last%20Berth%20to%20be%20broken.jpg (PD).
- "Snow Storm: Hannibal and his Army Crossing the Alps" (1812, J. M. W. Turner) — `starter_hannibal_alps.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Joseph%20Mallord%20William%20Turner%20-%20Snow%20Storm%2C%20Hannibal%20and%20his%20Army%20Crossing%20the%20Alps%20-%20WGA23167.jpg (PD).
- "The Oxbow" (1836, Thomas Cole) — `starter_oxbow.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Cole%20Thomas%20The%20Oxbow%20%28The%20Connecticut%20River%20near%20Northampton%201836%29.jpg (PD).
- "Heart of the Andes" (1859, Frederic Edwin Church) — `starter_church_andes.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Church%20Heart%20of%20the%20Andes.jpg (PD).
- "The Great Wave off Kanagawa" (1831, Katsushika Hokusai) — `starter_great_wave.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Katsushika%20Hokusai%20-%20The%20Great%20Wave%20off%20the%20Coast%20of%20Kanagawa%20LCCN2008660568.jpg (PD).
- "Dance at Le Moulin de la Galette" (1876, Pierre-Auguste Renoir) — `starter_moulin_galette.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Auguste%20Renoir%20-%20Dance%20at%20Le%20Moulin%20de%20la%20Galette%20-%20Google%20Art%20Project.jpg (PD).
- "A Sunday on La Grande Jatte" (1884, Georges Seurat) — `starter_grande_jatte.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Georges%20Seurat%20-%20A%20Sunday%20on%20La%20Grande%20Jatte%20--%201884%20-%20Google%20Art%20Project.jpg (PD).
- "The Hunters in the Snow" (1565, Pieter Bruegel the Elder) — `starter_bruegel_hunters_snow.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Pieter%20Bruegel%20the%20Elder%20-%20Hunters%20in%20the%20Snow%20%28Winter%29%20-%20Google%20Art%20Project.jpg (PD).
- "The Course of Empire: The Consummation of the Empire" (1836, Thomas Cole) — `starter_course_empire.webp`. Fonte: https://commons.wikimedia.org/wiki/File:Cole%20Thomas%20The%20Consummation%20The%20Course%20of%20the%20Empire%201836.jpg (PD).

Curadorias rejeitadas na revisão humana (não embutidas): cópia de Fantin-Latour
*"(after Paolo Veronese)"* (misattribuição), esbozo *"Study of Bodies — Liberty Leading
the People"* (não é o quadro final) e *"Starry Night Drawing"* (desenho; a pintura real,
AR 1,25, é incompatível com RN-04). **Rodada 88:** cópias *"Belshazzar's Feast (copy
after Rembrandt, Salford 1857)"* e *"Village Kermess (after Teniers)"*, esboço a lápis de
Rembrandt (*"Landscape With Two Mills"*), crop de Seurat (*"Bathers"*) e obras com
título/conteúdo/museu divergentes (Monet *"San Giorgio"/"Charing Cross"/"Argenteuil"/
"Agapanthus"* e *"Japanese Footbridge"*). Hiroshige *"Sudden Shower over Shin-Ōhashi
Bridge"* descartado: todos os arquivos PD no Commons são verticais (AR ~0,65),
incompatível com RN-04.

## Uso no produto (Etapa 5, fatia F4 — `app/src/main/res/drawable-nodpi/`)

- Texturas de banda geradas por `docs/assets/frames/gen_app_bands_hd.py` (R59 em diante;
  R75 adiciona o aging por material — recortes das fontes acima, conversão WebP):
  - `frame_carvalho_h.webp` / `frame_carvalho_v.webp` — fatia anterior do veio de pinho
    2400×96 (CC0 Kurt Kaiser, creditado acima) + aging R76 **suave** (carvalho
    intempérico: recessos cinza-suave, relevos claros; sem chanfro — o chanfro da R75
    lia como qualidade baixa).
  - `frame_nogueira_h.webp` / `frame_nogueira_v.webp` — crop anterior da face do trilho
    esquerdo de `cand-memling.jpg` (CC0 Memling, creditado acima) 80×355 + aging R76
    (nogueira antiga: recessos espresso, relevos mel); as bandas top/bottom usam a mesma
    região rotacionada 90° (veio ao longo da banda).
  - `frame_preta_h.webp` / `frame_preta_v.webp` — procedural anterior do projeto
    (`black.png`, sheen tênue) + aging R76 ebonizado (poeira nos recessos; desgaste dos
    relevos revela a madeira). O macro `crop-black-rail.jpg` (CC BY 2.0 Auckland) foi
    testado na R75 e rejeitado pelo usuário ("toda bugada") — fica como referência.
  - `frame_baroque_h.webp` / `frame_baroque_v.webp` + `frame_baroque_corner_*.webp` —
    strips fotográficos do frame High Baroque (PD Bode-Museum, creditado acima) + medalhão
    de canto, com patina de oxidação R72.
  - `matte_texture.webp` (papel do passepartout) e `linen_texture.webp` (linho do preset
    "Tela Matte") — texturas procedurais próprias do projeto.

## Referência histórica (não usada no protótipo)

- `docs/assets/frames/baroque-source.jpg` — foto CC0 do Metropolitan Museum of
  Art (moldura barroca), mantida como referência histórica das rodadas 8–9.
