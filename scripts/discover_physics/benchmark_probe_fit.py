"""Verify all ordered fitted models against a pinned source and time paired fits on purchased tapes."""
import argparse
import csv
import hashlib
import importlib.util
import json
from pathlib import Path
from statistics import median
import sys
import time

import probe_search
from cloud_field_study import FRESH, HISTORICAL, paid_data


def load_baseline(path):
    spec = importlib.util.spec_from_file_location('probe_baseline',path)
    module = importlib.util.module_from_spec(spec)
    sys.modules[spec.name] = module
    spec.loader.exec_module(module)
    return module


def ranking(models):
    digest = hashlib.sha256()
    for model in models:
        values = [model.exponent, model.length, *model.coefficients, model.cv_error]
        digest.update((' '.join(v.hex() for v in values)+'\n').encode())
        digest.update(model.source().encode())
    return digest.hexdigest()


def measured(fit,tape):
    start = time.perf_counter_ns()
    cpu = time.process_time_ns()
    fit(tape)
    return (time.perf_counter_ns()-start)/1e6,(time.process_time_ns()-cpu)/1e6


def benchmark(baseline, tapes, output, repetitions):
    output.mkdir(parents=True, exist_ok=True)
    fits = (baseline.discover_probes,probe_search.discover_probes)
    timing,rankings=[],[]
    for seed_index,seed in enumerate(HISTORICAL+FRESH):
        for policy in ('active','uniform'):
            name=f'dark_matter-{seed}-{policy}.json'
            files=[p/name for p in tapes if (p/name).is_file()]
            if len(files)!=1:
                raise ValueError(f'expected precisely one tape for {name}')
            tape=paid_data(json.loads(files[0].read_text()))
            for size in range(2,6):
                prefix=tape[:size]
                old,new=(fit(prefix) for fit in fits)
                a,b=ranking(old),ranking(new)
                if len(old)!=84 or len(new)!=84 or a!=b:
                    raise ValueError(f'candidate order, coefficients, errors or export differ for {name}, size={size}')
                rankings.append((seed,policy,size,len(new),b))
            wall,cpu=[[],[]],[[],[]]
            for rep in range(repetitions):
                order=(seed_index+rep+(policy=='uniform'))%2
                for i in (order,1-order):
                    w,c=measured(fits[i],tape)
                    wall[i].append(w)
                    cpu[i].append(c)
            timing.append((seed,policy,repetitions,*(median(s) for s in (*wall,*cpu))))
    for name,header,rows in [
            ('fit-ranking',('seed','policy','paid_prefix','ranked_models','sha256'),rankings),
            ('fit-timing',('seed','policy','repetitions','baseline_wall_ms','shared_wall_ms','baseline_cpu_ms','shared_cpu_ms'),timing)]:
        with (output/(name+'.tsv')).open('w',newline='') as stream:
            writer=csv.writer(stream,delimiter='\t',lineterminator='\n')
            writer.writerow(header)
            writer.writerows(rows)


if __name__ == '__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--baseline',type=Path,required=True)
    parser.add_argument('--tapes',type=Path,required=True,nargs='+')
    parser.add_argument('--output',type=Path,required=True)
    parser.add_argument('--repetitions',type=int,default=4)
    args=parser.parse_args()
    if args.repetitions<1:
        parser.error('positive repetition count required')
    benchmark(load_baseline(args.baseline),args.tapes,args.output,args.repetitions)
