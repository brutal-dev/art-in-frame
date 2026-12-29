#!/usr/bin/env python3
"""
Rodada 62: expande o Starter Pack embutido ("muitas obras de todos os tipos",
cobrindo os 4 períodos da taxonomia RF-14 v1.5: Renascimento/Barroco/Romantismo/Modernismo).

Fonte: Wikimedia Commons (API pública). Met Museum search está indisponível (410)
e AIC bloqueado por Cloudflare, então Commons é a fonte única, com curadoria manual.

Fluxo por obra:
  1. busca por título+pintor (srnamespace=6);
  2. imageinfo BATCH dos candidatos (1 chamada; url|size|extmetadata);
  3. scoring de título (tokens distintos da obra + sobrenome do artista +
     bônus Google Art Project) para evitar picks errados (ex.: retrato do
     pintor no lugar da pintura);
  4. filtros: largura >= 600, licença PD/CC0 tolerante, proporção 1,3–2,1
     (RN-04: somente paisagem — o catálogo rejeita retrato/quadrada);
  5. thumbnail ~1280 px via Special:FilePath?width= -> WebP q90 em
     res/drawable-nodpi/starter_<slug>.webp.

Throttle entre obras + backoff em 429. Emite starter_pack_report.json (revisão
humana) e starter_pack_patch.json (entradas prontas para catalog.json + linhas
STARTER_RES + linhas NOTICE).
"""
import io
import json
import os
import re
import sys
import time
import unicodedata
import urllib.error
import urllib.parse
import urllib.request

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.abspath(os.path.join(HERE, "..", "..", "..", "app", "src", "main", "res", "drawable-nodpi"))
UA = {"User-Agent": "artinframe-starter-pack/1.0 (dev curation, throttled)"}
API = "https://commons.wikimedia.org/w/api.php"
MIN_WIDTH = 600
AR_MIN = 1.3
AR_MAX = 2.1
THROTTLE_S = 4.0
SEARCH_RETRIES = 3  # Commons anonimo as vezes retorna busca vazia sob rate limit: tentar de novo
# Rejeita cópias/réplicas/esboços (misattribuição no catálogo: artist field é o original).
# Marcadores sem pontuação: norm() remove pontuação, então "(after" nunca casava com o texto
# normalizado ("after"); "d'après" normaliza para "d apres" (contém "after").
COPY_MARKERS = ("fantin", "after", "apres", "copy", "replica", "atelier of", "school of rembrandt", "study of", "study", "esbozo", "sketch", "estudo", "étude")

