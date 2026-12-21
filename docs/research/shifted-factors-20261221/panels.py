import csv,json,hashlib
from pathlib import Path
def panels():
    rows={}
    for folder in ('fresh','independent','novel','development','confirm'):
        if folder=='development' and not Path('cases.tsv').exists():continue
        data=json.loads(Path(folder,'manifest.json').read_text())
        if folder=='development':
            cohort={r['id'] for r in csv.DictReader(open('cases.tsv'),delimiter='\t')}
            data={k:v for k,v in data.items() if k in cohort}
        if folder=='novel':data={k:v for k,v in data.items() if v['panel'] in ('product','offset','noise')}
        assert len(data)==dict(development=444,independent=96,fresh=96,novel=40,confirm=36)[folder]
        for k,v in data.items():
            assert k not in rows
            paths=[Path(folder,k+'.'+s) for s in ('train','external')]
            for p in paths:assert hashlib.sha256(p.read_bytes()).hexdigest()==v[p.suffix[1:]]
            label=v.get('mode',folder) if folder!='novel' else 'old_'+v['panel']
            rows[k]=dict(v,folder=folder,label=label,line=k+'\t'+'\t'.join(map(str,paths))+'\n')
    return rows
if __name__=='__main__':
    for v in panels().values():print(v['line'],end='')
