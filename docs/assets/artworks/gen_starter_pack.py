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
# Rejeita cópias/réplicas/esboços (misattribuição no catálogo: artist field é o original)
COPY_MARKERS = ("fantin", "(after", "after paolo", "copy of", "replica of", "atelier of", "school of rembrandt", "study of", "study", "esbozo", "sketch", "estudo", "étude")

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
