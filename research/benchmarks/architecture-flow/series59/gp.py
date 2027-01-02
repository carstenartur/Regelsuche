from gplearn.genetic import SymbolicRegressor
from pathlib import Path
import numpy as np,sys,time,json,signal
def stop(*args):raise TimeoutError()
signal.signal(signal.SIGPROF,stop)
for path in sorted(Path('data').glob('*.csv'),key=lambda p:-p.stat().st_size)[int(sys.argv[1])::int(sys.argv[2])]:
 d=path.stem
 if Path('gp/'+d+'.json').exists():continue
 a=np.loadtxt(path,delimiter=',');x=a[:,:-1];y=a[:,-1]
 start=time.process_time()
 mu=x.mean(0);sd=x.std(0);sd[sd==0]=1;u=(x-mu)/sd
 m=y.mean();s=y.std();v=(y-m)/s
 def formula(t):
    if isinstance(t,int):return f'((x{t}-{mu[t]!s})/{sd[t]!s})'
    if isinstance(t,float):return repr(float(t))
    return t.name+'('+','.join(formula(next(it)) for _ in range(t.arity))+')'
 model=SymbolicRegressor(population_size=160, generations=1, warm_start=True, low_memory=True,metric='rmse',parsimony_coefficient=0.0005,function_set=('add','sub','mul','div','log','sqrt','sin','cos','abs'),init_depth=(2,4),random_state=20270101,n_jobs=1)
 pool=[];signal.setitimer(signal.ITIMER_PROF,40)
 try:
    for j in range(50):
        model.generations=j+1;model.fit(u,v)
        pop=model._programs[-1]
        for best in sorted(pop,key=lambda p:p.raw_fitness_)[:5]:
            if len(best.program)>450:continue
            val=m+s*best.execute(u)
            err=np.mean((val-y)**2)**.5
            if np.isfinite(err):
                it=iter(best.program)
                expr=str(m)+'+'+str(s)+'*'+formula(next(it))
                cost=2+sum(2 if isinstance(t,int) else 0 if isinstance(t,float) else 1 for t in best.program)
                pool.append([float(err),cost,expr])
        if pool and pool[-1][0]==0:break
 except TimeoutError:pass
 finally:signal.setitimer(signal.ITIMER_PROF,0)
 assert pool
 elapsed=time.process_time()-start
 Path('gp/'+d+'.json').write_text(json.dumps(dict(cpu=elapsed,gen=j+1,pool=pool)))
 print(d,elapsed,min(pool)[0:2],flush=True)
