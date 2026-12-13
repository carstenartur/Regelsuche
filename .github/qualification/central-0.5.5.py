#!/usr/bin/env python3
"""One-off independent release consumer audit, CENTRAL_ONLY, no reactor build or cache seed.
This is an operational audit branch, not product or release workflow code."""
import datetime, hashlib, json, os, pathlib, re, shutil, subprocess, sys, urllib.request, xml.etree.ElementTree as ET, zipfile

R = '817dbfd6dac52b7efb2db48ab205a69b4472de54'
F = '4ab78231dfd2e32cfbf9a9007dabe6cee98797af'
TAG = 'f449e0208f103f5150dafab02a7768778e8731c7'
RTREE = '136cbdbda4dbf0aef24a768299beb72b0322802a'
MANIFEST_SHA = '0acbca98733d600fd5a558f3355e62510f2f5d1dcd456e80d48f61408ab62b62'
CENTRAL = 'https://repo.maven.apache.org/maven2'
GROUP = 'io.github.carstenartur'
VERSION = '0.5.5'
PREFIX = 'examples/external-consumers/'
ROOT = pathlib.Path.cwd()
EVIDENCE = pathlib.Path(sys.argv[1]).resolve()
WORK = pathlib.Path(sys.argv[2]).resolve()
PLAN = pathlib.Path(__file__).with_name('central-0.5.5-plan.json')
ENV = {k:v for k,v in os.environ.items() if not k.startswith('GIT_') and k not in {
    'MAVEN_ARGS','MAVEN_OPTS','MAVEN_PROJECTBASEDIR','MAVEN_MULTI_MODULE_PROJECT_DIRECTORY',
    'MAVEN_USER_HOME','MAVEN_HOME','M2_HOME','JAVA_TOOL_OPTIONS','JDK_JAVA_OPTIONS','_JAVA_OPTIONS','CLASSPATH','JAVACMD'}}
ENV.update(MAVEN_SKIP_RC='true', MAVEN_OPTS='-Xmx512m')
NS = {'m':'http://maven.apache.org/POM/4.0.0'}

def require(condition, message):
    if not condition: raise ValueError(message)

def sha(data): return hashlib.sha256(data).hexdigest()
def digest(path): return sha(path.read_bytes())
def git(*args):
    return subprocess.check_output(['git','-C',str(ROOT),*args], env=ENV, timeout=120)
def now(): return datetime.datetime.now(datetime.timezone.utc).isoformat()
def regular(path): return path.is_file() and not path.is_symlink() and path.resolve() == path
def inventory(path):
    result = {}
    for p in path.rglob('*'):
        rel = p.relative_to(path)
        if rel.parts[0] == 'target': continue
        require(not p.is_symlink(), 'Source symlink: ' + str(rel))
        if p.is_file(): result[rel.as_posix()] = digest(p)
    return result

EVIDENCE.mkdir(parents=True, exist_ok=False)
WORK.mkdir(parents=True, exist_ok=False)
report = {'schema':'regelsuche.central-consumers-hosted-audit/v1','status':'RUNNING','mode':'CENTRAL_ONLY',
          'started_utc':now(),'tag': 'v0.5.5','release_commit':R,'source_main_commit':F,
          'commands':[],'consumers':[],'references':{},'sources':{}}
def save():
    p=EVIDENCE/'qualification.json.tmp'
    p.write_text(json.dumps(report,indent=2)+'\n')
    p.replace(EVIDENCE/'qualification.json')
def run(args,cwd,label):
    args=list(map(str,args))
    rec={'argv':args,'cwd':str(cwd),'start':now(),'log':label+'.log','exit_code':None}
    report['commands'].append(rec); save()
    print('Running '+label,flush=True)
    path=EVIDENCE/rec['log']
    try:
        with path.open('xb') as f:
            p=subprocess.Popen(args,cwd=cwd,env=ENV,stdout=f,stderr=subprocess.STDOUT,start_new_session=True)
            try: rec['exit_code']=p.wait(timeout=600)
            except subprocess.TimeoutExpired:
                import signal
                os.killpg(p.pid,signal.SIGKILL); p.wait(timeout=10)
                rec['exit_code']=124; rec['timed_out']=True
    finally:
        rec['end']=now()
        if path.exists(): rec['log_sha256']=digest(path)
        save()
    require(rec['exit_code']==0,'Command failed: '+label)
    return path.read_text()

def props(data):
    out={}
    for line in data.splitlines():
        if not line.strip() or line.lstrip().startswith(('#','!')): continue
        k,sep,v=line.partition('=')
        require(sep and k not in out,'Invalid or duplicate property '+k)
        out[k]=v
    return out

