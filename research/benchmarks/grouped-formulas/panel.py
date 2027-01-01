"""One automatically selected formula per fold. Neither labels nor predictions from the test set influence selection."""
from pathlib import Path
import numpy as np
from evaluate import measure
import subprocess,sys,os

def fit(name,x,y,g,q):
    p='work/'+name+'-'+arm
    np.savetxt(p+'-train.csv',np.c_[x,y,g],delimiter=',')
    np.savetxt(p+'-query.csv',q,delimiter=',')
    cmd=['java','-XX:ActiveProcessorCount=1','-XX:+UseSerialGC','-Xmx1500m',
         '-cp',os.environ['CP'],'Panel',p+'-train.csv',p+'-query.csv',p+'.tsv',name.split('-')[0],arm]
    with open(p+'.log','w') as err:
        subprocess.run(cmd,check=True,stderr=err)
    with open(p+'.tsv') as inp:
        profile,family,expr,pred=inp.read().strip().split('\t')
        yield profile+':'+family,expr,np.fromstring(pred,sep=',')

if __name__=='__main__':
    arm=sys.argv[1]
    core,stride=map(int,sys.argv[2:4])
    assert len(os.sched_getaffinity(0))==1 and arm in ('Grouped','Adaptive')
    for f in sorted(Path('work').glob('*.npz'))[core::stride]:
        try:measure(f,arm,fit)
        except Exception as e:print('ERROR',f,e,flush=True)
