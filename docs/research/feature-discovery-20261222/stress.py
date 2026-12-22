"""Fixed predictors on new combinations of the external marginal samples, with no fitting."""
from audit import *
folder=Path(sys.argv[1])
labels=json.load(open('results/labels.json'))
models=rows(folder)
with (folder/'stress.tsv').open('w') as stream:
    writer=csv.writer(stream,delimiter='\t')
    writer.writerow('id task total finite_reference failures'.split())
    for r in csv.DictReader(open(folder/'comparison.tsv'),delimiter='\t'):
        if r['old_hit']!='0' or r['hit']!='1':continue
        k=r['id']
        rng=np.random.default_rng(int(k.split('/')[1][:12],16)+20261222)
        source=matrix(k+'.external')[:,:-1]
        x=np.column_stack([rng.choice(v,4096) for v in source.T])
        y=predict(labels[k],x)
        text=submission_expression(re.sub(r'\bx(\d+)\b',r'x_\1',models[k][21]),x.shape[1])
        v=predict(text,x)
        ok=np.isfinite(y)
        with np.errstate(all='ignore'):
            hit=np.isfinite(v)&(np.abs(v-y)<=1e-8+1e-6*np.abs(y))
        writer.writerow([k,r['task'],len(x),int(ok.sum()),int((ok&~hit).sum())])
