"""Recompute paired results from the per-iteration records."""
import numpy as np
import pandas as pd
from pathlib import Path
import sys
from collect import grid, variants


def cutoff(wins, lengths):
    stable = np.logical_and.accumulate((wins >= 4)[..., ::-1],axis=-1)[..., ::-1]
    return np.where(stable,lengths,np.inf).min(axis=-1)


def analyse(folder):
    rng = np.random.default_rng(411)
    # One common draw across the entire grid keeps complete launch blocks together.
    weights = rng.multinomial(7, np.ones(7)/7, size=20000)
    cells, crosses = [], []
    for j in [25,27,28]:
        raw = pd.read_csv(folder/f'{j}.csv.gz')
        groups = raw.groupby(['variant','kib','calls','block'])
        if len(raw)!=15680 or not groups.size().eq(8).all():
            raise ValueError(j)
        med = groups[['us','allocated_bytes']].median()
        for i,ns in enumerate(grid):
            k = 4**i
            def values(v, col='us'):
                return med.loc[(v,k),col].unstack('calls').loc[range(7),ns].to_numpy()
            base, old = values('default'), values('old')
            for v in variants:
                t, mem = values(v), values(v,'allocated_bytes')
                wins = t < base
                for l,n in enumerate(ns):
                    x = t[:,l]
                    cells.append([j,k,v,n,*np.percentile(x,[50,25,75]),np.median(mem[:,l]),
                                  np.median(x/base[:,l]),wins[:,l].sum(),np.median(x/old[:,l]),(x<old[:,l]).sum()])
                if v == 'default':
                    continue
                draws = cutoff(weights @ wins, ns)
                lo,hi = np.percentile(draws,[2.5,97.5],method='inverted_cdf')
                crosses.append([j,k,v,cutoff(wins.sum(axis=0),ns),lo,hi,np.mean(np.isinf(draws))])
    pd.DataFrame(cells,columns='jdk kib variant calls us p25_us p75_us bytes ratio_default wins_default ratio_old wins_old'.split()).to_csv(
        folder/'cells.csv',index=False,float_format='%.8g')
    pd.DataFrame(crosses,columns='jdk kib variant first low high unresolved_fraction'.split()).to_csv(
        folder/'crossings.csv',index=False,float_format='%.8g')


if __name__ == '__main__':
    analyse(Path(sys.argv[1]))
