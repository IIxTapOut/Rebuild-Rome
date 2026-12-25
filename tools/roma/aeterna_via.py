"""What stands beside the broad streets of Rome (docs/systeme/rom.md, "Prachtstraßen"): umbrella pines, cypresses, statues, fountains, benches, fires, and the
small squares that fill the gaps between the houses. Written to blueprints/rebuildrome/rome/via.

    python3 tools/roma/aeterna_via.py [part of a name ...]

The road runs along x south of a piece (+z). Anchor = middle of the piece on the ground, y = 0 is the ground layer. Leaves whose green does not depend on the
biome: Rome is as green in a golden steppe as in a meadow.
"""
import math, os, sys
sys.path.insert(0, os.path.dirname(__file__))
from voxel import stairs, slab
import details as d
import ornament as o
from urbs import MC, MARBLE, QUARTZ, STONE, PORPHYRY, GRANITE, GOLD, WATER, STATUE, URN, put
from squares import NS, TRAV, TILES, CHIS, LEAVES, new, spot, bench, SIT, WET, VIEW, TALK, PLAY, toward, basin, mushroom
from aeterna import BRONZE, BRONZE2, OLD, OLD2, OLD3, GIALLO, DIORITE, CHISEL, mix, standing
from capital_graecia import capsule, egg

CYP, FIR, PINE = NS + "cypress_leaves" + LEAVES, NS + "fir_leaves" + LEAVES, NS + "wisteria_leaves" + LEAVES
BOX, BLOOM = MC + "azalea_leaves" + LEAVES, MC + "flowering_azalea_leaves" + LEAVES
LAWN = MC + "moss_block"
FLOWERS = ["red_tulip", "white_tulip", "allium", "oxeye_daisy", "cornflower", "pink_tulip", "azure_bluet"]


def pit(m, cx, cz, r=1):
    """Ground round a tree: a kerb of marble slabs' height would trip people, so it lies flush."""
    for x in range(cx - r, cx + r + 1):
        for z in range(cz - r, cz + r + 1):
            m.set(x, 0, z, LAWN if abs(x - cx) < r or abs(z - cz) < r or r == 0 else CHIS)


