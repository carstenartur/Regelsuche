"""Disable transformed pairs while retaining the residual decision on clean synthetic cases."""
from analyze import *
import os,subprocess,concurrent.futures
meta=cases()
keys=[k for k,v in meta.items() if v['folder'] in ('laws','confirm') or v['label'] in ('clean','retained','old_product','old_offset','check_clean')]
def run(j):
    tasks=''.join(k+'\t'+'\t'.join(meta[k]['folder']+'/'+k+'.'+part for part in ('train','external'))+'\n' for k in keys[j::2])
    with open('route'+str(j)+'.tsv','w') as out,open('route'+str(j)+'.log','w') as err:
        subprocess.run(['java','-Xmx320m','-XX:ActiveProcessorCount=1','-XX:-UsePerfData','-cp',os.environ['CP'],'Batch','route'],
               text=True,input=tasks,stdout=out,stderr=err,check=True)
if '--summary' not in sys.argv:
    with concurrent.futures.ThreadPoolExecutor(2) as pool:list(pool.map(run,range(2)))
data=load(Path('.').glob('route?.tsv'))
assert set(data)==set(keys) and all(t['status']!='TIME_LIMIT' for t in data.values())
for label in sorted({meta[k]['label'] for k in keys}):
    group=[data[k] for k in keys if meta[k]['label']==label]
    print(label,len(group),sum(r['hit'] for r in group))
