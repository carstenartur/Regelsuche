"""Bind a test plan, then score only its frozen native vectors with author metrics."""

import argparse
import ast
import csv
import hashlib
import importlib.metadata
import json
import math
from pathlib import Path
import platform
import subprocess
import sys

import numpy as np


HERE = Path(__file__).resolve().parent
STUDY = HERE.parent
REPO = HERE.parents[4]
AUTHOR_COMMIT = 'f9fb3883086870a27b31917ccde1f78c95d53cb2'
TABLE_HASH = 'd64591ca0e8789f538b34dc05c846ed20367e30fc5a3edd105af86d9e51acffd'
FROZEN_HASH = '60fb3c7a2859d117572827961559e435f4e1851baf88211ebce65ac8201c702a'
SEGMENTS = ('multisine', 'arrow_full', 'arrow_no_extrapolation')
STARTS = (105712, 100, 100)
LENGTHS = (21688, 40475, 32000)


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def git(path, *args):
    return subprocess.check_output(['git', '-C', str(path), *args], text=True).strip()


def models():
    table = STUDY / 'evidence/first/models.tsv'
    frozen_path = STUDY / 'frozen-candidates.json'
    if digest(table) != TABLE_HASH or digest(frozen_path) != FROZEN_HASH:
        raise ValueError('frozen coefficient artifact changed')
    with table.open(encoding='utf-8') as source:
        rows = list(csv.DictReader(source, delimiter='\t'))
    if tuple(row['profile'] for row in rows) != ('linear', 'feedback'):
        raise ValueError('unexpected model profiles')
    frozen = json.loads(frozen_path.read_text())
    for row in rows:
        final = ast.literal_eval(row['final_model'])
        model = {'output_lags': int(row['output_lags']), 'input_lag': int(row['input_lag']),
                 'degree': int(row['degree']), 'implicit_cubic': row['implicit'] == 'true',
                 'coefficients': final}
        bound = frozen['models'][row['profile']]
        canonical = json.dumps(model, sort_keys=True, separators=(',', ':'), allow_nan=False).encode()
        if bound['model'] != model or bound['canonical_model_sha256'] != hashlib.sha256(canonical).hexdigest():
            raise ValueError('model fingerprint mismatch')
        if not bound['refinement_selected']:
            raise ValueError('this frozen evaluation expected validation-selected refinement')
        for field in ('refitting_seed', 'final_model'):
            values = ast.literal_eval(row[field])
            if len(values) != int(row['coefficients']) or not all(math.isfinite(x) for x in values):
                raise ValueError('invalid frozen coefficients')
    return rows


def source_hashes(loader):
    if git(loader, 'rev-parse', 'HEAD') != AUTHOR_COMMIT:
        raise ValueError('unexpected author revision')
    if git(loader, 'status', '--porcelain', '--untracked-files=no'):
        raise ValueError('modified author source')
    paths = [HERE / 'PROTOCOL.md', HERE / 'score_frozen.py', HERE / 'evaluate.sh',
             STUDY / 'verify_training.py', STUDY / 'frozen-candidates.json',
             STUDY / 'evidence/first/models.tsv', STUDY.parent / 'prepare.py',
             REPO / 'regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/PolynomialFeedback.java',
             REPO / 'regelsuche-discovery-sdk/src/test/java/de/regelsuche/sdk/discovery/SilverboxFrozenEvaluationTest.java',
             REPO / 'regelsuche-discovery-sdk/pom.xml']
    result = {str(path.relative_to(REPO)): digest(path) for path in paths}
    for path in sorted((loader / 'nonlinear_benchmarks').rglob('*.py')):
        result['AUTHOR/' + str(path.relative_to(loader))] = digest(path)
    result['AUTHOR/pyproject.toml'] = digest(loader / 'pyproject.toml')
    return result


