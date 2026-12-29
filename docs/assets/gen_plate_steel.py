#!/usr/bin/env python3
"""
Rodada 96 (pedido do usuário): a plaquinha de legenda (caption) lia como "artificial"
com os gradientes planos da R93. Este gerador produz a textura HD do aço escovado da
placa: grão anisotrópico horizontal (escovado), brilho especular suave, vinheta de
borda. O desenho em Compose sobrepõe reflexos (sweep diagonal, realce de topo) e o
texto gravado.

Saída: app/src/main/res/drawable-nodpi/plate_steel_hd.webp + plate_steel_inspection.png
"""
import os

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.abspath(os.path.join(HERE, "..", "..", "app", "src", "main", "res", "drawable-nodpi"))

W, H = 1280, 96
rng = np.random.default_rng(96)

# Tons base do aço (mesma família dos tokens da placa: D8DADC -> C6C9CC -> B4B8BC).
top = np.array([216, 218, 220], dtype=np.float32)
mid = np.array([198, 201, 204], dtype=np.float32)
bot = np.array([180, 184, 188], dtype=np.float32)

# Gradiente vertical (t 0..1 por linha).
t = np.linspace(0.0, 1.0, H, dtype=np.float32)[:, None, None]
base = np.where(t < 0.5, top + (mid - top) * (t / 0.5), mid + (bot - mid) * ((t - 0.5) / 0.5))
base = np.broadcast_to(base, (H, W, 3)).astype(np.float32).copy()

# Grão anisotrópico horizontal: ruído com correlação longa em x e curta em y.
noise = rng.standard_normal((H, W)).astype(np.float32)
kx = np.exp(-np.arange(-40, 41) ** 2 / (2 * 18.0**2)).astype(np.float32)
ky = np.exp(-np.arange(-1, 2) ** 2 / (2 * 0.8**2)).astype(np.float32)


def conv1d(img, kernel, axis):
    pad = len(kernel) // 2
    if axis == 1:
        p = np.pad(img, ((0, 0), (pad, pad)), mode="edge")
        return np.stack([np.convolve(p[i], kernel, mode="valid") for i in range(p.shape[0])])
    p = np.pad(img, ((pad, pad), (0, 0)), mode="edge")
    return np.stack([np.convolve(p[:, i], kernel, mode="valid") for i in range(p.shape[1])]).T


noise = conv1d(conv1d(noise, kx, 1), ky, 0)
noise /= noise.std() + 1e-6
# Amplitude do grão: sutil (aço escovado fino).
base *= 1.0 + (0.045 * noise)[..., None]

# Estrias de escovado mais visíveis (linhas horizontais raras, levemente mais claras/escuras).
for _ in range(26):
    y = int(rng.integers(2, H - 2))
    delta = rng.uniform(-0.10, 0.12)
    base[y : y + 1] *= 1.0 + delta

# Vinheta de borda (a placa assenta no relevo da moldura: borda levemente mais escura).
yy = np.linspace(-1, 1, H, dtype=np.float32)[:, None]
xx = np.linspace(-1, 1, W, dtype=np.float32)[None, :]
edge = np.clip((np.abs(yy) ** 2 + np.abs(xx) ** 2 * 0.15) - 0.55, 0, 1)
base *= 1.0 - (0.16 * edge)[..., None]

img = Image.fromarray(np.clip(base, 0, 255).astype(np.uint8), "RGB")
os.makedirs(OUT, exist_ok=True)
img.save(os.path.join(OUT, "plate_steel_hd.webp"), quality=95)
img.save(os.path.join(HERE, "plate_steel_inspection.png"))
print("plate_steel_hd.webp", img.size, os.path.getsize(os.path.join(OUT, "plate_steel_hd.webp")), "bytes")