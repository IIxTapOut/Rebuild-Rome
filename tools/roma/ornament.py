"""Ornament for the Roma buildings with blocks of the pack's own mods: roof tiles, columns with base and capital, reliefs
and coffers (Domum Ornamentum, part of MineColonies), statues, urns, garlands (Supplementaries).

details.column, details.gable_roof, details.hip_roof … draw with these, so every Roman building has them.
"""
from voxel import AIR
import details as d

DO, SU, MC = "domum_ornamentum:", "supplementaries:", "minecraft:"
TILE, TILE2 = MC + "terracotta", MC + "orange_terracotta"
MARBLE, GOLD = MC + "quartz_block", "rebuildrome:gilded_stone"


def shingle(facing, half="bottom", shape="straight", clay=TILE, support=MC + "spruce_planks", kind="shingle"):
    """kind: shingle (45°), shingle_flat_lower / shingle_flat (lower and upper half of a 1:2 slope – the Roman pitch)."""
    return (f"{DO}{kind}[facing={facing},half={half},shape={shape},waterlogged=false]"
            f"{{{MC}block/clay={clay};{MC}block/oak_planks={support}}}")


def ridge(facing="north", shape="two_way", clay=TILE, support=MC + "spruce_planks"):
    """Ridge tile, runs along the axis of `facing`."""
    return f"{DO}shingle_slab[facing={facing},shape={shape},waterlogged=false]{{{MC}block/dark_oak_planks={support};{MC}block/oak_planks={clay}}}"


def pillar(part="full_pillar", mat=MARBLE, kind="blockpillar"):
    """kind: blockpillar (round), blockypillar (octagonal), squarepillar."""
    return f"{DO}{kind}[column={part}]{{{MC}block/oak_planks={mat}}}"


def shaft(m, x, z, y0, y1, mat=MARBLE, trim=None, kind="blockpillar"):
    """Column from y0 to y1 inclusive; `trim` = other material for base and capital."""
    if kind == "squarepillar":                                         # pilaster in a wall: full blocks, or one could see through beside it
        for y in range(y0, y1 + 1):
            m.set(x, y, z, MC + "chiseled_quartz_block" if y in (y0, y1) else MC + "quartz_pillar[axis=y]")
        return
    if y0 == y1:
        m.set(x, y0, z, pillar("full_pillar", mat, kind)); return
    m.set(x, y0, z, pillar("pillar_base", trim or mat, kind))
    for y in range(y0 + 1, y1):
        m.set(x, y, z, pillar("pillar_column", mat, kind))
    m.set(x, y1, z, pillar("pillar_capital", trim or mat, kind))


def panel(typ, facing, half="top", open_=True, mat=MARBLE):
    """Thin plate: open = standing against the wall behind it, closed = lying (coffered ceiling)."""
    return (f"{DO}panel[facing={facing},half={half},open={'true' if open_ else 'false'},type={typ},waterlogged=false]"
            f"{{{MC}block/oak_planks={mat}}}")


def post(facing="up", typ="turned", mat=MARBLE):
    return f"{DO}post[conditional=true,facing={facing},type={typ},waterlogged=false]{{{MC}block/oak_planks={mat}}}"


# ---------------------------------------------------------------- roofs (1 up on 2 out)

OUTER = {("north", "west"): ("south", "outer_left"), ("north", "east"): ("south", "outer_right"),
         ("south", "west"): ("north", "outer_right"), ("south", "east"): ("north", "outer_left")}      # two lower sides
INNER = {("north", "west"): ("north", "inner_left"), ("north", "east"): ("north", "inner_right"),
         ("south", "west"): ("south", "inner_right"), ("south", "east"): ("south", "inner_left")}      # two higher sides


