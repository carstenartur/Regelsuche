"""Paired comparison. Consume test labels only after both selections have been frozen."""
import csv,math,statistics
from pathlib import Path
from motifs import write,rows

def load(files,n=29,prefix=''):
    out={}
    for file in files:
        for line in Path(file).read_text().splitlines():
            r=line.split('\t')
            k=prefix+r[0]
            assert len(r)==n and k not in out and r[1]=='COMPLETED',(k,len(r),r[1])
            assert 0<=int(r[2])<=20000000 and 0<=int(r[3])<=20000000
            out[k]=r
    return out

def err(v):
    x=float(v)
    return x if math.isfinite(x) else math.inf

def evaluate():
    old=rows('prior-pairs.tsv')
    sel=load([f'{i}.tsv' for i in range(3)])
    ref=load([f'reference/{i}.tsv' for i in range(3)],37)
    ref.update(load(['reference/candidate.tsv'],37,'bonus/'))
    assert len(sel)==612 and sel.keys()==old.keys()==ref.keys()
    base=load(['base.tsv'])
    full=load(['full.tsv'])
    plain=load(['plain.tsv'])
    assert len(full)==48 and base.keys()==full.keys()==plain.keys() and not set(full)&set(sel)
    records=[]
    for k,b in sorted({**sel,**full}.items()):
        if k in sel:
            a=ref[k]
            g=old[k]['group']
            assert old[k]['formula']==a[26] and int(old[k]['candidate'])==int(a[10]=='0')
            expression=a[26]
            anyhit=a[35]=='true'
        else:
            a=base[k]
            g='trial'
            expression=a[15]
            anyhit=a[24]=='true'
            assert a[2]==str(int(plain[k][2])-int(plain[k][17]))
        assert int(b[2])-int(b[17])==int(a[2]),k
        assert int(b[5])<=100000 and int(b[2])<=19900000
        assert b[13]!='0' or b[24]=='true'
        records.append(dict(case=k,group=g,base=int(a[10]=='0'),before=int(b[10]=='0'),after=int(b[13]=='0'),
            base_any=int(anyhit),ranked=int(b[24]=='true'),base_error=a[11],before_error=b[11],after_error=b[14],
            base_invalid=int(a[9]),invalid=int(b[12]),base_gen=int(a[2]),gen=int(b[2]),base_fit=int(a[3]),fit=int(b[3]),
            windows=int(b[4]),checks=int(b[5]),switched=int(b[8]=='true'),changed=int(expression!=b[16]),
            added=int(b[20]),kind=b[21],raw=int(b[22]=='true'),picked_before=int(b[23]=='true'),
            irls=int(b[26]),weighted=int(b[28]),plain_error=plain[k][14] if k in plain else '',
            plain_hit=int(plain[k][13]=='0') if k in plain else '',selected=b[16]))
    write('pairs.tsv',records)
    summary=[]
    def group(name,rs):
        def total(key):return sum(r[key] for r in rs)
        def med(key):return statistics.median(err(r[key]) for r in rs)
        def wins(a,b):return sum(err(r[a])<err(r[b]) for r in rs)
        def losses(a,b):return sum(r[a]>r[b] for r in rs)
        summary.append(dict(group=name,n=len(rs),**{k:total(k) for k in ('base','before','after','base_any','ranked',
            'changed','switched','added','raw','picked_before','weighted','base_invalid','invalid','base_gen','gen','base_fit','fit','checks')},
            plus=losses('after','base'),minus=losses('base','after'),better=wins('after_error','base_error'),worse=wins('base_error','after_error'),
            edge_plus=losses('after','before'),edge_minus=losses('before','after'),
            edge_better=wins('after_error','before_error'),edge_worse=wins('before_error','after_error'),
            median_old=med('base_error'),median_new=med('after_error'),
            median_plain=med('plain_error') if rs[0]['group']=='trial' else 'NA',
            robust_better=wins('after_error','plain_error') if rs[0]['group']=='trial' else 'NA',
            robust_worse=wins('plain_error','after_error') if rs[0]['group']=='trial' else 'NA'))
    for g in ['history','panel','holdout','bonus','trial']:
        sub=[r for r in records if r['group']==g]
        group(g,sub)
        if g in ('bonus','trial'):
            for tag in sorted(set(r['case'].rsplit('-',1)[0] for r in sub)):
                group(tag,[r for r in sub if r['case'].rsplit('-',1)[0]==tag])
    write('summary.tsv',summary)
    # Reversed columns are a paired sensitivity check, not new independent tasks.
    swapped=load(['permuted.tsv'])
    initial=load(['first/full.tsv'])
    initial_swapped=load(['first/permuted.tsv'])
    assert len(swapped)==12 and swapped.keys()==initial_swapped.keys()
    check=[]
    for k,b in sorted(swapped.items()):
        j=k.replace('permuted/','trial/')
        check.append(dict(case=j,first=int(initial[j][13]=='0'),first_swapped=int(initial_swapped[k][13]=='0'),
            corrected=int(full[j][13]=='0'),corrected_swapped=int(b[13]=='0')))
    write('permutation-check.tsv',check)
    extra=load(['confirmatory-full.tsv'])
    control=load(['confirmatory-base.tsv'])
    assert len(extra)==12 and extra.keys()==control.keys()
    checks=[]
    for k,b in sorted(extra.items()):
        a=control[k]
        assert int(b[2])-int(b[17])==int(a[2])
        checks.append(dict(case=k,base=int(a[13]=='0'),corrected=int(b[13]=='0'),
            base_gen=a[2],gen=b[2],base_fit=a[3],fit=b[3],error=b[14]))
    write('confirmatory.tsv',checks)
    print('All checks passed')
if __name__=='__main__':evaluate()
