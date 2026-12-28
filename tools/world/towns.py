"""The cities of the drawn world "Mare Nostrum", laid out by hand one by one (docs/projekte/mare-nostrum.md): capitals and lesser towns.

    python3 tools/world/towns.py        writes city_plan/<id>.json, capital/<id>.json and src/test/resources/town_sizes.txt

A plan has four quarters round the crossing of the main streets, north up: nw (its first building is the market), ne, sw, se. Every line is a strip,
the first one lies along the main street that runs east and west, the next ones behind it. Blocks are separated by "|" (three blocks of street) or
"||" (a broad street with trees), counted from the crossing outwards. In a block, what stands before "/" looks at the main street, what
stands after it at the street behind. "name*3" = three of them side by side. In a deep block "; a b ; c" goes on with what looks at the street on the
side of the crossing and at the one on the far side.
"""
import glob
import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
sys.path.insert(0, os.path.join(ROOT, "tools", "roma"))
from check_holes import read

BP = os.path.join(ROOT, "src/main/resources/blueprints/rebuildrome")
DATA = os.path.join(ROOT, "src/main/resources/data/rebuildrome/rebuildrome")
BROAD = 11

FOLDER = dict(roman="roma", greek="greece", carthaginian="carthage", egyptian="egypt", gallic="gallia", germanic="germania", illyrian="illyria", thracian="thracia", scythian="scythia")
SIDES = [("south", "north", "east", "west"), ("south", "north", "west", "east"), ("north", "south", "east", "west"), ("north", "south", "west", "east")]    # where the rows of a quarter look: front, back, towards the crossing, away from it

_size = {}


def files(folder, path):
    f = os.path.join(BP, folder, path)
    return [f + ".blueprint"] if os.path.exists(f + ".blueprint") else sorted(glob.glob(f + "[1-5].blueprint"))


def size(folder, path):
    """{x, z, column of the door} over all levels, as BuildingShape measures it."""
    if (folder, path) not in _size:
        x0 = z0 = 999
        x1 = z1 = -999
        q = files(folder, path)
        assert q, (folder, path)
        for f in q:
            t = read(f)
            o = t["optional_data"]["structurize"]["primary_offset"]
            x0, z0, x1, z1 = min(x0, -int(o["x"])), min(z0, -int(o["z"])), max(x1, int(t["size_x"]) - 1 - int(o["x"])), max(z1, int(t["size_z"]) - 1 - int(o["z"]))
        _size[folder, path] = x1 - x0 + 1, z1 - z0 + 1, -x0
    return _size[folder, path]