# Títulos diretos (sem search — 1 chamada imageinfo batch; immune ao rate limit de busca).
# Guesses: inexistentes voltam "missing" (barato) e caem no search quando vazio.
DIRECT_TITLES = {
    # nomes exatos já provados pelo run 1 do gerador:
    "last_supper": ["File:The Last Supper - Leonardo Da Vinci - High Resolution 32x16.jpg", "File:'The Last Supper' by Leonardo da Vinci - Google Art Project.jpg"],
    "syndics": ["File:Rembrandt - De Staalmeesters- het college van staalmeesters (waardijns) van het Amsterdamse lakenbereidersgilde - Google Art Project.jpg"],
    # guesses para as altas que o search não retorna (rate limit):
    "night_watch": ["File:Rembrandt - The Night Watch - Google Art Project.jpg", "File:Rembrandt van Rijn - The Night Watch - Google Art Project.jpg", "File:The Night Watch - Rembrandt.jpg", "File:Rembrandt - De Nachtwacht - Google Art Project.jpg"],
    "starry_night": ["File:Van Gogh - Starry Night - Google Art Project.jpg", "File:Vincent van Gogh - Starry Night - Google Art Project.jpg", "File:VanGogh-starry night.jpg"],
    "rain_steam": ["File:Turner - Rain, Steam and Speed.jpg", "File:Rain, Steam and Speed - Turner.jpg", "File:J.M.W.Turner - Rain, Steam and Speed - The Great Western Railway.jpg", "File:J.M.W.Turner - Rain, Steam and Speed - The Great Western Railway - Google Art Project.jpg", "File:Turner, J.M.W. - Rain, Steam and Speed - The Great Western Railway - Google Art Project.jpg"],
    "third_may": ["File:Goya - The Third of May 1808.jpg", "File:El Tres de Mayo - Goya.jpg", "File:The Third of May 1808 - Goya.jpg"],
    "view_delft": ["File:View of Delft - Vermeer.jpg", "File:Johannes Vermeer - View of Delft.jpg", "File:Vermeer - View of Delft - Google Art Project.jpg"],
    "calling_matthew": ["File:Caravaggio - Calling of Saint Matthew.jpg", "File:The Calling of Saint Matthew - Caravaggio.jpg"],
    "surrender_breda": ["File:Diego Velázquez - The Surrender of Breda - Google Art Project.jpg", "File:The Surrender of Breda - Velázquez.jpg"],
    "cafe_terrace": ["File:Vincent van Gogh - Cafe Terrace at Night.jpg", "File:Café Terrace at Night - Van Gogh.jpg"],
    "mont_sainte_victoire": ["File:Cezanne - Mont Sainte-Victoire.jpg", "File:Paul Cezanne - Mont Sainte-Victoire.jpg"],
    "adoration_mag": ["File:Leonardo da Vinci - Adoration of the Magi - Google Art Project.jpg", "File:Adoration of the Magi - Leonardo.jpg"],
    # liberty final (não o study) + wedding_cana original Veronese (não a cópia Fantin):
    "liberty_leading": ["File:Eugène Delacroix - Liberty Leading the People - Google Art Project.jpg", "File:Delacroix - Liberty Leading the People - Google Art Project.jpg", "File:Eugène Delacroix - La Liberté guidant le peuple - Google Art Project.jpg"],
    "wedding_cana": ["File:Paolo Veronese - The Wedding Feast at Cana - Google Art Project.jpg", "File:Veronese - Wedding Feast at Cana.jpg", "File:The Wedding Feast at Cana - Veronese.jpg"],
    # Rubens original (Alte Pinakothek), não as cópias "d'après"/"(after)":
    "rubens_massacre": ["File:The Massacre of the Innocents by Rubens (1638) - Alte Pinakothek - Munich - Germany 2017.jpg", "File:Rubens - The Massacre of the Innocents - Alte Pinakothek.jpg"],
    # 3ª leva: busca do Commons rate-limitou; títulos diretos (imageinfo batch, 1 chamada):
    "church_andes": ["File:Church Heart of the Andes.jpg"],
    "moulin_galette": ["File:Auguste Renoir - Dance at Le Moulin de la Galette - Google Art Project.jpg", "File:Pierre-Auguste Renoir - Bal du moulin de la Galette.jpeg", "File:Bal du moulin de la Galette, by Pierre-Auguste Renoir, Musée d'Orsay, Paris (36353188103).jpg"],
    "primavera": ["File:Sandro Botticelli - La Primavera - Google Art Project.jpg"],
    "fight_temeraire": ["File:Turner, J. M. W. - The Fighting Téméraire tugged to her last Berth to be broken.jpg"],
    "great_wave": ["File:Katsushika Hokusai - The Great Wave off the Coast of Kanagawa LCCN2008660568.jpg"],
    "course_empire": ["File:Cole Thomas The Consummation The Course of the Empire 1836.jpg"],
}
STOPWORDS = {"the", "of", "and", "with", "from", "over", "under", "into", "onto", "at", "by", "in", "on", "for", "a", "an"}

