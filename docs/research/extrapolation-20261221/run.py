from pathlib import Path
import sys,subprocess,os,json,hashlib,concurrent.futures
arm=sys.argv[1]
tasks={}
for folder in sys.argv[2:]:
    for k,v in json.loads(Path(folder,'manifest.json').read_text()).items():
        paths=[Path(folder,k+'.'+s) for s in ('train','external')]
        for p in paths:assert hashlib.sha256(p.read_bytes()).hexdigest()==v[p.suffix[1:]]
        assert k not in tasks
        tasks[k]=k+'\t'+'\t'.join(map(str,paths))+'\n'
def run(i):
    path=Path(arm+str(i)+'.tsv')
    done=path.read_text().splitlines(True) if path.exists() else []
    if done and not done[-1].endswith('\n'):done.pop()
    keys=list(tasks)[i::4]
    assert [r.split('\t')[0] for r in done]==keys[:len(done)]
    path.write_text(''.join(done))
    with path.open('a') as out,open(arm+str(i)+'.log','a') as err:
        subprocess.run(['java','-Xmx384m','-XX:ActiveProcessorCount=1','-XX:-UsePerfData','-cp',os.environ['CP'],'Batch',arm],text=True,input=''.join(tasks[k] for k in keys[len(done):]),stdout=out,stderr=err,check=True)
    assert [l.split('\t')[0] for l in path.read_text().splitlines()]==keys
with concurrent.futures.ThreadPoolExecutor(4) as pool:list(pool.map(run,range(4)))
