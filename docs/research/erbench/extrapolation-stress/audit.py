"""Freeze train-only stress decisions, then score both arms on unopened external targets."""
import argparse
import csv
import hashlib
import json
from pathlib import Path
import sys
import numpy as np
from scipy.stats import qmc


def prediction(formula, x):
    variables = {f'x_{i}': x[:, i] for i in range(x.shape[1])}
    variables.update(E=np.e, pi=np.pi)
    functions = {s: getattr(np, s) for s in 'sin cos tan log exp sqrt tanh sinh cosh abs sign log1p expm1'.split()}
    functions.update(Abs=np.abs, asinh=np.arcsinh, acosh=np.arccosh, atan=np.arctan,
                     cot=lambda x: 1 / np.tan(x),
                     log=lambda x, base=None: np.log(x) if base is None else np.log(x) / np.log(base))
    with np.errstate(all='ignore'):
        value = parse_formula(formula, variables, functions, np.float64)
        return np.broadcast_to(np.asarray(value, dtype=float), len(x))


def read_tsv(path):
    with path.open() as stream:
        return list(csv.DictReader(stream, delimiter='\t'))


def output_tsv(path, rows):
    with path.open('x') as stream:
        writer = csv.DictWriter(stream, fieldnames=rows[0], delimiter='\t', lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)


def freeze(train, models, output):
    rows = read_tsv(models)
    ids = {row['id'] for row in rows}
    if len(rows) != len(ids) or ids != {path.stem for path in train.glob('*.bin')}:
        raise ValueError('incomplete or duplicated fits')
    decisions = []
    for row in rows:
        path = train / (row['id'] + '.bin')
        if hashlib.sha256(path.read_bytes()).hexdigest() != row['train_sha256']:
            raise ValueError('model/input mismatch')
        x, y = matrix(path)
        median = np.median(y)
        scale = max(1e-12, np.max(abs(y - median)))
        low, high = x.min(axis=0), x.max(axis=0)
        unit = qmc.Halton(x.shape[1], scramble=False).random(1024)
        probe = low + (2 * unit - 0.5) * (high - low)
        ordinary = row['expression']
        values = prediction(ordinary, probe) if row['status'] == 'ok' else np.full(len(probe), np.nan)
        finite = np.isfinite(values)
        invalid = int(np.count_nonzero(~finite))
        peak = np.max(np.abs(values[finite] - median) / scale, initial=0)
        fallback = invalid / len(probe) >= 0.01 or peak > 1e6
        decisions.append(dict(id=row['id'], train_sha256=row['train_sha256'], scale=scale,
                              median=median, invalid=invalid, peak=peak, fallback=int(fallback),
                              ordinary=ordinary, guarded=str(float(median)) if fallback else ordinary))
    output_tsv(output, decisions)


def score(scoring, choices, output):
    manifest = json.loads((scoring / 'manifest.json').read_text())
    cases = []
    for record in read_tsv(choices):
        key = record['id']
        entry = manifest[key]
        if record['train_sha256'] != entry['train_sha256']:
            raise ValueError('target mismatch')
        x, y = matrix(scoring / (key + '.bin'))
        if not np.all(np.isfinite(y)):
            raise ValueError('nonfinite recorded reference')
        case = dict(id=key, family=entry['family'], task=entry['task'], seed=entry['seed'],
                    fallback=record['fallback'], count=len(y))
        for arm in ('ordinary', 'guarded'):
            pred = prediction(record[arm], x) if record[arm] else np.full(len(x), np.nan)
            if np.all(np.isfinite(pred)):
                residual = (pred.astype(np.longdouble) - y) / np.longdouble(record['scale'])
                rmse = float(np.sqrt(np.mean(np.square(residual))))
            else:
                rmse = float('inf')
            case[arm + '_scaled_rmse'] = rmse
            case[arm + '_strict'] = int(np.all(np.isclose(pred, y, atol=1e-6, rtol=1e-6)))
        cases.append(case)
    output_tsv(output, cases)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('repository', type=Path)
    parser.add_argument('mode', choices=('freeze', 'score'))
    parser.add_argument('matrix_directory', type=Path)
    parser.add_argument('table', type=Path)
    parser.add_argument('output', type=Path)
    args = parser.parse_args()
    sys.path.insert(0, str(args.repository.resolve() / 'scripts/erbench'))
    from score import parse_formula
    from external import matrix
    run = freeze if args.mode == 'freeze' else score
    run(args.matrix_directory, args.table, args.output)
