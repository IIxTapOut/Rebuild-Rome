import json,sys
d=json.load(open('/home/claude/rebuild-rome/src/main/resources/data/rebuildrome/rebuildrome/mare/seaways.json'))
cap={'karthago':'carthaginian'}
want=sys.argv[1:] or [h['id'] for h in d['harbours']]
for h in d['harbours']:
    if h['id'] not in want: continue
    i=h['id']; x,z,fx,fz=h['x'],h['z'],h['fx'],h['fz']; rx,rz=-fz,fx
    t,c=next((t,c) for t in d['tracks'] if t['kind']=='sea' for c in t['calls'] if c[2]=='port' and c[3]==i)
    def cam(o,r,y,lo,lr,ly): return f"cam {x+fx*o+rx*r} {y} {z+fz*o+rz*r} {x+fx*lo+rx*lr} {ly} {z+fz*lo+rz*lr}"
    s=i[:3]
    print("chase off\n"+f"city capital {cap.get(i,i)} 0 0\n"+cam(120,45,112,0,0,66)+f"\nready 9\nhour {t['name']} 0 {c[0]+500}\nwait 60\nshot {s}1")
    print(cam(-75,-30,105,30,0,64)+"\nready 9\nwait 20\n"+f"shot {s}2")
    L=31
    print(f"hour {t['name']} 0 {c[0]+500}\nchase {t['name']} 0 17 7 16 4\nwait 40\nshot {s}3")
    print(f"hour {t['name']} 0 {c[0]-560}\nwait 30\nchase {t['name']} 0 18 13 -30 3\nwait 50\nshot {s}4")
    print(f"hour {t['name']} 0 {c[1]+560}\nwait 30\nchase {t['name']} 0 -20 11 30 3\nwait 50\nshot {s}5\nchase off")
