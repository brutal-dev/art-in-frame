"""Gate A / A2 — contraste WCAG 2.2 AA (tokens TV Dark do Art in Frame).
Uso: python docs/contrast-check.py
"""
import sys


def L(h):
    c = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    c = [x / 12.92 if x <= 0.04045 else ((x + 0.055) / 1.055) ** 2.4 for x in c]
    return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]


def blend(fg_hex, bg_hex, alpha):
    """Cor resultante de fg sobre bg com alpha (canal a canal, sRGB)."""
    f = [int(fg_hex[i:i + 2], 16) for i in (0, 2, 4)]
    b = [int(bg_hex[i:i + 2], 16) for i in (0, 2, 4)]
    out = [round(alpha * f[i] + (1 - alpha) * b[i]) for i in range(3)]
    return "%02X%02X%02X" % tuple(out)


def ratio(a, b):
    la, lb = sorted([L(a), L(b)], reverse=True)
    return (la + 0.05) / (lb + 0.05)


def check(label, fg, bg, large=False, non_text=False):
    r = ratio(fg, bg)
    lim = 3.0 if (non_text or large) else 4.5
    ok = r >= lim
    print(f"{r:6.2f}:1 | {'PASSA' if ok else 'FALHA'} (limite {lim}:1) | {label} | {fg} sobre {bg}")
    return ok


# Cartão informativo sobre obra: surface/page @0.92 pior caso (obra branca)
card_bg = blend("121212", "FFFFFF", 0.92)
card_bg_dark = blend("121212", "000000", 0.92)

text_pairs = [
    ("Título settings 40 SemiBold / cartão título 28 SemiBold: text/primary sobre surface/page", "F5F2EC", "121212", True),
    ("Labels de linha 24 SemiBold: text/primary sobre surface/card", "F5F2EC", "1E1E1E", True),
    ("Hints/rodapé 18 Regular: text/secondary sobre surface/page", "B9B2A4", "121212", False),
    ("Hints de linha 18 Regular: text/secondary sobre surface/card", "B9B2A4", "1E1E1E", False),
    ("Chip não selecionado 20 Medium: text/secondary sobre surface/page (fill do chip)", "B9B2A4", "121212", False),
    ("Chip selecionado 20 Medium: accent/subtle-text sobre accent/subtle-bg", "E5C765", "2A2312", False),
    ("Caption 'Ligado' 20 Medium: text/primary sobre surface/card", "F5F2EC", "1E1E1E", False),
    ("Thumb label 16 Medium: text/secondary sobre surface/card", "B9B2A4", "1E1E1E", False),
    ("Thumb label 16 Medium: text/secondary sobre surface/page", "B9B2A4", "121212", False),
    ("Caption 20 Regular: text/primary sobre banda da moldura nogueira", "F5F2EC", "4A3421", False),
    ("Caption 20 Regular: text/primary sobre faixa translúcida 0.6 (pior caso obra branca)", "F5F2EC", blend("000000", "FFFFFF", 0.6), False),
    ("Sheet: nome do token 14 Medium sobre surface/page", "F5F2EC", "121212", False),
    ("Sheet: hex 12 Regular sobre surface/page", "B9B2A4", "121212", False),
]

nontext_pairs = [
    ("Anel de foco (row selecionada): accent/primary sobre surface/card", "D4AF37", "1E1E1E"),
    ("Anel de foco: accent/primary sobre surface/page", "D4AF37", "121212"),
    ("Borda de chip/switch/thumb não selecionado: border/control sobre surface/card", "6E6E6E", "1E1E1E"),
    ("Borda de chip não selecionado (sobre fill do próprio chip): border/control sobre surface/page", "6E6E6E", "121212"),
    ("Anel do chip selecionado: accent/primary sobre accent/subtle-bg", "D4AF37", "2A2312"),
    ("Knob do switch ligado: accent/on-primary sobre track accent/primary", "121212", "D4AF37"),
    ("Check do badge de seleção: accent/on-primary sobre badge accent/primary", "121212", "D4AF37"),
    ("Ring do thumb selecionado: accent/primary sobre surface/card (adjacente)", "D4AF37", "1E1E1E"),
    ("Ícone de configuração 32px (gráfico significativo): text/secondary sobre surface/card", "B9B2A4", "1E1E1E"),
    ("Ícone de configuração 32px (gráfico significativo): text/secondary sobre surface/page", "B9B2A4", "121212"),
]

print("== GATE A — contraste de texto (4.5:1 normal / 3:1 grande) ==")
all_ok = True
for label, fg, bg, large in text_pairs:
    all_ok &= check(label, fg, bg, large=large)

print()
print("== GATE A2 — contraste não textual (3:1) ==")
for label, fg, bg in nontext_pairs:
    all_ok &= check(label, fg, bg, non_text=True)

print()
print("RESULTADO GERAL:", "TODOS PASSAM" if all_ok else "HÁ FALHAS")
sys.exit(0 if all_ok else 1)