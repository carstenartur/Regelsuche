import csv,json,collections
from pathlib import Path
def read(p):return list(csv.DictReader(open(p),delimiter='\t'))
failed={r['id'] for r in read('cases.tsv')} if Path('cases.tsv').exists() else set()
meta={n:json.load(open(n+'/manifest.json')) for n in ('independent','synthetic','development')}
sets={'444':failed,'independent':set(meta['independent']),'clean':{k for k,v in meta['synthetic'].items() if not v['noise']},'noise':{k for k,v in meta['synthetic'].items() if v['noise']},'development':set(meta['development'])}
if failed and (len(failed) != 444 or not failed <= sets['development']):
    raise ValueError("Expected 444 historical keys in the development panel")
if not failed:
    del sets['444']
methods=['CENTERS','COEFFICIENTS','DIFFERENTIAL','DECOMPOSITION','RECURSION','ALL']
def stages():
 with open('methods.tsv') as stream:
  return list(csv.DictReader((l for l in stream if not l.startswith('[')),delimiter='\t'))
if __name__=='__main__':
 rs=stages()
 for name,ids in sets.items():
  print(name,len(ids))
  for m in methods:
   a=[r for r in rs if r['key'] in ids and r['method']==m and r['status']]
   print(m,len(a),*[sum(int(r[k])>0 for r in a) for k in ('proposals','rawHits','fittedHits','rankedHits')])
   if name=='444':print([meta['development'][r['key']]['task'] for r in a if int(r['rankedHits'])])