def plan(args):
    rows = models()
    hashes = source_hashes(args.loader)
    if git(REPO, 'status', '--porcelain'):
        raise ValueError('bind a clean committed source before opening tests')
    versions = {name: importlib.metadata.version(name)
                for name in ('numpy', 'scipy', 'requests', 'tqdm', 'rarfile')}
    # The pinned author package declares progressbar. Earlier evaluation
    # environments used its compatible progressbar2 alternative; record the
    # distributions actually installed without requiring the alternative.
    for name in ('progressbar', 'progressbar2'):
        try:
            versions[name] = importlib.metadata.version(name)
        except importlib.metadata.PackageNotFoundError:
            pass
    if not any(name in versions for name in ('progressbar', 'progressbar2')):
        raise importlib.metadata.PackageNotFoundError('progressbar or progressbar2')
    result = {'phase': 'FROZEN_BEFORE_OFFICIAL_TEST', 'source_local_commit': git(REPO, 'rev-parse', 'HEAD'),
              'source_tree': git(REPO, 'rev-parse', 'HEAD^{tree}'), 'author_commit': AUTHOR_COMMIT,
              'source_hashes': hashes, 'python': platform.python_version(), 'packages': versions,
              'profiles': [row['profile'] for row in rows], 'arms': ['baseline', 'refined'],
              'segments': list(SEGMENTS), 'starts': list(STARTS), 'lengths': list(LENGTHS), 'warmup': 50,
              'command': ['bash', str(HERE / 'evaluate.sh'), str(args.loader.resolve()),
                          str(args.cache.resolve()), str(args.output.resolve())]}
    args.output.mkdir(parents=True, exist_ok=True)
    with (args.output / 'plan.json').open('x', encoding='utf-8') as target:
        json.dump(result, target, indent=2)
        target.write('\n')
    print(json.dumps({'plan_sha256': digest(args.output / 'plan.json'), 'source_hashes': hashes}, indent=2))


def verify_binding(args):
    bound = json.loads((args.output / 'plan.json').read_text())
    if bound['source_hashes'] != source_hashes(args.loader):
        raise ValueError('evaluation source changed after plan binding')
    if bound['author_commit'] != AUTHOR_COMMIT:
        raise ValueError('author pin changed')
    models()
    return bound


def number(value):
    return float(value) if math.isfinite(float(value)) else None


