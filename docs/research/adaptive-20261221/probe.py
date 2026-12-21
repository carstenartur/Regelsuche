from analyze import *
import os,subprocess
meta=cases()
rows=list(csv.DictReader(open('pairs.tsv'),delimiter='\t'))
tasks=''
for r in rows:
    if int(r['priority_pairHit']):
        k=r['id']
        stem=meta[k]['folder']+'/'+k
        tasks+='\t'.join([k,stem+'.train',stem+'.external',r['priority_grant'],r['priority_used']])+'\n'
with open('raw.tsv','w') as stream:
    subprocess.run(['java','-Xmx320m','-XX:ActiveProcessorCount=1','-XX:-UsePerfData','-cp',os.environ['CP'],
                    'de.regelsuche.math.algorithms.scientific.Probe'],input=tasks,text=True,stdout=stream,check=True)
