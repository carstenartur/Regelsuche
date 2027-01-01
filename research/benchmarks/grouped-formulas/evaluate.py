"""Model selection never receives test labels. All external estimators use the same validation rows."""
import json, time, resource, sys, os, subprocess
from pathlib import Path
import numpy as np

LIMIT=45.
def clock():
    c=resource.getrusage(resource.RUSAGE_CHILDREN)
    return time.process_time()+c.ru_utime+c.ru_stime

def java(name,x,y,g,q):
    p='work/'+name
    np.savetxt(p+'-train.csv',np.c_[x,y,g],delimiter=',')
    np.savetxt(p+'-query.csv',q,delimiter=',')
    cmd=['java','-XX:ActiveProcessorCount=1','-XX:+UseSerialGC','-Xmx1500m',
            '-cp',os.environ['CP'],'Measure',p+'-train.csv',p+'-query.csv',p+'.tsv']
    with open(p+'.log','w') as err:
        subprocess.run(cmd,check=True,stderr=err)
    with open(p+'.tsv') as inp:
        for line in inp:
            profile,family,expr,pred=line.rstrip().split('\t')
            yield profile+':'+family, expr, np.fromstring(pred,sep=',')

def measure(file,method,generate):
    name=file.stem
    area=name.split('-')[0]
    with np.load(file) as s:
        x,y,g,q,v=[s[k] for k in ['train','target','groups','valid','valid_y']]
        q=np.vstack((q,s['test']))
    started=clock()
    if area=='battery': y=np.log10(y)
    best=None
    raw=None
    trials=[]
    for label,formula,pred in generate(name,x,y,g,q):
        assert pred.shape==(len(q),)
        if area=='battery': pred=np.power(10,np.clip(pred,0,6))
        if not np.isfinite(pred[:len(v)]).all(): continue
        calibrations=[(1.,0.)]
        if area in ('air','gas'):
            calibrations.append(tuple(np.linalg.lstsq(np.c_[pred[:len(v)],np.ones(len(v))],v,rcond=None)[0]))
        for a,b in calibrations:
            current=a*pred+b
            rmse=np.mean(np.square(current[:len(v)]-v))**.5
            if not np.isfinite(rmse):continue
            rec=dict(config=label,slope=a,intercept=b,valid_rmse=rmse)
            trials.append(rec)
            if raw is None: raw=(rec,formula,current[len(v):])
            if best is None or rmse<best[0]['valid_rmse']:
                best=(rec,formula,current[len(v):])
    elapsed=clock()-started
    if elapsed>LIMIT or best is None: raise RuntimeError((name,method,elapsed))
    records=[(method,best)]
    if method=='Regelsuche':records.append(('RS-first',raw))
    for arm,(rec,formula,pred) in records:
        if arm=='RS-first' and not np.isfinite(pred).all():
            print('DIAGNOSTIC',name,'nonfinite RS-first',np.sum(~np.isfinite(pred)),flush=True)
            continue
        if not np.isfinite(pred).all(): raise ValueError((name,arm,'invalid test predictions'))
        root='results/'+name+'-'+arm
        np.save(root+'.npy',pred)
        Path(root+'.json').write_text(json.dumps(dict(name=name,arm=arm,seconds=elapsed,chosen=rec,
            formula=formula,trials=trials if arm==method else trials[:1]),allow_nan=False),encoding='utf-8')
    print(name,method,round(elapsed,3),best[0]['config'],len(trials),flush=True)

if __name__=='__main__':
    core=int(sys.argv[1]); stride=int(sys.argv[2])
    if len(os.sched_getaffinity(0))!=1: raise RuntimeError('pin the worker to one CPU')
    files=sorted(Path('work').glob(sys.argv[3] if len(sys.argv)>3 else '*.npz'))
    for f in files[core::stride]:
        try:measure(f,'Regelsuche',java)
        except Exception as e: print('ERROR',f,e,flush=True)
