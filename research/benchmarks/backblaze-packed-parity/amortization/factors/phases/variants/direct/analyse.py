"""Use independent JVMs as units. Times are microseconds per operation."""
import sys
from pathlib import Path
import numpy as np
import pandas as pd
from collect import lengths, variants


def first(wins):
    suffix = np.logical_and.accumulate((wins >= 4)[...,::-1],axis=-1)[...,::-1]
    return np.where(suffix,lengths,np.inf).min(axis=-1)


def analyse(folder):
    rng = np.random.default_rng(411)
    weights = rng.multinomial(7,np.ones(7)/7,size=20000)
    results,thresholds = [],[]
    for j in [25,27,28]:
        raw = pd.read_csv(folder/f'{j}.csv.gz')
        if len(raw)!=13494 or (raw['mode']=='filler').sum()!=420:
            raise ValueError(j)
        for (mode,k,n),group in raw[raw['mode']!='filler'].groupby(['mode','kib','calls']):
            confirm = mode=='confirm'
            blocks = 3 if confirm else 7
            subset = variants if mode in ('ready','series','reuse') else variants[:3]
            g = group.groupby(['block','variant'])
            if len(g)!=len(subset)*blocks or not g.size().eq(6 if confirm else 30).all():
                raise ValueError((j,mode,k,n))
            times = (g.us.mean() if confirm else g.us.median()).unstack()
            alloc = g.allocated_bytes.median().unstack()
            for v in subset:
                x = times[v]
                ratio = x/times.direct
                low,high = ratio.min(),ratio.max()
                default = times.get('default')
                results.append([j,mode,k,n,v,*np.percentile(x,[50,25,75]),
                                np.nan if confirm else alloc[v].median(),ratio.median(),
                                low,high,(x<times.direct).sum(),blocks,
                                np.nan if default is None else (x/default).median(),
                                np.nan if default is None else (x<default).sum()])
        series = raw[raw['mode']=='series'].groupby(['variant','block','calls']).us.median().unstack()
        for v in variants[:3]:
            wins = (series.loc[v] < series.loc['default']).loc[range(7),list(lengths)].to_numpy()
            draws = first(weights @ wins)
            thresholds.append([j,v,first(wins.sum(axis=0)),*np.percentile(draws,[2.5,97.5],method='inverted_cdf'),
                               np.mean(np.isinf(draws))])
    pd.DataFrame(results,columns=('jdk mode kib calls variant us p25 p75 bytes ratio_direct min_ratio max_ratio '
                                 'wins_direct blocks ratio_default wins_default').split()).to_csv(
        folder/'summary.csv',index=False,float_format='%.9g')
    pd.DataFrame(thresholds,columns='jdk variant first low high unresolved'.split()).to_csv(
        folder/'crossings.csv',index=False,float_format='%.8g')


if __name__ == '__main__':
    analyse(Path(sys.argv[1]))
