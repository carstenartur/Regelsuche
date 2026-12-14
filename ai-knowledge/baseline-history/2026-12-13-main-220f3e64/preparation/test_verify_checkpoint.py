"""NEW bounded controls, not recovered historical tests or CI qualification.

Synthetic metadata/receipts are test fixtures only. The real fe1 archive control
checks archive/source integrity as an isolated component, not Maven acceptance.
"""
import copy
import json
from pathlib import Path
import tempfile
import unittest
import zipfile
from unittest.mock import patch

import verify_checkpoint as v

REPO = Path('/workspace/scratch/c44db88610aa/Regelsuche-audit')
RECOVERED = v.RECOVERY.parent
RULES = v.read_json(v.ROOT / 'prepared-rules.json')


def encoded(value):
    return (json.dumps(value, allow_nan=True) + '\n').encode()


def native_fixture():
    # Original fe1 check/complexity bytes. The missing old index, Maven receipt and paths are synthetic fixtures.
    base = RECOVERED / 'acceptedFe1-artifact/files/build/ai-knowledge'
    data = {RULES['nativeDirectory'] + n: (base / n).read_bytes() for n in ('complexity.json', 'check.json')}
    c = v.parse_json(data[RULES['nativeDirectory'] + 'complexity.json'])
    data[RULES['nativeDirectory'] + 'index.json'] = encoded({'schemaVersion': 1,
        'counts': {key: value['count'] for key, value in c['aiCostDrivers']['tokenCostDrivers'].items()}})
    data[v.NATIVE_POLICY] = v.Git(REPO).read(v.CARRIER, v.NATIVE_POLICY)
    data[v.BASELINE] = (RECOVERED / 'acceptedFe1-artifact/files' / v.BASELINE).read_bytes()
    return rebind_receipt(data)


def rebind_receipt(data):
    native = RULES['nativeDirectory']
    data[native + 'native-maven-extraction.json'] = encoded({
        'schema': 'regelsuche.native-ai-extraction/v1', 'engine': 'org.aiknowledge.core.AiKnowledgeRunner.verify',
        'engineVersion': '0.1.10', 'engineSha256': RULES['nativePolicy']['release']['sha256'],
        'policySha256': v.sha(data[v.NATIVE_POLICY]),
        **{field: v.sha(data[native + name]) for name, field in
           [('index.json', 'indexSha256'), ('complexity.json', 'complexitySha256'), ('check.json', 'checkSha256')]}})
    return data


def original_complexity():
    return v.parse_json(native_fixture()[RULES['nativeDirectory'] + 'complexity.json'])


def mutate_native(name, transform):
    data = native_fixture()
    key = RULES['nativeDirectory'] + name
    doc = v.parse_json(data[key])
    transform(doc)
    data[key] = encoded(doc)
    return rebind_receipt(data)


def trend_fixture(complexity):
    snapshot = v.original_snapshot_binding(complexity)
    previous = copy.deepcopy(snapshot)
    previous['estimatedContextTokens'] -= 4080
    deltas = {}
    for key in v.NATIVE_METRICS:
        before, now = float(previous[key]), float(snapshot[key])
        delta = now - before
        percent = (0.0 if now == 0 else 100.0) if before == 0 else delta * 100.0 / abs(before)
        deltas[key] = dict(baseline=before, current=now, absolute=delta, percent=percent)
    trend = {'schemaVersion': 1, 'baselinePresent': True, 'passed': True, 'violationCount': 0,
             'violations': [], 'warnings': [], 'thresholds': v.trend_thresholds(RULES['nativePolicy']),
             'current': copy.deepcopy(snapshot), 'baseline': {k: val for k, val in previous.items() if k != 'schemaVersion'},
             'deltas': deltas}
    return snapshot, trend, previous


