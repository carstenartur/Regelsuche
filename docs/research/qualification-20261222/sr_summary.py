from pathlib import Path
import json,csv,statistics
for d in sorted(Path('.').glob('results-*')):
 rows=[json.loads(p.read_text()) for p in sorted(d.glob('*.json'))]
 with open(d.name+'.tsv','w') as f:
  w=csv.writer(f,delimiter='\t',lineterminator='\n')
  cols=['dataset','target_noise','r2_test','mse_test','mae_test','model_size','time_time']
  w.writerow(cols)
  for r in rows:w.writerow([r[c] for c in cols])
 for prefix in ['feynman','strogatz']:
  a=[r['r2_test'] for r in rows if r['dataset'].startswith(prefix)]
  if a: print(d,prefix,len(a),sum(x>.99 for x in a),round(statistics.median(a),6),sum(x<0 for x in a))
