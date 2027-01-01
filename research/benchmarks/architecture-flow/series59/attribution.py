from collections import Counter
import csv
rows=[]
for r in csv.DictReader(open('details.csv')):
    d=r['dataset']; tol=float(r['tol'])
    pool=list(csv.reader(open('new/rs/'+d+'.tsv'),delimiter='\t'))
    def step(stage):
        s=stage.split('/')[0]
        if s in ('power','mixed'):return 'expand'
        return s if s in ('refit','combine') else 'old_stages'
    groups=['old_stages','refit','combine','expand']
    errs={s:min((float(e) for stage,e,k,f in pool if step(stage)==s),default=float('inf')) for s in groups}
    target=float(r['ref'])+tol
    first=next((s for s in groups if errs[s]<=target),'none')
    rows.append(dict(dataset=d,old=r['old_ref'],first=first,winner=step(r['stage']),**errs))
with open('attribution.csv','w') as f:
    w=csv.DictWriter(f,fieldnames=rows[0],lineterminator='\n');w.writeheader();w.writerows(rows)
print('winner',Counter(r['winner'] for r in rows))
print('first',Counter(r['first'] for r in rows if r['old']=='-'))
