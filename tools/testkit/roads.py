import gzip,struct,sys,json,math,numpy as np
def nbt(f):
    d=gzip.open(f).read(); p=[0]
    def rd(fmt):
        n=struct.calcsize(fmt); v=struct.unpack_from(fmt,d,p[0]); p[0]+=n; return v[0]
    def st():
        n=rd('>H'); s=d[p[0]:p[0]+n].decode('utf8','replace'); p[0]+=n; return s
    def val(t):
        if t in(1,2,3,4,5,6): return rd('>'+' bhqfd'[t] if t!=3 else '>i') if t<3 else rd({3:'>i',4:'>q',5:'>f',6:'>d'}[t])
        if t in(7,11,12):
            n=rd('>i'); q={7:'i1',11:'>i4',12:'>i8'}[t]; a=np.frombuffer(d,q,n,p[0]); p[0]+=a.nbytes; return a
        if t==8: return st()
        if t==9:
            k=d[p[0]]; p[0]+=1; n=rd('>i'); return [val(k) for _ in range(n)]
        if t==10:
            o={}
            while True:
                k=d[p[0]]; p[0]+=1
                if k==0: return o
                nm=st(); o[nm]=val(k)
    p[0]=1; st(); return val(10)
def tracks():
    M='/home/claude/rebuild-rome/src/main/resources/data/rebuildrome/rebuildrome/mare/'
    j=json.load(open(M+'seaways.json')); b=gzip.open(M+'seaways.bin').read()
    a=np.frombuffer(b,dtype=[('x','>f4'),('z','>f4'),('h','>u2'),('s','i1')]); o=0; out=[]
    for t in j['tracks']: out.append((t,a[o:o+t['n']])); o+=t['n']
    return out
if __name__=='__main__':
    R=nbt(sys.argv[1])['data']['roads']; T=tracks(); ships=json.load(open('/home/claude/rebuild-rome/src/main/resources/data/rebuildrome/rebuildrome/mare/ships.json'))
    print(len(R),'roads', sum(len(r['spans'])//4 for r in R),'spans'); n=0
    for r in R:
        sp=r['spans'].reshape(-1,4)
        for k0,k1,w,m in sp:
            L=k1-k0+1
            if L<8: continue
            ax,az,bx,bz=r['fx'][k0]/8,r['fz'][k0]/8,r['fx'][k1]/8,r['fz'][k1]/8; l=max(1,math.hypot(bx-ax,bz-az)); dx,dz=(bx-ax)/l,(bz-az)/l; mx,mz=(ax+bx)/2,(az+bz)/2
            for t,a in T:
                if t['kind']=='sea': continue
                x,z=a['x']-mx,a['z']-mz
                near=np.nonzero(np.hypot(x,z)<l)[0]
                for k in near:
                    q=(k+1)%len(a); n0=-x[k]*dz+z[k]*dx; n1=-x[q]*dz+z[q]*dx
                    if n0==n1 or (n0>0)==(n1>0): continue
                    u=n0/(n0-n1); lat=(x[k]+u*(x[q]-x[k]))*dx+(z[k]+u*(z[q]-z[k]))*dz
                    if abs(lat)>l/2+8: continue
                    vx,vz=x[q]-x[k],z[q]-z[k]; s=math.hypot(vx,vz)+1e-9; ang=math.degrees(math.asin(min(1,abs(vx*dx+vz*dz)/s)))
                    P=40; al=np.concatenate([[0],np.cumsum(np.hypot(np.diff(a['x'].astype(float)),np.diff(a['z'].astype(float))))]); rest=min(min(abs(al[k]-al[min(len(a)-1,int(c[0]/P)%len(a))]),abs(al[k]-al[min(len(a)-1,int(c[1]/P)%len(a))])) for c in t['calls'])
                    n+=1; print(f"rest={rest:5.0f}",f"{t['name']:22s} {t['ship']:8s} L={L:3d} lat={lat:6.1f} schräg={ang:4.0f}° v={s/2:4.1f} b/s  bei {mx:.0f},{mz:.0f} k={k} {r['style']}")
    print(n,'crossings')
