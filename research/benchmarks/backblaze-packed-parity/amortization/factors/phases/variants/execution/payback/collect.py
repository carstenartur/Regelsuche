"""Decode the alternating JMH single shots. Never average across different batch sizes."""
import csv
import json
import math
from pathlib import Path
import re
import sys

sizes = (1,4,16,64,256,1024)


def pairs(prefix, block, kib):
    (run,) = json.loads(prefix.with_suffix('.json').read_text())
    m = run['primaryMetric']
    (shots,) = m['rawData']
    if not (run['benchmark']=='qualification.Life.chunk' and run['mode']=='ss'
            and run['jmhVersion']=='1.37' and run['vmVersion']=='28-ea+29-2360'
            and run['warmupIterations']==0 and run['measurementBatchSize']==1
            and run['params']==dict(block=str(block),kib=str(kib))
            and run['forks']==run['threads']==1 and m['scoreUnit']=='us/op'
            and run['measurementIterations']==len(shots) and len(shots)%2==0
            and len(shots)>=66 and all(math.isfinite(x) and x>0 for x in shots)
            and math.isclose(sum(shots)/len(shots),m['score'])):
        raise ValueError(prefix)
    for i in range(len(shots)//2):
        packed_first = (i+block)%2==0
        packed = shots[2*i+int(not packed_first)]
        vector = shots[2*i+int(packed_first)]
        n = 1 if i==0 else i*(32768//kib)
        yield block,kib,i,int(packed_first),n,packed,vector


def c2(prefix):
    times = {}
    for line in prefix.with_suffix('.jit').read_text().splitlines():
        if 'made not' in line or '%' in line:
            continue
        hit = re.search(r'^\[([\d.]+)s\].*?\s4\s+qualification.VectorShared::row(\d+) ',line)
        if hit:
            times.setdefault(int(hit[2]),float(hit[1]))
    return len(times),min(times.values(),default=''),max(times.values(),default='')


def write(dest,name,header,rows):
    with (dest/name).open('w',newline='') as f:
        writer=csv.writer(f,lineterminator='\n')
        writer.writerow(header.split())
        writer.writerows(rows)


def collect(source,dest):
    dest.mkdir(exist_ok=True)
    records, builds, compiles = [],[],[]
    for file in sorted(source.glob('*-*.json')):
        b,k = map(int,file.stem.split('-'))
        prefix = file.with_suffix('')
        build = json.loads(prefix.with_suffix('.build').read_text())
        builds.append([b,k,int(build['hit']),build['size'],build['key'],build['sha256'],
                       *[build.get(x,0) for x in ('discover','emit','javac','total')]])
        compiles.append([b,k,*c2(prefix)])
        records.extend(pairs(prefix,b,k))
    if len({r[5] for r in builds})!=1 or len({r[4] for r in builds})!=1:
        raise ValueError('inconsistent classes')
    if not all(sum(r[0]==b and r[2]==0 for r in builds)==1 for b in range(3)):
        raise ValueError('expected one empty-cache build per rotation')
    if not all(sum(r[0]==b and r[1]==k for r in records)==33 for b in range(3) for k in sizes):
        raise ValueError('incomplete grid')
    write(dest,'builds.csv','block kib hit size key class_sha256 discover_ns emit_ns javac_ns total_ns',builds)
    write(dest,'jit.csv','block kib rows first_s last_s',compiles)
    write(dest,'shots.csv','block kib pair packed_first calls packed_us vector_us',records)


if __name__=='__main__':
    collect(*map(Path,sys.argv[1:]))
