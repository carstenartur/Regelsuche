#!/usr/bin/env python3
"""Read retained bytes only. No project imports, model starts or original writes."""
import collections
import csv
import datetime
import gzip
import hashlib
import json
import math
from pathlib import Path
import struct
import sys
import time

import numpy as np

WORK = Path('/workspace/scratch/f3ac6639f586/erbench-confirmation-run-20261212')
OPERATIONS = WORK.parent / 'completion-current'
OUT = Path(__file__).resolve().parent
ARMS = ('submitted-joint', 'translated')


def canonical(value):
    return json.dumps(value, sort_keys=True, separators=(',', ':'), ensure_ascii=False,
                      allow_nan=False).encode('utf-8')


def digest(path):
    path = Path(path)
    assert path.is_file() and not path.is_symlink(), path
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def read(path):
    def unique(pairs):
        result = {}
        for key, value in pairs:
            assert key not in result, key
            result[key] = value
        return result
    return json.loads(Path(path).read_text(encoding='utf-8'), object_pairs_hook=unique)


def sealed(path):
    value = read(path)
    assert hashlib.sha256(canonical(value['payload'])).hexdigest() == value['sha256'], path
    return value['payload']


def table(path):
    with Path(path).open(encoding='utf-8', newline='') as stream:
        return list(csv.DictReader(stream, delimiter='\t'))


def matrix_target(path):
    data = Path(path).read_bytes()
    n, d = struct.unpack('>ii', data[:8])
    assert n > 0 and d > 0 and len(data) == 8 + n * (d + 1) * 8
    return np.frombuffer(data[8:], dtype='>f8').reshape(n, d + 1)[:, -1].astype(float)


def vector(path):
    data = Path(path).read_bytes()
    n, = struct.unpack('>i', data[:4])
    assert n >= 0 and len(data) == 4 + n * 8
    return np.frombuffer(data[4:], dtype='>f8').astype(float)


def evaluate(prediction, target, train):
    assert prediction.shape == target.shape
    invalid = int(np.count_nonzero(~np.isfinite(prediction)))
    hit = int(invalid == 0 and np.all(np.abs(prediction - target) <= 1e-8 + 1e-6 * np.abs(target)))
    error = math.inf
    if not invalid:
        wide_train = train.astype(np.longdouble)
        scale = max(np.longdouble('1e-12'), np.max(np.abs(wide_train - np.median(wide_train))))
        residuals = (prediction.astype(np.longdouble) - target.astype(np.longdouble)) / scale
        error = float(np.sqrt(np.mean(residuals * residuals)))
    if math.isnan(error):
        error = math.inf
    return hit, invalid, error


def printable(value):
    if isinstance(value, float) and not math.isfinite(value):
        return 'Infinity' if value > 0 else '-Infinity' if value < 0 else 'NaN'
    if isinstance(value, dict):
        return {key: printable(item) for key, item in value.items()}
    if isinstance(value, (tuple, list)):
        return [printable(item) for item in value]
    return value


def emit(name, value):
    (OUT / name).write_bytes(json.dumps(printable(value), ensure_ascii=False, sort_keys=True, indent=2).encode() + b'\n')


