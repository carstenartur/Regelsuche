#!/usr/bin/env python3
"""Read-only full integrity and native/export check after the separate diagnostic.

This program neither fits nor launches a symbolic worker. Its output is outside
both sealed experiments. It cannot change qualification or authorize an entry.
"""
import csv
import io
import json
import math
from pathlib import Path
import struct
import sys
from collections import Counter
from datetime import datetime, timezone

CODE = Path('/home/agent/regelsuche-work-20261212/symbolic/scripts/erbench')
sys.path.insert(0, str(CODE))
import confirmation as c
import confirmation_audit as audit
import diagnose_symbolic_guard as diagnostic
import numpy as np
from external import matrix

OUTPUT = Path('/workspace/scratch/0aa1e7fd75ea/symbolic-guard-diagnostic-run-20261212')
BEFORE = Path('/workspace/scratch/0aa1e7fd75ea/symbolic-guard-verification/diagnostic-preexecution')
HERE = Path(__file__).resolve().parent
UNKNOWN = c.isolated.UNKNOWN


def finite(value):
    if isinstance(value, dict): return {k: finite(v) for k,v in value.items()}
    if isinstance(value, list): return [finite(v) for v in value]
    return str(value) if isinstance(value, float) and not math.isfinite(value) else value


def vector(path, count, kind):
    raw = Path(path).read_bytes()
    width = 8 if kind == 'real' else 16
    assert kind in ('real', 'complex')
    assert len(raw) == 4 + width*count and struct.unpack('>i', raw[:4])[0] == count
    return np.frombuffer(raw[4:], dtype='>f8' if kind == 'real' else '>c16').copy()


def strict(values, targets, kind):
    with np.errstate(all='ignore'):
        return int(kind == 'real' and np.isfinite(values).all()
                   and np.all(np.abs(values-targets) <= 1e-8 + 1e-6*np.abs(targets)))


def table(path, rows):
    with Path(path).open('x', newline='') as f:
        w = csv.DictWriter(f, fieldnames=list(rows[0]), delimiter='\t')
        w.writeheader(); w.writerows(rows)


def encoded_table(rows):
    stream = io.StringIO(newline='')
    w = csv.DictWriter(stream, fieldnames=list(rows[0]), delimiter='\t', lineterminator='\n')
    w.writeheader(); w.writerows(rows)
    return stream.getvalue().encode()


