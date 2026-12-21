"""Recompute paired results. External labels have no role in training or selection."""
from pathlib import Path
from statistics import median
from collections import Counter,defaultdict
import re,sys
def read(file,n):
    data={}
    for line in Path(file).read_text().splitlines():
        row=line.split('\t')
        assert len(row)==n and row[0] not in data,(file,row[0],len(row))
        assert 0<=int(row[2])<=20000000 and 0<=int(row[3])<=20000000
        assert row[26]=='0',('provider failure',row[0])
        assert row[1] in ('COMPLETED','EVALUATION_LIMIT'),(row[0],row[1])
        data[row[0]]=row
    return data
arm=sys.argv[1] if len(sys.argv)>1 else 'new'
suffix='-independent' if arm=='raw-independent' else ''
a,b=read('base'+suffix+'.tsv',27),read(arm+'.tsv',29)
keys=[line.split('\t')[0] for line in Path('holdout.list' if suffix else 'all.list').read_text().splitlines()]
assert len(keys)==len(set(keys)) in (40,80,524) and set(keys)==set(a)==set(b)
def yes(row,i=17):return int(row[i]=='true')
def name(k):return 'history' if '-' not in k else k.split('-')[0]
def group(k):return 'history' if '-' not in k else 'fresh'
events=defaultdict(Counter)
with open(arm+'-paths.tsv','w') as f:
    print('case','index','provider','status','rank','retained','selected','raw_pass','fit_pass','original_rank','original_retained','original_selected',sep='\t',file=f)
    for k in keys:
        row=b[k]
        stats={i:int(v) for i,v in re.findall(r'(\w+)=(\d+)',row[28])}
        assert sum(stats[i] for i in ('grammar','joint','recursive','deep'))==int(row[2])
        for i,cap in zip(('grammar','joint','recursive','deep'),(1,5,7,5)):
            assert stats[i]<=cap*1000000+(stats.get('slack',0) if i=='recursive' else 0)
        assert int(row[2])<=18000000
        paths=row[27].split(';') if row[27] else []
        assert len(paths)==stats['proposed']
        for j,path in enumerate(paths):
            idx,src,status,rank,kept,selected,raw,fit,*origin=path.split(':')
            if not origin: origin=['0','false','false']
            assert len(origin)==3
            assert int(idx)==j
            assert selected!='true' or kept=='true'
            assert kept!='true' or int(rank)>0
            print(k,*path.split(':')[:8],*origin,sep='\t',file=f)
            c=events[group(k)]
            c['proposals']+=1
            c['original_ranked']+=int(origin[0])>0
            c['original_selected']+=origin[2]=='true'
            c['correct_original_selected']+=origin[2]=='true' and raw=='true'
            c[status]+=1
            c['ranked']+=int(rank)>0
            c['kept']+=kept=='true'
            c['raw_pass']+=raw=='true'
            c['fit_pass']+=fit=='true'
            c['correct_before_fit_only']+=raw=='true' and fit!='true'
            c['correct_outside_ranking']+=fit=='true' and int(rank)==0
            c['correct_dropped']+=fit=='true' and int(rank)>0 and kept!='true'
            c['correct_selected']+=fit=='true' and selected=='true'
with open(arm+'-summary.tsv','w') as out:
    print('family','n','base','new','wins','losses','base_any','new_any','new_short','changed','base_gen','new_gen','base_fit','new_fit','base_median_ms','new_median_ms',sep='\t',file=out)
    for g in ['history','fresh']+sorted({name(k) for k in keys}-{'history'}):
        ids=[k for k in keys if g in (name(k),group(k))]
        if not ids:continue
        wins=[k for k in ids if yes(b[k])>yes(a[k])]
        losses=[k for k in ids if yes(b[k])<yes(a[k])]
        def count(t,i=17):return sum(yes(t[k],i) for k in ids)
        print(g,len(ids),count(a),count(b),len(wins),len(losses),count(a,6),count(b,6),count(b,8),
              sum(a[k][21]!=b[k][21] for k in ids),
              *(sum(int(t[k][i]) for k in ids) for i in (2,3) for t in (a,b)),
              *(round(median(int(t[k][24]) for k in ids)/1e6,2) for t in (a,b)),sep='\t',file=out)
        if g=='history':print('historical wins',wins,'losses',losses)
for g,c in events.items(): print(g,dict(c))
print(Path(arm+'-summary.tsv').read_text())
