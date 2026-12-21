import csv,hashlib,json
from pathlib import Path

arms=('chain','guard','both')
def panels():
    rows={}
    for folder in ('development','independent','synthetic','stress'):
        if folder=='development' and not Path('cases.tsv').exists():continue
        data=json.loads(Path(folder,'manifest.json').read_text())
        if folder=='development':
            cohort={r['id'] for r in csv.DictReader(open('cases.tsv'),delimiter='\t')}
            data={k:v for k,v in data.items() if k in cohort}
        assert len(data)==dict(development=444,independent=128,synthetic=96,stress=24)[folder]
        for k,v in data.items():
            assert k not in rows
            paths=[Path(folder,k+'.'+s) for s in ('train','external')]
            for p in paths:assert hashlib.sha256(p.read_bytes()).hexdigest()==v[p.suffix[1:]]
            rows[k]=dict(v,folder=folder,label=v.get('panel',folder),line=k+'\t'+'\t'.join(map(str,paths))+'\n')
    assert len({v['group'] for v in rows.values() if v['folder']=='independent'})==64
    return rows

if __name__=='__main__':
    for v in panels().values():print(v['line'],end='')
