"""Renderiza todos los sprites de sprites.txt en una hoja PNG para revisarlos."""
import sys
from PIL import Image, ImageDraw

src = sys.argv[1]
out = sys.argv[2]
scale = 6

palette = {}
sprites = []
cur = None
mode = None
for raw in open(src, encoding="utf-8"):
    line = raw.rstrip("\n")
    if not line or line.startswith("#"):
        continue
    if line.startswith("@palette"):
        mode = "pal"
        continue
    if line.startswith("@sprite"):
        _, name, w, h = line.split()
        cur = {"name": name, "w": int(w), "h": int(h), "rows": []}
        sprites.append(cur)
        mode = "spr"
        continue
    if mode == "pal":
        ch, col = line.split()
        palette[ch] = col
    elif mode == "spr":
        cur["rows"].append(line)

errors = []
for s in sprites:
    if len(s["rows"]) != s["h"]:
        errors.append(f"{s['name']}: {len(s['rows'])} filas, esperaba {s['h']}")
    for i, r in enumerate(s["rows"]):
        if len(r) != s["w"]:
            errors.append(f"{s['name']} fila {i}: ancho {len(r)}, esperaba {s['w']}")
        for ch in r:
            if ch != "." and ch not in palette:
                errors.append(f"{s['name']} fila {i}: letra desconocida '{ch}'")
print("\n".join(errors) if errors else "sin errores")

cols = 6
cell = 24 * scale + 20
rows = (len(sprites) + cols - 1) // cols
img = Image.new("RGB", (cols * cell, rows * (cell + 14)), (40, 44, 52))
d = ImageDraw.Draw(img)
for idx, s in enumerate(sprites):
    cx = (idx % cols) * cell + 10
    cy = (idx // cols) * (cell + 14) + 10
    for y, r in enumerate(s["rows"]):
        for x, ch in enumerate(r[: s["w"]]):
            if ch == "." or ch not in palette:
                continue
            col = palette[ch]
            d.rectangle(
                [cx + x * scale, cy + y * scale, cx + (x + 1) * scale - 1, cy + (y + 1) * scale - 1],
                fill=col,
            )
    d.text((cx, cy + 24 * scale + 2), s["name"], fill=(230, 230, 230))
img.save(out)
print(len(sprites), "sprites")
