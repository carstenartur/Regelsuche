import sys,csv
from scipy.stats import binomtest
for name in sys.argv[1:]:
 a=list(csv.reader(open(name),delimiter='\t'))
 print(name,len(a))
 for i in [2,7,12]:
  print([sum(int(r[j])==1 for r in a) for j in range(i,i+4)])
 w=sum(r[3]=='0' and r[13]=='1' for r in a)
 l=sum(r[3]!='0' and r[13]!='1' for r in a)
 print(w,l,binomtest(w,w+l,alternative='greater').pvalue if w+l else None)
