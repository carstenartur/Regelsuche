"""Aggregate timing estimates in sample periods. Input measurements are never copied."""
import csv
import math
from statistics import median
import sys

with open(sys.argv[1]) as file:
    rows = list(csv.DictReader(file, delimiter='\t'))
index = {(r['case'], int(r['record']), int(r['window'])): r for r in rows}
assert len(rows) == len(index) == 432
print('case\tmethod\tn\testimates\tscored\twithin_one_sample\tmedian_abs_error\tmax_abs_error')
for scenario in ('native','copy','pair','spike_copy','spike_pair','unrelated'):
    for method in ('pearson','sensor'):
        emitted, error = 0, []
        for record in range(100, 106):
            for window in range(12):
                r = index[scenario,record,window]
                d = int(r['offset'])
                assert d == (0 if scenario in ('native','unrelated') else (-19,7,19,-7)[window % 4])
                if r[method] == '-':
                    continue
                lag = float(r[method])
                assert math.isfinite(lag) and abs(lag) <= 36.000001
                emitted += 1
                if scenario in ('native','unrelated'):
                    continue
                if scenario.endswith('pair'):
                    base = index['native',record,window][method]
                    if base == '-':
                        continue
                    lag -= float(base)
                error.append(abs(lag-d))
        valid = sum(e <= 1 + 1e-8 for e in error)
        values = (len(error), valid, f'{median(error):.6f}', f'{max(error):.6f}') if error else ('-',)*4
        print(scenario, method, 72, emitted, *values, sep='\t')