def download(url, exact=True):
    with urllib.request.urlopen(url,timeout=60) as response:
        require(response.status==200 and (not exact or response.url==url),'Unexpected response '+url)
        data=response.read(128*1024*1024+1)
        require(len(data)<=128*1024*1024,'Unexpected response size')
        return data,{'url':url,'final_url':response.url,'status':response.status,'sha256':sha(data),'bytes':len(data),
                     'headers':{k:response.headers[k] for k in ('Date','ETag','Last-Modified') if k in response.headers}}

def reference(rel):
    key=rel.as_posix()
    if key not in report['references']:
        data,meta=download(CENTRAL+'/'+key)
        checksum,checkmeta=download(CENTRAL+'/'+key+'.sha1')
        expected=checksum.decode().strip().split()[0].lower()
        require(re.fullmatch('[a-f0-9]{40}',expected) and hashlib.sha1(data).hexdigest()==expected,'Central checksum mismatch '+key)
        dst=EVIDENCE/'central-reference'/rel
        dst.parent.mkdir(parents=True,exist_ok=True)
        dst.write_bytes(data); dst.with_name(dst.name+'.sha1').write_bytes(checksum)
        report['references'][key]={'file':meta,'checksum':checkmeta}
        save()
    return report['references'][key]['file']['sha256']

def product(cache,p,ev):
    rel=p.relative_to(cache); parts=rel.parts
    require(regular(p) and parts[:3]==('io','github','carstenartur') and parts[-2]==VERSION,'Invalid product cache path '+str(rel))
    artifact=parts[-3]
    require(p.name==artifact+'-'+VERSION+p.suffix,'Invalid product filename '+str(rel))
    marker=p.with_name('_remote.repositories')
    require(regular(marker),'Missing resolver provenance '+str(rel))
    m=props(marker.read_text(encoding='iso-8859-1'))
    prefix=p.name+'>'
    keys=[k for k in m if k.startswith(prefix)]
    allowed={'central','regelsuche-sdk'}
    allowed |= {i+'-'+hashlib.sha1(u.encode()).hexdigest() for i in tuple(allowed) for u in (CENTRAL,CENTRAL+'/')}
    require(keys and all(k[len(prefix):] in allowed and m[k]=='' for k in keys),'Local or unknown artifact origin '+str(rel))
    h=digest(p)
    require(h==reference(rel),'Independent Central byte comparison differs '+str(rel))
    if p.suffix=='.jar':
        with zipfile.ZipFile(p) as j:
            v=props(j.read('META-INF/maven/'+GROUP+'/'+artifact+'/pom.properties').decode())
        require((v['groupId'],v['artifactId'],v['version'])==(GROUP,artifact,VERSION),'Embedded JAR coordinates mismatch')
    else:
        x=ET.parse(p).getroot()
        gav=(x.findtext('m:groupId',namespaces=NS) or x.findtext('m:parent/m:groupId',namespaces=NS),
             x.findtext('m:artifactId',namespaces=NS),
             x.findtext('m:version',namespaces=NS) or x.findtext('m:parent/m:version',namespaces=NS))
        require(gav==(GROUP,artifact,VERSION),'POM coordinates mismatch')
    dst=ev/'origin'/marker.relative_to(cache); dst.parent.mkdir(parents=True,exist_ok=True); dst.write_bytes(marker.read_bytes())
    return {'path':rel.as_posix(),'sha256':h,'bytes':p.stat().st_size,'origin_keys':keys,'origin_sha256':digest(marker)}

