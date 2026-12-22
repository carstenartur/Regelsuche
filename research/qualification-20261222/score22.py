from pathlib import Path
import numpy as np, struct, re, sys, json, signal
from equations import expression, submission_expression, predict
from qualified import export
from metrics import recovery
import sympy as sp
from concurrent.futures import ProcessPoolExecutor
def matrix(p):
    data=Path(p).read_bytes()
    n,d=struct.unpack('>ii',data[:8])
    a=np.frombuffer(data[8:],'>f8').reshape(n,d+1).astype(float)
    return a[:,:-1],a[:,-1]
def timeout(*_): raise TimeoutError
def score(pair):
    k,old,new=pair
    x,y=matrix(k+'.train')
    arms=[submission_expression(re.sub(r'\bx(\d+)\b',r'x_\1',f),x.shape[1]) for f in (old,new)]
    candidate,reason=export(new,x,y)
    arms.append(candidate)
    z,t=matrix(k+'.external')
    ref=expression(labels[k],x.shape[1])
    scale=max(1e-12,np.max(np.abs(y-np.median(y))))
    result=[k,reason]
    seen={}
    signal.signal(signal.SIGALRM,timeout)
    for formula in arms:
        with np.errstate(all='ignore'):
            v=predict(formula,z)
            err=np.sqrt(np.mean(((v.astype(np.longdouble)-t)/scale)**2))
            hit=int(np.all(np.isfinite(v)&(np.abs(v-t)<=1e-8+1e-6*np.abs(t))))
        sym=sp.sympify(formula)
        if sym not in seen:
            signal.alarm(12)
            try: seen[sym]=int(bool(recovery(ref,sym,z)))
            except TimeoutError: seen[sym]=-1
            finally: signal.alarm(0)
        result.extend([hit,seen[sym],int(not np.isfinite(err) or err>1e6),int(not np.isfinite(v).all()),str(err)])
    return '\t'.join(map(str,result))
def rows(folder,i):
    return {r[0]:r[i] for p in Path(folder).glob('p??.tsv') for r in (s.split('\t') for s in p.read_text().splitlines())}
if __name__=='__main__':
    labels=json.load(open(sys.argv[1]))
    a=rows(sys.argv[2],5)
    b=rows(sys.argv[3],21)
    assert a.keys()==b.keys()
    with ProcessPoolExecutor(int(sys.argv[4])) as pool:
        for line in pool.map(score,[(k,a[k],b[k]) for k in sorted(a)]): print(line,flush=True)
