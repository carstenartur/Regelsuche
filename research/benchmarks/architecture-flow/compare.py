"""Audit two complete full-fit exports. A missing expression is evidence of absence,
not of a particular pruning decision. Tolerance applies only to reporting."""
from argparse import ArgumentParser
from collections import Counter, defaultdict, deque
import csv
import gzip
import io
import json
import math
from pathlib import Path
from statistics import median
from typing import NamedTuple


class Entry(NamedTuple):
    stage: str
    rmse: float
    operations: int
    expression: str


def candidates(root, dataset):
    with (root / 'rs' / (dataset + '.tsv')).open() as stream:
        entries = [Entry(s, float(e), int(k), f) for s, e, k, f in csv.reader(stream, delimiter='\t')]
    if not entries or any(not math.isfinite(e.rmse) or e.rmse < 0 for e in entries):
        raise ValueError(f'{root}/{dataset}: incomplete candidate list')
    return entries


def winner(pool):
    return min(range(len(pool)), key=lambda i: (pool[i].rmse, pool[i].operations))


def predictions(args, dataset, old, new, n, tol):
    with (args.reference / 'data' / (dataset + '.csv')).open() as stream:
        targets = [float(row[-1]) for row in csv.reader(stream)]
    values = []
    for root, entry in [(args.before, old), (args.after, new)]:
        pred = json.loads((root / 'rs' / (dataset + '.pred')).read_text())
        if len(pred) != n or len(targets) != n:
            raise ValueError(f'{root}/{dataset}: incomplete predictions')
        rmse = math.sqrt(math.fsum((p-y)**2 for p, y in zip(pred, targets)) / n)
        if not math.isclose(rmse, entry.rmse, rel_tol=1e-10, abs_tol=tol):
            raise ValueError(f'{root}/{dataset}: winner prediction RMSE mismatch')
        values.append(pred)
    delta = max(abs(a-b) for a, b in zip(*values))
    return dict(max_abs_prediction_delta=delta, same_predictions=delta <= tol)


def usage(root):
    costs = {}
    for file in sorted(root.glob('w[0-9]*')):
        for line in file.read_text().splitlines():
            dataset, status, seconds, rss = line.split()
            if int(status) or dataset in costs:
                raise ValueError(f'{file}: duplicate or failed run {line}')
            costs[dataset] = float(seconds), int(rss)
    return costs


def transfers(operation, events, details):
    """Audit occurrences, including repeated identical IDs and scores, within one operation."""
    inner, outer, admissions = Counter(), Counter(), Counter()
    symbolic = operation == 'SYMBOLIC'
    prefix = 'symbolic/' if symbolic else ''
    for event, following in zip(events, events[1:] + [None]):
        step, stage, reason, key, score = event
        name = stage.removeprefix('flow/')
        item = name.removeprefix(prefix), key, score
        if reason == 'ADMITTED':
            admissions[item] += 1
        else:
            # LEARNED uses the same stage name in both books. Only the outer
            # archive write is immediately followed by its matching admission.
            paired = following == (step + 1, 'flow/' + name, 'ADMITTED', key, score)
            imported = name.startswith(prefix) if symbolic else paired
            (outer if imported else inner)[item] += 1
    for item in sorted(inner.keys() | outer.keys() | admissions.keys()):
        if not inner[item] == outer[item] == admissions[item]:
            details.append([operation, *item, inner[item], outer[item], admissions[item]])
    counts = dict(internal=sum(inner.values()), admitted=sum(admissions.values()),
                  lost=sum((inner - admissions).values()), extra=sum((admissions - inner).values()),
                  unpaired=sum((outer - admissions).values()) + sum((admissions - outer).values()))
    return {operation.lower() + '_' + k: v for k, v in counts.items()}