def source_fixture():
    accepted, tested, first, tree = 'a' * 40, 'b' * 40, 'f' * 40, 'c' * 40
    request = {'acceptedCommit': accepted, 'testedMergeCommit': tested, 'prHeadCommit': v.CARRIER,
               'prNumber': 1704, 'repositoryFullName': RULES['repositoryFullName'], 'qualificationEvent': 'pull_request',
               'workflowRunId': 12345, 'workflowRunAttempt': 1}
    identities = {sha: {'sha': sha, 'tree': tree, 'parents': [first, v.CARRIER]} for sha in (accepted, tested)}
    class FixtureGit:
        def identity(self, sha):
            return identities[sha]
    metadata = {name: {'sha': sha, 'commit': {'tree': {'sha': tree}}, 'parents': [{'sha': first}, {'sha': v.CARRIER}]}
                for name, sha in [('acceptedCommit', accepted), ('testedMergeCommit', tested)]}
    metadata.update({'mainRef': {'ref': 'refs/heads/main', 'object': {'sha': accepted}},
                     'pullRequest': {'number': 1704, 'merged': True, 'state': 'closed', 'merge_commit_sha': accepted,
                                     'head': {'sha': v.CARRIER}, 'base': {'ref': 'main', 'repo': {'full_name': RULES['repositoryFullName']}},
                                     'merged_at': '2026-12-13T12:00:00Z'}})
    return request, metadata, FixtureGit(), identities


def ci_fixture():
    request, metadata, git, _ = source_fixture()
    parity = v.verify_source_parity(request, metadata, git)
    metadata['workflowRun'] = {'id': request['workflowRunId'], 'run_attempt': 1, 'event': 'pull_request',
                               'head_sha': v.CARRIER, 'repository': {'full_name': RULES['repositoryFullName']},
                               'path': RULES['workflowPath'], 'status': 'completed', 'conclusion': 'success',
                               'run_started_at': '2026-12-13T10:00:00Z'}
    expected = {name: 'success' for name in RULES['requiredSuccessfulJobs']}
    expected.update({name: 'skipped' for name in [*RULES['optionalJobNames'], RULES['publishJobName']]})
    jobs = [{'id': i + 1, 'name': name, 'run_id': request['workflowRunId'], 'run_attempt': 1,
             'head_sha': v.CARRIER, 'status': 'completed', 'conclusion': conclusion,
             'started_at': '2026-12-13T10:00:01Z', 'completed_at': '2026-12-13T11:00:00Z',
             'steps': [{'name': step, 'status': 'completed', 'conclusion': 'success'} for step in RULES['requiredAggregateSteps']]}
            for i, (name, conclusion) in enumerate(expected.items())]
    metadata['jobs'] = {'total_count': len(jobs), 'jobs': jobs}
    checks = [{'id': j['id'] + 100, 'name': j['name'], 'head_sha': v.CARRIER, 'status': 'completed',
               'conclusion': j['conclusion'], 'details_url': 'https://github.com/' + RULES['repositoryFullName'] +
               '/actions/runs/' + str(request['workflowRunId']) + '/job/' + str(j['id'])} for j in jobs]
    metadata['checkRuns'] = {'total_count': len(checks), 'check_runs': checks}
    return request, metadata, parity


