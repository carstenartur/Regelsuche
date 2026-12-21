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
def write(file,rows):
    with open(file,'w',newline='') as f:
        writer=csv.DictWriter(f,fieldnames=rows[0],delimiter='\t',lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)

def rows(file):
    return {r['case']:r for r in csv.DictReader(open(file),delimiter='\t')}

def extras(t):
    nodes=list(ast.walk(t))
    den=[n.right if isinstance(n.op,ast.Div) else n.left for n in nodes if denominator(n)]
    def hasdiv(n):return any(denominator(a) for a in ast.walk(n))
    def sums(n):return any(isinstance(a,ast.BinOp) and isinstance(a.op,(ast.Add,ast.Sub)) for a in ast.walk(n))
    def products(n):return any(isinstance(a,ast.BinOp) and isinstance(a.op,ast.Mult) and axes(a.left) and axes(a.right) for a in ast.walk(n))
    return dict(multiple_denominators=len(den)>=2,
      different_denominators=len(set(map(ast.dump,den)))>=2,
      additive_denominator=any(sums(n) for n in den),
      mixed_denominator=any(len(axes(n))>1 for n in den),
      nested_division=any(hasdiv(n) for n in den),
      nested_denominator_function=any(nesting(n)>=2 for n in den),
      division_inside_function=any(hasdiv(n) for n in calls(t)),
      trig_of_ratio=any(n.func.id in ('sin','cos') and hasdiv(n) for n in calls(t)),
      shifted_log_root=any(n.func.id in ('sqrt','log') and sums(n) for n in calls(t)),
      transformed_product=any(products(n) for n in calls(t)),
      function_product=any(isinstance(a,ast.BinOp) and isinstance(a.op,ast.Mult) and calls(a.left) and calls(a.right) for a in nodes),
      nested_exp=any(n.func.id=='exp' and nesting(n)>1 for n in calls(t)),
      depth_three=nesting(t)>=3,
      shared_axes=any(isinstance(a,ast.BinOp) and isinstance(a.op,ast.Div) and axes(a.left)&axes(a.right) for a in nodes))

def audit():
    prior=rows('prior-pairs.tsv')
    keyset={k for k,r in prior.items() if r['group']=='history' and r['candidate_any']=='0'}
    assert len(keyset)==425
    raw=rows('cases-430.tsv')
    out=[]
    for k in sorted(keyset):
        r=raw[k]
        t=ast.parse(r['reference'],mode='eval')
        chosen=ast.parse(prior[k]['formula'],mode='eval')
        tags={**features(t),**extras(t)}
        out.append(dict(case=k,task=r['task'],family=r['family'],primary=r['primary'],
          **{a:int(bool(v)) for a,v in tags.items()},
          omitted_axes=','.join(map(str,sorted(axes(t)-axes(chosen)))),
          missing_operators=','.join(sorted(symbols(t)-symbols(chosen))),
          reference=r['reference'],selected=prior[k]['formula']))
    write('audit-425.tsv',out)
    def count(k,group):
        return dict(tag=k,cases=len(group),families=len(set(r['family'] for r in group)),
          missing_ops=sum(bool(r['missing_operators']) for r in group),
          omitted_axes=sum(bool(r['omitted_axes']) for r in group))
    write('motifs.tsv',[count('all',out)]+[count(k,[r for r in out if r[k]]) for k in tags])
    write('groups.tsv',[count(k,[r for r in out if r['primary']==k]) for k in sorted(set(r['primary'] for r in out))])
    print(Counter(op for r in out for op in r['missing_operators'].split(',') if op))
if __name__=='__main__':audit()
