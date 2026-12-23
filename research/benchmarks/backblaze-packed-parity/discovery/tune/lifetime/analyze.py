"""Run from life/. With --extract, normalize raw output first. No dependencies."""
import csv
import json
import math
import sys
from pathlib import Path
from statistics import median, mean

names = ['Packed','CompactPREFERRED']
versions = [27,28]
sizes = [1024,4096,16384,65536]
seeds = range(9001,9006)
data = Path('data')
data.mkdir(exist_ok=True)

def write(file, header, rows):
    with (data/file).open('w',newline='') as f:
        writer=csv.writer(f,lineterminator='\n')
        writer.writerow(header.split())
        writer.writerows(rows)

def read(file):
    with (data/file).open() as f:
        return list(csv.reader(f))[1:]

def extract():
    warm=[]
    for v in versions:
        for seed in range(8901,8904):
            for r in json.loads(Path(f'w{v}-{seed}.json').read_text()):
                p=r['params']
                assert int(p['seed'])==seed and r['mode']=='avgt' and p['calls']=='0'
                assert r['primaryMetric']['scoreUnit']=='us/op'
                times=r['primaryMetric']['rawData'][0]
                alloc=r['secondaryMetrics']['gc.alloc.rate.norm']['rawData'][0]
                assert len(times)==len(alloc)==6
                warm.append([v,seed,p['name'],p['size'],*times,*alloc])
        rows=[]
        for seed in seeds:
            for r in json.loads(Path(f'{v}/t{seed}.json').read_text()):
                p=r['params']
                assert r['mode']=='ss' and int(p['seed'])==seed and r['warmupIterations']==0
                assert r['measurementIterations']==1 and r['primaryMetric']['scoreUnit']=='us/op'
                ns=Path(f"{v}/{seed}-{p['name']}-{p['size']}.ns").read_text().splitlines()
                rows.append([seed,p['name'],p['size'],r['primaryMetric']['score'],*ns])
        write(f'traces{v}.csv','seed encoder bytes jmh_us first_ns '+' '.join(f'mib{i}_ns' for i in range(1,129)),rows)
    write('warm.csv','jdk seed encoder bytes '+' '.join(f'{metric}{i}' for metric in ('us','bytes_per_op') for i in range(1,7)),warm)

def analyze():
    warm={}
    for v,s,name,z,*metrics in read('warm.csv'):
        assert len(metrics)==12
        warm[int(v),int(s),name,int(z)]=[mean(map(float,m)) for m in (metrics[:6],metrics[6:])]
    assert len(warm)==48
    summary=[]
    for v in versions:
        traces={}
        for seed,name,size,total,*ns in read(f'traces{v}.csv'):
            times=list(map(int,ns))
            assert len(times)==129 and all(0<a<b for a,b in zip(times,times[1:]))
            assert times[-1]<=float(total)*1000
            traces[int(seed),name,int(size)]=times
        assert len(traces)==40
        for z in sizes:
            step=1048576//z
            points=[1]+[i*step for i in range(1,129)]
            stats=[]
            for metric in [0,1]:
                for n in names:
                    values=[warm[v,s,n,z][metric] for s in range(8901,8904)]
                    assert all(math.isfinite(x) and x>0 for x in values)
                    stats.append(round(median(values),3))
            cross=[]
            for seed in seeds:
                a,b=[traces[seed,n,z] for n in names]
                # First positive balance that persists through the last observation.
                last=max((i for i,(x,y) in enumerate(zip(a,b)) if x<=y),default=-1)
                cross.append(points[last+1] if last+1<len(points) else None)
            ordered=sorted(x for x in cross if x)
            mid=ordered[2] if len(ordered)>=3 else None
            summary.append([v,z,*stats,step,*cross,mid,len(ordered)])
            print(*summary[-1])
    write('summary.csv','jdk bytes packed_us compact_us packed_B_op compact_B_op step seed9001 seed9002 seed9003 seed9004 seed9005 median_calls leads',summary)

if __name__=='__main__':
    if '--extract' in sys.argv:
        extract()
    analyze()
