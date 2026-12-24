"""Extrai o canto barroco da foto CC0 (MET via Commons), torna o fundo transparente
e tinge o relevo com rampa dourada. Uso: python docs/assets/frames/gen_baroque_corner.py
Saída: docs/assets/frames/baroque-corner.png (RGBA). Fonte: CC0 (The Met Open Access).
"""
from PIL import Image, ImageDraw

SRC = "docs/assets/frames/baroque-source.jpg"
OUT = "docs/assets/frames/baroque-corner.png"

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
    W, H = im.size
    box = (int(0.05 * W), int(0.06 * H), int(0.46 * W), int(0.33 * H))
    crop = im.crop(box)
    gray = crop.convert("L")

    # fundo branco: flood fill a partir das bordas (preserva brilhos internos)
    for seed in [
        (0, 0),
        (crop.size[0] - 1, 0),
        (0, crop.size[1] - 1),
        (crop.size[0] - 1, crop.size[1] - 1),
        (crop.size[0] // 2, 0),
        (0, crop.size[1] // 2),
        (crop.size[0] // 2, crop.size[1] - 1),
        (crop.size[0] - 1, crop.size[1] // 2),
    ]:
        try:
            ImageDraw.floodfill(gray, seed, 128, thresh=22)
        except Exception:
            pass

    gp = gray.load()
    out = Image.new("RGBA", crop.size)
    op = out.load()
    for y in range(crop.size[1]):
        for x in range(crop.size[0]):
            v = gp[x, y]
            if v == 128:
                op[x, y] = (0, 0, 0, 0)
            else:
                r, g, b = ramp(v)
                op[x, y] = (r, g, b, 255)

    # reduz para tamanho de upload
    w = 480
    h = int(out.height * w / out.width)
    out = out.resize((w, h), Image.LANCZOS)
    out.save(OUT)
    print("ok", OUT, out.size)


if __name__ == "__main__":
    main()