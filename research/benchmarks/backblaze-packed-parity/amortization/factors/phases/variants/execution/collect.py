"""Preserve all JMH iteration results and pair interleaved shots with worker counters."""
import csv
import gzip
import json
import math
from pathlib import Path
import re
import sys

names = ['Backblaze','Packed','ScalarPlain','ScalarShared','SlicePlain','SliceShared','VectorPlain','VectorShared']


def timings(prefix, jdk, block, variant=None):
    (d,) = json.loads(prefix.with_suffix('.json').read_text())
    metric = d['primaryMetric']
    (shots,) = metric['rawData']
    params = dict(block=str(block))
    if variant:
        params.update(variant=variant,size='4096')
    if not (d['jdkVersion'].startswith(str(jdk)) and d['jmhVersion']=='1.37' and d['params']==params
            and d['benchmark']=='qualification.'+('Measure' if variant else 'Interleaved')+'.encode'
            and d['mode']==('avgt' if variant else 'ss') and metric['scoreUnit']=='us/op'
            and d['forks']==d['threads']==d['measurementBatchSize']==1
            and d['warmupIterations']==(4 if variant else 320)
            and len(shots)==d['measurementIterations']==(5 if variant else 640)
            and all(0<x<math.inf for x in shots) and math.isclose(sum(shots)/len(shots),metric['score'])):
        raise ValueError(prefix)
    return d['vmVersion'],shots


def compilation(prefix):
    start = int(prefix.with_suffix('.csv.start').read_text())/1000
    compiled = {name:{} for name in names[2:]}
    with prefix.with_suffix('.xml').open() as stream:
        for line in stream:
            if not line.startswith('<nmethod '):
                continue
            fields = dict(re.findall(r"(\w+)='([^']*)'",line))
            if fields.get('compiler','').lower()!='c2' or fields.get('compile_kind')=='osr':
                continue
            match = re.match(r'qualification\.(\w+) row(\d+) ',fields.get('method',''))
            if match:
                name,row = match.groups()
                compiled[name].setdefault(row,float(fields['stamp']))
    for name,stamps in compiled.items():
        yield name,start,sum(t<start for t in stamps.values()),len(stamps)


def collect(source, dest):
    dest.mkdir(exist_ok=True)
    stats = ['vm,block,variant,start_s,regular_c2_before,regular_c2_total\n']
    checks = []
    for j in [25,27,28]:
        lines = (source/'raw'/f'check-{j}.txt').read_text().splitlines()
        if lines[1:]!=[f'{name} 49 checks passed' for name in names]:
            raise ValueError(j)
        checks.extend([f'JDK {j}',*lines])
        rows = ['vm,block,variant,mode,iteration,us,cpu_ns,bytes\n']
        for b in range(3):
            for name in names:
                vm,shots = timings(source/'raw'/f'{j}-{b}-{name}',j,b,name)
                rows.extend(f'{vm},{b},{name},isolated,{i},{us},,\n' for i,us in enumerate(shots,4))
            prefix = source/'mixed'/f'{j}-{b}'
            vm,shots = timings(prefix,j,b)
            with prefix.with_suffix('.csv').open() as raw:
                records = list(csv.DictReader(raw))
            for i,(us,r) in enumerate(zip(shots,records,strict=True),320):
                name = names[(3*(i%8)+5*(i//8)+b)%8]
                cpu,alloc = int(r['cpu_ns']),int(r['bytes'])
                if int(r['iteration'])!=i or r['variant']!=name or min(cpu,alloc)<0:
                    raise ValueError((prefix,i))
                rows.append(f'{vm},{b},{name},mixed,{i},{us},{cpu},{alloc}\n')
            for name,start,before,total in compilation(prefix):
                stats.append(f'{vm},{b},{name},{start},{before},{total}\n')
        (dest/f'{j}.csv.gz').write_bytes(gzip.compress(''.join(rows).encode(),mtime=0))
    (dest/'checks.txt').write_text('\n'.join(checks)+'\n')
    (dest/'compilation.csv').write_text(''.join(stats))


if __name__=='__main__':
    collect(*map(Path,sys.argv[1:]))
