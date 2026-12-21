from panels import *
import subprocess,os
def safety():
    rows={}
    for d in ('novel','synthetic','holdout','confirm'):
        folder=Path('previous',d)
        for k,v in json.loads((folder/'manifest.json').read_text()).items():
            if d=='synthetic' and v['panel']!='outside':continue
            if d=='novel' and v['panel'] in ('product','offset','noise'):continue
            paths=[folder/(k+'.'+s) for s in ('train','external')]
            for p in paths:assert hashlib.sha256(p.read_bytes()).hexdigest()==v[p.suffix[1:]]
            rows[k]=dict(v,folder=str(folder),line=k+'\t'+'\t'.join(map(str,paths))+'\n')
    assert len(rows)==116 and not rows.keys()&panels().keys()
    return rows

if __name__=='__main__':
    rows=safety()
    wanted={r.split('\t')[0] for r in Path('safety-reference.tsv').read_text().splitlines() if r.split('\t')[3]=='true'}
    assert wanted<=rows.keys()
    with open('safety-before.tsv','x') as out:
        subprocess.run(['java','-XX:-UsePerfData','-Xmx768m','-XX:ActiveProcessorCount=1','-cp',os.environ['CP'],'Batch','before'],
                       input=''.join(rows[k]['line'] for k in sorted(wanted)),text=True,stdout=out,check=True)