class NumericAndNativeControls(unittest.TestCase):
    def test_complete_real_original_nine_values_bind(self):
        c = original_complexity()
        binding = v.original_snapshot_binding(c)
        self.assertEqual(set(binding), v.SNAPSHOT_FIELDS)
        for field in v.NATIVE_METRICS:
            self.assertEqual(binding[field], float(c[field]))
        self.assertEqual(binding['contextDebtModelVersion'], 'context-footprint-v3')

    def test_missing_every_original_numeric_field_rejected(self):
        for field in v.NATIVE_METRICS:
            with self.subTest(field=field):
                c = original_complexity()
                del c[field]
                with self.assertRaisesRegex(v.VerificationError, 'Missing original numeric snapshot field'):
                    v.original_snapshot_binding(c)

    def test_wrong_type_every_original_numeric_field_rejected(self):
        for field in v.NATIVE_METRICS:
            for value in (True, False, None, '0', [], {}):
                with self.subTest(field=field, value=value):
                    c = original_complexity()
                    c[field] = value
                    with self.assertRaisesRegex(v.VerificationError, 'Invalid finite number'):
                        v.original_snapshot_binding(c)

    def test_nonfinite_and_overflow_fields_rejected(self):
        for field in v.NATIVE_METRICS:
            for value in (float('nan'), float('inf'), -float('inf'), 10 ** 400):
                with self.subTest(field=field, kind=type(value).__name__):
                    c = original_complexity()
                    c[field] = value
                    with self.assertRaisesRegex(v.VerificationError, 'Invalid finite number'):
                        v.original_snapshot_binding(c)

    def test_native_double_conversion_and_integer_rounding_preserved(self):
        c = original_complexity()
        c['conceptRadius'] = 2 ** 53 + 1
        self.assertEqual(v.original_snapshot_binding(c)['conceptRadius'], float(2 ** 53 + 1))

    def test_model_schema_must_be_present_numeric_finite_three(self):
        for value in (None, True, '3', float('inf'), 2, 4):
            with self.subTest(value=value):
                c = original_complexity()
                c['contextFootprint']['schemaVersion'] = value
                with self.assertRaises(v.VerificationError):
                    v.original_snapshot_binding(c)
        c = original_complexity()
        del c['contextFootprint']['schemaVersion']
        with self.assertRaises(v.VerificationError):
            v.original_snapshot_binding(c)
        c['contextFootprint']['schemaVersion'] = 3.0
        self.assertEqual(v.original_snapshot_binding(c)['contextDebtModelVersion'], 'context-footprint-v3')

    def test_native_report_complete_original_plus_synthetic_receipt_fixture(self):
        receipt, _, _ = v.verify_native_reports(native_fixture(), RULES)
        self.assertTrue(receipt['allNineNumericOriginalFieldsValidated'])
        self.assertEqual(receipt['estimatedContextTokens'], 1230065)

    def test_missing_and_wrong_concept_radius_rejected_before_projection(self):
        for transform in (lambda d: d.pop('conceptRadius'), lambda d: d.update(conceptRadius='161'),
                          lambda d: d.update(conceptRadius=True)):
            with self.subTest(transform=transform):
                with self.assertRaises(v.VerificationError):
                    v.verify_native_reports(mutate_native('complexity.json', transform), RULES)

    def test_original_failure_cannot_be_promoted(self):
        for transform in (lambda d: d.update(passed=False), lambda d: d.update(trendPassed=False),
                          lambda d: d.update(trendViolationCount=1), lambda d: d.update(violations=['trendViolations=1'])):
            with self.subTest(transform=transform):
                with self.assertRaisesRegex(v.VerificationError, 'did not pass'):
                    v.verify_native_reports(mutate_native('check.json', transform), RULES)

    def test_receipt_report_hash_mismatch_rejected(self):
        data = native_fixture()
        data[RULES['nativeDirectory'] + 'check.json'] += b' '
        with self.assertRaisesRegex(v.VerificationError, 'report hash differs'):
            v.verify_native_reports(data, RULES)

    def test_changed_native_limit_rejected(self):
        data = mutate_native('check.json', lambda d: d['trendThresholds'].update(maxContextTokenIncrease=16000))
        with self.assertRaisesRegex(v.VerificationError, 'Different number'):
            v.verify_native_reports(data, RULES)

    def test_changed_driver_weight_and_total_rejected(self):
        data = mutate_native('complexity.json', lambda d: d['aiCostDrivers']['tokenCostDrivers']['classes'].update(tokenWeight=259))
        with self.assertRaisesRegex(v.VerificationError, 'Native count binding'):
            v.verify_native_reports(data, RULES)

    def test_complete_projection_mapping_and_deltas(self):
        c = original_complexity()
        snapshot, trend, previous = trend_fixture(c)
        result = v.verify_projection(snapshot, trend, previous, c, RULES)
        self.assertTrue(result['allElevenFieldsBoundToOriginal'])

    def test_every_projected_numeric_value_must_bind_to_original(self):
        c = original_complexity()
        for field in v.NATIVE_METRICS:
            with self.subTest(field=field):
                snapshot, trend, previous = trend_fixture(c)
                snapshot[field] += 1
                trend['current'][field] = snapshot[field]
                with self.assertRaisesRegex(v.VerificationError, 'all eleven original snapshot mappings'):
                    v.verify_projection(snapshot, trend, previous, c, RULES)

    def test_generated_schema_and_model_bound(self):
        c = original_complexity()
        for field, value in [('schemaVersion', True), ('schemaVersion', 2), ('contextDebtModelVersion', 'context-footprint-v2')]:
            with self.subTest(field=field, value=value):
                snapshot, trend, previous = trend_fixture(c)
                snapshot[field] = value
                with self.assertRaises(v.VerificationError):
                    v.verify_projection(snapshot, trend, previous, c, RULES)

    def test_omitted_baseline_metric_delta_warning_or_failed_trend_rejected(self):
        c = original_complexity()
        transforms = [lambda t: t['baseline'].pop('conceptRadius'), lambda t: t['deltas'].pop('aiContextDebt'),
                      lambda t: t.update(warnings=['incomparable']), lambda t: t.update(passed=False),
                      lambda t: t['deltas']['conceptRadius'].update(absolute=999)]
        for transform in transforms:
            with self.subTest(transform=transform):
                snapshot, trend, previous = trend_fixture(c)
                transform(trend)
                with self.assertRaises(v.VerificationError):
                    v.verify_projection(snapshot, trend, previous, c, RULES)


