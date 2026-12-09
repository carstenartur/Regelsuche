"""Compare SDK position forecasts on measurements acquired with a separate simulator seed."""
import argparse
import csv
import json
from pathlib import Path
import subprocess
import sys

import numpy as np

from force_search import discover, intervals


WORLDS = ('gravity', 'yukawa', 'fractional', 'oscillator', 'coulomb_easy', 'extra_dimensions')


def observations(tape):
    for index, record in enumerate(tape):
        request, response = record['request'], record['response']
        origin = np.asarray(request['pos2'])
        velocity = np.asarray(request['velocity2'])
        radius = np.linalg.norm(origin)
        if not np.isfinite(radius) or radius <= 0:
            raise ValueError('The radial basis requires a nonzero finite initial displacement')
        radial = origin / radius
        basis = np.array([radial, [-radial[1], radial[0]]])
        vr, vt = basis @ velocity
        for time, measured in zip(response['measurement_times'], response['pos2'], strict=True):
            if time <= 0:
                continue
            inputs = [time, radius, vr, vt, request['p1'], request['p2']]
            ballistic = origin + velocity * time
            yield index, request, inputs, basis, ballistic, np.asarray(measured)


def encode(values):
    return '\t'.join(map(str, values))


def compare(train_path, test_path, java, classpath):
    train, test = [json.loads(p.read_text(encoding='utf-8')) for p in (train_path, test_path)]
    if len(train) != 5 or len(test) != 5:
        raise ValueError('This protocol compares two tapes of five trajectories each')
    train_requests = {json.dumps(r['request'], sort_keys=True) for r in train}
    if any(json.dumps(r['request'], sort_keys=True) in train_requests for r in test):
        raise ValueError('Training and test conditions overlap')
    lines = [encode([index, *x, *(basis @ (observed - ballistic))])
             for index, _, x, basis, ballistic, observed in observations(train)]
    lines.append('predict')
    holdout = list(observations(test))
    lines.extend(encode(x) for _, _, x, _, _, _ in holdout)
    process = subprocess.run([java, '-Xmx384m', '-cp', classpath, 'TrajectoryFit'],
                             input='\n'.join(lines) + '\n', text=True, capture_output=True)
    if process.returncode:
        raise RuntimeError(process.stderr)
    radial, tangential, *predictions = process.stdout.splitlines()
    if not radial.startswith('LAW\t') or not tangential.startswith('LAW\t'):
        raise ValueError('Expected two frozen SDK equations')
    # Regenerate our own topology-specific reference from the training tape before evaluating it.
    python_model = discover([intervals(t['request'], t['response']) for t in train])[0]
    namespace = {}
    exec(python_model.source(), namespace)
    error = {'sdk': [], 'python': [], 'ballistic': []}
    for record, prediction in zip(holdout, predictions, strict=True):
        _, request, x, basis, ballistic, measured = record
        residual = np.array([float(v) for v in prediction.split('\t')])
        sdk = ballistic + basis.T @ residual
        try:
            python, _ = namespace['discovered_law']([0., 0.], request['pos2'], request['p1'], request['p2'],
                                                    request['velocity2'], x[0])
        except (ValueError, ArithmeticError, RuntimeError):
            python = [np.nan, np.nan]
        for name, pos in [('sdk', sdk), ('python', python), ('ballistic', ballistic)]:
            diff = np.asarray(pos) - measured
            error[name].append(float(diff @ diff))
    return [len(predictions), *(float(np.mean(v)) if np.all(np.isfinite(v)) else 'nonfinite' for v in error.values()),
            radial.split('\t', 1)[1], tangential.split('\t', 1)[1]]


def locate_tape(directories, world, seed, policy):
    paths = [root / f'{world}-{seed}-{policy}.json' for root in directories]
    matches = [path for path in paths if path.is_file()]
    if len(matches) != 1:
        raise ValueError(f'Expected exactly one tape for {world}/{seed}/{policy}')
    return matches[0]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--tapes', type=Path, nargs='+', required=True)
    parser.add_argument('--java', default='java')
    parser.add_argument('--classpath', required=True, help='compiled harness and SDK runtime classes')
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    with args.output.open('x', encoding='utf-8', newline='') as stream:
        writer = csv.writer(stream, delimiter='\t', lineterminator='\n')
        writer.writerow(['world', 'training_seed', 'test_seed', 'policy', 'predictions', 'sdk_mse', 'python_mse',
                         'ballistic_mse', 'sdk_radial_equation', 'sdk_tangential_equation'])
        for world in WORLDS:
            for seed in (0, 1):
                for policy in ('active', 'uniform'):
                    train = locate_tape(args.tapes, world, seed, policy)
                    test = locate_tape(args.tapes, world, 1 - seed, policy)
                    result = compare(train, test, args.java, args.classpath)
                    writer.writerow([world, seed, 1 - seed, policy, *result])
                    stream.flush()
                    print(world, seed, policy, *result[:4], file=sys.stderr, flush=True)


if __name__ == '__main__':
    main()
