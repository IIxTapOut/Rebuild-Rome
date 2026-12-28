import sys,struct,json,numpy as np,collections; sys.path.insert(0,'/tmp')
import cv2
from roads import nbt
f=open('/tmp/leer/map.bin','rb'); w,h,s,x0,z0=struct.unpack('>5i',f.read(20)); B=np.frombuffer(f.read(w*h),'u1').reshape(h,w)
Y,R,C,S=[np.frombuffer(f.read(4*w*h),'>f4').reshape(h,w).astype(np.float32) for _ in range(4)]
N=[l.strip().split(':')[1] for l in open('/tmp/leer/names.txt')]
M='/home/claude/rebuild-rome/src/main/resources/data/rebuildrome/rebuildrome/mare/'
P=json.load(open(M+'places.json'))
roads=nbt('/home/claude/rebuild-rome/run/saves/autotest-1798473704501/data/rebuildrome_roads.dat')['data']['roads']
def dist(mask): return cv2.distanceTransform((~mask).astype('u1'),cv2.DIST_L2,5)*s
def px(x,z): return int((x-x0)//s),int((z-z0)//s)
town=np.zeros((h,w),bool); road=np.zeros((h,w),'u1'); mark=np.zeros((h,w),bool)
for t in P['towns']:
    i,j=px(t['x'],t['z']); town[j,i]=1
for r in roads:
    pts=np.array([[int((x/8-x0)//s),int((z/8-z0)//s)] for x,z in zip(r['fx'][::8],r['fz'][::8])],np.int32); cv2.polylines(road,[pts],False,1)
for k in('volcanoes','crags','gorges','wonders'):
    for t in P[k]:
        i,j=px(t['x'],t['z']); mark[j,i]=1
land=C>=0
Dt,Dr,Dm=dist(town),dist(road>0),dist(mark); Driv=np.where(land,R,1e9)
biome=lambda *n: np.isin(B,[N.index(q) for q in n])
