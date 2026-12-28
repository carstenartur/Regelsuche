"""Summarize JMH JSON. For the archived develop SS log, keep the completed Kepler group only."""
from pathlib import Path
from statistics import mean
import csv
import json
import re

root = Path(__file__).parent / 'results'
rows = {}
configs = {}
for branch in ('develop','issue-423','series'):
    for mode in ('setup','ss','avgt'):
        file = root / f'{branch}-{mode}.json'
        if not file.exists() and branch == 'develop' and mode == 'ss':
            data = (root / 'develop-ss-partial.log').read_text().split('family = dense')[0]
            assert 'family = kepler' in data and '# Warmup: <none>' in data
            times = list(map(float,re.findall(r'Iteration +1: +([.0-9]+) us/op', data)))
            alloc = list(map(float,re.findall(r'gc.alloc.rate.norm: +([.0-9]+) B/op', data)))
            assert len(times) == len(alloc) == 3
            rows[mode,'kepler',branch] = times, mean(alloc)
            continue
        for record in json.loads(file.read_text()):
            assert record['primaryMetric']['scoreUnit']=='us/op'
            assert record['forks']==3 and record['threads']==1
            assert record['mode']==('avgt' if mode=='avgt' else 'ss')
            config = [record[k] for k in ('jdkVersion','jmhVersion','jvmArgs','warmupIterations',
                      'measurementIterations','measurementTime','warmupTime')]
            assert configs.setdefault(mode,config) == config
            times = record['primaryMetric']['rawData']
            assert len(times) == 3 and all(len(f)==(5 if mode=='avgt' else 1) for f in times)
            family = record.get('params', {}).get('family','plan')
            rows[mode,family,branch] = list(map(mean,times)),record['secondaryMetrics']['gc.alloc.rate.norm']['score']
assert len(rows) == 12
with (root/'summary.csv').open('w',newline='') as out:
    writer = csv.writer(out)
    writer.writerow(['mode','family','branch','us/op','fork_min_us','fork_max_us','B/op','speedup_vs_branch','slowest_candidate_vs_fastest_branch'])
    for (mode,family,b),(times,alloc) in rows.items():
        candidate = rows[mode,family,'series'][0]
        writer.writerow([mode,family,b,*[round(x,3) for x in (mean(times),min(times),max(times),alloc,
                         mean(times)/mean(candidate),min(times)/max(candidate))]])
print((root/'summary.csv').read_text())
