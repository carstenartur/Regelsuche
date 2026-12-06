"""Paired field comparison on the same five purchased multi-particle trajectories."""
import argparse
import csv
import hashlib
from inspect import getsource
import json
import math
from pathlib import Path

import numpy as np

from probe_search import ProbeLaw, _rank_fields, discover_probes, evaluate, fields, settings

HISTORICAL = (2141, 9029, 47623, 73147, 38851, 62497)
FRESH = (43391, 88801)


def cloud_fields(positions, probes, exponent, length, radial_basis=fields):
    """Apply the visible cloud's regularized inverse covariance to the centroid term."""
    basis = radial_basis(positions, probes, exponent, length)
    background = positions[..., :-probes, :]
    center = background.mean(axis=-2, keepdims=True)
    centered = background - center
    covariance = np.swapaxes(centered, -2, -1) @ centered / background.shape[-2]
    scale = np.trace(covariance, axis1=-2, axis2=-1) / 2 + length ** 2
    metric = np.linalg.inv(covariance + length ** 2 * np.eye(2)) * scale[..., None, None]
    delta = center - positions
    direction = delta @ metric
    radius2 = np.sum(delta * direction, axis=-1)
    basis[..., 1] = direction * (radius2[..., None] + length ** 2) ** ((exponent - 1.) / 2.)
    return basis

class CloudProbeLaw(ProbeLaw):
    def acceleration(self, positions):
        return cloud_fields(positions, self.probes, self.exponent, self.length) @ self.coefficients

    def field_source(self):
        return super().field_source() + "\n" + getsource(cloud_fields) + "\nfields = cloud_fields\n"

    def explanation(self):
        return ("The research model uses the observed cloud's regularized inverse covariance "
                "to shape the centroid field. " + super().explanation())


def fit_cloud_field(tape):
    def prepare(positions, probes):
        return lambda exponent, length: cloud_fields(positions, probes, exponent, length)
    return _rank_fields(tape, prepare, CloudProbeLaw)


class FrozenResponses:
    """Both fitted laws are assessed on the same measurements in the same order."""
    def __init__(self, cases, responses):
        self.records = iter(zip(cases, responses, strict=True))

    def run(self, requests):
        request, = requests
        case, response = next(self.records)
        if request != case:
            raise ValueError('unmatched external trajectory')
        return [response]


def paid_data(entry):
    buys = entry['acquisitions']
    if (len(buys) != 5 or entry['budget'] != 5 or entry['noise'] != .002
            or entry.get('stop_nmse') is not None or len(entry['test']) != 4):
        raise ValueError('expected five actual noisy purchases and four independent tests')
    return [dict(request=b['request'], response=b['response']) for b in buys]


def paired(record, load_truth):
    tape = paid_data(record)
    digest = hashlib.sha256(json.dumps(tape,sort_keys=True,separators=(',',':'),allow_nan=False).encode()).hexdigest()
    baseline = discover_probes(tape)[0]
    candidate = fit_cloud_field(tape)[0]
    # External measurements are queried only after both functions have been frozen.
    sources = [m.source() for m in (baseline, candidate)]
    cases = settings(np.random.default_rng(record['seed'] + 100_000), 4)
    responses = load_truth(cases)
    scored = [evaluate(FrozenResponses(cases, responses), source, cases) for source in sources]
    for old, replayed in zip(record['test'], scored[0], strict=True):
        if not math.isclose(old['centered_nmse'], replayed['centered_nmse'], rel_tol=1e-12, abs_tol=1e-12):
            raise ValueError('original external score failed to replay')
    return digest, baseline, candidate, scored


def run(paths, output):
    from scienceagent.worlds import get_world
    output.mkdir(parents=True,exist_ok=True)
    cases, models = [], []
    for seed in HISTORICAL + FRESH:
        for policy in ('active','uniform'):
            name = f'dark_matter-{seed}-{policy}.json'
            matches = [p for p in paths if (p/name).is_file()]
            if len(matches) != 1:
                raise ValueError(f'expected one paid tape for {name}')
            record = json.loads((matches[0]/name).read_text())
            if (record['world'],record['seed'],record['policy']) != ('dark_matter',seed,policy):
                raise ValueError('incorrect tape identity')
            executor = get_world(record['world'],engine='nbody',noise_std=.002,noise_seed=seed)['executor']
            with executor.noise_disabled():
                digest, base, alt, scores = paired(record, executor.run)
            group = 'fresh' if seed in FRESH else 'historical'
            models.append((group, seed, policy, len(record['acquisitions']),digest,
                           base.exponent,base.length,*base.coefficients,alt.exponent,alt.length,*alt.coefficients))
            for i,(old,new) in enumerate(zip(*scores,strict=True),1):
                cases.append((group,seed,policy,i,old['centered_nmse'],new['centered_nmse']))
    for name,header,rows in [
            ('trajectories',('group','seed','policy','test','baseline_nmse','cloud_nmse'),cases),
            ('fits',('group','seed','policy','purchases','paid_sha256','base_exponent','base_length','base_visible','base_center',
                     'cloud_exponent','cloud_length','cloud_visible','cloud_center'),models)]:
        with (output/(name+'.tsv')).open('w', newline='') as stream:
            writer = csv.writer(stream, delimiter='\t', lineterminator='\n')
            writer.writerow(header)
            writer.writerows(rows)


if __name__ == '__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--tapes',type=Path,nargs='+',required=True)
    parser.add_argument('--output',type=Path, required=True)
    args=parser.parse_args()
    run(args.tapes,args.output)