class MetadataControls(unittest.TestCase):
    def test_duplicate_keys_and_nonfinite_constants_rejected(self):
        for text in ('{"a":1,"a":2}', '{"a":NaN}', '{"a":Infinity}'):
            with self.subTest(text=text), self.assertRaises(v.VerificationError):
                v.parse_json(text)
        with self.assertRaises(v.VerificationError):
            v.number(v.parse_json('{"n":1e309}')['n'], 'overflow')

    def test_commit_tree_and_ordered_parents_must_match(self):
        request, metadata, git, identities = source_fixture()
        self.assertEqual(v.verify_source_parity(request, metadata, git)['acceptedCommit'], request['acceptedCommit'])
        identities[request['testedMergeCommit']]['parents'].reverse()
        metadata['testedMergeCommit']['parents'].reverse()
        with self.assertRaisesRegex(v.VerificationError, 'tree/ordered parents'):
            v.verify_source_parity(request, metadata, git)

    def test_actual_merge_main_ref_and_head_are_required(self):
        for transform in (lambda m: m['pullRequest'].update(merged=False),
                          lambda m: m['mainRef']['object'].update(sha='d' * 40),
                          lambda m: m['pullRequest']['head'].update(sha='e' * 40)):
            with self.subTest(transform=transform):
                r, m, git, _ = source_fixture()
                transform(m)
                with self.assertRaises(v.VerificationError):
                    v.verify_source_parity(r, m, git)

    def test_conflicting_commit_api_tree_rejected(self):
        r, m, git, _ = source_fixture()
        m['acceptedCommit']['tree'] = {'sha': 'd' * 40}
        with self.assertRaisesRegex(v.VerificationError, 'conflicting'):
            v.verify_source_parity(r, m, git)

    def test_complete_ci_fixture_and_event_boundary(self):
        r, m, p = ci_fixture()
        result = v.verify_ci(r, m, RULES, p)
        self.assertFalse(result['postMergeMainPushClaimed'])
        self.assertEqual(result['completeJobs'], 17)

    def test_missing_failed_incomplete_and_duplicate_job_rejected(self):
        transforms = [lambda m: m['jobs']['jobs'].pop(),
                      lambda m: m['jobs']['jobs'][0].update(conclusion='failure'),
                      lambda m: m['jobs']['jobs'][0].update(status='in_progress'),
                      lambda m: m['jobs']['jobs'][1].update(id=1)]
        for transform in transforms:
            with self.subTest(transform=transform):
                r, m, p = ci_fixture()
                transform(m)
                with self.assertRaises(v.VerificationError):
                    v.verify_ci(r, m, RULES, p)

    def test_aggregate_steps_check_links_attempt_and_time_bound(self):
        transforms = [lambda m: next(j for j in m['jobs']['jobs'] if j['name'] == 'Checkout-local ciCheck')['steps'].pop(),
                      lambda m: m['checkRuns']['check_runs'][0].update(details_url='https://invalid/job/1'),
                      lambda m: m['workflowRun'].update(run_attempt=2),
                      lambda m: m['jobs']['jobs'][0].update(completed_at='2026-12-13T13:00:00Z'),
                      lambda m: m['jobs']['jobs'][0].update(run_attempt=True)]
        for transform in transforms:
            with self.subTest(transform=transform):
                r, m, p = ci_fixture()
                transform(m)
                with self.assertRaises(v.VerificationError):
                    v.verify_ci(r, m, RULES, p)

    def test_push_cannot_relabel_pr_run(self):
        r, m, p = ci_fixture()
        r['qualificationEvent'] = 'push'
        with self.assertRaises(v.VerificationError):
            v.verify_ci(r, m, RULES, p)

    def test_exact_request_schema_ids_and_carrier(self):
        with tempfile.TemporaryDirectory(dir=v.ROOT) as directory:
            dummy = Path(directory) / 'metadata.json'
            dummy.write_text('{}')
            request = {'schema': 'regelsuche.accepted-checkpoint-request/v1', 'repository': str(REPO),
                       'repositoryFullName': RULES['repositoryFullName'], 'acceptedCommit': 'a' * 40,
                       'testedMergeCommit': 'b' * 40, 'prHeadCommit': v.CARRIER, 'prNumber': 1704,
                       'qualificationEvent': 'pull_request', 'workflowRunId': 12345, 'workflowRunAttempt': 1,
                       'artifactId': 789, 'artifactZip': str(Path(directory) / 'original.zip'),
                       'metadata': {key: str(dummy) for key in v.METADATA_KEYS}}
            v.validate_request(request, RULES)
            for field, value in [('candidateMetric', 1), ('prNumber', True), ('workflowRunAttempt', 0),
                                 ('prHeadCommit', 'c' * 40), ('acceptedCommit', 'short')]:
                with self.subTest(field=field):
                    changed = copy.deepcopy(request)
                    changed[field] = value
                    with self.assertRaises(v.VerificationError):
                        v.validate_request(changed, RULES)

    def test_paginated_metadata_must_be_complete(self):
        with self.assertRaises(v.VerificationError):
            v.complete_list({'total_count': 101, 'jobs': [{'id': n} for n in range(1, 101)]}, 'jobs')
        with self.assertRaises(v.VerificationError):
            v.complete_list({'total_count': True, 'jobs': [{'id': 1}]}, 'jobs')


