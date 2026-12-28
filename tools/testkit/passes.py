# console commands to look at boats under the bridges of a world: passes.py roads.dat max
import sys; sys.path.insert(0,'/tmp')
from roads import nbt,tracks
import math,numpy as np
R=nbt(sys.argv[1])['data']['roads']; want=int(sys.argv[2]); n=0; seen=[]
for r in R:
    for k0,k1,w,m in r['spans'].reshape(-1,4):
        L=k1-k0+1
        if L<8: continue
        ax,az,bx,bz=[r[a][k]/8 for k in (k0,k1) for a in ('fx','fz')]; mx,mz=(ax+bx)/2,(az+bz)/2; l=max(1,math.hypot(bx-ax,bz-az)); dx,dz=(bx-ax)/l,(bz-az)/l
        for t,a in tracks():
            if t['kind']=='sea' or t['ship'] not in ('baris','prahm','monoxyl','scapha'): continue
            x,z=a['x']-mx,a['z']-mz; s=-x*dz+z*dx; la=x*dx+z*dz
            k=np.nonzero((np.sign(s)!=np.sign(np.roll(s,-1)))&(abs(la)<l/2+8)&(abs(s)<20))[0]
            if len(k)==0 or any(math.hypot(mx-p[0],mz-p[1])<60 for p in seen) : continue
            seen.append((mx,mz)); n+=1; k=int(k[0]); size={'baris':15,'prahm':18}.get(t['ship'],8)
            print(f"# {r['a']} {r['b']} L={L} measured={m&1} lift={m>>1} {t['name']}")
            z0=size
            print(f"chase off\nhour {t['name']} 0 {k*40-90}\nshipcam {t['name']} 0 4 9 {-size*1.4} 3 0\nready 9\nwait 200\nhour {t['name']} 0 {k*40-150}\nchase {t['name']} 0 4 7 {-size*1.5} 4\nwait 70\nshot u{n}a\nhour {t['name']} 0 {k*40-60}\nchase {t['name']} 0 9 4 {size*1.3} 4\nwait 45\nshot u{n}b\nchase {t['name']} 0 -3 6 {size*1.5} 4\nwait 50\nshot u{n}c")
            if n>=want: sys.exit()
