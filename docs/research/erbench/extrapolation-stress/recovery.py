"""Run the official symbolic metric on the only rows where the two arms differ."""
import argparse
import csv
import json
from pathlib import Path
import signal
import sys


def timeout(signum, frame):
    raise TimeoutError('symbolic metric exceeded ten seconds')


def check(reference, model, x):
    signal.alarm(10)
    try:
        return str(bool(recovery(reference, sympy.sympify(submission_expression(model, x.shape[1])), x)))
    except TimeoutError:
        return 'timeout'
    finally:
        signal.alarm(0)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('repository', type=Path)
    parser.add_argument('source', type=Path)
    parser.add_argument('scoring', type=Path)
    parser.add_argument('decisions', type=Path)
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    sys.path.insert(0, str(args.repository.resolve() / 'scripts/erbench'))
    from prepare import upstream
    upstream(args.source)
    import sympy
    from metrics import recovery
    from external import matrix
    from score import expression, submission_expression
    signal.signal(signal.SIGALRM, timeout)
    manifest = json.loads((args.scoring / 'manifest.json').read_text())
    with args.decisions.open() as inp, args.output.open('x') as out:
        writer = csv.writer(out, delimiter='\t', lineterminator='\n')
        writer.writerow(['id', 'task', 'seed', 'ordinary_recovery', 'guarded_recovery'])
        for row in csv.DictReader(inp, delimiter='\t'):
            if row['fallback'] != '1':
                continue
            entry = manifest[row['id']]
            if row['train_sha256'] != entry['train_sha256']:
                raise ValueError('target mismatch')
            x, _ = matrix(args.scoring / (row['id'] + '.bin'))
            truth = expression(entry['expression'], x.shape[1])
            writer.writerow([row['id'], entry['task'], entry['seed'], check(truth, row['ordinary'], x), check(truth, row['guarded'], x)])
            out.flush()
