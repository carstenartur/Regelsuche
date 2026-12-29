"""Recompute the selection from the checked-in JMH iteration values. No JVM needed."""
import csv
import math
import statistics
import sys
from collections import defaultdict
from pathlib import Path


def summarize(path):
    trials = defaultdict(list)
    with path.open() as stream:
        for r in csv.DictReader(stream):
            stage = r['stage']
            key = (stage, int(r['seed']), int(r['calls']), int(r['bytes']), r['name'])
            value = float(r['microseconds'])
            assert math.isfinite(value) and value > 0
            assert len(trials[key])+1 == int(r['iteration'])
            trials[key].append(value)
    assert len(trials) == 22+3*12+2*4
    for (stage, *_), values in trials.items():
        assert len(values) == (5 if stage.startswith('test') else 4)
    means = {k: statistics.mean(v) for k,v in trials.items()}
    ranked = sorted((v,name) for (stage,seed,n,size,name),v in means.items()
                    if (stage,seed,n,size)==('train',1785,0,4096)
                    and name not in ('Original','Packed'))
    assert len(ranked)==20
    challenger = ranked[0][1]
    print(path, challenger)
    for n,size in [(i,4096) for i in (0,1,4,16,64,256)] + [(0,1024),(0,65536)]:
        check = size == 4096
        keys = [('test'+str(i),3801+i) for i in range(3)] if check else [
            ('size'+str(i),4801+i) for i in range(2)]
        base, selected = [[means[stage,seed,n,size,name] for stage,seed in keys]
                          for name in ('Packed',challenger)]
        ratios = [a/b for a,b in zip(selected,base)]
        wins = sum(r < 1 for r in ratios)
        ratio = statistics.median(ratios)
        choice = challenger if wins == len(keys) and ratio < .95 else 'Packed'
        print(size, n, round(statistics.median(base),3), round(statistics.median(selected),3),
              round(1/ratio,3), wins, choice if check else 'exploratory')


def startup(paths):
    pairs = {}
    for path in paths:
        with path.open() as stream:
            for r in csv.DictReader(stream):
                key = (int(r['calls']), int(r['seed']), r['name'])
                assert key not in pairs
                pairs[key] = float(r['microseconds'])
    variants = {k[2] for k in pairs} - {'Packed'}
    assert len(variants)==1
    name = variants.pop()
    print('calls,packed_ms,candidate_ms,wins,choice')
    for n in sorted({k[0] for k in pairs}):
        a,b = [[pairs[n,i,v] for i in range(6801,6804)] for v in ('Packed',name)]
        wins = sum(y<x for x,y in zip(a,b))
        ratio = statistics.median(y/x for x,y in zip(a,b))
        choice = name if wins==3 and ratio<0.95 else 'Packed'
        print(n,round(statistics.median(a)/1000,3),round(statistics.median(b)/1000,3),wins,choice,sep=',')


if sys.argv[1]=='--startup':
    startup([Path(arg) for arg in sys.argv[2:]])
else:
    for arg in sys.argv[1:]:
        summarize(Path(arg))