def pinus(h=9, r=3.4, lean=0, seed=0):
    """Umbrella pine: a bare trunk that forks high up, and a flat crown."""
    w = 9
    m = new(w, h + 5, w)
    c = 4
    pit(m, c, c)
    log = NS + "fir_log[axis=y]"
    for y in range(1, h):
        m.set(c + (lean if y > h // 2 else 0), y, c, log)
    t = c + lean
    for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):                       # the fork
        m.set(t + a, h - 1, c + b, NS + "fir_log[axis=" + ("x" if a else "z") + "]")
    for x in range(w):
        for z in range(w):
            q = math.hypot(x - t, z - c) + ((x * 7 + z * 11 + seed) % 5) * 0.09
            if q <= r:
                m.set(x, h, z, FIR if (x * 3 + z * 5 + seed) % 4 == 0 else PINE)
            if q <= r - 0.9:
                m.set(x, h + 1, z, PINE)
            if q <= r - 2.1:
                m.set(x, h + 2, z, PINE)
            if r - 1.2 < q <= r - 0.2 and (x + z + seed) % 3 == 0:
                put(m, x, h - 1, z, FIR)
    return m, (c, 1, c)


def cupressus(h=11, wide=True):
    """Cypress, slim as a flame."""
    m = new(3, h + 3, 3)
    pit(m, 1, 1)
    m.set(1, 1, 1, NS + "cypress_log[axis=y]")
    for y in range(2, h + 2):
        m.set(1, y, 1, CYP)
    for y in range(2, h - 2 if wide else h - 4):
        for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            m.set(1 + a, y, 1 + b, CYP)
    return m, (1, 1, 1)


def cupressus_parva():
    m, off = cupressus(8, False)
    return m, off


def pedestal(m, cx, cz, h=2, mat=QUARTZ, gilt=True):
    for x in range(cx - 1, cx + 2):
        for z in range(cz - 1, cz + 2):
            m.set(x, 0, z, GRANITE)
            if (x, z) != (cx, cz):
                m.set(x, 1, z, stairs("smooth_quartz", "south" if z < cz else "north" if z > cz else "east" if x < cx else "west") if x == cx or z == cz else slab("smooth_quartz"))
    m.fill(cx, 1, cz, cx, h + 1, cz, mat)
    for f, (dx, dz) in d.STEP.items():
        m.set(cx + dx, 2, cz + dz, o.panel("roundel", f, mat=GOLD if gilt else QUARTZ))
    return h + 2


def statua(kind):
    m = new(5, 14, 5)
    c = 2
    if kind < 2:                                                          # marble, as large as life
        y = pedestal(m, c, c, 2, [PORPHYRY, QUARTZ][kind])
        m.set(c, y, c, CHISEL); m.set(c, y + 1, c, STATUE.format("south"))
    elif kind == 2:                                                       # a bronze orator, larger than life
        y = pedestal(m, c, c, 2, PORPHYRY)
        m.fill(c - 1, y - 1, c - 1, c + 1, y - 1, c + 1, QUARTZ)
        standing(m, c, y, c, 0.62, BRONZE, mix(OLD, OLD2, OLD), 1, 1)
    else:                                                                 # the eagle of the legions on its pole
        y = pedestal(m, c, c, 1, PORPHYRY)
        for k in range(5):
            m.set(c, y + k, c, o.post("up", "plain" if k % 2 else "pinched", GOLD))
        for k in (1, 3):
            put(m, c, y + k, c + 1, o.panel("roundel", "south", mat=GOLD))
        m.set(c - 1, y + 4, c, MC + "red_wall_banner[facing=west]") if False else None
        m.set(c, y + 5, c, GOLD)
        for s in (-1, 1):
            m.set(c + s, y + 5, c, slab("quartz") if False else o.panel("slot", "south", mat=GOLD)); 
        m.set(c, y + 6, c, o.post("up", "pinched", GOLD))
    return m, (c, 1, c)


# ------------------------------------------------------------------ what a player leaves behind (docs/systeme/spuren.md)

def base(m, x0, z0, x1, z1, h=2, mat=PORPHYRY, kerb=0):
    """Block pedestal with smooth sides: the inscription stands on its front (+z), written by the game."""
    for x in range(x0 - kerb, x1 + kerb + 1):
        for z in range(z0 - kerb, z1 + kerb + 1):
            m.set(x, 0, z, GRANITE)
    m.fill(x0, 1, z0, x1, h, z1, mat)
    m.fill(x0, h + 1, z0, x1, h + 1, z1, QUARTZ)
    return h + 2


def tua_statua():
    """Pedestal alone: the man on it, with the player's own face, is put there by the game (TraceService.figure)."""
    m = new(5, 6, 5)
    base(m, 1, 1, 3, 3)
    return m, (2, 1, 2)


def tua_columna():
    """Victory column: gilded bands on the shaft, a small gilded figure on top."""
    m = new(5, 24, 5)
    y = base(m, 1, 1, 3, 3)
    m.set(2, y, 2, GOLD)
    for x, z, f in ((1, 2, "east"), (3, 2, "west"), (2, 1, "south"), (2, 3, "north")):
        m.set(x, y, z, stairs("smooth_quartz", f))
    o.shaft(m, 2, 2, y + 1, y + 10, GIALLO, GOLD, "blockpillar")
    for k in (3, 6):
        m.set(2, y + 1 + k, 2, GOLD)
    m.fill(1, y + 11, 1, 3, y + 11, 3, slab("smooth_quartz", "top")); m.set(2, y + 11, 2, QUARTZ)
    for f, (dx, dz) in d.STEP.items():
        put(m, 2 + dx, y + 10, 2 + dz, o.panel("roundel", f, mat=GOLD))
    m.set(2, y + 12, 2, GOLD)
    m.set(2, y + 13, 2, GOLD); m.set(2, y + 14, 2, MC + "gold_block")
    m.set(1, y + 13, 2, o.post("east", "pinched", GOLD)); m.set(3, y + 13, 2, o.post("west", "pinched", GOLD))
    m.set(2, y + 15, 2, MC + "lightning_rod[facing=up,powered=false,waterlogged=false]")
    return m, (2, 1, 2)


def tuus_fons():
    """A fountain with two bowls and gilded spouts; light in the water at night."""
    m = new(5, 9, 5)
    for x in range(5):
        for z in range(5):
            m.set(x, 0, z, GRANITE)
    basin(m, 2, 2, 2)
    for x, z in ((1, 1), (1, 3), (3, 1), (3, 3)):
        m.set(x, 0, z, MC + "sea_lantern")
    m.set(2, 1, 2, PORPHYRY); m.set(2, 2, 2, PORPHYRY); m.set(2, 3, 2, GOLD)
    for a, b, f in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
        m.set(2 + a, 3, 2 + b, stairs("smooth_quartz", f, "top"))
        m.set(2 + a, 2, 2 + b, MC + "light_blue_stained_glass_pane[east=false,north=false,south=false,waterlogged=false,west=false]")
        m.set(2 + a, 4, 2 + b, MC + "light_blue_stained_glass_pane[east=false,north=false,south=false,waterlogged=false,west=false]")
    m.set(2, 4, 2, QUARTZ); m.set(2, 5, 2, QUARTZ)
    for a, b, f in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
        m.set(2 + a, 5, 2 + b, o.panel("roundel", {"west": "east", "east": "west", "north": "south", "south": "north"}[f], mat=GOLD))
    m.set(2, 6, 2, GOLD); m.set(2, 7, 2, MC + "lightning_rod[facing=up,powered=false,waterlogged=false]")
    return m, (2, 1, 2)


def tuus_equus():
    """The player on horseback, all gilt, on a long pedestal; he rides along the road."""
    from aeterna import horse
    from walls import rotate_model
    t = new(5, 20, 11)
    y = base(t, 1, 1, 3, 9, kerb=1)
    horse(t, 2, y, 5, 1, GOLD, GOLD, MC + "raw_gold_block")
    m = rotate_model(t, 3)                                                # looks east; its long side is the front
    return m, (5, 1, 2)


def fons():
    """A round basin, water falling from a bowl; people fetch water here."""
    m = new(5, 7, 5)
    for x in range(5):
        for z in range(5):
            m.set(x, 0, z, GRANITE)
    basin(m, 2, 2, 2)
    # real water would run over so small a basin: the jets are glass
    for y in (1, 2, 3):
        m.set(2, y, 2, CHISEL if y == 1 else QUARTZ)
    for a, b, f in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
        m.set(2 + a, 3, 2 + b, stairs("smooth_quartz", f, "top"))
        m.set(2 + a, 2, 2 + b, MC + "light_blue_stained_glass_pane[east=false,north=false,south=false,waterlogged=false,west=false]")
    m.set(2, 4, 2, GOLD); m.set(2, 5, 2, MC + "lightning_rod[facing=up,powered=false,waterlogged=false]")
    return m, (2, 1, 2)


def candelabrum():
    """Fire on a tall stand of marble and gilded bronze."""
    m = new(3, 8, 3)
    for x in range(3):
        for z in range(3):
            m.set(x, 0, z, GRANITE if (x, z) != (1, 1) else QUARTZ)
    m.set(1, 1, 1, CHISEL)
    for a, b, f in ((1, 0, "west"), (-1, 0, "east"), (0, 1, "north"), (0, -1, "south")):
        m.set(1 + a, 1, 1 + b, stairs("smooth_quartz", f))
    o.shaft(m, 1, 1, 2, 4, PORPHYRY, GOLD, "blockypillar")
    m.set(1, 5, 1, GOLD); m.set(1, 6, 1, MC + "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    return m, (1, 1, 1)


def sedes():
    """Bench towards the road between two urns with flowers, a box hedge behind it."""
    m = new(5, 4, 3)
    for x in range(5):
        for z in range(3):
            m.set(x, 0, z, LAWN if z == 0 else TILES)
        m.set(x, 1, 0, BLOOM if x % 2 else BOX)
    bench(m, [(1, 1), (2, 1), (3, 1)], "south")
    for x in (0, 4):
        m.set(x, 1, 1, CHISEL); m.set(x, 2, 1, MC + "potted_flowering_azalea_bush")
    return m, (2, 1, 1)


def pulvinus():
    """Flower bed behind a low hedge."""
    m = new(7, 3, 3)
    for x in range(7):
        for z in range(3):
            edge = x in (0, 6) or z in (0, 2)
            m.set(x, 0, z, LAWN)
            m.set(x, 1, z, BOX if (x, z) in ((0, 0), (0, 2), (6, 0), (6, 2)) else None if edge else MC + FLOWERS[x % 7])
    return m, (3, 1, 1)


PIECES = {
    "via/pinus1": lambda: pinus(9, 3.5, 0, 0), "via/pinus2": lambda: pinus(10, 3.8, 0, 3), "via/pinus3": lambda: pinus(8, 3.3, 1, 7),
    "via/cupressus1": lambda: cupressus(11), "via/cupressus2": lambda: cupressus(9), "via/cupressus_parva": cupressus_parva,
    "via/statua1": lambda: statua(0), "via/statua2": lambda: statua(2), "via/statua3": lambda: statua(1), "via/statua4": lambda: statua(3),
    "via/tua_statua": tua_statua, "via/tua_columna": tua_columna, "via/tuus_fons": tuus_fons, "via/tuus_equus": tuus_equus,
    "via/fons": fons, "via/candelabrum": candelabrum, "via/sedes": sedes, "via/pulvinus": pulvinus,
}

if __name__ == "__main__":
    from gen_roma import trim
    out = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/blueprints/rebuildrome/rome"))
    for rel, fn in PIECES.items():
        if sys.argv[1:] and not any(q in rel for q in sys.argv[1:]):
            continue
        m, off = fn()
        trim(m)
        path = os.path.join(out, rel + ".blueprint")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        m.save(path, rel + ".blueprint", off)
        print("wrote", rel, f"{m.sx}x{m.sy}x{m.sz}, {len(m.blocks)} blocks, {len(getattr(m, 'spots', []))} spots")