def tiles(m, cells, base_y, clay=TILE, rake=None, only_free=False, ghosts=None, flush=False):
    """Lays a roof over `cells` = {(x, z): distance from the eaves}. `rake(x, z)` true = marble edge instead of tiles;
    `ghosts` = further cells that count as neighbours but are not laid (roof runs on into a wall or another roof);
    `flush` = the ridge lies level with the last tiles instead of standing half a block above them.
    Returns the highest y."""
    near = {**(ghosts or {}), **cells}
    top = base_y
    for (x, z), dd in cells.items():
        y = base_y + dd // 2
        if only_free and m.get(x, y, z) != AIR:
            continue
        top = max(top, y)
        low = dd % 2 == 0
        kind = "shingle_flat_lower" if low else "shingle_flat"
        nb = {f: near.get((x + dx, z + dz)) for f, (dx, dz) in d.STEP.items()}
        higher = [f for f in ("north", "south", "west", "east") if nb[f] is not None and nb[f] > dd]
        lower = [f for f in ("north", "south", "west", "east") if (nb[f] if nb[f] is not None else -1) < dd]
        if rake and rake(x, z):
            m.set(x, y, z, f"{MC}smooth_quartz_slab[type={'bottom' if low else 'top'},waterlogged=false]")
            continue
        if len(higher) >= 2 and (higher[0], higher[1]) in INNER:
            f, shape = INNER[(higher[0], higher[1])]
            m.set(x, y, z, shingle(f, "bottom", shape, clay, kind=kind))
        elif higher:
            m.set(x, y, z, shingle(higher[0], "bottom", "straight", clay, kind=kind))
        elif len(lower) == 2 and (lower[0], lower[1]) in OUTER:
            f, shape = OUTER[(lower[0], lower[1])]
            m.set(x, y, z, shingle(f, "bottom", shape, clay, kind=kind))
        elif len(lower) == 1:
            m.set(x, y, z, shingle(d.OPP[lower[0]], "bottom", "straight", clay, kind=kind))
        else:                                                          # ridge, ridge end or apex
            run = "north" if "west" in lower and "east" in lower else "east"
            if low or flush:
                m.set(x, y, z, ridge(run, "four_way" if len(lower) == 4 else "two_way", clay))
            else:
                m.set(x, y, z, clay); m.set(x, y + 1, z, ridge(run, "four_way" if len(lower) == 4 else "two_way", clay)); top = max(top, y + 1)
    return top


