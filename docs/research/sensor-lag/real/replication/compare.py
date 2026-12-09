"""Check that the only changes are newly accepted estimates and print aggregate counts."""
import csv


def read(name):
    with open(name) as f:
        return list(csv.DictReader(f, delimiter='\t'))


old, new = read('strict.tsv'), read('current.tsv')
if len(old) != 432 or len(new) != 432:
    raise ValueError('Incomplete study')
for a, b in zip(old, new):
    if any(a[k] != b[k] for k in ('record', 'window', 'case', 'offset', 'pearson')):
        raise ValueError('Unpaired inputs or changed raw estimate')
    if a['sensor'] != '-' and a['sensor'] != b['sensor']:
        raise ValueError('Previously issued estimate changed')
strict, current = read('strict-summary.tsv'), read('current-summary.tsv')
print(*strict[0].keys(), sep='\t')
for a,b in zip(strict,current):
    if a['method'] == 'pearson':
        if a != b:
            raise ValueError('Raw comparison changed')
        print(*a.values(), sep='\t')
    else:
        a['method'], b['method'] = 'strict', 'corroborated'
        print(*a.values(), sep='\t')
        print(*b.values(), sep='\t')
