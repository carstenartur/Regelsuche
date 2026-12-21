"""Audit support and target agreement after training. No execution of reference strings."""
from analyze import *
import numpy as np
import operator
def value(n,x):
    if isinstance(n,ast.Constant):return n.value
    if isinstance(n,ast.Name):
        if n.id=='pi':return np.pi
        if n.id=='E':return np.e
        assert re.fullmatch('x_[0-7]',n.id)
        return x[:,int(n.id[2:])]
    if isinstance(n,ast.UnaryOp) and isinstance(n.op,ast.USub):return -value(n.operand,x)
    if isinstance(n,ast.BinOp):
        op={ast.Add:operator.add,ast.Sub:operator.sub,ast.Mult:operator.mul,ast.Div:operator.truediv,ast.Pow:np.power}[type(n.op)]
        return op(value(n.left,x),value(n.right,x))
    assert isinstance(n,ast.Call) and len(n.args)==1
    return dict(log=np.log,sqrt=np.sqrt,sin=np.sin,cos=np.cos,exp=np.exp,Abs=np.abs)[n.func.id](value(n.args[0],x))

def read(p):
    data=p.read_bytes()
    n,d=np.frombuffer(data[:8],dtype='>i4')
    return np.frombuffer(data[8:],dtype='>f8').reshape(n,d+1)
if not Path('cases.tsv').exists():sys.exit()
out=[]
with np.errstate(all='ignore'):
    for row in csv.DictReader(open('cases.tsv'),delimiter='\t'):
        k=row['id']
        r=dict(id=k)
        expr=ast.parse(row['reference'],mode='eval').body
        axes=sorted(set(int(v.id[2:]) for v in ast.walk(expr) if isinstance(v,ast.Name) and v.id.startswith('x_')))
        for part in ('train','external'):
            a=read(Path('history',k+'.'+part))
            x,y=a[:,:-1],a[:,-1]
            pred=value(expr,x)
            r[part+'Invalid']=int(np.sum(~np.isfinite(pred)))
            r[part+'Mismatch']=int(np.sum(~np.isclose(pred,y,rtol=1e-8,atol=1e-10)))
            z=x[:,axes]
            if part=='train':
                lo,hi=z.min(0),z.max(0)
                scale=np.max(np.abs(y))
                r['span']=float(np.ptp(y))
            else:
                r['outside']=np.mean(np.any((z<lo)|(z>hi),axis=1))
                r['ratio']=float(np.max(np.abs(y))/scale) if scale>0 else math.inf
        out.append(r)
write('support.tsv',out)
raw={r['id'] for r in csv.DictReader(open('raw.tsv'),delimiter='\t') if r['train']=='true'}
for rr in (out,[r for r in out if r['id'] in raw]):
    print(len(rr),{a:sum(r[a]>0 for r in rr) for a in ('trainInvalid','trainMismatch','externalInvalid','externalMismatch')})
    print('outside median',statistics.median(r['outside'] for r in rr),'all outside',sum(r['outside']==1 for r in rr),'scale median',statistics.median(r['ratio'] for r in rr))
