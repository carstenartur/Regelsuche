from evaluate import clock
from pathlib import Path
import numpy as np,sys,json,subprocess,os,random
assert len(os.sched_getaffinity(0))==1
tasks=[(f,m) for f in sorted(Path('work').glob('*.npz')) for m in ['VALIDATED','RANDOM']]
random.Random(1803).shuffle(tasks)
for f,arm in tasks[int(sys.argv[1])::int(sys.argv[2])]:
    name=f.stem
    base='results/'+name+'-portfolio'
    cost=json.loads(Path(base+'.json').read_text())['seconds']
    p='work/'+name+'-portfolio'
    started=clock()
    out=subprocess.check_output(['java','-XX:ActiveProcessorCount=1','-XX:+UseSerialGC','-Xmx650m','-cp',os.environ['CP'],
        'de.regelsuche.math.algorithms.scientific.Probe',p+'x',p+'q',arm],text=True,timeout=150).splitlines()
    attempted,certified,depth=map(int,out[0].split(','))
    new=np.array(out[3:],float)
    old=np.fromstring(Path(p+'out').read_text().split('\t')[-1],sep=',')
    v=np.load(f)['valid_y']
    assert len(new)==len(old)>len(v)
    def loss(a):return float(np.mean((a[:len(v)]-v)**2))
    take=loss(new)<loss(old)
    selected=(new if take else old)[len(v):]
    cpu=cost+clock()-started
    assert cpu<=45 and np.isfinite(selected).all()
    stem='results/'+name+'-'+arm
    np.save(stem+'.npy',selected)
    np.save(stem+'-alone.npy',new[len(v):])
    Path(stem+'.json').write_text(json.dumps(dict(seconds=cpu,take=take,depth=depth,attempted=attempted,
        certified=certified,structure=out[1],formula=out[2],mse=loss(new),old=loss(old))))
    print(name,arm,round(cpu,2),flush=True)
