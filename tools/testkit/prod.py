import json,subprocess,os,time,sys
I=sys.argv[1]; s=json.load(open(I+'/start.json')); os.makedirs('/tmp/natives',exist_ok=True)
if subprocess.run(['pgrep','Xvfb'],stdout=subprocess.DEVNULL).returncode: subprocess.Popen(['Xvfb',':99','-screen','0','1600x900x24'],start_new_session=True); time.sleep(2)
env=dict(os.environ,DISPLAY=':99',LIBGL_ALWAYS_SOFTWARE='1',JAVA_TOOL_OPTIONS='',_JAVA_OPTIONS='')
a=["java"]+[x for x in sys.argv[2:] if x.startswith("-D")]+['-Xmx4600m','-XX:MaxMetaspaceSize=800m']+s['jvm']+[s['main']]+s['game']+['--width','1600','--height','900']+[x for x in sys.argv[2:] if not x.startswith("-D")]
subprocess.Popen(a,cwd=I,env=env,stdin=subprocess.DEVNULL,stdout=open(I+'/out.log','w'),stderr=subprocess.STDOUT,start_new_session=True)
