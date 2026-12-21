from pathlib import Path
import math,csv,statistics
def load(files):
    out={}
    for file in files:
        for line in Path(file).read_text().splitlines():
            r=line.split('\t')
            assert len(r)==29 and r[0] not in out and r[1]=='COMPLETED',r[:3]
            assert 0<=int(r[2])<=19900000 and 0<=int(r[3])<=20000000 and int(r[5])<=100000
            out[r[0]]=r
    return out
def write(name,items):
    with open(name,'w') as f:
        w=csv.DictWriter(f,fieldnames=items[0],delimiter='\t',lineterminator='\n')
        w.writeheader()
        w.writerows(items)
def err(v):
    x=float(v)
    return x if math.isfinite(x) else math.inf
def evaluate(partial=False):
    base=load(sorted(Path('reference').glob('*.tsv')))
    runs=load(['0.tsv','2.tsv'])
    groups={line.split('\t')[0]:line.split('\t')[1].split('/')[0] for line in Path('full.list').read_text().splitlines()}
    assert len(base)==672 and len(groups)==720
    if not partial:
        base.update(load(['control.tsv']))
        assert base.keys()==runs.keys()==groups.keys()
    pairs=[]
    for k in sorted(base.keys()&runs.keys()):
        a,b=base[k],runs[k]
        assert int(b[2])-int(b[17])==int(a[2]),k
        assert int(b[20]) or (a[3:17]==b[3:17] and a[24]==b[24]),k
        assert b[13]!='0' or b[24]=='true'
        pairs.append(dict(case=k,group=groups[k],base=int(a[13]=='0'),linked=int(b[13]=='0'),base_any=int(a[24]=='true'),
             linked_any=int(b[24]=='true'),base_error=a[14],error=b[14],base_invalid=int(a[12]),invalid=int(b[12]),
             changed=int(a[16]!=b[16]),added=int(b[20]),raw=int(b[22]=='true'),picked_before_edge=int(b[23]=='true'),
             kind=b[21],base_gen=int(a[2]),gen=int(b[2]),base_fit=int(a[3]),fit=int(b[3]),checks=int(b[5]),formula=b[16]))
    write('pairs.tsv',pairs)
    summary=[]
    def group(name,rs):
        if not rs:return
        def total(key):return sum(r[key] for r in rs)
        def p95(key):return sorted(err(r[key]) for r in rs)[math.ceil(.95*len(rs))-1]
        summary.append(dict(group=name,n=len(rs),**{key:total(key) for key in ['base','linked','base_any','linked_any','changed','added','raw','picked_before_edge','base_invalid','invalid','base_gen','gen','base_fit','fit','checks']},
          plus=sum(r['linked']>r['base'] for r in rs),minus=sum(r['linked']<r['base'] for r in rs),
          better=sum(err(r['error'])<err(r['base_error']) for r in rs),worse=sum(err(r['error'])>err(r['base_error']) for r in rs),
          median_base=statistics.median(err(r['base_error']) for r in rs),median=statistics.median(err(r['error']) for r in rs),
          p95_base=p95('base_error'),p95=p95('error')))
    for name in ['history','panel','holdout','bonus','trial','confirmatory','chains']:
        sub=[r for r in pairs if r['group']==name]
        group(name,sub)
        if name=='chains':
            for tag in sorted(set(r['case'].rsplit('-',1)[0] for r in sub)):
                group(tag,[r for r in sub if r['case'].rsplit('-',1)[0]==tag])
    group('prior independent',[r for r in pairs if r['group'] not in ['history','chains']])
    write('summary.tsv',summary)
    print('Compared',len(pairs))
if __name__=='__main__':evaluate()
