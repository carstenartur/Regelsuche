#!/usr/bin/env python3
"""Extract supplementary tables from retained Maven logs; no discovery or tuning."""
import csv
from pathlib import Path
import sys


ROOT = Path(__file__).resolve().parent
ORIGINAL = ROOT.parent / 'results'
METRICS = {
    'PROJECTION_STUDY': ('PROJECTION_MODEL_METRICS',
        'panel family seed noise arm complexity fitted_parameters expression'.split()),
    'BALANCED_STUDY': ('BALANCED_MODEL_METRICS',
        'panel family seed arm complexity fitted_parameters expression'.split()),
    'PROJECTION_REFERENCE': ('PROJECTION_REFERENCE_METRICS',
        'family seed noise arm complexity fitted_parameters expression'.split()),
}
FROZEN = [
    ('development', 'PROJECTION_STUDY', 'projection-development-v1.tsv', 'projection-development'),
    ('development', 'BALANCED_STUDY', 'balanced-development-v1.tsv', 'balanced-development'),
    ('boundaries-historical', 'PROJECTION_STUDY', 'projection-boundaries.tsv', 'projection-boundaries'),
    ('boundaries-historical', 'BALANCED_STUDY', 'balanced-historical.tsv', 'balanced-historical'),
    ('confirmation-references', 'PROJECTION_STUDY', 'projection-confirmation-run1.tsv', 'projection-confirmation'),
    ('confirmation-references', 'PROJECTION_REFERENCE', 'projection-strong-references.tsv', 'projection-references'),
]


def tagged(log, tag):
    return [line.split('\t')[1:] for line in log.read_text().splitlines() if line.startswith(tag + '\t')]


def write(path, header, values):
    assert values, path
    assert all(len(value) == len(header) for value in values), path
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open('w', encoding='utf-8', newline='') as stream:
        writer = csv.writer(stream, delimiter='\t', lineterminator='\n')
        writer.writerow(header)
        writer.writerows(values)


def extract(log, tag, original, stem):
    header = (ORIGINAL / original).read_text().splitlines()[0].split('\t')
    metrics_tag, metrics_header = METRICS[tag]
    values, metrics = tagged(log, tag), tagged(log, metrics_tag)
    assert len(values) == len(metrics), (log, tag)
    write(ROOT / 'results' / (stem + '.tsv'), header, values)
    write(ROOT / 'results' / (stem + '-metrics.tsv'), metrics_header, metrics)
    print(stem, len(values))


def main():
    logs = Path(sys.argv[1])
    if sys.argv[2] == 'frozen':
        for suffix, tag, original, stem in FROZEN:
            extract(logs / ('composition-review-frozen-' + suffix + '.log'), tag, original, 'frozen-' + stem)
    else:
        run = int(sys.argv[2])
        log = logs / ('composition-review-corrected-run' + str(run) + '.log')
        for tag, original, panel in [
                ('PROJECTION_STUDY', 'projection-confirmation-run1.tsv', 'confirmation'),
                ('PROJECTION_REFERENCE', 'projection-strong-references.tsv', 'references')]:
            extract(log, tag, original, 'corrected-projection-' + panel + '-run' + str(run))


if __name__ == '__main__':
    main()
