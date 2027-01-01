"""Derive the offline gallery and independent browser expectations from a completed replay."""
import csv, hashlib, json
from pathlib import Path
import numpy as np

ids=['sim10/14321','sim02/2740','sim01/1','sim02/1441','sim06/7201','sim10/12961',
     'optimal/ISOFOTON_I-53_2017-06-29_90curves-1']
cases={}
seen=set()
duplicates=[]
with open('curves.bin','rb') as f:
    while h:=f.read(2):
        name=f.read(int.from_bytes(h,'big')).decode()
        n=int.from_bytes(f.read(4),'big')
        data=f.read(n*16)
        digest=hashlib.sha256(data).digest()
        if digest in seen: duplicates.append(name)
        seen.add(digest)
        if name in ids:
            v,i=np.frombuffer(data,'>f8').reshape(2,n)
            cases[name]=[name,n,v.tolist(),i.tolist()]
Path('duplicates.txt').write_text('\n'.join(duplicates)+'\n')
def save(file,value):
    Path(file).write_text(json.dumps(value,separators=(',',':'))+'\n')
save('samples.json',[cases[k] for k in ids])
with open('results.csv') as f:
    save('expected.json',{r['case']+' '+r['method']:r['indices'] for r in csv.DictReader(f) if r['case'] in ids})