# slug, title, artist, period, year, museum, search query
ENTRIES = [
    # Renascimento (catálogo atual: apenas Bosch/garden)
    ("birth_venus", "The Birth of Venus", "Sandro Botticelli", "RENASCIMENTO", 1485, "Uffizi, Florença", "Birth of Venus Botticelli"),
    ("creation_adam", "The Creation of Adam", "Michelangelo", "RENASCIMENTO", 1512, "Capela Sistina, Vaticano", "Creation of Adam Michelangelo"),
    ("school_athens", "The School of Athens", "Raphael", "RENASCIMENTO", 1511, "Stanza della Segnatura, Vaticano", "School of Athens Raphael"),
    ("last_supper", "The Last Supper", "Leonardo da Vinci", "RENASCIMENTO", 1498, "Santa Maria delle Grazie, Milão", "Last Supper Leonardo da Vinci"),
    ("adoration_mag", "Adoration of the Magi", "Leonardo da Vinci", "RENASCIMENTO", 1481, "Uffizi, Florença", "Adoration of the Magi Leonardo"),
    ("wedding_cana", "Wedding Feast at Cana", "Paolo Veronese", "RENASCIMENTO", 1563, "Louvre, Paris", "Wedding Feast at Cana Veronese"),
    # Barroco (catálogo atual: NENHUMA obra -> chip desabilitado)
    ("night_watch", "The Night Watch", "Rembrandt", "BARROCO", 1642, "Rijksmuseum, Amsterdã", "Night Watch Rembrandt"),
    ("calling_matthew", "The Calling of Saint Matthew", "Caravaggio", "BARROCO", 1600, "Capela Contarelli, Roma", "Calling of Saint Matthew Caravaggio"),
    ("surrender_breda", "The Surrender of Breda", "Diego Velázquez", "BARROCO", 1635, "Museo del Prado, Madrid", "Surrender of Breda Velazquez"),
    ("syndics", "The Syndics", "Rembrandt", "BARROCO", 1662, "Rijksmuseum, Amsterdã", "Syndics Rembrandt"),
    ("rokeby", "The Rokeby Venus", "Diego Velázquez", "BARROCO", 1647, "National Gallery, Londres", "Rokeby Venus Velazquez"),
    ("embarkation_sheba", "Embarkation of the Queen of Sheba", "Claude Lorrain", "BARROCO", 1648, "National Gallery, Londres", "Embarkation of the Queen of Sheba"),
    ("triumph_bacchus", "The Triumph of Bacchus", "Diego Velázquez", "BARROCO", 1629, "Museo del Prado, Madrid", "Triumph of Bacchus Velazquez"),
    ("view_delft", "View of Delft", "Johannes Vermeer", "BARROCO", 1660, "Mauritshuis, Haia", "View of Delft Vermeer"),
    # Romantismo (catálogo atual: temeraire/haywain/flatford/greatwave)
    ("rain_steam", "Rain, Steam and Speed", "J. M. W. Turner", "ROMANTISMO", 1844, "National Gallery, Londres", "Rain Steam and Speed Turner"),
    ("third_may", "The Third of May 1808", "Francisco Goya", "ROMANTISMO", 1814, "Museo del Prado, Madrid", "Third of May 1808 Goya"),
    ("liberty_leading", "Liberty Leading the People", "Eugène Delacroix", "ROMANTISMO", 1830, "Louvre, Paris", "Liberty Leading the People Delacroix"),
    ("raft_medusa", "The Raft of the Medusa", "Théodore Géricault", "ROMANTISMO", 1819, "Louvre, Paris", "Raft of the Medusa Gericault"),
    ("red_fuji", "Fine Wind, Clear Morning", "Katsushika Hokusai", "ROMANTISMO", 1831, "Ukiyo-e (várias coleções)", "Fine Wind Clear Morning Hokusai"),
    # Modernismo (catálogo atual: NENHUMA obra -> chip desabilitado)
    ("starry_night", "The Starry Night", "Vincent van Gogh", "MODERNISMO", 1889, "MoMA, Nova York", "Starry Night van Gogh"),
    ("impression_sunrise", "Impression, Sunrise", "Claude Monet", "MODERNISMO", 1872, "Musée Marmottan Monet, Paris", "Impression Sunrise Monet"),
    ("water_lilies", "Water Lilies", "Claude Monet", "MODERNISMO", 1906, "Musée de l'Orangerie, Paris", "Water Lilies Monet"),
    ("mont_sainte_victoire", "Mont Sainte-Victoire", "Paul Cézanne", "MODERNISMO", 1904, "Philadelphia Museum of Art", "Mont Sainte-Victoire Cezanne"),
    ("cafe_terrace", "Café Terrace at Night", "Vincent van Gogh", "MODERNISMO", 1888, "Kröller-Müller Museum, Otterlo", "Cafe Terrace at Night van Gogh"),
    ("luncheon_boating", "Luncheon of the Boating Party", "Pierre-Auguste Renoir", "MODERNISMO", 1881, "The Phillips Collection, Washington", "Luncheon of the Boating Party Renoir"),
    # --- Rodada 88: +32 obras (alvo 50) — candidatos PD/CC0 paisagem 1,3-2,1 via Commons.
    # Museum/year marcados [verificar] na revisão humana são confirmados antes do merge.
    # Renascimento (+8 alvo)
    ("baptism_christ", "The Baptism of Christ", "Leonardo da Vinci / Andrea del Verrocchio", "RENASCIMENTO", 1475, "Uffizi, Florença", "Baptism of Christ Leonardo Verrocchio"),
    ("annunciation_leo", "The Annunciation", "Leonardo da Vinci", "RENASCIMENTO", 1472, "Uffizi, Florença", "Annunciation Leonardo da Vinci Uffizi"),
    ("noah_drunkenness", "Drunkenness of Noah", "Michelangelo", "RENASCIMENTO", 1510, "Capela Sistina, Vaticano", "Noah Drunkenness Michelangelo Sistine ceiling"),
    ("sist_separation", "Separation of Light from Darkness", "Michelangelo", "RENASCIMENTO", 1510, "Capela Sistina, Vaticano", "Separation of Light from Darkness Michelangelo"),
    ("sist_eve", "Creation of Eve", "Michelangelo", "RENASCIMENTO", 1510, "Capela Sistina, Vaticano", "Creation of Eve Michelangelo Sistine"),
    ("sist_fall", "Temptation and Fall of Adam", "Michelangelo", "RENASCIMENTO", 1510, "Capela Sistina, Vaticano", "Fall of Man Temptation Michelangelo Sistine"),
    ("flagellation_piero", "The Flagellation of Christ", "Piero della Francesca", "RENASCIMENTO", 1460, "Galleria Nazionale delle Marche, Urbino", "Flagellation of Christ Piero della Francesca"),
    ("resurrection_piero", "The Resurrection of Christ", "Piero della Francesca", "RENASCIMENTO", 1460, "National Gallery, Londres", "Resurrection Piero della Francesca"),
    ("st_george_raphael", "St. George and the Dragon", "Raphael", "RENASCIMENTO", 1506, "Uffizi, Florença", "St George and the Dragon Raphael Uffizi"),
    # Barroco (+8 alvo) — calling_matthew/surrender_breda/view_delft re-incluídos via bloco R62 (mesmos metadados)
    ("belshazzar_feast", "Belshazzar's Feast", "Rembrandt", "BARROCO", 1635, "National Gallery, Londres", "Belshazzar's Feast Rembrandt"),
    ("storm_galilee", "The Storm on the Sea of Galilee", "Rembrandt", "BARROCO", 1633, "Isabella Stewart Gardner Museum, Boston", "Storm on the Sea of Galilee Rembrandt"),
    ("middelharnis", "The Avenue at Middelharnis", "Meindert Hobbema", "BARROCO", 1689, "National Gallery, Londres", "Avenue at Middelharnis Hobbema"),
    ("ruisdael_jewish_cemetery", "The Jewish Cemetery", "Jacob van Ruisdael", "BARROCO", 1655, "Detroit Institute of Arts", "Jewish Cemetery Ruisdael"),
    ("steen_village_festival", "The Village Festival", "Jan Steen", "BARROCO", 1660, "[verificar]", "Jan Steen village festival"),
    ("ostade_village", "The Village Fiddler", "Adriaen van Ostade", "BARROCO", 1668, "[verificar]", "van Ostade village fiddler"),
    # Romantismo (+7 alvo) — rain_steam/third_may re-incluídos via bloco R62 (mesmos metadados)
    ("snow_storm", "Snow Storm - Steam-Boat off a Harbour's Mouth", "J. M. W. Turner", "ROMANTISMO", 1842, "Tate, Londres", "Snow Storm Steam-Boat Harbour Turner"),
    ("ulysses_polyphemus", "Ulysses Deriding Polyphemus", "J. M. W. Turner", "ROMANTISMO", 1829, "National Gallery, Londres", "Ulysses Deriding Polyphemus Turner"),
    ("slave_ship", "The Slave Ship", "J. M. W. Turner", "ROMANTISMO", 1840, "Museum of Fine Arts, Boston", "Slave Ship Turner"),
    ("constable_salisbury", "Salisbury Cathedral from the Meadows", "John Constable", "ROMANTISMO", 1831, "[verificar]", "Salisbury Cathedral Meadows Constable"),
    ("second_may", "The Second of May 1808", "Francisco Goya", "ROMANTISMO", 1814, "Museo del Prado, Madrid", "Second of May 1808 Goya"),
    ("massacre_chios", "The Massacre at Chios", "Eugène Delacroix", "ROMANTISMO", 1824, "Louvre, Paris", "Massacre at Chios Delacroix"),
    ("sardanapalus", "The Death of Sardanapalus", "Eugène Delacroix", "ROMANTISMO", 1827, "Louvre, Paris", "Death of Sardanapalus Delacroix"),
    ("barque_dante", "The Barque of Dante", "Eugène Delacroix", "ROMANTISMO", 1822, "Louvre, Paris", "Barque of Dante Delacroix"),
    ("white_horse", "The White Horse", "John Constable", "ROMANTISMO", 1826, "[verificar]", "Constable White Horse"),
    ("friedrich_rugen", "The Chalk Cliffs on Rügen", "Carl Friedrich", "ROMANTISMO", 1818, "Museum Oskar Reinhardt, Winterthur", "Chalk Cliffs Rugen Friedrich"),
    ("friedrich_abby", "Abbey in the Oakwood", "Carl Friedrich", "ROMANTISMO", 1810, "Alte Nationalgalerie, Berlim", "Abbey Oakwood Friedrich"),
    # Modernismo (+9 alvo) — cafe_terrace/mont_sainte_victoire re-incluídos via bloco R62 (mesmos metadados)
    ("japanese_footbridge", "The Japanese Footbridge", "Claude Monet", "MODERNISMO", 1920, "[verificar]", "Japanese Footbridge Monet"),
    ("houses_parliament", "Houses of Parliament", "Claude Monet", "MODERNISMO", 1904, "[verificar]", "Houses of Parliament Monet"),
    ("saint_lazare", "Gare Saint-Lazare", "Claude Monet", "MODERNISMO", 1877, "Musée d'Orsay, Paris", "Gare Saint-Lazare Monet"),
    ("pissarro_boulevard", "Boulevard Montmartre", "Camille Pissarro", "MODERNISMO", 1898, "[verificar]", "Pissarro Boulevard Montmartre"),
    ("sisley_port_marly", "Flood at Port Marly", "Alfred Sisley", "MODERNISMO", 1876, "[verificar]", "Sisley Flood Port Marly"),
    ("seurat_bathers", "Bathers at Asnières", "Georges Seurat", "MODERNISMO", 1884, "[verificar]", "Bathers at Asnieres Seurat"),
    ("vangogh_red_vineyard", "The Red Vineyard", "Vincent van Gogh", "MODERNISMO", 1888, "[verificar]", "Red Vineyard van Gogh Arles"),
    ("starry_rhone", "Starry Night over the Rhône", "Vincent van Gogh", "MODERNISMO", 1888, "Musée d'Orsay, Paris", "Starry Night over the Rhone van Gogh"),
    ("monet_san_giorgio", "San Giorgio Maggiore at Dusk", "Claude Monet", "MODERNISMO", 1908, "[verificar]", "San Giorgio Maggiore Monet Venice"),
    # --- Rodada 88, 2ª leva: candidatos adicionais (alvo 50; Modernismo/Barroco prioridade) ---
    # Modernismo
    ("monet_regatta", "Regatta at Argenteuil", "Claude Monet", "MODERNISMO", 1872, "Musée d'Orsay, Paris", "Regatta at Argenteuil Monet"),
    ("monet_giverny", "The Artist's Garden at Giverny", "Claude Monet", "MODERNISMO", 1900, "[verificar]", "Monet Artist's Garden Giverny"),
    ("monet_nympheas_1906", "Water Lilies (Nymphéas)", "Claude Monet", "MODERNISMO", 1906, "Musée de l'Orangerie, Paris", "Water Lilies Monet Orangerie"),
    ("monet_charing", "Charing Cross Bridge", "Claude Monet", "MODERNISMO", 1903, "[verificar]", "Monet Charing Cross Bridge"),
    ("monet_argenteuil", "View of Argenteuil", "Claude Monet", "MODERNISMO", 1872, "[verificar]", "Monet Argenteuil landscape"),
    ("sisley_port_vue", "The Thames near Port Vue", "Alfred Sisley", "MODERNISMO", 1872, "[verificar]", "Sisley Thames Port Vue"),
    ("vangogh_cypresses", "Wheat Field with Cypresses", "Vincent van Gogh", "MODERNISMO", 1889, "The Met, Nova York", "Wheat Field with Cypresses van Gogh"),
    # Barroco
    ("rembrandt_mill", "The Mill", "Rembrandt", "BARROCO", 1665, "[verificar]", "Rembrandt The Mill landscape"),
    ("ruisdael_haarlem", "View of Haarlem", "Jacob van Ruisdael", "BARROCO", 1665, "[verificar]", "Ruisdael View of Haarlem"),
    ("teniers_kermess", "The Village Kermess", "David Teniers", "BARROCO", 1660, "[verificar]", "Teniers village kermess"),
    ("hals_regents", "The Regents of the Oude Mannenhuis", "Frans Hals", "BARROCO", 1664, "Frans Hals Museum, Haarlem", "Frans Hals regents alms house"),
    ("rubens_massacre", "The Massacre of the Innocents", "Peter Paul Rubens", "BARROCO", 1638, "Alte Pinakothek, Munique", "Rubens Massacre of the Innocents"),
    ("cuyp_river", "River Landscape with Cattle", "Aelbert Cuyp", "BARROCO", 1655, "[verificar]", "Cuyp river landscape cattle"),
    ("wouwerman_landscape", "Two Horsemen near a Fountain", "Philips Wouwerman", "BARROCO", 1650, "Dulwich Picture Gallery, Londres", "Wouwerman landscape horsemen"),
    # Romantismo (complemento)
    ("constable_dedham", "Dedham Vale", "John Constable", "ROMANTISMO", 1810, "Dayton Art Institute", "Constable Dedham Vale"),
    ("friedrich_greifswald", "Meadows near Greifswald", "Carl Friedrich", "ROMANTISMO", 1822, "Hamburger Kunsthalle", "Friedrich Greifswald meadows"),
    # --- Rodada 88, 3ª leva: obras FAMOSAS que são paisagem 1,3-2,1 (RN-04 estrito mantido) ---
    # Metadados verificados um a um contra o arquivo Commons baixado (título/museu/ano/AR).
    # Renascimento
    ("primavera", "Primavera", "Sandro Botticelli", "RENASCIMENTO", 1482, "Uffizi, Florença", "Primavera Botticelli"),
    # Barroco (paisagistas holandeses — abundantes em PD no Commons)
    ("ruisdael_windmill", "Landscape with a Windmill", "Jacob van Ruisdael", "BARROCO", 1646, "Cleveland Museum of Art", "Ruisdael windmill landscape"),
    ("vangoyen_river", "River Landscape with Fishing Boats", "Jan van Goyen", "BARROCO", 1634, "Harvard Art Museums", "van Goyen river landscape boats"),
    ("cuyp_dortrecht", "A Distant View of Dordrecht", "Aelbert Cuyp", "BARROCO", 1650, "National Gallery, Londres", "Cuyp Dort landscape"),
    ("both_italian", "Italian Landscape with a View of a Harbor", "Jan Both", "BARROCO", 1650, "Rijksmuseum, Amsterdã", "Jan Both Italian landscape"),
    # Romantismo
    ("fight_temeraire", "The Fighting Temeraire", "J. M. W. Turner", "ROMANTISMO", 1839, "National Gallery, Londres", "Fighting Temeraire Turner"),
    ("hannibal_alps", "Snow Storm: Hannibal and his Army Crossing the Alps", "J. M. W. Turner", "ROMANTISMO", 1812, "Tate, Londres", "Hannibal Crossing the Alps Turner"),
    ("oxbow", "The Oxbow", "Thomas Cole", "ROMANTISMO", 1836, "The Met, Nova York", "Oxbow Thomas Cole"),
    ("church_andes", "Heart of the Andes", "Frederic Edwin Church", "ROMANTISMO", 1859, "The Met, Nova York", "Heart of the Andes Church"),
    # Modernismo
    ("great_wave", "The Great Wave off Kanagawa", "Katsushika Hokusai", "ROMANTISMO", 1831, "Ukiyo-e (várias coleções)", "Great Wave Kanagawa Hokusai"),
    ("moulin_galette", "Dance at Le Moulin de la Galette", "Pierre-Auguste Renoir", "MODERNISMO", 1876, "Musée d'Orsay, Paris", "Moulin de la Galette Renoir"),
    ("grande_jatte", "A Sunday on La Grande Jatte", "Georges Seurat", "MODERNISMO", 1884, "Art Institute of Chicago", "Sunday La Grande Jatte Seurat"),
    # 4ª mini-leva: fechar o alvo de 50 obras
    ("bruegel_hunters_snow", "The Hunters in the Snow", "Pieter Bruegel the Elder", "RENASCIMENTO", 1565, "Kunsthistorisches Museum, Viena", "Hunters in the Snow Bruegel"),
    # (hiroshige_shower "Sudden Shower over Shin-Ohashi" descartado: TODOS os arquivos PD no
    #  Commons são verticais AR ~0,65 — a gravura é retrato, incompatível com RN-04.)
    ("course_empire", "The Course of Empire: The Consummation of the Empire", "Thomas Cole", "ROMANTISMO", 1836, "New-York Historical Society", "Consummation Course of Empire Cole"),
]


