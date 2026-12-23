"""Cross-check JFR compiler IDs against HotSpot LogCompilation, export selected records."""
from analyze import write, versions, read
import csv
import json
from pathlib import Path
import xml.etree.ElementTree as ET

def export():
    tables=[]
    events=[]
    alloc=[]
    for v in versions:
        root=Path(str(v))
        r=json.loads((root/'setup.json').read_text())[0]
        for fork,(times,b) in enumerate(zip(r['primaryMetric']['rawData'], r['secondaryMetrics']['gc.alloc.rate.norm']['rawData']),1):
            assert len(times)==len(b)==6
            tables.append([v,fork,*times,*b])
        for i,row in enumerate(list(csv.reader((root/'alloc.csv').open()))[1:]):
            alloc.append([v,i//2+1,*row])
        for seed in range(9101,9104):
            path=root/f'jfr{seed}'
            ids={}
            for _,el in ET.iterparse(path.with_suffix('.xml')):
                if el.tag=='nmethod':
                    ids[el.get('compile_id')]=el.get('method','').replace(' ','.')
                el.clear()
            for row in list(csv.reader(path.with_suffix('.csv').open()))[1:]:
                if row[0]=='jdk.Compilation':
                    assert ids[row[5]].startswith(row[4]+'.'),row
                events.append([v,seed,*row])
    write('events.csv','jdk seed kind start_ns end_ns through_call method compile_id level osr reason',events)
    write('tables.csv','jdk fork '+' '.join(f'{metric}{i}' for metric in ('us','bytes_per_op') for i in range(1,7)),tables)
    write('alloc.csv','jdk repetition encoder first_bytes warm_8192_bytes',alloc)

if __name__=='__main__':
    import sys
    if '--extract' in sys.argv:
        export()
    from statistics import mean,median
    for v in versions:
        tab=[x for x in read('tables.csv') if int(x[0])==v]
        assert len(tab)==3
        print(v,'table build us, B',*[median(mean(map(float,r[i:i+6])) for r in tab) for i in (2,8)])
        for name in ['Packed','CompactPREFERRED']:
            a=[r for r in read('alloc.csv') if int(r[0])==v and r[2]==name]
            assert len(a)==3
            print(name,'first B',median(int(r[3]) for r in a),'warm B/op',[int(r[4])/8192 for r in a])
        for seed in range(9101,9104):
            a=[r[2:] for r in read('events.csv') if int(r[0])==v and int(r[1])==seed]
            assert len([r for r in a if r[0]=='interval'])==129
            print(v,seed,'run events',[(r[0],r[3],r[6:]) for r in a if r[4]=='tuning.CompactPREFERRED.run'])
