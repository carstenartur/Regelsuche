"""Reproduce the three arms with one JVM per arm, a fresh output directory and fixed input hashes."""
from pathlib import Path
import os,subprocess,sys,shutil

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
script('synthetic.py')
script('stress.py')
from panels import panels,arms
from reconcile import parse
meta=panels()
lines=''.join(v['line'] for v in meta.values())
modules=('core','extension-api','measurement-core','solver-ir','validation','egraph','search','math-algorithms')
cp=os.pathsep.join(['classes']+[str(PROJECT/('regelsuche-'+m)/'target/classes') for m in modules])
os.environ['CP']=cp
Path('classes').mkdir()
subprocess.run(['javac','-proc:none','-cp',cp,'-d','classes',*HERE.glob('*.java')],check=True)
java=['java','-XX:-UsePerfData','-Xmx768m','-XX:ActiveProcessorCount=1','-cp',cp]
for a in arms:
    result=subprocess.run([*java,'Batch',a],text=True,input=lines,stdout=subprocess.PIPE,check=True)
    assert list(parse(result.stdout.splitlines(True)))==list(meta)
    Path(a+'-full-0.tsv').write_text(result.stdout)
script('reconcile.py')
with open('probe.tsv','x') as out:
    subprocess.run([*java,'de.regelsuche.math.algorithms.scientific.Probe'],input=lines,text=True,stdout=out,check=True)
script('summarize.py')
