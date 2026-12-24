"""Base helpers (doors, beds, logs …) and the first sanctuaries of the three later peoples. Their levelled houses,
chief seats, monuments and workshops live in peoples_dacia/_illyria/_scythia/_crafts.py (parts: peoples_parts.py).

    python3 tools/roma/peoples.py

Written to src/main/resources/blueprints/rebuildrome/{thracia,scythia,illyria}/. Every model: y=0 is the ground/floor
layer, entrances face south (+z), primary offset = front centre on the ground (like the Roma houses), 1-2 blocks of
yard around the walls for porches, woodpiles and fences.

Looks (from the historical record, simplified for Minecraft):
- Thracia/Dacia: houses on dry-stone plinths (murus dacicus: dressed andesite blocks), wattle-and-daub walls between
  timber posts, steep shingle roofs; granaries on stilts; the round andesite sanctuary of Sarmizegetusa with its
  "andesite sun"; vineyards (Thracian wine).
- Scythia: nomads – felt yurts (white/grey felt, red bands), covered wagons, horse corrals, a royal kurgan with
  stone stelae and horse skulls.
- Illyria: rough limestone houses with stone-slab roofs (Dalmatian style), outside stairs to the living floor,
  dry-stone garden walls, olive trees, fishing huts, a fortified chief's tower.
"""
import os, sys, math
sys.path.insert(0, os.path.dirname(__file__))
from voxel import Model, stairs, slab
import details as d

AIR = "minecraft:air"
GRASS = "minecraft:grass_block[snowy=false]"
PANE = "minecraft:glass_pane[east=false,north=false,south=false,waterlogged=false,west=false]"


def door(m, x, y, z, wood="spruce", facing="south", hinge="left"):
    m.set(x, y, z, f"minecraft:{wood}_door[facing={facing},half=lower,hinge={hinge},open=false,powered=false]")
    m.set(x, y + 1, z, f"minecraft:{wood}_door[facing={facing},half=upper,hinge={hinge},open=false,powered=false]")


def bed(m, x, y, z, colour, facing="north"):
    """Bed with the head at (x,z), foot one step opposite to `facing`."""
    dx, dz = d.STEP[d.OPP[facing]]
    m.set(x, y, z, f"minecraft:{colour}_bed[facing={facing},occupied=false,part=head]")
    m.set(x + dx, y, z + dz, f"minecraft:{colour}_bed[facing={facing},occupied=false,part=foot]")


def log(wood, axis="y", stripped=False):
    return f"minecraft:{'stripped_' if stripped else ''}{wood}_log[axis={axis}]"


def pot():
    return "minecraft:decorated_pot[cracked=false,facing=south,waterlogged=false]"


def barrel(face="up"):
    return f"minecraft:barrel[facing={face},open=false]"


def chest(facing="south"):
    return f"minecraft:chest[facing={facing},type=single,waterlogged=false]"


def campfire(lit=True):
    return f"minecraft:campfire[facing=north,lit={'true' if lit else 'false'},signal_fire=false,waterlogged=false]"


def roof(m, x0, z0, x1, z1, base_y, block, axis="x", overhang=1, gable=None, ridge=None):
    """Plain gable roof (stairs) with a ridge of `ridge` (full block or slab) along the top; gable ends filled."""
    if axis == "x":
        a0, a1, b0, b1 = z0 - overhang, z1 + overhang, x0 - overhang, x1 + overhang
    else:
        a0, a1, b0, b1 = x0 - overhang, x1 + overhang, z0 - overhang, z1 + overhang
    steps = (a1 - a0 + 1) // 2
    for i in range(steps):
        y = base_y + i
        for b in range(b0, b1 + 1):
            if axis == "x":
                m.set(b, y, a0 + i, stairs(block, "south")); m.set(b, y, a1 - i, stairs(block, "north"))
            else:
                m.set(a0 + i, y, b, stairs(block, "east")); m.set(a1 - i, y, b, stairs(block, "west"))
        if gable:
            for a in range(a0 + i + 1, a1 - i):
                if axis == "x" and z0 <= a <= z1:
                    m.set(x0, y, a, gable); m.set(x1, y, a, gable)
                if axis == "z" and x0 <= a <= x1:
                    m.set(a, y, z0, gable); m.set(a, y, z1, gable)
    top = base_y + steps
    if (a1 - a0 + 1) % 2 == 1:
        mid = a0 + steps
        for b in range(b0, b1 + 1):
            st = ridge or slab(block)
            if axis == "x":
                m.set(b, top, mid, st)
            else:
                m.set(mid, top, b, st)
    return top


