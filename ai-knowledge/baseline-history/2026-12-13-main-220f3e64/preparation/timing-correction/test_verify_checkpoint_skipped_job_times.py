"""Bounded CI-timing controls using the actual PR1704 RAW API inputs.

Only verify_ci is called. No full checkpoint verification, Java projection,
stage creation or adoption is performed. Negative controls mutate in-memory
copies; all retained original API bytes remain unchanged.
"""
import copy
import datetime as dt
import unittest

import verify_checkpoint_skipped_job_times as v


INPUTS = v.ROOT.parent / 'next-accepted-checkpoint-1704'
FAILED_STAGE = v.ROOT / 'staging/pr1704-main-220f3e644202-run-49113224404-a1'


def iso(value):
    return value.isoformat().replace('+00:00', 'Z')


class JobTimingControls(unittest.TestCase):
    def setUp(self):
        self.request = v.read_json(INPUTS / 'request.actual.json')
        self.rules = v.read_json(v.ROOT / 'prepared-rules.json')
        self.metadata = {key: v.read_json(path) for key, path in self.request['metadata'].items()}
        self.parity = v.read_json(FAILED_STAGE / 'source-parity.json')
        self.run_started = v.timestamp(self.metadata['workflowRun']['run_started_at'], 'run started')
        self.merged = v.timestamp(self.parity['mergedAt'], 'merge')

    def verify(self, metadata):
        return v.verify_ci(self.request, metadata, self.rules, self.parity)

    def test_actual_unmodified_raw_skip_timestamps_are_accepted(self):
        self.assertEqual(self.request['workflowRunId'], 49113224404)
        self.assertEqual(self.request['acceptedCommit'], '220f3e6442026c65bf7e1650c7e4771dd283e4e8')
        skips = [j for j in self.metadata['jobs']['jobs'] if j['conclusion'] == 'skipped']
        self.assertEqual(len(skips), 3)
        for job in skips:
            self.assertEqual(v.timestamp(job['started_at'], 'start') -
                             v.timestamp(job['completed_at'], 'end'), dt.timedelta(seconds=1))
        result = self.verify(self.metadata)
        self.assertEqual(result['completeJobs'], 17)
        self.assertEqual(len(result['successfulJobs']), 14)
        self.assertEqual(set(result['skippedJobs']),
                         {*self.rules['optionalJobNames'], self.rules['publishJobName']})

    def test_reverse_time_is_rejected_for_every_successful_job(self):
        successful = [j for j in self.metadata['jobs']['jobs'] if j['conclusion'] == 'success']
        self.assertEqual(len(successful), 14)
        for original in successful:
            with self.subTest(job=original['name']):
                changed = copy.deepcopy(self.metadata)
                job = next(j for j in changed['jobs']['jobs'] if j['id'] == original['id'])
                reverse_start = v.timestamp(job['completed_at'], 'end') + dt.timedelta(seconds=1)
                self.assertLessEqual(self.run_started, reverse_start)
                self.assertLessEqual(reverse_start, self.merged)
                job['started_at'] = iso(reverse_start)
                with self.assertRaisesRegex(v.VerificationError, 'Job timing is not qualified before merge'):
                    self.verify(changed)

    def test_either_skipped_timestamp_outside_either_window_boundary_is_rejected(self):
        skipped = [j for j in self.metadata['jobs']['jobs'] if j['conclusion'] == 'skipped']
        outside = {'before_run': self.run_started - dt.timedelta(seconds=1),
                   'after_merge': self.merged + dt.timedelta(seconds=1)}
        for original in skipped:
            for field in ('started_at', 'completed_at'):
                for boundary, value in outside.items():
                    with self.subTest(job=original['name'], field=field, boundary=boundary):
                        changed = copy.deepcopy(self.metadata)
                        job = next(j for j in changed['jobs']['jobs'] if j['id'] == original['id'])
                        job[field] = iso(value)
                        with self.assertRaisesRegex(v.VerificationError, 'Skipped job timing is outside run/merge window'):
                            self.verify(changed)

    def test_every_required_success_authority_still_rejects_skipped(self):
        required = set(self.rules['requiredSuccessfulJobs'])
        self.assertEqual(len(required), 14)
        for name in sorted(required):
            with self.subTest(job=name):
                changed = copy.deepcopy(self.metadata)
                job = next(j for j in changed['jobs']['jobs'] if j['name'] == name)
                job['conclusion'] = 'skipped'
                # Matching the linked check cannot turn an execution authority optional.
                for check in changed['checkRuns']['check_runs']:
                    if check['name'] == name:
                        check['conclusion'] = 'skipped'
                with self.assertRaisesRegex(v.VerificationError, 'Incomplete/failed required job:'):
                    self.verify(changed)


if __name__ == '__main__':
    unittest.main()
