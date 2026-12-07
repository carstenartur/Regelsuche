"""Run the existing controller regressions in the pinned Maven worker.

The single Gradle launch-classpath fixture stays in the legacy host suite;
PolynomialRuntimeClasspathTest is its Maven counterpart. All other discovered
cases must execute, including negative controls, without skips.
"""
import sys
import unittest

GRADLE_FIXTURE = (
    'test_classpath.ClasspathContractTest.'
    'test_changed_dependency_path_regenerates_the_launch_classpath'
)
MINIMUM_CONTROLLER_CASES = 166


def cases(suite):
    for test in suite:
        if isinstance(test, unittest.TestSuite):
            yield from cases(test)
        else:
            yield test


def select(suite):
    discovered = list(cases(suite))
    identities = [test.id() for test in discovered]
    if len(set(identities)) != len(identities):
        raise ValueError('duplicate controller test identity')
    if identities.count(GRADLE_FIXTURE) != 1:
        raise ValueError('expected exactly one Gradle-only classpath fixture')
    return [test for test in discovered if test.id() != GRADLE_FIXTURE]


def complete(result, expected):
    return (result.wasSuccessful() and not result.skipped
            and not result.expectedFailures and result.testsRun == expected)


def main():
    discovered = unittest.defaultTestLoader.discover(
        'scripts/external_polynomial_comparison', pattern='test_*.py')
    selected = select(discovered)
    if len(selected) < MINIMUM_CONTROLLER_CASES:
        raise ValueError('controller regression inventory below historical baseline')
    for test in selected:
        print('CONTROLLER_TEST ' + test.id(), flush=True)
    print('GRADLE_ONLY ' + GRADLE_FIXTURE, flush=True)
    result = unittest.TextTestRunner(verbosity=2).run(unittest.TestSuite(selected))
    return 0 if complete(result, len(selected)) else 1


if __name__ == '__main__':
    sys.exit(main())
