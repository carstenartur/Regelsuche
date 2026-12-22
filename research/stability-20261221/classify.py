"""Offline-only syntax audit. Never import reference labels into the fitting process."""
import ast, csv, hashlib, json, math, re, struct
from collections import Counter, defaultdict
from pathlib import Path

def axes(t):
    return {int(n.id.replace('_','')[1:]) for n in ast.walk(t)
            if isinstance(n,ast.Name) and re.fullmatch('x_?[0-9]+',n.id)}
def calls(t):
    return [n for n in ast.walk(t) if isinstance(n,ast.Call)]
def symbols(t):
    return {n.func.id.lower().replace('log1p','log') for n in calls(t)}
def denominator(n):
    return isinstance(n,ast.BinOp) and ((isinstance(n.op,ast.Div) and axes(n.right)) or
        (isinstance(n.op,ast.Pow) and isinstance(n.right,ast.UnaryOp) and
         isinstance(n.right.op,ast.USub) and axes(n.left)))
def nesting(t):
    return int(isinstance(t,ast.Call))+max((nesting(n) for n in ast.iter_child_nodes(t)),default=0)
def features(t):
    nodes=list(ast.walk(t))
    products=[n for n in nodes if isinstance(n,ast.BinOp) and isinstance(n.op,ast.Mult) and axes(n.left) and axes(n.right)]
    den=any(denominator(n) for n in nodes)
    fractional=any(isinstance(n,ast.BinOp) and isinstance(n.op,ast.Pow) and
        (isinstance(n.right,ast.BinOp) and isinstance(n.right.op,ast.Div) or
         isinstance(n.right,ast.Constant) and isinstance(n.right.value,float) and not n.right.value.is_integer()) for n in nodes)
    repeated=Counter(ast.dump(n) for n in nodes if isinstance(n,(ast.Call,ast.BinOp)) and axes(n))
    return dict(nested=nesting(t)>=2,denominator=den,
        nonlinear_denominator=any(denominator(n) and calls(n.right if isinstance(n.op,ast.Div) else n.left) for n in nodes),
        multi_input_call=any(len(axes(c))>=2 for c in calls(t)),repeated=any(v>1 for v in repeated.values()),
        cross_product=any(len(axes(n))>1 for n in products),product=bool(products),
        variable_power=any(isinstance(n,ast.BinOp) and isinstance(n.op,ast.Pow) and axes(n.right) for n in nodes),
        fractional=fractional,**{op:op in symbols(t) for op in ('sin','cos','exp','log','sqrt')})
def group(task,flags,t):
    if task.startswith('oeis_'):return 'sequence'
    if flags['nested'] and flags['denominator']:return 'nested_ratio'
    if flags['nested']:return 'nested'
    if flags['nonlinear_denominator']:return 'function_denominator'
    if flags['denominator']:return 'ratio'
    if flags['multi_input_call']:return 'multivariate_argument'
    if flags['product'] and calls(t):return 'product'
    if calls(t) or flags['fractional'] or flags['variable_power']:return 'other_transform'
    return 'algebraic'
def readmatrix(key,kind,sha):
    buf=Path('history',key+'.'+kind).read_bytes()
    assert hashlib.sha256(buf).hexdigest()==sha
    n,d=struct.unpack_from('>ii',buf)
    rows=list(struct.iter_unpack('>'+'d'*(d+1),buf[8:]))
    assert len(rows)==n
    return list(zip(*rows))
def write(path,rows):
    with open(path,'w',newline='') as f:
        out=csv.DictWriter(f,fieldnames=rows[0],delimiter='\t',lineterminator='\n')
        out.writeheader()
        out.writerows(rows)

def classify():
    ref=json.loads(Path('targets.json').read_text())
    rows=[]
    for line in Path('raw.tsv').read_text().splitlines():
        r=line.split('\t')
        if '-' in r[0] or r[6]!='false':continue
        k=r[0]
        m=ref[k]
        t=ast.parse(m['expression'],mode='eval')
        chosen=ast.parse(r[21],mode='eval')
        flags=features(t)
        x=readmatrix(k,'train',m['train_sha256'])
        z=readmatrix(k,'external',m['external_sha256'])
        active=axes(t)
        assert max(active)<len(x)-1
        ranges={j:(min(x[j]),max(x[j])) for j in active}
        fractions=[(sum(v<lo or v>hi for v in z[j])/len(z[j])) for j,(lo,hi) in ranges.items()]
        missing=symbols(t)-symbols(chosen)
        rows.append(dict(case=k,task=m['task'],family=m['family'],seed=m['seed'],
            primary=group(m['task'],flags,t),active=len(active),columns=len(x)-1,
            extra_columns=len(x)-1-len(active),depth=nesting(t),**{a:int(bool(v)) for a,v in flags.items()},
            omitted_axes=','.join(map(str,sorted(active-axes(chosen)))),extra_axes=','.join(map(str,sorted(axes(chosen)-active))),
            missing_operators=','.join(sorted(missing)),max_outside_fraction=max(fractions),
            tiny_target=int(max(map(abs,x[-1]))<=1e-8),relative_error=r[18],winner_family=r[19],reference=m['expression'],selected=r[21]))
    assert len(rows)==len(set(r['case'] for r in rows))==430
    fam=defaultdict(list)
    for r in rows:fam[r['family']].append(r)
    assert all(len({r['primary'] for r in g})==1 for g in fam.values())
    write('cases-430.tsv',rows)
    write('families.tsv',[dict(family=k,task=g[0]['task'],primary=g[0]['primary'],unresolved=len(g),
        omitted_axes=sum(bool(r['omitted_axes']) for r in g),missing_operators=sum(bool(r['missing_operators']) for r in g),
        example=g[0]['reference']) for k,g in sorted(fam.items())])
    groups=[]
    for k in sorted({r['primary'] for r in rows}):
        g=[r for r in rows if r['primary']==k]
        groups.append(dict(primary=k,cases=len(g),families=len(set(r['family'] for r in g)),
            missing_operator=sum(bool(r['missing_operators']) for r in g),omitted_axis=sum(bool(r['omitted_axes']) for r in g),
            nonfinite=sum(not math.isfinite(float(r['relative_error'])) for r in g)))
    write('groups.tsv',groups)
    tags=[]
    for k in list(flags)+['omitted_axes','extra_axes','missing_operators','extra_columns','tiny_target','max_outside_fraction']:
        g=[r for r in rows if r[k]]
        tags.append(dict(tag=k,cases=len(g),families=len(set(r['family'] for r in g))))
    write('tags.tsv',tags)
    print(Counter(len(g) for g in fam.values()))
    print(Counter(op for r in rows for op in r['missing_operators'].split(',') if op))
if __name__=='__main__':classify()
