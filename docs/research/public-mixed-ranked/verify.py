"""Verify both raw rotations, primitive proofs as polynomial identities, and logical work."""

import ast
import hashlib
import json
import sys
from collections import Counter
from functools import cache
from pathlib import Path

ARMS = ('GREEDY_INVENTORY', 'GREEDY_LEARNED', 'FRONTIER_INVENTORY', 'FRONTIER_LEARNED')
DEADLINE = 524_288


@cache
def expression(source):
    return ast.parse(source, mode='eval').body


def polynomial(node):
    if isinstance(node, ast.Name):
        return {(node.id,): 1}
    if isinstance(node, ast.Constant) and type(node.value) is int:
        return {(): node.value} if node.value else {}
    assert isinstance(node, ast.BinOp), ast.dump(node)
    left = polynomial(node.left)
    right = polynomial(node.right)
    result = Counter()
    if isinstance(node.op, ast.Mult):
        for lhs, a in left.items():
            for rhs, b in right.items():
                result[tuple(sorted(lhs + rhs))] += a * b
    else:
        assert isinstance(node.op, (ast.Add, ast.Sub))
        result.update(left)
        if isinstance(node.op, ast.Add):
            result.update(right)
        else:
            result.subtract(right)
    return {key: value for key, value in result.items() if value}


@cache
def normal_form(source):
    return polynomial(expression(source))


@cache
def structure(source):
    return ast.dump(expression(source))


@cache
def size(source):
    return sum(isinstance(n, (ast.Name, ast.Constant, ast.BinOp)) for n in ast.walk(expression(source)))


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def verify(forward, reverse):
    files = {arm + '.jsonl' for arm in ARMS} | {'summary.json', 'paths.json', 'setup.json'}
    assert {path.name for path in forward.iterdir()} == {path.name for path in reverse.iterdir()} == files
    hashes = {}
    for name in sorted(files):
        data = (forward / name).read_bytes()
        assert data == (reverse / name).read_bytes(), name
        hashes[name] = sha256(data)
    read = lambda name: json.loads((forward / name).read_bytes())
    paths = read('paths.json')
    for key, steps in paths.items():
        encoded = json.dumps(steps, separators=(',', ':'), ensure_ascii=False).encode()
        assert key == 'sha256:' + sha256(encoded), key
        for step in steps:
            assert step['evidence'] is None and step['schema'] is None and step['verification'] > 0
            assert normal_form(step['source']) == normal_form(step['target'])
    historical = read('summary.json')
    assert historical['deadline'] == DEADLINE and set(historical['arms']) == set(ARMS)
    setup = read('setup.json')
    common = {}
    used_paths = set()
    arms = {}
    memberships = {}
    for arm in ARMS:
        setup_fields = setup[arm]
        expected = historical['arms'][arm]
        clock = sum(setup_fields.values())
        assert clock == sum(expected['setup'].values())
        cumulative = Counter()
        solved = set()
        timely = set()
        rows = (forward / (arm + '.jsonl')).read_text().splitlines()
        assert len(rows) == 1024
        for i, line in enumerate(rows):
            row = json.loads(line)
            shared = tuple(row[k] for k in ('source', 'target', 'cap', 'm', 'orientation'))
            assert common.setdefault(i, shared) == shared
            assert row['index'] == i and row['cap'] == 8192 and row['accountingComplete']
            assert row['learnedSchemas'] == []
            assert 0 <= row['verificationWithinQuery'] <= row['query']
            used_paths.add(row['pathHash'])
            steps = paths[row['pathHash']]
            cursor = row['source']
            for step in steps:
                assert structure(cursor) == structure(step['source'])
                cursor = step['target']
            assert structure(cursor) == structure(row['output'])
            assert normal_form(row['source']) == normal_form(row['output'])
            assert row['score'] == size(row['output'])
            assert row['replay'] == sum(step['verification'] for step in steps)
            costs = {key: row[key] for key in ('selection', 'query', 'replay', 'audit')}
            assert all(value >= 0 for value in costs.values())
            clock += sum(costs.values())
            cumulative.update(costs)
            assert clock == row['completedAt']
            assert row['withinBudget'] == (sum(costs.values()) - costs['audit'] <= row['cap'])
            success = row['withinBudget'] and row['outcome'] == 'QUALITY_REACHED' and row['score'] <= row['target']
            assert row['solved'] == success
            if success:
                solved.add(i)
                if clock <= DEADLINE:
                    timely.add(i)
        assert (len(timely), len(solved), clock) == (expected['byDeadline'], expected['totalSolved'], expected['fullCost'])
        memberships[arm] = {'solved': solved, 'byDeadline': timely}
        arms[arm] = dict(byDeadline=len(timely), solved=len(solved), setup=setup_fields,
                         queryComponents=dict(cumulative), total=clock)
    assert set(paths) == used_paths
    pairs = {}
    for a, b in ((ARMS[1], ARMS[0]), (ARMS[3], ARMS[2]), (ARMS[2], ARMS[0]), (ARMS[3], ARMS[1])):
        result = {}
        for field in ('solved', 'byDeadline'):
            lhs = memberships[a][field]
            rhs = memberships[b][field]
            result[field] = dict(leftOnly=len(lhs - rhs), rightOnly=len(rhs - lhs), both=len(lhs & rhs),
                                 neither=1024 - len(lhs | rhs))
        pairs[f'{a} vs {b}'] = result
    return dict(arms=arms, comparisons=pairs, deadline=DEADLINE, cases=len(common), paths=len(paths),
                stepsAcrossDistinctPaths=sum(map(len, paths.values())), matchedFiles=hashes)


if __name__ == '__main__':
    result = verify(Path(sys.argv[1]), Path(sys.argv[2]))
    print(json.dumps(result, sort_keys=True, indent=2))
