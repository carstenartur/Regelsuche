"""Recompute the portfolios in a new directory. No case data is written to the source tree."""
import os,subprocess,sys,shutil
from pathlib import Path
from panels import panels
from stats import load,summarize
from ablate import ablate

HERE=Path(__file__).resolve().parent
PROJECT=HERE.parents[2]
if len(sys.argv) not in (3,4):raise SystemExit('reproduce.py NEW_OUT ERBENCH [cases.tsv]')
out,source=map(lambda p:Path(p).resolve(),sys.argv[1:3])
out.mkdir(parents=True)
if len(sys.argv)==4:shutil.copyfile(sys.argv[3],out/'cases.tsv')
os.chdir(out)
os.environ.update(OPENBLAS_NUM_THREADS='1',PYTHONPATH=os.pathsep.join(map(str,(PROJECT/'scripts/erbench',source/'src'))))
def script(name,*args):
    subprocess.run([sys.executable,'-B',HERE/name,*args],check=True)
if Path('cases.tsv').exists():script('fresh.py',source,'--development')
script('fresh.py',source)
script('../recursive-branches-20261221/create.py')
script('samples.py')
script('confirm.py')
meta=panels()
modules=('core','extension-api','measurement-core','solver-ir','validation','egraph','search','math-algorithms')
cp=os.pathsep.join(['classes']+[str(PROJECT/('regelsuche-'+m)/'target/classes') for m in modules])
Path('classes').mkdir()
subprocess.run(['javac','-proc:none','-cp',cp,'-d','classes',*HERE.glob('*.java')],check=True)
java=['java','-XX:-UsePerfData','-Xmx768m','-XX:ActiveProcessorCount=1','-cp',cp]
for a in ('recursive','strict','adaptive','before'):
    keys=list(meta)
    dest='result-'+a+'.tsv'
    with open(dest,'x') as out:
        subprocess.run([*java,'Batch',a],text=True,input=''.join(meta[k]['line'] for k in keys),stdout=out,check=True)
    assert list(load(dest))==keys
with open('raw.tsv','x') as out:
    subprocess.run([*java,'de.regelsuche.math.algorithms.scientific.Probe'],
                   input=''.join(v['line'] for v in meta.values()),text=True,stdout=out,check=True)
summarize()
ablate(PROJECT/'regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ShiftedFactorCandidates.java',HERE/'Probe.java',cp)
script('noise.py')
# Check displacement on previously solved synthetic cases without publishing their identifiers.
from safety import safety
Path('previous').mkdir()
for generator in ('../recursive-branches-20261221/create.py','../recursive-branches-20261221/confirm.py',
                  '../recursive-branches-20261221/holdout.py','../coupled-subtrees-20261221/synthetic.py'):
    subprocess.run([sys.executable,'-B',HERE/generator],cwd='previous',check=True)
with open('safety-reference.tsv','x') as out:
    subprocess.run([*java,'Batch','recursive'],text=True,input=''.join(v['line'] for v in safety().values()),stdout=out,check=True)
os.environ['CP']=cp
script('safety.py')

script('more.py')
script('extra.py')
