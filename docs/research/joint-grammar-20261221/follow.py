from pathlib import Path
import sys,subprocess,os,json,hashlib
for arm in ['paths','joint','cold']:
    lines=[]
    for folder in (['hold','control'] if arm=='cold' else ['hold']):
        for k,r in json.load(open(folder+'/manifest.json')).items():
            files=[Path(folder,k+'.'+name) for name in ('train','external')]
            for p in files:assert hashlib.sha256(p.read_bytes()).hexdigest()==r[p.suffix[1:]]
            lines.append(k+'\t'+'\t'.join(map(str,files))+'\n')
    dest=Path('extra-'+arm+'.tsv')
    existing=dest.read_text().splitlines() if dest.exists() else []
    assert [l.split('\t')[0] for l in existing]==[l.split('\t')[0] for l in lines[:len(existing)]]
    lines=lines[len(existing):]
    if not lines: continue
    with dest.open('a') as stream:
        subprocess.run(['java','-Xmx384m','-XX:ActiveProcessorCount=1','-XX:-UsePerfData','-cp',os.environ['CP'],'Batch',arm],text=True,input=''.join(lines),stdout=stream,check=True)
