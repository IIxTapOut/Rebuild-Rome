"""Rome herself (docs/systeme/rom.md): writes the great buildings of the city to blueprints/rebuildrome/rome.

    python3 tools/roma/capital_roma.py [part of a name ...]
"""
import os, sys, time
import aeterna_forum as f, aeterna_ludi as l, aeterna_campus as c, aeterna_palatin as p

PIECES = {
    "forum/forum_romanum": f.forum_romanum, "forum/capitolium": f.capitolium, "forum/curia": f.curia, "forum/basilica_julia": f.basilica_julia,
    "forum/basilica_aemilia": f.basilica_aemilia, "forum/aedes_castoris": f.aedes_castoris, "forum/aedes_saturni": f.aedes_saturni, "forum/atrium_vestae": f.atrium_vestae,
    "ludi/colosseum": l.colosseum, "ludi/circus_maximus": l.circus_maximus, "ludi/ludus_magnus": l.ludus_magnus,
    "campus/forum_traiani": c.forum_traiani, "campus/pantheum": c.pantheum, "campus/thermae_maximae": c.thermae_maximae, "campus/basilica_nova": c.basilica_nova,
    "campus/aedes_veneris_et_romae": c.aedes_veneris_et_romae, "campus/forum_boarium": c.forum_boarium, "campus/mausoleum_augusti": c.mausoleum_augusti,
    "palatin/area_domus": p.area_domus, "palatin/horti_maecenatis": p.horti_maecenatis,
    "arcus/arcus_titi": c.arcus_titi, "arcus/arcus_severi": c.arcus_severi, "arcus/arcus_constantini": c.arcus_constantini,
}

if __name__ == "__main__":
    from voxel import hollow
    from aeterna import seal
    from gen_roma import trim, clear_doors
    here = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "src/main/resources/blueprints/rebuildrome/rome"))
    want = sys.argv[1:]
    for rel, fn in PIECES.items():
        if want and not any(q in rel for q in want):
            continue
        t = time.time()
        m, off = fn()
        clear_doors(m)
        leaks = seal(m)
        trim(m)
        saved = hollow(m)
        path = os.path.join(here, rel + ".blueprint")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        m.save(path, rel + ".blueprint", off)
        print(f"wrote rome/{rel} {m.sx}x{m.sy}x{m.sz}, {len(m.blocks)} blocks (+{saved} hidden), {time.time() - t:.0f} s", leaks[:4] or "")