def norm(s: str) -> str:
    s = unicodedata.normalize("NFKD", s)
    s = "".join(c for c in s if not unicodedata.combining(c))
    return re.sub(r"[^a-z0-9 ]", " ", s.lower())


def tokens_of(title: str) -> list:
    return [t for t in norm(title).split() if len(t) >= 4 and t not in STOPWORDS]


def artist_surname(artist: str) -> str:
    parts = norm(artist).split()
    return parts[-1] if parts else ""


def is_pd(meta: dict) -> bool:
    blob = " ".join(str(meta.get(k, {}).get("value", "")) for k in ("LicenseShortName", "Rights", "UsageTerms")).lower()
    return ("public domain" in blob) or blob.startswith("pd") or ("pd-old" in blob) or ("pdus" in blob) or ("cc0" in blob)


def api(params: dict, retries: int = 6):
    url = API + "?" + urllib.parse.urlencode(params)
    for attempt in range(retries):
        try:
            req = urllib.request.Request(url, headers=UA)
            with urllib.request.urlopen(req, timeout=30) as r:
                return json.load(r)
        except urllib.error.HTTPError as e:
            if e.code in (429, 503) and attempt < retries - 1:
                time.sleep(6 * (attempt + 1))
                continue
            raise
    raise RuntimeError("unreachable")


