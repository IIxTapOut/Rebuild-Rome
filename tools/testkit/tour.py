# tour.py  tag:track:ship:tick:size[:ready] ... -> console commands, four views each
import sys
for a in sys.argv[1:]:
    tag,tr,k,h,size,*r=a.split(':'); L=float(size); rd=r[0] if r else '7'
    print("chase off")
    if tr!='moored': print(f"hour {tr} {k} {h}")
    print(f"shipcam {tr} {k} {L*.8:.1f} {L*.28:.1f} {L*.7:.1f} {L*.12:.1f} 0\nready {rd}")
    if tr!='moored': print(f"hour {tr} {k} {h}")
    for n,(x,y,z,l) in enumerate([(.8,.28,.7,.12),(-.9,.2,-.25,.14),(.4,.5,-.9,.1),(.25,.62,.18,.03)],1):
        print(f"chase {tr} {k} {L*x:.1f} {L*y:.1f} {L*z:.1f} {L*l:.1f}\nwait 30\nshot {tag}{n}")
print("chase off")
