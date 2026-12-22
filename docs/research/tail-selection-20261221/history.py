"""Audit the archived subset and evaluate symbolic recovery for paired expressions."""
import csv, gzip, json, sys
from pathlib import Path
from concurrent.futures import ProcessPoolExecutor
from symbol import work

def historical():
    path=Path('repo/docs/research/erbench/confirmation-20261212/completed/availability.tsv.gz')
    with gzip.open(path,'rt') as f:
        ids={'development/'+row['id'] for row in csv.DictReader(f,delimiter='\t')
             if row['solver']=='translated' and not row['passing_ranks']}
    assert len(ids)==444
    return ids

if __name__=='__main__':
    folder=Path(sys.argv[1])
    ids=historical()
    data={r[0]:r for r in csv.reader((folder/'export.tsv').open(),delimiter='\t')}
    assert ids<=data.keys()
    for col in (2,6):
        print('444',col,sum(data[k][col]=='1' for k in ids),sum(float(data[k][col+1])>1e6 for k in ids))
    labels=json.loads(Path('results/labels.json').read_text())
    rows=[line.split('\t') for p in sorted(folder.glob('part??.tsv')) for line in p.read_text().splitlines()]
    saved={}
    # Reuse only results for exactly identical baseline expressions.
    if Path('stability/wide/symbolic.tsv').exists():
        saved={k:v for k,_,v,_ in (l.split() for l in open('stability/wide/symbolic.tsv'))}
        original={r[0]:r[21] for p in Path('stability/wide').glob('part??.tsv')
                  for r in (l.split('\t') for l in p.read_text().splitlines())}
        assert len(saved)==len(original)==896 and all(original[r[0]]==r[16] for r in rows)
    with ProcessPoolExecutor(4) as pool, (folder/'symbolic.tsv').open('w') as f:
        futures={(r[0],r[j]):pool.submit(work,(r[0],labels[r[0]],r[j]))
                 for r in rows for j in ([16,21] if r[21]!=r[16] else [16])
                 if j==21 or r[0] not in saved}
        for r in rows:
            k=r[0]
            before=saved[k] if k in saved else futures[k,r[16]].result()
            after=before if r[16]==r[21] else futures[k,r[21]].result()
            print(k,before,after,int(k in ids),sep='\t',file=f)