def score(args):
    bound = verify_binding(args)
    if (args.output / 'scores.jsonl').exists() or (args.output / 'results.json').exists():
        raise ValueError('refusing to overwrite an existing score')
    mat = args.cache / 'Silverbox/SilverboxFiles/SNLS80mV.mat'
    if digest(mat) != '5c7413a52255af0cb4e2f93fb6903beb92b08965ba1e6ad0a6ffedfed8477ed4':
        raise ValueError('unexpected source MAT')
    if not (args.cache / 'Silverbox/SilverboxFiles.zip').is_file():
        raise ValueError('verified local author cache required; no dataset download in scorer')
    sys.path.insert(0, str(args.loader.resolve()))
    import nonlinear_benchmarks
    from nonlinear_benchmarks.error_metrics import RMSE
    sys.path.insert(0, str(STUDY))
    from verify_training import simulate
    train, tests = nonlinear_benchmarks.Silverbox(dir_placement=args.cache)
    if len(train) != 65062 or tuple(map(len, tests)) != LENGTHS:
        raise ValueError('unexpected official split')
    if any(series.state_initialization_window_length != 50 for series in tests):
        raise ValueError('unexpected official initialization')
    rows = {row['profile']: row for row in models()}
    payload = (args.output / 'native-predictions.bin').read_bytes()
    if len(payload) != 376652 * 8:
        raise ValueError('unexpected native-vector storage size')
    with (args.output / 'native-index.tsv').open(encoding='utf-8') as source:
        index = list(csv.DictReader(source, delimiter='\t'))
    expected = [(profile, arm, segment) for profile in rows
                for arm in ('baseline', 'refined') for segment in SEGMENTS]
    if [(row['profile'], row['arm'], row['segment']) for row in index] != expected:
        raise ValueError('native index has missing, duplicated or reordered entries')
    results = []
    offset = 0
    with (args.output / 'scores.jsonl').open('x', encoding='utf-8') as progress:
        for item in index:
            position = SEGMENTS.index(item['segment'])
            series = tests[position]
            count = LENGTHS[position]
            if (int(item['source_start']), int(item['length']), int(item['warmup']), int(item['offset_doubles'])) != (STARTS[position], count, 50, offset):
                raise ValueError('native partition mismatch')
            vector = payload[offset * 8:(offset + count) * 8]
            if hashlib.sha256(vector).hexdigest() != item['prediction_sha256']:
                raise ValueError('native vector hash mismatch')
            native = np.frombuffer(vector, dtype='>f8')
            native_nonfinite = int(np.count_nonzero(~np.isfinite(native)))
            if native_nonfinite != int(item['nonfinite']):
                raise ValueError('nonfinite count mismatch')
            official = float(RMSE(series, native))
            row = rows[item['profile']]
            coefficients = ast.literal_eval(row['refitting_seed' if item['arm'] == 'baseline' else 'final_model'])
            independent_error = None
            try:
                independent = simulate(row, coefficients, series.u, series.y[:50])
                independent_score = float(RMSE(series, independent))
                independent_nonfinite = int(np.count_nonzero(~np.isfinite(independent)))
                maximum_difference = float(np.max(np.abs(independent - native)))
            except (ArithmeticError, ValueError) as error:
                independent_error = type(error).__name__ + ': ' + str(error)
                independent_score = float('nan')
                independent_nonfinite = count
                maximum_difference = float('nan')
            verified = (native_nonfinite == 0 and independent_nonfinite == 0
                        and math.isclose(official, float(item['native_rmse_mV']) / 1000, abs_tol=1e-10, rel_tol=0)
                        and math.isclose(official, independent_score, abs_tol=1e-10, rel_tol=0)
                        and maximum_difference <= 1e-9)
            result = {'profile': item['profile'], 'arm': item['arm'], 'segment': item['segment'],
                      'native_nonfinite': native_nonfinite, 'official_rmse_mV': number(official * 1000),
                      'independent_rmse_mV': number(independent_score * 1000),
                      'maximum_prediction_difference_V': number(maximum_difference),
                      'independent_nonfinite': independent_nonfinite, 'independent_error': independent_error,
                      'verified': verified, 'prediction_sha256': item['prediction_sha256']}
            results.append(result)
            progress.write(json.dumps(result, allow_nan=False) + '\n')
            progress.flush()
            offset += count
    verify_binding(args)
    output = {'phase': 'FROZEN_OFFICIAL_TEST_COMPLETE', 'author_commit': bound['author_commit'],
              'plan_sha256': digest(args.output / 'plan.json'),
              'native_predictions_sha256': digest(args.output / 'native-predictions.bin'),
              'all_vectors_verified': all(row['verified'] for row in results), 'results': results}
    with (args.output / 'results.json').open('x', encoding='utf-8') as target:
        json.dump(output, target, indent=2, allow_nan=False)
        target.write('\n')
    print(json.dumps(output, indent=2, allow_nan=False))
    if not output['all_vectors_verified']:
        raise SystemExit('Frozen Silverbox verification failed; all results retained in '
                         + str(args.output / 'results.json'))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('phase', choices=('plan', 'verify-binding', 'score'))
    parser.add_argument('--loader', type=Path, required=True)
    parser.add_argument('--cache', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    if args.phase == 'plan':
        plan(args)
    elif args.phase == 'verify-binding':
        verify_binding(args)
        print('Frozen source/model binding verified before data access.')
    else:
        score(args)


if __name__ == '__main__':
    main()
