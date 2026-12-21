from subset import *
import subprocess,os,concurrent.futures
rs=stages()
assert len(rs)==987*6
tasks={l.split('\t')[0]:l for l in Path('tasks').read_text().splitlines()}
work=[tasks[r['key']]+'\t'+r['method']+'\n' for r in rs if r['method']!='ALL' and int(r['proposals'])>0 and (r['key'] in failed or r['key'] not in sets['development'])]
print(len(work),flush=True)
def run(i):
 with open('single'+str(i)+'.tsv','x') as out:
  subprocess.run(['java','-XX:-UsePerfData','-Xmx768m','-XX:ActiveProcessorCount=1','-cp','classes:'+os.environ['cp'],'Individual'],input=''.join(work[i::2]),text=True,stdout=out,check=True)
with concurrent.futures.ThreadPoolExecutor(2) as pool:list(pool.map(run,range(2)))
