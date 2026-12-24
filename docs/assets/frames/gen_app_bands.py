#!/usr/bin/env python3
"""
Gera os assets de banda de moldura do app (Etapa 5, fatia F4) a partir das fontes
documentadas em docs/02-ux-ui.md §5 e creditados em NOTICE.md.

Saída: app/src/main/res/drawable-nodpi/ (WebP; o render desenha em bounds explícitos
calculados a partir da altura da tela, então a densidade não deve reescalar nada).

Materiais por estilo (decisões registradas):
  - Preta: procedural black.png (sheen tênue) — tile limpo; o canto RCW fotográfico
    (cand-preta.jpg, CC0) fica para o thumbnail de configurações (protótipo).
  - Carvalho: strips de pinho CC0 (Kurt Kaiser) cortadas a detalhe 1:1 (slice 48 px -> 36 px).
  - Nogueira: face do trilho esquerdo de cand-memling.jpg (CC0 Memling); bandas
    top/bottom = mesma região rotacionada 90° (veio ao longo da banda, padrão v2).
  - Dourada barroca: crop-baroque-base.jpg (PD Bode-Museum) como camada-base única
    (sem tile: o render mapeia fatias da foto no anel da moldura, continuo no canto).
  - Passepartout: textura de papel própria sobre #E8E0D0; linho do preset Tela Matte próprio.
"""
import os

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = HERE
OUT = os.path.abspath(os.path.join(HERE, "..", "..", "..", "app", "src", "main", "res", "drawable-nodpi"))

BAND = 36  # px de design 1080p (docs/02-ux-ui.md §2)
SLICE = 48  # fatia cortada da fonte -> redimensionada para BAND (detalhe ~1:1)

os.makedirs(OUT, exist_ok=True)


def save(name, img, quality=95):
    path = os.path.join(OUT, name)
    img.save(path, "WEBP", quality=quality, method=6)
    print(f"{name:28} {img.size[0]}x{img.size[1]}  {os.path.getsize(path) // 1024} KB")


# ---- Preta: procedural (sheen horizontal) + variante vertical para as laterais
black = Image.open(os.path.join(SRC, "black.png")).convert("RGB")
save("frame_preta_h.webp", black)
save("frame_preta_v.webp", black.rotate(90, expand=True))

# ---- Carvalho: slices do veio (top horizontal / left vertical já pré-rotacionado)
carv_top = Image.open(os.path.join(SRC, "strip-carv-top.jpg")).convert("RGB")
cy = (carv_top.height - SLICE) // 2
save("frame_carvalho_h.webp", carv_top.crop((0, cy, carv_top.width, cy + SLICE)).resize((carv_top.width, BAND), Image.LANCZOS))

carv_left = Image.open(os.path.join(SRC, "strip-carv-left.jpg")).convert("RGB")
cx = (carv_left.width - SLICE) // 2
save("frame_carvalho_v.webp", carv_left.crop((cx, 0, cx + SLICE, carv_left.height)).resize((BAND, carv_left.height), Image.LANCZOS))

# ---- Nogueira: face do trilho esquerdo de cand-memling (limpa abaixo do gum ~y215)
memling = Image.open(os.path.join(SRC, "cand-memling.jpg")).convert("RGB")
rail = memling.crop((8, 240, 80, 595))  # 72 x 355, veio vertical ao longo do trilho
nog_v = rail.resize((BAND, rail.height), Image.LANCZOS)
save("frame_nogueira_v.webp", nog_v)
# top/bottom: mesma região rotacionada 90° -> veio ao longo da banda (padrão v2)
save("frame_nogueira_h.webp", nog_v.rotate(90, expand=True).resize((nog_v.height, BAND), Image.LANCZOS))

# ---- Dourada barroca: camada-base única (o render fatia o anel; sem tile)
baroque = Image.open(os.path.join(SRC, "crop-baroque-base.jpg")).convert("RGB")
save("frame_baroque_base.webp", baroque, quality=90)

# ---- Passepartout: papel próprio sobre #E8E0D0 (grão fino + fibras, tileável por ruído)
import random

random.seed(7)
matte = Image.new("RGB", (256, 256), (0xE8, 0xE0, 0xD0))
px = matte.load()
for y in range(256):
    for x in range(256):
        n = random.gauss(0, 2.2)  # grão de papel sutil
        f = 0.0
        if y % 7 == 0:
            f += 1.2  # fibra horizontal
        if x % 11 == 0:
            f -= 1.0  # fibra vertical
        r, g, b = px[x, y]
        px[x, y] = (max(0, min(255, int(r + n + f))), max(0, min(255, int(g + n + f))), max(0, min(255, int(b + n + f))))
save("matte_texture.webp", matte)

