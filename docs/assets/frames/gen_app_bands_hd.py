#!/usr/bin/env python3
"""
Rodada 59 (R59-1): molduras HD realistas — strips reaproveitando as fontes em alta
resolução já documentadas (docs/02-ux-ui.md §5 / NOTICE.md), sem pré-redimensionar a
seção transversal para 36 px: o asset guarda a seção NATIVA e o render recorta/clipeia na
banda (downscale nítido em 1080p, 1:1 em 4K — sem alongar/esticar).

  - Nogueira: face do trilho esquerdo de cand-memling.jpg (CC0 Memling), seção nativa 80 px.
  - Carvalho: fatias de src-pine.jpg (pinho CC0, 4608×3456) a 96 px de seção, 2400 px de
    comprimento (menos costuras que os 355/1600 anteriores).
  - Dourada barroca: strips talhados dedicated + roseta de canto tingidos dourado (rampa
    do gen_baroque_corner.py) a partir de baroque-source.jpg (PD Bode-Museum via Commons),
    substituindo o cover-map da foto inteira (causa raiz da moldura "quebrada").
  - Preta: permanece procedural (black.png).

Saída: app/src/main/res/drawable-nodpi/ (WebP q95) + folha de inspeção hd_inspection.png.
"""
import os

from PIL import Image, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = HERE
OUT = os.path.abspath(os.path.join(HERE, "..", "..", "..", "app", "src", "main", "res", "drawable-nodpi"))

BAND_CROSS_H = 96  # carvalho: seção alvo (native do recorte, sem downscale agressivo)

os.makedirs(OUT, exist_ok=True)


def save(name, img, quality=95):
    path = os.path.join(OUT, name)
    img.save(path, "WEBP", quality=quality, method=6)
    print(f"{name:30} {img.size[0]}x{img.size[1]}  {os.path.getsize(path) // 1024} KB")


# ---- Nogueira: seção nativa do trilho esquerdo (veio vertical), sem resize para 36
memling = Image.open(os.path.join(SRC, "cand-memling.jpg")).convert("RGB")
nog_v = memling.crop((8, 240, 88, 595))  # 80 x 355 nativo
save("frame_nogueira_v.webp", nog_v)
save("frame_nogueira_h.webp", nog_v.rotate(90, expand=True))

# ---- Carvalho: fatias longas do pinho em alta resolução
pine = Image.open(os.path.join(SRC, "src-pine.jpg")).convert("RGB")
h = pine.crop((0, 1500, 2400, 1500 + BAND_CROSS_H))  # veio horizontal
save("frame_carvalho_h.webp", h)
save("frame_carvalho_v.webp", h.rotate(90, expand=True))

# ---- Barroca: strips dedicated + roseta, tingidos dourado
# Rodada 60 (R60-11): rampa comprimida (menos preto/quase-branco) + smoothing leve do
# relevo — o contraste foto-era estava forte demais; suavizado para parecer folha de ouro
# real sob luz ambiente, mantendo o entalhe identificável (feedback do usuário).
STOPS = [
    (0, (112, 82, 16)),
    (110, (156, 114, 22)),
    (180, (196, 152, 44)),
    (255, (236, 206, 122)),
]


def ramp(v):
    for i in range(len(STOPS) - 1):
        v0, c0 = STOPS[i]
        v1, c1 = STOPS[i + 1]
        if v <= v1:
            t = (v - v0) / (v1 - v0) if v1 > v0 else 0
            return tuple(int(c0[k] + (c1[k] - c0[k]) * t) for k in range(3))
    return STOPS[-1][1]


def tint(crop):
    # Rodada 60: suavização do micro-relevo (blur leve) antes do tinto — removes o aspereza
    # da foto mantendo a forma do entalhe.
    gray = crop.convert("L").filter(ImageFilter.GaussianBlur(radius=0.7))
    gp = gray.load()
    out = Image.new("RGB", crop.size)
    op = out.load()
    for y in range(crop.size[1]):
        for x in range(crop.size[0]):
            op[x, y] = ramp(gp[x, y])
    return out


bar = Image.open(os.path.join(SRC, "baroque-source.jpg")).convert("RGB")
W, H = bar.size

# topo: moldura talhada do trilho superior (entre os cantos; sem resize — seção nativa,
# o render recorta na banda; borda inferior na junção do rebordo para não trazer o fundo
# branco da foto)
top = bar.crop((int(0.30 * W), int(0.195 * H), int(0.78 * W), int(0.24 * H)))
save("frame_baroque_h.webp", tint(top))

# laterais: trilho esquerdo (seção nativa, sem resize)
left = bar.crop((int(0.165 * W), int(0.42 * H), int(0.225 * W), int(0.72 * H)))
save("frame_baroque_v.webp", tint(left))

# roseta de canto: ornamento do canto superior-esquerdo, fundo transparente; as outras
# orientações são espelhos/rotações do mesmo crop (o render desenha cada canto sem rotação)
corner = bar.crop((int(0.06 * W), int(0.09 * H), int(0.28 * W), int(0.30 * H)))
gray = corner.convert("L").filter(ImageFilter.GaussianBlur(radius=0.7))
for seed in [
    (0, 0),
    (corner.size[0] - 1, 0),
    (0, corner.size[1] - 1),
    (corner.size[0] - 1, corner.size[1] - 1),
    (corner.size[0] // 2, 0),
    (0, corner.size[1] // 2),
]:
    try:
        ImageDraw.floodfill(gray, seed, 128, thresh=22)
    except Exception:
        pass
gp = gray.load()
rgba = Image.new("RGBA", corner.size)
rp = rgba.load()
for y in range(corner.size[1]):
    for x in range(corner.size[0]):
        v = gp[x, y]
        if v == 128:
            rp[x, y] = (0, 0, 0, 0)
        else:
            rp[x, y] = (*ramp(v), 255)
save("frame_baroque_corner_tl.webp", rgba, quality=90)
save("frame_baroque_corner_tr.webp", rgba.transpose(Image.FLIP_LEFT_RIGHT), quality=90)
save("frame_baroque_corner_bl.webp", rgba.transpose(Image.FLIP_TOP_BOTTOM), quality=90)
save("frame_baroque_corner_br.webp", rgba.rotate(180), quality=90)

# ---- Folha de inspeção (zoom 2x das seções)
sheet = Image.new("RGB", (1400, 700), (0x1E, 0x1E, 0x1E))
dr = ImageDraw.Draw(sheet)
cells = [
    ("nogueira_h", Image.open(os.path.join(OUT, "frame_nogueira_h.webp"))),
    ("nogueira_v", Image.open(os.path.join(OUT, "frame_nogueira_v.webp"))),
    ("carvalho_h", Image.open(os.path.join(OUT, "frame_carvalho_h.webp"))),
    ("baroque_h", Image.open(os.path.join(OUT, "frame_baroque_h.webp"))),
    ("baroque_v", Image.open(os.path.join(OUT, "frame_baroque_v.webp"))),
]
x = 10
for name, im in cells:
    z = im.copy()
    f = 2 if z.width < 700 else 1
    if name == "carvalho_h":
        z = z.crop((0, 0, 700, z.height))
    z = z.resize((z.width * f, z.height * f), Image.NEAREST)
    z.thumbnail((1380, 300))
    sheet.paste(z, (x, 10))
    dr.text((x, 320), name, fill=(0xF5, 0xF2, 0xEC))
    x += z.width + 20
    if x > 1300:
        x = 10
sheet.save(os.path.join(HERE, "hd_inspection.png"))
print("inspection:", os.path.join(HERE, "hd_inspection.png"))