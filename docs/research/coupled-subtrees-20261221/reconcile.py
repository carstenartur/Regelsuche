"""Reconcile completed batches. Replay all variants for every timeout, preserving original results."""
from panels import panels,arms
import subprocess,os,csv
from pathlib import Path
import sys
meta=panels()
def parse(lines):
    out={}
    for line in lines:
        r=line.rstrip('\n').split('\t')
        if len(r)!=9 or not line.endswith('\n') or r[0] not in meta or r[1] not in ('COMPLETED','EVALUATION_LIMIT','TIME_LIMIT','GENERATION_LIMIT'):continue
        assert r[0] not in out and r[3] in ('true','false')
        float(r[4])
        for v in r[5:8]:int(v)
        out[r[0]]=line
    return out

def replay(arm,ids,dest):
    if not ids:return {}
    if not dest.exists():
        p=subprocess.run(['java','-XX:-UsePerfData','-Xmx768m','-XX:ActiveProcessorCount=1','-cp',os.environ['CP'],'Batch',arm],
                         input=''.join(meta[k]['line'] for k in sorted(ids)),text=True,stdout=subprocess.PIPE,check=True)
        assert set(parse(p.stdout.splitlines(True)))==ids
        dest.write_text(p.stdout)
    rows=parse(dest.read_text().splitlines(True))
    assert set(rows)==ids
    return rows

if __name__=='__main__':
    data={}
    for arm in arms:
        files=sorted(Path('.').glob(arm+'-*-?.tsv'))
        rows=parse(line for file in files for line in file.read_text().splitlines(True))
        missing=set(meta)-rows.keys()
        print(arm,'missing',len(missing),flush=True)
        if missing and '--recover' not in sys.argv:raise ValueError('incomplete batch')
        rows.update(replay(arm,missing,Path('recovered_'+arm+'.tsv')))
        data[arm]=rows
    timed={k for rows in data.values() for k,v in rows.items() if v.split('\t')[1]=='TIME_LIMIT'}
    print('timed',len(timed),flush=True)
    for arm,rows in data.items():
        rows.update(replay(arm,timed,Path('retry_'+arm+'.tsv')))
        Path(arm+'.tsv').write_text(''.join(rows[k] for k in meta))