SHORT = {                                                                 # short names in the plans below
    "roman": dict(forum="civic/forum", basilica="civic/basilica", temple="religion/temple", macellum="civic/macellum", mercatus="civic/mercatus", thermae="civic/thermae", moneta="civic/moneta", theatre="entertainment/theatrum",
                  arena="entertainment/amphitheatrum", domus="civil/domus", insula="civil/insula", casa="officina/casa", casab="officina/casa_b", baker="officina/pistor", smith="officina/faber", mason="officina/marmorarius",
                  joiner="officina/materiarius", bar="officina/thermopolium", inn="officina/caupona", school="town/schola", library="town/bibliotheca", hospital="town/valetudinarium", castra="town/castra", curia="town/curia",
                  store="industry/horreum", campus="military/campus", kiln="industry/figlina", villa="civil/villa_rustica", farm="town/fundus", pasture="town/pascua", quay="harbour/horrea_portus", palace="civic/palatium",
                  lacus="horti/lacus", garden="horti/hortulus", roses="horti/rosarium", exedra="horti/exedra", shrine="horti/compitum", fountain="horti/area_fontis", park="horti/viridarium", nymphaeum="horti/nymphaeum",
                  herbs="horti/forum_holitorium", obelisk="horti/area_obelisci"),
    "greek": dict(agora="capital/agora", palace="capital/anaktoron", great="capital/temple", stoa="capital/stoa", theatre="capital/theatre", gym="capital/gymnasion", sheds="capital/neoria", grove="capital/alsos", altar="capital/altar",
                  krene="capital/krene", exedra="capital/exedra", herm="capital/herm", olive="capital/olive", olives="olive_garden", vines="vineyard", herbs="herb_garden", well="well_yard", hall="townhall", acropolis="wonder/acropolis"),
    "carthaginian": dict(agora="capital/agora", palace="capital/suffet_palace", great="capital/eshmun_temple", market="capital/market", barracks="capital/barracks", park="capital/gardens", melqart="capital/melqart", cistern="capital/cistern",
                         stele="capital/stele", oven="capital/oven", bench="capital/bench", palms="palm_garden", baal="baal_temple", well="tanit_well", elephants="elephant_stable"),
    "egyptian": dict(agora="capital/agora", palace="capital/great_palace", great="capital/ptah_temple", bazaar="capital/bazaar", life="capital/house_of_life", barracks="capital/barracks", dockyard="capital/dockyard", lake="capital/lake",
                     court="capital/garden_court", obelisk="capital/obelisk", well="capital/well", statue="capital/statue", oven="capital/oven", shrine="capital/shrine", pylon="pylon_temple", garden="shaduf_garden", papyrus="papyrus_maker", great_obelisk="square_obelisk"),
    "gallic": dict(agora="capital/agora", palace="capital/royal_hall", great="great_sanctuary", market="capital/market", druids="capital/druids", warriors="capital/warriors", hall="chief_hall", orchard="capital/orchard", apples="apple_orchard",
                   menhir="capital/menhir", fire="capital/fire", well="capital/well", carved="capital/carved", stacks="capital/stacks", oak="assembly_oak", pigs="pig_yard"),
    "germanic": dict(agora="capital/agora", palace="capital/kings_hall", great="great_grove", traders="capital/traders", retinue="capital/retinue", hall="mead_hall", paddock="capital/paddock", stone="capital/picture_stone", fire="capital/fire",
                     spring="capital/spring", post="capital/post", hives="capital/hives", thing="thing_place", cattle="cattle_pen", flax="flax_field"),
    "illyrian": dict(agora="capital/agora", palace="capital/castle", great="royal_tombs", market="capital/market", ships="capital/ship_shed", shields="capital/shield_house", hall="chief_tower", olives="capital/olives", grove="olive_grove",
                     serpent="capital/serpent_stone", cistern="capital/cistern", beacon="capital/beacon", bench="capital/bench", boat="capital/boat"),
    "thracian": dict(agora="capital/agora", palace="capital/kings_house", great="great_sanctuary", market="capital/market", falx="capital/falx_hall", hall="chief_hall", vines="capital/vines", vineyard="vineyard", sun="capital/sun_stone",
                     fire="capital/fire", basin="capital/basin", dragon="capital/dragon", pillars="capital/pillars", disc="andesite_sun"),
    "scythian": dict(agora="capital/agora", palace="capital/royal_court", great="capital/sword_mound", market="capital/olbia_market", riders="capital/riders", hall="royal_yurt", pasture="capital/pasture", warrior="capital/warrior", fire="capital/fire",
                     well="capital/well", standards="capital/standards", wagon="capital/wagon", wagons="wagon", stones="stone_warriors", altar="sword_altar"),
}
# small places that are laid out together with the streets
LAID = {"horti/lacus", "horti/hortulus", "horti/rosarium", "horti/exedra", "horti/compitum", "horti/area_fontis", "horti/viridarium", "horti/nymphaeum", "horti/forum_holitorium", "horti/area_obelisci",
        "capital/alsos", "capital/altar", "capital/krene", "capital/exedra", "capital/herm", "capital/olive", "olive_garden", "vineyard", "herb_garden", "well_yard",
        "capital/gardens", "capital/melqart", "capital/cistern", "capital/stele", "capital/oven", "capital/bench", "palm_garden", "tanit_well",
        "capital/lake", "capital/garden_court", "capital/obelisk", "capital/well", "capital/statue", "capital/shrine", "shaduf_garden", "square_obelisk",
        "capital/orchard", "apple_orchard", "capital/menhir", "capital/fire", "capital/carved", "capital/stacks", "assembly_oak",
        "capital/paddock", "capital/picture_stone", "capital/spring", "capital/post", "capital/hives", "thing_place", "flax_field", "cattle_pen", "pig_yard",
        "capital/olives", "olive_grove", "capital/serpent_stone", "capital/beacon", "capital/boat",
        "capital/vines", "orchard", "capital/sun_stone", "capital/basin", "capital/dragon", "capital/pillars", "andesite_sun",
        "capital/pasture", "capital/warrior", "capital/standards", "capital/wagon", "stone_warriors", "corral"}
