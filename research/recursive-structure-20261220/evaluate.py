"""Audit paired outcomes. External values are read only after the Java fits."""
import collections
import csv
from pathlib import Path
import math
import struct
from subset import meta, methods, sets, stages, failed, read


def load(name, count, individual=False):
    data = {}
    for i in range(count):
        with Path(f'{name}{i}.tsv').open() as stream:
            for fields in csv.reader(stream, delimiter='\t'):
                assert len(fields) == (10 if individual else 9), fields[:2]
                key = fields.pop(0)
                if individual:
                    key = (key, fields.pop(0))
                status, model, passed, err, sources, hits, direct, formula = fields
                assert key not in data and passed in ('true','false')
                data[key] = dict(status=status, model=model, passed=int(passed=='true'),
                                 error=float(err), hits=int(hits)>0, expression=formula)
    return data


def write(path, rows):
    with open(path, 'w', newline='') as stream:
        writer = csv.DictWriter(stream, fieldnames=rows[0], delimiter='\t', lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)


def zeros(panel, key):
    blob = Path(panel, key+'.external').read_bytes()
    n, d = struct.unpack_from('>ii',blob)
    return all(abs(t[-1]) <= 1e-8 + 1e-6 * abs(t[-1]) for t in struct.iter_unpack('>'+str(d+1)+'d', blob[8:]))


base = load('StructureReconstructionCandidates',3)
full = load('extended',3)
single = load('single',2,True)
stage = {(r['key'],r['method']):r for r in stages()}
all_meta = {k:dict(panel=p, **v) for p,d in meta.items() for k,v in d.items()}
assert base.keys() == full.keys() == all_meta.keys()
valid = {k for k in base if base[k]['status']!='UNSUPPORTED_WIDTH'}
assert valid == {k for k in full if full[k]['status']!='UNSUPPORTED_WIDTH'}
assert len(valid) == 987 and len(stage) == 6 * len(valid)
assert all(r['status'] in ('COMPLETED','EVALUATION_LIMIT') for r in stage.values())
tested = (failed | sets['independent'] | sets['clean'] | sets['noise']) & valid
assert set(single)=={(k,m) for k in tested for m in methods[:-1] if int(stage[k,m]['proposals'])}
print('Statuses',*[collections.Counter(v['status'] for v in group.values()) for group in (base,full,single)])
pairs = []
for k in sorted(all_meta):
    a,b = base[k],full[k]
    entry = all_meta[k]
    item = dict(key=k, panel=entry['panel'], group=entry['group'], seed=entry['seed'],
                in444=int(k in failed), valid=int(k in valid), zero=int(zeros(entry['panel'],k)),
                before=a['passed'], after=b['passed'], delta=b['passed']-a['passed'],
                rankBefore=a['hits'],rankAfter=b['hits'],statusBefore=a['status'],statusAfter=b['status'],
                oldError=a['error'],newError=b['error'],chosen=b['model'])
    for m in methods:
        if k not in tested:
            continue
        r = stage[k,m]
        item[m+'_proposals'] = int(r['proposals'])
        item[m+'_hits'] = int(r['rankedHits'])
        item[m+'_selected'] = (full[k] if m=='ALL' else single.get((k,m),a))['passed']
    pairs.append(item)
fields = set().union(*(r.keys() for r in pairs))
for r in pairs:
    for key in sorted(fields-r.keys()):
        r[key]=''
write('pairs.tsv',pairs)
if failed:
    write('cases-444.tsv',[r for r in pairs if r['in444']])
summary=[]
for label,ids in sets.items():
    rs = [r for r in pairs if r['key'] in ids and r['valid']]
    for m in (methods if label!='development' else ['ALL']):
        def value(r):
            return r['after'] if m=='ALL' else r[m+'_selected']
        diff = [value(r)-r['before'] for r in rs]
        fam = collections.Counter()
        for r,v in zip(rs,diff):
            fam[r['group']] += v
        count = lambda field: sum(int(stage[r['key'],m][field])>0 for r in rs)
        summary.append(dict(panel=label, method=m, cases=len(rs), returned=count('proposals'),
                raw=count('rawHits'), fitted=count('fittedHits'), ranked=count('rankedHits'),
                before=sum(r['before'] for r in rs), after=sum(value(r) for r in rs),
                gained=diff.count(1), lost=diff.count(-1), positive=sum(v>0 for v in fam.values()),
                negative=sum(v<0 for v in fam.values())))
    nz = [r for r in rs if not r['zero']]
    print(label,'without zero',len(nz),sum(r['before'] for r in nz),sum(r['after'] for r in nz),
          'ranked',sum(r['rankBefore'] for r in rs),sum(r['rankAfter'] for r in rs))
    print('error',collections.Counter('equal' if r['oldError']==r['newError'] or
          math.isnan(r['oldError']) and math.isnan(r['newError']) else 'better'
          if r['newError']<r['oldError'] else 'worse/undefined' for r in rs))
write('aggregate.tsv',summary)
for r in pairs:
    if r['delta']:
        print('change',r['panel'],all_meta[r['key']].get('task',r['group']),r['seed'],r['delta'],r['in444'],r['zero'])
for label,ids in sets.items():
    rs = [r for r in pairs if r['key'] in ids and r['valid']]
    complete = [r for r in rs if r['statusBefore']==r['statusAfter']=='COMPLETED']
    print(label,'complete pairs',len(complete),sum(r['before'] for r in complete),sum(r['after'] for r in complete),
          'selected',sum('recursive_structure_' in r['chosen'] for r in rs))
    print('hit transitions',collections.Counter((r['rankBefore'],r['rankAfter']) for r in rs))
for name in sorted({v['group'] for v in meta['synthetic'].values()}):
    rs=[r for r in pairs if r['group']==name and r['key'] in sets['clean']]
    print(name,sum(r['before'] for r in rs),sum(r['after'] for r in rs),[sum(r[m+'_selected'] for r in rs) for m in methods[:-1]])
