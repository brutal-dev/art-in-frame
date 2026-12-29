#!/usr/bin/env python3
"""
Rodada 62: mescla starter_pack_patch.json (gerado por gen_starter_pack.py) no
catalog.json embutido, atualiza generatedAt e reporta webp órfãos
(starter_*.webp fora do catálogo). Idempotente: entradas com id já existente
não são duplicadas.
"""
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", "..", ".."))
CATALOG = os.path.join(ROOT, "app", "src", "main", "assets", "starter-pack", "catalog.json")
PATCH = os.path.join(HERE, "starter_pack_patch.json")
DRAWABLES = os.path.join(ROOT, "app", "src", "main", "res", "drawable-nodpi")
# Curadorias rejeitadas na revisão humana (misattribuição / RN-04 incompatível):
#  R62:
#  - starter-wedding_cana: cópia de Fantin-Latour "(after Paolo Veronese)" — artist field errado;
#  - starter-liberty_leading: "Study of Bodies" (esbozo), não o quadro final do Louvre;
#  - starter-starry_night: "Van Gogh Starry Night Drawing" (desenho); a pintura real (AR 1,25)
#    é incompatível com RN-04 (paisagem 1,3–2,1).
#  R88 (rodada 88 — expansão 18→36 obras):
#  - starter-belshazzar_feast: cópia séc. XIX "(copy after)" Rembrandt (Salford 1857) — misattribuição;
#  - starter-seurat_bathers: crop/estudo ("bathers man seated"), não o quadro final NG3908;
#  - starter-monet_san_giorgio: título divergente (arquivo "Church of San Giorgio", não "at Dusk");
#  - starter-japanese_footbridge: conteúdo divergente (arquivo é abstrato, não a ponte japonesa);
#  - starter-monet_charing: museu incerto (versões em vários museus) + conteúdo duvidoso;
#  - starter-monet_nympheas_1906: ano incerto (c. 1915–26) + redundante com water_lilies (NMWA 1916);
#  - starter-monet_argenteuil: museu incerto (arquivo .tif de acervo não identificado);
#  - starter-rembrandt_mill: esboço a lápis ("Landscape With Two Mills" MET DP800601 é drawing);
#  - starter-teniers_kermess: cópia "(after)" David Teniers II.
BAD_IDS = {
    "starter-wedding_cana", "starter-liberty_leading", "starter-starry_night",
    "starter-belshazzar_feast", "starter-seurat_bathers", "starter-monet_san_giorgio",
    "starter-japanese_footbridge", "starter-monet_charing", "starter-monet_nympheas_1906",
    "starter-monet_argenteuil", "starter-rembrandt_mill", "starter-teniers_kermess",
}


def main() -> None:
    with open(CATALOG, encoding="utf-8") as f:
        catalog = json.load(f)
    with open(PATCH, encoding="utf-8") as f:
        patch = json.load(f)
    existing = {a["id"] for a in catalog["artworks"]}
    added = 0
    for item in patch:
        entry = item["entry"]
        if entry["id"] in BAD_IDS:
            orphan_webp = os.path.join(DRAWABLES, "starter_" + item["slug"] + ".webp")
            if os.path.exists(orphan_webp):
                os.remove(orphan_webp)
                print("removido (curadoria rejeitada):", orphan_webp)
            continue
        if entry["id"] in existing:
            continue
        catalog["artworks"].append(entry)
        existing.add(entry["id"])
        added += 1
    catalog["generatedAt"] = "2026-12-28T00:00:00Z"
    with open(CATALOG, "w", encoding="utf-8") as f:
        json.dump(catalog, f, ensure_ascii=False, indent=2)
        f.write("\n")
    # órfãos: starter_*.webp sem entrada no catálogo (inclui webps de runs falhos) → remover
    res_names = set()
    for a in catalog["artworks"]:
        for v in a["images"].values():
            if v.startswith("res:"):
                res_names.add(v[4:])
    orphans = [n for n in os.listdir(DRAWABLES) if n.startswith("starter_") and n[:-5] not in res_names]
    for n in orphans:
        os.remove(os.path.join(DRAWABLES, n))
    print(f"adicionados: {added} | total obras: {len(catalog['artworks'])}")
    print("STARTER_RES extras:")
    for item in patch:
        slug = item["slug"]
        if item["entry"]["id"] in BAD_IDS:
            continue
        print(f'            "starter_{slug}" to R.drawable.starter_{slug},')
    if orphans:
        print("órfãos removidos:", ", ".join(orphans))
    else:
        print("sem órfãos")


if __name__ == "__main__":
    main()
