"""The plan of Rome: data/…/city_plan/rome.json (docs/systeme/rom.md). The great buildings lie as they did in the real city, north is up:

              Campus Martius                      Esquiline
     mausoleum  pantheon  forum of Trajan | baths        gardens
                       curia   b. aemilia | Subura
     Capitol          FORUM               | new basilica  Venus and Roma  school
     ───────────────────────── Via Sacra ─┼──────────────────────────────────── east gate
     Saturn  b. julia  Castor  Vesta      | your house    COLOSSEUM
              cattle market               | palace
                                          | CIRCUS MAXIMUS

    python3 tools/roma/rome_plan.py
"""
import json, os, sys
sys.path.insert(0, os.path.dirname(__file__))
from check_holes import read

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
BP = os.path.join(ROOT, "src/main/resources/blueprints/rebuildrome")
R = "rome:"


def lot(id_, side, at=None):
    d = {"id": id_, "side": side}
    if at is not None:
        d["at"] = at
    return d


def block(length, *lots, street=None):
    return {"length": length, "lots": list(lots), **({"street": street} if street else {})}


CORE = {
    "radius": 200, "along": 5, "across": 3,                               # promenades beside the main streets, east-west and north-south
    "quarters": [
        [   # north-west: forum and Capitol, Curia, Field of Mars
            {"depth": 51, "blocks": [block(81, lot(R + "forum/forum_romanum", "south"), street=13), block(64, lot(R + "forum/capitolium", "east"))]},
            {"depth": 43, "blocks": [block(59, lot(R + "forum/basilica_aemilia", "south")), block(31, lot(R + "forum/curia", "south"))]},
            {"depth": 76, "blocks": [block(59, lot(R + "campus/forum_traiani", "south")), block(51, lot(R + "campus/pantheum", "south")), block(57, lot(R + "campus/mausoleum_augusti", "south"))]},
        ],
        [   # north-east: along the Via Sacra, Subura, Esquiline
            {"depth": 53, "blocks": [block(73, lot(R + "campus/basilica_nova", "south")), block(49, lot(R + "campus/aedes_veneris_et_romae", "south")), block(47, lot(R + "ludi/ludus_magnus", "south"))]},
            {"depth": 38, "blocks": []},
            {"depth": 76, "blocks": [block(97, lot(R + "campus/thermae_maximae", "south")), block(75, lot(R + "palatin/horti_maecenatis", "south"))]},
        ],
        [   # south-west: temples south of the forum, market by the river
            {"depth": 47, "blocks": [block(35, lot(R + "forum/atrium_vestae", "north")), block(33, lot(R + "forum/aedes_castoris", "north")), block(59, lot(R + "forum/basilica_julia", "north")),
                                     block(33, lot(R + "forum/aedes_saturni", "north"))]},
            {"depth": 43, "blocks": [block(49, lot(R + "campus/forum_boarium", "north"))]},
        ],
        [   # south-east: Palatine and Colosseum, below them the Circus
            {"depth": 99, "blocks": [block(63, lot(R + "palatin/area_domus", "north"), lot("urbs:civic/palatium", "west", 47)), block(105, lot(R + "ludi/colosseum", "north"))]},
            {"depth": 61, "blocks": [block(189, lot(R + "ludi/circus_maximus", "north"))]},
        ],
    ],
    "arches": [{"id": R + "arcus/arcus_titi", "leg": "east", "at": 12}, {"id": R + "arcus/arcus_constantini", "leg": "east", "at": 78}, {"id": R + "arcus/arcus_severi", "leg": "west", "at": 91}],
}


def b(path, n=1, near=40, site="town", pack="urbs", **more):
    d = {"pack": pack, "path": path, "site": site, "tiers": [1] * n, "near": near, "entrance": "south"}
    if not os.path.exists(os.path.join(BP, "roma" if pack == "urbs" else "rome", path + "1.blueprint")):
        d["leveled"] = False
    d.update(more)
    return d


