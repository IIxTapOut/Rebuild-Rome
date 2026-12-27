"""Draws the road net of a world: tools/draw_roads.py run/rr_exports/<name>.txt out.png (written by the console command `roads <name>`)."""
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont

lines = open(sys.argv[1], encoding='utf-8').read().split('\n')
_, x0, z0, step, w, d = lines[0].split()
x0, z0, step, w, d = map(int, (x0, z0, step, w, d))
h = np.array([[int(v) for v in l.split()] for l in lines[1:1 + d]])
wet = h == -1000
g = np.where(wet, 62, h).astype(float)
shade = np.clip(1 + (g - np.roll(np.roll(g, 1, 0), 1, 1)) * 0.02, 0.7, 1.25)
t = np.clip((g - 62) / 120, 0, 1)[..., None]
rgb = (1 - t) * np.array([150, 176, 110]) + t * np.array([196, 178, 150])
rgb = np.where(t > 0.75, np.array([235, 232, 226]), rgb) * shade[..., None]
rgb[wet] = (92, 134, 176)
k = max(1, round(2000 / max(w, d)))
im = Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8)).resize((w * k, d * k), Image.BICUBIC)
dr = ImageDraw.Draw(im)
font = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 15)
P = lambda x, z: ((x - x0) / step * k, (z - z0) / step * k)
rows = [l.split('\t') for l in lines[1 + d:] if l]
for width, dark in ((6, True), (3, False)):
    for r in rows:
        if r[0] != 'road':
            continue
        v = list(map(int, r[4:]))
        dr.line([P(v[i], v[i + 1]) for i in range(0, len(v), 2)], fill=(50, 34, 20) if dark else (250, 226, 160) if r[3] != 'track' else (216, 164, 100), width=width, joint='curve')
for r in rows:
    if r[0] != 'node':
        continue
    x, y = P(int(r[2]), int(r[3]))
    tier = int(r[5])
    s = 11 if tier == 5 else 7 if tier else 9
    dr.ellipse([x - s, y - s, x + s, y + s], fill=(176, 28, 32) if tier == 5 else (240, 200, 60) if not tier else (245, 240, 225), outline=(20, 16, 12), width=2)
    dr.text((x, y + s + 2), r[6], font=font, anchor='ma', fill='white', stroke_width=3, stroke_fill=(20, 16, 12))
im.save(sys.argv[2])
print(im.size, sum(r[0] == 'road' for r in rows), 'roads', sum(r[0] == 'node' for r in rows), 'places')
