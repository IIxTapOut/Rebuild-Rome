#!/usr/bin/env python3
"""How long the works of a city need for the material of each building: one of each work, a day has 20 minutes. Shows what is short.

    python3 tools/build_days.py
"""
import collections, glob, json, os, sys
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from economy import DATA, ROMA, blocks
prod=collections.Counter()
for f in glob.glob(DATA+"industries/*.json"):
    for i,n in json.load(open(f))["products"].items(): prod[i]+=n
eq={}
for f in glob.glob(DATA+"workshop/*.json"):
    for r in json.load(open(f))["recipes"]: eq[r["makes"]]=(collections.Counter(r["from"]),r["count"])
def fam(b):
    ns,n=b.split(':')
    for s in ('_stairs','_slab','_wall','_fence_gate','_fence','_door','_trapdoor','_button','_pressure_plate','_pane'): n=n.replace(s,'')
    return ns+':'+n
F={}
for p in prod: F[fam(p)]=p; F[fam(p).rstrip('s')]=p
F['minecraft:brick']='minecraft:bricks'; F['minecraft:stone_brick']='minecraft:stone_bricks'; F['minecraft:spruce']='minecraft:spruce_planks'; F['minecraft:oak']='minecraft:oak_log'
def need(b,n,out):
    if b in prod: out[b]+=n; return
    if b in eq:
        for k,v in eq[b][0].items(): need(k,n*v/eq[b][1],out)
        return
    f=fam(b)
    for k in (f,f.rstrip('s')):
        if k in F: out[F[k]]+=n*(.5 if b.endswith('_slab') else 1); return
        if k+'_planks' in eq: need(k+'_planks',n,out); return
    if b.startswith('domum'): out['minecraft:terracotta']+=n*.25; return
    out['?']+=n
print('pack: building, blocks, days with one of each works at vicus / colonia(x1.6) and what is short')
for name in ('civil/domus1','civil/insula1','civic/mercatus','civic/basilica','religion/temple','civic/thermae','civic/forum','entertainment/amphitheatrum','entertainment/circus','religion/pantheon','monuments/arcus','civic/palatium','walls/murus','walls/turris','walls/porta'):
    out=collections.Counter()
    c=blocks(ROMA+name+'.blueprint')
    for b,n in c.items(): need(b,n,out)
    d=sorted(((n/prod[b],b,int(n)) for b,n in out.items() if b in prod),reverse=True)
    print(f"{name:28s} {sum(c.values()):6d}  {d[0][0]:5.2f} days = {d[0][0]*20:4.0f} min | x1.6: {d[0][0]*20/1.6:4.0f} min | {d[0][1]} {d[0][2]}, {d[1][1]} {d[1][0]:.1f} | unknown {out['?']}")
