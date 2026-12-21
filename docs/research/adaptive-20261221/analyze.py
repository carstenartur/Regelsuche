"""Reconcile by immutable identifier. Reference expressions are read only after search."""
from pathlib import Path
import math,json,csv,statistics,re,ast,sys
from collections import Counter
arms=['adaptive','balance','priority']
def cases():
    meta={}
    for folder in ('laws','independent','control','history','confirm'):
        path=Path(folder,'manifest.json')
        if not path.exists():continue
        for k,r in json.loads(path.read_text()).items():
            assert k not in meta
            label=r.get('label',folder)
            if folder=='control' and label=='independent':label='previous_er'
            if folder in ('laws','confirm'): label+='_'+r['panel']
            meta[k]=dict(r,folder=folder,label=label)
    return meta

def load(files):
    out={}
    for path in files:
        for line in path.read_text().splitlines(True):
            if not line.endswith('\n'):continue
            k,status,model,h,e,n,rank,extra,f=line.rstrip('\n').split('\t')
            assert k not in out and h in ('true','false') and status in ('COMPLETED','TIME_LIMIT','EVALUATION_LIMIT','GENERATION_LIMIT')
            out[k]=dict(hit=int(h=='true'),error=float(e),status=status,model=model,rank=int(int(rank)>0))
    return out

def write(file,rows):
    with open(file,'w',newline='') as stream:
        w=csv.DictWriter(stream,fieldnames=rows[0],delimiter='\t',lineterminator='\n')
        w.writeheader()
        w.writerows(rows)

def tables(arm):
    files=sorted(Path('.').glob(arm+'[0-9].tsv'))
    if arm=='adaptive' and Path('previous.tsv').exists():files.append(Path('previous.tsv'))
    return files+list(Path('.').glob('extra-'+arm+'.tsv'))

def features(s):
    tree=ast.parse(s,mode='eval')
    def has(n,kind):return any(isinstance(v,kind) for v in ast.walk(n))
    def var(n):return any(isinstance(v,ast.Name) and v.id.startswith('x_') for v in ast.walk(n))
    tags=set()
    for n in ast.walk(tree):
        if isinstance(n,ast.Call):
            tags.add(n.func.id)
            if any(has(a,ast.Call) for a in n.args):tags.add('nested_function')
        if not isinstance(n,ast.BinOp):continue
        if isinstance(n.op,ast.Div) and var(n.right):
            tags.add('variable_denominator')
            if has(n.right,ast.Call):tags.add('function_in_denominator')
            if any(isinstance(m,ast.BinOp) and isinstance(m.op,(ast.Add,ast.Sub)) for m in ast.walk(n.right)):
                tags.add('denominator_sum')
        if isinstance(n.op,ast.Mult) and var(n.left) and var(n.right):tags.add('product')
        if isinstance(n.op,ast.Pow) and var(n.right):tags.add('variable_exponent')
    return tags

def ledger(files):
    result={}
    for path in files:
        for line in path.read_text().splitlines():
            if not line or not line.endswith('}') or '.train ' not in line:continue
            path,grant,used,info=line.split(' ',3)
            v={k:int(n) for k,n in re.findall(r'(\w+)=(\d+)',info)}
            assert int(used)==sum(v[a] for a in ('branches','pairs','shifted'))<=int(grant)<=20000000
            result[Path(path).stem]=dict(v,grant=int(grant),used=int(used))
    return result

if __name__=='__main__':
    partial='--partial' in sys.argv
    meta=cases()
    data={a:load(tables(a)) for a in arms}
    work={a:ledger(sorted(Path('.').glob(a+'[0-9].log'))+list(Path('.').glob('extra-'+a+'.log'))) for a in arms}
    for a,v in data.items():
        retry=Path('retry-'+a+'.tsv')
        if retry.exists():
            v.update(load([retry]))
            work[a].update(ledger([retry.with_suffix('.log')]))
        print(a,len(v),Counter(r['status'] for r in v.values()))
        if not partial:assert set(v)==set(meta) and all(t['status']!='TIME_LIMIT' for t in v.values())
    refs={r['id']:r['reference'] for r in csv.DictReader(open('cases.tsv'),delimiter='\t')} if Path('cases.tsv').exists() else {}
    rows=[]
    for k,item in meta.items():
        if not all(k in v for v in data.values()):continue
        r=dict(id=k,panel=item['label'],group=item['group'],tags=','.join(sorted(features(refs.get(k,item.get('reference','0'))))))
        for a,v in data.items():
            for field,value in v[k].items():r[a+'_'+field]=value
            for field in ('grant','used','branches','pairs','shifted','pairHit','deferred','proposed'):
                r[a+'_'+field]=work[a].get(k,{}).get(field,0)
        rows.append(r)
    if not rows:sys.exit()
    groups={r['panel']:[v for v in rows if v['panel']==r['panel']] for r in rows}
    for panel in ('development','independent'):
        sample=groups.get(panel,[])
        for tag in {t for v in sample for t in v['tags'].split(',') if t}:
            groups[panel+'_'+tag]=[v for v in sample if tag in v['tags'].split(',')]
    summary=[]
    for label,rr in sorted(groups.items()):
        for a in arms:
            diffs=[v[a+'_hit']-v['adaptive_hit'] for v in rr]
            cnt=lambda f:sum(v[a+'_'+f]>0 for v in rr)
            vals=[v[a+'_error'] for v in rr if math.isfinite(v[a+'_error'])]
            pairs=[(v['adaptive_error'],v[a+'_error']) for v in rr if all(math.isfinite(v[t+'_error']) for t in ('adaptive',a))]
            summary.append(dict(label=label,arm=a,n=len(rr),groups=len(set(v['group'] for v in rr)),hits=cnt('hit'),
                gain=diffs.count(1),loss=diffs.count(-1),ranked=cnt('rank'),invalid=len(rr)-len(vals),
                better=sum(y<x for x,y in pairs),worse=sum(y>x for x,y in pairs),median=statistics.median(vals) if vals else None,
                invoked=cnt('grant'),deferred=cnt('deferred'),pairHit=cnt('pairHit'),shifted=cnt('shifted'),proposals=cnt('proposed'),
                limits=sum(v[a+'_status']=='EVALUATION_LIMIT' for v in rr)))
        if not label.startswith(('independent_','development_')):print(label,len(rr),[r['hits'] for r in summary[-3:]])
    if not partial:
        write('summary.tsv',summary)
        write('pairs.tsv',rows)