def gable(m, x0, z0, x1, z1, base_y, axis="x", overhang=1, fill=None, clay=TILE, marble=False, over_ends=None):
    """Gable roof over the walls; `fill` closes the ends, `marble` = raking cornice of quartz at the ends."""
    e = overhang if over_ends is None else over_ends
    a0, a1 = (z0 - overhang, z1 + overhang) if axis == "x" else (x0 - overhang, x1 + overhang)
    b0, b1 = (x0 - e, x1 + e) if axis == "x" else (z0 - e, z1 + e)
    cells = {}
    for a in range(a0, a1 + 1):
        for b in range(b0, b1 + 1):
            cells[(b, a) if axis == "x" else (a, b)] = min(a - a0, a1 - a)
    if fill:
        for a in range(a0 + overhang, a1 - overhang + 1):
            for b in ((x0, x1) if axis == "x" else (z0, z1)):
                p = (b, a) if axis == "x" else (a, b)
                for y in range(base_y, base_y + cells[p] // 2):
                    m.set(p[0], y, p[1], fill)

    def edge(x, z):
        return marble and (x if axis == "x" else z) in (b0, b1)

    ghosts = {}                                                        # the roof goes on beyond its ends, so they are not taken for eaves
    for a in range(a0, a1 + 1):
        for b in (b0 - 1, b1 + 1):
            ghosts[(b, a) if axis == "x" else (a, b)] = min(a - a0, a1 - a)
    return tiles(m, cells, base_y, clay, edge, ghosts=ghosts)


def hipped(m, x0, z0, x1, z1, base_y, overhang=1, holes=(), clay=TILE, solid=None):
    """Hipped roof with openings it slopes into. `solid` fills the loft (only sensible above ceilings)."""
    X0, Z0, X1, Z1 = x0 - overhang, z0 - overhang, x1 + overhang, z1 + overhang
    cells = {}
    for x in range(X0, X1 + 1):
        for z in range(Z0, Z1 + 1):
            if any(h[0] <= x <= h[2] and h[1] <= z <= h[3] for h in holes):
                continue
            dd = min(x - X0, X1 - x, z - Z0, Z1 - z)
            for h in holes:
                dd = min(dd, max(h[0] - x, x - h[2], h[1] - z, z - h[3]) - 1)
            cells[(x, z)] = dd
            if solid and dd >= 2:
                for y in range(base_y, base_y + dd // 2):
                    m.set(x, y, z, solid)
    return tiles(m, cells, base_y, clay)


def shed(m, x0, z0, x1, z1, base_y, up, clay=TILE, overhang=0):
    """Lean-to roof rising towards `up`."""
    cells = {}
    dx, dz = d.STEP[up]
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            cells[(x, z)] = {"north": z1 - z, "south": z - z0, "west": x1 - x, "east": x - x0}[up]
    for (x, z), dd in cells.items():
        m.set(x, base_y + dd // 2, z, shingle(up, "bottom", "straight", clay, kind="shingle_flat_lower" if dd % 2 == 0 else "shingle_flat"))
    return base_y + max(cells.values()) // 2


def sample():
    """Every piece once, to look at in the gallery (dev only)."""
    from voxel import Model
    m = Model(34, 8, 24)
    m.fill(0, 0, 0, 33, 0, 23, MC + "grass_block[snowy=false]")
    x = 1
    for sh in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
        for f in ("north", "east"):
            m.set(x, 1, 21, shingle(f, "bottom", sh)); x += 2
    x = 1
    for sh in ("top", "one_way", "two_way", "three_way", "four_way", "curved"):
        for f in ("north", "east"):
            m.set(x, 1, 18, ridge(f, sh)); x += 2
    x = 1
    for mat in (MARBLE, MC + "polished_granite", MC + "calcite", GOLD, MC + "polished_andesite"):
        for kind in ("blockpillar", "blockypillar", "squarepillar"):
            shaft(m, x, 14, 1, 5, mat, kind=kind); x += 2
    x = 1
    for typ in ("boss", "coffer", "full", "moulding", "port_manteau", "porthole", "roundel", "slot", "waffle", "vertically_striped", "horizontally_striped",
                "vertical_bars", "horizontal_bars", "horizontally_squiggly_striped", "vertically_squiggly_striped"):
        m.set(x, 1, 10, MC + "red_terracotta"); m.set(x, 2, 10, MC + "red_terracotta"); m.set(x, 2, 11, panel(typ, "south")); m.set(x, 1, 11, panel(typ, "south", mat=GOLD)); x += 2
    x = 1
    for typ in ("double", "heavy", "pinched", "plain", "quad", "turned"):
        m.set(x, 1, 7, post("up", typ)); m.set(x + 1, 1, 7, post("south", typ)); x += 3
    x = 1
    for b in (SU + "statue[facing=south,waterlogged=false]", SU + "pedestal[down=false,up=false,waterlogged=false]", SU + "urn[treasure=false,waterlogged=false]", SU + "checker_block",
              SU + "planter[extended=false,waterlogged=false]", SU + "fire_pit", SU + "stone_tile", SU + "stone_lamp", SU + "gold_bars", SU + "fine_wood", SU + "globe",
              SU + "flower_box[facing=south,face=floor]", SU + "candle_holder_white[candles=4,face=floor,facing=south,lit=true,waterlogged=false]", SU + "goblet"):
        m.set(x, 1, 4, b); x += 2
    return m


if __name__ == "__main__":
    import os
    out = os.path.join(os.path.dirname(__file__), "..", "..", "build/resources/main/blueprints/rebuildrome/dev")
    os.makedirs(out, exist_ok=True)
    sample().save(os.path.join(out, "ornament.blueprint"), "ornament.blueprint", (17, 1, 23))
