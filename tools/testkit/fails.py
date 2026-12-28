import glob,xml.etree.ElementTree as E
n=0
for p in glob.glob('/home/claude/rebuild-rome/build/test-results/test/*.xml'):
    for c in E.parse(p).getroot().iter('testcase'):
        n+=1
        for q in list(c.findall('failure'))+list(c.findall('error')): print(c.get('classname').split('.')[-1],c.get('name'),(q.get('message') or '')[:900])
print(n,'tests')
