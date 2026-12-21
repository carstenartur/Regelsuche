from analyze import read,save
import json,statistics
rows=[]
for arm in ['paths','joint','lateSmall','early','earlyLarge','earlyCold']:
    data=read('check-'+arm+'.tsv')
    assert set(data)==set(json.load(open('check/manifest.json'))) and len(data)==48
    for label in ('first','replayed'):
        if label=='replayed':
            for k,r in read('again-'+arm+'.tsv').items():
                if k not in data:continue
                assert data[k][1]=='TIME_LIMIT'
                data[k]=r
        sample=list(data.values())
        cap=120000 if arm in ['lateSmall','early','earlyCold'] else 2400000
        assert all(int(r[22])<=cap for r in sample)
        row=dict(arm=arm,run=label,n=len(sample),timeouts=sum(r[1]=='TIME_LIMIT' for r in sample))
        for name,idx in [('validation',13),('family',17),('rank',6)]:
            row[name]=sum(r[idx]=='true' for r in sample)
        row['offered']=sum(int(r[23]) for r in sample)
        row['meanUnits']=round(statistics.mean(int(r[22]) for r in sample))
        rows.append(row)
save('factorial-results',rows)