def saved(m, off=None):
    return m, off or (m.sx // 2, 1, m.sz - 2)


# ======================================================================================== THRACIA / DACIA


def thracian_sanctuary():
    """Round sanctuary after Sarmizegetusa: outer ring of andesite posts, inner horseshoe of timber posts,
    the 'andesite sun' (a radial stone disc) beside it. Culture landmark."""
    S = 23
    m = Model(S, 8, S)
    c = S // 2
    for x in range(S):
        for z in range(S):
            r = math.hypot(x - c, z - c)
            if r <= 11:
                m.set(x, 0, z, "minecraft:grass_block[snowy=false]" if r > 9.6 else
                      ("minecraft:polished_andesite" if r > 8.6 else "minecraft:packed_mud"))
            # outer ring: andesite drum posts with gaps
            if 8.6 < r <= 9.6:
                ang = math.atan2(z - c, x - c)
                if int((ang + math.pi) / (2 * math.pi) * 40) % 2 == 0 and not (z > c and abs(x - c) <= 1):
                    m.set(x, 1, z, "minecraft:polished_andesite")
                    m.set(x, 2, z, d.wall_post("andesite"))
            # inner ring of timber posts
            if 5.5 < r <= 6.4:
                ang = math.atan2(z - c, x - c)
                k = int((ang + math.pi) / (2 * math.pi) * 28)
                if k % 2 == 0 and not (z > c and abs(x - c) <= 1):
                    for y in range(1, 4):
                        m.set(x, y, z, log("spruce", stripped=True) if k % 4 else log("dark_oak"))
    # centre: apse of posts around the altar
    for (dx, dz) in ((-2, -1), (2, -1), (-2, 1), (2, 1), (-1, -2), (1, -2), (0, -2)):
        for y in range(1, 3):
            m.set(c + dx, y, c + dz, log("dark_oak"))
    m.set(c, 1, c, "minecraft:chiseled_stone_bricks")
    m.set(c, 2, c, campfire())
    # path in from the south
    for z in range(c + 2, S):
        for dx in (-1, 0, 1):
            m.set(c + dx, 0, z, "minecraft:polished_andesite" if dx == 0 else "minecraft:andesite")
    # braziers at the entrance
    for dx in (-2, 2):
        m.set(c + dx, 1, c + 10, d.wall_post("andesite"))
        m.set(c + dx, 2, c + 10, campfire())
    return saved(m, (c, 1, S - 1))


def andesite_sun():
    """Plaza centre: the andesite sun – a disc with ten rays set in white limestone, raised rim, sockets with gifts, the fire in the middle."""
    S = 11
    m = Model(S, 6, S)
    c = S // 2
    PA, AN, LIME = "minecraft:polished_andesite", "minecraft:andesite", "natures_spirit:white_chalk"
    for x in range(S):
        for z in range(S):
            r = math.hypot(x - c, z - c)
            ang = math.atan2(z - c, x - c)
            ray = int((ang + math.pi) / (2 * math.pi) * 20 + 0.5) % 2 == 0
            if r <= 5.3:
                m.set(x, 0, z, PA if r > 4.4 or r < 1.5 else PA if ray else LIME)
            if 4.4 < r <= 5.3 and min(abs(x - c), abs(z - c)) > 1:        # rim, open on the four ways
                m.set(x, 1, z, slab("polished_andesite") if ray else "minecraft:andesite_stairs[facing=%s,half=bottom,shape=straight,waterlogged=false]" % (("west" if x > c else "east") if abs(x - c) > abs(z - c) else ("north" if z > c else "south")))
            if 0.5 < r < 1.5:
                m.set(x, 1, z, slab("polished_andesite"))
    m.set(c, 1, c, PA); m.set(c, 2, c, "minecraft:chiseled_stone_bricks"); m.set(c, 3, c, campfire())
    for dx, dz in ((-3, -3), (3, -3), (-3, 3), (3, 3)):                   # little pillars with gilded heads
        m.set(c + dx, 1, c + dz, PA); m.set(c + dx, 2, c + dz, LIME); m.set(c + dx, 3, c + dz, "rebuildrome:gilded_stone"); m.set(c + dx, 4, c + dz, "minecraft:candle[candles=3,lit=true,waterlogged=false]")
    return saved(m, (c, 1, S - 1))


# ======================================================================================== SCYTHIA


def yurt(m, cx, cz, R, felt="minecraft:white_wool", band="minecraft:red_wool", roof="minecraft:light_gray_wool",
         crown="spruce", door_face="south"):
    """Felt yurt of radius R: lattice wall (2 high) with a coloured band, conical felt roof up to an open crown
    (smoke hole) over the hearth, carpet floor. Returns the roof apex height."""
    for x in range(cx - R - 1, cx + R + 2):
        for z in range(cz - R - 1, cz + R + 2):
            r = math.hypot(x - cx, z - cz)
            if r <= R + 0.5:
                m.set(x, 0, z, "minecraft:coarse_dirt")
            if R - 0.5 < r <= R + 0.5:
                m.set(x, 1, z, felt); m.set(x, 2, z, band)
            elif r <= R - 0.5:
                m.set(x, 1, z, AIR); m.set(x, 2, z, AIR)
                m.set(x, 0, z, "minecraft:spruce_planks")
    # cone
    y, rr = 3, R + 0.5
    while rr > 1.2:
        for x in range(cx - R - 1, cx + R + 2):
            for z in range(cz - R - 1, cz + R + 2):
                r = math.hypot(x - cx, z - cz)
                if rr - 1.0 < r <= rr:
                    m.set(x, y, z, roof)
        y += 1
        rr -= 1.1 if R <= 4 else 1.0
    apex = y
    # crown ring (toono) of trapdoors around the smoke hole
    for (dx, dz, f) in ((0, -1, "north"), (0, 1, "south"), (-1, 0, "west"), (1, 0, "east")):
        m.set(cx + dx, apex - 1, cz + dz, d.trapdoor(crown, d.OPP[f], "bottom", False))
    # roof poles (uni) visible as fence ribs under the cone? keep: a central post-free hearth
    m.set(cx, 0, cz, "minecraft:stone")
    m.set(cx, 1, cz, campfire())
    # door + doorway frame
    dx, dz = d.STEP[door_face]
    ex, ez = cx + dx * R, cz + dz * R
    door(m, ex, 1, ez, "spruce", facing=door_face)
    m.set(ex, 3, ez, log("spruce", "x" if door_face in ("north", "south") else "z"))
    return apex


def scythian_kurgan():
    """Kurgan of a chieftain: mound with a kerb of slabs, a sealed door to the south, stone warriors and horse skulls round it, a stele and
    a horse-tail standard on the top."""
    import peoples_scythia as sc
    S = 21
    m = Model(S, 14, S)
    c = S // 2
    ST = ["minecraft:andesite", "minecraft:stone", "minecraft:cobblestone", "minecraft:andesite", "minecraft:polished_andesite"]
    for x in range(S):
        for z in range(S):
            r = math.hypot(x - c, z - c)
            m.set(x, 0, z, GRASS if r < 7 or (x * 7 + z * 3) % 6 else "minecraft:coarse_dirt")
            h = int(round(max(0.0, 6 * math.cos(min(r / 7.6, 1) * math.pi / 2)))) if r < 7.6 else 0
            for y in range(1, h + 1):
                m.set(x, y, z, GRASS if y == h else "minecraft:dirt")
            if 7.0 <= r < 8.0:
                m.set(x, 0, z, "minecraft:cobblestone"); m.set(x, 1, z, ST[(x * 3 + z) % 5]); m.set(x, 2, z, slab("andesite") if (x + z) % 3 else None)
            elif h and (x * 5 + z * 7) % 9 == 0:
                m.set(x, h + 1, z, "minecraft:" + ("short_grass", "poppy", "short_grass", "fern")[(x + z) % 4])
    for x in range(c - 2, c + 3):                                         # door of slabs, sealed
        for y in range(1, 5):
            k = abs(x - c)
            for z in (c + 6, c + 7):
                if y < 4 or k < 2:
                    m.set(x, y, z, "minecraft:polished_andesite" if k == 2 or y == 3 else "minecraft:chiseled_stone_bricks" if (k, y) == (0, 2) else "minecraft:stone_bricks" if y < 3 else "minecraft:andesite_slab[type=bottom,waterlogged=false]")
        m.set(x, 0, c + 8, "minecraft:polished_andesite"); m.set(x, 1, c + 8, None); m.set(x, 0, c + 9, "minecraft:dirt_path"); m.set(x, 0, c + 10, "minecraft:dirt_path")
    m.set(c, 1, c + 8, "minecraft:decorated_pot[cracked=false,facing=south,waterlogged=false]") if False else m.set(c, 1, c + 8, "minecraft:candle[candles=3,lit=true,waterlogged=false]")
    for i in range(12):
        a = (i + 0.5) * math.pi / 6
        x, z = c + int(round(9.3 * math.cos(a))), c + int(round(9.3 * math.sin(a)))
        if i % 3 == 1:
            sc.stele(m, x, z, 1, False)
        else:
            m.set(x, 1, z, "minecraft:dark_oak_fence[east=false,north=false,south=false,waterlogged=false,west=false]"); m.set(x, 2, z, "minecraft:dark_oak_fence[east=false,north=false,south=false,waterlogged=false,west=false]")
            m.set(x, 3, z, "minecraft:skeleton_skull[powered=false,rotation=%d]" % (int(round((math.degrees(a) - 90) / 22.5)) % 16))
    top = max(y for (x, y, z) in m.blocks if x == c and z == c and m.blocks[(x, y, z)] == GRASS)
    for x in (c - 1, c, c + 1):
        for z in (c - 1, c, c + 1):
            m.set(x, top, z, "minecraft:polished_andesite"); m.set(x, top + 1, z, None)
    sc.stele(m, c, c, top + 1, True)
    sc.standard(m, c - 2, c - 1, 5, y=next(y for y in range(12, 0, -1) if m.get(c - 2, y, c - 1) == GRASS) + 1)
    return saved(m, (c, 1, S - 1))


PIECES = {                                                             # everything else: peoples_dacia/_illyria/_scythia/_crafts.py
    "thracia/sanctuary": thracian_sanctuary,
    "thracia/andesite_sun": andesite_sun,
    "scythia/kurgan": scythian_kurgan,
}


def main():
    from gen_roma import trim
    out = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/blueprints/rebuildrome"))
    for rel, fn in PIECES.items():
        m, off = fn()
        import yards
        yards.dress(m, off, *rel.split("/"))
        trim(m)
        path = os.path.join(out, rel + ".blueprint")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        m.save(path, rel.split("/")[1] + ".blueprint", off)
        print("wrote", rel, f"{m.sx}x{m.sy}x{m.sz}")


if __name__ == "__main__":
    main()
