#!/usr/bin/env python3
"""Post-hoc, read-only cause inventory for all 33 retained extreme cases.

Only existing trees, inputs, selections and native predictions are read. The Java
helper evaluates archived portable trees; it does not fit or select any model.
Opaque predictors remain opaque. Outputs are separate from the frozen study.
"""
import csv
import gzip
import hashlib
import json
import math
from pathlib import Path
import struct
import subprocess
import sys
from collections import Counter
from datetime import datetime, timezone

HERE = Path(__file__).resolve().parent
STUDY = Path('/workspace/scratch/0aa1e7fd75ea/stability-study/run-20261212')
ORIGINAL = Path('/workspace/scratch/f3ac6639f586/erbench-confirmation-run-20261212')
STUDY_SOURCE = Path('/home/agent/regelsuche-work-20261212/stability/docs/research/translated-stability/study.py')
inputs = {}


def sha(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


def read(path, gz=False):
    path = Path(path)
    inputs[str(path)] = sha(path)
    with (gzip.open(path, 'rt') if gz else path.open()) as f:
        return json.load(f)


def matrix(path):
    path = Path(path)
    inputs[str(path)] = sha(path)
    raw = path.read_bytes()
    n, d = struct.unpack_from('>ii', raw)
    assert len(raw) == 8 + n * (d+1) * 8
    rows = list(struct.iter_unpack('>' + 'd'*(d+1), raw[8:]))
    return [list(row[:-1]) for row in rows], [row[-1] for row in rows]


def write(path, value):
    Path(path).write_text(json.dumps(value, indent=2, allow_nan=False) + '\n')


def number(value):
    return value if math.isfinite(value) else str(value)


def span(values):
    ordered_values = [v for v in values if not math.isnan(v)]
    return [number(min(ordered_values)), number(max(ordered_values))] if ordered_values else None


def bit(value):
    return struct.pack('>d', value).hex()


def decode(value):
    return struct.unpack('>d', bytes.fromhex(value))[0]


def main():
    freeze = read(STUDY/'freeze.json')
    assert sha(STUDY_SOURCE) == freeze['source_hashes']['study.py']
    inputs[str(STUDY_SOURCE)] = sha(STUDY_SOURCE)
    panel = {r['id']: r for r in read(STUDY/'panel.json')}
    assert sha(STUDY/'panel.json') == freeze['panel_sha256']
    inputs[str(STUDY/'scores.tsv')] = sha(STUDY/'scores.tsv')
    rows = [r for r in csv.DictReader((STUDY/'scores.tsv').open(), delimiter='\t')
            if r['arm'] == 'underflow-stable' and r['stratum'] == 'development' and r['extreme'] == '1']
    assert len(rows) == 33 and len({r['id'] for r in rows}) == 33
    assert sum(int(r['nonfinite']) for r in rows) == 15
    original_complete_sha = sha(ORIGINAL/'complete.json')
    read(ORIGINAL/'complete.json')
    requests, data = [], {}
    for r in rows:
        cid = r['id']; p = panel[cid]
        folder = STUDY/'runs/underflow-stable'/cid
        status = read(folder/'status.json')
        selection = read(folder/'selection.json')
        assert status['status'] == 'ok' and sha(folder/'selection.json') == status['selection_sha256']
        assert selection['training_sha256'] == p['hashes']['training']
        chosen = selection['selected']; old = p['original_selected']
        assert chosen['expression'] == old['expression'] == r['expression']
        assert chosen['training_prediction_sha256'] == old['train_prediction_sha256']
        source_portfolio = ORIGINAL/'translated/portfolio'/(cid+'.tsv.gz')
        inputs[str(source_portfolio)] = sha(source_portfolio)
        with gzip.open(source_portfolio, 'rt') as f:
            original_selected = [x for x in csv.DictReader(f, delimiter='\t') if x['selected'] == '1']
        assert original_selected == [old]
        for key in ('training', 'external', 'probes'):
            assert sha(p[key]) == p['hashes'][key]
            inputs[p[key]] = sha(p[key])
        train_x, train_y = matrix(p['training']); x, y = matrix(p['external'])
        predictions = read(folder/'predictions.json.gz', gz=True)
        selected = [z for z in predictions if z['selected']]
        assert len(selected) == 1 and selected[0]['expression'] == chosen['expression']
        values = list(map(float, selected[0]['values']))
        assert len(values) == len(y) == int(r['external_rows'])
        nonfinite = [i for i, v in enumerate(values) if not math.isfinite(v)]
        assert len(nonfinite) == int(r['nonfinite_points'])
        ordered = sorted(train_y)
        median = ordered[(len(ordered)-1)//2]*.5 + ordered[len(ordered)//2]*.5
        raw_scale = max(abs(v-median) for v in train_y)
        scale = max(1e-12, raw_scale)
        assert math.isfinite(scale)
        finite_errors = [(abs(a-b), i) for i, (a, b) in enumerate(zip(values, y)) if math.isfinite(a)]
        absolute_rmse = math.hypot(*(a-b for a, b in zip(values,y))) / math.sqrt(len(y)) if not nonfinite else math.inf
        recomputed = absolute_rmse / scale
        assert math.isclose(recomputed, float(r['scaled_rmse']), rel_tol=5e-14)
        worst = max(finite_errors)[1] if finite_errors else None
        witness_index = nonfinite[0] if nonfinite else worst
        result = {
            'id': cid, 'task': r['task'], 'seed': int(r['seed']), 'family': r['family'],
            'expression': r['expression'], 'native_status': old['native_status'],
            'external_rows': len(y), 'nonfinite_points': len(nonfinite),
            'nonfinite_kinds': dict(Counter(number(values[i]) for i in nonfinite)),
            'nonfinite_indices': nonfinite, 'scaled_rmse': r['scaled_rmse'],
            'absolute_rmse': number(absolute_rmse), 'training_scale': scale,
            'training_scale_floor_applies': raw_scale <= 1e-12,
            'training_y_range': span(train_y), 'external_y_range': span(y),
            'native_finite_prediction_range': span([v for v in values if math.isfinite(v)]),
            'max_absolute_finite_error': max(finite_errors)[0] if finite_errors else None,
            'training_x_ranges': [span(list(a)) for a in zip(*train_x)],
            'external_x_ranges': [span(list(a)) for a in zip(*x)],
            'expression_matches_original': True, 'training_fingerprint_matches_original': True,
            'selection_receipt_hash_matches': True,
            'interior_nmse': chosen['interior_nmse'], 'edge_nmse': chosen['edge_nmse'],
            'witness': {'row_zero_based': witness_index, 'x': x[witness_index], 'target': y[witness_index],
                        'native_prediction': number(values[witness_index])},
            'worst_finite_witness': None if worst is None else {'row_zero_based': worst, 'x': x[worst],
                        'target': y[worst], 'native_prediction': number(values[worst])},
        }
        if old['native_status'] == 'portable':
            requests.append({'id': cid, 'tree': json.loads(old['tree']), 'external': p['external']})
        else:
            assert not old['tree']
            result['cause_class'] = 'nonfinite_opaque_unresolved' if nonfinite else 'finite_opaque_extrapolation'
            result['cause_limit'] = 'Native output observed; no archived executable AST. Printed syntax is not evidence of the native failing operation.'
        data[cid] = (result, values, x)

    write(HERE/'portable-requests.json', requests)
    command = [freeze['java'], '-Xmx256m', '--class-path', freeze['classpaths']['underflow'],
               str(HERE/'ResidualAstTrace.java'), str(HERE/'portable-requests.json'), str(HERE/'portable-traces.json')]
    subprocess.run(command, check=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True, timeout=60)
    traces = json.loads((HERE/'portable-traces.json').read_text())
    assert len(traces) == len(requests) == 14
    for trace in traces:
        result, values, x = data[trace['id']]
        nodes = {n['path']: {**n, 'values': list(map(decode, n['bits']))} for n in trace['nodes']}
        replay = nodes['root']['values']
        exact = [i for i,(a,b) in enumerate(zip(values,replay))
                 if bit(a) != bit(b) and not (math.isnan(a) and math.isnan(b))]
        assert not exact, (trace['id'], exact)
        result['portable_replay_matches_all_native_values'] = True
        details = []
        for path, node in nodes.items():
            if not node['children']: continue
            child = [nodes[c]['values'] for c in node['children']]
            name = node['name']
            invalid = []
            if name == 'log': invalid = [i for i, a in enumerate(child[0]) if a <= 0]
            elif name == 'sqrt': invalid = [i for i, a in enumerate(child[0]) if a < 0]
            elif name == 'divide': invalid = [i for i, a in enumerate(child[1]) if a == 0]
            elif name == 'exp': invalid = [i for i, a in enumerate(child[0]) if math.isfinite(a) and not math.isfinite(node['values'][i])]
            elif name == 'power': invalid = [i for i, a in enumerate(node['values']) if not math.isfinite(a) and all(math.isfinite(v[i]) for v in child)]
            if name in ('log','sqrt','divide','exp','power'):
                stats = {'path': path, 'operation': name, 'operand_ranges': [span(v) for v in child],
                         'operand_nonfinite_counts': [sum(not math.isfinite(a) for a in v) for v in child],
                         'exceptional_operand_indices': invalid}
                if name == 'divide':
                    idx = min(range(len(child[1])), key=lambda i: abs(child[1][i]))
                    stats['smallest_absolute_denominator'] = {'row_zero_based': idx,
                          'denominator': number(child[1][idx]), 'quotient': number(node['values'][idx])}
                if invalid:
                    idx = invalid[0]
                    stats['witness'] = {'row_zero_based': idx, 'x': x[idx],
                        'operands': [number(v[idx]) for v in child], 'result': number(node['values'][idx])}
                details.append(stats)
        result['portable_sensitive_operations'] = details
        variables = [n for n in nodes.values() if n['name'].startswith('x') and not n['children']]
        if result['nonfinite_points']:
            bad_log = [d for d in details if d['operation'] == 'log' and d['exceptional_operand_indices'] == result['nonfinite_indices']]
            assert len(bad_log) == 1
            result['cause_class'] = 'nonfinite_log_domain_boundary_verified'
            result['cause_evidence'] = 'Archived log node has zero input at every nonfinite native row; full Java AST replay matches all native values.'
        elif not variables:
            result['cause_class'] = 'finite_constant_extrapolation_verified'
        elif result['family'] == 'short_decimal_projected_coordinate':
            result['cause_class'] = 'finite_affine_extrapolation_verified'
        else:
            result['cause_class'] = 'finite_nonlinear_extrapolation_verified'

    result_rows = [data[r['id']][0] for r in rows]
    assert all(sha(p) == h for p,h in inputs.items())
    assert sha(ORIGINAL/'complete.json') == original_complete_sha
    counts = dict(Counter(r['cause_class'] for r in result_rows))
    summary = {'schema': 'translated-stability-residual-causes-v1',
        'created_at': datetime.now(timezone.utc).isoformat(),
        'scope': 'Post-hoc exhaustive diagnostic of the 33 extreme underflow-stable development cases; no fits or reselection.',
        'study_freeze_sha256': sha(STUDY/'freeze.json'), 'study_scores_sha256': sha(STUDY/'scores.tsv'),
        'original_complete_sha256': original_complete_sha, 'case_count': len(rows),
        'nonfinite_cases': 15, 'finite_extreme_cases': 18,
        'counts': counts, 'all_33_selections_and_training_fingerprints_match_original': True,
        'portable_replayed_cases': len(traces), 'portable_replay_all_native_values_match': True,
        'portable_replayed_points': sum(r['external_rows'] for r in result_rows if r['native_status'] == 'portable'),
        'native_nonfinite_points': sum(r['nonfinite_points'] for r in result_rows),
        'portable_denominator_zero_points': sum(len(op['exceptional_operand_indices']) for r in result_rows
                                               for op in r.get('portable_sensitive_operations', []) if op['operation'] == 'divide'),
        'finite_extreme_training_scale_floor_cases': sum(r['training_scale_floor_applies'] and not r['nonfinite_points'] for r in result_rows),
        'opaque_nonfinite_causes_unresolved': 14,
        'input_hashes': inputs, 'source_hashes': {p.name: sha(p) for p in (Path(__file__), HERE/'ResidualAstTrace.java')},
        'cases': result_rows}
    write(HERE/'residual-causes.json', summary)
    fields = ['id','task','seed','family','native_status','cause_class','nonfinite_points','external_rows',
              'scaled_rmse','absolute_rmse','training_scale','training_scale_floor_applies',
              'interior_nmse','edge_nmse','max_absolute_finite_error','expression']
    with (HERE/'residual-causes.tsv').open('w', newline='') as f:
        w = csv.DictWriter(f, fieldnames=fields, delimiter='\t', extrasaction='ignore'); w.writeheader(); w.writerows(result_rows)
    print(json.dumps({k:v for k,v in summary.items() if k not in ('cases','input_hashes')},indent=2))


if __name__ == '__main__':
    main()
