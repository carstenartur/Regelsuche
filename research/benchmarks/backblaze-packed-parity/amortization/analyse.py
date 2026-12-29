"""Validate all forks and export medians and empirical batch comparisons."""
from pathlib import Path
import sys
import math
import pandas as pd

if not __debug__:
    raise RuntimeError('Run without -O so validation is enabled')
root = Path(sys.argv[1])
raw = pd.read_csv(root / 'raw.csv')
sizes = [4**i for i in range(4, 13)]
keys = ['jdk', 'fork', 'size', 'test', 'n']
assert set(raw.jdk) == {25, 27, 28} and set(raw.fork) == {0, 1, 2}
assert raw.notna().all().all() and (raw.n > 0).all()
assert not raw.duplicated(keys + ['trial']).any()
assert (raw.bytes >= 0).all() and (raw[raw.test != 'graph'].ns > 0).all()
raw['per_call'] = raw.ns / raw.n
raw['alloc'] = raw.bytes / raw.n
records, totals, pools, costs = [], [], [], []


def trials(frame, name, count):
    part = frame[frame.test == name]
    assert sorted(part.trial) == list(range(count)), (name, count, part)
    return part.median(numeric_only=True)


for jdk in [25, 27, 28]:
    for fork in range(3):
        data = raw[(raw.jdk == jdk) & (raw.fork == fork)]
        assert set(data['size']) == {0, *sizes}
        build = trials(data, 'build', 31)
        first = trials(data, 'first', 1)
        graph = trials(data, 'graph', 1)
        costs.append([jdk, fork, first.ns, build.ns, build.bytes, graph.bytes])
        for size in sizes:
            group = data[data['size'] == size]
            a, b = [trials(group, 'warm'+k, 5) for k in '01']
            delta = a.per_call - b.per_call
            predicted = math.floor(build.ns/delta)+1 if delta > 0 else None
            batches = group[group.test.str.startswith('batch')]
            calls = sorted(batches.n.unique())
            assert calls[0] == 1
            required = {256: [256,1024,4096], 1024: [32,64,128,256,512],
                        4096: [2,4,8,12,16,20,24,32,48,64,128],
                        16384: [2,3,4,6,8,12,16], 65536: [2,3,4]}
            assert set(required.get(size, [])) <= set(calls)
            if predicted and predicted <= 4096:
                assert predicted in calls
            for n in calls:
                pair = batches[batches.n == n]
                x, y = [trials(pair, 'batch'+k, 3 if size >= 4194304 else 7) for k in '01']
                totals.append([jdk, fork, size, n, x.ns, y.ns, x.ns/y.ns])
            records.append([jdk, fork, size, a.per_call, b.per_call, a.per_call/b.per_call,
                            a.alloc, b.alloc, predicted])
        for plans in (1, 16, 256):
            x, y = [trials(data, f'pool{plans}_'+k, 7) for k in '01']
            pools.append([jdk, fork, plans, x.per_call, y.per_call, y.ns/x.ns])


def export(name, rows, labels):
    frame = pd.DataFrame(rows, columns=labels.split())
    frame.to_csv(root / (name+'.csv'), index=False, float_format='%.6f')
    return frame


setup = export('setup', costs, 'jdk fork first_ns build_ns build_alloc_B graph_B')
pool = export('pool', pools, 'jdk fork plans single_ns rotating_ns relative_time')
warm = export('steady', records, 'jdk fork size stock_ns packed_ns speed stock_B packed_B predicted')
batch = export('batches', totals, 'jdk fork size n stock_ns packed_ns speed')
summary = []
for (jdk, size), g in warm.groupby(['jdk','size']):
    same = batch[(batch.jdk == jdk) & (batch['size'] == size)]
    common = same.groupby('n').speed.agg(['count','min','median','max'])
    common = common[common['count'] == 3]
    losses = common[common['max'] <= 1]
    wins = common[common['min'] > 1]
    # Require a win at this and every larger shared sample.
    last_uncertain = common[common['min'] <= 1].index.max()
    stable = wins if pd.isna(last_uncertain) else wins[wins.index > last_uncertain]
    summary.append([jdk, size, g.stock_ns.median(), g.packed_ns.median(), g.speed.min(),
                    g.speed.median(), g.speed.max(), g.predicted.count(),
                    g.predicted.median() if g.predicted.count() == 3 else None,
                    losses.index.max(), stable.index.min(), common.index.max()])
export('overview', summary, 'jdk size stock_ns packed_ns low speed high finite predicted last_loss first_consistent_win max_common_n')

# Compare at each fork's own prediction, without interpolating batch times.
paired = warm.merge(batch, on=['jdk', 'fork', 'size'], suffixes=('_warm', '_batch'))
paired = paired[paired.n == paired.predicted]
paired[['jdk','fork','size','n','stock_ns_batch','packed_ns_batch','speed_batch']].to_csv(
    root/'at_prediction.csv', index=False, float_format='%.6f')
print(f'{len(raw)} records, {len(totals)} paired batch medians, '
      f'{(paired.speed_batch > 1).sum()} of {len(paired)} wins at the predicted count')
