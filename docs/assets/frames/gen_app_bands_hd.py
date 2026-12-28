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

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = HERE
OUT = os.path.abspath(os.path.join(HERE, "..", "..", "..", "app", "src", "main", "res", "drawable-nodpi"))

os.makedirs(OUT, exist_ok=True)


def save(name, img, quality=95):
    path = os.path.join(OUT, name)
    img.save(path, "WEBP", quality=quality, method=6)
    print(f"{name:30} {img.size[0]}x{img.size[1]}  {os.path.getsize(path) // 1024} KB")


# ---- R75: shader de material assado + strips em alta resolução para os três estilos não
# barrocos (mesma管线 da barroca: seção inteira mapeada na banda + fold espelhado).
# Créditos: memling CC0; pinho CC0 Kurt Kaiser; macro ebonizado CC BY 2.0 Auckland
# (NOTICE.md). Os helpers age/tone/bevel vivem abaixo, junto de patina/tint.

# ---- Barroca (R67): strips fotográficos CC0 (Met High Baroque frame, 2862x3256) com
# construção de fases coerentes (audit tvbox rodadas 65–66):
#   - Seção transversal IGUAL nos dois trilhos (216 px de fonte) => escala única da banda
#     (band/216) para strips E canto; origem do canto = origem do strip => pixels idênticos
#     na junção (sem costura, sem corte no bordo do bitmap).
#   - Comprimento do strip alinhado ao período do motivo (~330 px, frame fundido).
#   - Medalhão: canto SÓLIDO (bloco + proeminência acanto); a proeminência é cortada só
#     nos bordos da tela (invisível); a silhueta interna = elbow da moldura (linha limpa).
#     Desenhado como camada superior sobre passepartout/pintura (sem fade de borda).
STOPS = [
    (0, (112, 82, 16)),
    (110, (156, 114, 22)),
    (180, (196, 152, 44)),
    (255, (236, 206, 122)),
]


def ramp_vec(v):
    xs = np.array([s[0] for s in STOPS], np.float32)
    out = np.zeros(v.shape + (3,), np.float32)
    for k in range(3):
        ys = np.array([s[1][k] for s in STOPS], np.float32)
        out[..., k] = np.interp(v, xs, ys)
    return out


def age(rgb, v, crev_col, crev_s, wear_col, wear_s, wear_lo, mottle_s, seed):
    """R75 "shader" de material (bake no asset): recessos engouram na cor do material,
    relevos gastam na cor do desgaste, manchado irregular de tempo. v = luminância do
    strip. Só RGB — o pixel original é preservado como base."""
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