CAPITALS = {"athenai", "karthago", "memphis", "bibracte", "marobudum", "skodra", "sarmizegetusa", "gelonos"}             # capital/<culture>.json names them as "drawn"
HARBOUR = {"path": "rebuildrome/greece/wonder/harbour", "dx": 0, "dz": 21}
PORTUS = {"name": "rebuildrome.wonder.portus", "reach": 66, "height": 46, "mouth": 57, "pieces": [{"path": "rebuildrome/roma/wonder/portus"}]}
ALEXANDRIA = {"name": "rebuildrome.wonder.alexandria", "reach": 66, "height": 72, "mouth": 57, "pieces": [{"path": "rebuildrome/egypt/wonder/alexandria"}]}
SYRACUSE = {"name": "rebuildrome.wonder.syracuse", "reach": 66, "height": 42, "mouth": 55,
            "pieces": [{"path": "rebuildrome/greece/wonder/syracuse", "dx": 0, "dz": 21}, {"path": "rebuildrome/greece/capital/neoria", "dx": 0, "dz": -41, "level": True}]}
PIRAEUS = {"name": "rebuildrome.wonder.piraeus", "reach": 66, "height": 24, "mouth": 55, "pieces": [HARBOUR]}
ACROPOLIS = {"name": "rebuildrome.wonder.acropolis", "reach": 66, "height": 52, "pieces": [{"path": "rebuildrome/greece/wonder/acropolis"}]}    # stands within the walls
COLOSSUS = {"name": "rebuildrome.wonder.rhodes", "reach": 66, "height": 90, "mouth": 55,
            "pieces": [HARBOUR, {"path": "rebuildrome/greece/wonder/colossus", "dx": 0, "dz": -39, "level": True}]}


# Where the wonders of the drawn world stand, each found on the finished land and then laid down: x, z, quarter turns (south first), half the side of its land.
# Harbours look out on the open sea (HarboursTest).
SITES = {"karthago": (-466, 2071, 3, 88), "peiraieus": (3680, 1864, 3, 66), "rhodos": (4304, 2518, 1, 66), "memphis": (4791, 4147, 0, 92), "bibracte": (-2288, -2029, 0, 90), "marobudum": (291, -2856, 0, 60),
         "skodra": (2262, 172, 0, 62), "sarmizegetusa": (3505, -926, 0, 66), "gelonos": (5675, -2748, 0, 68),
         "ostia": (-437, 289, 1, 66), "alexandreia": (4912, 3550, 2, 66), "syrakusai": (971, 1900, 3, 66)}


