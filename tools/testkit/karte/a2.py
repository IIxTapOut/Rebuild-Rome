exec(open('/tmp/leer/an.py').read())
# what a rider meets: expected number of "things" within 250 blocks per climate zone. wild cells 300, chance 3/4; rejected near towns, roads, river, coast, steep
wild_ok=land&(Dt>140)&(R>26)&(C>34)&(Dr>26)
kind={}
import json,glob
W='/home/claude/rebuild-rome/src/main/resources/data/rebuildrome/rebuildrome/wild/'
bi=collections.defaultdict(list)
for f in glob.glob(W+'*.json'):
    d=json.load(open(f)); n=f.split('/')[-1][:-5]
    for q in d['biomes']: bi[q].append(n)
print(sorted(bi)[:80])
full=[l.strip() for l in open('/tmp/leer/names.txt')]
tags={'#c:is_desert':['minecraft:desert'],'#minecraft:is_taiga':['minecraft:taiga']}
for k,n in enumerate(full):
    m=(B==k)&land
    if not m.any(): continue
    kinds=set(bi.get(n,[]))
    for t,v in tags.items():
        if n in v: kinds|=set(bi.get(t,[]))
    print(f"{n:42s} {100*m.sum()/land.sum():5.1f}%  Arten {len(kinds):2d}  Platz frei {100*(wild_ok&m).sum()/m.sum():4.0f}%  Gefälle>6 je 16: {100*(S[m]>6).mean():3.0f}%")
