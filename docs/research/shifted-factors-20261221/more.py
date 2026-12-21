from safety import *
import subprocess,os
m=panels()
old={line.split('\t')[0] for line in Path('safety-reference.tsv').read_text().splitlines() if line.split('\t')[3]=='true'}
selected={k:v for k,v in m.items() if v['folder'] in ('fresh','novel','confirm')}
selected.update({k:v for k,v in safety().items() if k in old})
with open('expanded.tsv','x') as out:
    subprocess.run(['java','-XX:-UsePerfData','-Xmx384m','-XX:ActiveProcessorCount=1','-cp',os.environ['CP'],'Batch','expanded'],
                   input=''.join(v['line'] for v in selected.values()),text=True,stdout=out,check=True)
