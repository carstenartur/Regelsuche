import os,sys,struct,csv,re,signal,json,multiprocessing as mp
from pathlib import Path
sys.path[:0]=['py','repo/scripts/erbench','author/src']
import numpy as np
from equations import expression,submission_expression
from metrics import recovery
import sympy as sp
def timeout(*args): raise TimeoutError
def work(args):
 name,task,pred=args
 signal.signal(signal.SIGALRM,timeout)
 signal.alarm(12)
 try:
  buf=Path(name+'.external').read_bytes()
  n,d=struct.unpack('>ii',buf[:8])
  x=np.frombuffer(buf[8:],'>f8').reshape((n,d+1))[:,:-1]
  ref=expression(task,d)
  text=submission_expression(re.sub(r'\bx(\d+)\b',r'x_\1',pred),d)
  result=str(int(bool(recovery(ref,sp.sympify(text),x))))
 except Exception as e:result='unknown-'+type(e).__name__
 finally:signal.alarm(0)
 return result
if __name__=='__main__':
 mp.set_start_method('fork')
 formulas=json.load(open('results/labels.json'))
 jobs={}
 for panel in ['development','independent']:
  meta=json.load(open(panel+'/manifest.json'))
  for arm in ['replay','robust']:
   for p in sorted(Path('results',panel).glob('*.'+arm)):
    for l in p.read_text().splitlines():
     row=l.split('\t'); k=row[0]
     task=k
     pred=row[5 if arm=='replay' else 16]
     jobs.setdefault((formulas[task],pred),[]).append((k,arm))
 from concurrent.futures import ProcessPoolExecutor,as_completed
 with ProcessPoolExecutor(8,mp_context=mp.get_context('fork')) as pool:
  pending={pool.submit(work,(ids[0][0],*key)):ids for key,ids in jobs.items()}
  for f in as_completed(pending):
   for k,arm in pending[f]:print(k,arm,f.result(),sep='\t',flush=True)
