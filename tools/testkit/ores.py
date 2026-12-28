import sys,struct,zlib,io,glob,random,collections,nbtlib
from nbtlib import File
def chunks(world,n,seed=1):
    r=random.Random(seed); fs=glob.glob(world+'/region/*.mca'); r.shuffle(fs); out=0
    for f in fs:
        b=open(f,'rb').read()
        if len(b)<8192: continue
        ids=[i for i in range(1024) if b[4*i:4*i+4]!=b'\0\0\0\0']; r.shuffle(ids)
        for i in ids[:6]:
            off=int.from_bytes(b[4*i:4*i+3],'big')*4096
            if off+5>len(b): continue
            ln,ct=struct.unpack('>IB',b[off:off+5])
            try: d=nbtlib.File.parse(io.BytesIO(zlib.decompress(b[off+5:off+4+ln])))
            except Exception as e: continue
            if str(d.get('Status'))!='minecraft:full': continue
            yield d; out+=1
            if out>=n: return
def count(world,n):
    c=collections.Counter(); air=collections.Counter(); tot=collections.Counter(); m=0
    for d in chunks(world,n):
        m+=1
        for s in d['sections']:
            y=int(s['Y']); bs=s.get('block_states')
            if bs is None or y<-4: continue
            pal=[str(p['Name']) for p in bs['palette']]
            if len(pal)==1: cnt={pal[0]:4096}
            else:
                bits=max(4,(len(pal)-1).bit_length()); per=64//bits; mask=(1<<bits)-1; cnt=collections.Counter(); k=0
                for L in bs['data']:
                    L=int(L)&0xFFFFFFFFFFFFFFFF
                    for _ in range(per):
                        if k==4096: break
                        cnt[pal[L&mask]]+=1; L>>=bits; k+=1
            if y<2:
                tot[y]+=4096; air[y]+=sum(v for q,v in cnt.items() if q in('minecraft:air','minecraft:cave_air','minecraft:water','minecraft:lava'))
            for q,v in cnt.items():
                if q.endswith('_ore') or 'marble' in q and 'rebuildrome' in q: c[q.replace('minecraft:','').replace('deepslate_','')]+=v
    return m,c,air,tot
for w in sys.argv[2:]:
    m,c,air,tot=count(w,int(sys.argv[1])); print(w.split('/')[-1],m,'Chunks'); print('  je Chunk',{k:round(v/m,1) for k,v in sorted(c.items())}); print('  Hohlraum',{k*16:f"{100*air[k]/tot[k]:.1f}%" for k in sorted(tot)})