great = [x["id"].split(":")[1] for q in CORE["quarters"] for s in q for bl in s["blocks"] for x in bl["lots"] if x["id"].startswith(R)]
BUILDINGS = [b("forum/forum_romanum", site="forum", pack="rome", near=0)]
BUILDINGS += [b(p, pack="rome", near=60) for p in great if p != "forum/forum_romanum"]
sq = lambda n: {"laid": True, "name": "rebuildrome.square." + n}
BUILDINGS += [
    b("civic/palatium", near=60),
    b("civil/insula", 46, 38, spread=1), b("civil/domus", 18, 95, spread=5), b("officina/casa", 7, 120), b("officina/casa_b", 7, 125), b("officina/caupona", 4, 70), b("officina/thermopolium", 5, 65),
    b("officina/pistor", 3, 85), b("officina/faber", 2, 120), b("officina/marmorarius", 2, 125), b("officina/materiarius", 1, 130), b("officina/architectus", 1, 110),
    b("civic/macellum", 1, 50), b("civic/mercatus", 1, 65), b("civic/moneta", 1, 80), b("civic/thermae", 1, 120), b("religion/temple", 2, 115, spread=25), b("entertainment/theatrum", 1, 110),
    b("industry/horreum", 4, 110), b("military/campus", 1, 150),
    b("horti/forum_holitorium", 1, 75, **sq("forum_holitorium")), b("horti/area_fontis", 2, 70, **sq("area_fontis")), b("horti/viridarium", 2, 100, **sq("viridarium")), b("horti/nymphaeum", 2, 75, **sq("nymphaeum")),
    b("horti/area_obelisci", 1, 90, **sq("area_obelisci")),
    b("horti/lacus", 7, 50, "filler", **sq("lacus")), b("horti/hortulus", 10, 70, "filler", **sq("hortulus")), b("horti/rosarium", 6, 60, "filler", **sq("rosarium")), b("horti/exedra", 5, 60, "filler", **sq("exedra")),
    b("horti/compitum", 10, 60, "filler", **sq("compitum")),
    b("civil/villa_rustica", 3, 40, "outside"), b("industry/silva", 1, 70, "outside"), b("industry/figlina", 1, 60, "outside"), b("industry/lapicidina", 1, 60, "slope"), b("harbour/horrea_portus", 2, 30, "shore"),
]


def size(pack, path):
    """Largest extent over all levels round the anchor, as BuildingShape measures it: {x, z, column of the door}."""
    f = os.path.join(BP, "roma" if pack == "urbs" else "rome", path)
    files = [f + ".blueprint"] if os.path.exists(f + ".blueprint") else [f + f"{i}.blueprint" for i in range(1, 6) if os.path.exists(f + f"{i}.blueprint")]
    x0 = z0 = 999
    x1 = z1 = -999
    for q in files:
        t = read(q)
        o = t["optional_data"]["structurize"]["primary_offset"]
        x0, z0, x1, z1 = min(x0, -int(o["x"])), min(z0, -int(o["z"])), max(x1, int(t["size_x"]) - 1 - int(o["x"])), max(z1, int(t["size_z"]) - 1 - int(o["z"]))
    return x1 - x0 + 1, z1 - z0 + 1, -x0


if __name__ == "__main__":
    data = {"people": "rome", "packs": {"rome": {"name": "Rebuild Rome Urbs", "path": "rebuildrome/rome"}, "urbs": {"name": "Roma", "path": "rebuildrome/roma"}}, "buildings": BUILDINGS, "core": CORE}
    sizes = {x["pack"] + ":" + x["path"]: size(x["pack"], x["path"]) for x in BUILDINGS}
    names = ("north-west", "north-east", "south-west", "south-east")
    for q, strips in enumerate(CORE["quarters"]):
        v = 0
        for s in strips:
            u = 0
            for bl in s["blocks"]:
                for l in bl["lots"]:
                    sx, sz, _ = sizes[l["id"]]
                    along = l["side"] in ("north", "south")
                    w, dp = (sx, sz) if along else (sz, sx)
                    assert w + 2 <= bl["length"] and dp + 2 <= s["depth"], (names[q], l, w, dp, bl["length"], s["depth"])
                u += bl["length"] + bl.get("street", 3)
            v += s["depth"] + 3
            print(names[q], "strip", s["depth"], "to", v - 3, "length", u - bl.get("street", 3) if s["blocks"] else 0)
    out = os.path.join(ROOT, "src/main/resources/data/rebuildrome/rebuildrome/city_plan/rome.json")
    with open(out, "w") as f:
        json.dump(data, f, indent=1)
        f.write("\n")
    with open(os.path.join(ROOT, "src/test/resources/rome_sizes.txt"), "w") as f:      # for the planner's test bench
        for k, (x, z, door) in sizes.items():
            f.write(f"{k} {x} {z} {door}\n")
    print(sum(len(x["tiers"]) for x in BUILDINGS), "buildings")
