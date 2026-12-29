"""Measure single-pair influence without deleting a shot or altering the main results."""
from pathlib import Path
import sys
from estimate import read, write, blocks, sizes, states


def describe(folder):
    shots=read(folder,'shots.csv')
    estimates=read(folder,'estimates.csv')
    rows=[]
    for b in blocks:
        for k in sizes:
            group=[x for x in shots if int(x['block'])==b and int(x['kib'])==k]
            def delta(x):
                return (float(x['packed_us'])-float(x['vector_us']))/1e6
            peak=max(group,key=lambda x: abs(delta(x)))
            diff=delta(peak)
            for s in states:
                result,=[r for r in estimates if int(r['block'])==b and int(r['kib'])==k and r['state']==s]
                net=float(result['final_saved_s'])
                rows.append([b,k,s,peak['pair'],peak['calls'],round(float(peak['packed_us'])/1e6,6),
                             round(float(peak['vector_us'])/1e6,6),round(diff,6),net,
                             int((net>0)!=((net-diff)>0))])
    write(folder,'influence.csv','block kib state pair calls packed_s vector_s delta_s net_s sign_sensitive',rows)


if __name__=='__main__':
    describe(Path(sys.argv[1]))
