import sys,time
from Xlib import X,XK,display
from Xlib.ext import xtest
d=display.Display(':99'); x,y=int(sys.argv[1]),int(sys.argv[2]); s=d.keysym_to_keycode(XK.XK_Shift_L)
for p in ((x-9,y-3),(x-4,y),(x,y)): xtest.fake_input(d,X.MotionNotify,x=p[0],y=p[1]); d.sync(); time.sleep(.3)
xtest.fake_input(d,X.KeyPress,s); d.sync(); time.sleep(.3)
xtest.fake_input(d,X.ButtonPress,1); d.sync(); time.sleep(.15); xtest.fake_input(d,X.ButtonRelease,1); d.sync(); time.sleep(.3); xtest.fake_input(d,X.KeyRelease,s); d.sync()
