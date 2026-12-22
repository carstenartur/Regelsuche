"""Reconcile per-case search and guard audits; never impute abstentions as correct."""
import math,statistics,struct,sys
from pathlib import Path
from collections import Counter

def read(files,size):
    rows={}
    for file in files:
        for line in Path(file).read_text().splitlines():
            row=line.split('\t')
            assert len(row)==size and row[0] not in rows,(file,row[0])
            rows[row[0]]=row
    return rows

def audit():
    tasks={r[0]:r for line in Path('full.list').read_text().splitlines() if (r:=line.split('\t'))}
    old=read(['raw.tsv','raw-independent.tsv'],29)
    if len(sys.argv)>1:
        direct=read([sys.argv[1]],28)
        runs={k:r[:18]+r[21:23]+r[26:] for k,r in direct.items()}
        repeat={k:r for k,r in direct.items() if r[8]=='true' or int(r[21])+int(r[22])}
        assert all(r[9:12]==r[18:21] and r[23:26]==['0','0','0'] for k,r in direct.items() if k not in repeat)
    else:
        runs=read(['0.tsv','1.tsv','2.tsv'],22)
        repeat=read(['local.tsv'],28)
    assert len(tasks)==564 and runs.keys()==tasks.keys()==old.keys()
    expected={k for k,r in runs.items() if r[8]=='true' or int(r[18])+int(r[19]) or r[1]=='TIME_LIMIT'}
    assert expected==repeat.keys(),(expected-repeat.keys(),repeat.keys()-expected)
    finite=read([sys.argv[2] if len(sys.argv)>2 else 'finite.tsv'],28)
    assert set(finite)=={k for k,r in runs.items() if int(r[9])}
    pairs=[]
    for k,t in tasks.items():
        r=runs[k]
        if k in repeat:
            new=repeat[k]
            assert new[:18]==r[:18] and new[21:23]==r[18:20] and new[26:]==r[20:],k
            r=new
        else:
            assert r[8]=='false' and r[9:12]==r[12:15]==r[15:18] and r[18:20]==['0','0']
            r=r[:18]+r[9:12]+r[18:20]+['0','0','0']+r[20:]
        assert r[1]=='COMPLETED' and r[2:4]==old[k][2:4] and r[26]==old[k][21],k
        assert r[11]==old[k][18] and (r[10]=='0')==(old[k][17]=='true'),k
        assert int(r[18])==0 and r[25]==r[9]
        with open(t[2],'rb') as f:n=struct.unpack('>i',f.read(4))[0]
        group=('history' if '-' not in k else t[2].split('/')[0])
        if k in finite:
            f=finite[k]
            assert f[:18]==r[:18] and f[26:]==r[26:] and int(f[18])==0
            assert int(f[23])+int(f[24])==int(r[9])
            conservative=f[18:21]+f[23:25]
        else:
            conservative=r[9:12]+['0','0']
        pairs.append([group,str(n)]+r+conservative)
    header='group n id termination generation fitting risk resolved pool probes changed invalid_before miss_before err_before invalid_fixed miss_fixed err_fixed invalid_strict miss_strict err_strict invalid_point miss_point err_point strict_alt strict_empty point_alt point_median point_domain before fixed invalid_finite miss_finite err_finite finite_alt finite_median'.split()
    assert len(header)==len(pairs[0])
    with open('comparison.tsv','w') as f:
        print(*header,sep='\t',file=f)
        for row in pairs:print(*row,sep='\t',file=f)
    with open('metrics.tsv','w') as out:
        print('group','method','cases','points','passed','wins','losses','invalid_cases','invalid_points','nonfinite_errors','median','p95','p99','improved','worse',sep='\t',file=out)
        for g in ['history','panel','holdout']:
            rows=[r[2:] for r in pairs if r[0]==g]
            n=sum(int(r[1]) for r in pairs if r[0]==g)
            print(g,Counter(r[4] for r in rows),'changed',sum(r[8]=='true' for r in rows),
                  'alternate',sum(int(r[23]) for r in rows),'median',sum(int(r[24]) for r in rows),
                  'affected_cases',sum(int(r[23])+int(r[24])>0 for r in rows))
            def err(v):
                return float(v) if math.isfinite(float(v)) else math.inf
            for i,method in enumerate(['before','fixed','strict','point','finite']):
                col=28 if i==4 else 9+3*i
                e=sorted(err(r[col+2]) for r in rows)
                print(g,method,len(rows),n,sum(r[col+1]=='0' for r in rows),
                  sum(r[col+1]=='0' and r[10]!='0' for r in rows),sum(r[col+1]!='0' and r[10]=='0' for r in rows),
                  sum(int(r[col])>0 for r in rows),sum(int(r[col]) for r in rows),
                  e.count(math.inf),statistics.median(e),e[math.ceil(.95*len(e))-1],e[math.ceil(.99*len(e))-1],
                  sum(err(r[col+2])<.99*err(r[11]) for r in rows),sum(err(r[11])<.99*err(r[col+2]) for r in rows),
                  sep='\t',file=out)
    print('replays',len(repeat))
    print(Path('metrics.tsv').read_text())
if __name__=='__main__':audit()
