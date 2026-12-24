"""Gera a miniatura corner-zoom da moldura barroca a partir da foto CC0 (MET via Commons).

Processamento: crop do canto na proporção 96:52 → fundo externo branco (conexo às bordas)
e abertura fechada viram cor de página (#121212); relevo é tingido com rampa dourada.
Uso: python docs/assets/frames/gen_baroque_mini.py
Saída: docs/assets/frames/baroque-mini.png (480x260 RGBA). Fonte: CC0 (The Met Open Access).
"""
from PIL import Image, ImageDraw

SRC = "docs/assets/frames/baroque-source.jpg"
OUT = "docs/assets/frames/baroque-mini.png"
PAGE = (18, 18, 18)

STOPS = [
    (0, (86, 58, 6)),
    (110, (158, 112, 10)),
    (180, (201, 152, 26)),
    (255, (246, 212, 112)),
]


def ramp(v):
    for i in range(len(STOPS) - 1):
        v0, c0 = STOPS[i]
        v1, c1 = STOPS[i + 1]
        if v <= v1:
            t = (v - v0) / (v1 - v0) if v1 > v0 else 0
            return tuple(int(c0[k] + (c1[k] - c0[k]) * t) for k in range(3))
    return STOPS[-1][1]


def main():
    im = Image.open(SRC).convert("RGB")
    box = (250, 300, 1450, 950)  # canto superior esquerdo, proporção ~1.85
    crop = im.crop(box)
    gray = crop.convert("L")
    w, h = crop.size

    white = gray.point(lambda v: 255 if v > 235 else 0)

    # fundo externo: conexo às bordas
    outer = white.copy()
    for x in range(0, w, 9):
        ImageDraw.floodfill(outer, (x, 0), 128, thresh=30)
        ImageDraw.floodfill(outer, (x, h - 1), 128, thresh=30)
    for y in range(0, h, 9):
        ImageDraw.floodfill(outer, (0, y), 128, thresh=30)
        ImageDraw.floodfill(outer, (w - 1, y), 128, thresh=30)

    # abertura fechada (região branca interna canto inferior direito)
    opening = white.copy()
    ImageDraw.floodfill(opening, (int(w * 0.85), int(h * 0.85)), 64, thresh=30)

    gp = gray.load()
    op_px = outer.load()
    oi_px = opening.load()
    out = Image.new("RGBA", crop.size)
    op = out.load()
    for y in range(h):
        for x in range(w):
            v = gp[x, y]
            if op_px[x, y] == 128 or oi_px[x, y] == 64:
                op[x, y] = PAGE + (255,)
            else:
                r, g, b = ramp(v)
                op[x, y] = (r, g, b, 255)

    out = out.resize((480, 260), Image.LANCZOS)
    out.save(OUT)
    print("ok", OUT, out.size)


if __name__ == "__main__":
    main()