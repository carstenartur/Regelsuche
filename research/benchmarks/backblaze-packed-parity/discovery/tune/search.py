"""Run one screening fork, freeze one challenger, then change JVMs and inputs."""
import csv
import json
import math
import statistics
import subprocess
import sys
from pathlib import Path

lib, work = map(Path, sys.argv[1:3])
names = (work/'generated/names').read_text().splitlines()
rows = []
median = statistics.median


def measure(stage, ids, seed, batches, sizes, warm, iters, millis):
    target = work/(stage+'.json')
    cmd = ['java','--add-modules','jdk.incubator.vector','-cp',f'{lib}/*:{work}/classes',
           'org.openjdk.jmh.Main','tuning.Study','-f','1','-t','1','-wi',str(warm),'-w',f'{millis}ms',
           '-i',str(iters),'-r',f'{millis}ms','-p','name='+','.join(ids),'-p',f'seed={seed}',
           '-p','calls='+','.join(map(str,batches)),'-p','size='+','.join(map(str,sizes)),
           '-foe','true','-jvmArgsAppend','-Xms384m -Xmx384m -XX:ActiveProcessorCount=2',
           '-rf','json','-rff',str(target)]
    if '--replay' not in sys.argv and not (stage == 'train' and '--trained' in sys.argv):
        with (work/(stage+'.log')).open('w') as log:
            subprocess.run(cmd,stdout=log,stderr=subprocess.STDOUT,check=True)
    scores = {}
    for result in json.loads(target.read_text()):
        p, m = result['params'],result['primaryMetric']
        key = p['name'],int(p['calls']),int(p['size'])
        assert key not in scores and int(p['seed']) == seed and m['scoreUnit']=='us/op'
        assert len(m['rawData']) == 1 and len(m['rawData'][0]) == iters
        raw = m['rawData'][0]
        assert all(math.isfinite(x) and x>0 for x in raw)
        scores[key] = statistics.mean(raw)
        for i,v in enumerate(raw):
            rows.append([stage,seed,*key,i+1,v])
        print(stage,key,round(scores[key],3),flush=True)
    assert set(scores) == {(name,n,s) for name in ids for n in batches for s in sizes}
    return scores


train = measure('train',names,1785,[0],[4096],4,4,250)
winner = min(names[:-2],key=lambda name:train[name,0,4096])
print('LOCKED',winner,flush=True)
(work/'winner').write_text(winner+'\n')
paired = []
for i in range(3):
    order = ['Packed',winner] if i%2==0 else [winner,'Packed']
    paired.append(measure('test'+str(i),order,3801+i,[0,1,4,16,64,256],[4096],4,5,220))
for i in range(2):
    order = [winner,'Packed'] if i==0 else ['Packed',winner]
    measure('size'+str(i),order,4801+i,[0],[1024,65536],4,4,250)
with (work/'raw.csv').open('w',newline='') as f:
    writer = csv.writer(f,lineterminator='\n')
    writer.writerow(['stage','seed','name','calls','bytes','iteration','microseconds'])
    writer.writerows(rows)
with (work/'selection.csv').open('w',newline='') as f:
    writer = csv.writer(f,lineterminator='\n')
    writer.writerow(['calls','packed_us','candidate_us','median_ratio','wins','choice'])
    for n in [0,1,4,16,64,256]:
        a = [r['Packed',n,4096] for r in paired]
        b = [r[winner,n,4096] for r in paired]
        ratios = [v/u for u,v in zip(a,b)]
        wins = sum(r < 1 for r in ratios)
        choice = winner if wins == len(paired) and median(ratios) < 0.95 else 'Packed'
        writer.writerow([n,median(a),median(b),median(ratios),wins,choice])
        print('DECISION',n,median(a),median(b),ratios,choice,flush=True)
