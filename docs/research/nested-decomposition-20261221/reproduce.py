"""Generate panels and run paired searches in a new directory. All observations stay local."""
import concurrent.futures
import csv
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys

HERE = Path(__file__).resolve().parent
PROJECT = HERE.parents[2]


def main():
    if len(sys.argv) not in (3,4):
        raise SystemExit("python reproduce.py OUTPUT ERBENCH [CASES_TSV]")
    out, source = map(lambda v: Path(v).resolve(),sys.argv[1:3])
    out.mkdir(parents=True)
    if len(sys.argv) == 4:
        shutil.copyfile(sys.argv[3],out/'cases.tsv')
    os.chdir(out)
    for p in ('chain','balanced','confirmation','classes'):
        Path(p).mkdir()
    env = dict(os.environ, OPENBLAS_NUM_THREADS='1',
               PYTHONPATH=os.pathsep.join(map(str,(PROJECT/'scripts/erbench',source/'src'))))
    for folder,script,extra in [('.','erbench_panel.py',[source,'--development']),
                                ('.','erbench_panel.py',[source]),('.','synthetic.py',[]),
                                ('confirmation','erbench_panel.py',[source]),
                                ('confirmation','synthetic.py',[]),('chain','probe.py',[])]:
        subprocess.run([sys.executable,HERE/folder/script,*extra],cwd=folder,env=env,check=True)
    modules=('core','extension-api','measurement-core','solver-ir','validation','egraph','search','math-algorithms')
    cp=os.pathsep.join(['classes']+[str(PROJECT/('regelsuche-'+m)/'target/classes') for m in modules])
    subprocess.run(['javac','-proc:none','-cp',cp,'-d','classes',*HERE.glob('*.java')],check=True)
    java=['java','-XX:-UsePerfData','-Xmx768m','-XX:ActiveProcessorCount=1','-cp',cp]

    def tasks(*names):
        lines=[]
        for name in names:
            folder=Path(name)
            data=json.loads((folder/'manifest.json').read_text(encoding='utf-8'))
            for k,case in data.items():
                paths=[folder/(k+'.'+s) for s in ('train','external')]
                for path in paths:
                    if hashlib.sha256(path.read_bytes()).hexdigest()!=case[path.suffix[1:]]:
                        raise ValueError(f'Unexpected data for {k}')
                lines.append(k+'\t'+'\t'.join(map(str,paths))+'\n')
        return lines

    initial=tasks('independent','synthetic','development')
    check=tasks('confirmation/synthetic','confirmation/independent')
    probe=tasks('chain/probe')
    all_rows=check+initial
    assert len({l.split('\t')[0] for l in all_rows+probe})==1296

    def stage(dest,lines,*options):
        with open(dest,'x') as stream:
            subprocess.run([*java,'de.regelsuche.math.algorithms.scientific.Methods',*options],
                           input=''.join(lines),text=True,stdout=stream,check=True)

    def paired(prefix,arm,lines,workers=3):
        def run(j):
            with open(prefix+str(j)+'.tsv','x') as stream:
                subprocess.run([*java,'Batch',arm],input=''.join(lines[j::workers]),text=True,
                               stdout=stream,check=True)
        with concurrent.futures.ThreadPoolExecutor(workers) as pool:
            list(pool.map(run,range(workers)))

    stage('methods.tsv',initial,'all','flat','unary','noRatio')
    stage('balanced/methods.tsv',all_rows,'balanced')
    stage('chain/remaining.tsv',all_rows,'chain')
    stage('chain/results.tsv',probe,'chain')
    paired('extended','extended',initial)
    paired('nested','first',initial)
    paired('balanced/extended','extended',check)
    paired('balanced/first','first',check)
    paired('balanced/nested','nested',all_rows)
    for arm in ['extended','nested','chain']:
        paired('chain/'+arm,arm,probe,2)
    with open('chain/remaining.tsv') as stream:
        active={r['key'] for r in csv.DictReader(stream,delimiter='\t') if int(r['proposals'])}
    paired('chain/addition','chain',[l for l in all_rows if l.split('\t')[0] in active],2)
    for script in ('stats.py','final.py'):
        subprocess.run([sys.executable,'-B',HERE/script],check=True)


if __name__=='__main__':
    main()
