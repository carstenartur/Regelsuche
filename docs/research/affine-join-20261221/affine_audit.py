"""Audit exactly paired final predictions. Requires no reference expressions."""
import math,statistics,sys
from pathlib import Path
root=Path('rerun' if '--rerun' in sys.argv else '.')
partial='--partial' in sys.argv

def ids(name):
 rows=[line.split('\t') for line in Path(name+'.list').read_text().splitlines()]
 assert all(len(r)==3 for r in rows)
 assert len(rows)==len(set(r[0] for r in rows))
 return [r[0] for r in rows]
def read(*dirs):
 result={}
 for d in dirs:
  for f in (root/d).glob('batch*.tsv'):
   for line in f.read_text().splitlines():
    r=line.split('\t')
    assert len(r) in (45,48,49) and r[0] not in result and r[1]=='COMPLETED',r[:4]
    assert all(0<=int(r[j])<=20000000 for j in (2,3))
    if len(r)==49:
     assert 0<=int(r[45])<=800000 and int(r[45])+int(r[42])<=int(r[2])
     assert int(r[48])<=int(r[47])<=1
    result[r[0]]=r
 return result
def hit(r):return int(r[12])==int(r[13])==0
def err(r):
 v=float(r[14]);return v if math.isfinite(v) else math.inf
std,ind,confirm,unseen=map(ids,['standard','independent','confirm','unseen'])
expected=set(std+ind+confirm+unseen)
assert len(expected)==976
base=read('signalFinal','signalInd','signalConfirm','signalUnseen')
previous=read('protected','protectedInd','protectedConfirm','protectedUnseen')
new=read('finishrun')
assert base.keys()==expected and previous.keys()<=expected
assert new.keys()<=expected if partial else new.keys()==expected
history=[row.split('\t')[0] for row in Path('standard.list').read_text().splitlines() if row.split('\t')[1].startswith('history/')]
fm=[k for k in std if k.startswith('freshfm/')]
old=[k for k in std if k not in history+fm]
assert (len(history),len(fm),len(old))==(444,60,276)
print('group n base previous final wins losses vsPreviousPlus vsPreviousMinus joins affine affineWins better worse medianBefore medianAfter genBefore genAfter fitBefore fitAfter'.replace(' ','\t'))
def compare(name,group):
 keys=[k for k in group if k in new]
 if not keys:return
 have=all(k in previous for k in keys)
 def count(fn):return sum(fn(k) for k in keys)
 def wins(x,y):return count(lambda k:hit(y[k]) and not hit(x[k]))
 def better(x,y):return count(lambda k:err(x[k])>err(y[k])*1.01+1e-8)
 print(name,len(keys),count(lambda k:hit(base[k])),count(lambda k:hit(previous[k])) if have else '-',
   count(lambda k:hit(new[k])),wins(base,new),wins(new,base),wins(previous,new) if have else '-',wins(new,previous) if have else '-',
   count(lambda k:int(new[k][47])),count(lambda k:int(new[k][48])),
   count(lambda k:int(new[k][48]) and hit(new[k]) and not hit(base[k])),better(base,new),better(new,base),
   *[format(statistics.median(err(t[k]) for k in keys),'.7g') for t in (base,new)],
   *[sum(int(t[k][j]) for k in keys) for j in (2,3) for t in (base,new)],sep='\t')
for name,group in [('history',history),('old',old),('fm',fm),('independent',ind),('confirm',confirm),('unseen',unseen),
                   ('logChains',[k for k in old if k.startswith('chains/log-')])]:
 compare(name,group)
for group in [ind,confirm,unseen]:
 for family in sorted({k.rsplit('-',1)[0] for k in group}):
  compare(family,[k for k in group if k.rsplit('-',1)[0]==family])
if not partial:
 assert previous.keys()==expected
 for j in (2,4,5):
  k='chains/log-'+str(j)
  assert hit(base[k]) and not hit(previous[k]) and hit(new[k])
 with open(root/'pairs976.tsv','w') as f:
  print('id base previous final beforeError finalError joinWork affineProposal beforeFormula afterFormula'.replace(' ','\t'),file=f)
  for k in sorted(expected):
   print(k,int(hit(base[k])),int(hit(previous[k])) if k in previous else '-',int(hit(new[k])),err(base[k]),err(new[k]),new[k][45],new[k][48],base[k][16],new[k][16],sep='\t',file=f)
if not partial:
 ablated=read('ablation')
 assert set(unseen)==ablated.keys() and all(int(r[48])==0 for r in ablated.values())
 with open(root/'ablation.tsv','w') as f:
  print('family','n','without','with','gains','losses',sep='\t',file=f)
  for label in ['all']+sorted(set(k.rsplit('-',1)[0] for k in unseen)):
   keys=[k for k in unseen if label=='all' or k.rsplit('-',1)[0]==label]
   diffs=[int(hit(new[k]))-int(hit(ablated[k])) for k in keys]
   print(label,len(keys),sum(hit(ablated[k]) for k in keys),sum(hit(new[k]) for k in keys),diffs.count(1),diffs.count(-1),sep='\t',file=f)
