"""Gera texturas procedurais de molduras (nogueira, carvalho, preta, dourada).

Uso: python docs/assets/frames/gen_textures.py
Saída: walnut.png, oak.png, black.png, gold.png (512x512) — licença própria (produto open source).
"""
import math
import random

from PIL import Image, ImageDraw

W = H = 512


def smooth_noise(seed, gx, gy):
    """Ruído suave gx x gy (grid pequeno) reescalado para W x H (bilinear bicubic)."""
    rnd = random.Random(seed)
    img = Image.new("L", (gx, gy))
    px = img.load()
    for y in range(gy):
        for x in range(gx):
            px[x, y] = rnd.randint(0, 255)
    return img.resize((W, H), Image.BICUBIC)


def fine_noise(seed, stretch_x, stretch_y):
    """Ruído fino anisotrópico: stretch alto = esticado no eixo X (veio corrido)."""
    gx = max(2, int(W / stretch_x))
    gy = max(2, int(H / stretch_y))
    rnd = random.Random(seed)
    img = Image.new("L", (gx, gy))
    px = img.load()
    for y in range(gy):
        for x in range(gx):
            px[x, y] = rnd.randint(0, 255)
    return img.resize((W, H), Image.BICUBIC)


def build(base, dark, light, seed, line_freq, line_amp, band_amp, fine_stretch, extra=None):
    """Compõe um material: base + anéis de veio + bandas largas + veios finos."""
    n_wob = smooth_noise(seed, 8, 6)      # ondulação lenta dos anéis
    n_fine = fine_noise(seed + 1, fine_stretch, 2.0)  # fibra corrida no eixo X
    n_band = smooth_noise(seed + 2, 3, 10)
    img = Image.new("RGB", (W, H))
    px = img.load()
    wob_img = n_wob.load()
    fine_img = n_fine.load()
    band_img = n_band.load()
    for y in range(H):
        for x in range(W):
            wob = (wob_img[x, y] / 255.0 - 0.5) * 2.0
            fine = (fine_img[x, y] / 255.0 - 0.5) * 2.0
            band = (band_img[x, y] / 255.0 - 0.5) * 2.0
            # coordenada do anel: varia ao longo de Y, esticada ao longo de X via fibra
            t = (y + 14.0 * wob + 2.0 * fine) * line_freq
            frac = t - math.floor(t)
            ring = math.exp(-((frac - 0.5) ** 2) / (2 * 0.10 ** 2))
            broad = 0.5 + 0.5 * math.sin(2 * math.pi * t * 0.18)
            m = 1.0 - line_amp * ring - band_amp * (0.5 * broad + 0.5 * band)
            m += 0.06 * fine
            r = base[0] * m + (dark[0] - base[0]) * ring * 0.4
            g = base[1] * m + (dark[1] - base[1]) * ring * 0.4
            b = base[2] * m + (dark[2] - base[2]) * ring * 0.4
            # realce sutil nas cristas dos anéis
            hl = max(0.0, (fine - 0.6)) * 0.25
            r += light[0] * hl
            g += light[1] * hl
            b += light[2] * hl
            if extra:
                r, g, b = extra(r, g, b, x, y, fine, band)
            px[x, y] = (max(0, min(255, int(r))), max(0, min(255, int(g))), max(0, min(255, int(b))))
    return img


def main():
    # Nogueira: marrom quente escuro, veio médio
    walnut = build((74, 52, 33), (46, 32, 20), (122, 90, 60), seed=11,
                   line_freq=0.16, line_amp=0.30, band_amp=0.10, fine_stretch=220)
    walnut.save("docs/assets/frames/walnut.png")

    # Carvalho: mel claro, veio forte + raios (flechas) perpendiculares
    def oak_extra(r, g, b, x, y, fine, band):
        return r, g, b
    # Raios (flechas do carvalho): streaks longos e raros, modulados pela banda —
    # (v1.18: threshold antigo >225 gerava ~12% de colunas de 2px = pinstripes
    #  verticais densos que liam como xadrez/tecido no swatch)
    n_rays = fine_noise(77, 48, 64)
    n_mask = smooth_noise(78, 6, 8)
    oak = build((200, 169, 126), (168, 136, 92), (232, 208, 168), seed=12,
                line_freq=0.12, line_amp=0.24, band_amp=0.07, fine_stretch=300)
    oak_px = oak.load()
    ray_px = n_rays.load()
    mask_px = n_mask.load()
    for y in range(H):
        for x in range(W):
            # smoothstep: sem borda dura de threshold (v1.19: threshold duro
            # gerava manchas retangulares = aparência pixelada no swatch)
            rv = max(0.0, min(1.0, (ray_px[x, y] - 235) / 70.0))
            mv = max(0.0, min(1.0, (mask_px[x, y] - 120) / 80.0))
            f = rv * rv * (3 - 2 * rv) * mv
            if f > 0:
                r, g, b = oak_px[x, y]
                boost = 1.0 + 0.06 * f
                oak_px[x, y] = (min(255, int(r * boost)), min(255, int(g * boost)), min(255, int(b * boost)))
    oak.save("docs/assets/frames/oak.png")

    # Preta: quase preta, brilho (sheen) suave + fibra tênue
    black = build((14, 14, 15), (8, 8, 9), (60, 60, 64), seed=13,
                  line_freq=0.14, line_amp=0.10, band_amp=0.06, fine_stretch=300)
    black.save("docs/assets/frames/black.png")

    # Dourada: folha de ouro — craquelé fino + pátina lenta
    n_cr = fine_noise(21, 1.6, 1.6)
    n_pat = smooth_noise(22, 5, 5)
    gold = build((184, 134, 11), (140, 98, 8), (240, 200, 90), seed=14,
                 line_freq=0.08, line_amp=0.06, band_amp=0.04, fine_stretch=480,
                 extra=None)
    gold_px = gold.load()
    cr_px = n_cr.load()
    pat_px = n_pat.load()
    for y in range(H):
        for x in range(W):
            r, g, b = gold_px[x, y]
            cr = (cr_px[x, y] / 255.0 - 0.5) * 0.22  # craquelé suave
            pat = (pat_px[x, y] / 255.0 - 0.5) * 0.16  # pátina: manchas lentas
            f = 1.0 + cr + pat
            gold_px[x, y] = (max(0, min(255, int(r * f))), max(0, min(255, int(g * f))), max(0, min(255, int(b * f))))
    gold.save("docs/assets/frames/gold.png")

    print("ok: walnut.png oak.png black.png gold.png")


if __name__ == "__main__":
    main()