def main():
    assert sys.dont_write_bytecode, 'use python3 -B'
    if not (OUTPUT/'complete.json').exists():
        raise ValueError('diagnostic is not complete; no postcheck results were written')
    before = json.loads((BEFORE/'before-start.json').read_text())
    assert before['no_jobs_started'] is True
    assert c.sha(OUTPUT/'plan.json') == before['plan_sha256'] == c.sha(BEFORE/'plan.json')
    sealed = audit.verify_final(OUTPUT)
    assert sealed['qualification'] == 'DIAGNOSTIC_ONLY'
    design, originals = diagnostic.verify_plan(OUTPUT)
    binding = design['binding']; original = Path(binding['original'])
    original_seal = audit.verify_final(original)
    original_summary = c.read_json(original/'summary.json')
    assert original_seal['qualification'] == original_summary['qualification'] == 'NOT_QUALIFIED'
    assert c.sha(original/'complete.json') == before['original_complete_sha256']
    assert c.sha(original/'summary.json') == before['original_summary_sha256']
    jobs = design['jobs']; associations = design['associations']
    assert len(jobs) == 1181 and len(associations) == 1536
    assert len({(a['arm'], a['id']) for a in associations}) == 1536
    assert set(a['job'] for a in associations) == set(jobs)
    expected = {key+'.json' for key in jobs}
    for phase in ('started', 'completed'):
        actual = {p.name for p in (OUTPUT/'receipts'/diagnostic.PHASE/phase).glob('*.json')}
        assert actual == expected, f'{phase} coverage mismatch'
    native = {(r['solver'],r['id']): r for r in c.isolated.table(original/'native-results.tsv')}
    assert len(native) == 1536 and set(native) == {(a['arm'],a['id']) for a in associations}
    results, vectors, job_rows = {}, {}, []
    for key, request in jobs.items():
        state, result = c.existing_attempt(OUTPUT, diagnostic.PHASE, key, request)
        assert state == 'complete'
        symbolic, exported = result['symbolic'], result['export']
        c.isolated.validate_result(symbolic)
        assert exported == audit.export_component(request)
        if symbolic['export_extrapolation'] != UNKNOWN:
            assert exported is not None, f'known scorer decision without export component: {key}'
        score_agreement = UNKNOWN
        recomputed = UNKNOWN
        if exported is not None:
            path = Path(request['export_directory'])/'prediction.bin'
            values = vector(path, exported['count'], exported['kind'])
            ext = request['matrices']['external']
            assert c.sha(ext['path']) == ext['sha256']
            _, targets = matrix(Path(ext['path']))
            assert len(targets) == exported['count']
            recomputed = strict(values, targets, exported['kind'])
            assert recomputed == exported['numerical'], f'export strict decision changed: {key}'
            if symbolic['export_extrapolation'] != UNKNOWN:
                score_agreement = int(symbolic['export_extrapolation'] == exported['numerical'])
                assert score_agreement == 1, f'scorer/export decision mismatch: {key}'
            vectors[key] = values
        old = originals[key]
        row = {'job': key, 'eligible': int(request['eligible']),
            'original_status': old['symbolic']['status'], 'diagnostic_status': symbolic['status'],
            'original_signal': old['symbolic'].get('signal'), 'diagnostic_signal': symbolic.get('signal'),
            'original_recovery': old['symbolic']['recovery'], 'diagnostic_recovery': symbolic['recovery'],
            'original_relation': old['symbolic']['relation'], 'diagnostic_relation': symbolic['relation'],
            'original_export': UNKNOWN if old['export'] is None else old['export']['numerical'],
            'diagnostic_export': UNKNOWN if exported is None else exported['numerical'],
            'export_strict_recomputed': recomputed, 'scorer_export_decisions_agree': score_agreement,
            'export_vector_bytes_equal': UNKNOWN if old['export'] is None or exported is None else int(old['export']['vector_sha256']==exported['vector_sha256']),
            'original_diagnostic': old['symbolic']['diagnostic'], 'diagnostic_diagnostic': symbolic['diagnostic']}
        results[key] = result
        job_rows.append(row)

    rows = []
    native_checked = 0
    for association in associations:
        arm, cid, key = association['arm'], association['id'], association['job']
        n = native[(arm,cid)]; component = results[key]['export']
        available = n['missing_prediction'] == '0' and n['native_status'] in (
            'portable', 'opaque_baseline_replay', 'historical_training_replay')
        if available:
            native_path = original/'native'/arm/(cid+'.selected.bin')
            nv = vector(native_path, int(n['external_rows']), 'real')
            ext = jobs[key]['matrices']['external']
            assert c.sha(ext['path']) == ext['sha256']
            _, targets = matrix(Path(ext['path']))
            assert len(nv) == len(targets)
            assert strict(nv,targets,'real') == int(n['numerical']), f'native strict decision changed: {arm}/{cid}'
            native_checked += 1
        row = {'arm':arm, 'id':cid, 'job':key, 'native_status':n['native_status'],
            'native_numerical': int(n['numerical']), 'native_missing':int(n['missing_prediction']),
            'export_kind':UNKNOWN if component is None else component['kind'],
            'export_numerical':UNKNOWN if component is None else component['numerical'],
            'comparable':int(component is not None and available), 'decision_disagreement':UNKNOWN,
            'finite_mask_disagreements':UNKNOWN, 'native_nonfinite_points':UNKNOWN,
            'export_nonfinite_points':UNKNOWN, 'vector_bytes_equal':UNKNOWN,
            'max_absolute_difference':UNKNOWN, 'finite_mask_disagreement_indices':''}
        if component is not None and available:
            row['decision_disagreement'] = int(component['numerical'] != int(n['numerical']))
            if component['kind'] == 'real':
                assert len(nv) == component['count']
                ev = vectors[key]
                nf, ef = np.isfinite(nv), np.isfinite(ev)
                shared = nf & ef
                differing = np.flatnonzero(nf != ef).tolist()
                with np.errstate(all='ignore'):
                    delta = float(np.max(np.abs(nv[shared].astype(np.longdouble)-ev[shared].astype(np.longdouble)))) if np.any(shared) else UNKNOWN
                row.update(finite_mask_disagreements=len(differing),native_nonfinite_points=int((~nf).sum()),
                    export_nonfinite_points=int((~ef).sum()),
                    vector_bytes_equal=int(native_path.read_bytes() == (Path(jobs[key]['export_directory'])/'prediction.bin').read_bytes()),
                    max_absolute_difference=delta,finite_mask_disagreement_indices=','.join(map(str,differing)))
        rows.append(row)

    assert native_checked == sum(n['missing_prediction'] == '0' and n['native_status'] in (
        'portable', 'opaque_baseline_replay', 'historical_training_replay') for n in native.values())
    driver_jobs = {}
    for r in job_rows:
        driver_jobs[r['job']] = {key:r[key] for key in ('job','original_status','diagnostic_status',
            'original_recovery','diagnostic_recovery','original_relation','diagnostic_relation',
            'original_signal','diagnostic_signal')}
        driver_jobs[r['job']].update(export_bytes_equal=r['export_vector_bytes_equal'],
            original_export=r['original_export'],diagnostic_export=r['diagnostic_export'])
    driver_associations = [{**a, **driver_jobs[a['job']]} for a in associations]
    assert (OUTPUT/'jobs.tsv').read_bytes() == encoded_table(list(driver_jobs.values()))
    assert (OUTPUT/'associations.tsv').read_bytes() == encoded_table(driver_associations)
    summary = c.read_json(OUTPUT/'summary.json')
    transitions = dict(sorted(Counter(r['original_status']+' -> '+r['diagnostic_status'] for r in job_rows).items()))
    expected_summary = {'schema':diagnostic.SCHEMA+'/summary','diagnostic_only':True,
        'original_qualification':'NOT_QUALIFIED','entry_authorized':False,
        'unique_jobs':1181,'associations':1536,'job_status_transitions':transitions,
        'export_byte_disagreement_jobs':[r['job'] for r in job_rows if r['export_vector_bytes_equal']==0],
        'export_comparison_unknown_jobs':[r['job'] for r in job_rows if r['export_vector_bytes_equal']==UNKNOWN],
        'arms':{}}
    for arm in sorted({a['arm'] for a in associations}):
        group = [driver_jobs[a['job']] for a in associations if a['arm']==arm]
        counts = {'rows':len(group)}
        for prefix in ('original','diagnostic'):
            counts[prefix+'_bounded_recovery'] = sum(r[prefix+'_recovery']==1 for r in group)
            counts[prefix+'_recovery_unknown'] = sum(r[prefix+'_recovery']==UNKNOWN for r in group)
            counts[prefix+'_identity'] = sum(r[prefix+'_relation']=='identity' for r in group)
            counts[prefix+'_identity_unknown'] = sum(r[prefix+'_relation']==UNKNOWN for r in group)
        expected_summary['arms'][arm] = counts
    assert summary == expected_summary, 'published summary differs from individual receipts'
    report = {'schema':'erbench-symbolic-guard-postcheck/v1','verified_at':datetime.now(timezone.utc).isoformat(),
        'diagnostic_only':True,'entry_authorized':False,'original_qualification':'NOT_QUALIFIED',
        'jobs':1181,'associations':1536,'unique_start_receipts':1181,'unique_completion_receipts':1181,
        'original_full_inventory_files':len(original_seal['files']),
        'diagnostic_full_inventory_files':len(sealed['files']),
        'full_inventories_source_bindings_and_request_hashes_verified':True,
        'plan_matches_separate_preexecution_copy':True,
        'all_available_exports_pass_independent_strict_recomputation':True,
        'all_available_native_vectors_pass_independent_strict_recomputation':True,
        'native_vectors_independently_recomputed':native_checked,
        'all_known_scorer_export_decisions_agree':True,
        'published_job_table_association_table_and_all_summary_fields_match_receipts':True,
        'jobs_with_export_component':len(vectors),
        'job_status_transitions':transitions,
        'job_recovery_transitions':dict(sorted(Counter(str(r['original_recovery'])+' -> '+str(r['diagnostic_recovery']) for r in job_rows).items())),
        'job_relation_transitions':dict(sorted(Counter(r['original_relation']+' -> '+r['diagnostic_relation'] for r in job_rows).items())),
        'diagnostic_unknown_statuses':dict(sorted(Counter(r['diagnostic_status'] for r in job_rows if UNKNOWN in (r['diagnostic_recovery'],r['diagnostic_relation'])).items())),
        'diagnostic_unknown_reasons':dict(sorted(Counter(r['diagnostic_diagnostic'] for r in job_rows if UNKNOWN in (r['diagnostic_recovery'],r['diagnostic_relation'])).items())),
        'diagnostic_signal_counts':dict(sorted(Counter(str(r['diagnostic_signal']) for r in job_rows).items())),
        'export_bytes_disagree_jobs':[r['job'] for r in job_rows if r['export_vector_bytes_equal']==0],
        'export_comparison_unknown_jobs':[r['job'] for r in job_rows if r['export_vector_bytes_equal']==UNKNOWN],
        'arms':{},'files':{},'diagnostic_binding':binding}
    for arm in sorted({r['arm'] for r in rows}):
        group = [r for r in rows if r['arm']==arm]
        report['arms'][arm] = {'associations':len(group),'comparable_decisions':sum(r['comparable'] for r in group),
            'native_numerical':sum(r['native_numerical'] for r in group),
            'diagnostic_export_numerical':sum(r['export_numerical']==1 for r in group),
            'export_unknown':sum(r['export_numerical']==UNKNOWN for r in group),
            'export_kinds':dict(Counter(r['export_kind'] for r in group)),
            'native_export_decision_disagreement_ids':[r['id'] for r in group if r['decision_disagreement']==1],
            'native_export_finite_mask_disagreement_ids':[r['id'] for r in group if r['finite_mask_disagreements'] not in (0,UNKNOWN)],
            'native_export_vector_bytes_equal_cases':sum(r['vector_bytes_equal']==1 for r in group)}
    # Verify both sealed directories once more after reading all vectors.
    assert audit.verify_final(OUTPUT) == sealed
    assert audit.verify_final(original) == original_seal
    c.isolated.verify_files(binding['code_files'])
    for path in (OUTPUT/'plan.json', OUTPUT/'complete.json', OUTPUT/'summary.json', original/'complete.json',
                 original/'summary.json', original/'native-results.tsv', BEFORE/'before-start.json', Path(__file__)):
        report['files'][str(path)] = c.sha(path)
    table(HERE/'job-postcheck.tsv', job_rows)
    table(HERE/'native-export-comparison.tsv', rows)
    for name in ('job-postcheck.tsv','native-export-comparison.tsv'):
        report['files'][str(HERE/name)] = c.sha(HERE/name)
    with (HERE/'postcheck.json').open('x') as f:
        json.dump(finite(report),f,indent=2,allow_nan=False); f.write('\n')
    print(json.dumps({k:v for k,v in report.items() if k not in ('files','diagnostic_binding','diagnostic_unknown_reasons','export_comparison_unknown_jobs')},indent=2))


if __name__ == '__main__':
    main()
