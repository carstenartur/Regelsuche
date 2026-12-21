"""Recompute the aggregate and case-level summaries without rerunning Java."""
import csv
import json
import math
import struct
from collections import Counter
from pathlib import Path


def table(path):
    with open(path) as stream:
        return list(csv.DictReader(stream,delimiter='\t'))


def write(path,rows):
    with open(path,'w',newline='') as stream:
        out=csv.DictWriter(stream,fieldnames=rows[0],delimiter='\t',lineterminator='\n')
        out.writeheader()
        out.writerows(rows)


def load(arm):
    data={}
    for i in range(3):
        with open(arm+str(i)+'.tsv') as stream:
            for r in csv.reader(stream,delimiter='\t'):
                k,status,model,ok,err,n,hits,direct,formula=r
                assert ok in ('true','false') and k not in data and status!='UNSUPPORTED_WIDTH'
                data[k]=(int(ok=='true'),status,model,float(err),int(hits)>0)
    return data


def zero(k):
    buf=Path(meta[k]['panel'], k+'.external').read_bytes()
    n,d=struct.unpack_from('>ii',buf)
    return all(abs(t[-1])<=1e-8+1e-6*abs(t[-1]) for t in struct.iter_unpack('>'+str(d+1)+'d',buf[8:]))


meta={k:dict(panel=p,**v) for p in ['development','independent','synthetic']
      for k,v in json.loads(Path(p,'manifest.json').read_text()).items()}
cohort={r['id'] for r in table('cases.tsv')} if Path('cases.tsv').exists() else set()
groups={p:{k for k,v in meta.items() if v['panel']==p} for p in ['development','independent']}
if cohort:
    assert len(cohort)==444 and cohort<=groups['development']
    groups['444']=cohort
for name,noisy in [('clean',False),('noise',True)]:
    groups[name]={k for k,v in meta.items() if v['panel']=='synthetic' and v['noise']==noisy}
modes=['flat','unary','noRatio','all']


def summarize():
    a,b=load('extended'),load('nested')
    rows=table('methods.tsv')
    diag={(r['key'],r['method']):r for r in rows}
    assert len(rows)==len(diag)==4160
    assert a.keys()==b.keys()==meta.keys() and len(a)==1040
    print('stages',Counter(r['status'] for r in rows))
    out=[]
    for k,item in meta.items():
        v=dict(key=k,panel=item['panel'],family=item['group'],seed=item['seed'],task=item.get('task',''),
               priorMiss=int(k in cohort),zeroPass=int(zero(k)),before=a[k][0],after=b[k][0],
               delta=b[k][0]-a[k][0],oldStatus=a[k][1],newStatus=b[k][1],oldModel=a[k][2],
               newModel=b[k][2],oldError=a[k][3],newError=b[k][3],oldRank=a[k][4],newRank=b[k][4])
        for method in modes:
            for key in ['proposals','rawHits','fittedHits','rankedHits']:
                v[method+'_'+key]=int(diag[k,method][key])
        out.append(v)
    write('pairs.tsv',out)
    if cohort:
        write('cases-444.tsv',[v for v in out if v['priorMiss']])
    summary=[]
    for name,ids in groups.items():
        rs=[v for v in out if v['key'] in ids]
        fam=Counter()
        for v in rs:
            fam[v['family']]+=v['delta']
        summary.append(dict(panel=name,cases=len(rs),families=len(fam),
            before=sum(v['before'] for v in rs),after=sum(v['after'] for v in rs),
            gained=sum(v['delta']==1 for v in rs),lost=sum(v['delta']==-1 for v in rs),
            positive=sum(s>0 for s in fam.values()),negative=sum(s<0 for s in fam.values())))
        print(name,summary[-1])
        print('ranks',Counter((v['oldRank'],v['newRank']) for v in rs))
        print('status',Counter((v['oldStatus'],v['newStatus']) for v in rs))
        print('error',Counter('same' if v['oldError']==v['newError'] or math.isnan(v['oldError']) and math.isnan(v['newError'])
              else 'lower' if v['newError']<v['oldError'] else 'higher/undefined' for v in rs))
        for test,subset in [('nonzero',[v for v in rs if not v['zeroPass']]),
                            ('completed',[v for v in rs if v['oldStatus']==v['newStatus']=='COMPLETED'])]:
            print(test,len(subset),sum(v['before'] for v in subset),sum(v['after'] for v in subset))
        for m in modes:
            print(m,*[sum(v[m+'_'+q]>0 for v in rs) for q in ['proposals','rawHits','fittedHits','rankedHits']])
    write('aggregate.tsv',summary)
    for v in out:
        if v['delta']:
            print('change',v['task'] or v['family'],v['seed'],v['delta'],v['priorMiss'],v['zeroPass'])
    for f in sorted(set(meta[k]['group'] for k in groups['clean'])):
        rs=[v for v in out if v['family']==f and v['key'] in groups['clean']]
        print(f,sum(v['before'] for v in rs),sum(v['after'] for v in rs),
              [sum(v[m+'_rankedHits']>0 for v in rs) for m in modes])


if __name__=='__main__':
    summarize()
