#!/usr/bin/env python3
"""
Rodada 96 (pedidos do usuário): o ícone do app e o banner TV trazem a obra
"A Grande Onda de Kanagawa" (Hokusai, domínio público — asset do acervo) em
versão minimalista (posterização em paleta plana, ~6 cores), circundada por
passepartout sólido (ivôreo `DreamTokens.MATTE`) e moldura sólida (ouro
barroco do projeto, `AifColors.accent`). Versões anteriores (Noite Estrelada /
Impression Sunrise geométrica / quadrados concêntricos com nome) supersededas
por pedido do usuário.

Saída: app/src/main/res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png
       app/src/main/res/drawable/tv_banner.png
"""
import os

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
OUT_ROOT = os.path.abspath(os.path.join(HERE, "..", "..", "app", "src", "main", "res"))

GOLD = (212, 175, 55)  # AifColors.accent — ouro barroco do projeto
MATTE = (232, 224, 208)  # DreamTokens.MATTE — passepartout ivôreo
# Obra da abertura: "A Grande Onda de Kanagawa" (Hokusai, PD — asset do acervo),
# recortada (cover com foco no gancho) e POSTERIZADA em paleta plana (~6 cores) —
# a versão minimalista é a própria obra, não uma imitação geométrica.
SRC = os.path.join(OUT_ROOT, "drawable-nodpi", "starter_greatwave.webp")

SIZES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}


def scene_image(box, focus=(0.38, 0.42)):
    """Cover crop da gravura com foco em (fx, fy) relativo + posterização plana."""
    from PIL import ImageEnhance

    im = Image.open(SRC).convert("RGB")
    # O azul-de-prússia da xilogravura avivado antes da paleta plana (o MEDIANCUT
    # sem refresco lavava o índigo para cinza-ardósia).
    im = ImageEnhance.Color(im).enhance(1.35)
    im = ImageEnhance.Contrast(im).enhance(1.15)
    x0, y0, x1, y1 = box
    ow, oh = int(round(x1 - x0)), int(round(y1 - y0))
    iw, ih = im.size
    scale = max(ow / iw, oh / ih)
    im = im.resize((max(ow, round(iw * scale)), max(oh, round(ih * scale))), Image.LANCZOS)
    sw, sh = im.size
    fx = min(max(focus[0] * sw - ow / 2, 0), sw - ow)
    fy = min(max(focus[1] * sh - oh / 2, 0), sh - oh)
    im = im.crop((round(fx), round(fy), round(fx) + ow, round(fy) + oh))
    return im.quantize(colors=6, method=Image.Quantize.MEDIANCUT).convert("RGB")


def framed(w: int, h: int, frame_f: float, matte_f: float, focus) -> Image.Image:
    """Moldura sólida + passepartout sólido + abertura com a obra posterizada."""
    im = Image.new("RGB", (w, h), GOLD)
    d = ImageDraw.Draw(im)
    f = max(1, round(frame_f * min(w, h)))
    d.rectangle([f, f, w - f, h - f], fill=MATTE)
    m = max(1, round(matte_f * min(w, h)))
    box = [f + m, f + m, w - f - m, h - f - m]
    im.paste(scene_image(box, focus), (box[0], box[1]))
    return im


def draw_icon(s: int) -> Image.Image:
    return framed(s, s, 0.07, 0.06, focus=(0.46, 0.46))


def draw_banner() -> Image.Image:
    return framed(320, 180, 0.06, 0.05, focus=(0.45, 0.50))


for name, s in SIZES.items():
    im = draw_icon(s)
    path = os.path.join(OUT_ROOT, f"mipmap-{name}", "ic_launcher.png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    im.save(path)
    print(f"mipmap-{name}: {s}x{s} {os.path.getsize(path)} bytes")

banner = draw_banner()
banner_path = os.path.join(OUT_ROOT, "drawable", "tv_banner.png")
os.makedirs(os.path.dirname(banner_path), exist_ok=True)
banner.save(banner_path)
print(f"tv_banner: {banner.width}x{banner.height} {os.path.getsize(banner_path)} bytes")