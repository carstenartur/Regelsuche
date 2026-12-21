"""Recompute both arms whenever either arm times out. Also handles the final blind draws."""
from analyze import *
import subprocess,os
m=meta()
run=sys.argv[1]
if run=='last':
    keys=[k for k,v in m.items() if v['folder']=='last']
else:
    keys=sorted({k for r in reads().values() for k,v in r.items() if v['status']=='TIME_LIMIT'})
if not keys:sys.exit()
tasks=''.join(k+'\t'+'\t'.join(m[k]['folder']+'/'+k+'.'+part for part in ('train','external'))+'\n' for k in keys)
for mode,a in [('priority','base'),('full','den')]:
    p=Path(('last-'+mode if run=='last' else 'retry-'+a)+'.tsv')
    with p.open('w') as stream:
        subprocess.run(['java','-Xmx384m','-XX:-UsePerfData','-XX:ActiveProcessorCount=1','-cp',os.environ['CP'],'Batch',mode],
                       input=tasks,stdout=stream,text=True,check=True)
    assert list(load([p]))==keys
