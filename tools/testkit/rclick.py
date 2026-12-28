import time
from Xlib import X,display
from Xlib.ext import xtest
d=display.Display(':99')
xtest.fake_input(d,X.ButtonPress,3); d.sync(); time.sleep(.12); xtest.fake_input(d,X.ButtonRelease,3); d.sync()