# ---- Linho do preset Tela Matte (RF-08): trama fina, alpha baixo, fundo transparente
linen = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
lp = linen.load()
for y in range(128):
    for x in range(128):
        a = 0
        if y % 4 == 0:
            a = max(a, 14)  # fio horizontal
        if x % 4 == 0:
            a = max(a, 10)  # fio vertical
        if (x + y) % 8 == 0:
            a = max(a, 6)
        lp[x, y] = (20, 16, 10, a)
save("linen_texture.webp", linen)

# ---- Contact sheet de verificação (mock 0,5x por estilo + zoom de costura)
STARTER = [
    "starter_temeraire.webp", "starter_haywain.webp", "starter_flatford.webp",
    "starter_garden.webp", "starter_greatwave.webp",
]
art = Image.open(os.path.join(OUT, STARTER[0])).convert("RGB")

S = 0.5  # escala do mock
BAND_PX, MATTE_PX = int(BAND * S), int(56 * S)
W, H = int(1920 * S), int(1080 * S)


def mock(style_h, style_v, base=None, art_img=None):
    art_img = art_img if art_img is not None else art
    img = Image.new("RGB", (W, H), (0x12, 0x12, 0x12))
    from PIL import ImageDraw

    dr = ImageDraw.Draw(img)
    opening = (BAND_PX + MATTE_PX, BAND_PX + MATTE_PX, W - BAND_PX - MATTE_PX, H - BAND_PX - MATTE_PX)
    # passepartout: preenche TODO o espaço entre obra e moldura (anel + letterbox da abertura)
    if MATTE_PX > 0:
        dr.rectangle([BAND_PX, BAND_PX, W - BAND_PX - 1, H - BAND_PX - 1], fill=(0xE8, 0xE0, 0xD0))
    # obra (contain na abertura) sobre o matte
    aw, ah = art_img.size
    sc = min((opening[2] - opening[0]) / aw, (opening[3] - opening[1]) / ah)
    tw, th = int(aw * sc), int(ah * sc)
    ox = opening[0] + (opening[2] - opening[0] - tw) // 2
    oy = opening[1] + (opening[3] - opening[1] - th) // 2
    img.paste(art_img.resize((tw, th), Image.LANCZOS), (ox, oy))
    # bandas
    if base is None:
        ht = style_h.resize((style_h.width, BAND_PX), Image.LANCZOS)
        vt = style_v.resize((BAND_PX, style_v.height), Image.LANCZOS)

        def tile_h(target, y0):
            x = 0
            while x < W:
                target.paste(ht, (x, y0))
                x += ht.width

        def tile_v(target, x0):
            y = 0
            while y < H:
                target.paste(vt, (x0, y))
                y += vt.height

        tile_h(img, 0)
        tile_h(img, H - BAND_PX)
        tile_v(img, 0)
        tile_v(img, W - BAND_PX)
    else:
        # barroco: camada-base única mapeada em 4 fatias no anel (cover-fit da foto na tela)
        bw, bh = base.size
        sc2 = max(W / bw, H / bh)
        sw, sh = int(bw * sc2), int(bh * sc2)
        bx, by = (W - sw) // 2, (H - sh) // 2
        scaled = base.resize((sw, sh), Image.LANCZOS)
        canvas = Image.new("RGB", (W, H), (0x12, 0x12, 0x12))
        canvas.paste(scaled, (bx, by))
        img.paste(canvas.crop((0, 0, W, BAND_PX)), (0, 0))
        img.paste(canvas.crop((0, H - BAND_PX, W, H)), (0, H - BAND_PX))
        img.paste(canvas.crop((0, BAND_PX, BAND_PX, H - BAND_PX)), (0, BAND_PX))
        img.paste(canvas.crop((W - BAND_PX, BAND_PX, W, H - BAND_PX)), (W - BAND_PX, BAND_PX))
    return img


sheet = Image.new("RGB", (W * 2 + 30, H * 3 + 40), (0x1E, 0x1E, 0x1E))
cells = [
    ("preta", mock(Image.open(os.path.join(OUT, "frame_preta_h.webp")), Image.open(os.path.join(OUT, "frame_preta_v.webp")))),
    ("carvalho", mock(Image.open(os.path.join(OUT, "frame_carvalho_h.webp")), Image.open(os.path.join(OUT, "frame_carvalho_v.webp")))),
    ("nogueira", mock(Image.open(os.path.join(OUT, "frame_nogueira_h.webp")), Image.open(os.path.join(OUT, "frame_nogueira_v.webp")))),
    ("barroca", mock(None, None, base=Image.open(os.path.join(OUT, "frame_baroque_base.webp")))),
]
for i, (name, im) in enumerate(cells):
    x = (i % 2) * (W + 30)
    y = (i // 2) * (H + 40)
    sheet.paste(im, (x, y))
    from PIL import ImageDraw as ID

    ID.Draw(sheet).text((x + 8, y + H + 6), name, fill=(0xF5, 0xF2, 0xEC))
sheet.save(os.path.join(HERE, "app_bands_contact_sheet.png"))
print("contact sheet:", os.path.join(HERE, "app_bands_contact_sheet.png"), sheet.size)