exec(open('/tmp/leer/an.py').read())
from PIL import Image,ImageDraw,ImageFont
Z=2; col=np.zeros((h,w,3),np.float32)
def paint(c,*n): col[biome(*n)&land]=c
col[land]=(170,178,120)
paint((226,208,158),'desert','drylands','dusty_slopes','arid_highlands')
paint((112,146,92),'forest','fir_forest','taiga','birch_forest','old_growth_birch_forest','flower_forest','cedar_thicket')
paint((186,190,120),'prairie','plains','sunflower_plains','savanna','arid_savanna','shrubland')
paint((236,240,242),'snowy_slopes','jagged_peaks','grove','snowy_fir_forest')
paint((130,170,90),'nile_valley'); col[~land]=(88,132,164); col[land&(R<0)]=(88,132,164)
gy,gx=np.gradient(cv2.GaussianBlur(Y,(0,0),1.0)); sh=np.clip(1+(-gx-gy)*0.035,0.6,1.35); col=np.where(land[...,None],col*sh[...,None],col)
Rf=np.where(R<0,0,R); E=np.minimum(np.minimum(Dt,Dr*1.3),Rf*3.0); E=cv2.GaussianBlur(np.where(land,E,0).astype(np.float32),(0,0),5)
a=np.clip((E-260)/420,0,0.75)*land; col=col*(1-a[...,None])+np.array((206,44,30))*a[...,None]
im=Image.fromarray(np.clip(col,0,255).astype('u1')).resize((w*Z,h*Z),Image.LANCZOS); d=ImageDraw.Draw(im)
F=lambda n:ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf',n)
X=lambda x,z:((x-x0)/s*Z,(z-z0)/s*Z)
for t in P['towns']:
    x,y=X(t['x'],t['z']); r={1:2,2:4,3:6}[t['rank']]; d.ellipse([x-r,y-r,x+r,y+r],fill=(60,34,20) if t['rank']<3 else (150,24,24),outline=(255,240,210) if t['rank']>1 else None)
pins=[('Zeus von Olympia',2885,1700,0),('Artemistempel Ephesos',4378,1560,0),('Mausoleum Halikarnassos',4420,1979,0),('Hängende Gärten Babylon',7400,3400,0),
('Labyrinth von Knossos',3700,2700,1),('Troja',4117,824,1),('Orakel von Delphi',3131,1427,1),('Steinreihen von Carnac',-3453,-1979,1),
('Dünenmeer',-3000,4500,2),('Salzsee Schott el Djerid',-1162,3088,2),('Tafelberge und Wadis',1500,4600,2),('Weiße Wüste',4300,4720,2),('Feenkamine Kappadokiens',5853,1300,2),('Kalkterrassen Pamukkale',4761,1700,2),('Seen und Fälle von Plitvice',941,-1110,2),('Rheinfall',-1107,-2003,2),('Kreidefelsen von Dover',-2655,-2990,2),('Verdonschlucht',-1643,-707,2),('Blaue Grotte',470,590,2)]
cc=[(214,164,40),(130,60,150),(40,120,110)]
for i,(n,x,z,k) in enumerate(pins,1):
    a,b=X(x,z); r=17; d.ellipse([a-r,b-r,a+r,b+r],fill=cc[k],outline=(255,255,255),width=3); t=str(i); f=F(19); q=d.textbbox((0,0),t,font=f); d.text((a-(q[0]+q[2])/2,b-(q[1]+q[3])/2),t,font=f,fill=(255,255,255))
H=im.height; rows=-(-len(pins)//2); out=Image.new('RGB',(im.width,H+rows*46+150),(60,36,22)); out.paste(im,(0,74)); d=ImageDraw.Draw(out)
d.text((24,16),'Wo die Karte leer ist (rot) und was dort hinpasst',font=F(36),fill=(245,230,200))
for i,(n,x,z,k) in enumerate(pins):
    a=24+(i//rows)*im.width//2; b=H+92+(i%rows)*46; d.ellipse([a,b,a+34,b+34],fill=cc[k],outline=(255,255,255),width=2); t=str(i+1); f=F(17); q=d.textbbox((0,0),t,font=f); d.text((a+17-(q[0]+q[2])/2,b+17-(q[1]+q[3])/2),t,font=f,fill=(255,255,255)); d.text((a+48,b+1),n,font=F(27),fill=(245,230,200))
out.save('/tmp/Karte_Leere_und_Ideen.jpg',quality=90); print(out.size)
