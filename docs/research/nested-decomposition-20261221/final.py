"""Reconcile all paired decisions, independent panels and stage results."""
from stats import meta,groups,cohort,table,write
from pathlib import Path
from collections import Counter
import csv,json,math,struct


def load(prefix,n):
    out={}
    for i in range(n):
        with open(prefix+str(i)+'.tsv') as f:
            for r in csv.reader(f,delimiter='\t'):
                if r[0].startswith('[') and 'perf,memops' in r[0]:
                    continue
                k,status,model,ok,err,nprov,hits,direct,formula=r
                assert k not in out and ok in ('true','false')
                assert status in ('COMPLETED','EVALUATION_LIMIT','TIME_LIMIT','GENERATION_LIMIT'),status
                out[k]=dict(success=int(ok=='true'),status=status,error=float(err),model=model,rank=int(int(hits)>0))
    return out


def add_panel(folder,name):
    add=json.loads(Path(folder,'manifest.json').read_text())
    assert not meta.keys() & add.keys()
    groups[name]=set(add)
    meta.update({k:dict(panel=folder,**v) for k,v in add.items()})


def zero(key):
    buf=Path(meta[key]['panel'],key+'.external').read_bytes()
    n,d=struct.unpack_from('>ii',buf)
    return int(all(abs(t[-1])<=1e-8+1e-6*abs(t[-1]) for t in struct.iter_unpack('>'+str(d+1)+'d',buf[8:])))


def combine(a,b):
    assert not a.keys() & b.keys()
    return {**a,**b}


def audit():
    add_panel('confirmation/independent','fresh')
    add_panel('confirmation/synthetic','random')
    add_panel('chain/probe','deep')
    assert len(meta)==1296
    base=combine(load('extended',3),load('balanced/extended',3))
    first=combine(load('nested',3),load('balanced/first',3))
    balanced=load('balanced/nested',3)
    added=load('chain/addition',2)
    assert base.keys()==first.keys()==balanced.keys() and len(base)==1216
    s={(r['key'],r['method']):r for f in ['methods.tsv','balanced/methods.tsv','chain/remaining.tsv','chain/results.tsv'] for r in table(f)}
    assert len(s)==4160+1216+1296
    assert set(added)=={k for k in balanced if int(s[k,'chain']['proposals'])}
    chain=combine({**balanced,**added},load('chain/chain',2))
    base=combine(base,load('chain/extended',2))
    balanced=combine(balanced,load('chain/nested',2))
    assert base.keys()==balanced.keys()==chain.keys()==meta.keys()
    panels={'base':base,'first':first,'balanced':balanced,'chain':chain}
    rows=[]
    for k,item in meta.items():
        row=dict(key=k,group=item['group'],task=item.get('task',''),seed=item['seed'],panel=item['panel'],
                 depth=item.get('depth',''),priorMiss=int(k in cohort),zeroPass=zero(k))
        for arm,source in panels.items():
            for field in ('success','status','error','model','rank'):
                row[arm+'_'+field]=source[k][field] if k in source else ''
        for m in ['flat','unary','noRatio','all','balanced','chain']:
            for field in ['proposals','rawHits','fittedHits','rankedHits']:
                row[m+'_'+field]=s.get((k,m),{}).get(field,'')
        rows.append(row)
    write('final-pairs.tsv',rows)
    if cohort: write('analysis-444.tsv',[r for r in rows if r['priorMiss']])
    summary=[]
    for name,ids in groups.items():
        for label,arm in panels.items():
            if not ids<=arm.keys(): continue
            delta={k:arm[k]['success']-base[k]['success'] for k in ids}
            byfamily=Counter()
            for k,v in delta.items():byfamily[meta[k]['group']]+=v
            nonzero={r['key'] for r in rows if not r['zeroPass']} & ids
            complete={k for k in ids if arm[k]['status']==base[k]['status']=='COMPLETED'}
            total=lambda src,keys:sum(src[k]['success'] for k in keys)
            summary.append(dict(panel=name,variant=label,n=len(ids),families=len(byfamily),hits=total(arm,ids),
                won=list(delta.values()).count(1),lost=list(delta.values()).count(-1),positive=sum(v>0 for v in byfamily.values()),
                negative=sum(v<0 for v in byfamily.values()),ranked=sum(arm[k]['rank'] for k in ids),nonzero=len(nonzero),nonzeroHits=total(arm,nonzero),
                complete=len(complete),completeBase=total(base,complete),completeHits=total(arm,complete)))
            if label=='chain':
                for k,v in sorted(delta.items()):
                    if v and name in ('development','independent','fresh'):
                        print('changed',name,k,meta[k]['task'],v,k in cohort,zero(k))
                changes=Counter()
                for k in ids:
                    a,b=base[k]['error'],arm[k]['error']
                    changes['same' if a==b or (math.isnan(a) and math.isnan(b)) else 'lower' if b<a else 'higher/undefined']+=1
                print(name,changes)
        for m in ['flat','unary','noRatio','all','balanced','chain']:
            measures=[s[k,m] for k in ids if (k,m) in s]
            if measures:print(name,m,*[sum(int(r[field])>0 for r in measures) for field in ('proposals','rawHits','fittedHits','rankedHits')])
    write('final-summary.tsv',summary)
    for name in ['random','deep']:
        for d in range(1,8):
            ids={k for k in groups[name] if meta[k]['depth']==d}
            if ids: print(name,d,len(ids),*[total(p,ids) for p in (base,balanced,chain)])
    for name,arm in panels.items():print(name,Counter(r['status'] for r in arm.values()))


if __name__=='__main__':audit()
