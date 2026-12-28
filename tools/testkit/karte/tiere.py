import sys,glob,struct,zlib,io,collections,nbtlib,os
W=sys.argv[1]; c=collections.defaultdict(collections.Counter); ch=collections.Counter()
P=dict(zip('wueste1 wueste2 atlas ostkarp nordger pann nordost britan spanien kaukas steppe zagros arab libyen anatol gall'.split(),[(-1376,3599),(1648,4700),(-2384,2815),(2896,-2481),(1408,-3560),(1648,-1489),(4368,-3420),(-3900,-3800),(-3936,543),(6928,-497),(6960,-1617),(7400,1455),(7216,4335),(3344,4271),(5700,1100),(-2700,-1300)]))
for f in glob.glob(W+'/entities/*.mca'):
    b=open(f,'rb').read()
    for i in range(1024):
        if b[4*i:4*i+4] in(b'\0\0\0\0',b''): continue
        off=int.from_bytes(b[4*i:4*i+3],'big')*4096; ln,ct=struct.unpack('>IB',b[off:off+5])
        d=nbtlib.File.parse(io.BytesIO(zlib.decompress(b[off+5:off+4+ln])))
        for e in d['Entities']:
            x,_,z=[float(q) for q in e['Pos']]
            n=min(P,key=lambda k:(P[k][0]-x)**2+(P[k][1]-z)**2)
            if (P[n][0]-x)**2+(P[n][1]-z)**2<300**2: c[n][str(e['id']).split(':')[1]]+=1
for n in P: print(n,sum(c[n].values()),dict(c[n].most_common(14)))
