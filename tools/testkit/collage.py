import sys
from PIL import Image, ImageDraw, ImageFont
F=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf',26)
def make(out,cols,items,w=960):
    h=int(w*9/16); rows=(len(items)+cols-1)//cols; im=Image.new('RGB',(cols*w+(cols+1)*10,rows*(h+10)+10),(59,36,20)); d=ImageDraw.Draw(im)
    for i,(f,t,*c) in enumerate(items):
        a=Image.open(f'/home/claude/rebuild-rome/run/screenshots/{f}.png').convert('RGB')
        if c: W,H=a.size; x,y,z=c[0]; cw=W*z; a=a.crop((int(W*x),int(H*y),int(W*x+cw),int(H*y+cw*9/16)))
        a=a.resize((w,h),Image.LANCZOS); X=10+(i%cols)*(w+10); Y=10+(i//cols)*(h+10); im.paste(a,(X,Y))
        b=d.textbbox((0,0),t,font=F); d.rectangle((X,Y+h-44,X+b[2]+28,Y+h),fill=(59,36,20)); d.text((X+14,Y+h-38),t,font=F,fill=(239,226,192))
    im.save(out,quality=88); print(out,im.size)
if __name__=='__main__':
    make('/tmp/Schiffe.jpg',2,[('a1','Kornfrachter (31 Blöcke)',(0.22,0.18,0.5)),('h3','Griechischer Segler (27)',(0.25,0.22,0.55)),('g1','Punischer Händler (27)',(0.2,0.2,0.5)),('l4','Liburne mit 50 Rudern (33)',(0.12,0.1,0.75)),('b2','Nilbarke (15)',(0.2,0.12,0.6)),('p2','Lastkahn auf dem Rhein (18)',(0.2,0.2,0.6)),('y2','Papyrusboot (7)',(0.25,0.25,0.5)),('m2','Einbaum (7)',(0.2,0.25,0.65))])
