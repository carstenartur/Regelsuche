"""Preserve each measured shot and each confirmation iteration in execution order."""
import csv
import gzip
import json
import math
from pathlib import Path
import sys

variants = ('xor','direct','basis','default')
lengths = (1,2,4,8,16,24,32,64)


def label(task, variant):
    if task < 2:
        if variant == 'default':
            return 'filler',4,1
        return ('empty' if task == 0 else 'warm'),0,0
    if task < 6:
        return 'ready',4**(task-2),1
    if task < 14:
        return 'series',4,lengths[task-6]
    return 'reuse',4,1 if task == 14 else 16


def read(prefix, jdk, block, variant, confirm=False):
    (run,) = json.loads(prefix.with_suffix('.json').read_text())
    metric = run['primaryMetric']
    (shots,) = metric['rawData']
    if not (run['jdkVersion'].split('.')[0].split('-')[0] == str(jdk)
            and run['mode'] == ('avgt' if confirm else 'ss') and run['jmhVersion'] == '1.37'
            and run['forks'] == run['threads'] == run['measurementBatchSize'] == 1
            and metric['scoreUnit'] == 'us/op' and run['warmupIterations'] == (4 if confirm else 320)
            and len(shots) == run['measurementIterations'] == (6 if confirm else 480)
            and math.isclose(sum(shots)/len(shots),metric['score'])
            and all(0 < us < math.inf for us in shots)):
        raise ValueError(prefix)
    vm = run['vmVersion']
    if confirm:
        if run['benchmark'] != 'qualification.FreshBuild.build':
            raise ValueError(prefix)
        for i,us in enumerate(shots,4):
            yield f'{vm},{block},{variant},{i},confirm,0,0,{us},\n'
        return
    with prefix.with_suffix('.csv').open() as stream:
        ledger = list(csv.DictReader(stream))
    if (run['params'] != dict(block=str(block),variant=variant) or len(ledger)!=480
            or run['benchmark'] != 'qualification.TableStudy.operation'):
        raise ValueError(prefix)
    for i,(row,us) in enumerate(zip(ledger,shots),320):
        task = (5*(i%16)+3*(i//16)+7*block)%16
        alloc = int(row['allocated_bytes'])
        if (int(row['iteration']),int(row['task'])) != (i,task) or alloc < 0:
            raise ValueError((prefix,i))
        mode,k,n = label(task,variant)
        yield f'{vm},{block},{variant},{i},{mode},{k},{n},{us},{alloc}\n'


if __name__ == '__main__':
    source,dest = map(Path,sys.argv[1:])
    dest.mkdir(exist_ok=True)
    for j in [25,27,28]:
        rows = ['vm,block,variant,iteration,mode,kib,calls,us,allocated_bytes\n']
        for b in range(7):
            for v in variants:
                rows.extend(read(source/f'{j}-{b}-{v}',j,b,v))
                if b<3 and v!='default':
                    rows.extend(read(source/'confirm'/f'{j}-{b}-{v}',j,b,v,True))
        (dest/f'{j}.csv.gz').write_bytes(gzip.compress(''.join(rows).encode(),mtime=0))
