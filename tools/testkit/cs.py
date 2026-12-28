import sys,os
from PIL import Image
c=int(sys.argv[1]); P='/home/claude/rebuild-rome/run/screenshots/%s.png'
n=[x for x in sys.argv[2:] if os.path.exists(P%x)]
if len(n)<len(sys.argv)-2: print('missing',[x for x in sys.argv[2:] if x not in n])
if os.path.exists('/tmp/s.jpg'): os.remove('/tmp/s.jpg')
a=[Image.open(P%x).convert('RGB') for x in n]
f=(1000 if c==1 else 950 if c==2 else 640)/a[0].size[0]
w=int(a[0].size[0]*f); h=int(a[0].size[1]*f)
s=Image.new('RGB',(w*c,h*((len(a)+c-1)//c)))
for i,k in enumerate(a): s.paste(k.resize((w,h),1),(i%c*w,i//c*h))
s.save('/tmp/s.jpg',quality=86); print(s.size)
