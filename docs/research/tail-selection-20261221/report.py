"""Report paired changes. Run after compare.py and history.py."""
import csv, json, math, sys
from pathlib import Path
from collections import Counter

folder=Path(sys.argv[1])
def table(path):
    with path.open() as f:
        return {r[0]:r for r in csv.reader(f,delimiter='\t')}
models={k:r for p in sorted(folder.glob('part??.tsv')) for k,r in table(p).items()}
symbols=table(folder/'symbolic.tsv')
errors=table(folder/'export.tsv')
assert len(models)==896 and models.keys()==errors.keys()==symbols.keys()
tasks={panel+'/'+k:v['task'] for panel in ['development','independent']
       for k,v in json.loads(Path(panel+'/manifest.json').read_text()).items()}
def clean(x):
    return float(x) if math.isfinite(float(x)) else math.inf
with (folder/'paired.tsv').open('w') as stream:
    out=csv.writer(stream,delimiter='\t')
    out.writerow('id task historical reason changed error_old error_new hit_old hit_new symbolic_old symbolic_new extensions'.split())
    for k,m in sorted(models.items()):
        r=errors[k]
        s=symbols[k]
        out.writerow([k,tasks[k],s[3],m[7],m[8],r[3],r[7],r[2],r[6],s[1],s[2],m[22]])
for name,keys in [('444',[k for k in models if symbols[k][3]=='1']),
                  ('768',[k for k in models if k.startswith('development/')]),
                  ('128',[k for k in models if k.startswith('independent/')]),
                  ('896',list(models))]:
    assert len(keys)==int(name)
    print(name,Counter(models[k][7] for k in keys if models[k][8]=='true'))
    for tag,source,a,b in [('hits',errors,2,6),('symbol',symbols,1,2)]:
        print(tag,Counter((source[k][a],source[k][b]) for k in keys))
    pairs=[(clean(errors[k][3]),clean(errors[k][7])) for k in keys]
    print('extremes',Counter((a>1e6,b>1e6) for a,b in pairs),'nonfinite',Counter((math.isinf(a),math.isinf(b)) for a,b in pairs))
    print('better worse',sum(b<a for a,b in pairs),sum(b>a for a,b in pairs))
    print('extended',sum(int(models[k][22]) for k in keys),'extreme',sum(clean(models[k][27])>1e6 for k in keys))
    print('work',[(i,sum(int(models[k][i]) for k in keys),max(int(models[k][i]) for k in keys)) for i in [4,5,9,10,11]])
