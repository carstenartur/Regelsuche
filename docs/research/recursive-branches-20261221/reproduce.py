"""Recompute all arms with the shipped implementation. Run from a clean output directory."""
import os,subprocess,sys,shutil
from pathlib import Path
from panels import panels
from analyze import read,summarize,arms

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
script('../coupled-subtrees-20261221/synthetic.py')
for s in ('create.py','confirm.py','holdout.py'):script(s)
meta=panels()
lines=''.join(v['line'] for v in meta.values())
modules=('core','extension-api','measurement-core','solver-ir','validation','egraph','search','math-algorithms')
cp=os.pathsep.join(['classes']+[str(PROJECT/('regelsuche-'+m)/'target/classes') for m in modules])
Path('classes').mkdir()
subprocess.run(['javac','-proc:none','-cp',cp,'-d','classes',*HERE.glob('*.java')],check=True)
java=['java','-XX:-UsePerfData','-Xmx768m','-XX:ActiveProcessorCount=1','-cp',cp]
for a in arms:
    dest='selected-'+a+'.tsv'
    with open(dest,'x') as out:
        subprocess.run([*java,'Batch',a],text=True,input=lines,stdout=out,check=True)
    assert list(read(dest))==list(meta)
with open('raw.tsv','x') as out:
    subprocess.run([*java,'de.regelsuche.math.algorithms.scientific.Probe'],input=lines,text=True,stdout=out,check=True)
summarize()
