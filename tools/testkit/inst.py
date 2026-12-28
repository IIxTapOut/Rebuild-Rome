# installs the .mrpack as a launcher would and writes a start script
import json,os,sys,zipfile,hashlib,urllib.request,concurrent.futures as cf,shutil,subprocess
PACK,INST,MC=sys.argv[1:4]
def get(url,path,sha1=None):
    if os.path.exists(path) and (not sha1 or hashlib.sha1(open(path,'rb').read()).hexdigest()==sha1): return
    os.makedirs(os.path.dirname(path),exist_ok=True)
    for k in range(4):
        try:
            d=urllib.request.urlopen(urllib.request.Request(url,headers={'User-Agent':'rebuild-rome-packtest'}),timeout=120).read()
            if sha1 and hashlib.sha1(d).hexdigest()!=sha1: raise IOError('hash')
            open(path,'wb').write(d); return
        except Exception as e: err=e
    print('FAIL',url,err)
z=zipfile.ZipFile(PACK); idx=json.loads(z.read('modrinth.index.json'))
jobs=[(f['downloads'][0],os.path.join(INST,f['path']),f['hashes']['sha1']) for f in idx['files']]
for n in z.namelist():
    if n.startswith('overrides/') and not n.endswith('/'):
        p=os.path.join(INST,n[10:]); os.makedirs(os.path.dirname(p),exist_ok=True); open(p,'wb').write(z.read(n))
v=json.load(open(f'{MC}/versions/1.21.1/1.21.1.json')); n=json.load(open(f'{MC}/versions/neoforge-21.1.268/neoforge-21.1.268.json'))
def ok(l):
    r=l.get('rules'); 
    if not r: return True
    a=False
    for x in r:
        if 'os' not in x or x['os'].get('name')=='linux': a=x['action']=='allow'
    return a
cp={}
for l in v['libraries']+n['libraries']:
    if ok(l) and 'artifact' in l.get('downloads',{}):
        a=l['downloads']['artifact']; g=l['name'].split(':'); key=':'.join(g[:2]+g[3:]); cp[key]=f"{MC}/libraries/{a['path']}"
        if a['url']: jobs.append((a['url'],cp[key],a['sha1']))
jobs.append((v['downloads']['client']['url'],f'{MC}/versions/1.21.1/1.21.1.jar',v['downloads']['client']['sha1']))
ai=v['assetIndex']; get(ai['url'],f"{MC}/assets/indexes/{ai['id']}.json",ai['sha1'])
for o in json.load(open(f"{MC}/assets/indexes/{ai['id']}.json"))['objects'].values():
    h=o['hash']; jobs.append((f"https://resources.download.minecraft.net/{h[:2]}/{h}",f"{MC}/assets/objects/{h[:2]}/{h}",h))
print(len(jobs),'files')
with cf.ThreadPoolExecutor(24) as ex: list(ex.map(lambda j:get(*j),jobs))
S=os.pathsep.join(cp.values())+os.pathsep+f'{MC}/versions/neoforge-21.1.268/neoforge-21.1.268.jar'
R={'${library_directory}':f'{MC}/libraries','${classpath_separator}':':','${version_name}':'neoforge-21.1.268','${natives_directory}':'/tmp/natives','${launcher_name}':'t','${launcher_version}':'1','${classpath}':S,'${auth_player_name}':'Dev','${game_directory}':INST,'${assets_root}':f'{MC}/assets','${assets_index_name}':ai['id'],'${auth_uuid}':'0'*32,'${auth_access_token}':'0','${clientid}':'0','${auth_xuid}':'0','${user_type}':'legacy','${version_type}':'release'}
def rep(s):
    for a,b in R.items(): s=s.replace(a,b)
    return s
jvm=[rep(x) for x in n['arguments']['jvm']]; game=[rep(x) for x in v['arguments']['game']+n['arguments']['game'] if isinstance(x,str)]
json.dump({'jvm':jvm+['-Djava.library.path=/tmp/natives','-cp',S],'main':n['mainClass'],'game':game},open(INST+'/start.json','w'))
print(sorted(os.listdir(INST+'/mods')).__len__(),'mods')
