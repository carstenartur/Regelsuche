"""Preserve displayed warmup progression and unrounded measured scores."""
from pathlib import Path
import csv
import json
import math
import re
import sys


def trace(prefix,block,name):
    (d,) = json.loads(prefix.with_suffix('.json').read_text())
    m = d['primaryMetric']
    (shots,) = m['rawData']
    if not (d['params']==dict(variant=name,block=str(block),size='4096')
            and d['benchmark']=='qualification.Measure.encode' and d['mode']=='avgt'
            and d['vmVersion']=='28-ea+29-2360' and d['jmhVersion']=='1.37'
            and d['warmupIterations']==20 and d['measurementIterations']==len(shots)==6
            and d['warmupTime']=='1 s' and d['measurementTime']=='500 ms'
            and m['scoreUnit']=='us/op' and math.isclose(sum(shots)/6,m['score'])):
        raise ValueError(prefix)
    warm = re.findall(r'^# Warmup Iteration\s+(\d+):\s+([\d.]+) us/op',prefix.with_suffix('.log').read_text(),re.M)
    if [int(i) for i,_ in warm]!=list(range(1,21)):
        raise ValueError('incomplete warmup')
    compiled = set()
    with prefix.with_suffix('.xml').open() as stream:
        for line in stream:
            if line.startswith('<nmethod ') and "compiler='c2'" in line and "compile_kind='osr'" not in line:
                hit = re.search(r"method='qualification\."+name+r" row(\d+) ",line)
                if hit:
                    compiled.add(hit[1])
    for i,us in enumerate([float(v) for _,v in warm]+shots,1):
        yield [block,name,i,'warmup' if i<=20 else 'measured',us,len(compiled) if name!='Packed' else '']


def collect(source,dest):
    with (dest/'extended.csv').open('w',newline='') as fp:
        writer=csv.writer(fp,lineterminator='\n')
        writer.writerow(['block','variant','iteration','phase','us','c2_rows_by_exit'])
        for b in range(2):
            for name in ['Packed','VectorShared','VectorPlain']:
                writer.writerows(trace(source/'extended'/f'28-{b}-{name}',b,name))


if __name__=='__main__':
    collect(*map(Path,sys.argv[1:]))
