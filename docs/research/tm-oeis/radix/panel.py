"""Produce deterministic blinded controls and score the two SDK arms after fitting."""
import argparse
import csv
import hashlib
import json
from pathlib import Path


def digits(n, base):
    result = []
    while n:
        n, digit = divmod(n, base)
        result.append(digit)
    return result or [0]


def carryless(n, constant, base):
    left, right = digits(n, base), digits(constant, base)
    width = max(len(left), len(right))
    left.extend([0] * (width - len(left)))
    right.extend([0] * (width - len(right)))
    return sum(((x+y) % base) * base**i for i, (x, y) in enumerate(zip(left, right)))


def prepare(path):
    path.mkdir(parents=True, exist_ok=False)
    with (path/'inputs.tsv').open('w') as inputs, (path/'answers.tsv').open('w') as answers:
        inputs.write('case\tfirst_index\tprefix\n')
        answers.write('case\tgroup\tsuffix\n')
        index = 0
        for base in (3, 5, 7, 10, 13):
            for first in (0, 1, 4):
                families = dict(squares=lambda n: 11-2*sum(d*d for d in digits(n, base)),
                                cubes=lambda n: 5+3*sum(d**3 for d in digits(n, base)),
                                carryless=lambda n: carryless(n, base+2, base),
                                recode=lambda n: sum(d * 23**i for i,d in enumerate(digits(n, base))),
                                concat=lambda n: n*base**len(digits(n+1, base))+n+1)
                for family, fn in families.items():
                    index += 1
                    key = f'case{index:04}'
                    values = [str(fn(n)) for n in range(first, first+35)]
                    inputs.write(f'{key}\t{first}\t{",".join(values[:25])}\n')
                    answers.write(f'{key}\t{family}\t{",".join(values[25:])}\n')


def score(path, predictions):
    with (path/'answers.tsv').open() as source, predictions.open() as output:
        references = list(csv.DictReader(source, delimiter='\t'))
        rows = list(csv.DictReader(output, delimiter='\t'))
    if [r['case'] for r in rows] != [r['case'] for r in references]:
        raise ValueError('case mismatch')
    groups, changes = {}, []
    for ref, row in zip(references, rows):
        group = ref.get('group', 'all')
        arms = groups.setdefault(group, {k: [0, 0, 0] for k in ('implicit','radix')})
        for arm, counts in arms.items():
            outcome = 2 if row[arm] == '-' else int(row[arm] != ref['suffix'])
            counts[outcome] += 1
        if row['radix'] != row['implicit']:
            changes.append(dict(case=row['case'], group=group, correct=row['radix'] == ref['suffix']))
    return dict(groups=groups, changes=changes,
                inputs_sha256=hashlib.sha256((path/'inputs.tsv').read_bytes()).hexdigest(),
                predictions_sha256=hashlib.sha256(predictions.read_bytes()).hexdigest())


if __name__ == '__main__':
    cli = argparse.ArgumentParser()
    actions = cli.add_subparsers(dest='action', required=True)
    actions.add_parser('prepare').add_argument('path', type=Path)
    scoring = actions.add_parser('score')
    scoring.add_argument('path', type=Path)
    scoring.add_argument('predictions', type=Path)
    args = cli.parse_args()
    if args.action == 'prepare':
        prepare(args.path)
    else:
        print(json.dumps(score(args.path, args.predictions), indent=2))