class Town:
    """One city: people, radius, its four quarters, and what stands wherever there is room: {name: number}."""

    def __init__(self, id_, name, culture, radius, nw, ne, sw, se, houses, gardens, outside=None, along=0, across=0, style=None, rich=False, walls=True, wonder=None):
        self.__dict__.update(id=id_, name=name, culture=culture, radius=radius, houses=houses, gardens=gardens, outside=outside or {}, along=along, across=across, style=style, rich=rich, walls=walls, wonder=wonder)
        self.quarters = [[l.strip() for l in q.strip().split("\n") if l.strip()] for q in (nw, ne, sw, se)]
        self.folder = FOLDER[culture]
        self.used = {}

    def path(self, name):
        return SHORT[self.culture].get(name, name)

    def row(self, text, side, count=True):
        """Buildings side by side: [(path, side, from, depth)], length."""
        out, at, gap = [], 1, 2
        for w in text.split():
            m = re.fullmatch(r"([\w/]+?)(?:\*(\d+))?", w)
            if w.startswith("+"):                                         # +5 = five blocks more
                at += int(w[1:])
                continue
            for _ in range(int(m[2] or 1)):
                p = self.path(m[1])
                x, z, _d = size(self.folder, p)
                out.append((p, side, at, z))
                at += x + gap
                self.used[p] = self.used.get(p, 0) + 1
        return out, at - gap + 1

    def core(self):
        quarters = []
        for q, lines in enumerate(self.quarters):
            strips, v = [], 0
            for l in lines:
                parts = re.split(r"(\|\|?)", l)
                blocks, deep = [], 0
                for i in range(0, len(parts), 2):
                    rows, inner, outer = (parts[i].split(";") + ["", ""])[:3]
                    front, _, back = rows.partition("/")
                    a, la = self.row(front, SIDES[q][0])
                    b, lb = self.row(back, SIDES[q][1])
                    beside = self.row(inner, SIDES[q][2])[0], self.row(outer, SIDES[q][3])[0]
                    blocks.append((a, b, max(la, lb), BROAD if i + 1 < len(parts) and parts[i + 1] == "||" else 3, beside))
                    deep = max(deep, max((x[3] for x in a), default=0) + max((x[3] for x in b), default=0) + (3 if a and b else 2))
                js, u = [], 0
                for a, b, length, street, beside in blocks:
                    lots = []
                    for r in (a, b):
                        end = r[-1][2] + size(self.folder, r[-1][0])[0] if r else 0
                        shift = (length - 1 - end) // 2 if r else 0          # a shorter row stands in the middle
                        lots += [{"id": f"{self.id}:{p}", "side": s, "at": at + max(0, shift)} for p, s, at, _ in r]
                    first = 1 + max((x[3] for x in a), default=0)          # between the rows
                    room = deep - first - 1 - max((x[3] for x in b), default=0)
                    for r in beside:
                        if r:
                            end = r[-1][2] + size(self.folder, r[-1][0])[0]
                            assert end <= room, (self.id, l, end, room)
                            lots += [{"id": f"{self.id}:{p}", "side": s, "at": first + (room - end) // 2 + at} for p, s, at, _ in r]
                    js.append({"length": length, "lots": lots, **({"street": street} if street != 3 else {})})
                    u += length + street
                strips.append({"depth": deep, "blocks": js})
                v += deep + 3
                self.far = max(getattr(self, "far", 0), u + self.across, v + self.along)
            quarters.append(strips)
        self.radius = max(self.radius, self.far + 4)                          # the main streets have to get out through the wall
        return {"radius": self.radius, "along": self.along, "across": self.across, "quarters": quarters}

    def plan(self):
        core = self.core()
        market = core["quarters"][0][0]["blocks"][0]["lots"][0]["id"].split(":", 1)[1]
        count = dict(self.used)
        near = {}
        for group, far in ((self.houses, 45), (self.gardens, 20)):
            for k, n in group.items():
                p = self.path(k)
                count[p] = count.get(p, 0) + n
                near.setdefault(p, far)
        b = []

        def entry(p, n, site, **more):
            d = {"pack": self.id, "path": p, "site": site, "tiers": [1] * n, "near": near.get(p, 60), "entrance": "south", **more}
            if os.path.exists(os.path.join(BP, self.folder, p + ".blueprint")):
                d["leveled"] = False
            if p in LAID and site != "outside":
                d["laid"] = True
            b.append(d)
        entry(market, 1, "forum")
        for p, n in count.items():
            if p != market:
                x, z, _ = size(self.folder, p)
                entry(p, n, "filler" if p in LAID and max(x, z) <= 13 else "town", **({"spread": 2} if n > 5 else {}))
        for k, n in self.outside.items():
            entry(self.path(k), n, {"quay": "shore"}.get(k, "outside"))
        d = {"people": self.id, "packs": {self.id: {"name": self.name, "path": "rebuildrome/" + self.folder}}, "style": self.style or self.culture, "buildings": b, "core": core}
        if self.rich:
            d["rich"] = True
        return d


from town_plans import TOWNS                                              # noqa: E402  (the plans themselves)


def write(path, d):
    with open(path, "w") as f:
        json.dump(d, f, indent=1, ensure_ascii=False)
        f.write("\n")


if __name__ == "__main__":
    only = sys.argv[1:]
    lines = []
    for t in TOWNS(Town, ACROPOLIS, PIRAEUS, COLOSSUS, PORTUS, ALEXANDRIA, SYRACUSE):
        d = t.plan()
        lines += [f"{t.id}:{x['path']} {' '.join(map(str, size(t.folder, x['path'])))}" for x in d["buildings"]]
        if only and t.id not in only:
            continue
        write(f"{DATA}/city_plan/{t.id}.json", d)
        cap = f"{DATA}/capital/{t.culture}.json"
        if t.id not in CAPITALS:
            c = {"name": t.name, "culture": t.culture, "town": True, "radius": t.radius, "map_color": json.load(open(cap))["map_color"]}
            c["people"] = t.id
            if not t.walls:
                c["walls"] = False
            if t.wonder:
                c["wonder"] = t.wonder
            write(f"{DATA}/capital/{t.id}.json", c)
        else:
            c = json.load(open(cap))
            c["drawn"] = {"plan": t.id, **({"name": t.name} if t.name != c["name"] else {}), **({"wonder": t.wonder} if t.wonder else {})}
            write(cap, c)
        print(f"{t.name:18s} radius {t.radius}, {sum(len(x['tiers']) for x in d['buildings'])} buildings")
    places = json.load(open(f"{DATA}/mare/places.json", encoding="utf-8"))
    places["wonders"] = [dict(town=k, x=x, z=z, turns=t, reach=r) for k, (x, z, t, r) in SITES.items()]
    write(f"{DATA}/mare/places.json", places)
    with open(os.path.join(ROOT, "src/test/resources/town_sizes.txt"), "w") as f:
        f.write("\n".join(lines) + "\n")
