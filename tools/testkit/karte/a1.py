exec(open('/tmp/leer/an.py').read())
print('Karte',w*s,h*s,'Land %',round(100*land.mean(),1),'km² Mio Blöcke',round(land.sum()*s*s/1e6,1),'roads',len(roads))
A=land.sum()
for n,D in(('Ort',Dt),('Straße',Dr),('Landmarke',Dm)): print(n,'Median',int(np.median(D[land])),'p90',int(np.percentile(D[land],90)),'max',int(D[land].max()))
D=np.minimum(np.minimum(Dt,Dr),Driv)
for q in(150,250,400,600,800): print('Land weiter als',q,'von Ort/Straße/Fluss',round(100*(D[land]>q).mean(),1),'%')
tot=np.bincount(B[land],minlength=len(N)); far=np.bincount(B[land&(D>300)],minlength=len(N))
for k in np.argsort(-tot)[:42]:
    if tot[k]: print(f"{N[k]:26s} {100*tot[k]/A:5.1f}%  weit weg {100*far[k]/tot[k]:4.0f}%")
flat=land&(S<1.0); print('fast eben %',round(100*flat.sum()/A,1),' Gefälle median',np.median(S[land]))
# biggest empty circles
DD=np.where(land&(C>60),np.minimum(Dt,Dr),0).copy(); L=json.load(open(M+'lands.json'))
def near(x,z):
    b=min(((np.hypot(e['at'][i]-x,e['at'][i+1]-z),e['latin']) for e in L if e['kind']!='sea' and e['kind']!='river' for i in range(0,len(e['at']),2)),key=lambda q:q[0]); return f"{b[1]} ({b[0]:.0f})"
out=[]
for _ in range(36):
    j,i=np.unravel_index(DD.argmax(),DD.shape); r=DD[j,i]
    if r<330: break
    x,z=x0+i*s+8,z0+j*s+8; out.append((x,z,int(r))); jj,ii=np.ogrid[:h,:w]
    m=np.hypot(ii-i,jj-j)*s<1.1*r
    bs=collections.Counter(B[m&land].tolist()).most_common(3); print(f"{x:6d} {z:6d} r={r:4.0f} hoch {Y[j,i]:.0f}  {near(x,z):34s}",', '.join(f"{N[a]} {100*c/(m&land).sum():.0f}%" for a,c in bs)); DD[m]=0
json.dump(out,open('/tmp/leer/holes.json','w'))
