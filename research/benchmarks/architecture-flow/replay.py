"""Reproduce the observed archive differences in isolated operations. Diagnostic work is excluded from fitting."""
from argparse import ArgumentParser
import csv
import gzip
from pathlib import Path
import subprocess
from concurrent.futures import ThreadPoolExecutor
from collections import Counter


def stage_rows(path, op):
    with path.open() as f:
        rows = list(csv.reader(f, delimiter='\t'))[1:]  # unconditional mean
    return [r for r in rows if (r[0].startswith('layer/') if op == 'LEARNED' else
                                not r[0].startswith(('layer/', 'symbolic/')) and r[0] != 'structure')]


def replay(job):
    dataset, operation, label, rows = job
    target = args.out / f'{dataset}-{operation}-{label}.tsv'
    if not args.check:
        cmd = ['java', '-XX:ActiveProcessorCount=1', '-XX:+UseSerialGC', '-Xmx710m', '-cp', args.cp,
               'de.regelsuche.math.algorithms.scientific.ReplayCut',
               str(args.reference / 'data' / (dataset + '.csv')), operation, str(len(rows))]
        with target.open('w') as stream:
            subprocess.run(cmd, check=True, stdout=stream)
    with target.open() as stream:
        measured = list(csv.reader(stream, delimiter='\t'))
    if measured != rows:
        raise ValueError(f'{target}: proposal order, formula, error or size differed')
    return len(rows)


if __name__ == '__main__':
    parser = ArgumentParser(description=__doc__)
    parser.add_argument('--cp', help='Classpath containing compiled ReplayCut and both the search and its dependencies')
    parser.add_argument('--check', action='store_true', help='Verify stored replays without a new search')
    for key, default in [('reference', '../full'), ('before', 'before'), ('after', 'after'), ('out', 'replay')]:
        parser.add_argument('--' + key, type=Path, default=default)
    args = parser.parse_args()
    args.out.mkdir(exist_ok=True, parents=True)
    jobs = []
    for data, op in [('traffic', 'ADAPTIVE'), ('gas', 'ADAPTIVE'), ('traffic', 'LEARNED'), ('concrete', 'LEARNED')]:
        events = (args.after / 'rs' / (data + '.events')).read_text()
        if f'\tflow/{op}\tBUDGET\t' not in events:
            raise ValueError(f'{data}: no observed cut at {op}')
        for label in ('before', 'after'):
            expected = stage_rows(getattr(args, label) / 'rs' / (data + '.tsv'), op)
            jobs.append((data, op, label, expected))
    with ThreadPoolExecutor(max_workers=3) as pool:
        counts = list(pool.map(replay, jobs))
    recovered = Counter()
    for j in range(0, len(jobs), 2):
        data, op = jobs[j][:2]
        before, after = [Counter(map(tuple, job[3])) for job in jobs[j:j+2]]
        for (stage, error, size, formula), count in (before - after).items():
            recovered[data, stage, float(error), int(size), formula] += count
        print(data, op, counts[j], counts[j+1], sum((before-after).values()), sum((after-before).values()))

    with gzip.open('comparison/missing.csv.gz', 'rt') as stream:
        missing = Counter((r['dataset'], r['stage'], float(r['rmse']), int(r['operations']), r['expression'])
                          for r in csv.DictReader(stream))
    if missing != recovered:
        raise ValueError(f'Unexplained {sum((missing-recovered).values())}, extra {sum((recovered-missing).values())}')
    print('Exact matches', sum(missing.values()))
