import os,sys,ast,csv,json,hashlib,struct
from pathlib import Path
sys.path[:0]=['py','author/src']
import numpy as np
from benchmark import generate_problems
db={r['task_ID']:r for r in csv.DictReader(open('author/train.csv'))}
ref={}
for panel in ['development','independent']:
 for k,m in json.load(open(panel+'/manifest.json')).items():
  row=db[m['task']]
  np.random.seed((int(m['group'][:8],16)+m['seed'])%2**32)
  ex,=generate_problems([dict(expression=row['expression'],support=ast.literal_eval(row['support']),dtype=row['dtype'])],[64],0.,[.5],verbose=False)
  for suffix,x,y in [('train','X','y'),('external','X_eval','y_eval')]:
   b=struct.pack('>ii',*ex[x].shape)+np.column_stack([ex[x],ex[y]]).astype('>f8').tobytes()
   assert hashlib.sha256(b).hexdigest()==m[suffix] and b==Path(panel+'/'+k+'.'+suffix).read_bytes()
  ref[panel+'/'+k]=ex['expression']
Path('results/labels.json').write_text(json.dumps(ref,sort_keys=True))
