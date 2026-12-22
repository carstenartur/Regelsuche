"""Post-run only. Do not copy reference expressions into the search process."""
import csv, json, sys, struct
from pathlib import Path
import numpy as np
def matrix(path):
    b=Path(path).read_bytes()
    n,d=struct.unpack('>ii',b[:8])
    return np.frombuffer(b[8:],'>f8').reshape((n,d+1)).astype(float)
folder=Path(sys.argv[1])
labels=json.load(open('results/labels.json'))
with (folder/'extremes.tsv').open('w') as stream:
    writer=csv.writer(stream,delimiter='\t')
    writer.writerow('id task old_error new_error old_hit new_hit unique_targets max_train max_test outside_fraction proposal reference'.split())
    for r in csv.DictReader(open(folder/'comparison.tsv'),delimiter='\t'):
        if float(r['old_error'])<=1e6:continue
        k=r['id']
        a=matrix(k+'.train')
        b=matrix(k+'.external')
        outside=((b[:,:-1]<a[:,:-1].min(0))|(b[:,:-1]>a[:,:-1].max(0))).any(axis=1)
        writer.writerow([k,r['task'],r['old_error'],r['error'],r['old_hit'],r['hit'],len(set(a[:,-1])),
            abs(a[:,-1]).max(),abs(b[:,-1]).max(),outside.mean(),r['proposal'],labels[k]])
