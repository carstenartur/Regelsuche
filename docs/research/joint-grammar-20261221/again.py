from pathlib import Path
import sys,subprocess,os,json
folders={k:d for d in ('check','control','hold','history','prior','families','blind') if Path(d).is_dir() for k in json.load(open(d+'/manifest.json'))}

for arm in (sys.argv[1:] or ('paths','joint','early','earlyCold')):
    paths=[Path('check-'+arm+'.tsv')]
    if arm=='early':paths+=sorted(Path('.').glob('early?.tsv'))
    lines=[]
    for p in paths:
        for line in p.read_text().splitlines():
            k,status,*_=line.split('\t')
            if status=='TIME_LIMIT':
                lines.append(k+'\t'+folders[k]+'/'+k+'.train\t'+folders[k]+'/'+k+'.external\n')
    if lines:
        with open('again-'+arm+'.tsv','w') as stream:
            subprocess.run(['java','-Xmx300m','-XX:ActiveProcessorCount=1','-XX:-UsePerfData','-cp',os.environ['CP'],'Batch',arm],text=True,input=''.join(lines),stdout=stream,check=True)
