"""Recreate the public panels and compare with frozen study results after an SDK build."""
import argparse
import csv
import os
import subprocess
import sys
from pathlib import Path


STUDY = Path(__file__).resolve().parent


def run(script, *args):
    env = dict(os.environ, SYMPY_GROUND_TYPES='python', OPENBLAS_NUM_THREADS='1')
    subprocess.run([sys.executable, str(script), *(str(arg) for arg in args)], check=True, env=env)


def verify(expected, actual, excluded=()):
    def records(path):
        with path.open() as stream:
            return [{k: v for k, v in row.items() if k not in excluded}
                    for row in csv.DictReader(stream, delimiter='\t')]
    if records(expected) != records(actual):
        raise ValueError(f'{actual} differs from {expected}')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('repository', type=Path, help='Regelsuche checkout after mvn test-compile')
    parser.add_argument('source', type=Path, help='pinned public upstream ERBench checkout')
    parser.add_argument('output', type=Path, help='new writable directory')
    args = parser.parse_args()
    root, source, output = (p.resolve() for p in (args.repository, args.source, args.output))
    output.mkdir(parents=True, exist_ok=False)
    scripts = root / 'scripts/erbench'
    cp = os.pathsep.join(str(p) for p in [*sorted(root.glob('*/target/classes')),
                                        root / 'regelsuche-discovery-sdk/target/test-classes'])
    for prefix, skipped, count in [('', 500, 32), ('transfer-', 800, 64)]:
        panel = output / (prefix + 'panel')
        fit, decisions, scores, recovery = [output / (prefix + s + '.tsv')
                                           for s in ('models', 'decisions', 'scores', 'recovery')]
        run(scripts / 'prepare.py', source, panel, '--skip-families', skipped, '--families', count)
        run(scripts / 'fit.py', panel / 'train', fit, 'joint', '--java-classpath', cp, '--seconds', 45)
        run(STUDY / 'audit.py', root, 'freeze', panel / 'train', fit, decisions)
        run(STUDY / 'audit.py', root, 'score', panel / 'scoring', decisions, scores)
        run(STUDY / 'recovery.py', root, source, panel / 'scoring', decisions, recovery)
        verify(STUDY / fit.name, fit, excluded=('fit_seconds', 'startup_seconds'))
        for path in (decisions, scores, recovery):
            verify(STUDY / path.name, path)
        print(f'{2*count} draws matched frozen predictions, decisions, numerical scores and changed recovery rows.')


if __name__ == '__main__':
    main()