def brushed_black(length=2400, cross=56, seed=79):
    """R79 preto com efeito brush minimalista (bake offline, alta resolução): direção
    escolhida pelo usuário após pesquisa ("cor preta com efeito brush minimalista").
    Micro-estrias finas ao longo do trilho (variação por linha + microring), relevo de
    seção apenas SUGERIDO (ogee suave de amplitude baixa — minimalista), sheen neutro
    sutil; SEM talho, SEM fleck de desgaste, SEM poeira (o relevo talhado da R77/R78 foi
    trocado por este look)."""
    rng = np.random.default_rng(seed)
    t = (np.arange(cross) + 0.5) / cross

    def ss(a, b, v):
        u = np.clip((v - a) / (b - a), 0, 1)
        return u * u * (3 - 2 * u)

    # ogee suave de amplitude média (sugere profundidade; contraste maior na R80)
    P = (
        0.14 * (1 - ss(0.00, 0.08, t))
        + 0.22 * (ss(0.08, 0.18, t) * (1 - ss(0.40, 0.50, t)))
        - 0.14 * (ss(0.46, 0.52, t) * (1 - ss(0.56, 0.62, t)))
        + 0.16 * (ss(0.60, 0.70, t) * (1 - ss(0.88, 0.96, t)))
    )
    H = P[:, None] + 0.02 * rng.normal(0, 1, (cross, length)).astype(np.float32)
    dy, dx = np.gradient(H)
    inv = 1.0 / np.sqrt(dy * dy + dx * dx + 1.0)
    ny, nx, nz = -dy * inv, -dx * inv, inv
    L = np.array([-0.20, -0.55, 0.80], np.float32)
    L /= np.linalg.norm(L)
    diff = np.clip(nx * L[0] + ny * L[1] + nz * L[2], 0, 1)
    Hv = L + np.array([0.0, 0.0, 1.0], np.float32)
    Hv /= np.linalg.norm(Hv)
    spec = np.clip(nx * Hv[0] + ny * Hv[1] + nz * Hv[2], 0, 1) ** 24
    albedo = np.array([12, 12, 12], np.float32)  # preto neutro
    # R80: contraste maior (valas mais fundas, realces mais vivos)
    rgb = albedo * (0.22 + 1.10 * diff)[..., None] + np.array([150, 150, 150], np.float32) * (0.22 * spec)[..., None]
    # R80 brush com mais detalhe: fios por linha finos + estrias grossas (~8 px) +
    # microring fino + estrias longas claras E escuras (caráter, não sujeira)
    row_tone = rng.normal(0, 1, cross).astype(np.float32)
    row_tone = np.convolve(row_tone, np.ones(2) / 2, mode="same")  # fios mais finos
    coarse = np.repeat(rng.normal(0, 1, (cross, length // 8)).astype(np.float32), 8, axis=1)[:, :length]
    microring = rng.normal(0, 1, (cross, length)).astype(np.float32)
    rgb *= 1.0 + (0.10 * row_tone)[:, None, None]
    rgb *= 1.0 + (0.07 * coarse)[..., None]
    rgb *= 1.0 + (0.06 * microring)[..., None]
    r = rng.random(cross)
    rgb[r > 0.92] *= 1.22  # estrias longas mais claras
    rgb[r < 0.06] *= 0.85  # estrias longas mais escuras
    return Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8), "RGB")


# R72: parâmetros da folha de ouro (oxidação do tempo)
GOLD = dict(crev_col=(70, 45, 12), crev_s=0.32, wear_col=(252, 236, 184), wear_s=0.16, wear_lo=200, mottle_s=0.10)
# R75/R76: nogueira antiga (recessos espresso, relevos mel); carvalho intempérico SUAVE
# (o wash forte da R75 lia como baixa qualidade); ebonizado (poeira nos recessos,
# desgaste dos relevos revela a madeira)
WALNUT = dict(crev_col=(40, 26, 14), crev_s=0.38, wear_col=(196, 148, 88), wear_s=0.18, wear_lo=170, mottle_s=0.12)
OAK = dict(crev_col=(96, 78, 58), crev_s=0.18, wear_col=(232, 214, 180), wear_s=0.12, wear_lo=160, mottle_s=0.06)
EBONY = dict(crev_col=(52, 48, 44), crev_s=0.30, wear_col=(122, 86, 58), wear_s=0.35, wear_lo=60, mottle_s=0.10)


def patina(rgb, v):
    """R72 oxidação da folha de ouro (delegado ao age com os parâmetros do ouro)."""
    return age(rgb, v, seed=67, **GOLD)


# ---- R76: base VOLTADA AO ESTILO ANTERIOR aprovado (o usuário: "Nogueira fica melhor no
# estilo anterior aplicando os shaders da nova"; preta "a anterior talvez fique melhor";
# carvalho da R75 com qualidade baixa) + o aging de material da R75.
# ---- Nogueira: crop anterior do trilho esquerdo de cand-memling.jpg (CC0) 80×355 + WALNUT
memling = Image.open(os.path.join(SRC, "cand-memling.jpg")).convert("RGB")
nog = tone(memling.crop((8, 240, 88, 595)), WALNUT, 71)
save("frame_nogueira_v.webp", nog)
save("frame_nogueira_h.webp", nog.rotate(90, expand=True))

# ---- Carvalho: fatia anterior do pinho CC0 (2400×96) + aging OAK suave (sem chanfro:
# o chanfro+lâmina da R75 lia como qualidade baixa)
pine = Image.open(os.path.join(SRC, "src-pine.jpg")).convert("RGB")
carv = tone(pine.crop((0, 1500, 2400, 1596)), OAK, 72)
save("frame_carvalho_h.webp", carv)
save("frame_carvalho_v.webp", carv.rotate(90, expand=True))

# ---- Preta: R79 preto com efeito brush minimalista (look escolhido pelo usuário após
# pesquisa; o relevo talhado R77/R78 foi trocado por este)
preta = brushed_black()
save("frame_preta_h.webp", preta)
save("frame_preta_v.webp", preta.rotate(90, expand=True))


def tint(crop):
    gray = crop.convert("L").filter(ImageFilter.GaussianBlur(radius=0.7))
    v = np.asarray(gray).astype(np.float32)
    return Image.fromarray(patina(ramp_vec(v), v).astype(np.uint8), "RGB")


bar = Image.open(os.path.join(SRC, "baroque-source.jpg")).convert("RGB")

CROSS = 210  # seção transversal comum aos dois trilhos (molde; 216 incluía a linha
# branca de fundo da foto no lado interno — sliver creme na banda inferior/direita)
RT = 560  # borda externa do trilho superior (row)
CL = 490  # borda externa do trilho esquerdo (col)
X0 = CL  # origem comum: canto E strips (fase idêntica na junção)
Y0V = RT + CROSS  # origem do strip vertical (fase coerente com o canto ancorado em 0)
PER = 330  # período do motivo (fundido)
LEN = PER * 4  # comprimento do strip = 4 períodos

top = bar.crop((X0, RT, X0 + LEN, RT + CROSS))
save("frame_baroque_h.webp", tint(top))

left = bar.crop((CL, Y0V, CL + CROSS, Y0V + LEN))
save("frame_baroque_v.webp", tint(left))

# medalhão de canto: bloco + acanto + fluxo interno INTEIRO (o entalhe interno termina
# antes do bordo do crop — pontas orgânicas, sem corte reto sobre matte/pintura; a
# proeminência externa é cortada só nos bordos da tela, invisível). CW=1200 => peça de
# ~311 px em 1080p desenhada a escala band/CROSS (mesma escala das bandas).
CW = 1200
corner = bar.crop((CL, RT, CL + CW, RT + CW))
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
gv = np.asarray(gray).astype(np.float32)
mask = gv != 128
# R71: bolsões de branco FECHADOS pelo ornamento (o flood-fill da borda não alcança):
# removidos quando lisos e claros (baixa variância local + alto brilho) — senão viram
# tabs creme sobre o trilho/matte (bug visual no mini da home). O relevo talhado tem
# textura (variância alta) e sobrevive.
v_blur = np.asarray(gray.filter(ImageFilter.GaussianBlur(2))).astype(np.float32)
# variância aprox. via blur do quadrado normalizado (gv²/255 cabe em uint8 com erro pequeno)
sq2 = np.asarray(
    Image.fromarray(np.clip(gv * gv / 255.0, 0, 255).astype(np.uint8), "L").filter(ImageFilter.GaussianBlur(2))
).astype(np.float32) * 255.0
std = np.sqrt(np.maximum(sq2 - v_blur * v_blur, 0))
# Só no elbow (além da largura do trilho): os braços do medalhão precisam ficar SÓLIDOS
# — bolsões nelos viram tabs quando o braço é espelhado relativo à banda atrás (tr/bl/br).
yy, xx = np.mgrid[0:gv.shape[0], 0:gv.shape[1]]
pocket = mask & (gv > 205) & (std < 15) & (xx >= CROSS) & (yy >= CROSS)
mask &= ~pocket
rgb = patina(ramp_vec(np.where(mask, gv, 128.0)), np.where(mask, gv, 128.0))
alpha = np.where(mask, 255, 0).astype(np.uint8)
rgba = Image.fromarray(np.dstack([rgb.astype(np.uint8), alpha]), "RGBA")
# feather só na silhueta orgânica (antialias) — sem fade de borda.
alpha = rgba.split()[3].filter(ImageFilter.GaussianBlur(radius=4))
# R68 "shader" de realismo: oclusão ambiente interna — anel escuro suave dentro da
# silhueta (RGB escurecido a ~10 px da borda do alpha), como a sombra de contato que
# assenta o ornamento contra o passepartout. Só RGB; o alpha permanece a silhueta.
import numpy as np

al = np.asarray(alpha).astype(np.float32) / 255.0
blur = np.asarray(alpha.filter(ImageFilter.GaussianBlur(radius=10))).astype(np.float32) / 255.0
ring = np.clip(al - blur, 0, 1)  # >0 dentro da silhueta, junto à borda
rgb = np.asarray(rgba.convert("RGB")).astype(np.float32)
rgb *= 1.0 - 0.28 * ring[..., None]
rgba = Image.fromarray(np.dstack([rgb.astype(np.uint8), np.asarray(alpha)]), "RGBA")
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