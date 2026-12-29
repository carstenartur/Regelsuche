"""Store portable JSON (omit executable path) and filtered measurements."""
from pathlib import Path
import gzip
import json
import sys

timing, profile, probe, dest = map(Path,sys.argv[1:5])
dest.mkdir(exist_ok=True)
runs=[(timing,'timing',10,[28,32,48,64]),(profile,'gc',3,[28,64])]
if len(sys.argv)>5:
    midpoint=Path(sys.argv[5])
    runs.append((midpoint,'midpoint',10,[40]))
    (dest/'midpoint-stat.txt').write_bytes((midpoint/'stat.txt').read_bytes())
for path,name,blocks,lengths in runs:
    data = []
    for block in range(blocks):
        for n in lengths:
            for arm in ['default','packed']:
                obj, = json.loads((path/f'{block}-{n}-{arm}.json').read_text())
                assert obj['params']=={'calls':str(n),'arm':arm}
                obj.pop('jvm',None)
                obj['block']=block
                data.append(obj)
    (dest/(name+'.json.gz')).write_bytes(gzip.compress(json.dumps(data).encode(),mtime=0))
for p in [profile/'thread.csv',profile/'samples.csv']:
    (dest/(p.name+'.gz')).write_bytes(gzip.compress(p.read_bytes(),mtime=0))
for p in [probe/'probe.txt',timing/'stat.txt']:
    (dest/p.name).write_bytes(p.read_bytes())
