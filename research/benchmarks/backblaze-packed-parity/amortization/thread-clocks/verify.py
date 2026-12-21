"""Validate clock-probe exports, treating JDK 21 as the older proc control."""
import csv
from pathlib import Path
import statistics
import sys

root = Path(sys.argv[1])


def require(condition, message):
    if not condition:
        raise ValueError(message)


def records(name):
    with (root / name).open(newline='', encoding='utf8') as stream:
        return [list(map(int, row)) for row in csv.reader(stream)]


versions = {21, 25, 27, 28}
for name, rounds, modes in [('samples.csv', 5, [0, 1]), ('update.csv', 3, [0, 20000])]:
    rows = records(name)
    expected = {(jdk, r, m) for jdk in versions for r in range(rounds) for m in modes}
    require(len(rows) == len(expected) and {tuple(row[:3]) for row in rows} == expected, name)
    for row in rows:
        require(row[3] > 0 and all(v >= 0 for v in row), str(row))
        if name == 'samples.csv':
            require(len(row) == 11 and row[7] == 0 and 0 < row[6] <= row[3], str(row))
            if row[0] != 21 or row[2] == 1:
                require(row[4] == row[5] == 0, 'outside Linux clock bracket')
        else:
            require(len(row) == 9 and 0 < row[4] <= row[3], str(row))
    if name == 'samples.csv':
        print(sum(row[3] for row in rows if row[0] != 21 and row[2] == 0), 'user brackets')
    else:
        for jdk in sorted(versions):
            print(jdk, statistics.median(row[6] for row in rows
                                        if row[0] == jdk and row[2] == 20000), 'ns')

with (root/'timeline.csv').open(newline='', encoding='utf8') as stream:
    next(stream)
    series = [list(map(int, row)) for row in csv.reader(stream)]
require(len(series) == 4*3*801, 'timeline incomplete')
for jdk in versions:
    for trial in range(1, 4):
        trace = [row[2:] for row in series if row[:2] == [jdk, trial]]
        require(len(trace) == 801, 'unexpected pass length')
        for col in zip(*trace):
            require(list(col) == sorted(col) and col[-1] > 0, 'invalid timeline')