class ArchiveAndProfileControls(unittest.TestCase):
    def fixture_zip(self, directory, modify=None, extras=None):
        source = b'original tracked source\n'
        report = encoded({'schema': 'fixture/report/v1', 'status': 'PASS', 'values': []})
        contents = {'files/owned.java': source, 'files/report.json': report}
        tracked = {'owned.java': {'mode': '100644', 'kind': 'blob', 'oid': v.blob_id(source)}}
        retention = {'sections': {'collection': {'policyFiles': [], 'supportFiles': ['owned.java']}},
                     'policies': {}, 'reports': {'collection': [['report.json', 'fixture/report/v1', 'status', ['values']]]}}
        index = {'schema': 'regelsuche.quality.acceptance-evidence-index/v1',
                 'checkout': {'revision': 'a' * 40, 'tree': 'b' * 40, 'trackedChangesPresent': False},
                 'completeness': 'COMPLETE', 'problems': [],
                 'sections': {'collection': {**retention['sections']['collection'], 'availability': 'RETAINED'}},
                 'files': [{'sourcePath': n.removeprefix('files/'), 'path': n, 'bytes': len(b), 'sha256': 'sha256:' + v.sha(b)}
                           for n, b in contents.items()]}
        if modify:
            modify(index, contents)
        contents.update({'index.json': encoded(index), 'index.md': b'# collection\n'})
        contents.update(extras or {})
        path = Path(directory) / 'fixture.zip'
        with zipfile.ZipFile(path, 'w') as archive:
            for name, content in contents.items():
                archive.writestr(name, content)
        return path, tracked, retention

    def check_fixture(self, directory, modify=None, extras=None):
        path, tracked, retention = self.fixture_zip(directory, modify, extras)
        return v.verify_zip_members(path, 'a' * 40, 'b' * 40, tracked, retention, {'report.json'})

    def test_every_index_member_and_source_blob_verified(self):
        with tempfile.TemporaryDirectory(dir=v.ROOT) as directory:
            result, selected, _ = self.check_fixture(directory)
            self.assertEqual(result['verifiedFiles'], 2)
            self.assertEqual(result['trackedGitBlobMatches'], 1)
            self.assertIn('report.json', selected)

    def test_unindexed_unsafe_missing_and_rehashed_source_changes_rejected(self):
        def change_blob(index, contents):
            contents['files/owned.java'] = b'different source\n'
            entry = index['files'][0]
            entry.update(bytes=len(contents['files/owned.java']), sha256='sha256:' + v.sha(contents['files/owned.java']))
        cases = [(None, {'extra.txt': b'extra'}), (None, {'../outside': b'bad'}),
                 (lambda i, c: c.pop('files/owned.java'), None), (change_blob, None),
                 (lambda i, c: i['checkout'].update(trackedChangesPresent=True), None)]
        for modify, extras in cases:
            with self.subTest(modify=modify, extras=extras), tempfile.TemporaryDirectory(dir=v.ROOT) as directory:
                with self.assertRaises(v.VerificationError):
                    self.check_fixture(directory, modify, extras)

    def test_duplicate_zip_member_rejected(self):
        import warnings
        with tempfile.TemporaryDirectory(dir=v.ROOT) as directory:
            path, tracked, retention = self.fixture_zip(directory)
            with warnings.catch_warnings():
                warnings.simplefilter('ignore', UserWarning)
                with zipfile.ZipFile(path, 'a') as archive:
                    archive.writestr('index.md', b'duplicate')
            with self.assertRaisesRegex(v.VerificationError, 'Duplicate ZIP'):
                v.verify_zip_members(path, 'a' * 40, 'b' * 40, tracked, retention, set())

    def test_artifact_digest_length_run_head_and_attempt_window(self):
        # Isolate the artifact metadata envelope; member verification is tested separately.
        with tempfile.TemporaryDirectory(dir=v.ROOT) as directory:
            archive, tracked, retention = self.fixture_zip(directory)
            request, metadata, parity = ci_fixture()
            request.update(artifactId=789, artifactZip=str(archive))
            digest = v.archive_digest(archive)
            artifact = {'id': 789, 'name': RULES['artifactName'], 'expired': False,
                        'workflow_run': {'id': request['workflowRunId'], 'head_sha': v.CARRIER},
                        'size_in_bytes': digest['bytes'], 'digest': 'sha256:' + digest['sha256'],
                        'created_at': '2026-12-13T10:30:00Z'}
            metadata['artifacts'] = {'total_count': 1, 'artifacts': [artifact]}
            class FixtureGit:
                def read(self, revision, path):
                    return encoded(retention)
            with patch.object(v, 'verify_zip_members', return_value=({}, {}, b'{}')):
                result, _, _ = v.verify_artifact(request, metadata, RULES, parity, FixtureGit(), tracked)
                self.assertEqual(result['archiveSha256'], digest['sha256'])
                changes = [lambda a: a.update(size_in_bytes=digest['bytes'] + 1),
                           lambda a: a.update(digest='sha256:' + '0' * 64),
                           lambda a: a['workflow_run'].update(head_sha='f' * 40),
                           lambda a: a['workflow_run'].update(id=12346),
                           lambda a: a.update(created_at='2026-12-13T09:00:00Z'),
                           lambda a: a.update(expired=True)]
                for change in changes:
                    with self.subTest(change=change):
                        modified = copy.deepcopy(metadata)
                        change(modified['artifacts']['artifacts'][0])
                        with self.assertRaises(v.VerificationError):
                            v.verify_artifact(request, modified, RULES, parity, FixtureGit(), tracked)

    def test_original_fe1_archive_integrity_component_only(self):
        git = v.Git(REPO)
        archive = RECOVERED / 'accepted-main-fe1-quality.zip'
        digest = v.archive_digest(archive)
        self.assertEqual(digest['bytes'], 29447343)
        self.assertEqual(digest['sha256'], '61abc9b930e3214dcc087d437729d35ae7b966b0feb87a3a633503376e4524dc')
        result, _, _ = v.verify_zip_members(archive, v.REFERENCE, git.identity(v.REFERENCE)['tree'], git.tracked(v.REFERENCE),
                                           v.parse_json(git.read(v.REFERENCE, v.RETENTION)), set())
        self.assertEqual(result['verifiedFiles'], 307)
        self.assertEqual(result['trackedGitBlobMatches'], 67)

    def test_prepared_profile_rebinds_only_reviewed_carrier_and_runtime_paths(self):
        actual = v.build_profile(v.Git(REPO))
        self.assertEqual(actual, RULES)
        self.assertEqual(len(actual['originalPolicyFiles']), 7)
        self.assertEqual(actual['unchangedHistoricalFiles'], 1108)
        self.assertEqual(actual['nativePolicy']['maxContextTokenIncrease'], 15000)
        self.assertTrue(v.verify_runtime(actual)['allOriginalHashesMatch'])

    def test_runtime_tamper_missing_dependency_and_policy_pin_rejected(self):
        for mutate in (lambda r: r['sources'][0].update(sha256='0' * 64),
                       lambda r: r['dependencies'].pop(),
                       lambda r: r['nativePolicy']['release'].update(sha256='f' * 64)):
            with self.subTest(mutate=mutate):
                rules = copy.deepcopy(RULES)
                mutate(rules)
                with self.assertRaises(v.VerificationError):
                    v.verify_runtime(rules)

    def test_path_aliases_and_stage_overwrite_rejected(self):
        for path in ('.', '../x', '/x', 'a//b', './x', 'a/../x', 'x\\y', 'x\0z'):
            with self.subTest(path=path), self.assertRaises(v.VerificationError):
                v.relative_path(path)
        with self.assertRaises(v.VerificationError):
            v.new_stage('../bad', REPO)


if __name__ == '__main__':
    unittest.main(verbosity=2)
