"""Export raw timing data and relevant JIT lines without workspace paths."""
from pathlib import Path
import sys, gzip, json, re
src, dest = map(Path,sys.argv[1:])
dest.mkdir(exist_ok=True)
def write(name,s):
    (dest/name).write_bytes(gzip.compress(s.encode(),mtime=0))
for mode in ('trace','plain','original','touch','demand'):
    header='fork,mode,phase,trial,n,pos,arm,ns,cpu,jit_ms,pre,post'
    if mode in ('touch','demand'): header+=',minor,major'
    rows=[(src/f'{mode}-{i}.csv').read_text() for i in range(8)]
    assert all(len(s.splitlines())==640 for s in rows)
    write(mode+'.csv.gz',header+'\n'+''.join(rows))
for mode in ('trace','plain'):
    lines=['run,uptime_ms,id,entry']
    for i in range(8):
        for line in (src/f'{mode}-{i}.log').read_text().splitlines():
            if not re.search('qualification[.]|de[.]regelsuche|com[.]backblaze|java.util.BitSet::',line):continue
            m=re.match(r'\[(\d+)ms\]\s+(\d+)\s+(.*)',line)
            if m:
                lines.append(f'{mode}-{i},{m[1]},{m[2]},"{m[3]}"')
    write(mode+'-jit.csv.gz','\n'.join(lines)+'\n')
    events=(src/'events.csv').read_text().splitlines()
    write(mode+'-events.csv.gz','\n'.join([events[0]]+[x for x in events if x.startswith(mode+'-')])+'\n')
j=json.loads((src/'jmh.json').read_text())
for row in j: row.pop('jvm',None)
(dest/'jmh.json').write_text(json.dumps(j,indent=2)+'\n')
