import csv,json,hashlib
from pathlib import Path
def panels():
    rows={}
    for folder in ('independent','novel','synthetic','development','confirm','holdout'):
        if folder=='development' and not Path('cases.tsv').exists():continue
        data=json.loads(Path(folder,'manifest.json').read_text())
        if folder=='development':
            cohort={r['id'] for r in csv.DictReader(open('cases.tsv'),delimiter='\t')}
            data={k:v for k,v in data.items() if k in cohort}
        if folder=='synthetic':data={k:v for k,v in data.items() if v['panel']=='outside'}
        assert len(data)==dict(development=444,independent=96,synthetic=24,novel=72,confirm=36,holdout=24)[folder]
        for k,v in data.items():
            assert k not in rows
            paths=[Path(folder,k+'.'+s) for s in ('train','external')]
            for p in paths:assert hashlib.sha256(p.read_bytes()).hexdigest()==v[p.suffix[1:]]
            rows[k]=dict(v,folder=folder,label=v.get('panel',folder),line=k+'\t'+'\t'.join(map(str,paths))+'\n')
    return rows
if __name__=='__main__':
    for v in panels().values():print(v['line'],end='')