def main():
    started = time.monotonic()
    print('Hashing the original final seal and complete inventory', flush=True)
    inventory = {str(p.relative_to(WORK)): p for p in WORK.rglob('*') if p.is_file()}
    original_stats = {name: (p.stat().st_size, p.stat().st_mtime_ns) for name, p in inventory.items()}
    hashes = {name: digest(p) for name, p in inventory.items()}
    complete = sealed(WORK / 'complete.json')
    expected_names = {name for name in inventory if name != 'complete.json'
                      and Path(name).name != '.execution.lock'
                      and 'unpublished-atomic-artifacts' not in Path(name).parts}
    assert set(complete['files']) == expected_names
    assert all(hashes[name] == sha for name, sha in complete['files'].items())
    assert complete['qualification'] == 'NOT_QUALIFIED' and not complete['entry_authorized']
    summary = read(WORK / 'summary.json')
    assert summary['qualification'] == 'NOT_QUALIFIED' and not summary['entry_authorized']
    for path in WORK.glob('*.complete.json'):
        receipt = sealed(path)
        assert all(hashes[name] == sha for name, sha in receipt['files'].items()), path

    phases = {}
    results = {}
    for phase in ('generation', 'fit', 'native', 'symbolic', 'replacements'):
        starts = {p.stem: p for p in (WORK / 'receipts' / phase / 'started').glob('*.json')}
        ends = {p.stem: p for p in (WORK / 'receipts' / phase / 'completed').glob('*.json')}
        assert starts.keys() == ends.keys(), phase
        results[phase] = {}
        statuses = collections.Counter()
        for key in sorted(starts):
            start = sealed(starts[key])
            end = sealed(ends[key])
            assert end['request_sha256'] == hashlib.sha256(canonical(start['request'])).hexdigest()
            assert all(hashes[name] == sha for name, sha in end['files'].items())
            result = end['result']
            results[phase][key] = result
            statuses[result.get('symbolic', result).get('status', 'UNSPECIFIED')] += 1
        phases[phase] = {'started': len(starts), 'completed': len(ends), 'status_counts': dict(statuses)}
    assert [phases[p]['completed'] for p in ('generation','fit','native','symbolic','replacements')] == [768,1536,1536,1181,768]

    print('Independently recomputing retained numerical vectors and paired summaries', flush=True)
    numeric = table(WORK / 'native-results.tsv')
    symbolic = table(WORK / 'symbolic-results.tsv')
    by_arm = {arm: {r['id']: r for r in numeric if r['solver'] == arm} for arm in ARMS}
    assert len(numeric) == len(symbolic) == 1536
    assert all(len(group) == 768 for group in by_arm.values())
    assert by_arm[ARMS[0]].keys() == by_arm[ARMS[1]].keys()
    cases = sorted(by_arm[ARMS[0]])
    targets = {key: matrix_target(WORK / 'panel/scoring' / (key + '.bin')) for key in cases}
    trains = {key: matrix_target(WORK / 'panel/train' / (key + '.bin')) for key in cases}
    aggregate = {}
    ranked_counts = {}
    for arm, group in by_arm.items():
        fits = {r['id']: r for r in table(WORK / (arm + '.tsv'))}
        assert set(fits) == set(cases)
        total_ranked = 0
        for key, row in group.items():
            values = vector(WORK / 'native' / arm / (key + '.selected.bin'))
            hit, invalid, error = evaluate(values, targets[key], trains[key])
            assert hit == int(row['numerical']) and invalid == int(row['observed_nonfinite_points'])
            assert error == float(row['scaled_rmse']), (arm,key,error,row['scaled_rmse'])
            assert int(row['extreme']) == int(not math.isfinite(error) or error > 1e6)
            assert row['missing_prediction'] == '0'
            assert row['expression'] == fits[key]['expression']
            assert row['train_sha256'] == fits[key]['train_sha256'] == digest(WORK / 'panel/train' / (key + '.bin'))
            assert row['fit_status'] == fits[key]['status'] == 'ok'
            fit_result = results['fit'][arm + '--' + key]
            assert fit_result['expression'] == fits[key]['expression']
            native = table(WORK / 'native' / arm / (key + '.tsv'))
            assert len(native) == int(row['ranked'])
            assert [int(r['rank']) for r in native] == list(range(1, len(native) + 1))
            passing = sum(r['status'] == 'ok' and r['strict'] == '1' for r in native)
            assert passing == int(row['passing_candidates'])
            assert int(bool(passing)) == int(row['availability'])
            total_ranked += len(native)
        ranked_counts[arm] = total_ranked
        fields = ('numerical','nonfinite','observed_nonfinite','observed_nonfinite_points',
                  'missing_prediction','extreme','availability','rmse_overflow_with_finite_predictions')
        result = {k: sum(int(r[k]) for r in group.values()) for k in fields}
        result.update(process_failures=sum(r['fit_status'] in ('error','timeout') for r in group.values()),
                      native_process_failures=sum(r['native_process_status'] in ('error','timeout') for r in group.values()),
                      any_process_failures=sum(r['fit_status'] in ('error','timeout') or r['native_process_status'] in ('error','timeout') for r in group.values()),
                      generation_failures=sum(r['generation_status'] != 'ok' for r in group.values()))
        errors = sorted(float(r['scaled_rmse']) for r in group.values())
        result['errors'] = {name: errors[math.ceil(p * len(errors)) - 1] for name,p in [('median',.5),('p95',.95),('p99',.99),('max',1)]}
        assert printable(result) == summary['arms'][arm]
        aggregate[arm] = result
    before, after = (by_arm[a] for a in ARMS)
    gains = [k for k in cases if int(after[k]['numerical']) > int(before[k]['numerical'])]
    losses = [k for k in cases if int(after[k]['numerical']) < int(before[k]['numerical'])]
    introduced = [k for k in cases if after[k]['extreme'] == '1' and before[k]['extreme'] == '0']
    assert set(gains) == set(summary['comparison']['gained_ids'])
    assert set(losses) == set(summary['comparison']['lost_ids'])
    assert set(introduced) == set(summary['comparison']['introduced_extreme_ids'])
    families = sorted({r['family'] for r in before.values()})
    assert len(families) == 256
    differences = []
    for family in families:
        group = [k for k in cases if before[k]['family'] == family]
        assert len(group) == 3 and {int(before[k]['seed']) for k in group} == {2026121201,2026121202,2026121203}
        assert all(after[k]['family'] == family for k in group)
        differences.append(sum(int(after[k]['numerical']) - int(before[k]['numerical']) for k in group) / 3)
    rng = np.random.default_rng(2026121299)
    sampled = rng.choice(np.asarray(differences), size=(20000,256), replace=True).mean(axis=1)
    interval = [float(v) for v in np.quantile(sampled,[.025,.975])]
    assert interval == summary['comparison']['cluster_ci95']
    assert (len(gains) - len(losses))/768 == summary['comparison']['absolute_gain']

    print('Checking original symbolic decisions and export vectors without symbolic recomputation', flush=True)
    design = read(WORK / 'symbolic-plan.json')
    assert len(design['jobs']) == 1181 and len(design['associations']) == 1536
    associations = {(r['arm'],r['id']): r['job'] for r in design['associations']}
    assert len(associations) == 1536
    for row in symbolic:
        arm, key, job = row['solver'], row['id'], row['job']
        assert associations[(arm,key)] == job
        result = results['symbolic'][job]
        recorded, export = result['symbolic'], result['export']
        assert all(str(recorded[k]) == row[k] for k in ('status','recovery','relation'))
        assert row['raw_expression'] == by_arm[arm][key]['expression']
        export_seal = sealed(WORK / 'exports' / job / 'complete.json')
        assert export_seal == export and export['kind'] == row['export_kind'] == 'real'
        exported = vector(WORK / 'exports' / job / 'prediction.bin')
        native = vector(WORK / 'native' / arm / (key + '.selected.bin'))
        hit, _, _ = evaluate(exported,targets[key],trains[key])
        assert hit == int(row['export_numerical']) == export['numerical']
        assert digest(WORK / 'exports' / job / 'prediction.bin') == export['vector_sha256']
        assert int(row['decision_disagreement']) == int(hit != int(row['native_numerical']))
        assert int(row['finite_mask_disagreements']) == int(np.sum(np.isfinite(native) != np.isfinite(exported)))
    symbolic_totals = {}
    for arm in ARMS:
        group = [r for r in symbolic if r['solver'] == arm]
        result = {'rows': len(group),
                  'official_recovery': sum(r['recovery']=='1' for r in group),
                  'identity': sum(r['relation']=='identity' for r in group),
                  'recovery_unknown': sum(r['recovery']=='UNKNOWN' for r in group),
                  'identity_unknown': sum(r['relation']=='UNKNOWN' for r in group),
                  'export_numerical': sum(r['export_numerical']=='1' for r in group),
                  'export_unknown': sum(r['export_numerical']=='UNKNOWN' for r in group),
                  'comparable': sum(int(r['comparable']) for r in group),
                  'decision_disagreement_ids': [r['id'] for r in group if r['decision_disagreement']=='1'],
                  'finite_mask_disagreement_ids': [r['id'] for r in group if r['finite_mask_disagreements'] not in ('0','UNKNOWN')]}
        assert all(result[k] == summary['symbolic'][arm][k] for k in result)
        result['status_counts'] = dict(collections.Counter(r['status'] for r in group))
        result['signal_counts'] = dict(collections.Counter(r['signal'] or 'none' for r in group))
        result['recovery_status_counts'] = dict(collections.Counter(r['recovery'] for r in group))
        result['identity_status_counts'] = dict(collections.Counter(r['relation'] for r in group))
        symbolic_totals[arm] = result
    replacements = read(WORK / 'target-replacements.json')
    assert len(replacements) == 768 and len({r['id'] for r in replacements}) == 768
    for row in replacements:
        assert all(row[k] == v for k,v in results['replacements'][row['job']].items())
    assert all(r['status']=='ok' for r in replacements)
    assert all(r['counts'][side]['source_nonfinite_points']==0 for r in replacements for side in ('training','external'))
    candidate = [r for r in symbolic if r['solver']=='translated' and r['symbolic_applicable']=='1']
    gates = {'native_complete': all(r['native_missing']=='0' for r in candidate),
             'symbolic_complete': all(r['recovery']!='UNKNOWN' and r['relation']!='UNKNOWN' and r['export_numerical']!='UNKNOWN' for r in candidate),
             'export_decisions_agree': all(r['comparable']=='1' and r['decision_disagreement']=='0' for r in candidate),
             'export_real_and_finite_masks_agree': all(r['export_kind']=='real' and r['finite_mask_disagreements']=='0' for r in candidate),
             'target_replacement_audit_complete': True}
    assert gates == summary['additional_gates']
    assert not summary['comparison']['numerical_gates_pass'] and summary['comparison']['risk_gates']['p99']=='inconclusive'

    print('Verifying frozen source/runtime binding and that original data were not changed', flush=True)
    run = sealed(WORK / 'run.json')
    runtime_path = Path(run['runtime_freeze'])
    assert digest(runtime_path) == run['runtime_sha256']
    runtime = sealed(runtime_path)
    runtime_problems = []
    for name, sha in runtime['files'].items():
        try:
            actual = digest(name)
        except (OSError,AssertionError):
            runtime_problems.append({'path':name,'problem':'missing_or_not_regular'})
        else:
            if actual != sha:
                runtime_problems.append({'path':name,'problem':'hash_mismatch','expected':sha,'actual':actual})
    assert all((p.stat().st_size,p.stat().st_mtime_ns)==original_stats[name] for name,p in inventory.items())
    assert {str(p.relative_to(WORK)) for p in WORK.rglob('*') if p.is_file()} == set(inventory)
    review = {'schema':'erbench-independent-final-completion-review/v1',
              'reviewed_at_utc':datetime.datetime.now(datetime.timezone.utc).isoformat(),
              'status':'ORIGINAL_RESULTS_VERIFIED_NOT_QUALIFIED', 'qualification':'NOT_QUALIFIED',
              'entry_authorized':False, 'fits_or_symbolic_trials_started':0,
              'original_files_written':0, 'original_file_sizes_and_mtimes_unchanged':True,
              'work':str(WORK), 'final_seal_sha256':hashes['complete.json'],
              'summary_sha256':hashes['summary.json'], 'sealed_file_count':len(complete['files']),
              'original_file_count':len(inventory), 'original_bytes':sum(v[0] for v in original_stats.values()),
              'all_final_and_phase_hashes_verified':True, 'all_attempt_envelopes_and_bindings_verified':True,
              'phase_counts':phases, 'native_rows_independently_recomputed':1536,
              'export_rows_independently_recomputed':1536, 'native_candidate_rows_checked':ranked_counts,
              'numerical':aggregate, 'gains':len(gains),'losses':len(losses),'introduced_extreme_ids':introduced,
              'bootstrap':{'replicates':20000,'seed':2026121299,'cluster_unit':'family with all three draws','ci95':interval},
              'symbolic':symbolic_totals, 'additional_gates':gates,
              'source_runtime_sha256':run['runtime_sha256'], 'runtime_files_checked':len(runtime['files']),
              'runtime_file_problems':runtime_problems,'runtime_repositories':runtime['repositories'],
              'numpy_version':np.__version__, 'elapsed_seconds':time.monotonic()-started,
              'limitations':['Read-only reconstruction of retained decisions; no symbolic judgments recomputed.',
                            'Original failed/UNKNOWN first attempts are retained without replacement.',
                            'Native gain does not remove infinite p99, symbolic UNKNOWN or export disagreements.',
                            'Signal-inheritance diagnosis does not establish a cause for each individual worker exit.']}
    emit('completion-review.json',review)
    emit('original-file-inventory.json',{'schema':'erbench-original-final-inventory/v1','files':[
        {'path':name,'bytes':original_stats[name][0],'sha256':hashes[name]} for name in sorted(inventory)]})
    for name in ('summary.json','complete.json','native-results.tsv','symbolic-results.tsv','availability.tsv','target-replacements.json'):
        data=(WORK/name).read_bytes()
        if name=='summary.json':
            (OUT/'summary.json').write_bytes(data)
        else:
            (OUT/(name+'.gz')).write_bytes(gzip.compress(data,compresslevel=9,mtime=0))
    print(json.dumps({k:review[k] for k in ('status','sealed_file_count','original_file_count','original_bytes','phase_counts','gains','losses','runtime_files_checked','runtime_file_problems','elapsed_seconds')},ensure_ascii=False),flush=True)


if __name__ == '__main__':
    main()
