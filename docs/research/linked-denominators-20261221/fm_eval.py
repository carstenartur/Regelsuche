import sys,csv,statistics,math
from collections import Counter
stem='fm' if len(sys.argv)==1 else sys.argv[1]+'-fm'
data=list(csv.DictReader(open(stem+'.tsv'),delimiter='\t'))
assert len(data)==len({(r['family'],r['rep'],r['method']) for r in data})==1080
with open(stem+'-summary.tsv','w') as f:
 print('family','method','n','fit_hz','future_hz','future_modulation_rmse','under_0.1','reject','median_fft','median_wave_nmse',sep='\t',file=f)
 for g in ['all']+sorted(set(r['family'] for r in data)):
  print(g,end=' ')
  for m in ['BISECTION','OVERLAP','ANALYTIC','BISECTION_PHASE','OVERLAP_SHORT','PHASE_TREE','TWO_TONE_TREE','DENSE_PHASE','COMBINED','FIXED_COMBINED']:
   rs=[r for r in data if (g=='all' or r['family']==g) and r['method']==m]
   def med(k):return statistics.median(float(r[k]) for r in rs)
   hits=sum(float(r['external_modulation'])<=.1 for r in rs)
   rejected=sum(r['model']=='REJECTED' for r in rs)
   print(g,m,len(rs),med('fit_hz'),med('external_hz'),med('external_modulation'),hits,rejected,med('fft'),med('wave_nmse'),sep='\t',file=f)
   print('%.4g/%d'%(med('external_modulation'),hits),end=' ')
  print()