def search_titles(query: str) -> list:
    """Busca com retry em resultado vazio (rate limit silencioso do Commons)."""
    for attempt in range(SEARCH_RETRIES):
        data = api({"action": "query", "format": "json", "list": "search", "srnamespace": "6", "srsearch": query, "srlimit": "8"})
        titles = [h["title"] for h in data.get("query", {}).get("search", [])]
        if titles:
            return titles
        time.sleep(5 * (attempt + 1))
    return []


def score_candidate(file_title: str, tokens: list, surname: str) -> int:
    t = norm(file_title.replace("File:", ""))
    score = sum(1 for tok in tokens if tok in t)
    if surname and surname in t:
        score += 1
    if "google art project" in t:
        score += 2
    return score


def main() -> None:
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    args = sys.argv[1:]
    only = None
    throttle = THROTTLE_S
    if "--only" in args:
        only = {s for s in args[args.index("--only") + 1].split(",") if s}
    if "--throttle" in args:
        throttle = float(args[args.index("--throttle") + 1])
    os.makedirs(OUT, exist_ok=True)
    report_path = os.path.join(HERE, "starter_pack_report.json")
    patch_path = os.path.join(HERE, "starter_pack_patch.json")
    report = []
    patch = []
    if only and os.path.exists(report_path):
        with open(report_path, encoding="utf-8") as f:
            report = json.load(f)
    if only and os.path.exists(patch_path):
        with open(patch_path, encoding="utf-8") as f:
            patch = json.load(f)
    entries = [e for e in ENTRIES if only is None or e[0] in only]
    for slug, title, artist, period, year, museum, query in entries:
        tokens = tokens_of(title)
        surname = artist_surname(artist)
        need = 2 if len(tokens) >= 2 else 1
        try:
            def pick_from(title_list: list):
                if not title_list:
                    return None
                info = api({"action": "query", "format": "json", "prop": "imageinfo", "iiprop": "url|size|extmetadata", "titles": "|".join(title_list)})
                best = None  # (score, width, fname, ii, lic)
                for page in info.get("query", {}).get("pages", {}).values():
                    ii = (page.get("imageinfo") or [{}])[0]
                    if ii.get("width", 0) < MIN_WIDTH:
                        continue
                    if not is_pd(ii.get("extmetadata", {})):
                        continue
                    t_norm = norm(page.get("title", "").replace("File:", ""))
                    if any(m in t_norm for m in COPY_MARKERS):
                        continue  # cópia/réplica/esboço: não representa o original (misattribuição)
                    w, h = ii.get("width", 0), ii.get("height", 1)
                    ar = w / max(h, 1)
                    if ar < AR_MIN or ar > AR_MAX:
                        continue  # RN-04: somente paisagem 1,3-2,1
                    sc = score_candidate(page.get("title", ""), tokens, surname)
                    if sc < need:
                        continue
                    cand = (sc, w, page.get("title", ""), ii, ii.get("extmetadata", {}).get("LicenseShortName", {}).get("value", "?"))
                    if best is None or (cand[0], cand[1]) > (best[0], best[1]):
                        best = cand
                return best

            direct = DIRECT_TITLES.get(slug)
            best = pick_from(direct) if direct else None
            if best is None:
                best = pick_from(search_titles(query))
            # merge por slug: remove entradas antigas (report/patch) antes de gravar a nova,
            # inclusive no caminho SKIP (evita entradas obsoletas de runs anteriores).
            report = [r for r in report if r[0] != slug]
            patch = [p for p in patch if p["slug"] != slug]
            if best is None:
                report.append([slug, title, "SKIP (sem hit PD válido paisagem)", "", "", "", ""])
                time.sleep(throttle)
                continue
            sc, _w, fname, ii, lic = best
            thumb_url = "https://commons.wikimedia.org/wiki/Special:FilePath/" + urllib.parse.quote(fname.replace("File:", "")) + "?width=1280"
            req = urllib.request.Request(thumb_url, headers=UA)
            with urllib.request.urlopen(req, timeout=60) as r:
                data = r.read()
            img = Image.open(io.BytesIO(data)).convert("RGB")
            path = os.path.join(OUT, f"starter_{slug}.webp")
            img.save(path, "WEBP", quality=90, method=6)
            ar = round(img.width / img.height, 2)
            report = [r for r in report if r[0] != slug]  # merge por slug (modo --only)
            patch = [p for p in patch if p["slug"] != slug]
            report.append([slug, title, fname, lic, f"{img.width}x{img.height}", ar, f"score={sc}"])
            patch.append({
                "slug": slug,
                "entry": {
                    "id": f"starter-{slug}",
                    "title": title,
                    "artist": artist,
                    "year": year,
                    "museum": museum,
                    "period": period,
                    "license": "CC0" if "cc0" in lic.lower() else "PD",
                    "attribution": "Domínio público — via Wikimedia Commons" if "cc0" not in lic.lower() else "CC0 — via Wikimedia Commons",
                    "aspectRatio": ar,
                    "images": {"720": f"res:starter_{slug}", "1080": f"res:starter_{slug}"},
                    "source": "starter-pack",
                },
            })
            print(f"OK {slug:22} {fname:56} {img.width}x{img.height} ar={ar} score={sc} lic={lic}")
        except Exception as e:  # noqa: BLE001
            report.append([slug, title, f"ERRO {e}", "", "", "", ""])
            print(f"ER {slug}: {e}")
        time.sleep(throttle)
    with open(report_path, "w", encoding="utf-8") as f:
        json.dump(report, f, ensure_ascii=False, indent=1)
    with open(patch_path, "w", encoding="utf-8") as f:
        json.dump(patch, f, ensure_ascii=False, indent=1)
    print(f"report: {len(report)} entradas | patch: {len(patch)} obras novas")


if __name__ == "__main__":
    main()
