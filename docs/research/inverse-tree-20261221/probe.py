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
with open(arm+'.tsv','w') as f:
    subprocess.run(['java','-Xmx300m','-XX:ActiveProcessorCount=1','-XX:-UsePerfData','-cp',os.environ['CP'],'de.regelsuche.math.algorithms.scientific.Probe',arm],text=True,input=''.join(tasks.values()),stdout=f,check=True)
