"""client.py [world] [heap]: starts the test client without Gradle around it (needs /tmp/client.args from a Gradle start; compile before)"""
import subprocess,sys,re,os
w=sys.argv[1] if len(sys.argv)>1 else ''; h=sys.argv[2] if len(sys.argv)>2 else '4000m'
a=open('/tmp/client.args').read().split('\n')[:-1]
env=dict(l.split('=',1) for l in open('/tmp/client.env').read().split('\n') if '=' in l)
i=next(k for k,x in enumerate(a) if x.startswith('@') and 'VmArgs' in x)
v=open(a[i][1:]).read(); v=re.sub(r'-Xmx\w+','-Xmx'+h,v); v=re.sub(r'(-Drebuildrome\.autotest\.world=)[^"\n]*',lambda m:m[1]+w,v)
x=' '.join(sys.argv[3:]); v+='\n'+'\n'.join(sys.argv[3:])
v+='\n-XX:+UseStringDeduplication\n-XX:MaxMetaspaceSize=700m\n'
open('/tmp/client.vm','w').write(v); a[i]='@/tmp/client.vm'
import time
if subprocess.run(['pgrep','Xvfb'],stdout=subprocess.DEVNULL).returncode:
    subprocess.Popen(['Xvfb',':99','-screen','0','1600x900x24'],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL,start_new_session=True); time.sleep(2)
env['DISPLAY']=':99'; env['LIBGL_ALWAYS_SOFTWARE']='1'
R='/home/claude/rebuild-rome/'
import resource
p=subprocess.Popen(a,cwd=R+'run',env=env,stdin=subprocess.DEVNULL,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,start_new_session=True)
subprocess.Popen(['head','-c','300000000'],stdin=p.stdout,stdout=open(R+'build/autotest.log','w'),start_new_session=True)
