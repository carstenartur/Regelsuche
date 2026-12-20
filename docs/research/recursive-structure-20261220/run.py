from pathlib import Path
import os,json,hashlib,subprocess,sys,concurrent.futures,csv
panels=['independent','synthetic','development']
items=[]
seen=set()
for name in panels:
 folder=Path(name)
 meta=json.loads((folder/'manifest.json').read_text())
 assert len(meta)==dict(independent=160,synthetic=60,development=768)[name]
 for k,v in meta.items():
  files=[folder/(k+'.'+s) for s in ('train','external')]
  for f in files:assert hashlib.sha256(f.read_bytes()).hexdigest()==v[f.suffix[1:]]
  assert k not in seen
  seen.add(k)
  items.append(k+'\t'+'\t'.join(map(str,files))+'\n')
Path('tasks').write_text(''.join(items))
arm=sys.argv[1]
def run(j):
 out=Path(arm+str(j)+'.tsv')
 lines=items[j::3]
 with out.open('x') as stream:
  subprocess.run(['java','-Xmx768m','-XX:ActiveProcessorCount=1','-cp','classes:'+os.environ['cp'],'Batch',arm],input=''.join(lines),text=True,stdout=stream,check=True)
 assert [r.split('\t')[0] for r in out.read_text().splitlines()]==[r.split('\t')[0] for r in lines]
with concurrent.futures.ThreadPoolExecutor(3) as pool:list(pool.map(run,range(3)))
