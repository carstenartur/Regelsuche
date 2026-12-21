"""One worker for the locked confirmation panel and paired recovery from deadline overruns."""
import subprocess,os,sys
from analyze import *
meta=cases()
if sys.argv[1]=='extra':
    keys=[k for k,v in meta.items() if v['folder']=='confirm']
else:
    keys=sorted({k for a in arms for k,v in load(tables(a)).items() if v['status']=='TIME_LIMIT'})
if not keys:sys.exit()
for a in arms:
    name=sys.argv[1]+'-'+a
    tasks=''.join(k+'\t'+'\t'.join(meta[k]['folder']+'/'+k+'.'+part for part in ('train','external'))+'\n' for k in keys)
    cp=os.environ['PILOT'] if a=='balance' else os.environ['CP']
    with open(name+'.tsv','w') as out,open(name+'.log','w') as err:
        subprocess.run(['java','-Xmx384m','-XX:ActiveProcessorCount=1','-XX:-UsePerfData','-cp',cp,'Batch',a],
            text=True,input=tasks,stdout=out,stderr=err,check=True)
    assert list(load([Path(name+'.tsv')]))==keys
