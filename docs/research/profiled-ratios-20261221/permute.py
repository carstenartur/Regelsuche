"""Diagnostic only. Exchange columns 0 and 2, using identical labels, after the main trial."""
from pathlib import Path
import struct
Path('permuted').mkdir(exist_ok=True)
with open('permuted.list','w') as lines:
 for row in Path('trial.list').read_text().splitlines():
    k,a,b=row.split('\t')
    if not k.startswith(('trial/deep-','trial/third-')):continue
    for p in (a,b):
        data=Path(p).read_bytes()
        n,d=struct.unpack('>ii',data[:8])
        assert d==3 and len(data)==8+32*n
        with open(p.replace('trial/','permuted/'),'wb') as out:
            out.write(data[:8])
            for x,y,z,t in struct.iter_unpack('>dddd',data[8:]):
                out.write(struct.pack('>dddd',z,y,x,t))
    print(row.replace('trial/','permuted/'),file=lines)
