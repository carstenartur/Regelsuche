from analyze import read,save
import json
manifest=json.load(open('redraw/manifest.json'))
assert len(manifest)==24 and not any(r['trainInvalid'] or r['externalInvalid'] for r in manifest.values())
rows=[]
for arm in ('paths','early'):
    data=read('redraw-'+arm+'.tsv')
    assert set(data)==set(manifest)
    for label in ('task0','task1','task2','all'):
        sample=[r for k,r in data.items() if label=='all' or manifest[k]['label']==label]
        assert len(sample)==(24 if label=='all' else 8)
        row=dict(arm=arm,label=label,n=len(sample),timeouts=sum(r[1]=='TIME_LIMIT' for r in sample))
        for name,idx in [('validation',13),('family',17),('rank',6)]:
            row[name]=sum(r[idx]=='true' for r in sample)
        row['gained']=sum(r[17]=='true' and r[13]=='false' for r in sample)
        row['lost']=sum(r[17]=='false' and r[13]=='true' for r in sample)
        rows.append(row)
save('redraw-results',rows)
