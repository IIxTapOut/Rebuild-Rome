"""Atlas of the spectators in the Colosseum and the Circus: 32 townspeople of tools/townsfolk.py, every one reduced to the sides one sees.

    python3 tools/audience.py          (after tools/townsfolk.py)

A tile is 64 x 32: head front, right, left, back, top (8x8 each, y 0); body front and back (8x12), arm front and side (4x12), palm (4x4),
lap and shins (8x12) at y 8. client/stage/AudienceRenderer reads it.
"""
import os
from PIL import Image
from townsfolk import OUT, boxes, Skin

HERE = os.path.dirname(os.path.abspath(__file__))
TARGET = os.path.join(HERE, "..", "src/main/resources/assets/rebuildrome/textures/entity/stage/audience.png")
WHO = [("man", k) for k in range(10)] + [("woman", k) for k in range(10)] + [("toga", k) for k in range(4)] + [("elder", k) for k in range(4)] + [("boy", 0), ("boy", 2), ("girl", 0), ("girl", 1)]
SKIP = {"veil", "drape"}


def main():
    atlas = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    tool = Skin(0)
    for n, (name, k) in enumerate(WHO):
        im = Image.open(os.path.join(OUT, f"{name}_{k}.png")).convert("RGBA")
        b = boxes(name in ("woman", "boy", "girl"))

        def side(layers, s, w, h):
            t = Image.new("RGBA", (w, h), (0, 0, 0, 0))
            for box in layers:
                ox, oy, bw, bh = tool.face(b[box], s)
                f = im.crop((ox, oy, ox + bw, oy + bh))
                if f.size[0] != w:
                    f = f.resize((w, bh), Image.NEAREST)
                t.alpha_composite(f.crop((0, 0, w, min(h, bh))))
            px = t.load()                                                  # no holes: the renderer draws one layer only
            solid = [px[x, y] for x in range(w) for y in range(h) if px[x, y][3] > 200]
            mean = tuple(sum(c[i] for c in solid) // max(1, len(solid)) for i in range(3)) + (255,)
            for x in range(w):
                for y in range(h):
                    if px[x, y][3] < 200:
                        px[x, y] = mean
            return t
        X, Y = n % 4 * 64, n // 4 * 32
        for q, s in enumerate(("front", "right", "left", "back", "top")):
            atlas.paste(side(("head", "hat"), s, 8, 8), (X + q * 8, Y))
        atlas.paste(side(("body", "coat", "drape"), "front", 8, 12), (X, Y + 8))
        atlas.paste(side(("body", "coat", "drape"), "back", 8, 12), (X + 8, Y + 8))
        atlas.paste(side(("rarm", "rsleeve"), "front", 4, 12), (X + 16, Y + 8))
        atlas.paste(side(("rarm", "rsleeve"), "right", 4, 12), (X + 20, Y + 8))
        atlas.paste(side(("rarm",), "bottom", 4, 4), (X + 24, Y + 8))
        legs = Image.new("RGBA", (8, 12))
        legs.paste(side(("rleg", "rpants"), "front", 4, 12), (0, 0)); legs.paste(side(("lleg", "lpants"), "front", 4, 12), (4, 0))
        skirt = Image.new("RGBA", (8, 12))
        skirt.paste(legs)
        ox, oy, bw, bh = tool.face(b["skirt"], "front")
        skirt.alpha_composite(im.crop((ox, oy, ox + bw, oy + bh)).resize((8, 11), Image.NEAREST))
        atlas.paste(skirt, (X + 28, Y + 8)); atlas.paste(legs, (X + 36, Y + 8))
    os.makedirs(os.path.dirname(TARGET), exist_ok=True)
    atlas.save(TARGET)
    print(len(WHO), "spectators")


if __name__ == "__main__":
    main()
