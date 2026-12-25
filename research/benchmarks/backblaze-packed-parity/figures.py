"""Run with Python 3 from any directory to redraw the two review figures."""
import csv
from pathlib import Path

HERE = Path(__file__).resolve().parent
DATA = HERE / 'amortization/factors/phases/variants/direct/data/summary.csv'
with DATA.open(encoding='utf-8', newline='') as stream:
    rows = {(r['mode'], r['variant'], int(r['calls'])): r
            for r in csv.DictReader(stream) if r['jdk'] == '25' and r['kib'] == '4'}


def label(x, y, value, size=18, anchor='start', color='#142e46'):
    return (f'<text x="{x}" y="{y}" text-anchor="{anchor}" font-size="{size}" '
            f'fill="{color}">{value}</text>')


def save(name, title, parts):
    svg = ['<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 820 246" '
           'width="820" height="246" font-family="DejaVu Sans, sans-serif">',
           f'<title>{title}</title>', '<rect width="820" height="246" fill="#f5f8fb"/>',
           label(22, 34, title, 23), *parts, '</svg>']
    (HERE / name).write_text('\n'.join(svg) + '\n', encoding='utf-8')


series = [('default', 'Backblaze default', '#466181'),
          ('direct', 'Direct packing', '#006f66'),
          ('xor', 'XOR search', '#984709')]
bars = []
for i, (key, name, color) in enumerate(series):
    us = float(rows['ready', key, 1]['us'])
    y = 55 + i * 50
    width = round(7 * us)
    bars += [label(22, y + 22, name),
             f'<rect x="208" y="{y}" width="{width}" height="30" fill="{color}"/>',
             label(220 + width, y + 22, f'{us:.2f} µs')]
bars.append(label(22, 228, 'JDK 25   /   17 + 3 shards   /   4 KiB per shard   /   Median of seven JVM medians', 16))
save('ready.svg', 'Time for one encode after setup', bars)

cells = [label(22, 76, 'Calls per batch')]
for i, (key, name, color) in enumerate(series[1:]):
    y = 91 + i * 52
    cells.append(label(22, y + 28, name))
    for j, calls in enumerate([1, 2, 4, 8, 16, 24, 32, 64]):
        x = 196 + j * 76
        if not i:
            cells.append(label(x + 35, 76, calls, 18, 'middle'))
        row = rows['series', key, calls]
        wins = int(row['wins_default'])
        assert int(row['blocks']) == 7
        bg, fg = (color, 'white') if wins >= 4 else ('#dfe7ef', '#142e46')
        cells += [f'<rect x="{x}" y="{y}" width="70" height="42" rx="4" fill="{bg}"/>',
                  label(x + 35, y + 28, f'{wins}/7', 18, 'middle', fg)]
cells.append(label(22, 226, 'JDK 25   /   4 KiB per shard   /   Dark cells mark a majority of paired wins.', 16))
save('batches.svg', 'How often did setup plus encoding beat the Backblaze default?', cells)