def verify():
    plan=json.loads(PLAN.read_text())
    require(len(plan)==4 and sum(len(s['tests']) for s in plan)==37,'Incomplete plan')
    report['plan_sha256']=digest(PLAN)
    report['script_sha256']=digest(pathlib.Path(__file__))
    shutil.copyfile(PLAN,EVIDENCE/'plan.json')
    shutil.copyfile(__file__,EVIDENCE/'audit-script.py')
    require(git('rev-parse','HEAD^').decode().strip()==R,'Audit parent not actual release commit')
    require(git('rev-parse',R+'^{tree}').decode().strip()==RTREE,'Release tree mismatch')
    changes=set(git('diff','--name-only','HEAD^','HEAD').decode().splitlines())
    require(changes=={'.github/workflows/qualify-central-0.5.5-once.yml','.github/qualification/central-0.5.5.py','.github/qualification/central-0.5.5-plan.json'},'Unexpected audit changes')
    tag=git('ls-remote','--tags','origin','refs/tags/v0.5.5','refs/tags/v0.5.5^{}').decode()
    (EVIDENCE/'public-tag-ref.txt').write_text(tag)
    require(set(tag.splitlines())=={TAG+'\trefs/tags/v0.5.5',R+'\trefs/tags/v0.5.5^{}'},'Public annotated tag changed')
    manifest,meta=download('https://github.com/carstenartur/Regelsuche/releases/download/v0.5.5/RELEASE-MANIFEST.txt',False)
    require(sha(manifest)==MANIFEST_SHA,'Public manifest changed')
    (EVIDENCE/'RELEASE-MANIFEST.txt').write_bytes(manifest)
    m=props(manifest.decode())
    require((m['version'],m['tag'],m['release_commit'],m['source_main_commit'])==(VERSION,'v'+VERSION,R,F),'Manifest binding differs')
    report['manifest']=meta
    settings=WORK/'settings.xml'; settings.write_text('<settings xmlns="http://maven.apache.org/SETTINGS/1.2.0"/>\n')
    shutil.copyfile(settings,EVIDENCE/'settings.xml')
    require(subprocess.run(['git','-C',str(WORK),'rev-parse','--is-inside-work-tree'],env=ENV,stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL).returncode!=0,'Work inside source checkout')
    require(not any((p/'.mvn').exists() for p in (WORK,*WORK.parents)),'Ambient Maven project configuration')
    java=pathlib.Path(ENV['JAVA_HOME'])/'bin/java'
    mvn=shutil.which('mvn'); require(mvn,'Maven absent')
    jv=run([java,'-version'],WORK,'java-version')
    mv=run([mvn,'--version'],WORK,'maven-version')
    v=re.search(r'Apache Maven (\d+)\.(\d+)\.(\d+)',mv)
    require(v and v[1]=='3' and tuple(map(int,v.groups()[1:]))>=(9,9) and re.search(r'Java version:\s*25(?![0-9])',mv) and re.search(r'(?:version\s+"|openjdk\s+)25(?![0-9])',jv),'Toolchain mismatch')
    for s in plan:
        name=s['name']; src=ROOT/PREFIX/name
        require(git('rev-parse',R+':'+PREFIX+name).decode().strip()==s['tree'],'Tag project tree changed '+name)
        paths=git('ls-tree','-r','-z',R,'--',PREFIX+name+'/').split(b'\0')
        expected={}
        for entry in filter(None,paths):
            info,path=entry.split(b'\t',1); mode,kind,blob=info.decode().split()
            require(kind=='blob' and mode in ('100644','100755'),'Unexpected project tree entry')
            rel=path.decode().removeprefix(PREFIX+name+'/'); p=src/rel
            require(regular(p),'Missing original source '+rel)
            data=p.read_bytes()
            require(hashlib.sha1(b'blob '+str(len(data)).encode()+b'\0'+data).hexdigest()==blob,'Original tag source bytes differ '+rel)
            expected[rel]=sha(data)
        require(inventory(src)==expected,'Incomplete checkout project '+name)
        project=WORK/'sources'/name; shutil.copytree(src,project)
        report['sources'][name]=expected
        ev=EVIDENCE/name; ev.mkdir()
        cache=WORK/'caches'/name; cache.mkdir(parents=True)
        require(not list(cache.iterdir()),'Cache not initially empty')
        common=[mvn,'--batch-mode','--no-transfer-progress','--strict-checksums','--settings',settings,'--global-settings',settings,
            '-Dmaven.repo.local='+str(cache),'-Dregelsuche.version='+VERSION,'-Dregelsuche.groupId='+GROUP,
            '-Dregelsuche.repository='+CENTRAL,'-DskipTests=false','-Dmaven.test.skip=false','-DfailIfNoTests=true',
            '-DargLine=-Xmx512m','-Dstyle.color=never']
        try:
            run([*common,'clean','verify'],project,name+'-verify')
            graph=ev/'runtime-dependencies.tgf'
            run([*common,'org.apache.maven.plugins:maven-dependency-plugin:3.8.1:tree','-Dscope=runtime','-DoutputType=tgf','-DoutputFile='+str(graph)],project,name+'-tree')
            tests=[]
            for p in sorted((project/'target/surefire-reports').glob('TEST-*.xml')):
                x=ET.parse(p).getroot(); cases=x.findall('testcase')
                require(x.tag=='testsuite' and int(x.attrib['tests'])==len(cases) and all(int(x.attrib.get(k,0))==0 for k in ('failures','errors','skipped')) and not any(x.findall('.//'+k) for k in ('failure','error','skipped')),'Unsuccessful JUnit suite')
                tests.extend(t.attrib['classname']+'#'+t.attrib['name'] for t in cases)
            require(sorted(tests)==sorted(s['tests']),'Exact JUnit inventory differs '+name)
            nodes=graph.read_text().splitlines(); require('#' in nodes,'Invalid graph')
            nodes=nodes[:nodes.index('#')]; require(nodes,'Empty graph')
            modules=set(); jars={}; ids=set()
            for i,line in enumerate(nodes):
                node=re.fullmatch(r'([0-9]+) ([^\s]+)',line); require(node,'Invalid graph node')
                require(node[1] not in ids,'Duplicate graph node'); ids.add(node[1]); c=node[2].split(':')
                if i==0:
                    require(len(c)==4 and c[0]=='example' and c[2]=='jar','Unexpected consumer root'); continue
                require(len(c)==5 and c[2]=='jar' and c[4] in ('compile','runtime'),'Unexpected runtime coordinate')
                require(not c[0].startswith(('org.springframework','org.hibernate','jakarta.persistence')) and not any(k in c[1].lower() for k in ('spring-','hibernate','persistence')),'Application dependency')
                filename=c[1]+'-'+c[3]+'.jar'; require(filename not in jars,'Duplicate runtime JAR')
                p=project/'target/dependency'/filename; cached=cache/c[0].replace('.','/')/c[1]/c[3]/filename
                require(regular(p) and regular(cached) and digest(p)==digest(cached),'Runtime copy mismatch')
                jars[filename]=digest(p)
                if c[1].startswith('regelsuche-') or c[0] in (GROUP,'de.regelsuche'):
                    require(c[0]==GROUP and c[3]==VERSION and c[1] not in modules,'Wrong product coordinates')
                    modules.add(c[1])
            require(modules==set(s['modules']),'Unexpected module closure '+name)
            require(set(jars)=={p.name for p in (project/'target/dependency').iterdir()},'Runtime copy inventory differs')
            products=[]
            for p in sorted(cache.rglob('*')):
                if not p.is_file() or p.suffix not in ('.jar','.pom'): continue
                parts=p.relative_to(cache).parts
                if len(parts)>=4 and (parts[-3].startswith('regelsuche-') or parts[:3]==('io','github','carstenartur') or parts[:2]==('de','regelsuche')):
                    products.append(product(cache,p,ev))
            required={GROUP.replace('.','/')+'/'+a+'/'+VERSION+'/'+a+'-'+VERSION+ext for a in modules for ext in ('.pom','.jar')}
            required|={GROUP.replace('.','/')+'/'+a+'/'+VERSION+'/'+a+'-'+VERSION+'.pom' for a in ('regelsuche-bom','regelsuche-parent')}
            require(required=={p['path'] for p in products},'Unexpected product inventory '+name)
            output=[run([java,'-Xmx512m','-cp','target/classes:target/dependency/*',s['main']],project,name+'-cli-'+str(i+1)) for i in range(s['runs'])]
            if name=='hello-rule-java25':
                require(output==['rule=hello-add-zero\nbefore=x + 0\nafter=x\nreplay=VERIFIED\nnegative=REJECTED\nproof=AUTHOR_SUPPLIED_IDENTITY\n'],'Hello CLI mismatch')
            elif name=='checked-math-java25':
                require(output[0].strip(),'Checked math CLI empty')
            else:
                prefix=('extension=hello\norigin=greeting-plugin\ngreeting=Hello Ada\ncatalog=' if name=='extension-runtime-java25' else 'provider=example-geometric-sequence-provider\noutcome=CONFIRMED\ncandidate=Plan[multiplier=2, input=Input[observed=[2, 4, 8, 16], holdout=[32, 64], maxMultiplier=6]]\ncounterexamples=[multiplier 1 predicts 2 but observed 4]\nevidenceHash=')
                require(len(output)==2 and output[0]==output[1] and re.fullmatch(re.escape(prefix)+r'sha256:[a-f0-9]{64}\n',output[0]),'CLI semantic or repeated identity mismatch')
            require(inventory(project)==expected,'Source modification '+name)
            report['consumers'].append({'name':name,'status':'PASSED','test_names':sorted(tests),'modules':sorted(modules),'runtime_jars':jars,
                 'products':products,'cli_sha256':[sha(x.encode()) for x in output],'sources_unchanged':True})
            save()
        finally:
            reports=project/'target/surefire-reports'
            if reports.is_dir(): shutil.copytree(reports,ev/'surefire-reports')
    require(len(report['consumers'])==4 and sum(len(c['test_names']) for c in report['consumers'])==37,'Incomplete qualification')
    require(len({m for c in report['consumers'] for m in c['modules']})==13,'Product module union differs')
    for s in plan:
        require(inventory(WORK/'sources'/s['name'])==report['sources'][s['name']],'Final source inventory differs')
    require(git('ls-remote','--tags','origin','refs/tags/v0.5.5','refs/tags/v0.5.5^{}').decode()==tag,'Public tag moved during audit')
    report['status']='PASSED'
try:
    save(); verify()
except BaseException as e:
    report.update(status='FAILED',error_type=type(e).__name__,error=str(e))
    raise
finally:
    report['finished_utc']=now();save()
