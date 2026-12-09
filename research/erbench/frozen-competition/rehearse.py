"""Run the frozen Java competition path on organizer-generated public inputs and score separately."""
import argparse
import csv
import json
import os
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[4]
SCRIPTS = ROOT / 'scripts' / 'erbench'
sys.path.insert(0, str(SCRIPTS))
from external import matrix


def run(script, *args):
    env = dict(os.environ, SYMPY_GROUND_TYPES='python', OPENBLAS_NUM_THREADS='1')
    subprocess.run([sys.executable, str(SCRIPTS / script), *map(str, args)], check=True, cwd=ROOT, env=env)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('author_data', type=Path)
    parser.add_argument('--profile', choices=('joint', 'recombined', 'expanded', 'expanded-stable', 'projected', 'decimal', 'nested', 'inner', 'shared'), default='joint')
    parser.add_argument('panel', type=Path, help='output of the frozen prepare.py command')
    parser.add_argument('output', type=Path, help='new directory')
    args = parser.parse_args()
    data, panel, output = (v.resolve() for v in (args.author_data, args.panel, args.output))
    output.mkdir(exist_ok=False)
    originals = sorted((panel / 'train').glob('*.bin'))
    if not originals:
        raise ValueError('empty training panel')
    problems = {}
    for i, path in enumerate(originals):
        x, y = matrix(path)
        problems[str(i)] = dict(X=x.tolist(), y=y.tolist())
    bundle = output / 'public-bundle.json'
    bundle.write_text(json.dumps(dict(submission_id='public-rehearsal', problems=problems)))
    train = output / 'anonymous'
    run('competition.py', bundle, train)
    for i, original in enumerate(originals):
        if original.read_bytes() != (train / f'{i}.bin').read_bytes():
            raise ValueError(f'competition input changed task {i}')
    cp = os.pathsep.join(str(v) for v in [*ROOT.glob('*/target/classes'), ROOT/'regelsuche-discovery-sdk/target/test-classes'])
    models = output / 'fit.tsv'
    run('fit.py', train, models, args.profile, '--java-classpath', cp, '--seconds', 45)
    run('competition.py', bundle, output/'public-submission.json', '--models', models)
    with models.open() as source, (output/'scoring-input.tsv').open('x') as target:
        rows = csv.DictReader(source, delimiter='\t')
        writer = csv.DictWriter(target, fieldnames=rows.fieldnames, delimiter='\t', lineterminator='\n')
        writer.writeheader()
        for row in rows:
            row['id'] = originals[int(row['id'])].stem
            writer.writerow(row)
    score_separately(data, panel, output, len(originals))


def score_separately(data, panel, output, count):
    rows = []
    for i in range(count):
        case = output / f'case-{i}.tsv'
        run('paired_score.py', data, panel/'scoring', case, output/'scoring-input.tsv', '--case-index', i)
        with case.open() as stream:
            rows.extend(csv.DictReader(stream, delimiter='\t'))
    if len(rows) != count:
        raise ValueError('incomplete per-case scoring')
    with (output/'scores.tsv').open('x') as stream:
        writer = csv.DictWriter(stream, fieldnames=rows[0], delimiter='\t', lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)


if __name__ == '__main__':
    main()
