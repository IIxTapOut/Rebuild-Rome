import sys,time
from Xlib import X,XK,display
from Xlib.ext import xtest
d=display.Display(':99')
NAMES={' ':'space','/':'slash','~':'asciitilde','-':'minus','_':'underscore',':':'colon','.':'period','@':'at','=':'equal','[':'bracketleft',']':'bracketright',',':'comma'}
def key(name,shift=False):
    c=d.keysym_to_keycode(XK.string_to_keysym(name)); 
    if shift: xtest.fake_input(d,X.KeyPress,d.keysym_to_keycode(XK.XK_Shift_L))
    xtest.fake_input(d,X.KeyPress,c); d.sync(); time.sleep(.03); xtest.fake_input(d,X.KeyRelease,c)
    if shift: xtest.fake_input(d,X.KeyRelease,d.keysym_to_keycode(XK.XK_Shift_L))
    d.sync(); time.sleep(.03)
def text(t):
    for ch in t:
        n=NAMES.get(ch,ch); ks=XK.string_to_keysym(n); c=d.keysym_to_keycode(ks)
        key(n, d.keycode_to_keysym(c,0)!=ks)
for a in sys.argv[1:]:
    if a.startswith('key:'): key(a[4:])
    elif a.startswith('wait:'): time.sleep(float(a[5:]))
    else:
        key('t'); time.sleep(1.5); text(a); time.sleep(.5); key('Return'); time.sleep(.5)
