"""Offline selector ablation. Count unique operations with shorter gates but original cut positions."""
import ast,csv,json,struct
from pathlib import Path
import numpy as np
import compare

class Shorten(ast.NodeTransformer):
    def visit_Call(self, node):
        a=node.args[0]
        if (node.func.id=='sign' and isinstance(a,ast.BinOp) and isinstance(a.op,ast.Sub)
            and isinstance(a.left,ast.Call) and a.left.func.id=='sign' and isinstance(a.right,ast.Constant)
            and a.right.value==0.5):
            return a.left
        return self.generic_visit(node)

def evaluate(expr,x):
    seen={}
    def walk(t):
        if isinstance(t,ast.Name):
            return t.id,x[:,int(t.id[1:])]
        if isinstance(t,(ast.Constant,ast.UnaryOp)):
            n=float(ast.literal_eval(t))
            return struct.pack('>d',n),n
        if isinstance(t,ast.Call):
            assert t.func.id=='sign'
            a,v=walk(t.args[0]); k=('sign',a); value=np.sign(v)
        else:
            a,v=walk(t.left);b,w=walk(t.right)
            k=(type(t.op).__name__,a,b)
            value={ast.Sub:np.subtract,ast.Add:np.add,ast.Mult:np.multiply}[type(t.op)](v,w)
        return seen.setdefault(k,len(seen)),value
    _,y=walk(expr)
    return len(seen),y

rows=[]
for r in csv.DictReader(open('compression.csv')):
    if r['before']==r['share']:continue
    d=r['dataset']
    x=np.loadtxt('data/'+d+'.csv',delimiter=',')[:,:-1]
    pool=compare.candidates(Path('base'),d)
    f=pool[compare.winner(pool)]
    assert f.stage.startswith('partition/')
    expr=ast.parse(f.expression,mode='eval').body
    old,y=evaluate(expr,x)
    assert old==int(r['before_direct'])
    short,z=evaluate(Shorten().visit(expr),x)
    assert y.tobytes()==z.tobytes()==np.array(json.loads(Path('base/rs/'+d+'.pred').read_text())).tobytes(),d
    shared=int(r['share_direct'])
    rows.append(dict(dataset=d,original=old,short=short,shared=shared,additional=short-shared))
with open('selectors.csv','w') as stream:
    w=csv.DictWriter(stream,fieldnames=rows[0],lineterminator='\n');w.writeheader();w.writerows(rows)
print(len(rows), {k:sum(r[k] for r in rows) for k in ('original','short','shared','additional')})
print(sum(r['additional']>0 for r in rows),sum(r['additional']<0 for r in rows))
