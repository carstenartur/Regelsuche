#!/usr/bin/env python3
"""Prepare, run or score the frozen comparison using separate prefix and answer files."""
import argparse
import csv
import hashlib
import json
from collections import Counter
from pathlib import Path
import subprocess
import tempfile
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
import evaluate

CONTRACT = 'de.regelsuche.sdk.discovery.'
STATUSES = ('exact', 'wrong', 'abstain')


def read(path):
    with path.open(encoding='utf-8', newline='') as stream:
        return list(csv.DictReader(stream, delimiter='\t'))


def write(path, header, rows):
    with path.open('w', encoding='utf-8', newline='') as stream:
        writer = csv.writer(stream, delimiter='\t', lineterminator='\n')
        writer.writerow(header)
        writer.writerows(rows)


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def prepare_tm(source, output):
    output.mkdir(parents=True, exist_ok=False)
    # Use the same seeded control and TM rows as the published four-arm benchmark.
    with tempfile.TemporaryDirectory() as temporary:
        generated = Path(temporary)
        evaluate.prepare(source, generated)
        for name in ('inputs.tsv', 'answers.tsv'):
            with (generated/name).open() as src, (output/name).open('w') as dst:
                dst.write(next(src))
                dst.writelines(line for line in src if line.split('\t', 1)[0].endswith('-25'))
    identifiers = [line.split(maxsplit=1)[0] for line in source.read_text().splitlines()]
    write(output/'manifest.tsv', ('case', 'identifier'),
          ((f'{group}{i}-25', ident) for i, key in enumerate(identifiers)
           for group, ident in (('tm', key), ('control', '-'))))


def fit(args):
    prefix = args.directory/'inputs.tsv'
    baseline = args.directory/'baseline-predictions.tsv'
    option = args.directory/'product-predictions.tsv'
    if baseline.exists() or option.exists():
        raise ValueError('provide fresh prediction paths')
    options = [args.java, '-Xmx256m', '-XX:ActiveProcessorCount=2', '-cp']
    subprocess.run([*options, args.baseline_classpath, CONTRACT+'SequenceCompetitionRun', prefix, baseline], check=True)
    subprocess.run([*options, args.classpath, CONTRACT+'StepProductCompetition', prefix, option], check=True)


def result(forecast, truth):
    if forecast == '-':
        return 'abstain'
    if len(forecast.split(',')) != 10:
        raise ValueError('partial ten-term forecast')
    return 'exact' if forecast == truth else 'wrong'


def score(panels, output):
    counts = Counter()
    transitions = Counter()
    details = []
    fingerprints = {}
    for panel, root in panels:
        answers = read(root/'answers.tsv')
        ids = read(root/'manifest.tsv')
        tested = read(root/'product-predictions.tsv')
        baseline = [r for r in read(root/'baseline-predictions.tsv') if r['horizon'] == '10']
        seen = set()
        for truth, ident, run, control in zip(answers, ids, tested, baseline, strict=True):
            key = truth['case']
            if key in seen or any(r['case'] != key for r in (ident,run,control)):
                raise ValueError('repeated, missing, or reordered case')
            seen.add(key)
            if control['delayed'] != run['baseline']:
                raise ValueError(f'baseline differs from published SDK for {panel}/{key}')
            name = truth.get('group', panel)
            older = result(run['baseline'], truth['suffix'])
            newer = result(run['products'], truth['suffix'])
            counts[name, 'baseline', older] += 1
            counts[name, 'products', newer] += 1
            transitions[name, older, newer] += 1
            if panel == 'fresh' or older != newer:
                details.append((name, key, ident['identifier'], older, newer, run['decision']))
        fingerprints[panel] = {file:digest(root/file) for file in ('inputs.tsv', 'answers.tsv','manifest.tsv','product-predictions.tsv','baseline-predictions.tsv')}
    totals = {name: {arm: {s:counts[name,arm,s] for s in STATUSES} for arm in ('baseline','products')}
              for name in ('tm','control','known','fresh')}
    expected = {'tm':10000,'control':10000,'known':512,'fresh':128}
    if any(sum(totals[name]['baseline'].values()) != n for name,n in expected.items()):
        raise ValueError('unexpected panel size')
    output.mkdir(parents=True, exist_ok=True)
    write(output/'cases.tsv', ('panel','case','identifier','baseline','products','decision'), details)
    report = dict(counts=totals, pairs=[dict(panel=g,baseline=a,products=b,count=n) for (g,a,b),n in sorted(transitions.items())], sha256=fingerprints)
    (output/'results.json').write_text(json.dumps(report,indent=2)+'\n')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    subs = parser.add_subparsers(dest='mode', required=True)
    tm = subs.add_parser('prepare-tm')
    tm.add_argument('data',type=Path)
    tm.add_argument('directory',type=Path)
    learn = subs.add_parser('fit')
    learn.add_argument('--java', default='java')
    learn.add_argument('--classpath', required=True)
    learn.add_argument('--baseline-classpath', required=True)
    learn.add_argument('directory',type=Path)
    evaluate_panels = subs.add_parser('score')
    for name in ('tm','known','fresh','output'):
        evaluate_panels.add_argument('--'+name, required=True, type=Path)
    args = parser.parse_args()
    if args.mode == 'prepare-tm':
        prepare_tm(args.data, args.directory)
    elif args.mode == 'fit':
        fit(args)
    else:
        score([('tm',args.tm),('known',args.known),('fresh',args.fresh)], args.output)


if __name__ == '__main__':
    main()
