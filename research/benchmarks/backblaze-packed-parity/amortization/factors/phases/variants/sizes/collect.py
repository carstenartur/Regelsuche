"""Join JMH single-shot times and the worker's allocation ledger in execution order."""
import csv
import gzip
import json
import math
from pathlib import Path
import sys

grid = [[1,4,8,16,32,64,80,96,112,128,192,256], [1,2,4,8,12,16,24,28,32,40,48,64],
        [1,2,3,4,5,6,7,8,12,16], [1,2,3,4,6,8]]
cells = [(4**i,n) for i,ns in enumerate(grid) for n in ns]
variants = 'default old counts scratch cache cold all'.split()


def read_run(prefix, jdk, block, variant):
    (run,) = json.loads(prefix.with_suffix('.json').read_text())
    metric = run['primaryMetric']
    (shots,) = metric['rawData']
    with prefix.with_suffix('.csv').open() as stream:
        ledger = list(csv.DictReader(stream))
    if not (run['params'] == dict(block=str(block), variant=variant)
            and run['jdkVersion'].split('.')[0].split('-')[0] == str(jdk)
            and run['benchmark'] == 'qualification.SizeGrid.series'
            and run['mode'] == 'ss' and run['jmhVersion'] == '1.37'
            and run['forks'] == run['threads'] == run['measurementBatchSize'] == 1
            and metric['scoreUnit'] == 'us/op' and run['warmupIterations'] == 240
            and len(ledger) == len(shots) == run['measurementIterations'] == 320
            and math.isclose(sum(shots)/320, metric['score'])):
        raise ValueError(prefix)
    for i, (row, us) in enumerate(zip(ledger, shots), 240):
        k, n = cells[(13*(i%40)+7*(i//40)+11*block)%40]
        alloc = int(row['allocated_bytes'])
        if (int(row['iteration']), int(row['shard_bytes']), int(row['calls'])) != (i,k*1024,n) or alloc < 0 or not 0 < us < math.inf:
            raise ValueError((prefix,i))
        yield f"{run['vmVersion']},{block},{variant},{i},{k},{n},{us},{alloc}\n"


if __name__ == '__main__':
    source, dest = map(Path, sys.argv[1:])
    dest.mkdir(exist_ok=True)
    for jdk in [25,27,28]:
        rows = ['vm,block,variant,iteration,kib,calls,us,allocated_bytes\n']
        for b in range(7):
            for v in variants:
                rows.extend(read_run(source/f'{jdk}-{b}-{v}', jdk,b,v))
        (dest/f'{jdk}.csv.gz').write_bytes(gzip.compress(''.join(rows).encode(),mtime=0))
