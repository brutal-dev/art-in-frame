#!/usr/bin/env python3
"""R75 protÃ³tipo: aging especÃ­fico por material + strips em alta resoluÃ§Ã£o para
Nogueira/Carvalho/Preta (mesmaç®¡çº¿ da barroca: seÃ§Ã£o inteira mapeada na banda + fold
espelhado). Gera mocks 1080p (banda/canto zoom) para inspeÃ§Ã£o ANTES de tocar o gerador
oficial. SaÃ­da: r75_mock_<estilo>.png + r75_strip_<estilo>.png."""
import os

import numpy as np
from PIL import Image, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))


def age(rgb, v, crev_col, crev_s, wear_col, wear_s, wear_lo, mottle_s, seed):
    """Shader de material: recessos engouram (cor prÃ³pria), relevos gastam (cor prÃ³pria),
    manchado de tempo. v = luminÃ¢ncia do strip."""
    rng = np.random.default_rng(seed)
    small = rng.random((max(2, v.shape[0] // 24), max(2, v.shape[1] // 24))).astype(np.float32)
    mottle = (
        np.asarray(
            Image.fromarray((small * 255).astype(np.uint8), "L").resize((v.shape[1], v.shape[0]), Image.LANCZOS)
        ).astype(np.float32)
        / 255.0
        - 0.5
    )
    crev = np.clip(1.0 - v / 255.0, 0, 1) ** 1.6
    wear = np.clip((v - wear_lo) / (255.0 - wear_lo), 0, 1)
    c = (crev_s * crev)[..., None]
    w = (wear_s * wear)[..., None]
    m = (mottle_s * mottle)[..., None]
    out = rgb.copy()
    out = out * (1.0 - c) + np.array(crev_col, np.float32) * c
    out = out * (1.0 - w) + np.array(wear_col, np.float32) * w
    out = out * (1.0 + m)
    return np.clip(out, 0, 255)


def tone(crop, params, seed):
    gray = crop.convert("L").filter(ImageFilter.GaussianBlur(radius=0.7))
    v = np.asarray(gray).astype(np.float32)
    rgb = np.asarray(crop).astype(np.float32)
    return Image.fromarray(age(rgb, v, seed=seed, **params).astype(np.uint8), "RGB")


# ---- fontes e crops candidatos
memling = Image.open(os.path.join(HERE, "cand-memling.jpg")).convert("RGB")
pine = Image.open(os.path.join(HERE, "src-pine.jpg")).convert("RGB")
black_macro = Image.open(os.path.join(HERE, "crop-black-rail.jpg")).convert("RGB")
preta_dark = Image.open(os.path.join(HERE, "cand-preta.jpg")).convert("RGB")

WALNUT = dict(crev_col=(40, 26, 14), crev_s=0.38, wear_col=(196, 148, 88), wear_s=0.18, wear_lo=170, mottle_s=0.12)
OAK = dict(crev_col=(96, 78, 58), crev_s=0.22, wear_col=(232, 214, 180), wear_s=0.16, wear_lo=160, mottle_s=0.08)
EBONY = dict(crev_col=(52, 48, 44), crev_s=0.30, wear_col=(122, 86, 58), wear_s=0.35, wear_lo=60, mottle_s=0.10)


def bevel(img, axis_cross, strength=0.22):
    """Chanfro transversal sutil (a lâmina do pinho é plana; o moulding precisa de
    sombra de relevo na seção): borda externa escura, centro claro, borda interna escura.
    axis_cross: dimensão da seção no bitmap ('h' = altura do strip deitado)."""
    arr = np.asarray(img).astype(np.float32)
    n = arr.shape[0] if axis_cross == "h" else arr.shape[1]
    t = np.linspace(0, 1, n)
    prof = (
        1.0
        - strength * np.exp(-t / 0.06)  # borda externa
        - strength * np.exp(-(1 - t) / 0.06)  # borda interna
        + 0.5 * strength * np.exp(-((t - 0.5) ** 2) / 0.12)  # bojo central
    )
    if axis_cross == "h":
        arr *= prof[:, None, None]
    else:
        arr *= prof[None, :, None]
    return Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")

nog = tone(memling.crop((4, 160, 68, 595)), WALNUT, 71)
carv = bevel(tone(pine.crop((0, 1500, 4096, 1596)), OAK, 72), "h")
preta_macro = tone(black_macro.crop((250, 100, 950, 370)), EBONY, 73)
preta_dark = tone(preta_dark.crop((4, 200, 68, 595)), EBONY, 74)

# ---- mock 1080p (mesma matemÃ¡tica do render: seÃ§Ã£o inteira â†’ banda + fold)
def mock(h, v, tag):
    W, H = 1920, 1080
    band, matte = 56, 32
    canvas = Image.new("RGB", (W, H), (24, 22, 20))
    canvas.paste((232, 228, 214), (band, band, W - band, H - band))
    canvas.paste((30, 34, 28), (band + matte, band + matte, W - band - matte, H - band - matte))
    # horizontais
    fac = band / h.size[1]
    tw = max(1, round(h.size[0] * fac))
    hs = h.resize((tw, band), Image.LANCZOS)
    hf = hs.transpose(Image.FLIP_LEFT_RIGHT)
    x, col = 0, 0
    while x < W:
        canvas.paste(hf if col % 2 == 1 else hs, (x, 0))
        canvas.paste(hf.transpose(Image.FLIP_TOP_BOTTOM) if col % 2 == 1 else hs.transpose(Image.FLIP_TOP_BOTTOM), (x, H - band))
        x += tw
        col += 1
    # verticais
    facv = band / v.size[0]
    th = max(1, round(v.size[1] * facv))
    vs = v.resize((band, th), Image.LANCZOS)
    vf = vs.transpose(Image.FLIP_TOP_BOTTOM)
    y, row = band, 0
    while y < H - band:
        canvas.paste(vf if row % 2 == 1 else vs, (0, y))
        canvas.paste(vf.transpose(Image.FLIP_LEFT_RIGHT) if row % 2 == 1 else vs.transpose(Image.FLIP_LEFT_RIGHT), (W - band, y))
        y += th
        row += 1
    canvas.save(os.path.join(HERE, f"r75_mock_{tag}.png"))
    canvas.crop((0, 0, 700, 400)).save(os.path.join(HERE, f"r75_zoom_tl_{tag}.png"))
    canvas.crop((0, H - 300, 900, H)).save(os.path.join(HERE, f"r75_zoom_bl_{tag}.png"))
    print(tag, "h", h.size, "v", v.size, "tileW", tw, "tileH", th)


mock(nog.rotate(90, expand=True), nog, "nogueira")
mock(carv, carv.rotate(90, expand=True), "carvalho")
mock(preta_macro, preta_macro.rotate(90, expand=True), "preta_macro")
mock(preta_dark.rotate(90, expand=True), preta_dark, "preta_dark")
print("ok")
