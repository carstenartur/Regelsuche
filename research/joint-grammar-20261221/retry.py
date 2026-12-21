"""Replay paired timeouts with an identical deadline and both variants, no best-of retries."""
import os,subprocess,json
from pathlib import Path
folders={k:d for d in ('control','hold','history','prior','families','blind') if Path(d).is_dir() for k in json.load(open(d+'/manifest.json'))}
failed=set()
for pattern in ('paths?.tsv','joint?.tsv','extra-*.tsv'):
    for path in Path('.').glob(pattern):
        for line in path.read_text().splitlines():
            if line.endswith('\t'): continue
            k,status,*_=line.split('\t')
            if status=='TIME_LIMIT':failed.add(k)
for arm in ('paths','joint','cold'):
    keys=[k for k in sorted(failed) if arm!='cold' or folders[k] in ('control','hold')]
    p=Path('retry-'+arm+'.tsv')
    done=p.read_text().splitlines() if p.exists() else []
    previous={l.split('\t')[0] for l in done}
    lines=[k+'\t'+folders[k]+'/'+k+'.train\t'+folders[k]+'/'+k+'.external\n' for k in keys if k not in previous]
    with p.open('a') as f:
        if lines:subprocess.run(['java','-Xmx300m','-XX:ActiveProcessorCount=1','-XX:-UsePerfData','-cp',os.environ['CP'],'Batch',arm],text=True,input=''.join(lines),stdout=f,check=True)
