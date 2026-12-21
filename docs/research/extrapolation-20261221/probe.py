from analyze import *
import subprocess,os
m=meta()
den=reads()['den']
if Path('retry-den.tsv').exists():den.update(load([Path('retry-den.tsv')]))
keys=[k for k in m if k in den and den[k]['offered']]
tasks=''.join(k+'\t'+'\t'.join(m[k]['folder']+'/'+k+'.'+part for part in ('train','external'))+'\n' for k in keys)
dest=sys.argv[1] if len(sys.argv)>1 else 'raw.tsv'
with open(dest,'w') as stream:
    subprocess.run(['java','-Xmx320m','-XX:-UsePerfData','-XX:ActiveProcessorCount=1','-cp',os.environ['CP'],
        'de.regelsuche.math.algorithms.scientific.Probe'],input=tasks,text=True,stdout=stream,check=True)
raw=list(csv.DictReader(open(dest),delimiter='\t'))
assert [v['id'] for v in raw]==keys
print(Counter((m[r['id']]['label'],r['external'],r['status']) for r in raw))