def trace(root, dataset, pool, selected, plan=("ADAPTIVE", "STRUCTURE", "LEARNED", "SYMBOLIC")):
    """Match both event streams one-to-one, including repeated candidates."""
    path = root / 'rs'
    ids = {}
    with (path / (dataset + '.ids')).open() as stream:
        for key, expression in csv.reader(stream, delimiter='\t'):
            if key == '0' or key in ids:
                raise ValueError(f'{dataset}: invalid formula ID {key}')
            ids[key] = expression
    last, admitted, outcomes = {}, [], []
    stages = defaultdict(list)
    operations = {'LEARNED': [], 'SYMBOLIC': []}
    active = None
    with (path / (dataset + '.events')).open() as stream:
        for index, row in enumerate(csv.reader(stream, delimiter='\t'), 1):
            step, stage, reason, key, parent, score = row
            if int(step) != index or any(k != '0' and k not in ids for k in (key, parent)):
                raise ValueError(f'{dataset}: invalid step or dangling ID at {index}')
            if parent != '0':
                last[ids[parent]] = (parent, step, stage, reason, 'parent')
            if key != '0':
                last[ids[key]] = (key, step, stage, reason, 'candidate')
            if active in operations and reason in ('ARCHIVED', 'ADMITTED'):
                operations[active].append((index, stage, reason, key, float(score)))
            if stage.startswith('flow/'):
                name = stage.removeprefix('flow/')
                if key == '0':
                    stages[name].append(reason)
                    active = name if reason == 'START' else None
                elif reason == 'ADMITTED':
                    admitted.append((name, key, float(score)))
                elif reason in ('SELECTED', 'TIE_BREAK', 'HIGHER_RMSE'):
                    outcomes.append((name, key, float(score), reason))
    if len(admitted) != len(pool) or len(outcomes) != len(pool):
        raise ValueError(f'{dataset}: {len(pool)} rows, {len(admitted)} admitted, {len(outcomes)} decisions')
    if (list(stages) != list(plan) or
            any(seq not in (['START', 'DONE'], ['START', 'BUDGET'], ['SKIPPED']) for seq in stages.values())):
        raise ValueError(f'{dataset}: unexpected search plan {dict(stages)}')
    for i, (entry, admission, decision) in enumerate(zip(pool, admitted, outcomes)):
        name, key, score = admission
        reason = ('SELECTED' if i == selected else
                  'HIGHER_RMSE' if entry.rmse > pool[selected].rmse else 'TIE_BREAK')
        if ((name, ids[key], score) != (entry.stage, entry.expression, entry.rmse)
                or decision != (*admission, reason)):
            raise ValueError(f'{dataset}: inconsistent trace at candidate {i + 1}')
    details, counts = [], {}
    for operation, events in operations.items():
        counts.update(transfers(operation, events, details))
    return last, dict(events=index, trace_ids=len(ids), admitted=len(admitted), **counts,
                      transfer_details=json.dumps(details, separators=(',', ':')),
                      tie_break=sum(o[-1] == 'TIE_BREAK' for o in outcomes),
                      higher_rmse=sum(o[-1] == 'HIGHER_RMSE' for o in outcomes),
                      stage_events=json.dumps(stages, separators=(',', ':')))


def match(before, after):
    """Prefer exact rows, then same-stage expressions, then stage moves. Never reuse a row."""
    pairs, used = {}, set()
    for key in (lambda e: e, lambda e: (e.stage, e.expression), lambda e: e.expression):
        available = defaultdict(deque)
        for j, entry in enumerate(after):
            if j not in used:
                available[key(entry)].append(j)
        for i, entry in enumerate(before):
            if i not in pairs and available[key(entry)]:
                pairs[i] = available[key(entry)].popleft()
                used.add(pairs[i])
    return pairs


def compare(a, b, tol=0):
    return 'tie' if abs(a - b) <= tol else 'win' if a < b else 'loss'


def audit(args, result, ref, missing, costs):
    dataset = result['dataset']
    tol = 1e-8 * float(result['sd'])
    if float(ref['rmse']) != float(result['ref']) or int(ref['operations']) != int(result['ref_size']):
        raise ValueError(f'{dataset}: inconsistent reference')
    before, after = [candidates(root, dataset) for root in (args.before, args.after)]
    first, selected = winner(before), winner(after)
    old, new = before[first], after[selected]
    last, checks = trace(args.after, dataset, after, selected)
    pairs = match(before, after)
    retained = {e.expression for e in after}
    lost = Counter()
    for i, entry in enumerate(before):
        if i in pairs:
            continue
        evidence = last.get(entry.expression, ('', '', '', '', ''))
        state = ('repeat' if entry.expression in retained else
                 'observed' if evidence[0] else 'unaccounted')
        relation = ('higher' if entry.rmse > new.rmse else 'lower' if entry.rmse < new.rmse else
                    'simpler_tie' if entry.operations < new.operations else 'tie')
        lost[state] += 1
        lost[relation] += 1
        missing.writerow([dataset, i + 1, i == first, *entry, state, *evidence, relation,
                          entry.rmse - new.rmse, compare(entry.rmse, new.rmse, tol)])
    changed = {k: sum(getattr(before[i], k) != getattr(after[j], k) for i, j in pairs.items())
               for k in ('stage', 'rmse', 'operations')}
    row = dict(dataset=dataset, n=int(result['n']), tolerance=tol,
               before_cpu=costs[0][dataset][0], after_cpu=costs[1][dataset][0],
               before_rss_kb=costs[0][dataset][1], after_rss_kb=costs[1][dataset][1],
               before_rows=len(before), after_rows=len(after), matched=len(pairs),
               added=len(after)-len(pairs), missing=len(before)-len(pairs),
               missing_unique=len({e.expression for e in before} - retained),
               moved=changed['stage'], rescored=changed['rmse'], resized=changed['operations'],
               before_index=first+1, after_index=selected+1,
               before_rmse=old.rmse, after_rmse=new.rmse, delta_rmse=new.rmse-old.rmse,
               before_ops=old.operations, after_ops=new.operations,
               winner_retained=old.expression in retained, same_winner=old.expression == new.expression,
               after_vs_before_strict=compare(new.rmse, old.rmse), after_vs_before=compare(new.rmse, old.rmse, tol),
               reference=result['method'], ref_rmse=float(ref['rmse']), ref_ops=int(ref['operations']),
               ref_in_archive=ref['expression'] in retained, ref_in_trace=ref['expression'] in last,
               before_vs_ref=compare(old.rmse, float(ref['rmse']), tol),
               after_vs_ref=compare(new.rmse, float(ref['rmse']), tol), **checks,
               **predictions(args, dataset, old, new, int(result['n']), tol))
    for reason in ('repeat', 'observed', 'unaccounted', 'higher', 'lower', 'simpler_tie', 'tie'):
        row['missing_' + reason] = lost[reason]
    return row


