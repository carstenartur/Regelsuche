"""Portable JMH data export. Keep the full ordered vector of measurements."""
import gzip
import json
from pathlib import Path
import shutil
import sys

source,target=map(Path,sys.argv[1:3])
target.mkdir(exist_ok=True)
for suite in sys.argv[3:] or ['results','fixed','gc','changing']:
    records=[]
    for p in sorted((source/suite).glob('*.json')):
        item,=json.loads(p.read_bytes())
        block,variant=p.stem.split('-')
        assert item['params']['variant']==variant
        assert int(item['params'].get('block',block))==int(block)
        item['block']=int(block)
        item.pop('jvm',None)
        records.append(item)
    assert len(records)=={'results':70,'fixed':70,'gc':21,'changing':30}[suite]
    (target/(suite+'.json.gz')).write_bytes(gzip.compress(json.dumps(records).encode(),mtime=0))
shutil.copyfile(source/'footprint.csv',target/'footprint.csv')
