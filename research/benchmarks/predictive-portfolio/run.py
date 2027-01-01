from evaluate import measure
from pathlib import Path
import numpy as np,sys,subprocess,os,random,traceback
def generate(name,x,y,g,q):
    p='work/'+name+'-'+arm
    np.savetxt(p+'x',np.c_[x,y,g],delimiter=',')
    np.savetxt(p+'q',q,delimiter=',')
    np.savetxt(p+'v',np.c_[s['valid'],s['valid_y']],delimiter=',')
    cmd=['java','-XX:ActiveProcessorCount=1','-XX:+UseSerialGC','-Xmx1200m','-cp',os.environ['CP'],'de.regelsuche.math.algorithms.scientific.Compare',p+'x',p+'q',p+'out',name.split('-')[0],arm,p+'v']
    with open(p+'.log','w') as err:subprocess.run(cmd,check=True,stderr=err,timeout=240)
    _,family,expr,pred=Path(p+'out').read_text().strip().split('\t')
    yield family,expr,np.fromstring(pred,sep=',')
assert len(os.sched_getaffinity(0))==1
fs=sorted(Path('work').glob('*.npz'))
tasks=[(f,a) for f in fs for a in ('old','new')]
if len(sys.argv)>3:
    nonlaw=[f for f in fs if not f.name.startswith('law-')]
    tasks=[(f,"reserve") for f in nonlaw]
random.Random(10923).shuffle(tasks)
for f,arm in tasks[int(sys.argv[1])::int(sys.argv[2])]:
    with np.load(f) as s:
        try:measure(f,arm,generate)
        except Exception as e: print('ERROR',f,arm,e,flush=True); traceback.print_exc()