def summarize(rows):
    totals = {'datasets': len(rows)}
    for k in ('n', 'before_rows', 'after_rows', 'matched', 'added', 'moved', 'rescored', 'resized',
              'winner_retained', 'same_winner', 'same_predictions', 'ref_in_archive', 'ref_in_trace', 'events', 'trace_ids',
              'admitted', 'higher_rmse', 'tie_break',
              *(k for k in rows[0] if k.startswith(('missing', 'learned_', 'symbolic_')))):
        totals[k] = sum(r[k] for r in rows)
    for k in ('after_vs_before_strict', 'after_vs_before', 'before_vs_ref', 'after_vs_ref'):
        totals[k] = Counter(r[k] for r in rows)
    for label in ('before', 'after'):
        totals[label + '_cpu_sum'] = sum(r[label + '_cpu'] for r in rows)
        totals[label + '_cpu_max'] = max(r[label + '_cpu'] for r in rows)
        totals[label + '_over_45s'] = sum(r[label + '_cpu'] > 45 for r in rows)
        totals[label + '_rss_kb_max'] = max(r[label + '_rss_kb'] for r in rows)
        for metric in ('cpu', 'rss_kb', 'ops'):
            key = label + '_' + metric
            totals[key + '_median'] = median(r[key] for r in rows)
    return totals


def main():
    parser = ArgumentParser(description=__doc__)
    for name, default in [('before', 'before'), ('after', 'after'), ('reference', '../full'), ('out', 'comparison')]:
        parser.add_argument('--' + name, type=Path, default=default)
    args = parser.parse_args()
    csv.field_size_limit(10_000_000)
    with (args.reference / 'results.csv').open() as stream:
        results = list(csv.DictReader(stream))
    with (args.reference / 'formulas.csv').open() as stream:
        refs = {(r['dataset'], r['method']): r for r in csv.DictReader(stream)}
    costs = [usage(root) for root in (args.before, args.after)]
    names = {r['dataset'] for r in results}
    if not names or len(names) != len(results) or any(set(c) != names for c in costs):
        raise ValueError('Expected one successful paired run per reference dataset')
    args.out.mkdir(exist_ok=True, parents=True)
    with gzip.GzipFile(args.out / 'missing.csv.gz', 'wb', mtime=0) as compressed, \
            io.TextIOWrapper(compressed, encoding='utf-8', newline='') as stream:
        writer = csv.writer(stream)
        writer.writerow(['dataset', 'before_index', 'before_winner', *Entry._fields, 'evidence',
                         'last_id', 'last_step', 'last_stage', 'last_reason', 'last_role', 'vs_new_winner',
                         'delta_rmse', 'vs_new_winner_tolerance'])
        rows = [audit(args, r, refs[r['dataset'], r['method']], writer, costs) for r in results]
    with (args.out / 'summary.csv').open('w', newline='') as stream:
        table = csv.DictWriter(stream, fieldnames=rows[0], lineterminator='\n')
        table.writeheader()
        table.writerows(rows)
    text = json.dumps(summarize(rows), indent=2)
    (args.out / 'summary.json').write_text(text + '\n')
    print(text)


if __name__ == '__main__':
    main()
