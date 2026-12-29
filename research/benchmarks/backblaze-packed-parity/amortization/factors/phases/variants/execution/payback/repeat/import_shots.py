"""Convert JMH JSON files and external setup logs to portable CSV."""
from pathlib import Path
import json
import re
import sys
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from collect import pairs, write, sizes, c2


def collect(root, dest):
    dest.mkdir(exist_ok=True)
    records, builds = [], []
    for b in range(10,16):
        for k in sizes:
            p = root/f'{b}-{k}'
            run, = json.loads(p.with_suffix('.json').read_text())
            if not {'-Xms256m','-Xmx256m','-XX:+UseG1GC','-XX:ActiveProcessorCount=2'}.issubset(run['jvmArgs']):
                raise ValueError(f'wrong runtime settings at {p}')
            costs = [json.loads(p.with_suffix(t).read_text()) for t in ('.build','.hit')]
            a,h = costs
            if (a['hit'] or not h['hit'] or any(a[x]!=h[x] for x in ('key','sha256','size','folder'))
                    or not 0<h['total']<a['total']):
                raise ValueError(f'bad setup at {p}')
            runs = list(pairs(p,b,k))
            # Verify every archived score against the printed shot and its arm order.
            log = p.with_suffix('.log').read_text()
            printed = re.findall(r'Iteration\s+(\d+):\s*([\d.]+) us/op',log)
            if len(printed)!=2*len(runs) or 'Benchmark result is saved' not in log:
                raise ValueError(p)
            for i,(idx,value) in enumerate(printed):
                r = runs[i//2]
                if int(idx)!=i+1 or float(value)!=r[5+(b+i//2+i)%2]:
                    raise ValueError((p,i))
            records.extend(runs)
            builds.append([b,k,a['key'],a['sha256'],a['size'],a['discover'],a['emit'],a['javac'],
                           a['total'],h['total'],*c2(p)])
    if len({(r[2],r[3]) for r in builds})!=1:
        raise ValueError('inconsistent classes')
    write(dest,'costs.csv','block kib key sha256 bytes discover_ns emit_ns javac_ns build_ns hit_ns rows first_s last_s',builds)
    write(dest,'shots.csv','block kib pair packed_first calls packed_us vector_us',records)


if __name__=='__main__':
    collect(*map(Path,sys.argv[1:]))
